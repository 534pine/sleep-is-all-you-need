package com.pine.sleepfirst;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Quiet hours just ended: deliver the queued sleep digest, then re-arm for tomorrow. */
public class DigestReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        ModelChecker.flushPending(context);
        Scheduler.scheduleDigest(context);
    }
}
