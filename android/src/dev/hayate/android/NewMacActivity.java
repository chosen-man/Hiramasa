package dev.hayate.android;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;

import java.io.File;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * A new Mac: choose a macOS (a series, then its version), name the Mac and size it; then the restore
 * image is downloaded from Apple (resuming), the boot ROM fetched, the Mac's files made, and macOS
 * restored on it over DFU/USB (Henge's installer, linked into libhayate.so).
 */
public final class NewMacActivity extends Activity {
    /** The stages shown while installing, in order. */
    static final int ST_DOWNLOAD = 0, ST_PREPARE = 1, ST_WRITE = 2, ST_FINISH = 3, STAGES = 4;
    /** Rough minutes for each stage on a flagship phone (the download's comes from its size). */
    private static final int[] MINUTES = {0, 3, 10, 10}; // a Fold7 takes 1, 3 and 7 for macOS 27.2

    /** An install in this process: its thread writes, the screen reads twice a second. */
    static final class Job {
        final Catalog.Release release;
        final String name;
        final boolean local;
        volatile int stage = ST_DOWNLOAD;
        volatile double fraction = -1;
        volatile String detail = "";
        volatile int minutesLeft = -1;
        volatile boolean cancelled, finished, ok;
        volatile String message = "";
        /** The new Mac's folder, and whether the phone's own driver can't draw it (known at the end). */
        volatile File dir;
        volatile boolean vkTooOld;
        final long[] stageStart = new long[STAGES];
        volatile long ended;

        Job(Catalog.Release release, String name, boolean local) {
            this.release = release;
            this.name = name;
            this.local = local;
        }

        void at(int stage, double fraction, String detail, int minutesLeft) {
            if (stage != this.stage || stageStart[stage] == 0) stageStart[stage] = System.currentTimeMillis();
            this.stage = stage;
            this.fraction = fraction;
            this.detail = detail;
            this.minutesLeft = minutesLeft;
        }
    }

    static volatile Job job;

    private final Handler main = new Handler(Looper.getMainLooper());
    private List<Catalog.Series> series;
    private Catalog.Series chosenSeries;
    private Catalog.Release chosen;
    private String nameValue;
    private int ramMb, diskIndex = 1;
    private boolean keepImage;
    private boolean onChooser;
    /** The phone's own Vulkan driver is older than the Mac's screen needs (found in the background). */
    private boolean vkTooOld;
    private Ui.Page currentPage;

    // The progress screen's views, one row per stage.
    private FrameLayout[] stageBadgeWrap;
    private TextView[] stageBadgeNum, stageTitle, stageNote, stageDetail;
    private ImageView[] stageBadgeIcon;
    private ProgressBar[] stageBar;
    private LinearLayout[] stageRow;
    private TextView headline;
    private String cpuLacks = "";
    private LinearLayout doneBox;
    private TextView cancelBtn;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (job != null) {
            progress();
            return;
        }
        if (Native.state() != Native.NOT_STARTED) {
            startActivity(new Intent(this, NewMacActivity.class));
            finish();
            android.os.Process.killProcess(android.os.Process.myPid());
            return;
        }
        series = Catalog.load(this);
        ramMb = Machines.defaultRamMb(this);
        nameValue = uniqueName();
        boolean debug = (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        if (debug && getIntent().getStringExtra("env") != null) Native.setEnv(getIntent().getStringExtra("env"));
        cpuLacks = Native.cpuLacks();
        chooser();
        if (debug) debugInstall(getIntent());
        Context app = getApplicationContext();
        new Thread(() -> {
            if (Catalog.refresh(app)) {
                List<Catalog.Series> fresh = Catalog.load(app);
                main.post(() -> {
                    if (!onChooser || isFinishing()) return;
                    series = fresh;
                    chooser();
                });
            }
        }, "hamachi-catalog").start();
        new Thread(() -> {
            if (!GpuDrivers.systemDriverTooOld()) return;
            main.post(() -> {
                vkTooOld = true;
                if (onChooser && !isFinishing()) chooser();
            });
        }, "hamachi-gpu-detect").start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.styleWindow(this, Ui.PAGE);
    }

    // ---- What to install ----

    private String statusNote(Catalog.Release r) {
        switch (r.status()) {
            case Catalog.TESTED_OK: return getString(R.string.new_note_recommended);
            case Catalog.SUPPORTED: return getString(R.string.new_note_supported);
            default: return getString(R.string.new_note_untested_old);
        }
    }

    private void chooser() {
        int savedScrollY = currentPage != null ? currentPage.scroll.getScrollY() : 0;
        onChooser = true;
        if (series.isEmpty()) {
            currentPage = new Ui.Page(this, getString(R.string.new_title), null, true);
            currentPage.column.addView(Ui.text(this, getString(R.string.err_no_catalog), 15, Ui.BAD));
            return;
        }
        if (chosenSeries == null || !series.contains(chosenSeries)) {
            Catalog.Series pick = null;
            for (Catalog.Series s : series) {
                if (chosenSeries != null ? s.major == chosenSeries.major : s.preferred().status() == Catalog.TESTED_OK) {
                    pick = s;
                    break;
                }
            }
            String build = chosen != null ? chosen.build : null;
            chosenSeries = pick != null ? pick : series.get(0);
            chosen = null;
            for (Catalog.Release r : chosenSeries.releases) if (r.build.equals(build)) chosen = r;
            if (chosen == null) chosen = chosenSeries.preferred();
        }
        currentPage = new Ui.Page(this, getString(R.string.new_title), null, true);
        LinearLayout col = currentPage.column;
        if (!cpuLacks.isEmpty()) {
            col.addView(GpuDrivers.warningCard(this, getString(R.string.cpu_old_title), getString(R.string.cpu_old_body, cpuLacks)));
        } else if (vkTooOld) {
            // Say it before the hour-long install: macOS installs and runs, but shows nothing.
            col.addView(GpuDrivers.warningCard(this, GpuDrivers.tooOldMessage(this) + "\n\n" + getString(R.string.vk_old_new_note)));
        }

        // The version: its series, then the release, in one card.
        col.addView(Ui.heading(this, getString(R.string.new_section_macos)));
        LinearLayout which = Ui.card(this);
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        LinearLayout tiles = new LinearLayout(this);
        strip.addView(tiles);
        for (Catalog.Series s : series) {
            boolean on = s == chosenSeries;
            Ui.Tone tone = Ui.Tone.ofMac(s.major);
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setGravity(Gravity.CENTER);
            t.setBackground(Ui.rippleRound(on ? Ui.PRIMARY : tone.fill(), Ui.RIPPLE, Ui.TILE));
            TextView number = Ui.text(this, String.valueOf(s.major), 22, on ? Ui.ON_PRIMARY : tone.on());
            number.setTypeface(Ui.heavy());
            number.setLineSpacing(0, 1f);
            t.addView(number, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            String sn = Catalog.seriesName(s.major);
            t.addView(Ui.text(this, sn != null ? sn : "macOS", 12, on ? Ui.ON_PRIMARY : tone.on()),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            t.setOnClickListener(v -> {
                chosenSeries = s;
                chosen = s.preferred();
                chooser();
            });
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(Ui.dp(this, 80), Ui.dp(this, 72));
            if (tiles.getChildCount() > 0) tp.leftMargin = Ui.dp(this, 8);
            tiles.addView(t, tp);
            if (on) strip.post(() -> strip.scrollTo(Math.max(0, t.getRight() - strip.getWidth()), 0));
        }
        HorizontalScrollView vs = new HorizontalScrollView(this);
        vs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        vs.addView(chips);
        for (Catalog.Release r : chosenSeries.releases) {
            boolean on = r == chosen;
            TextView chip = Ui.tnum(Ui.text(this, r.version, 14, on ? Ui.ON_PRIMARY : Ui.DIM));
            chip.setTypeface(Ui.medium());
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight(Ui.dp(this, 48));
            chip.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
            chip.setBackground(Ui.rippleRound(on ? Ui.PRIMARY : Ui.CARD_ALT, Ui.RIPPLE, Ui.FULL));
            chip.setOnClickListener(v -> {
                chosen = r;
                chooser();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (chips.getChildCount() > 0) lp.leftMargin = Ui.dp(this, 8);
            chips.addView(chip, lp);
            if (on) vs.post(() -> vs.scrollTo(Math.max(0, chip.getRight() - vs.getWidth()), 0));
        }
        LinearLayout.LayoutParams first = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        first.topMargin = Ui.dp(this, 16);
        which.addView(strip, first);
        LinearLayout.LayoutParams second = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        second.topMargin = Ui.dp(this, 8);
        which.addView(vs, second);

        // The chosen release: its build, its size, and whether it is known to work.
        LinearLayout what = new LinearLayout(this);
        what.setGravity(Gravity.CENTER_VERTICAL);
        what.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Ui.tnum(Ui.text(this, chosen.name(), 16, Ui.TEXT)));
        words.addView(Ui.tnum(Ui.text(this, chosen.build + " · "
            + (chosen.local(this) != null ? getString(R.string.new_on_phone_short) : Ui.bytes(chosen.bytes)), 14, Ui.DIM)));
        what.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        what.addView(Ui.badge(this, statusNote(chosen),
            chosen.status() == Catalog.TESTED_OK ? Ui.Tone.GREEN : chosen.status() == Catalog.SUPPORTED ? Ui.Tone.BLUE : Ui.Tone.AMBER));
        which.addView(what);
        col.addView(which);

        // Machine config form
        col.addView(Ui.heading(this, getString(R.string.new_section_mac)));
        LinearLayout form = Ui.card(this);
        EditText name = Ui.field(this, nameValue, getString(R.string.settings_name_hint));
        name.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(Editable e) {
                nameValue = e.toString();
            }
        });
        Ui.addRow(form, name);
        Ui.memoryRow(form, getString(R.string.settings_macos_memory), ramMb, v -> ramMb = v);
        int[] sizes = {48, 64, 96, 128};
        Ui.choiceRow(form, getString(R.string.new_disk), new String[] {"48 GB", "64 GB", "96 GB", "128 GB"}, diskIndex, i -> diskIndex = i);
        Switch keep = Ui.toggleRow(form, getString(R.string.new_keep_image), getString(R.string.new_keep_image_note), keepImage);
        keep.setOnCheckedChangeListener((b, on) -> keepImage = on);
        col.addView(form);

        currentPage.footer(Ui.button(this, R.drawable.ic_download, getString(R.string.new_install_named, chosen.name()), Ui.PRIMARY, v -> {
            String n = nameValue.trim();
            start(n.isEmpty() ? "Mac" : n, ramMb, sizes[diskIndex], keepImage);
        }));

        if (savedScrollY > 0) {
            final Ui.Page p = currentPage;
            p.scroll.post(() -> p.scroll.scrollTo(0, savedScrollY));
        }
    }

    private String uniqueName() {
        java.util.Set<String> names = new java.util.HashSet<>();
        for (Machines.Mac m : Machines.all(this)) names.add(m.name);
        String n = "Mac";
        for (int i = 2; names.contains(n); i++) n = "Mac " + i;
        return n;
    }

    // ---- Installing ----

    private void start(String name, int ram, int diskGb, boolean keep) {
        if (Native.state() != Native.NOT_STARTED || job != null) {
            alert(getString(R.string.new_busy_title), getString(R.string.new_busy));
            return;
        }
        if (!cpuLacks.isEmpty()) {
            alert(getString(R.string.cpu_old_title), getString(R.string.cpu_old_body, cpuLacks));
            return;
        }
        Catalog.Release r = chosen;
        boolean local = r.local(this) != null;
        long need = (local ? 0 : r.bytes) + r.installedBytes();
        long free = new StatFs(getFilesDir().getPath()).getAvailableBytes();
        if (free < need) {
            alert(getString(R.string.new_no_space_title), getString(R.string.new_no_space, r.name(), Ui.bytes(need), Ui.bytes(free)));
            return;
        }
        onChooser = false;
        Job j = new Job(r, name, local);
        j.stageStart[local ? ST_PREPARE : ST_DOWNLOAD] = System.currentTimeMillis();
        if (local) j.stage = ST_PREPARE;
        job = j;
        MacService.startInstall(this, name);
        progress();
        Context app = getApplicationContext();
        new Thread(() -> install(app, j, ram, diskGb, keep), "hamachi-install").start();
    }

    /** Debug builds only, to run an install from adb (no taps there): am start -n dev.hayate.android/.NewMacActivity
        --es debug_install BUILD [--es name NAME] [--es env "K=V;K=V"]. With an image that is on the phone already;
        --ez download true: image and boot ROM from Apple, as on a phone that never had a Mac. */
    private static String debugEnv;
    private static boolean debugFresh;
    private void debugInstall(android.content.Intent in) {
        String build = in != null ? in.getStringExtra("debug_install") : null;
        if (build == null) return;
        for (Catalog.Series s : series)
            for (Catalog.Release r : s.releases)
                if (r.build.equals(build)) chosen = r;
        if (chosen == null || !chosen.build.equals(build) || chosen.local(this) == null && !in.getBooleanExtra("download", false)) return;
        debugEnv = in.getStringExtra("env");
        debugFresh = in.getBooleanExtra("download", false);
        String n = in.getStringExtra("name");
        start(n != null ? n : nameValue, ramMb, 48, false);
    }

    private void alert(String title, String message) {
        Ui.dialog(this, title, message, getString(R.string.dialog_ok), 0, null, null);
    }

    private static int downloadMinutes(Catalog.Release r) {
        return (int) Math.max(1, Math.round(r.bytes / (25.0 * (1 << 20)) / 60));
    }

    /** The stages, all of them listed, the active one highlighted. */
    private void progress() {
        onChooser = false;
        doneShown = false;
        Job j = job;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        currentPage = new Ui.Page(this, getString(R.string.inst_title), getString(R.string.inst_subtitle, j.release.name(), j.name), true);
        LinearLayout col = currentPage.column;

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 16));
        top.addView(Ui.version(this, j.release.major, 48));
        headline = Ui.tnum(Ui.text(this, "", 16, Ui.TEXT));
        headline.setPadding(Ui.dp(this, 16), 0, 0, 0);
        top.addView(headline, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        col.addView(top);

        String[] titles = {getString(R.string.stage_download), getString(R.string.stage_prepare), getString(R.string.stage_write),
            getString(R.string.stage_finish)};
        stageBadgeWrap = new FrameLayout[STAGES];
        stageBadgeNum = new TextView[STAGES];
        stageBadgeIcon = new ImageView[STAGES];
        stageTitle = new TextView[STAGES];
        stageNote = new TextView[STAGES];
        stageDetail = new TextView[STAGES];
        stageBar = new ProgressBar[STAGES];
        stageRow = new LinearLayout[STAGES];
        LinearLayout stagesSec = Ui.card(this);
        for (int i = 0; i < STAGES; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER_VERTICAL);

            FrameLayout badge = new FrameLayout(this);
            TextView num = Ui.tnum(Ui.text(this, String.valueOf(i + 1), 12.5f, Ui.DIM));
            num.setGravity(Gravity.CENTER);
            num.setTypeface(Ui.medium());
            badge.addView(num, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            ImageView icon = Ui.icon(this, R.drawable.ic_check, 14, 0xffffffff);
            icon.setVisibility(View.GONE);
            badge.addView(icon, new FrameLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14), Gravity.CENTER));
            line.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24)));

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(Ui.dp(this, 16), 0, 0, 0);
            TextView title = Ui.text(this, titles[i], 16, Ui.TEXT);
            texts.addView(title);
            String est = i == ST_DOWNLOAD
                ? (j.local ? getString(R.string.stage_on_phone) : getString(R.string.stage_about_net, downloadMinutes(j.release), Ui.bytes(j.release.bytes)))
                : getString(R.string.stage_about, MINUTES[i]);
            TextView note = Ui.tnum(Ui.text(this, est, 14, Ui.DIM));
            texts.addView(note);
            line.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(line);

            ProgressBar bar = Ui.bar(this);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 4));
            bp.topMargin = Ui.dp(this, 12);
            row.addView(bar, bp);
            TextView detail = Ui.tnum(Ui.text(this, "", 14, Ui.DIM));
            detail.setPadding(0, Ui.dp(this, 8), 0, 0);
            row.addView(detail);

            stageBadgeWrap[i] = badge;
            stageBadgeNum[i] = num;
            stageBadgeIcon[i] = icon;
            stageTitle[i] = title;
            stageNote[i] = note;
            stageDetail[i] = detail;
            stageBar[i] = bar;
            stageRow[i] = row;
            Ui.addRow(stagesSec, row);
        }
        LinearLayout.LayoutParams ssp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        col.addView(stagesSec, ssp);

        doneBox = new LinearLayout(this);
        doneBox.setOrientation(LinearLayout.VERTICAL);
        col.addView(doneBox);

        cancelBtn = Ui.button(this, 0, getString(R.string.new_cancel_install), Ui.SURFACE, v -> confirmStop());
        cancelBtn.setTextColor(Ui.BAD);
        LinearLayout.LayoutParams cbp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cbp.topMargin = Ui.dp(this, 16);
        col.addView(cancelBtn, cbp);

        render();
    }

    private final Runnable tick = this::render;
    private boolean doneShown;

    private void render() {
        Job j = job;
        if (j == null || stageRow == null) return;
        int cur = j.finished && j.ok ? STAGES : j.stage;
        for (int i = 0; i < STAGES; i++) {
            boolean done = i < cur || (i == ST_DOWNLOAD && j.local), now = i == cur && !j.finished;
            boolean failedHere = j.finished && !j.ok && i == j.stage;

            stageBadgeWrap[i].setBackground(Ui.round(
                failedHere ? Ui.BAD : now ? Ui.PRIMARY : done ? Ui.SELECTED : Ui.CARD_ALT, Ui.FULL));
            if (done || failedHere) {
                stageBadgeNum[i].setVisibility(View.GONE);
                stageBadgeIcon[i].setVisibility(View.VISIBLE);
                stageBadgeIcon[i].setImageResource(done ? R.drawable.ic_check : R.drawable.ic_warning);
                stageBadgeIcon[i].setColorFilter(done ? Ui.ON_SELECTED : Ui.SURFACE);
            } else {
                stageBadgeIcon[i].setVisibility(View.GONE);
                stageBadgeNum[i].setVisibility(View.VISIBLE);
                stageBadgeNum[i].setText(String.valueOf(i + 1));
                stageBadgeNum[i].setTextColor(now ? Ui.ON_PRIMARY : Ui.DIM);
            }

            if ((done || failedHere) && j.stageStart[i] != 0) { // how long it took, in place of the estimate
                long end = j.finished ? j.ended : System.currentTimeMillis();
                for (int k = STAGES - 1; k > i; k--) if (j.stageStart[k] != 0) end = j.stageStart[k];
                stageNote[i].setText(getString(R.string.inst_minutes, Math.max(1, Math.round((end - j.stageStart[i]) / 60000f))));
            }
            stageTitle[i].setTypeface(now ? Ui.medium() : Typeface.DEFAULT);
            stageTitle[i].setTextColor(now || failedHere ? Ui.TEXT : Ui.DIM);
            stageBar[i].setVisibility(now ? View.VISIBLE : View.GONE);
            stageDetail[i].setVisibility(now && !j.detail.isEmpty() ? View.VISIBLE : View.GONE);
            if (now) {
                stageBar[i].setIndeterminate(j.fraction < 0);
                if (j.fraction >= 0) stageBar[i].setProgress((int) (j.fraction * 1000));
                stageDetail[i].setText(j.detail);
                if (j.minutesLeft >= 0) stageNote[i].setText(getString(R.string.stage_left, j.minutesLeft));
            }
        }
        if (!j.finished) {
            int left = j.minutesLeft >= 0 ? j.minutesLeft : MINUTES[Math.min(j.stage, STAGES - 1)];
            if (j.stage == ST_DOWNLOAD && j.minutesLeft < 0) left = downloadMinutes(j.release);
            for (int i = j.stage + 1; i < STAGES; i++) left += MINUTES[i];
            headline.setText(getString(R.string.inst_headline, j.stage + 1, STAGES, left));
            main.removeCallbacks(tick);
            main.postDelayed(tick, 500);
        } else if (!doneShown) {
            doneShown = true;
            if (cancelBtn != null) cancelBtn.setVisibility(View.GONE);
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            headline.setText(getString(j.ok ? R.string.inst_done : R.string.inst_failed));
            headline.setTextColor(j.ok ? Ui.TEXT : Ui.BAD);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(0, Ui.dp(this, 16), 0, 0);
            TextView msg = Ui.text(this, j.message, 14, Ui.DIM);
            msg.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
            box.addView(msg);
            Ui.spacer(box, 16);
            if (j.ok && j.vkTooOld && j.dir != null) {
                box.addView(GpuDrivers.warningCard(this, GpuDrivers.tooOldMessage(this)));
                Ui.spacer(box, 8);
                File macDir = j.dir;
                TextView drivers = Ui.button(this, R.drawable.ic_gpu, getString(R.string.vk_old_choose), Ui.SURFACE,
                    v -> startActivity(new Intent(this, GpuDriversActivity.class).putExtra("dir", macDir.getAbsolutePath())));
                box.addView(drivers, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                Ui.spacer(box, 8);
            }
            if (!j.ok) {
                TextView logs = Ui.button(this, R.drawable.ic_share, getString(R.string.logs_share_install), Ui.SURFACE,
                    v -> LogShare.share(this, "install.log"));
                box.addView(logs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                Ui.spacer(box, 8);
            }
            TextView home = Ui.button(this, R.drawable.ic_home, getString(R.string.inst_home), Ui.PRIMARY, v -> home());
            box.addView(home, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            doneBox.addView(box);
        }
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private static int stageOf(int step) {
        if (step <= 1) return ST_PREPARE;
        if (step <= 3) return ST_WRITE;
        return ST_FINISH;
    }

    private static String stepName(Context c, int step) {
        switch (step) {
            case 0: return c.getString(R.string.inst_step_finding);
            case 1: return c.getString(R.string.inst_step_starting);
            case 2: return c.getString(R.string.inst_step_writing);
            case 3: return c.getString(R.string.inst_step_checking);
            case 4: return c.getString(R.string.inst_step_firmware);
            case 6:
            case 7: return c.getString(R.string.inst_step_system);
            default: return c.getString(R.string.inst_step_other);
        }
    }

    /** A line in install.log (the engine appends its own after the app's). */
    private static void logLine(Context c, String line) {
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(new File(c.getFilesDir(), "install.log"), true)) {
            out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    /** The last line of install.log that says what went wrong ("ERROR: ..." from the restore), or "". */
    private static String lastError(Context c) {
        File log = new File(c.getFilesDir(), "install.log");
        String found = "";
        try (RandomAccessFile in = new RandomAccessFile(log, "r")) {
            long len = in.length(), start = Math.max(0, len - (256 << 10));
            byte[] b = new byte[(int) (len - start)];
            in.seek(start);
            in.readFully(b);
            for (String line : new String(b, StandardCharsets.UTF_8).split("\n")) {
                String t = line.trim();
                if (t.startsWith("ERROR") || t.contains("error:") || t.startsWith("hengevm: signal")) found = t;
            }
        } catch (Exception ignored) {
        }
        return found.length() > 300 ? found.substring(0, 300) + "…" : found;
    }

    private static void install(Context c, Job j, int ramMb, int diskGb, boolean keepImage) {
        File dir = null;
        try { /* a new log: what was asked, then each step; a failure before the engine starts is in it too */
            Files.write(new File(c.getFilesDir(), "install.log").toPath(), ("Hiramasa install: " + j.release.name() + ", " + ramMb
                + " MB RAM, " + diskGb + " GB disk, " + new java.util.Date() + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
        try {
            dir = Machines.newDir(c, j.name);
            j.dir = dir;
            Files.write(Machines.installingFile(c).toPath(), dir.getAbsolutePath().getBytes(StandardCharsets.UTF_8));
            Machines.installStoppedFile(c).delete();
            File ipsw = j.release.local(c);
            boolean downloaded = ipsw == null;
            if (downloaded) {
                RestoreImages.noteDownload(c, j.release.build, keepImage);
                ipsw = download(c, j);
            }
            if (j.cancelled) throw new Exception(c.getString(R.string.err_cancelled));
            logLine(c, "hamachi: " + (downloaded ? "downloaded " : "using ") + ipsw.getName() + " (" + (ipsw.length() >> 20) + " MB)");
            j.at(ST_PREPARE, -1, c.getString(R.string.inst_rom_detail), -1);
            File rom = rom(c);
            logLine(c, "hamachi: boot ROM ready (" + rom.length() + " bytes)");
            j.at(ST_PREPARE, -1, c.getString(R.string.inst_preparing), -1);
            String err = Native.makeMachine(dir.getPath(), diskGb);
            if (err != null) throw new Exception(err);
            Files.copy(rom.toPath(), new File(dir, Machines.ROM).toPath(), StandardCopyOption.REPLACE_EXISTING);
            Machines.Mac mac = Machines.load(c, dir);
            mac.name = j.name;
            mac.ramMb = ramMb;
            Machines.save(c, mac);
            File log = new File(c.getFilesDir(), "install.log");
            // The restore always gets 4 GB, whatever the Mac will run with: with less, iBootStage2
            // panics while the restore ramdisk (512 MB) is loaded (issue #1: 2560 MB on a Pad 6).
            // Henge never runs a Mac with less than 4 GB either. Guest RAM is a memfd the guest fills
            // as it goes, so this costs only what the restore touches.
            int restoreRam = 4096;
            int cpus = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
            // Storage memory as the new Mac will have it unless chosen (phones with 8 GB or less).
            Native.setEnv(Machines.ramFileEnv(c, Machines.storageMemoryForInstall(c), restoreRam));
            Native.setEnv("HV_DIRECT=0"); // an installation has not been tried with it
            if (debugEnv != null) Native.setEnv(debugEnv);
            err = Native.install(dir.getPath(), ipsw.getPath(), new File(dir, "restore").getPath(), restoreRam, cpus, log.getPath());
            if (err != null) throw new Exception(err);
            int done = Native.installDone(), failed = Native.installFailed();
            while (true) {
                Thread.sleep(1000);
                int step = Native.installStep();
                double p = Native.installProgress();
                if (step == done) break;
                if (step == failed) {
                String why = lastError(c);
                throw new Exception(c.getString(R.string.err_restore_failed) + (why.isEmpty() ? "" : "\n" + why) + "\n" + c.getString(R.string.err_share_log));
            }
                if (j.cancelled) throw new Exception(c.getString(R.string.err_cancelled));
                if (Native.state() != Native.RUNNING) {
                    for (int i = 0; i < 90 && Native.installStep() != done; i++) Thread.sleep(1000);
                    if (Native.installStep() == done) break;
                    String why = Native.stopReason(), last = lastError(c);
                    throw new Exception(c.getString(R.string.err_stopped) + (why.isEmpty() ? "" : " (" + why + ")")
                        + (last.isEmpty() ? "" : "\n" + last) + "\n" + c.getString(R.string.err_share_log));
                }
                int stage = stageOf(Math.max(0, step));
                boolean measured = step >= 2 && p > 0.01 && p < 1;
                int left = -1;
                if (stage != j.stage) j.at(stage, -1, "", -1);
                long since = System.currentTimeMillis() - j.stageStart[stage];
                if (measured && step == 2) left = (int) Math.ceil(since * (1 - p) / p / 60000.0);
                int min = (int) (since / 60000);
                j.at(stage, step >= 2 ? p : -1, stepName(c, step)
                    + (step >= 2 ? " · " + c.getString(R.string.inst_progress_detail, (int) (p * 100), min) : " · " + c.getString(R.string.inst_minutes, min)), left);
            }
            Files.write(new File(dir, Machines.INSTALLED).toPath(), j.release.name().getBytes(StandardCharsets.UTF_8));
            Machines.setFirstRun(dir, "new");
            j.vkTooOld = GpuDrivers.systemDriverTooOld();
            Machines.deleteTree(new File(dir, "restore"));
            Machines.installingFile(c).delete();
            Native.stop();
            RestoreImages.installed(c, j.release, keepImage);
            j.message = c.getString(R.string.inst_done_msg, j.release.name(), j.name);
            j.ok = true;
        } catch (Exception e) {
            if (Native.running()) Native.stop();
            java.io.StringWriter trace = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(trace));
            logLine(c, "hamachi: the install failed: " + trace);
            try { /* what this phone offers the engine, so the shared install log says it without another step */
                logLine(c, "hamachi: this phone (About > Check this phone):\n" + Native.diagnose(c.getFilesDir().getPath()));
            } catch (Throwable ignored) {
            }
            if (dir != null) Machines.forget(c, dir);
            Machines.installingFile(c).delete();
            j.message = e.getMessage() != null ? e.getMessage() : e.toString();
            j.ok = false;
        }
        j.ended = System.currentTimeMillis();
        j.finished = true;
        c.stopService(new Intent(c, MacService.class));
    }

    private static File rom(Context c) throws Exception {
        File own = new File(c.getFilesDir(), Machines.ROM);
        if (own.length() > 100_000 && !debugFresh) return own;
        if (!debugFresh) for (Machines.Mac m : Machines.all(c)) {
            File r = new File(m.dir, Machines.ROM);
            if (r.canRead() && r.length() > 100_000) {
                Files.copy(r.toPath(), own.toPath(), StandardCopyOption.REPLACE_EXISTING);
                return own;
            }
        }
        if (!Native.fetchRom(own.getPath())) throw new Exception(c.getString(R.string.err_rom));
        return own;
    }

    private static File download(Context c, Job j) throws Exception {
        File dest = j.release.file(c), part = new File(dest.getPath() + ".part");
        for (int attempt = 1; attempt <= 20 && !j.cancelled; attempt++) {
            try {
                if (fetch(c, j, part)) {
                    if (!part.renameTo(dest)) throw new Exception(c.getString(R.string.err_keep_download));
                    return dest;
                }
            } catch (java.io.IOException e) {
                j.at(ST_DOWNLOAD, -1, c.getString(R.string.inst_resuming, e.getMessage()), -1);
                Thread.sleep(3000);
            }
        }
        if (j.cancelled) throw new Exception(c.getString(R.string.err_cancelled));
        throw new Exception(c.getString(R.string.err_download_failed));
    }

    private static boolean fetch(Context c, Job j, File part) throws Exception {
        long have = part.length();
        HttpURLConnection h = (HttpURLConnection) new URL(j.release.url).openConnection();
        h.setConnectTimeout(30_000);
        h.setReadTimeout(120_000);
        if (have > 0) h.setRequestProperty("Range", "bytes=" + have + "-");
        int code = h.getResponseCode();
        if (code == 416) return true;
        if (code != 200 && code != 206) throw new Exception(c.getString(R.string.err_server, code));
        if (code == 200) have = 0;
        long total = code == 206 ? have + h.getContentLengthLong() : h.getContentLengthLong();
        if (total <= 0) total = j.release.bytes;
        try (InputStream in = h.getInputStream(); RandomAccessFile out = new RandomAccessFile(part, "rw")) {
            out.setLength(have);
            out.seek(have);
            byte[] buf = new byte[1 << 20];
            long last = 0, startBytes = have, t0 = System.currentTimeMillis();
            int n;
            while ((n = in.read(buf)) > 0) {
                if (j.cancelled) return false;
                out.write(buf, 0, n);
                have += n;
                long now = System.currentTimeMillis();
                if (now - last > 400) {
                    double mbps = (have - startBytes) / 1048576.0 / Math.max(0.001, (now - t0) / 1000.0);
                    int left = (int) Math.ceil((total - have) / 1048576.0 / Math.max(0.1, mbps) / 60);
                    j.at(ST_DOWNLOAD, have / (double) total, c.getString(R.string.inst_download_detail, Ui.bytes(have), Ui.bytes(total),
                        String.format(java.util.Locale.US, "%.1f", mbps)), left);
                    last = now;
                }
            }
        } finally {
            h.disconnect();
        }
        return have >= total;
    }

    private void home() {
        boolean used = Native.state() != Native.NOT_STARTED;
        job = null;
        finish();
        if (used) android.os.Process.killProcess(android.os.Process.myPid());
    }

    private void confirmStop() {
        Job j = job;
        if (j == null || j.finished) {
            home();
            return;
        }
        Ui.dialog(this,
            getString(R.string.inst_stop_title),
            getString(R.string.inst_stop_msg),
            getString(R.string.inst_stop), Ui.BAD, () -> {
                j.cancelled = true;
                if (Native.running()) Native.stop();
            },
            getString(R.string.inst_keep_going));
    }

    @Override
    public void onBackPressed() {
        Job j = job;
        if (j == null) {
            super.onBackPressed();
            return;
        }
        if (j.finished) {
            home();
            return;
        }
        confirmStop();
    }
}
