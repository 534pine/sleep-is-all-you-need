package com.pine.sleepfirst;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Re-arm the periodic job and the morning digest after reboot / app update. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Store store = new Store(context);
        if (store.configured()) Scheduler.scheduleAll(context);
    }
}
