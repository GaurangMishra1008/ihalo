package app.ihalo.helper;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.widget.Toast;

import java.lang.reflect.Method;

/**
 * Connects the favourite Bluetooth device (headphones, speaker, controller), or disconnects it
 * when it is already connected. With no favourite yet, or with extra "pick", opens the picker.
 * Fire OS 7 is Android 9, where BluetoothA2dp.connect() is a hidden API that apps targeting
 * API 28 or lower may still call.
 */
public class BtConnectActivity extends Activity {
    static final String PREFS = "bt", KEY_ADDR = "addr", KEY_NAME = "name";
    static final int HID_HOST = 4; // BluetoothProfile.HID_HOST (hidden)

    private final Handler handler = new Handler();

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
        if (bt == null) { toast("No Bluetooth on this device"); finish(); return; }
        // A home-screen button names its device: extra "name", the paired device's name.
        String wanted = getIntent().getStringExtra("name");
        BluetoothDevice found = wanted == null ? null : byName(bt, wanted);
        if (wanted != null && found == null) {
            toast(wanted + " isn't paired. Pair it in Settings › Remotes & Bluetooth Devices.");
            finish();
            return;
        }
        String addr = found != null ? found.getAddress() : prefs(this).getString(KEY_ADDR, null);
        if (addr == null || getIntent().getBooleanExtra("pick", false)) {
            startActivity(new Intent(this, BtPickActivity.class));
            finish();
            return;
        }
        if (!bt.isEnabled()) bt.enable();
        final BluetoothDevice dev = bt.getRemoteDevice(addr);
        final String name = found != null ? wanted : prefs(this).getString(KEY_NAME, addr);
        final boolean audio = dev.getBluetoothClass() == null
                || dev.getBluetoothClass().getMajorDeviceClass() != android.bluetooth.BluetoothClass.Device.Major.PERIPHERAL;
        final int profile = audio ? BluetoothProfile.A2DP : HID_HOST;
        final Context app = getApplicationContext();
        // Give the adapter a moment if it was just switched on.
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                BluetoothAdapter.getDefaultAdapter().getProfileProxy(app, new BluetoothProfile.ServiceListener() {
                    @Override public void onServiceConnected(int p, BluetoothProfile proxy) {
                        try {
                            boolean connected = proxy.getConnectionState(dev) == BluetoothProfile.STATE_CONNECTED;
                            Method m = proxy.getClass().getMethod(connected ? "disconnect" : "connect", BluetoothDevice.class);
                            boolean ok = (Boolean) m.invoke(proxy, dev);
                            toast(app, !ok ? "Couldn't reach " + name
                                    : connected ? "Disconnecting " + name : "Connecting to " + name + "…");
                        } catch (Exception e) {
                            toast(app, "Couldn't connect: " + e.getClass().getSimpleName());
                        }
                        BluetoothAdapter.getDefaultAdapter().closeProfileProxy(p, proxy);
                    }
                    @Override public void onServiceDisconnected(int p) {}
                }, profile);
            }
        }, bt.isEnabled() ? 0 : 1500);
        finish();
    }

    /** The paired device with this name: an exact match first, then one whose name contains it. */
    static BluetoothDevice byName(BluetoothAdapter bt, String wanted) {
        BluetoothDevice partial = null;
        for (BluetoothDevice d : bt.getBondedDevices()) {
            String n = d.getName();
            if (n == null) continue;
            if (n.equalsIgnoreCase(wanted)) return d;
            if (partial == null && n.toLowerCase().contains(wanted.toLowerCase())) partial = d;
        }
        return partial;
    }

    private void toast(String s) { toast(this, s); }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }
}
