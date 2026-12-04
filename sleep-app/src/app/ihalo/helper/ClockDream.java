package app.ihalo.helper;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * The screensaver: after 10 idle minutes a big clock with the date and the weather (if a city is set, see Prefs), in the home
 * screen's style. It moves a little every minute so nothing stays burnt into the monitor, and after
 * three minutes it puts the stick to sleep. Any button on the remote ends it.
 */
public class ClockDream extends DreamService {
    static final long SLEEP_AFTER_MS = 3 * 60 * 1000L;
    static final int MINT = 0xFF8FE3CF;
    // Open-Meteo (free, no account). Only the city's coordinates are sent, and only if a city is set.
    static final String WEATHER_URL = "https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code&latitude=%s&longitude=%s";

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private LinearLayout box;
    private TextView hh, mm, day, date, weather;
    private float k; // 1920x1080 layout, scaled to the real screen

    private final Runnable tick = new Runnable() {
        public void run() {
            update();
            h.postDelayed(this, 60000 - System.currentTimeMillis() % 60000);
        }
    };

    private final Runnable sleep = new Runnable() {
        public void run() {
            Sleeper.sleep(ClockDream.this);
            finish();
        }
    };

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        k = getResources().getDisplayMetrics().widthPixels / 1920f;

        FrameLayout root = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {0xFF0F2E29, 0xFF07090C, 0xFF16181F});
        root.setBackground(bg);

        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout nums = new LinearLayout(this);
        nums.setOrientation(LinearLayout.VERTICAL);
        Typeface heavy = Typeface.create("sans-serif-black", Typeface.NORMAL);
        hh = text(240, heavy, Color.WHITE);
        mm = text(240, heavy, MINT);
        nums.addView(hh);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
        mlp.topMargin = px(-70);
        nums.addView(mm, mlp);
        box.addView(nums);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        day = text(56, medium, Color.WHITE);
        date = text(34, Typeface.DEFAULT, 0xEEFFFFFF);
        weather = text(30, Typeface.DEFAULT, 0xBBFFFFFF);
        col.addView(day);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
        dlp.topMargin = px(10);
        col.addView(date, dlp);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-2, -2);
        wlp.topMargin = px(14);
        col.addView(weather, wlp);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
        clp.leftMargin = px(56);
        box.addView(col, clp);

        root.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT));
        setContentView(root);
        fetchWeather();
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        h.post(tick);
        h.postDelayed(sleep, SLEEP_AFTER_MS);
    }

    @Override
    public void onDreamingStopped() {
        h.removeCallbacks(tick);
        h.removeCallbacks(sleep);
        super.onDreamingStopped();
    }

    private TextView text(float size, Typeface face, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size));
        t.setTypeface(face);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setSingleLine();
        return t;
    }

    private int px(float v) { return Math.round(v * k); }

    private void update() {
        Date now = new Date();
        boolean h24 = android.text.format.DateFormat.is24HourFormat(this);
        hh.setText(new SimpleDateFormat(h24 ? "HH" : "hh", Locale.getDefault()).format(now));
        mm.setText(new SimpleDateFormat("mm", Locale.getDefault()).format(now));
        day.setText(new SimpleDateFormat("EEEE", Locale.getDefault()).format(now));
        date.setText(new SimpleDateFormat("d MMMM", Locale.getDefault()).format(now));
        // A new spot each minute, inside the middle of the screen.
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) box.getLayoutParams();
        lp.leftMargin = px(160 + rnd.nextInt(700));
        lp.topMargin = px(140 + rnd.nextInt(380));
        box.setLayoutParams(lp);
    }

    private void fetchWeather() {
        final android.content.SharedPreferences p = Prefs.get(this);
        final String lat = p.getString("lat", null), lon = p.getString("lon", null), city = p.getString("city", "");
        if (lat == null || lon == null) return; // no city set: clock only
        new Thread(new Runnable() {
            public void run() {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(String.format(Locale.ROOT, WEATHER_URL, lat, lon)).openConnection();
                    c.setConnectTimeout(8000);
                    c.setReadTimeout(8000);
                    StringBuilder sb = new StringBuilder();
                    try (InputStream in = c.getInputStream()) {
                        byte[] b = new byte[4096];
                        for (int n; (n = in.read(b)) > 0; ) sb.append(new String(b, 0, n, "UTF-8"));
                    }
                    JSONObject cur = new JSONObject(sb.toString()).getJSONObject("current");
                    final String line = describe(cur.getInt("weather_code")) + " · " + Math.round(cur.getDouble("temperature_2m")) + "°C · " + city;
                    h.post(new Runnable() { public void run() { weather.setText(line); } });
                } catch (Exception ignored) {
                    // offline: the clock shows without the weather
                }
            }
        }, "weather").start();
    }

    static String describe(int code) {
        if (code == 0) return "Clear";
        if (code <= 2) return "Partly cloudy";
        if (code == 3) return "Cloudy";
        if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 67) return "Rain";
        if (code >= 71 && code <= 77) return "Snow";
        if (code >= 80 && code <= 82) return "Showers";
        if (code >= 95) return "Thunderstorm";
        return "Weather";
    }
}
