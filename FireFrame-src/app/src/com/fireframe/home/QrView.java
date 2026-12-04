package com.fireframe.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

// FireFrame Custom: draws a QR code (QrCode) on a white rounded tile, with the quiet border scanners need.
final class QrView extends View {
    private final Paint white = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint();
    private final float radius;
    private final RectF r = new RectF();
    private String text;
    private QrCode code;

    QrView(Context c, float radius) {
        super(c);
        this.radius = radius;
        white.setColor(0xFFFFFFFF);
        ink.setColor(0xFF111315);
    }

    void setText(String t) {
        if (t == null ? text == null : t.equals(text)) return;
        text = t;
        code = t == null ? null : QrCode.encode(t);
        setVisibility(code == null ? GONE : VISIBLE);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        if (code == null) return;
        float w = getWidth();
        r.set(0, 0, w, getHeight());
        c.drawRoundRect(r, radius, radius, white);
        int cells = code.size + 6; // three modules of white border on each side, so cameras find the edges
        float m = (float) Math.floor(w / cells), off = (w - m * code.size) / 2;
        for (int y = 0; y < code.size; y++) {
            for (int x = 0; x < code.size; x++) {
                if (code.get(x, y)) c.drawRect(off + x * m, off + y * m, off + (x + 1) * m, off + (y + 1) * m, ink);
            }
        }
    }
}
