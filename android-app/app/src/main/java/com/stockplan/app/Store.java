package com.stockplan.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Phone par saved settings. Capital sirf phone par rehta hai. */
final class Store {
    private Store() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("plan", Context.MODE_PRIVATE);
    }

    static String repo(Context c) {
        return prefs(c).getString("repo", "").trim();
    }

    static double capital(Context c) {
        return num(prefs(c).getString("capital", "50000"), 50000);
    }

    static double risk(Context c) {
        return num(prefs(c).getString("risk", "0.5"), 0.5);
    }

    static int hour(Context c) {
        return prefs(c).getInt("hour", 8);
    }

    static int minute(Context c) {
        return prefs(c).getInt("min", 30);
    }

    private static double num(String s, double fallback) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
