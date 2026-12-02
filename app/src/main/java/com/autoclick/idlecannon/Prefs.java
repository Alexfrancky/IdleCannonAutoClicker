package com.autoclick.idlecannon;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final String DEFAULT_PKG = "com.resurrectedstudio.idlecannon";
    static final int MIN_INTERVAL = 350;   // takeScreenshot() est limité à ~1 capture / 333 ms
    static final int MAX_INTERVAL = 5000;
    static final int DEFAULT_INTERVAL = 400;

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("cfg", Context.MODE_PRIVATE);
    }

    static boolean isEnabled(Context c, String key) {
        return sp(c).getBoolean("t_" + key, true);
    }

    static void setEnabled(Context c, String key, boolean v) {
        sp(c).edit().putBoolean("t_" + key, v).apply();
    }

    static boolean[] enabledArray(Context c) {
        PickupDetector.Target[] t = PickupDetector.TARGETS;
        boolean[] out = new boolean[t.length];
        for (int i = 0; i < t.length; i++) {
            out[i] = isEnabled(c, t[i].key);
        }
        return out;
    }

    static String pkg(Context c) {
        return sp(c).getString("pkg", DEFAULT_PKG);
    }

    static void setPkg(Context c, String v) {
        sp(c).edit().putString("pkg", v.trim()).apply();
    }

    static int interval(Context c) {
        int v = sp(c).getInt("interval", DEFAULT_INTERVAL);
        return Math.max(MIN_INTERVAL, Math.min(MAX_INTERVAL, v));
    }

    static void setInterval(Context c, int v) {
        sp(c).edit().putInt("interval", Math.max(MIN_INTERVAL, Math.min(MAX_INTERVAL, v))).apply();
    }
}
