package app.ihalo.helper;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * "Send to TV": a tiny web page on the home Wi-Fi at http://<stick>:8095. Paste a link on the phone,
 * press Send, and the stick opens it: YouTube links in TizenTube (else the YouTube app), JioHotstar
 * links in JioHotstar, anything else in Silk (else whatever app takes it). Only http and https links.
 * The page itself is a phone remote (see RemoteKeys): sleep, mute, playback, volume, arrows, apps.
 * Links can still be sent with /send?url=… (the page no longer has a box for it).
 */
final class SendServer implements Runnable {
    static final int PORT = 8095;
    static final String TAG = Prefs.TAG;
    static final String BROWSER = "com.amazon.cloud9"; // Silk
    static final String TIZENTUBE = "io.gh.reisxd.tizentube.cobalt";
    private final Context c;
    private final RemoteKeys remote;
    private volatile ServerSocket server;

    SendServer(Context c) { this.c = c.getApplicationContext(); remote = new RemoteKeys(this.c); }

    void start() { new Thread(this, "send-to-tv").start(); }

    void stop() {
        try { if (server != null) server.close(); } catch (Exception ignored) {}
    }

    @Override public void run() {
        try (ServerSocket ss = new ServerSocket(PORT)) {
            server = ss;
            while (!ss.isClosed()) {
                try (Socket s = ss.accept()) {
                    s.setSoTimeout(5000);
                    handle(s);
                } catch (Exception e) {
                    if (ss.isClosed()) break;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "send-to-tv server", e);
        }
    }

    private void handle(Socket s) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        String first = in.readLine();
        if (first == null) return;
        String[] parts = first.split(" ");
        String method = parts[0], path = parts.length > 1 ? parts[1] : "/";
        int length = 0;
        boolean fromPage = false; // the X-Remote header: other websites can't send it without our OK (CORS), which we never give
        for (String h; (h = in.readLine()) != null && h.length() > 0; ) {
            String lower = h.toLowerCase();
            if (lower.startsWith("content-length:")) length = Math.min(8192, Integer.parseInt(h.substring(15).trim()));
            if (lower.startsWith("x-remote:")) fromPage = true;
        }
        String body = null;
        if ("POST".equals(method)) {
            char[] buf = new char[length];
            int n = 0;
            while (n < length) { int r = in.read(buf, n, length - n); if (r < 0) break; n += r; }
            body = new String(buf, 0, n);
        }
        String route = path.contains("?") ? path.substring(0, path.indexOf('?')) : path;
        String query = path.contains("?") ? path.substring(path.indexOf('?') + 1) : null;
        OutputStream out = s.getOutputStream();
        // The remote's buttons. Only the remote page itself can press them (see fromPage).
        if (route.startsWith("/api/")) {
            if (!fromPage) { reply(out, "403 Forbidden", "text/plain", "Use the remote page"); return; }
            switch (route) {
                case "/api/key": reply(out, "200 OK", "text/plain", remote.key(param(query, "k")) ? "ok" : "no"); return;
                case "/api/open": reply(out, "200 OK", "text/plain", remote.open(param(query, "p")) ? "ok" : "no"); return;
                case "/api/apps": reply(out, "200 OK", "application/json", remote.apps()); return;
                default: reply(out, "404 Not Found", "text/plain", "?"); return;
            }
        }
        String note = null;
        if (route.equals("/send")) {
            String q = body != null ? body : query, url = q == null ? null : param(q, "url");
            note = open(url == null ? null : url.trim()) ? "Opened on the TV" : "That isn't an http or https link";
        }
        reply(out, "200 OK", "text/html; charset=utf-8", RemotePage.html(c, note));
    }

    private static String param(String query, String name) throws Exception {
        if (query == null) return null;
        for (String kv : query.split("&")) if (kv.startsWith(name + "=")) return URLDecoder.decode(kv.substring(name.length() + 1), "UTF-8");
        return null;
    }

    // Opens the link on the TV, on the main thread's terms: an activity start from this service.
    boolean open(String url) {
        if (url == null) return false;
        int sp = url.indexOf("http");
        if (sp > 0) url = url.substring(sp); // "Watch this! https://…" shared text
        int end = url.indexOf(' ');
        if (end > 0) url = url.substring(0, end);
        Uri u = Uri.parse(url);
        String scheme = u.getScheme(), host = u.getHost() == null ? "" : u.getHost().toLowerCase();
        if (!"http".equals(scheme) && !"https".equals(scheme)) return false;
        Intent i = new Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (host.endsWith("youtube.com") || host.equals("youtu.be")) {
            if (installed(TIZENTUBE)) i.setPackage(TIZENTUBE);
            else if (installed("com.amazon.firetv.youtube")) i.setPackage("com.amazon.firetv.youtube");
        } else if (host.endsWith("hotstar.com")) {
            if (installed("in.startv.hotstar")) i.setPackage("in.startv.hotstar");
        } else if (installed(BROWSER)) {
            i.setPackage(BROWSER); // everything else: the Silk browser
        }
        try {
            c.startActivity(i);
        } catch (Exception e) {
            try { c.startActivity(i.setPackage(null)); } catch (Exception e2) { Log.w(TAG, "send-to-tv open", e2); return false; }
        }
        Log.i(TAG, "send-to-tv: opened " + host);
        return true;
    }

    private boolean installed(String pkg) {
        try { c.getPackageManager().getPackageInfo(pkg, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private static void reply(OutputStream out, String status, String type, String text) throws Exception {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        out.write(("HTTP/1.1 " + status + "\r\nContent-Type: " + type + "\r\nContent-Length: " + b.length
                + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(b);
        out.flush();
    }
}
