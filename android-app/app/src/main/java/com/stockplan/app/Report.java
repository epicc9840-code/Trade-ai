package com.stockplan.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/** GitHub se reports/latest.json laata hai aur tumhare capital se quantity nikalta hai. */
final class Report {
    static final String RS = "\u20B9";

    private Report() {}

    static JSONObject fetch(String repo) throws Exception {
        repo = repo.trim();
        if (!repo.matches("[A-Za-z0-9._-]+/[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("Repo ka naam 'username/repo' jaisa likho");
        }
        Exception last = null;
        for (String branch : new String[]{"main", "master"}) {
            try {
                String url = "https://raw.githubusercontent.com/" + repo + "/" + branch
                        + "/reports/latest.json";
                return new JSONObject(get(url));
            } catch (Exception e) {
                last = e;
            }
        }
        throw last;
    }

    private static String get(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);
        c.setRequestProperty("Cache-Control", "no-cache");
        try {
            int code = c.getResponseCode();
            if (code != 200) {
                throw new IOException("HTTP " + code
                        + " (repo public hai? naam sahi hai? report ban chuki hai?)");
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = r.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    /** Python ke build_trade jaisa hi hisaab: risk se quantity, aur capital se cap. */
    static long qty(double capital, double riskPct, int n, double entry, double stop) {
        if (!(entry > 0) || !(stop > 0) || n < 1) {
            return 0;
        }
        long byRisk = (long) Math.floor(capital * riskPct / 100.0 / stop);
        long byCapital = (long) Math.floor((capital / n) / entry);
        return Math.min(byRisk, byCapital);
    }

    private static String err(JSONObject r) {
        return r.isNull("error") ? "" : r.optString("error", "");
    }

    /** Notification ke liye chhota text. */
    static String summary(JSONObject r, double capital, double riskPct) {
        JSONArray ideas = r.optJSONArray("ideas");
        int n = ideas == null ? 0 : ideas.length();
        if (n == 0) {
            String e = err(r);
            return e.isEmpty()
                    ? "Aaj koi clear idea nahi. Na trade karna bhi ek faisla hai."
                    : "AI analysis fail hua: " + e;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            JSONObject t = ideas.optJSONObject(i);
            if (t == null) {
                continue;
            }
            long q = qty(capital, riskPct, n, t.optDouble("entry"), t.optDouble("stop_dist"));
            sb.append(t.optString("side")).append(' ').append(t.optString("symbol"));
            if (q < 1) {
                sb.append(": capital kam hai");
            } else {
                sb.append(String.format(Locale.US, " @%.2f | SL %.2f | T %.2f | Qty %d",
                        t.optDouble("entry"), t.optDouble("sl"), t.optDouble("target"), q));
            }
            sb.append('\n');
        }
        return sb.toString().trim();
    }

    /** App ke andar poori report. */
    static String render(JSONObject r, double capital, double riskPct) {
        StringBuilder sb = new StringBuilder();
        sb.append("Subah ka plan: ").append(r.optString("date", "?")).append("\n");

        String view = r.optString("market_view", "");
        if (!view.isEmpty()) {
            sb.append("\n").append(view).append("\n");
        }
        JSONObject mk = r.optJSONObject("market");
        if (mk != null) {
            sb.append("\n");
            for (String k : new String[]{"Nifty 50", "Bank Nifty", "India VIX"}) {
                JSONObject m = mk.optJSONObject(k);
                if (m != null) {
                    sb.append(String.format(Locale.US, "%s: %,.1f (%+.2f%%)\n",
                            k, m.optDouble("close"), m.optDouble("chg_pct")));
                }
            }
        }
        sb.append("\n");

        String e = err(r);
        if (!e.isEmpty()) {
            sb.append("AI analysis fail hua: ").append(e).append("\n\n");
        }

        JSONArray ideas = r.optJSONArray("ideas");
        int n = ideas == null ? 0 : ideas.length();
        if (n == 0) {
            sb.append("Aaj koi clear idea nahi. Na trade karna bhi ek faisla hai.\n");
        }
        double totalLoss = 0;
        for (int i = 0; i < n; i++) {
            JSONObject t = ideas.optJSONObject(i);
            if (t == null) {
                continue;
            }
            double entry = t.optDouble("entry");
            double stop = t.optDouble("stop_dist");
            double tdist = t.optDouble("target_dist");
            long q = qty(capital, riskPct, n, entry, stop);

            sb.append(i + 1).append(". ").append(t.optString("side")).append(' ')
                    .append(t.optString("symbol"))
                    .append(" (").append(t.optString("confidence")).append(")\n");
            if (q < 1) {
                sb.append("   Capital kam hai, 1 share bhi risk limit mein nahi aata.\n");
            } else {
                sb.append(String.format(Locale.US, "   Entry ~%s%.2f | SL %s%.2f | Target %s%.2f\n",
                        RS, entry, RS, t.optDouble("sl"), RS, t.optDouble("target")));
                sb.append(String.format(Locale.US, "   Qty %d | Amount %s%,.0f\n", q, RS, q * entry));
                sb.append(String.format(Locale.US,
                        "   SL lage to loss ~%s%,.0f | target lage to gain ~%s%,.0f\n",
                        RS, q * stop, RS, q * tdist));
                sb.append(String.format(Locale.US,
                        "   Skip karo agar open entry se \u00B1%s%.2f se zyada door ho\n",
                        RS, t.optDouble("skip_band")));
                totalLoss += q * stop;
            }
            String why = t.optString("reason", "");
            if (!why.isEmpty()) {
                sb.append("   Wajah: ").append(why).append("\n");
            }
            sb.append("\n");
        }
        if (totalLoss > 0) {
            sb.append(String.format(Locale.US,
                    "Sabhi SL lage to kul loss ~%s%,.0f (capital ka %.1f%%)\n",
                    RS, totalLoss, totalLoss / capital * 100));
        }
        sb.append("Entry 9:15 ke baad live price dekh kar lo. Sab trade 3:15 tak band karo.\n");
        sb.append("Aaj market holiday ho to is report ko ignore karo.\n");
        sb.append("Yeh research plan hai, financial salah nahi.\n");
        return sb.toString();
    }
}
