package app.ihalo.helper;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.AudioManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The browser remote's buttons. Sleep, mute, playback and volume are done here. Home, Back, the arrows
 * and OK need an accessibility service, so they go to the home screen's (com.fireframe.home.Remote in iHalo Home / FireFrame+),
 * which only takes them from apps signed with the same key.
 */
final class RemoteKeys {
    // The home screens that take the remote's keys: the public iHalo Home, or a FireFrame+ build.
    static final String[] LAUNCHERS = {"app.ihalo.home", "com.fireframe.custom"};
    // System screens that show up as apps but aren't worth a button.
    static final Set<String> HIDDEN = new HashSet<>(java.util.Arrays.asList(
            "com.android.providers.downloads.ui", "com.amazon.ftv.profilepicker", "com.amazon.firetv.troubleshooting",
            "com.amazon.tv.launcher", "com.amazon.ssm", "com.android.settings", "com.amazon.tv.settings.v2"));
    private final Context c;
    private final AudioManager audio;

    RemoteKeys(Context c) {
        this.c = c;
        audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
    }

    boolean key(String k) {
        if (k == null) return false;
        Log.i(SendServer.TAG, "remote: " + k);
        switch (k) {
            case "sleep": return Sleeper.sleep(c);
            case "mute": audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI); return true;
            case "volup": audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI); return true;
            case "voldown": audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); return true;
            case "play": return media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
            case "pause": return media(KeyEvent.KEYCODE_MEDIA_PAUSE);
            case "ff": return media(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD);
            case "rew": return media(KeyEvent.KEYCODE_MEDIA_REWIND);
            case "home": case "back": case "up": case "down": case "left": case "right": case "ok":
                return toFireFrame(new Intent().putExtra("key", k));
            default: return false;
        }
    }

    // Media keys go to whichever app is playing, like the remote's own play button.
    private boolean media(int code) {
        long t = SystemClock.uptimeMillis();
        audio.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0));
        audio.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0));
        return true;
    }

    private boolean toFireFrame(Intent i) {
        String home = launcher();
        if (home == null) return false;
        c.sendBroadcast(i.setAction("com.fireframe.home.REMOTE").setPackage(home));
        return true;
    }

    private String launcher() {
        for (String p : LAUNCHERS) {
            try { c.getPackageManager().getPackageInfo(p, 0); return p; } catch (PackageManager.NameNotFoundException ignored) {}
        }
        return null;
    }

    boolean open(String pkg) {
        if (pkg == null) return false;
        PackageManager pm = c.getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        if (i == null) return false;
        try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (Exception e) { return false; }
    }

    // The apps on the TV, as [{"p":package,"n":name}], sorted by name.
    String apps() {
        PackageManager pm = c.getPackageManager();
        List<ResolveInfo> found = new ArrayList<>(pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0));
        found.addAll(pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0));
        Set<String> seen = new HashSet<>();
        List<String[]> apps = new ArrayList<>();
        for (ResolveInfo r : found) {
            String p = r.activityInfo.packageName;
            if (!seen.add(p) || p.equals(c.getPackageName()) || java.util.Arrays.asList(LAUNCHERS).contains(p) || HIDDEN.contains(p)) continue;
            apps.add(new String[] {p, String.valueOf(r.loadLabel(pm))});
        }
        Collections.sort(apps, new java.util.Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) { return a[1].compareToIgnoreCase(b[1]); }
        });
        StringBuilder sb = new StringBuilder("[");
        for (String[] a : apps) {
            if (sb.length() > 1) sb.append(',');
            sb.append("{\"p\":\"").append(json(a[0])).append("\",\"n\":\"").append(json(a[1])).append("\"}");
        }
        return sb.append(']').toString();
    }

    private static String json(String s) {
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) {
            if (ch == '"' || ch == '\\') sb.append('\\').append(ch);
            else if (ch < 0x20) sb.append(' ');
            else sb.append(ch);
        }
        return sb.toString();
    }
}
