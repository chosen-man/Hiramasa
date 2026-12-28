package dev.hayate.android;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;

import java.io.File;

/** One Mac's settings: flat hairline-divided sections with crisp controls and minimal copy. */
public final class MacSettingsActivity extends Activity {
    private Machines.Mac mac;
    private TextView gpuDriverValue;
    private LinearLayout gpuWarning;
    private TextView gpuHardwareLine;
    private Ui.Page page;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        String dir = getIntent().getStringExtra("dir");
        if (dir == null) {
            finish();
            return;
        }
        mac = Machines.load(this, new File(dir));
        boolean running = getIntent().getBooleanExtra("running", false);
        page = new Ui.Page(this, mac.name, mac.osName(), true);
        LinearLayout col = page.column;

        if (running) {
            TextView runLine = Ui.text(this, getString(R.string.settings_running_note), 14, Ui.DIM);
            runLine.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), 0);
            col.addView(runLine);
        }

        // Name
        col.addView(Ui.heading(this, getString(R.string.settings_section_name)));
        LinearLayout nameSec = Ui.card(this);
        EditText name = Ui.field(this, mac.name, getString(R.string.settings_name_hint));
        name.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(Editable e) {
                String n = e.toString().trim();
                mac.name = n.isEmpty() ? "Mac" : n;
                if (page.titleView != null) page.titleView.setText(mac.name);
                save();
            }
        });
        Ui.addRow(nameSec, name);
        col.addView(nameSec);

        // Memory and CPU
        col.addView(Ui.heading(this, getString(R.string.settings_section_memory)));
        LinearLayout hw = Ui.card(this);
        Ui.memoryRow(hw, getString(R.string.settings_macos_memory), mac.ramMb - mac.ramMb % 512, v -> {
            mac.ramMb = v;
            save();
        });
        TextView cpuWarning = Ui.text(this, getString(R.string.settings_cpus_heavy), 14, Ui.WARN);
        cpuWarning.setVisibility(Machines.heavyCpus(mac.cpus) ? View.VISIBLE : View.GONE);
        cpuWarning.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 6));
        Ui.sliderRow(hw, getString(R.string.settings_macos_cpus), 1, Machines.maxCpus(), 1, mac.cpus,
            v -> getString(R.string.settings_cpus_value, v), v -> {
                mac.cpus = v;
                save();
                cpuWarning.setVisibility(Machines.heavyCpus(v) ? View.VISIBLE : View.GONE);
            }).addView(cpuWarning);
        Switch onStorage = Ui.toggleRow(hw, getString(R.string.settings_storage_memory), getString(R.string.settings_storage_memory_note), mac.storageMemory);
        onStorage.setOnCheckedChangeListener((b, on) -> {
            mac.storageMemory = on;
            save();
        });
        col.addView(hw);

        // Engine
        col.addView(Ui.heading(this, getString(R.string.settings_section_engine)));
        LinearLayout eng = Ui.card(this);
        int[] notes = {R.string.settings_engine_fast_note, R.string.settings_engine_standard_note, R.string.settings_engine_compatible_note};
        TextView engineNote = Ui.text(this, "", 13, Ui.DIM);
        engineNote.setPadding(0, 0, 0, Ui.dp(this, 14));
        boolean runs = Machines.runsDirectly();
        Runnable showEngine = () -> engineNote.setText(getString(mac.engine == Machines.ENGINE_FAST && !runs
            ? R.string.settings_engine_fast_unavailable : notes[mac.engine]) + " " + getString(R.string.settings_engine_next_start));
        Ui.choiceRow(eng, getString(R.string.settings_engine),
            new String[] {getString(R.string.settings_engine_fast), getString(R.string.settings_engine_standard), getString(R.string.settings_engine_compatible)}, // by their numbers
            mac.engine, idx -> {
                mac.engine = idx;
                save();
                showEngine.run();
            });
        eng.addView(engineNote);
        showEngine.run();
        col.addView(eng);

        // Display
        col.addView(Ui.heading(this, getString(R.string.settings_section_display)));
        LinearLayout scr = Ui.card(this);
        final TextView[] resValueRef = new TextView[1];
        final Switch[] adaptiveRef = new Switch[1];
        Runnable updateResLabel = () -> {
            int[] s = Machines.screenSize(this, mac.screen, mac.adaptiveDisplay);
            if (resValueRef[0] != null) {
                resValueRef[0].setText(s[0] + " × " + s[1] + (s[2] > 0 ? " · HiDPI" : ""));
            }
            if (adaptiveRef[0] != null) {
                View rowBox = (View) adaptiveRef[0].getParent();
                setRowEnabled(rowBox, mac.screen != Machines.SCREEN_WIDE);
            }
        };
        resValueRef[0] = Ui.choiceRow(scr, getString(R.string.settings_resolution), "",
            new String[] {getString(R.string.settings_res_standard), getString(R.string.settings_res_sharp), getString(R.string.settings_res_wide)},
            mac.screen, v -> {
                mac.screen = v;
                save();
                updateResLabel.run();
            });
        Switch adaptive = Ui.toggleRow(scr, getString(R.string.settings_adaptive_title), null, mac.adaptiveDisplay);
        adaptiveRef[0] = adaptive;
        adaptive.setOnCheckedChangeListener((b, on) -> {
            mac.adaptiveDisplay = on;
            save();
            updateResLabel.run();
        });
        col.addView(scr);
        updateResLabel.run();

        // GPU Driver
        col.addView(Ui.heading(this, getString(R.string.settings_section_gpu)));
        LinearLayout gpuSec = Ui.card(this);
        LinearLayout gpuRow = Ui.iconRow(this, R.drawable.ic_gpu, getString(R.string.settings_gpu_driver),
            currentDriverLabel(), Ui.TEXT, true, v ->
                startActivity(new Intent(this, GpuDriversActivity.class).putExtra("dir", mac.dir.getAbsolutePath())));
        gpuDriverValue = gpuRow.findViewWithTag("row_value");
        Ui.addRow(gpuSec, gpuRow);
        col.addView(gpuSec);
        gpuHardwareLine = Ui.tnum(Ui.text(this, getString(R.string.gpu_subtitle_unknown), 12, Ui.DIM));
        gpuHardwareLine.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), 0);
        col.addView(gpuHardwareLine);
        gpuWarning = new LinearLayout(this);
        gpuWarning.setOrientation(LinearLayout.VERTICAL);
        col.addView(gpuWarning);
        new Thread(() -> {
            GpuDrivers.GpuInfo info = GpuDrivers.detectGpu();
            boolean tooOld = GpuDrivers.systemDriverTooOld();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || gpuHardwareLine == null) return;
                gpuHardwareLine.setText(info.deviceName + " · Vulkan " + info.apiVersion);
                showDriverWarning(tooOld);
            });
        }, "hamachi-gpu-detect").start();

        // Touch & Pointer
        col.addView(Ui.heading(this, getString(R.string.settings_section_input)));
        LinearLayout input = Ui.card(this);
        final LinearLayout[] trackpadRowRef = new LinearLayout[1];
        Runnable updateInputEnabled = () -> {
            if (trackpadRowRef[0] != null) setRowEnabled(trackpadRowRef[0], mac.touch == Machines.TOUCH_TRACKPAD);
        };
        Ui.choiceRow(input, getString(R.string.settings_touch_mode),
            new String[] {getString(R.string.touch_direct), getString(R.string.touch_trackpad)}, // by their numbers
            mac.touch, idx -> {
                mac.touch = idx;
                save();
                updateInputEnabled.run();
            });
        trackpadRowRef[0] = Ui.sliderRow(input, getString(R.string.settings_trackpad_speed), 50, 250, 10, mac.trackpadPercent,
            v -> v + "%", v -> {
                mac.trackpadPercent = v;
                save();
            });
        Switch reverse = Ui.toggleRow(input, getString(R.string.settings_reverse_scroll), null, mac.reverseScroll);
        reverse.setOnCheckedChangeListener((b, on) -> {
            mac.reverseScroll = on;
            save();
        });
        Ui.sliderRow(input, getString(R.string.settings_pointer_size), 1, 4, 1, mac.cursorScale,
            v -> getString(v == 1 ? R.string.settings_pointer_value_native : R.string.settings_pointer_value, v), v -> {
                mac.cursorScale = v;
                save();
            });
        TextView pointerNote = Ui.text(this, getString(R.string.settings_pointer_note), 12.5f, Ui.FAINT);
        pointerNote.setPadding(0, 0, 0, Ui.dp(this, 12));
        input.addView(pointerNote);
        updateInputEnabled.run();
        col.addView(input);

        // Startup
        col.addView(Ui.heading(this, getString(R.string.settings_section_startup)));
        LinearLayout other = Ui.card(this);
        Switch verbose = Ui.toggleRow(other, getString(R.string.settings_verbose_boot), null, mac.verboseBoot);
        verbose.setOnCheckedChangeListener((b, on) -> {
            mac.verboseBoot = on;
            save();
        });
        Ui.addRow(other, Ui.iconRow(this, R.drawable.ic_share, getString(R.string.logs_share), null, Ui.TEXT, true,
            v -> LogShare.share(this, "hayate-err.log", "hayate-err-1.log", "hayate-serial.log", "install.log")));
        col.addView(other);

        // Storage
        col.addView(Ui.heading(this, getString(R.string.settings_section_storage)));
        LinearLayout storage = Ui.card(this);
        LinearLayout st = new LinearLayout(this);
        st.setOrientation(LinearLayout.VERTICAL);
        st.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
        long used = mac.bytesUsed(), size = mac.diskBytes();
        TextView usage = Ui.tnum(Ui.text(this, getString(R.string.settings_storage_usage, Ui.bytes(used), Ui.bytes(size)), 16, Ui.TEXT));
        st.addView(usage);
        Ui.spacer(st, 8);
        ProgressBar bar = Ui.bar(this);
        bar.setProgress(size > 0 ? (int) Math.min(1000, used * 1000 / size) : 0);
        st.addView(bar);
        TextView path = Ui.text(this, mac.dir.getAbsolutePath(), 12, Ui.DIM);
        path.setTypeface(Typeface.MONOSPACE);
        path.setPadding(0, Ui.dp(this, 8), 0, 0);
        st.addView(path);
        Ui.addRow(storage, st);
        col.addView(storage);

        // The restore images are the app's, not this Mac's; here because this is where storage is looked for.
        RestoreImages.addSection(this, col);

        // Manage / Delete Mac
        col.addView(Ui.heading(this, getString(R.string.settings_section_danger)));
        LinearLayout manageSec = Ui.card(this);
        if (!running && mac.suspended()) {
            LinearLayout[] discard = new LinearLayout[1];
            discard[0] = Ui.iconRow(this, R.drawable.ic_suspend, getString(R.string.settings_discard_suspended), null, Ui.BAD, false, v ->
                Ui.dialog(this, getString(R.string.dialog_discard_suspended_title), getString(R.string.dialog_discard_suspended_message),
                    getString(R.string.dialog_discard), Ui.BAD, () -> {
                        Machines.discardSuspended(mac.dir);
                        discard[0].setEnabled(false);
                        discard[0].setAlpha(0.45f);
                    },
                    getString(R.string.dialog_cancel)));
            Ui.addRow(manageSec, discard[0]);
        }
        LinearLayout deleteRow = Ui.iconRow(this, R.drawable.ic_trash, getString(R.string.settings_delete_mac),
            null, running ? Ui.FAINT : Ui.BAD, false, running ? null : v -> confirmDelete(used));
        if (running) deleteRow.setAlpha(0.45f);
        Ui.addRow(manageSec, deleteRow);
        col.addView(manageSec);
    }

    private void confirmDelete(long usedBytes) {
        Ui.dialog(this,
            getString(R.string.dialog_delete_mac_title, mac.name),
            getString(R.string.dialog_delete_mac_message, Ui.bytes(usedBytes)),
            getString(R.string.dialog_delete), Ui.BAD, () -> {
                Machines.forget(this, mac.dir);
                finish();
            },
            getString(R.string.dialog_cancel));
    }

    private static void setRowEnabled(View v, boolean enabled) {
        v.setAlpha(enabled ? 1f : 0.38f);
        setTreeEnabled(v, enabled);
    }

    private static void setTreeEnabled(View v, boolean enabled) {
        v.setEnabled(enabled);
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                setTreeEnabled(vg.getChildAt(i), enabled);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.styleWindow(this, Ui.PAGE);
        if (mac != null) {
            mac = Machines.load(this, mac.dir);
            if (gpuDriverValue != null) gpuDriverValue.setText(currentDriverLabel());
            showDriverWarning(GpuDrivers.cachedTooOld());
        }
    }

    /** Under the driver row: a warning while this Mac would draw with a driver too old for it. */
    private void showDriverWarning(boolean systemTooOld) {
        if (gpuWarning == null) return;
        gpuWarning.removeAllViews();
        boolean custom = mac.gpuDriverId != null && !mac.gpuDriverId.isEmpty()
            && GpuDrivers.envForDriver(this, mac.gpuDriverId) != null;
        if (!systemTooOld || custom) return;
        Ui.spacer(gpuWarning, 10);
        gpuWarning.addView(GpuDrivers.warningCard(this, GpuDrivers.tooOldMessage(this)));
    }

    private String currentDriverLabel() {
        if (mac.gpuDriverId != null && !mac.gpuDriverId.isEmpty()) {
            GpuDrivers.InstalledDriver d = GpuDrivers.findInstalled(this, mac.gpuDriverId);
            if (d != null) return d.displayTitle();
        }
        return getString(R.string.settings_gpu_system_default);
    }

    private void save() {
        Machines.save(this, mac);
    }
}
