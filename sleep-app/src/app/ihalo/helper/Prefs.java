package app.ihalo.helper;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * The helper's settings, sent by the setup (the iHalo PC app, the AI file or reapply.sh) as extras on
 * an explicit broadcast to BootReceiver:
 *   --es netflix_button <package|off>   what the remote's Netflix button opens instead (default: off, Netflix)
 *   --es music_button <package|off>     the same for the Amazon Music button
 *   --es weather_city <city|off>        the screensaver's weather (default: off, no internet use)
 *   --ez release_admin true             gives up device admin, so the app can be uninstalled
 *                                       (Fire OS refuses "dpm remove-active-admin" from adb)
 * Nothing personal is built in: without these, the buttons and the screensaver behave as Fire OS's do.
 */
final class Prefs {
    static final String TAG = "iHaloHelper";
    private Prefs() {}

    static SharedPreferences get(Context c) { return c.getSharedPreferences("helper", Context.MODE_PRIVATE); }

    static String button(Context c, String key) { return get(c).getString(key, null); }

    /** Saves whichever settings the intent carries. A city is looked up (Open-Meteo) on a background thread. */
    static void apply(final Context c, android.content.Intent i) {
        if (i.getBooleanExtra("release_admin", false)) {
            android.app.admin.DevicePolicyManager dpm =
                    (android.app.admin.DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
            java.util.List<android.content.ComponentName> admins = dpm.getActiveAdmins();
            if (admins != null) for (android.content.ComponentName a : admins) {
                if (a.getPackageName().equals(c.getPackageName())) { // ours, under any class name an older version used
                    dpm.removeActiveAdmin(a);
                    Log.i(TAG, "device admin released: " + a.flattenToShortString());
                }
            }
            return;
        }
        SharedPreferences.Editor e = get(c).edit();
        for (String key : new String[] {"netflix_button", "music_button"}) {
            String v = i.getStringExtra(key);
            if (v == null) continue;
            v = v.trim();
            if (v.isEmpty() || v.equals("off")) e.remove(key); else e.putString(key, v);
            Log.i(TAG, "setting " + key + " = " + v);
        }
        e.apply();
        final String city = i.getStringExtra("weather_city");
        if (city == null) return;
        if (city.trim().isEmpty() || city.trim().equals("off")) {
            get(c).edit().remove("city").remove("lat").remove("lon").apply();
            return;
        }
        new Thread(new Runnable() {
            public void run() { geocode(c, city.trim()); }
        }, "geocode").start();
    }

    private static void geocode(Context c, String city) {
        try {
            URL u = new URL("https://geocoding-api.open-meteo.com/v1/search?count=1&name=" + URLEncoder.encode(city, "UTF-8"));
            HttpURLConnection h = (HttpURLConnection) u.openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(8000);
            StringBuilder sb = new StringBuilder();
            try (InputStream in = h.getInputStream()) {
                byte[] b = new byte[4096];
                for (int n; (n = in.read(b)) > 0; ) sb.append(new String(b, 0, n, "UTF-8"));
            }
            JSONArray r = new JSONObject(sb.toString()).optJSONArray("results");
            if (r == null || r.length() == 0) { Log.w(TAG, "city not found: " + city); return; }
            JSONObject p = r.getJSONObject(0);
            get(c).edit().putString("city", p.getString("name"))
                    .putString("lat", String.valueOf(p.getDouble("latitude")))
                    .putString("lon", String.valueOf(p.getDouble("longitude"))).apply();
            Log.i(TAG, "weather city: " + p.getString("name"));
        } catch (Exception e) {
            Log.w(TAG, "city lookup failed", e);
        }
    }
}
