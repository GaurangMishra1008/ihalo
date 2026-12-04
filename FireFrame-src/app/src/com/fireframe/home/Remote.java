package com.fireframe.home;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

/**
 * FireFrame Custom: the browser remote. The Sleep helper app serves the remote page on the home Wi-Fi and
 * passes the keys it can't press itself to this receiver: Home, Back, the arrows, OK and typing.
 * A normal app can't send key presses to other apps, so the arrows move the focus the way a screen
 * reader does. That works in most apps; ones that draw their own menus may not follow it.
 * Only apps signed with the same key may send these (a signature permission).
 */
final class Remote extends BroadcastReceiver {
    static final String ACTION = "com.fireframe.home.REMOTE";
    private final HomeService s;

    private Remote(HomeService s) { this.s = s; }

    static Remote register(HomeService s) {
        Remote r = new Remote(s);
        s.registerReceiver(r, new IntentFilter(ACTION), s.getPackageName() + ".permission.REMOTE", null);
        return r;
    }

    @Override public void onReceive(Context c, Intent i) {
        String k = i.getStringExtra("key");
        if (k == null) return;
        switch (k) {
            case "home": s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME); break;
            case "back": s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK); break;
            case "up": move(View.FOCUS_UP); break;
            case "down": move(View.FOCUS_DOWN); break;
            case "left": move(View.FOCUS_LEFT); break;
            case "right": move(View.FOCUS_RIGHT); break;
            case "ok": ok(); break;
            case "text": type(i.getStringExtra("text")); break;
            default: break;
        }
    }

    private AccessibilityNodeInfo focused() {
        AccessibilityNodeInfo f = s.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (f != null) return f;
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        return root == null ? null : firstFocusable(root, 0);
    }

    private static AccessibilityNodeInfo firstFocusable(AccessibilityNodeInfo n, int depth) {
        if (n.isFocusable() && n.isVisibleToUser()) return n;
        if (depth > 30) return null;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c == null) continue;
            AccessibilityNodeInfo hit = firstFocusable(c, depth + 1);
            if (hit != null) return hit;
        }
        return null;
    }

    private void move(int direction) {
        AccessibilityNodeInfo f = s.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (f == null) { // nothing focused yet: start at the first item
            AccessibilityNodeInfo first = focused();
            if (first != null) first.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            return;
        }
        AccessibilityNodeInfo next = f.focusSearch(direction);
        if (next != null && next.performAction(AccessibilityNodeInfo.ACTION_FOCUS)) return;
        // At the end of a list: scroll it the same way, the next items then become reachable.
        int scroll = direction == View.FOCUS_UP || direction == View.FOCUS_LEFT
                ? AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD : AccessibilityNodeInfo.ACTION_SCROLL_FORWARD;
        for (AccessibilityNodeInfo p = f.getParent(); p != null; p = p.getParent()) {
            if (p.isScrollable() && p.performAction(scroll)) return;
        }
    }

    private void ok() {
        AccessibilityNodeInfo f = focused();
        for (AccessibilityNodeInfo n = f; n != null; n = n.getParent()) {
            if (n.isClickable() && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
        }
    }

    // Types into the focused text box. Apps with their own on-screen keyboard don't take this.
    private void type(String text) {
        if (text == null) return;
        AccessibilityNodeInfo box = s.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (box == null || !box.isEditable()) box = findEditable();
        if (box == null) return;
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        box.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
    }

    private AccessibilityNodeInfo findEditable() {
        for (AccessibilityWindowInfo w : s.getWindows()) {
            AccessibilityNodeInfo root = w.getRoot();
            AccessibilityNodeInfo hit = root == null ? null : editable(root, 0);
            if (hit != null) return hit;
        }
        return null;
    }

    private static AccessibilityNodeInfo editable(AccessibilityNodeInfo n, int depth) {
        if (n.isEditable() && n.isVisibleToUser()) return n;
        if (depth > 30) return null;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c == null) continue;
            AccessibilityNodeInfo hit = editable(c, depth + 1);
            if (hit != null) return hit;
        }
        return null;
    }
}
