package dev.hayate.android;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.util.List;

/**
 * The home screen: a card for each Mac (its version, name, state and disk, with Start and Settings), two side by
 * side on a wide window, and "New Mac" floating in reach. One Mac runs at a time (in the ":vm" process).
 */
public final class HomeActivity extends Activity {
    private LinearLayout list;
    private TextView newMac;
    private File installing;
    /** The palette this screen was built with: a theme change (Settings, or Android's) rebuilds it. */
    private boolean builtDark;
    private Ui.Page page;
    /** Wide enough for two cards side by side (a tablet, an open foldable). */
    private boolean wide;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        page = new Ui.Page(this, getString(R.string.app_name), null, false);
        builtDark = Ui.dark;
        page.action(R.drawable.ic_settings, getString(R.string.settings_title), v -> startActivity(new Intent(this, SettingsActivity.class)));
        Ui.spacer(page.column, 8);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        page.column.addView(list);

        newMac = Ui.button(this, R.drawable.ic_add, getString(R.string.home_new_mac), Ui.Tone.SALMON.fill(), v -> {
            if (Machines.installing(this) == null && Machines.running(this) == null) Machines.endIdleVm(this);
            startActivity(new Intent(this, NewMacActivity.class));
        });
        newMac.setMinHeight(Ui.dp(this, 56));
        page.floating(newMac);
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) debugOpen(getIntent());
    }

    @Override
    protected void onNewIntent(Intent in) {
        super.onNewIntent(in);
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            debugOpen(in);
            if (in.getStringExtra("debug_open") != null && in.getStringExtra("debug_open").startsWith("theme=")) recreate();
        }
    }

    /** Debug builds only, for screenshots from adb (no taps there):
        am start -n dev.hayate.android/.HomeActivity --es debug_open new|settings|app_settings|gpu|about|licenses[N]|theme=0..2|diagnose|install=BUILD [--es name N --es env "K=V;K=V" --ez download true] [--ei scroll DP] */
    private void debugOpen(Intent in) {
        String what = in != null ? in.getStringExtra("debug_open") : null;
        if (what == null) return;
        Ui.debugScroll = in.getIntExtra("scroll", 0);
        List<Machines.Mac> macs = Machines.all(this);
        if (what.equals("new")) startActivity(new Intent(this, NewMacActivity.class).putExtra("env", in.getStringExtra("env")));
        else if (what.equals("gpu") && !macs.isEmpty())
            startActivity(new Intent(this, GpuDriversActivity.class).putExtra("dir", macs.get(0).dir.getAbsolutePath()));
        else if (what.equals("app_settings")) startActivity(new Intent(this, SettingsActivity.class));
        else if (what.equals("about")) startActivity(new Intent(this, AboutActivity.class));
        else if (what.startsWith("licenses"))
            startActivity(new Intent(this, LicensesActivity.class).putExtra("part", what.length() > 8 ? Integer.parseInt(what.substring(8)) : -1));
        else if (what.equals("diagnose")) startActivity(new Intent(this, AboutActivity.class).putExtra("debug_diagnose", true));
        else if (what.startsWith("install="))
            startActivity(new Intent(this, NewMacActivity.class).putExtra("debug_install", what.substring(8))
                .putExtra("name", in.getStringExtra("name")).putExtra("env", in.getStringExtra("env"))
                .putExtra("download", in.getBooleanExtra("download", false)));
        else if (what.startsWith("theme=")) Ui.setThemeChoice(this, Integer.parseInt(what.substring(6)));
        else if (what.equals("settings") && !macs.isEmpty())
            startActivity(new Intent(this, MacSettingsActivity.class).putExtra("dir", macs.get(0).dir.getAbsolutePath()));
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.applyTheme(this);
        if (Ui.dark != builtDark) {
            recreate();
            return;
        }
        Ui.styleWindow(this, Ui.PAGE);
        refresh();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        if (isWide() != wide) refresh(); // folded, unfolded, resized
    }

    private boolean isWide() {
        return getResources().getConfiguration().screenWidthDp >= 600;
    }

    private void refresh() {
        list.removeAllViews();
        wide = isWide();
        installing = Machines.installing(this);
        List<Machines.Mac> macs = Machines.all(this);
        File running = Machines.running(this);

        // While a Mac runs there is no making another; while one is being installed, the button leads there.
        boolean emptyList = macs.isEmpty();
        newMac.setVisibility(running == null || installing != null ? View.VISIBLE : View.GONE);
        Ui.styleButton(newMac, installing != null ? R.drawable.ic_download : R.drawable.ic_add,
            getString(installing != null ? R.string.home_installing_open : R.string.home_new_mac), emptyList ? Ui.PRIMARY : Ui.Tone.SALMON.fill(), Ui.CARD);

        if (installing == null && Machines.installStoppedFile(this).exists()) {
            list.addView(installStoppedNote());
            Ui.spacer(list, 12);
        }
        if (emptyList) {
            TextView empty = Ui.text(this, getString(R.string.home_empty), 16, Ui.DIM);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 96), 0, 0);
            list.addView(empty);
            return;
        }
        int cards = 0, gap = Ui.dp(this, 16);
        for (Machines.Mac m : macs) if (!isInstalling(m)) cards++;
        boolean pairs = wide && cards > 1;
        page.width(pairs ? 1040 : 640);
        LinearLayout row = null;
        for (Machines.Mac m : macs) {
            if (isInstalling(m)) continue;
            boolean isRunning = running != null && running.getAbsolutePath().equals(m.dir.getAbsolutePath());
            if (row == null || !pairs || row.getChildCount() == 2) {
                row = new LinearLayout(this);
                row.setPadding(0, 0, 0, gap);
                list.addView(row);
            }
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            if (row.getChildCount() > 0) cp.leftMargin = gap;
            row.addView(card(m, isRunning, running), cp);
        }
        if (pairs && cards % 2 == 1) {
            // as high as the row, like the card: the row would take the height of a child that has one of its own. A Space, for a plain
            // View asks for all there is.
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            cp.leftMargin = gap;
            row.addView(new android.widget.Space(this), cp);
        }
    }

    private boolean isInstalling(Machines.Mac m) {
        return installing != null && installing.getAbsolutePath().equals(m.dir.getAbsolutePath());
    }

    /** The last install's process ended mid-way (a crash): what happened, and its log to share. */
    private View installStoppedNote() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        c.setBackground(Ui.round(Ui.SURFACE, Ui.CARD));
        TextView t = Ui.text(this, getString(R.string.home_install_stopped), 16, Ui.BAD);
        t.setTypeface(Ui.medium());
        c.addView(t);
        String why = "";
        try {
            why = new String(java.nio.file.Files.readAllBytes(Machines.installStoppedFile(this).toPath()), java.nio.charset.StandardCharsets.UTF_8).trim();
        } catch (Exception ignored) {
        }
        TextView b = Ui.text(this, (why.isEmpty() ? "" : why + "\n") + getString(R.string.home_install_stopped_body), 14, Ui.DIM);
        b.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
        c.addView(b);
        c.addView(Ui.button(this, R.drawable.ic_share, getString(R.string.logs_share_install), Ui.SELECTED,
            v -> LogShare.share(this, "install.log")),
            new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        Ui.spacer(c, 8);
        c.addView(Ui.button(this, R.drawable.ic_check, getString(R.string.home_install_stopped_dismiss), Ui.CARD_ALT, v -> {
            Machines.installStoppedFile(this).delete();
            refresh();
        }), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    private View card(Machines.Mac m, boolean isRunning, File running) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.round(Ui.SURFACE, Ui.CARD));
        int in = Ui.dp(this, 16);
        c.setPadding(in, in, in, in);
        boolean suspended = !isRunning && m.suspended();

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.version(this, Catalog.majorOf(m.osName()), 48));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(in, 0, 0, 0);
        TextView name = Ui.text(this, m.name, 20, Ui.TEXT);
        name.setTypeface(Ui.heavy());
        name.setLetterSpacing(-0.01f);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        names.addView(name);
        String os = m.osName();
        names.addView(Ui.text(this, os != null ? os : "macOS", 14, Ui.DIM));
        head.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (isRunning || suspended) head.addView(Ui.badge(this, getString(isRunning ? R.string.home_running_badge : R.string.home_suspended_badge),
            isRunning ? Ui.Tone.GREEN : Ui.Tone.AMBER));
        c.addView(head);

        Ui.spacer(c, 16);
        c.addView(Ui.tnum(Ui.text(this, m.summary(this), 14, Ui.DIM)));
        long used = m.bytesUsed(), size = m.diskBytes();
        if (size > 0) {
            c.addView(Ui.tnum(Ui.text(this, getString(R.string.home_disk_usage, Ui.bytes(used), Ui.bytes(size)), 14, Ui.DIM)));
            Ui.spacer(c, 8);
            ProgressBar bar = Ui.bar(this);
            bar.setProgress((int) Math.min(1000, used * 1000 / size));
            c.addView(bar);
        }

        String problem = m.problem(this);
        if (problem != null) {
            note(c, getString(R.string.home_cannot_start, problem), Ui.BAD);
        } else if (running != null && !isRunning) {
            note(c, getString(R.string.home_another_running), Ui.DIM);
        } else if (suspended) {
            Machines.Suspended s = Machines.Suspended.read(m);
            if (s == null || s.appUpdated != Machines.appUpdated(this)) note(c, getString(R.string.home_suspended_updated), Ui.DIM);
        }
        if ((isRunning || suspended) && m.firstRun()) note(c, getString(R.string.home_restart_once), Ui.DIM);

        // The buttons stand on the card's lower edge, also beside a taller card.
        c.addView(new View(this), new LinearLayout.LayoutParams(1, in, 1));
        LinearLayout row = new LinearLayout(this);
        row.setBaselineAligned(false);
        boolean can = problem == null && installing == null && (running == null || isRunning);
        TextView go = Ui.button(this, R.drawable.ic_play, getString(isRunning ? R.string.home_open : suspended ? R.string.home_resume : R.string.home_start),
            can ? Ui.PRIMARY : Ui.CARD_ALT, v -> startActivity(new Intent(this, MainActivity.class).putExtra("dir", m.dir.getAbsolutePath())));
        go.setEnabled(can);
        if (!can) go.setAlpha(0.4f);
        row.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        sp.leftMargin = Ui.dp(this, 8);
        row.addView(Ui.button(this, 0, getString(R.string.home_settings), Ui.SELECTED, v -> startActivity(new Intent(this, MacSettingsActivity.class)
            .putExtra("dir", m.dir.getAbsolutePath()).putExtra("running", isRunning))), sp);
        c.addView(row);
        return c;
    }

    private void note(LinearLayout card, String s, int color) {
        TextView t = Ui.text(this, s, 14, color);
        t.setPadding(0, Ui.dp(this, 12), 0, 0);
        card.addView(t);
    }
}
