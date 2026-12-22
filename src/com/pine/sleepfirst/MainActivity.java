package com.pine.sleepfirst;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 大睡哨兵 (Sleep Is All You Need)
 * AI 负责卷，人负责睡。新模型发布时提醒你——但默认绝不在你睡觉时吵你。
 */
public class MainActivity extends Activity {
    private static final int BG = Color.parseColor("#0B1026");
    private static final int CARD = Color.parseColor("#161D3A");
    private static final int TEXT = Color.parseColor("#E8EAF6");
    private static final int MUTED = Color.parseColor("#9AA3C7");
    private static final int ACCENT = Color.parseColor("#FFD166");
    private static final int TEAL = Color.parseColor("#8FE3CF");

    private Store store;
    private final List<CheckBox> vendorBoxes = new ArrayList<CheckBox>();
    private RadioGroup modeGroup;
    private Switch quietSwitch;
    private Spinner quietStartSpinner;
    private Spinner quietEndSpinner;
    private TextView statusView;
    private TextView historyView;
    private Button checkButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        Notifier.ensureChannels(this);
        setContentView(buildUi());
        refreshStatus();
        // If a digest is queued and quiet hours are over, deliver it now.
        new Thread(new Runnable() {
            @Override public void run() {
                ModelChecker.flushPending(MainActivity.this);
            }
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    // ------------------------------------------------------------------ UI
    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(36));
        scroll.addView(root);

        TextView title = text(getString(R.string.app_name), 30, ACCENT, true);
        root.addView(title);
        TextView slogan = text(getString(R.string.slogan),
                15, MUTED, false);
        slogan.setPadding(0, dp(8), 0, dp(4));
        root.addView(slogan);

        // Status card
        LinearLayout statusCard = card(root);
        statusCard.addView(text(getString(R.string.status_title), 17, TEAL, true));
        statusView = text("", 14, TEXT, false);
        statusView.setPadding(0, dp(8), 0, 0);
        statusCard.addView(statusView);

        // Vendors
        LinearLayout vendorCard = card(root);
        vendorCard.addView(text(getString(R.string.vendors_title), 17, TEAL, true));
        vendorCard.addView(hint(getString(R.string.vendors_hint)));
        Set<String> selected = store.selectedVendors();
        for (Vendors.Vendor v : Vendors.ALL) {
            CheckBox cb = new CheckBox(this);
            cb.setText(Labels.vendorLabel(this, v));
            cb.setTextColor(TEXT);
            cb.setTextSize(16);
            cb.setTag(v.key);
            cb.setChecked(selected.contains(v.key));
            cb.setPadding(dp(4), dp(6), dp(4), dp(6));
            vendorBoxes.add(cb);
            vendorCard.addView(cb);
        }

        // Mode
        LinearLayout modeCard = card(root);
        modeCard.addView(text(getString(R.string.mode_title), 17, TEAL, true));
        modeGroup = new RadioGroup(this);
        modeGroup.setOrientation(RadioGroup.VERTICAL);
        modeGroup.addView(radio(Logic.MODE_DIGEST,
                getString(R.string.mode_digest_title),
                getString(R.string.mode_digest_desc)));
        modeGroup.addView(radio(Logic.MODE_IMMEDIATE,
                getString(R.string.mode_immediate_title),
                getString(R.string.mode_immediate_desc)));
        modeGroup.addView(radio(Logic.MODE_ALARM,
                getString(R.string.mode_alarm_title),
                getString(R.string.mode_alarm_desc)));
        modeGroup.check(store.mode());
        modeCard.addView(modeGroup);

        // Quiet hours
        LinearLayout quietCard = card(root);
        quietCard.addView(text(getString(R.string.quiet_title), 17, TEAL, true));
        quietCard.addView(hint(getString(R.string.quiet_hint)));
        quietSwitch = new Switch(this);
        quietSwitch.setText(R.string.quiet_enable);
        quietSwitch.setTextColor(TEXT);
        quietSwitch.setTextSize(16);
        quietSwitch.setChecked(store.quietEnabled());
        quietCard.addView(quietSwitch);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(12), 0, 0);
        row.addView(label(getString(R.string.quiet_from)));
        quietStartSpinner = hourSpinner(store.quietStart());
        row.addView(quietStartSpinner);
        row.addView(label(getString(R.string.quiet_until)));
        quietEndSpinner = hourSpinner(store.quietEnd());
        row.addView(quietEndSpinner);
        quietCard.addView(row);

        // Actions
        Button save = primaryButton(getString(R.string.btn_save));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveAndStart(); }
        });
        root.addView(save, topMargin(dp(22)));

        checkButton = secondaryButton(getString(R.string.btn_check_now));
        checkButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runCheck(); }
        });
        root.addView(checkButton, topMargin(dp(12)));

        Button test = secondaryButton(getString(R.string.btn_test_notif));
        test.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                requestNotificationPermission();
                Notifier.testNotification(MainActivity.this);
                toast(getString(R.string.toast_test_sent));
            }
        });
        root.addView(test, topMargin(dp(12)));

        Button battery = secondaryButton(getString(R.string.btn_battery));
        battery.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { requestBatteryWhitelist(); }
        });
        root.addView(battery, topMargin(dp(12)));
        root.addView(hint(getString(R.string.battery_hint)));

        // History
        LinearLayout historyCard = card(root);
        historyCard.addView(text(getString(R.string.history_title), 17, TEAL, true));
        historyView = text("", 14, TEXT, false);
        historyView.setPadding(0, dp(8), 0, 0);
        historyCard.addView(historyView);

        TextView footer = hint(getString(R.string.footer_data_source));
        footer.setPadding(0, dp(18), 0, 0);
        root.addView(footer);

        return scroll;
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundColor(CARD);
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(18);
        parent.addView(c, lp);
        return c;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView hint(String s) {
        TextView t = text(s, 13, MUTED, false);
        t.setPadding(0, dp(6), 0, dp(8));
        return t;
    }

    private TextView label(String s) {
        TextView t = text(s, 15, TEXT, false);
        t.setPadding(0, dp(10), 0, 0);
        return t;
    }

    private RadioButton radio(int id, String title, String desc) {
        RadioButton rb = new RadioButton(this);
        rb.setId(id);
        rb.setText(title + "\n" + desc);
        rb.setTextColor(TEXT);
        rb.setTextSize(15);
        rb.setPadding(dp(6), dp(10), dp(6), dp(10));
        return rb;
    }

    private Spinner hourSpinner(int selectedHour) {
        List<String> hours = new ArrayList<String>();
        for (int h = 0; h < 24; h++) hours.add(String.format(Locale.ROOT, "%02d:00", h));
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, hours);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        Spinner sp = new Spinner(this);
        sp.setAdapter(adapter);
        sp.setSelection(selectedHour);
        sp.setBackgroundColor(CARD);
        return sp;
    }

    private Button primaryButton(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(17);
        b.setTextColor(BG);
        b.setBackgroundColor(ACCENT);
        b.setPadding(dp(16), dp(14), dp(16), dp(14));
        return b;
    }

    private Button secondaryButton(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(15);
        b.setTextColor(TEXT);
        b.setBackgroundColor(CARD);
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        return b;
    }

    private LinearLayout.LayoutParams topMargin(int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = margin;
        return lp;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // -------------------------------------------------------------- actions
    private void saveAndStart() {
        Set<String> vendors = new HashSet<String>();
        for (CheckBox cb : vendorBoxes) {
            if (cb.isChecked()) vendors.add((String) cb.getTag());
        }
        if (vendors.isEmpty()) {
            toast(getString(R.string.toast_pick_vendor));
            return;
        }
        int mode = modeGroup.getCheckedRadioButtonId();
        store.saveSettings(vendors, mode, quietSwitch.isChecked(),
                quietStartSpinner.getSelectedItemPosition(),
                quietEndSpinner.getSelectedItemPosition());
        requestNotificationPermission();
        if (mode == Logic.MODE_ALARM) requestExactAlarmPermission();
        Scheduler.scheduleAll(this);
        toast(getString(R.string.toast_started));
        runCheck(); // establishes baseline on first run, otherwise checks right away
    }

    private void runCheck() {
        if (!store.configured()) {
            // Persist current UI choices so the check uses what the user sees.
            Set<String> vendors = new HashSet<String>();
            for (CheckBox cb : vendorBoxes) if (cb.isChecked()) vendors.add((String) cb.getTag());
            store.saveSettings(vendors, modeGroup.getCheckedRadioButtonId(), quietSwitch.isChecked(),
                    quietStartSpinner.getSelectedItemPosition(),
                    quietEndSpinner.getSelectedItemPosition());
            Scheduler.scheduleAll(this);
        }
        checkButton.setEnabled(false);
        checkButton.setText(R.string.btn_checking);
        new Thread(new Runnable() {
            @Override public void run() {
                final String result = ModelChecker.check(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        checkButton.setEnabled(true);
                        checkButton.setText(R.string.btn_check_now);
                        toast(result);
                        refreshStatus();
                    }
                });
            }
        }).start();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    private void requestExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (am != null && !am.canScheduleExactAlarms()) {
                try {
                    Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                    toast(getString(R.string.toast_exact_alarm));
                } catch (Exception ignored) { }
            }
        }
    }

    private void requestBatteryWhitelist() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
            toast(getString(R.string.toast_battery_done));
            return;
        }
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) { }
        }
    }

    private void refreshStatus() {
        if (statusView == null) return;
        StringBuilder sb = new StringBuilder();
        sb.append(getString(store.configured()
                ? R.string.status_watching : R.string.status_not_started));
        if (store.lastCheck() > 0) {
            sb.append("\n").append(getString(R.string.status_last_check,
                    new SimpleDateFormat(getString(R.string.date_time_pattern),
                            Locale.getDefault()).format(new Date(store.lastCheck()))));
        }
        JSONArray segments = store.lastResultSegments();
        String legacy = store.lastResult();
        sb.append("\n").append(segments.length() > 0
                ? ResultText.render(this, segments)
                : legacy.length() > 0 ? legacy : getString(R.string.status_never_checked));
        int pending = store.pending().length();
        if (pending > 0) {
            sb.append("\n").append(getResources().getQuantityString(
                    R.plurals.pending_in_digest, pending, pending, store.quietEnd()));
        }
        statusView.setText(sb.toString());

        JSONArray h = store.history();
        if (h.length() == 0) {
            historyView.setText(R.string.history_empty);
            return;
        }
        StringBuilder hb = new StringBuilder();
        SimpleDateFormat fmt = new SimpleDateFormat(
                getString(R.string.date_time_pattern), Locale.getDefault());
        try {
            for (int i = h.length() - 1; i >= 0; i--) {
                JSONObject o = h.getJSONObject(i);
                hb.append("· ").append(fmt.format(new Date(o.optLong("t")))).append("  ")
                        .append(Labels.vendorLabel(this, o.optString("vendor"))).append(" ")
                        .append(o.optString("name"));
                if (o.optBoolean("flagship")) hb.append("  ").append(getString(R.string.flagship_badge));
                if (i > 0) hb.append("\n");
            }
        } catch (JSONException ignored) { }
        historyView.setText(hb.toString());
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
