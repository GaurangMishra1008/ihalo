package com.fireframe.home;

import android.view.KeyEvent;
import android.view.View;

// FireFrame Custom: idle mode. After a minute on the home screen with no button pressed, everything but the
// clock fades away, leaving the wallpaper and the time. The first button press brings it all back and does
// nothing else, so a press to wake it never opens an app by accident.
final class Idle {
    static final long AFTER_MS = 60000;

    final HomeScreen s;
    boolean idle;
    int swallowUp = -1; // the key whose press woke the screen: its release is eaten too

    final Runnable enter = new Runnable() {
        @Override public void run() { enter(); }
    };

    Idle(HomeScreen s) { this.s = s; }

    View[] views() {
        return new View[] {s.rail, s.glass, s.devices == null ? null : s.devices.glass,
                s.nowPlaying == null ? null : s.nowPlaying.card, s.sysChips == null ? null : s.sysChips.row};
    }

    void poke() {
        s.removeCallbacks(enter);
        s.postDelayed(enter, AFTER_MS);
    }

    // True if the key was used to wake the screen and must go no further.
    boolean onKey(KeyEvent e) {
        if (e.getAction() == KeyEvent.ACTION_UP && e.getKeyCode() == swallowUp) {
            swallowUp = -1;
            return true;
        }
        poke();
        if (!idle) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN) swallowUp = e.getKeyCode();
        exit(true);
        return true;
    }

    void enter() {
        if (!s.isShown() || !s.layers.isEmpty() || s.move.moving != null || s.shelf.showing()) {
            poke();
            return;
        }
        idle = true;
        for (View v : views()) if (v != null) v.animate().alpha(0f).setDuration(900).start();
    }

    void exit(boolean animate) {
        idle = false;
        for (View v : views()) {
            if (v == null) continue;
            v.animate().cancel();
            if (animate) v.animate().alpha(1f).setDuration(250).start();
            else v.setAlpha(1f);
        }
    }
}
