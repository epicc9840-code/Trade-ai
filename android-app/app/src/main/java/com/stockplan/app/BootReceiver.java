package com.stockplan.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Phone restart ya app update ke baad alarm dobara lagata hai. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Store.repo(context).isEmpty()) {
            Scheduler.scheduleDaily(context);
        }
    }
}
