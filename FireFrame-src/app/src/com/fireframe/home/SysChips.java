package com.fireframe.home;

import android.app.ActivityManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.TrafficStats;
import android.net.wifi.WifiManager;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Locale;

// FireFrame Custom: a row of small chips under the weather. Wi-Fi data used today and the download speed
// right now, free memory and storage, and the address to send links to from a phone (the Sleep app's
// little web page). Refreshed every few seconds while the home screen is up.
// The last chip, "Use mobile as remote", can be selected: a glass bubble above it says how to open the remote.
final class SysChips {
    static final long EVERY_MS = 3000;
    static final int SEND_PORT = 8095;
    static final int MINT = 0xFF8FE3CF;
    static final int BUBBLE_W = 860, QR = 210;

    final HomeScreen s;
    final LinearLayout row;
    final TextView net, mem, send;
    final GradientDrawable sendBg;
    final GlassView bubble;
    TextView step3;
    QrView qr;
    String shownIp;
    long lastRx = -1, lastAt;

    final Runnable tick = new Runnable() {
        @Override public void run() {
            update();
            s.postDelayed(this, EVERY_MS);
        }
    };

    SysChips(HomeScreen s) {
        this.s = s;
        row = new LinearLayout(s.ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        net = chip();
        mem = chip();
        send = chip();
        sendBg = (GradientDrawable) send.getBackground();
        send.setText("📱  Use mobile as remote");
        send.setFocusable(true);
        send.setClickable(true);
        send.setId(View.generateViewId());
        send.setNextFocusUpId(send.getId());
        send.setOnFocusChangeListener((v, has) -> {
            sendBg.setColor(has ? 0xF2FFFFFF : 0x24FFFFFF);
            send.setTextColor(has ? 0xFF111315 : 0xFFFFFFFF);
            send.setAlpha(has ? 1f : 0.9f);
            if (has) showBubble(); else hideBubble();
        });
        row.addView(net, lp(false));
        row.addView(mem, lp(true));
        row.addView(send, lp(true));
        s.base.addView(row, s.at(240, 716, -2, -2));
        bubble = buildBubble();
        bubble.setVisibility(View.INVISIBLE); // laid out already, so its height is known the first time
        bubble.setAlpha(0);
        s.base.addView(bubble, s.at(0, 0, BUBBLE_W, -2));
    }

    // Focuses the chip if the focused dock tile sits under it (give or take a tile's width).
    boolean upToChip(View focused) {
        if (focused == null || focused.getParent() != s.dockRow || send.getVisibility() != View.VISIBLE) return false;
        int[] a = new int[2], b = new int[2];
        focused.getLocationOnScreen(a);
        send.getLocationOnScreen(b);
        int slack = s.px(140);
        boolean under = a[0] + focused.getWidth() > b[0] - slack && a[0] < b[0] + send.getWidth() + slack;
        return under && send.requestFocus();
    }

    // Apple-style floating card: frosted glass, a title and three numbered steps.
    GlassView buildBubble() {
        GlassView g = new GlassView(s, 36, 0xA6121416);
        LinearLayout box = new LinearLayout(s.ctx); // the steps on the left, the QR code on the right
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(s.px(36), s.px(30), s.px(30), s.px(30));
        LinearLayout col = new LinearLayout(s.ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(s.ctx);
        s.style(title, 30, s.semibold);
        title.setText("Use your phone as a remote");
        col.addView(title);
        TextView sub = new TextView(s.ctx);
        s.style(sub, 19, s.medium);
        sub.setAlpha(0.6f);
        sub.setText("Sleep, mute, pause, arrows and apps, from any phone.");
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2);
        sl.topMargin = s.px(8);
        sl.bottomMargin = s.px(14);
        col.addView(sub, sl);
        col.addView(step(1, "Connect your phone to the same Wi-Fi as this TV"));
        col.addView(step(2, "Scan this code with the phone camera"));
        LinearLayout third = step(3, "");
        step3 = (TextView) third.getChildAt(1);
        col.addView(third);
        TextView tip = new TextView(s.ctx);
        s.style(tip, 17, s.medium);
        tip.setAlpha(0.5f);
        tip.setText("Tip: add it to your phone's home screen to open it like an app.");
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
        tl.topMargin = s.px(16);
        col.addView(tip, tl);
        box.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        qr = new QrView(s.ctx, s.px(18));
        LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(s.px(QR), s.px(QR));
        ql.leftMargin = s.px(28);
        box.addView(qr, ql);
        g.addView(box);
        return g;
    }

    LinearLayout step(int n, String text) {
        LinearLayout r = new LinearLayout(s.ctx);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView num = new TextView(s.ctx);
        s.style(num, 18, s.semibold);
        num.setTextColor(0xFF111315);
        num.setGravity(Gravity.CENTER);
        num.setText(String.valueOf(n));
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(MINT);
        num.setBackground(dot);
        r.addView(num, new LinearLayout.LayoutParams(s.px(34), s.px(34)));
        TextView t = new TextView(s.ctx);
        s.style(t, 21, s.medium);
        t.setText(text);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1);
        tl.leftMargin = s.px(16);
        r.addView(t, tl);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = s.px(12);
        r.setLayoutParams(rl);
        return r;
    }

    void setStep3(String ip) {
        SpannableStringBuilder b = new SpannableStringBuilder("Or open Chrome or Safari and go to  ");
        qr.setText(ip == null ? null : "http://" + ip + ":" + SEND_PORT);
        if (ip == null) {
            b.append("(connect the TV to Wi-Fi first)");
        } else {
            int at = b.length();
            b.append("http://").append(ip).append(":").append(String.valueOf(SEND_PORT));
            b.setSpan(new ForegroundColorSpan(MINT), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        step3.setText(b);
    }

    void showBubble() {
        String ip = ip();
        setStep3(ip);
        // Centred over the chip, kept on screen, sitting just above the chip row.
        float chipX = row.getX() + send.getX() + send.getWidth() / 2f;
        float x = Math.max(s.px(40), Math.min(s.screenW - s.px(40) - s.px(BUBBLE_W), chipX - s.px(BUBBLE_W) / 2f));
        bubble.setX(x);
        // setY works through translationY, which the animation also moves: animate to the target instead of 0.
        float target = row.getY() - s.px(22) - bubble.getHeight() - bubble.getTop();
        bubble.setPivotX(chipX - x);
        bubble.setPivotY(bubble.getHeight());
        bubble.setVisibility(View.VISIBLE);
        bubble.animate().cancel();
        bubble.setScaleX(0.92f);
        bubble.setScaleY(0.92f);
        bubble.setTranslationY(target + s.px(14));
        bubble.animate().alpha(1).scaleX(1).scaleY(1).translationY(target).setDuration(260)
                .setInterpolator(new DecelerateInterpolator(2f)).withEndAction(null).start();
        bubble.invalidate();
    }

    void hideBubble() {
        bubble.animate().cancel();
        bubble.animate().alpha(0).scaleX(0.96f).scaleY(0.96f).translationYBy(s.px(8)).setDuration(140)
                .withEndAction(() -> bubble.setVisibility(View.INVISIBLE)).start();
    }

    LinearLayout.LayoutParams lp(boolean gap) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
        if (gap) l.leftMargin = s.px(12);
        return l;
    }

    TextView chip() {
        TextView t = new TextView(s.ctx);
        s.style(t, 19, s.medium);
        t.setAlpha(0.9f);
        t.setPadding(s.px(16), s.px(8), s.px(16), s.px(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x24FFFFFF);
        bg.setCornerRadius(s.px(999));
        t.setBackground(bg);
        return t;
    }

    void start() {
        s.removeCallbacks(tick);
        lastRx = -1;
        s.post(tick);
    }

    void stop() { s.removeCallbacks(tick); }

    void update() {
        // Download speed: bytes received since the last look.
        long rx = TrafficStats.getTotalRxBytes(), now = SystemClock.elapsedRealtime();
        String speed = "";
        if (lastRx >= 0 && rx >= lastRx && now > lastAt) {
            double bps = (rx - lastRx) * 1000.0 / (now - lastAt);
            speed = "  ·  ↓ " + rate(bps);
        }
        lastRx = rx;
        lastAt = now;
        String today = todayWifi();
        net.setText((today == null ? "Wi-Fi since restart " + size(rx + TrafficStats.getTotalTxBytes()) : "Wi-Fi today " + today) + speed);

        ActivityManager am = (ActivityManager) s.ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        mem.setText("RAM " + (mi.availMem >> 20) + " MB free  ·  Storage " + size(fs.getAvailableBytes()) + " free");

        String ip = send.hasFocus() ? ip() : null;
        send.setVisibility(s.hasHelper() ? android.view.View.VISIBLE : android.view.View.GONE); // the helper serves the page
        if (send.hasFocus() && step3 != null) setStep3(ip); // the address changed while the bubble is up
    }

    // Wi-Fi data in and out since midnight, or null without usage access (then: since restart).
    String todayWifi() {
        try {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, 0);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            NetworkStatsManager nsm = (NetworkStatsManager) s.ctx.getSystemService(Context.NETWORK_STATS_SERVICE);
            NetworkStats.Bucket b = nsm.querySummaryForDevice(ConnectivityManager.TYPE_WIFI, "", c.getTimeInMillis(), System.currentTimeMillis());
            if (b == null) return null;
            return size(b.getRxBytes() + b.getTxBytes());
        } catch (Exception e) {
            return null;
        }
    }

    String ip() {
        if (HomeScreen.demo) return "192.168.1.50"; // an example address, for videos
        try {
            WifiManager wm = (WifiManager) s.ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            int a = wm.getConnectionInfo().getIpAddress();
            if (a == 0) return null;
            return String.format(Locale.ROOT, "%d.%d.%d.%d", a & 255, (a >> 8) & 255, (a >> 16) & 255, (a >> 24) & 255);
        } catch (Exception e) {
            return null;
        }
    }

    static String size(long b) {
        if (b >= 1L << 30) return String.format(Locale.ROOT, "%.1f GB", b / (double) (1L << 30));
        return (b >> 20) + " MB";
    }

    static String rate(double bps) {
        if (bps >= 1 << 20) return String.format(Locale.ROOT, "%.1f MB/s", bps / (1 << 20));
        return Math.round(bps / 1024) + " KB/s";
    }
}
