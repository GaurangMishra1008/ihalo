package com.fireframe.home;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

// FireFrame Custom: "Now playing". What any app is playing (a song on a Bluetooth speaker, a video paused in
// JioHotstar), with its picture and a play/pause button. Needs the MediaListener allowed once over adb;
// without it the card just never shows.
final class NowPlaying {
    static final int X = 790, Y = 400, W = 560;

    final HomeScreen s;
    final GlassView card;
    final ImageView art;
    final TextView app, title, sub;
    final PlayButton button;
    final ComponentName listener;
    MediaSessionManager msm;
    MediaController ctrl;

    final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState state) { update(); }
        @Override public void onMetadataChanged(MediaMetadata metadata) { update(); }
        @Override public void onSessionDestroyed() { pick(null); }
    };

    final MediaSessionManager.OnActiveSessionsChangedListener sessions = new MediaSessionManager.OnActiveSessionsChangedListener() {
        @Override public void onActiveSessionsChanged(List<MediaController> list) { pick(list); }
    };

    NowPlaying(HomeScreen s) {
        this.s = s;
        listener = new ComponentName(s.ctx, MediaListener.class);
        card = new GlassView(s, 34, s.look.glassTint());
        LinearLayout row = new LinearLayout(s.ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(s.px(22), s.px(22), s.px(22), s.px(22));
        row.setClipChildren(false);

        art = new ImageView(s.ctx);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        s.rounded(art, 18);
        row.addView(art, new LinearLayout.LayoutParams(s.px(128), s.px(128)));

        LinearLayout col = new LinearLayout(s.ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        app = new TextView(s.ctx);
        s.style(app, 18, s.semibold);
        app.setAlpha(0.65f);
        app.setLetterSpacing(0.06f);
        col.addView(app, new LinearLayout.LayoutParams(-2, -2));
        title = new TextView(s.ctx);
        s.style(title, 28, s.semibold);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = s.px(8);
        col.addView(title, tlp);
        sub = new TextView(s.ctx);
        s.style(sub, 20, s.medium);
        sub.setAlpha(0.75f);
        sub.setSingleLine();
        sub.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = s.px(6);
        col.addView(sub, slp);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1f);
        clp.leftMargin = s.px(20);
        clp.rightMargin = s.px(14);
        row.addView(col, clp);

        FrameLayout b = s.focusTile(40, 1.1f);
        b.setId(View.generateViewId());
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x33FFFFFF);
        View ring = new View(s.ctx);
        ring.setBackground(circle);
        b.addView(ring, new FrameLayout.LayoutParams(-1, -1));
        button = new PlayButton(s.ctx);
        b.addView(button, new FrameLayout.LayoutParams(s.px(30), s.px(30), Gravity.CENTER));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggle(); }
        });
        row.addView(b, new LinearLayout.LayoutParams(s.px(76), s.px(76)));

        card.addView(row, new FrameLayout.LayoutParams(-1, -2));
        card.setClipChildren(false);
        card.setVisibility(View.GONE);
        s.base.addView(card, s.at(X, Y, W, -2));
    }

    void start() {
        try {
            msm = (MediaSessionManager) s.ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            msm.addOnActiveSessionsChangedListener(sessions, listener);
            pick(msm.getActiveSessions(listener));
        } catch (SecurityException e) {
            msm = null; // not allowed yet: no card
            card.setVisibility(View.GONE);
        }
    }

    void stop() {
        if (msm != null) try { msm.removeOnActiveSessionsChangedListener(sessions); } catch (Exception ignored) {}
        if (ctrl != null) ctrl.unregisterCallback(cb);
        ctrl = null;
    }

    // The session to show: one that is playing, else the newest one that has something to show.
    void pick(List<MediaController> list) {
        if (list == null && msm != null) {
            try { list = msm.getActiveSessions(listener); } catch (Exception e) { list = null; }
        }
        MediaController best = null;
        if (list != null) {
            for (MediaController c : list) {
                PlaybackState st = c.getPlaybackState();
                if (st != null && st.getState() == PlaybackState.STATE_PLAYING) { best = c; break; }
                if (best == null && c.getMetadata() != null) best = c;
            }
        }
        if (ctrl != null) ctrl.unregisterCallback(cb);
        ctrl = best;
        if (ctrl != null) ctrl.registerCallback(cb);
        update();
    }

    boolean playing() {
        PlaybackState st = ctrl == null ? null : ctrl.getPlaybackState();
        return st != null && (st.getState() == PlaybackState.STATE_PLAYING || st.getState() == PlaybackState.STATE_BUFFERING);
    }

    void update() {
        MediaMetadata m = ctrl == null ? null : ctrl.getMetadata();
        String t = m == null ? null : first(m, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE);
        if (t == null) {
            card.setVisibility(View.GONE);
            return;
        }
        String pkg = ctrl.getPackageName();
        String label = pkg;
        try { label = s.pm.getApplicationLabel(s.pm.getApplicationInfo(pkg, 0)).toString(); } catch (PackageManager.NameNotFoundException ignored) {}
        app.setText((playing() ? "NOW PLAYING · " : "PAUSED · ") + label.toUpperCase());
        title.setText(t);
        String sb = first(m, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM);
        sub.setText(sb == null ? "" : sb);
        sub.setVisibility(sb == null ? View.GONE : View.VISIBLE);
        Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        if (b != null) art.setImageBitmap(b);
        else try { art.setImageDrawable(s.pm.getApplicationIcon(pkg)); } catch (PackageManager.NameNotFoundException e) { art.setImageDrawable(null); }
        button.setPlaying(playing());
        card.setVisibility(View.VISIBLE);
    }

    static String first(MediaMetadata m, String... keys) {
        for (String k : keys) {
            CharSequence v = m.getText(k);
            if (v != null && v.toString().trim().length() > 0) return v.toString();
        }
        return null;
    }

    void toggle() {
        if (ctrl == null) return;
        if (playing()) ctrl.getTransportControls().pause();
        else ctrl.getTransportControls().play();
    }

    // A play triangle, or two pause bars.
    static final class PlayButton extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean playing;

        PlayButton(Context c) {
            super(c);
            p.setColor(0xFFFFFFFF);
        }

        void setPlaying(boolean v) {
            if (v != playing) { playing = v; invalidate(); }
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (playing) {
                c.drawRoundRect(w * 0.18f, h * 0.12f, w * 0.40f, h * 0.88f, w * 0.06f, w * 0.06f, p);
                c.drawRoundRect(w * 0.60f, h * 0.12f, w * 0.82f, h * 0.88f, w * 0.06f, w * 0.06f, p);
            } else {
                Path t = new Path();
                t.moveTo(w * 0.24f, h * 0.10f);
                t.lineTo(w * 0.90f, h * 0.50f);
                t.lineTo(w * 0.24f, h * 0.90f);
                t.close();
                c.drawPath(t, p);
            }
        }
    }
}
