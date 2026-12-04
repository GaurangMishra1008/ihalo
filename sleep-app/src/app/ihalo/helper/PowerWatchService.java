package app.ihalo.helper;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * Fire OS sends the remote's Power key to Amazon's Device Control service (for the TV's IR/CEC),
 * never to apps. That service logs "Received Key name: POWER ... action: 1" on each press, so this
 * service follows that one log tag and puts the stick to sleep when it sees it.
 * Needs READ_LOGS, granted once over adb.
 */
public class PowerWatchService extends Service {
    private static final String TAG = Prefs.TAG;
    private static final String LOG_TAG = "com_amazon_devicecont..";
    /** A press that wakes the stick also gets logged; ignore presses this soon after the screen came on. */
    private static final long WAKE_GRACE_MS = 3000;

    private volatile boolean running;
    private volatile long screenOnAt;
    private Process logcat;
    private SendServer send;
    private final Handler main = new Handler(Looper.getMainLooper());

    private final BroadcastReceiver screenOn = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                AudioOff.disconnectAll(c); // however it went to sleep: power button, screensaver or timeout
                return;
            }
            screenOnAt = SystemClock.elapsedRealtime();
        }
    };

    static void start(Context c) {
        Intent i = new Intent(c, PowerWatchService.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        goForeground();
        IntentFilter screen = new IntentFilter(Intent.ACTION_SCREEN_ON);
        screen.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screenOn, screen);
        screenOnAt = SystemClock.elapsedRealtime();
        send = new SendServer(this);
        send.start();
        if (checkSelfPermission("android.permission.READ_LOGS") != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "READ_LOGS not granted; power button watching is off");
            return;
        }
        running = true;
        new Thread(new Runnable() { public void run() { watch(); } }, "power-watch").start();
    }

    private void goForeground() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel("watch", "Power button", NotificationManager.IMPORTANCE_MIN);
        nm.createNotificationChannel(ch);
        Notification n = new Notification.Builder(this, "watch")
                .setContentTitle("Sleep")
                .setContentText("Power button puts the stick to sleep")
                .setSmallIcon(R.drawable.icon)
                .build();
        startForeground(1, n);
    }

    private void watch() {
        while (running) {
            try {
                // -T 1: start from now, not from old lines. Only the Device Control tag, info level.
                logcat = Runtime.getRuntime().exec(new String[]{
                        "logcat", "-v", "brief", "-b", "main", "-b", "system", "-T", "1",
                        LOG_TAG + ":I", "ActivityManager:I", "*:S"});
                BufferedReader r = new BufferedReader(new InputStreamReader(logcat.getInputStream()));
                String line;
                while (running && (line = r.readLine()) != null) {
                    if (line.contains("Received Key name: POWER") && line.contains("action: 1")) {
                        onPower();
                    } else if (line.contains("Received Key name: APP_KEY_1,") && line.contains("action: 1")) {
                        openApp(Prefs.button(this, "netflix_button")); // the Netflix button
                    } else if (line.contains("Received Key name: APP_KEY_4,") && line.contains("action: 1")) {
                        openApp(Prefs.button(this, "music_button")); // the Amazon Music button
                    } else if (line.contains("START u0") && pending != null) {
                        overtake(line);
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "logcat stopped", e);
            }
            if (logcat != null) logcat.destroy();
            SystemClock.sleep(2000); // logcat ended (rare); start it again
        }
    }

    // What the remote's Netflix and Amazon Music buttons open instead: set by the setup (see Prefs).
    // Not set: the button does what Fire OS does.
    // Fire OS still opens its own page for the button (the Appstore's Netflix page, say) a moment after
    // the press, so the app is brought up twice: once quickly, and again over that page.
    // For a few seconds after a remapped button, anything else Fire OS starts (Netflix itself, which can take
    // several seconds to come up, or the Appstore's page) is covered again with the chosen app.
    private volatile String pending;
    private volatile long pendingAt;
    private int overtakes;
    static final long OVERTAKE_MS = 12000;

    private void overtake(String line) {
        final String pkg = pending;
        if (pkg == null || SystemClock.elapsedRealtime() - pendingAt > OVERTAKE_MS || overtakes >= 4) { pending = null; return; }
        if (line.contains(pkg) || line.contains(getPackageName()) || line.contains("com.fireframe")) return;
        overtakes++;
        Log.i(TAG, "button: covering " + line.replaceAll(".*cmp=([^ }/]+).*", "$1") + " with " + pkg);
        main.postDelayed(new Runnable() { public void run() { launch(pkg); } }, 150);
    }

    private void launch(String pkg) {
        Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) return;
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception e) { Log.w(TAG, "open " + pkg, e); }
    }

    private void openApp(final String pkg) {
        if (pkg == null) return; // not remapped
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && !pm.isInteractive()) return;
        Log.i(TAG, "button: opening " + pkg);
        pending = pkg;
        pendingAt = SystemClock.elapsedRealtime();
        overtakes = 0;
        Runnable go = new Runnable() {
            public void run() {
                Intent i = getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
                if (i == null) i = getPackageManager().getLaunchIntentForPackage(pkg);
                if (i == null) return;
                try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception e) { Log.w(TAG, "open " + pkg, e); }
            }
        };
        main.postDelayed(go, 600);
        main.postDelayed(go, 1800);
    }

    private void onPower() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean awake = pm != null && pm.isInteractive();
        long sinceOn = SystemClock.elapsedRealtime() - screenOnAt;
        if (!awake || sinceOn < WAKE_GRACE_MS) return; // this press woke the stick: keep it awake
        final Context ctx = this;
        main.post(new Runnable() { public void run() { Sleeper.sleep(ctx); } });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        if (send != null) send.stop();
        if (logcat != null) logcat.destroy();
        unregisterReceiver(screenOn);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
