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
                CH_DIGEST, "睡醒简报", NotificationManager.IMPORTANCE_DEFAULT);
        digest.setDescription("新模型发布汇总。AI 负责卷，人负责睡。");
        nm.createNotificationChannel(digest);
        NotificationChannel alarm = new NotificationChannel(
                CH_ALARM, "旗舰闹钟", NotificationManager.IMPORTANCE_HIGH);
        alarm.setDescription("只有你主动开启时，旗舰模型才会叫醒你。");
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
                title = Vendors.labelForKey(o.optString("vendor")) + " 发了新模型";
                body.append("你睡的这段时间，")
                        .append(Vendors.labelForKey(o.optString("vendor")))
                        .append(" 发了 ").append(o.optString("name"))
                        .append("。AI 卷完了，醒了再看。");
            } else {
                title = morningDigest ? "睡醒简报：有 " + items.length() + " 个新模型"
                                      : "有 " + items.length() + " 个新模型";
                body.append("你睡的这段时间，AI 们卷出了这些：");
                for (int i = 0; i < items.length() && i < 6; i++) {
                    JSONObject o = items.getJSONObject(i);
                    body.append("\n· ").append(Vendors.labelForKey(o.optString("vendor")))
                            .append(" ").append(o.optString("name"));
                }
                if (items.length() > 6) body.append("\n· ……还有 ").append(items.length() - 6).append(" 个");
                body.append("\n不急，醒了再看。");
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
                body.append(Vendors.labelForKey(o.optString("vendor")))
                        .append(" 发了 ").append(o.optString("name"));
            }
        } catch (JSONException ignored) { }

        Intent alarmIntent = new Intent(ctx, AlarmActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("body", body.toString());
        PendingIntent full = PendingIntent.getActivity(ctx, 1, alarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(ctx, CH_ALARM)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("旗舰模型发布（是你让我叫醒你的）")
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
        a.put(Store.item("openai", "测试模型（假的，继续睡）", "test", false));
        notifyBatch(ctx, a, false);
    }
}
