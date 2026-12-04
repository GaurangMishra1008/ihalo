package app.ihalo.helper;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.util.Log;

import java.lang.reflect.Method;

/**
 * When the stick goes to sleep, every connected Bluetooth speaker and headphone is disconnected, so
 * speakers that switch themselves off when nothing is connected (many party speakers do) can do that.
 * Remotes and game pads are a different Bluetooth profile and stay connected.
 */
final class AudioOff {
    private AudioOff() {}

    static void disconnectAll(Context c) {
        final BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
        if (bt == null || !bt.isEnabled()) return;
        final Context app = c.getApplicationContext();
        for (int profile : new int[] {BluetoothProfile.A2DP, BluetoothProfile.HEADSET}) {
            try {
                bt.getProfileProxy(app, new BluetoothProfile.ServiceListener() {
                    @Override public void onServiceConnected(int p, BluetoothProfile proxy) {
                        for (BluetoothDevice d : proxy.getConnectedDevices()) {
                            try {
                                Method m = proxy.getClass().getMethod("disconnect", BluetoothDevice.class);
                                m.invoke(proxy, d);
                                Log.i(Prefs.TAG, "sleep: disconnected " + d.getName());
                            } catch (Exception e) {
                                Log.w(Prefs.TAG, "sleep: couldn't disconnect " + d.getName(), e);
                            }
                        }
                        bt.closeProfileProxy(p, proxy);
                    }
                    @Override public void onServiceDisconnected(int p) {}
                }, profile);
            } catch (Exception ignored) {}
        }
    }
}
