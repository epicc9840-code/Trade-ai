package com.stockplan.app;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class MainActivity extends Activity {
    private EditText repo;
    private EditText capital;
    private EditText risk;
    private EditText time;
    private TextView out;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Subah ka Plan");
        title.setTextSize(24);
        root.addView(title);

        int number = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
        repo = field(root, "GitHub repo (username/repo)", Store.repo(this),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        capital = field(root, "Capital (" + Report.RS + ")", clean(Store.capital(this)), number);
        risk = field(root, "Risk per trade (% of capital)", clean(Store.risk(this)), number);
        time = field(root, "Notification time (HH:MM, IST, Mon-Fri)",
                String.format(Locale.US, "%02d:%02d", Store.hour(this), Store.minute(this)),
                InputType.TYPE_CLASS_TEXT);

        button(root, "Save", v -> {
            if (save()) {
                toast("Saved. Agli notification: " + nextText());
            }
        });
        button(root, "Report abhi dekho", v -> load(false));
        button(root, "Notification test", v -> load(true));

        out = new TextView(this);
        out.setTextIsSelectable(true);
        out.setPadding(0, dp(16), 0, 0);
        root.addView(out);

        setContentView(scroll);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        if (!Store.repo(this).isEmpty()) {
            Scheduler.scheduleDaily(this);
        }
    }

    private boolean save() {
        String r = repo.getText().toString().trim();
        if (!r.matches("[A-Za-z0-9._-]+/[A-Za-z0-9._-]+")) {
            toast("Repo 'username/repo' jaisa likho");
            return false;
        }
        double cap;
        double rk;
        try {
            cap = Double.parseDouble(capital.getText().toString().trim());
            rk = Double.parseDouble(risk.getText().toString().trim());
        } catch (NumberFormatException e) {
            toast("Capital aur risk number mein likho");
            return false;
        }
        if (cap <= 0) {
            toast("Capital 0 se zyada hona chahiye");
            return false;
        }
        if (rk <= 0 || rk > 5) {
            toast("Risk 0 se zyada aur 5% se kam rakho");
            return false;
        }
        int h;
        int m;
        try {
            String[] parts = time.getText().toString().trim().split(":");
            h = Integer.parseInt(parts[0].trim());
            m = Integer.parseInt(parts[1].trim());
        } catch (Exception e) {
            toast("Time HH:MM mein likho, jaise 08:30");
            return false;
        }
        if (h < 0 || h > 23 || m < 0 || m > 59) {
            toast("Time sahi nahi hai (00:00 se 23:59)");
            return false;
        }
        Store.prefs(this).edit()
                .putString("repo", r)
                .putString("capital", clean(cap))
                .putString("risk", clean(rk))
                .putInt("hour", h)
                .putInt("min", m)
                .apply();
        Scheduler.scheduleDaily(this);
        return true;
    }

    private void load(final boolean notify) {
        if (!save()) {
            return;
        }
        out.setText("Report la raha hu...");
        final double cap = Store.capital(this);
        final double rk = Store.risk(this);
        final String repoName = Store.repo(this);
        new Thread(() -> {
            String text;
            try {
                JSONObject r = Report.fetch(repoName);
                text = Report.render(r, cap, rk);
                if (notify) {
                    Notifier.show(getApplicationContext(), "Subah ka plan (test)",
                            Report.summary(r, cap, rk));
                }
            } catch (Exception e) {
                text = "Report nahi mili: " + e.getMessage();
            }
            final String shown = text;
            runOnUiThread(() -> out.setText(shown));
        }).start();
    }

    private EditText field(LinearLayout root, String label, String value, int type) {
        TextView l = new TextView(this);
        l.setText(label);
        l.setPadding(0, dp(12), 0, 0);
        root.addView(l);
        EditText e = new EditText(this);
        e.setText(value);
        e.setInputType(type);
        e.setSingleLine(true);
        root.addView(e);
        return e;
    }

    private void button(LinearLayout root, String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(l);
        root.addView(b);
    }

    private static String clean(double d) {
        return d == Math.floor(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private String nextText() {
        return Scheduler.nextRun(this).format(DateTimeFormatter.ofPattern("EEE dd MMM HH:mm", Locale.US));
    }
}
