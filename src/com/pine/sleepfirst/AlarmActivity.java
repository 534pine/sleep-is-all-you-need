package com.pine.sleepfirst;

import android.app.Activity;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Full-screen flagship alarm. Only ever shown if the user opted into alarm mode. */
public class AlarmActivity extends Activity {
    private Ringtone ringtone;
    private Vibrator vibrator;
    private String body = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        body = getIntent().getStringExtra("body");
        if (body == null) body = getString(R.string.alarm_title);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(64, 64, 64, 64);
        root.setBackgroundColor(Color.parseColor("#0B1026"));

        TextView moon = new TextView(this);
        moon.setText(R.string.alarm_title);
        moon.setTextSize(30);
        moon.setTextColor(Color.parseColor("#FFD166"));
        moon.setGravity(Gravity.CENTER);
        root.addView(moon);

        TextView sub = new TextView(this);
        sub.setText(getString(R.string.alarm_subtitle, body));
        sub.setTextSize(17);
        sub.setTextColor(Color.parseColor("#E8EAF6"));
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 40, 0, 56);
        root.addView(sub);

        Button stop = new Button(this);
        stop.setText(R.string.alarm_stop);
        stop.setTextSize(18);
        stop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { stopAll(); finish(); }
        });
        root.addView(stop);

        Button snooze = new Button(this);
        snooze.setText(R.string.alarm_snooze);
        snooze.setTextSize(16);
        snooze.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Scheduler.snoozeAlarm(AlarmActivity.this, body, 10);
                stopAll();
                finish();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 24;
        root.addView(snooze, lp);

        setContentView(root);
        startRinging();
    }

    private void startRinging() {
        try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            ringtone = RingtoneManager.getRingtone(this, uri);
            if (ringtone != null) {
                ringtone.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
                ringtone.setLooping(true);
                ringtone.play();
            }
        } catch (Exception ignored) { }
        try {
            vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vibrator != null) {
                vibrator.vibrate(VibrationEffect.createWaveform(
                        new long[]{0, 600, 400, 600, 400}, 0));
            }
        } catch (Exception ignored) { }
    }

    private void stopAll() {
        try { if (ringtone != null) ringtone.stop(); } catch (Exception ignored) { }
        try { if (vibrator != null) vibrator.cancel(); } catch (Exception ignored) { }
    }

    @Override
    protected void onDestroy() {
        stopAll();
        super.onDestroy();
    }
}
