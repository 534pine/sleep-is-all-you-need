package com.pine.sleepfirst;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Builds the (deliberately calm) notifications and the opt-in flagship alarm. */
public final class Notifier {
    private static final String CH_DIGEST = "digest";
    private static final String CH_ALARM = "alarm";
    private static final int ID_DIGEST = 1001;
    private static final int ID_ALARM = 1002;

    private Notifier() {}

    public static void ensureChannels(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel digest = new NotificationChannel(
                CH_DIGEST, ctx.getString(R.string.channel_digest_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        digest.setDescription(ctx.getString(R.string.channel_digest_desc));
        nm.createNotificationChannel(digest);
        NotificationChannel alarm = new NotificationChannel(
                CH_ALARM, ctx.getString(R.string.channel_alarm_name),
                NotificationManager.IMPORTANCE_HIGH);
        alarm.setDescription(ctx.getString(R.string.channel_alarm_desc));
        nm.createNotificationChannel(alarm);
    }

    /** One calm summary notification for a batch of new models. */
    public static void notifyBatch(Context ctx, JSONArray items, boolean morningDigest) {
        if (items.length() == 0) return;
        ensureChannels(ctx);
        String title;
        StringBuilder body = new StringBuilder();
        try {
            if (items.length() == 1) {
                JSONObject o = items.getJSONObject(0);
                String vendor = Labels.vendorLabel(ctx, o.optString("vendor"));
                title = ctx.getString(R.string.notif_single_title, vendor);
                body.append(ctx.getString(R.string.notif_single_body,
                        vendor, o.optString("name")));
            } else {
                title = ctx.getResources().getQuantityString(
                        morningDigest ? R.plurals.digest_many_title
                                      : R.plurals.notif_many_title,
                        items.length(), items.length());
                body.append(ctx.getString(R.string.notif_many_intro));
                for (int i = 0; i < items.length() && i < 6; i++) {
                    JSONObject o = items.getJSONObject(i);
                    body.append("\n· ").append(Labels.vendorLabel(ctx, o.optString("vendor")))
                            .append(" ").append(o.optString("name"));
                }
                if (items.length() > 6) {
                    int more = items.length() - 6;
                    body.append("\n· ").append(ctx.getResources()
                            .getQuantityString(R.plurals.more_models, more, more));
                }
                body.append("\n").append(ctx.getString(R.string.notif_many_outro));
            }
        } catch (JSONException e) {
            return;
        }
        Intent open = new Intent(ctx, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(ctx, CH_DIGEST)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body.toString())
                .setStyle(new Notification.BigTextStyle().bigText(body.toString()))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(ID_DIGEST, n);
    }

    /** Full-screen alarm for flagship releases. Only reached when the user opted in. */
    public static void ringAlarm(Context ctx, JSONArray flagshipItems) {
        ensureChannels(ctx);
        StringBuilder body = new StringBuilder();
        try {
            for (int i = 0; i < flagshipItems.length(); i++) {
                JSONObject o = flagshipItems.getJSONObject(i);
                if (i > 0) body.append("\n");
                String vendorKey = o.optString("vendor");
                if (vendorKey.length() == 0) {
                    body.append(o.optString("name")); // snoozed alarm: body already composed
                } else {
                    body.append(ctx.getString(R.string.alarm_body_line,
                            Labels.vendorLabel(ctx, vendorKey), o.optString("name")));
                }
            }
        } catch (JSONException ignored) { }

        Intent alarmIntent = new Intent(ctx, AlarmActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("body", body.toString());
        PendingIntent full = PendingIntent.getActivity(ctx, 1, alarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(ctx, CH_ALARM)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(ctx.getString(R.string.alarm_notif_title))
                .setContentText(body.toString())
                .setStyle(new Notification.BigTextStyle().bigText(body.toString()))
                .setCategory(Notification.CATEGORY_ALARM)
                .setPriority(Notification.PRIORITY_MAX)
                .setFullScreenIntent(full, true)
                .setContentIntent(full)
                .setAutoCancel(true)
                .build();
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(ID_ALARM, n);
        // Best effort direct launch (works when the app is in foreground / exempt).
        try { ctx.startActivity(alarmIntent); } catch (Exception ignored) { }
    }

    public static void testNotification(Context ctx) {
        JSONArray a = new JSONArray();
        a.put(Store.item("openai", ctx.getString(R.string.test_model_name), "test", false));
        notifyBatch(ctx, a, false);
    }
}
