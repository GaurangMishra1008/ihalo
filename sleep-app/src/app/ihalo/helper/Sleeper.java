package app.ihalo.helper;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;

final class Sleeper {
    private Sleeper() {}

    /** Turns the screen off. Returns false if device admin is not active. */
    static boolean sleep(Context c) {
        DevicePolicyManager dpm = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName admin = new ComponentName(c, AdminReceiver.class);
        if (dpm == null || !dpm.isAdminActive(admin)) return false;
        AudioOff.disconnectAll(c); // speakers off first, so they can switch themselves off
        dpm.lockNow();
        return true;
    }
}
