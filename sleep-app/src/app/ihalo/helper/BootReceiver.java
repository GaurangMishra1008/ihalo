package app.ihalo.helper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// Starts the helper at boot and after an update. The setup also sends it settings this way (see Prefs).
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent.getExtras() != null) Prefs.apply(context, intent);
        PowerWatchService.start(context);
    }
}
