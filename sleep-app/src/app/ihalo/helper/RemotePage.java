package app.ihalo.helper;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** The remote page (res/raw/remote.html), with an optional note at the top after "Send to TV". */
final class RemotePage {
    private static String cached;

    static String html(Context c, String note) {
        if (cached == null) {
            try (InputStream in = c.getResources().openRawResource(R.raw.remote)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                cached = new String(out.toByteArray(), StandardCharsets.UTF_8);
            } catch (Exception e) {
                return "Remote page missing";
            }
        }
        return cached.replace("{{NOTE}}", note == null ? "" : "<div class=note>" + note + "</div>");
    }
}
