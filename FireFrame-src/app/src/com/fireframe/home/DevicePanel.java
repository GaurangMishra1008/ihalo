package com.fireframe.home;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

// FireFrame Custom: the "Bluetooth devices" panel on the right. Every paired audio device is listed, new
// ones too, with an icon for its kind and whether it is connected. OK on one connects it, or disconnects
// it when it is connected: the helper app (iHalo Helper) does that part.
final class DevicePanel {
    static final int X = 1400, Y = 120, W = 460, H = 640;

    final HomeScreen s;
    final GlassView glass;
    final LinearLayout list;
    View pairRow;
    BluetoothProfile a2dp, headset;
    String focusedAddress;

    final Runnable refresh = new Runnable() {
        @Override public void run() { refresh(); }
    };

    final BroadcastReceiver changed = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            s.removeCallbacks(refresh);
            s.postDelayed(refresh, 400); // the connection settles a moment after the broadcast
        }
    };

    DevicePanel(HomeScreen s) {
        this.s = s;
        glass = new GlassView(s, 44, s.look.glassTint());
        LinearLayout col = new LinearLayout(s.ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(s.px(30), s.px(30), s.px(30), s.px(26));
        col.setClipChildren(false);

        TextView title = new TextView(s.ctx);
        s.style(title, 28, s.semibold);
        title.setText("Bluetooth devices");
        col.addView(title, new LinearLayout.LayoutParams(-2, -2));
        TextView sub = new TextView(s.ctx);
        s.style(sub, 18, s.semibold);
        sub.setAlpha(0.55f);
        sub.setLetterSpacing(0.08f);
        sub.setText("ALL PAIRED DEVICES");
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.topMargin = s.px(18);
        slp.bottomMargin = s.px(10);
        col.addView(sub, slp);

        ScrollView sv = new ScrollView(s.ctx);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        sv.setClipChildren(false);
        sv.setPadding(s.px(8), s.px(8), s.px(8), s.px(8));
        list = new LinearLayout(s.ctx);
        // Demo mode switched while this copy was out of sight (the Home overlay is a second home screen): rebuild
        // before drawing, so real device names never show in a demo.
        list.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                if (builtDemo == HomeScreen.demo) return true;
                refresh();
                return false;
            }
        });
        list.setOrientation(LinearLayout.VERTICAL);
        list.setClipChildren(false);
        sv.addView(list, new FrameLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams svl = new LinearLayout.LayoutParams(-1, 0, 1f);
        svl.leftMargin = svl.rightMargin = -s.px(8);
        col.addView(sv, svl);

        pairRow = pairRow();
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, s.px(64));
        plp.topMargin = s.px(12);
        col.addView(pairRow, plp);

        glass.addView(col, new FrameLayout.LayoutParams(-1, -1));
        glass.setClipChildren(false);
        s.base.addView(glass, s.at(X, Y, W, H));
        connectProxies();
    }

    void register() {
        IntentFilter f = new IntentFilter();
        f.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
        f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        f.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
        f.addAction(BluetoothDevice.ACTION_NAME_CHANGED);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction("android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED");
        f.addAction("android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED");
        s.ctx.registerReceiver(changed, f);
        refresh();
    }

    void unregister() {
        try { s.ctx.unregisterReceiver(changed); } catch (Exception ignored) {}
        s.removeCallbacks(refresh);
    }

    void connectProxies() {
        BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
        if (ad == null) return;
        BluetoothProfile.ServiceListener l = new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int profile, BluetoothProfile proxy) {
                if (profile == BluetoothProfile.A2DP) a2dp = proxy;
                if (profile == BluetoothProfile.HEADSET) headset = proxy;
                s.post(refresh);
            }
            @Override public void onServiceDisconnected(int profile) {
                if (profile == BluetoothProfile.A2DP) a2dp = null;
                if (profile == BluetoothProfile.HEADSET) headset = null;
            }
        };
        try {
            ad.getProfileProxy(s.ctx, l, BluetoothProfile.A2DP);
            ad.getProfileProxy(s.ctx, l, BluetoothProfile.HEADSET);
        } catch (Exception ignored) {}
    }

    boolean connected(BluetoothDevice d) {
        try {
            Method m = BluetoothDevice.class.getMethod("isConnected");
            if ((Boolean) m.invoke(d)) return true;
        } catch (Exception ignored) {}
        try {
            if (a2dp != null && a2dp.getConnectionState(d) == BluetoothProfile.STATE_CONNECTED) return true;
            if (headset != null && headset.getConnectionState(d) == BluetoothProfile.STATE_CONNECTED) return true;
        } catch (Exception ignored) {}
        return false;
    }

    // Remotes, game pads and keyboards stay out: OK on one would cut it off.
    static boolean listed(BluetoothDevice d) {
        String name = d.getName();
        if (name == null || name.trim().isEmpty()) return false;
        try { if (d.getType() == BluetoothDevice.DEVICE_TYPE_LE) return false; } catch (Exception ignored) {}
        BluetoothClass c = d.getBluetoothClass();
        if (c != null && c.getMajorDeviceClass() == BluetoothClass.Device.Major.PERIPHERAL) return false;
        return !name.toLowerCase(Locale.ROOT).contains("remote");
    }

    static int icon(BluetoothDevice d) {
        String n = d.getName() == null ? "" : d.getName().toLowerCase(Locale.ROOT);
        if (n.contains("partybox") || n.contains("party") || n.contains("tower")) return QuickMenu.HUD_TOWER;
        BluetoothClass c = d.getBluetoothClass();
        int dev = c == null ? 0 : c.getDeviceClass();
        if (dev == BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES || dev == BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET
                || dev == BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE || n.contains("buds") || n.contains("pods")
                || n.contains("headphone") || n.contains("earphone")) return QuickMenu.HUD_EARBUDS;
        if (c != null && c.getMajorDeviceClass() == BluetoothClass.Device.Major.AUDIO_VIDEO) return QuickMenu.HUD_SPEAKER;
        if (n.contains("speaker") || n.contains("sound") || n.contains("boom")) return QuickMenu.HUD_SPEAKER;
        return QuickMenu.HUD_BLUETOOTH;
    }

    boolean builtDemo;

    void refresh() {
        builtDemo = HomeScreen.demo;
        View f = s.findFocus();
        boolean hadFocus = f != null && f.getParent() == list;
        String keep = hadFocus ? (String) f.getTag() : null;
        list.removeAllViews();
        BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
        final List<BluetoothDevice> devices = new ArrayList<>();
        final List<Boolean> on = new ArrayList<>();
        String connectedName = null;
        if (ad != null && ad.isEnabled()) {
            try {
                for (BluetoothDevice d : ad.getBondedDevices()) if (listed(d)) devices.add(d);
            } catch (Exception ignored) {}
        }
        // Connected ones first, then by name.
        final List<Boolean> conn = new ArrayList<>();
        for (BluetoothDevice d : devices) conn.add(connected(d));
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < devices.size(); i++) order.add(i);
        Collections.sort(order, new Comparator<Integer>() {
            @Override public int compare(Integer a, Integer b) {
                if (!conn.get(a).equals(conn.get(b))) return conn.get(a) ? -1 : 1;
                return devices.get(a).getName().compareToIgnoreCase(devices.get(b).getName());
            }
        });
        View refocus = null;
        for (int i : order) {
            BluetoothDevice d = devices.get(i);
            boolean c = conn.get(i);
            if (c && connectedName == null) connectedName = shown(d);
            View row = deviceRow(d, c);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, s.px(84));
            lp.bottomMargin = s.px(12);
            list.addView(row, lp);
            if (d.getAddress().equals(keep)) refocus = row;
        }
        if (list.getChildCount() == 0) {
            TextView none = new TextView(s.ctx);
            s.style(none, 22, s.medium);
            none.setAlpha(0.6f);
            none.setText(ad == null || !ad.isEnabled() ? "Bluetooth is off" : "No paired devices yet");
            list.addView(none, new LinearLayout.LayoutParams(-2, -2));
        }
        s.bigClock.setDevice(connectedName);
        if (refocus != null) refocus.requestFocus();
        else if (hadFocus) pairRow.requestFocus();
    }

    // In demo mode, a name that says what the device is, not whose it is.
    static String shown(BluetoothDevice d) {
        if (!HomeScreen.demo) return d.getName();
        int i = icon(d);
        return i == QuickMenu.HUD_TOWER ? "Party speaker" : d.getName() != null && d.getName().toLowerCase(Locale.ROOT).matches(".*(bud|pod|ear|head).*") ? "Earbuds" : "Speaker";
    }

    View deviceRow(final BluetoothDevice d, boolean c) {
        final String name = shown(d);
        LinearLayout row = new LinearLayout(s.ctx);
        row.setTag(d.getAddress());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(s.px(22), 0, s.px(18), 0);
        final GradientDrawable bg = new GradientDrawable();
        bg.setColor(c ? 0xFFFFFFFF : 0x1AFFFFFF);
        bg.setCornerRadius(s.px(24));
        row.setBackground(bg);
        int fg = c ? 0xFF111318 : 0xFFFFFFFF;

        HudIcon ic = new HudIcon(s, icon(d));
        ic.setColor(fg);
        row.addView(ic, new LinearLayout.LayoutParams(s.px(38), s.px(38)));
        TextView t = new TextView(s.ctx);
        s.style(t, 22, s.semibold);
        t.setTextColor(fg);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setText(name);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
        tlp.leftMargin = s.px(18);
        tlp.rightMargin = s.px(10);
        row.addView(t, tlp);
        TextView pill = new TextView(s.ctx);
        s.style(pill, 17, s.semibold);
        pill.setText(c ? "Connected" : "Off");
        pill.setPadding(s.px(14), s.px(6), s.px(14), s.px(6));
        GradientDrawable pb = new GradientDrawable();
        pb.setColor(c ? 0xFF16A34A : 0x24FFFFFF);
        pb.setCornerRadius(s.px(999));
        pill.setBackground(pb);
        row.addView(pill, new LinearLayout.LayoutParams(-2, -2));

        focusable(row, bg, c ? 0xFF8FE3CF : 0xFFFFFFFF);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                s.showCaption(name);
                s.helper(".BtConnectActivity", d.getName());
            }
        });
        return row;
    }

    View pairRow() {
        LinearLayout row = new LinearLayout(s.ctx);
        row.setGravity(Gravity.CENTER);
        final GradientDrawable bg = new GradientDrawable();
        bg.setColor(0);
        bg.setCornerRadius(s.px(20));
        bg.setStroke(Math.max(1, s.px(2)), 0x59FFFFFF, s.px(8), s.px(6));
        row.setBackground(bg);
        TextView t = new TextView(s.ctx);
        s.style(t, 20, s.semibold);
        t.setAlpha(0.9f);
        t.setText("+  Pair new device");
        row.addView(t, new LinearLayout.LayoutParams(-2, -2));
        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean has) {
                bg.setColor(has ? 0x33FFFFFF : 0);
                bg.setStroke(Math.max(1, s.px(has ? 4 : 2)), has ? 0xFFFFFFFF : 0x59FFFFFF, has ? 0 : s.px(8), has ? 0 : s.px(6));
                v.animate().scaleX(has ? 1.03f : 1).scaleY(has ? 1.03f : 1).setDuration(150).start();
            }
        });
        row.setFocusable(true);
        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { s.openBluetoothSettings(); }
        });
        return row;
    }

    void focusable(View row, final GradientDrawable bg, final int ring) {
        row.setFocusable(true);
        row.setFocusableInTouchMode(true);
        row.setClickable(true);
        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean has) {
                bg.setStroke(has ? Math.max(2, s.px(4)) : 0, ring);
                v.animate().scaleX(has ? 1.03f : 1).scaleY(has ? 1.03f : 1).setDuration(150).start();
            }
        });
    }
}
