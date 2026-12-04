package app.ihalo.helper;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

/** Opens, puts the Fire TV to sleep, and closes. Also makes sure the power-button watcher runs. */
public class SleepActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PowerWatchService.start(this);
        if (!Sleeper.sleep(this)) {
            Toast.makeText(this, "Sleep is not set up yet (device admin is off)", Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
