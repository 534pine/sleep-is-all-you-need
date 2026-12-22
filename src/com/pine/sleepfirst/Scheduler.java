package com.pine.sleepfirst;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/** Periodic checks (JobScheduler) + the morning-digest wake-up (AlarmManager). */
public final class Scheduler {
    private static final int JOB_ID = 42;
    private static final int REQ_DIGEST = 2001;
    private static final int REQ_SNOOZE = 2002;
    private static final long CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000; // 6h: sleep first, poll rarely

    private Scheduler() {}

    public static void scheduleAll(Context ctx) {
        scheduleJob(ctx);
        scheduleDigest(ctx);
    }

    public static void scheduleJob(Context ctx) {
        JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(ctx, CheckJobService.class))
                .setPeriodic(CHECK_INTERVAL_MS, 60L * 60 * 1000)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build();
        js.schedule(job);
    }

    /** Next moment quiet hours end; the digest is delivered then. */
    public static long nextDigestTime(Store store) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, store.quietEnd());
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= System.currentTimeMillis()) {
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        return c.getTimeInMillis();
    }

    public static void scheduleDigest(Context ctx) {
        Store store = new Store(ctx);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(ctx, DigestReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, REQ_DIGEST, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long when = nextDigestTime(store);
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        }
    }

    public static void snoozeAlarm(Context ctx, String body, int minutes) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(ctx, AlarmReceiver.class).putExtra("body", body);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, REQ_SNOOZE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long when = System.currentTimeMillis() + minutes * 60L * 1000;
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        } else {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, pi), pi);
        }
    }
}
