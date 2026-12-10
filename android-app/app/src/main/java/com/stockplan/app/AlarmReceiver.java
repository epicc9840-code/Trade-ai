package com.stockplan.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

import java.time.LocalDate;

public class AlarmReceiver extends BroadcastReceiver {
    private static final int MAX_RETRY = 4;               // 4 x 5 min = 20 min tak intezaar
    private static final long RETRY_MS = 5 * 60 * 1000L;

    @Override
    public void onReceive(final Context context, Intent intent) {
        final int attempt = intent.getIntExtra("attempt", 0);
        final PendingResult pending = goAsync();
        new Thread(() -> {
            try {
                run(context.getApplicationContext(), attempt);
            } catch (Throwable ignored) {
                // kuch bhi fail ho, receiver band hona chahiye
            } finally {
                pending.finish();
            }
        }).start();
    }

    private static void run(Context ctx, int attempt) {
        // Pehle kal ka alarm lagao, taaki aaj kuch fail ho to bhi kal chale.
        Scheduler.scheduleDaily(ctx);

        if (Store.repo(ctx).isEmpty()) {
            Notifier.show(ctx, "Subah ka plan",
                    "App kholo aur GitHub repo ka naam (username/repo) daalo.");
            return;
        }
        double capital = Store.capital(ctx);
        double risk = Store.risk(ctx);
        try {
            JSONObject r = Report.fetch(Store.repo(ctx));
            boolean fresh = LocalDate.now(Scheduler.IST).toString().equals(r.optString("date"));
            if (!fresh && attempt < MAX_RETRY) {
                // Aaj ki report abhi ready nahi, 5 minute baad dobara.
                Scheduler.setAlarm(ctx, System.currentTimeMillis() + RETRY_MS, attempt + 1);
                return;
            }
            String title = fresh
                    ? "Subah ka plan"
                    : "Purani report (" + r.optString("date") + "), aaj ki nahi bani";
            Notifier.show(ctx, title, Report.summary(r, capital, risk));
        } catch (Exception e) {
            if (attempt < MAX_RETRY) {
                Scheduler.setAlarm(ctx, System.currentTimeMillis() + RETRY_MS, attempt + 1);
            } else {
                Notifier.show(ctx, "Report nahi mili", String.valueOf(e.getMessage()));
            }
        }
    }
}
