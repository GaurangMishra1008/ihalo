package com.fireframe.home;

import android.graphics.Rect;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Map;

// FireFrame Custom: every app, below the dock, the way Apple TV does it. The home screen is one tall page:
// Down from the dock scrolls the clock and panels away, the dock rises to the top, and the rest of the apps
// show in a grid under it. Up from the grid's first row goes back. Which part is shown simply follows the
// focus, so Home, Back and every other way of putting the focus somewhere scroll to the right place.
final class AppsShelf {
    static final int TOP = 80;      // where the dock sits while the apps are shown
    static final int MARGIN = 70;   // room kept under the focused row

    final HomeScreen s;
    final Page page;
    final FrameLayout content;
    final GridLayout grid;
    final View dim;
    final TextView hint;

    // The page scrolls only where this class says: never by itself to follow the focus or the arrows.
    final class Page extends ScrollView {
        Page() { super(s.ctx); }
        @Override public boolean executeKeyEvent(KeyEvent e) { return false; }
        @Override protected int computeScrollDeltaToGetChildRectOnScreen(Rect r) { return 0; }
        @Override protected void onScrollChanged(int l, int t, int ol, int ot) {
            super.onScrollChanged(l, t, ol, ot);
            scrolled(t);
        }
    }

    AppsShelf(HomeScreen s) {
        this.s = s;
        dim = new View(s.ctx);
        dim.setBackgroundColor(0xFF000000);
        dim.setAlpha(0f);
        s.root.addView(dim, new FrameLayout.LayoutParams(-1, -1));

        page = new Page();
        page.setVerticalScrollBarEnabled(false);
        page.setOverScrollMode(View.OVER_SCROLL_NEVER);
        page.setFillViewport(true);
        content = new FrameLayout(s.ctx);
        content.setClipChildren(false);
        content.addView(s.base, new FrameLayout.LayoutParams(-1, s.screenH));
        grid = new GridLayout(s.ctx);
        grid.setClipChildren(false);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(-2, -2);
        glp.leftMargin = s.px(HomeScreen.DOCK_X + 15);
        glp.topMargin = s.px(HomeScreen.DOCK_BOTTOM + 50);
        glp.bottomMargin = s.px(MARGIN);
        content.addView(grid, glp);
        page.addView(content, new FrameLayout.LayoutParams(-1, -2));
        s.root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        // Under the dock: a small sign that there is more below.
        hint = new TextView(s.ctx);
        s.style(hint, 20, s.medium);
        hint.setText("⌄  All apps");
        hint.setGravity(android.view.Gravity.CENTER);
        hint.setAlpha(0.55f);
        s.base.addView(hint, s.at(HomeScreen.DOCK_X, HomeScreen.DOCK_BOTTOM + 14, HomeScreen.DOCK_W, -2));

        s.getViewTreeObserver().addOnGlobalFocusChangeListener(new ViewTreeObserver.OnGlobalFocusChangeListener() {
            @Override public void onGlobalFocusChanged(View old, View now) { follow(now); }
        });
    }

    // The apps not on the dock (apps inside dock folders are shown too), in name order.
    void build(Map<String, String> apps) {
        grid.removeAllViews();
        int w = s.tileW(), h = s.tileH();
        int cols = Math.max(1, (HomeScreen.DOCK_W - 30) / w);
        grid.setColumnCount(cols);
        int i = 0, n = 0;
        for (String p : apps.keySet()) if (!s.dock.contains(p)) n++;
        for (Map.Entry<String, String> a : apps.entrySet()) {
            if (s.dock.contains(a.getKey())) continue;
            View t = s.tile(a.getKey(), a.getValue(), w, h, HomeScreen.DRAWER, null);
            t.setId(View.generateViewId());
            int col = i % cols;
            if (col == 0) t.setNextFocusLeftId(t.getId());
            if (col == cols - 1 || i == n - 1) t.setNextFocusRightId(t.getId());
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = s.px(w);
            lp.height = s.px(h);
            grid.addView(t, lp);
            i++;
        }
        hint.setVisibility(n == 0 ? View.GONE : View.VISIBLE);
        // However few apps there are, the page must be able to rise until the dock is at the top.
        content.setMinimumHeight(s.screenH + shift());
    }

    boolean showing() { return page.getScrollY() > 0; }

    int shift() { return s.px(HomeScreen.DOCK_BOTTOM - (s.tileH() + 30) - TOP); }

    void follow(View now) {
        if (now == null || !s.layers.isEmpty()) return;
        if (!inGrid(now)) {
            if (isIn(s.base, now)) glide(0);
            return;
        }
        Rect r = new Rect();
        now.getDrawingRect(r);
        content.offsetDescendantRectToMyCoords(now, r);
        int h = page.getHeight(), t = Math.max(shift(), page.getScrollY());
        if (r.bottom > t + h - s.px(MARGIN)) t = r.bottom - h + s.px(MARGIN);
        if (r.top < t + s.px(TOP)) t = Math.max(shift(), r.top - s.px(TOP));
        glide(t);
    }

    boolean inGrid(View v) { return isIn(grid, v); }

    static boolean isIn(ViewGroup g, View v) {
        for (Object p = v; p instanceof View; p = ((View) p).getParent()) if (p == g) return true;
        return false;
    }

    // As the page rises, the clock and panels fade and the wallpaper darkens; only the dock stays.
    void scrolled(int y) {
        int sh = shift();
        float f = sh <= 0 ? 0 : Math.min(1f, y / (float) sh);
        dim.setAlpha(0.55f * f);
        for (int i = 0; i < s.base.getChildCount(); i++) {
            View c = s.base.getChildAt(i);
            if (c == s.glass || c == s.caption || c == s.moveHint) continue;
            if (c == hint) c.setAlpha(0.55f * (1 - f));
            else if (!s.idle.idle) c.setAlpha(1 - f);
            if (c instanceof GlassView) c.invalidate(); // the frosted glass draws the photo behind its new place
        }
        s.glass.invalidate();
    }

    // Back to the top: Home, or Back while the apps are shown.
    void home(boolean animate) {
        if (animate) glide(0);
        else page.scrollTo(0, 0);
    }

    android.animation.ObjectAnimator slide;

    // Scrolls the page. Normally Android's own smooth scroll; when animations are slowed down (Developer options or
    // adb, to record a demo in slow motion and speed it up later), an animator, because that one follows the setting.
    void glide(int y) {
        if (android.animation.ValueAnimator.getDurationScale() <= 1.01f) { page.smoothScrollTo(0, y); return; }
        if (slide != null) slide.cancel();
        if (page.getScrollY() == y) return;
        slide = android.animation.ObjectAnimator.ofInt(page, "scrollY", y).setDuration(250);
        slide.setInterpolator(new android.view.animation.DecelerateInterpolator());
        slide.start();
    }
}
