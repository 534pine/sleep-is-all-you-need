package com.pine.sleepfirst;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

/** Snoozed flagship alarm fires again. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String body = intent.getStringExtra("body");
        JSONArray a = new JSONArray();
        JSONObject o = new JSONObject();
        try {
            o.put("vendor", "");
            o.put("name", body == null ? context.getString(R.string.alarm_title) : body);
        } catch (Exception ignored) { }
        a.put(o);
        Notifier.ringAlarm(context, a);
    }
}
