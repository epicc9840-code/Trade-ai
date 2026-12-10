package com.stockplan.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZonedDateTime;

final class Scheduler {
    static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private Scheduler() {}

    /** Agla Mon-Fri ka chuna hua samay (IST). */
    static ZonedDateTime nextRun(Context c) {
        ZonedDateTime now = ZonedDateTime.now(IST);
        ZonedDateTime t = now.withHour(Store.hour(c)).withMinute(Store.minute(c))
                .withSecond(0).withNano(0);
        if (!t.isAfter(now)) {
            t = t.plusDays(1);
        }
        while (t.getDayOfWeek() == DayOfWeek.SATURDAY || t.getDayOfWeek() == DayOfWeek.SUNDAY) {
            t = t.plusDays(1);
        }
        return t;
    }

    static ZonedDateTime scheduleDaily(Context c) {
        ZonedDateTime t = nextRun(c);
        setAlarm(c, t.toInstant().toEpochMilli(), 0);
        return t;
    }

    static void setAlarm(Context c, long whenMs, int attempt) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(c, AlarmReceiver.class).putExtra("attempt", attempt);
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi);
        }
    }
}
