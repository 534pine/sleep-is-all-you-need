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
 * 大睡哨兵 (While You Slept)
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

        TextView title = text("大睡哨兵", 30, ACCENT, true);
        root.addView(title);
        TextView slogan = text("AI 负责卷，人负责睡。\n新模型发布时我替你盯着，默认绝不在你睡觉时吵你。",
                15, MUTED, false);
        slogan.setPadding(0, dp(8), 0, dp(4));
        root.addView(slogan);

        // Status card
        LinearLayout statusCard = card(root);
        statusCard.addView(text("守夜状态", 17, TEAL, true));
        statusView = text("", 14, TEXT, false);
        statusView.setPadding(0, dp(8), 0, 0);
        statusCard.addView(statusView);

        // Vendors
        LinearLayout vendorCard = card(root);
        vendorCard.addView(text("关注哪些厂商的模型", 17, TEAL, true));
        vendorCard.addView(hint("只盯你勾选的厂商，其它厂商卷成什么样都与你无关。"));
        Set<String> selected = store.selectedVendors();
        for (Vendors.Vendor v : Vendors.ALL) {
            CheckBox cb = new CheckBox(this);
            cb.setText(v.label);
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
        modeCard.addView(text("提醒方式", 17, TEAL, true));
        modeGroup = new RadioGroup(this);
        modeGroup.setOrientation(RadioGroup.VERTICAL);
        modeGroup.addView(radio(Logic.MODE_DIGEST,
                "睡醒汇总（大睡理论默认）",
                "静默时段内发现的新模型先存起来，醒来时一条简报汇总。白天发现则直接通知。"));
        modeGroup.addView(radio(Logic.MODE_IMMEDIATE,
                "立即通知",
                "发现就通知，包括半夜。只是通知，不响闹钟。"));
        modeGroup.addView(radio(Logic.MODE_ALARM,
                "旗舰闹钟叫醒（叛逆选项）",
                "只有旗舰级模型（Opus / Ultra / Pro / Max 等）才响全屏闹钟叫醒你；普通新模型仍走睡醒汇总。"));
        modeGroup.check(store.mode());
        modeCard.addView(modeGroup);

        // Quiet hours
        LinearLayout quietCard = card(root);
        quietCard.addView(text("静默时段", 17, TEAL, true));
        quietCard.addView(hint("这段时间里不发通知，简报在结束时送达。闹钟模式的旗舰模型除外。"));
        quietSwitch = new Switch(this);
        quietSwitch.setText("开启静默时段");
        quietSwitch.setTextColor(TEXT);
        quietSwitch.setTextSize(16);
        quietSwitch.setChecked(store.quietEnabled());
        quietCard.addView(quietSwitch);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(12), 0, 0);
        row.addView(label("从 "));
        quietStartSpinner = hourSpinner(store.quietStart());
        row.addView(quietStartSpinner);
        row.addView(label("  到次日 "));
        quietEndSpinner = hourSpinner(store.quietEnd());
        row.addView(quietEndSpinner);
        quietCard.addView(row);

        // Actions
        Button save = primaryButton("保存并开始守夜");
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveAndStart(); }
        });
        root.addView(save, topMargin(dp(22)));

        checkButton = secondaryButton("立即检查一次");
        checkButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { runCheck(); }
        });
        root.addView(checkButton, topMargin(dp(12)));

        Button test = secondaryButton("发一条测试通知");
        test.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                requestNotificationPermission();
                Notifier.testNotification(MainActivity.this);
                toast("测试通知已发送。假的，继续睡。");
            }
        });
        root.addView(test, topMargin(dp(12)));

        Button battery = secondaryButton("允许后台运行（电池优化白名单）");
        battery.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { requestBatteryWhitelist(); }
        });
        root.addView(battery, topMargin(dp(12)));
        root.addView(hint("部分国产 ROM 会杀后台。加白名单后，每 6 小时一次的检查和清晨简报才靠得住。"));

        // History
        LinearLayout historyCard = card(root);
        historyCard.addView(text("最近发现的新模型", 17, TEAL, true));
        historyView = text("", 14, TEXT, false);
        historyView.setPadding(0, dp(8), 0, 0);
        historyCard.addView(historyView);

        TextView footer = hint("数据源：OpenRouter 公开模型目录 + 官方博客 RSS。"
                + "目录上架时间可能晚于官方发布瞬间；首次运行只建立基线，不为已有模型发通知。");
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
            toast("至少勾选一家厂商，不然我守个寂寞。");
            return;
        }
        int mode = modeGroup.getCheckedRadioButtonId();
        store.saveSettings(vendors, mode, quietSwitch.isChecked(),
                quietStartSpinner.getSelectedItemPosition(),
                quietEndSpinner.getSelectedItemPosition());
        requestNotificationPermission();
        if (mode == Logic.MODE_ALARM) requestExactAlarmPermission();
        Scheduler.scheduleAll(this);
        toast("已开始守夜。你睡你的，AI 卷它的。");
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
        checkButton.setText("正在替你盯着……");
        new Thread(new Runnable() {
            @Override public void run() {
                final String result = ModelChecker.check(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        checkButton.setEnabled(true);
                        checkButton.setText("立即检查一次");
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
                    toast("闹钟模式需要“精确闹钟”权限，麻烦在设置里打开。");
                } catch (Exception ignored) { }
            }
        }
    }

    private void requestBatteryWhitelist() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
            toast("已经在白名单里了，后台守夜无忧。");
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
        sb.append(store.configured() ? "守夜中：每约 6 小时检查一次。" : "还没开始守夜，选好厂商点保存。");
        if (store.lastCheck() > 0) {
            sb.append("\n上次检查：")
                    .append(new SimpleDateFormat("MM-dd HH:mm", Locale.ROOT)
                            .format(new Date(store.lastCheck())));
        }
        sb.append("\n").append(store.lastResult());
        int pending = store.pending().length();
        if (pending > 0) {
            sb.append("\n睡醒简报里攒着 ").append(pending).append(" 个新模型，")
                    .append(store.quietEnd()).append(":00 送达。");
        }
        statusView.setText(sb.toString());

        JSONArray h = store.history();
        if (h.length() == 0) {
            historyView.setText("暂时没有。AI 还没卷出新东西，你安心睡。");
            return;
        }
        StringBuilder hb = new StringBuilder();
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.ROOT);
        try {
            for (int i = h.length() - 1; i >= 0; i--) {
                JSONObject o = h.getJSONObject(i);
                hb.append("· ").append(fmt.format(new Date(o.optLong("t")))).append("  ")
                        .append(Vendors.labelForKey(o.optString("vendor"))).append(" ")
                        .append(o.optString("name"));
                if (o.optBoolean("flagship")) hb.append("  [旗舰]");
                if (i > 0) hb.append("\n");
            }
        } catch (JSONException ignored) { }
        historyView.setText(hb.toString());
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
