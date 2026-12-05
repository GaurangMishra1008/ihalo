package com.fireframe.home;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.view.ViewTreeObserver;

/**
 * FireFrame Custom: the selection in the dock and in the left rail as one piece of liquid glass. Instead of each
 * tile lighting up on its own, a clear glass lens, a little bigger than the bar, slides to the selected tile on a spring:
 * it stretches sideways while it moves and settles with a small wobble. Drawn over the dock, never focusable.
 * Runs only while it moves; a still lens costs nothing.
 */
final class GlassLens extends View {
    // Spring, per frame at 60 fps: pull towards the target, keep this much speed.
    static final float PULL = 0.15f, KEEP = 0.72f;

    final HomeScreen s;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG),
            band = new Paint(Paint.ANTI_ALIAS_FLAG), shine = new Paint(Paint.ANTI_ALIAS_FLAG),
            shade = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF();
    final int[] me = new int[2], it = new int[2];
    float x, y, w, h, vx, vy, vw, vh, shown;
    float px, py, pw, ph, acc; // the state one spring step ago, and how far between the two to draw (slow motion)
    boolean placed;

    final ViewTreeObserver.OnGlobalFocusChangeListener focus = (a, b) -> invalidate();
    final ViewTreeObserver.OnScrollChangedListener scroll = this::invalidate; // the dock scrolls under it

    GlassLens(HomeScreen s) {
        super(s.ctx);
        this.s = s;
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        rim.setStyle(Paint.Style.STROKE);
        band.setStyle(Paint.Style.STROKE);
        shine.setStyle(Paint.Style.STROKE);
        shine.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnGlobalFocusChangeListener(focus);
        getViewTreeObserver().addOnScrollChangedListener(scroll);
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnGlobalFocusChangeListener(focus);
        getViewTreeObserver().removeOnScrollChangedListener(scroll);
        super.onDetachedFromWindow();
    }

    /** The bars whose highlight is this lens: the dock and the left rail. */
    static boolean takes(HomeScreen s, View tile) {
        return tile.getParent() != null && (tile.getParent() == s.dockRow || tile.getParent() == s.railCol);
    }

    boolean rail;

    private void step(float tx, float ty, float tw, float th) {
        px = x; py = y; pw = w; ph = h;
        vx = vx * KEEP + (tx - x) * PULL; x += vx;
        vy = vy * KEEP + (ty - y) * PULL; y += vy;
        vw = vw * KEEP + (tw - w) * PULL; w += vw;
        vh = vh * KEEP + (th - h) * PULL; h += vh;
    }

    @Override protected void onDraw(Canvas c) {
        final float slow = android.animation.ValueAnimator.getDurationScale();
        View f = s.findFocus();
        boolean on = f != null && takes(s, f) && f.isShown();
        if (on) {
            boolean nowRail = f.getParent() == s.railCol;
            if (nowRail != rail) placed = false; // a jump between the bars: appear there, don't fly across
            rail = nowRail;
            getLocationInWindow(me);
            f.getLocationInWindow(it);
            // The dock's lens stands out above and below the bar; the rail's, out to both sides.
            float padX = rail ? s.px(20) : s.px(8), padY = rail ? s.px(8) : s.px(26);
            float tx = it[0] - me[0] - padX, ty = it[1] - me[1] - padY;
            float tw = f.getWidth() + padX * 2, th = f.getHeight() + padY * 2;
            if (!placed) { x = px = tx; y = py = ty; w = pw = tw; h = ph = th; vx = vy = vw = vh = 0; acc = 0; placed = true; }
            // Animations slowed down k times (to record a demo in slow motion): one spring step every k frames,
            // drawn part of the way between steps. At normal speed, one step a frame, as always.
            if (slow <= 1.01f) { step(tx, ty, tw, th); acc = 1; }
            else for (acc += 1f / slow; acc >= 1f; acc -= 1f) step(tx, ty, tw, th);
        } else { px = x; py = y; pw = w; ph = h; acc = 1; }
        shown += ((on ? 1f : 0f) - shown) * (slow <= 1.01f ? 0.3f : 1f - (float) Math.pow(0.7, 1 / slow));
        if (!on && shown < 0.02f) { shown = 0; placed = false; return; }
        float mix = slow <= 1.01f ? 1f : acc;
        float x = px + (this.x - px) * mix, y = py + (this.y - py) * mix, w = pw + (this.w - pw) * mix, h = ph + (this.h - ph) * mix;

        // Liquid: wider and flatter while it moves fast, back to round when it stops.
        float sx = Math.min(1f, Math.abs(vx) / s.px(45)), sy = Math.min(1f, Math.abs(vy) / s.px(30));
        float sw = w * (1 + sx * 0.16f - sy * 0.09f), sh = h * (1 - sx * 0.09f + sy * 0.18f);
        float cx = x + w / 2, cy = y + h / 2;
        r.set(cx - sw / 2, cy - sh / 2, cx + sw / 2, cy + sh / 2);
        float rad = rail ? Math.min(sw, sh) / 2 : Math.min(s.px(56), sh / 2.4f);
        int a = Math.round(255 * shown);
        draw(c, rad, a);

        boolean moving = Math.abs(vx) + Math.abs(vy) + Math.abs(vw) + Math.abs(vh) > 0.08f
                || Math.abs(shown - (on ? 1 : 0)) > 0.01f;
        if (moving) postInvalidateOnAnimation();
    }

    private void draw(Canvas c, float rad, int a) {
        // Soft shadow under the glass, only outside it: inside, the tile must stay as bright as it is.
        android.graphics.Path inside = new android.graphics.Path();
        inside.addRoundRect(r, rad, rad, android.graphics.Path.Direction.CW);
        c.save();
        c.clipPath(inside, android.graphics.Region.Op.DIFFERENCE);
        for (int i = 3; i >= 1; i--) {
            float g = s.px(4) * i;
            shade.setColor(((int) (a * 0.07f) << 24));
            c.drawRoundRect(r.left - g * 0.4f, r.top + g * 0.6f, r.right + g * 0.4f, r.bottom + g * 1.1f, rad + g, rad + g, shade);
        }
        c.restore();
        // The body: barely there, a little brighter at the top.
        fill.setShader(new LinearGradient(0, r.top, 0, r.bottom, argb(a, 0.09f), argb(a, 0.0f), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, rad, rad, fill);
        // The thick edge where glass bends the light: a bright band just inside the rim.
        float bw = s.px(9);
        band.setStrokeWidth(bw);
        band.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                new int[] {argb(a, 0.34f), argb(a, 0.06f), argb(a, 0.24f)}, null, Shader.TileMode.CLAMP));
        RectF in = new RectF(r);
        in.inset(bw / 2 + s.px(1.5f), bw / 2 + s.px(1.5f));
        c.drawRoundRect(in, rad - bw / 2, rad - bw / 2, band);
        // The rim: bright top-left and bottom-right, faint between.
        rim.setStrokeWidth(Math.max(1, s.px(2.2f)));
        rim.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                new int[] {argb(a, 0.95f), argb(a, 0.25f), argb(a, 0.75f)}, null, Shader.TileMode.CLAMP));
        RectF edge = new RectF(r);
        edge.inset(s.px(1.1f), s.px(1.1f));
        c.drawRoundRect(edge, rad, rad, rim);
        // A short highlight along the top, like light catching the curve.
        shine.setStrokeWidth(s.px(3));
        shine.setColor(argb(a, 0.55f));
        float ty = r.top + s.px(7);
        c.drawLine(r.left + rad * 0.9f, ty, r.left + rad * 0.9f + r.width() * 0.22f, ty, shine);
    }

    private static int argb(int alpha, float white) {
        return (Math.round(alpha * white) << 24) | 0xFFFFFF;
    }
}
