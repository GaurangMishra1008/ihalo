package com.fireframe.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

// Thin line icons to match the buttons at the top: the grid and the gear are the ones from there.
final class HudIcon extends View {
    final HomeScreen s;
    final int kind;
    final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final RectF box = new RectF();
    Bitmap bmp;
    boolean filled;

    void setFilled(boolean f) {
        if (f != filled) {
            filled = f;
            invalidate();
        }
    }

    void setColor(int c) {
        line.setColor(c);
        invalidate();
    }

    HudIcon(HomeScreen s, int kind) {
        super(s.ctx);
        this.s = s;
        this.kind = kind;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(2, s.px(3.5f)));
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setColor(0xFFFFFFFF);
        if (kind == QuickMenu.HUD_APPS) bmp = s.bitmap("ui/grid_view.png");
        if (kind == QuickMenu.HUD_SETTINGS) bmp = s.bitmap("ui/settings.png");
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (bmp != null) {
            box.set(w * 0.14f, h * 0.14f, w * 0.86f, h * 0.86f);
            c.drawBitmap(bmp, null, box, line);
            return;
        }
        if (kind == QuickMenu.HUD_WIFI) {
            float cx = w * 0.5f, cy = h * 0.78f;
            for (float r : new float[] {w * 0.16f, w * 0.31f, w * 0.46f}) {
                box.set(cx - r, cy - r, cx + r, cy + r);
                c.drawArc(box, 225, 90, false, line);
            }
            line.setStyle(Paint.Style.FILL);
            c.drawCircle(cx, cy, w * 0.05f, line);
            line.setStyle(Paint.Style.STROKE);
            return;
        }
        if (kind == QuickMenu.HUD_BLUETOOTH) {
            Path p = new Path();
            p.moveTo(w * 0.3f, h * 0.3f);
            p.lineTo(w * 0.7f, h * 0.68f);
            p.lineTo(w * 0.5f, h * 0.86f);
            p.lineTo(w * 0.5f, h * 0.14f);
            p.lineTo(w * 0.7f, h * 0.32f);
            p.lineTo(w * 0.3f, h * 0.7f);
            c.drawPath(p, line);
            return;
        }
        if (kind == QuickMenu.HUD_HEADPHONES) {
            box.set(w * 0.18f, h * 0.18f, w * 0.82f, h * 0.82f);
            c.drawArc(box, 180, 180, false, line); // headband
            box.set(w * 0.14f, h * 0.52f, w * 0.34f, h * 0.84f);
            c.drawRoundRect(box, s.px(5), s.px(5), line);
            box.set(w * 0.66f, h * 0.52f, w * 0.86f, h * 0.84f);
            c.drawRoundRect(box, s.px(5), s.px(5), line);
            return;
        }
        if (kind == QuickMenu.HUD_POWER) {
            box.set(w * 0.2f, h * 0.22f, w * 0.8f, h * 0.82f);
            c.drawArc(box, 300, 300, false, line);
            c.drawLine(w * 0.5f, h * 0.12f, w * 0.5f, h * 0.48f, line);
            return;
        }
        if (kind == QuickMenu.HUD_EARBUDS) { // two true-wireless earbuds: a round bud with a stem
            for (float sx : new float[] {0.32f, 0.68f}) {
                float cx = w * sx;
                c.drawCircle(cx, h * 0.36f, w * 0.13f, line);
                c.drawLine(cx + (sx < 0.5f ? w * 0.06f : -w * 0.06f), h * 0.47f,
                        cx + (sx < 0.5f ? w * 0.06f : -w * 0.06f), h * 0.8f, line);
            }
            return;
        }
        if (kind == QuickMenu.HUD_SPEAKER) { // a small portable speaker: a capsule with a round driver
            box.set(w * 0.12f, h * 0.3f, w * 0.88f, h * 0.74f);
            c.drawRoundRect(box, h * 0.22f, h * 0.22f, line);
            c.drawCircle(w * 0.5f, h * 0.52f, w * 0.12f, line);
            return;
        }
        if (kind == QuickMenu.HUD_TOWER) { // a tall party speaker: a big woofer below, a tweeter above
            box.set(w * 0.27f, h * 0.08f, w * 0.73f, h * 0.92f);
            c.drawRoundRect(box, s.px(6), s.px(6), line);
            c.drawCircle(w * 0.5f, h * 0.27f, w * 0.07f, line);
            c.drawCircle(w * 0.5f, h * 0.62f, w * 0.16f, line);
            return;
        }
        if (kind == QuickMenu.HUD_PROFILE) {
            c.drawCircle(w * 0.5f, h * 0.34f, w * 0.17f, line);
            box.set(w * 0.2f, h * 0.6f, w * 0.8f, h * 1.2f);
            c.drawArc(box, 180, 180, false, line); // shoulders
        } else if (kind == QuickMenu.HUD_SLEEP) {
            Path moon = new Path(), bite = new Path();
            moon.addCircle(w * 0.48f, h * 0.52f, w * 0.34f, Path.Direction.CW);
            bite.addCircle(w * 0.64f, h * 0.4f, w * 0.3f, Path.Direction.CW);
            moon.op(bite, Path.Op.DIFFERENCE);
            line.setStyle(filled ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
            c.drawPath(moon, line);
            line.setStyle(Paint.Style.STROKE);
        } else { // mirroring: a screen with waves reaching it
            box.set(w * 0.1f, h * 0.2f, w * 0.9f, h * 0.72f);
            c.drawRoundRect(box, s.px(6), s.px(6), line);
            c.drawLine(w * 0.36f, h * 0.84f, w * 0.64f, h * 0.84f, line);
            float cx = w * 0.2f, cy = h * 0.62f;
            for (float r : new float[] {w * 0.1f, w * 0.18f, w * 0.26f}) {
                box.set(cx - r, cy - r, cx + r, cy + r);
                c.drawArc(box, 270, 90, false, line);
            }
        }
    }
}
