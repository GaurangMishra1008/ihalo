package app.ihalo.helper;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Lists the paired Bluetooth devices; the one picked becomes the favourite and connects. */
public class BtPickActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xEE121218);
        root.setPadding(160, 90, 160, 60);

        TextView title = new TextView(this);
        title.setText("Favourite Bluetooth device");
        title.setTextColor(Color.WHITE);
        title.setTextSize(34);
        root.addView(title);
        TextView hint = new TextView(this);
        hint.setText("Pick one. The button on the home screen will then connect or disconnect it. "
                + "To pair a new device, use Settings › Remotes & Bluetooth Devices first.");
        hint.setTextColor(0xB3FFFFFF);
        hint.setTextSize(18);
        hint.setPadding(0, 16, 0, 30);
        root.addView(hint);

        BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
        final List<BluetoothDevice> devices = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        String fav = BtConnectActivity.prefs(this).getString(BtConnectActivity.KEY_ADDR, "");
        if (bt != null) {
            for (BluetoothDevice d : bt.getBondedDevices()) {
                String n = d.getName() == null ? d.getAddress() : d.getName();
                if (n.toLowerCase().contains("remote")) continue; // the Fire TV remote itself
                devices.add(d);
                labels.add((d.getAddress().equals(fav) ? "★  " : "     ") + n);
            }
        }
        if (devices.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("No paired devices. Pair one in Settings › Remotes & Bluetooth Devices.");
            none.setTextColor(Color.WHITE);
            none.setTextSize(22);
            root.addView(none);
        }
        ListView list = new ListView(this);
        list.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, labels) {
            @Override public View getView(int pos, View v, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, v, parent);
                t.setTextColor(Color.WHITE);
                t.setTextSize(26);
                t.setGravity(Gravity.CENTER_VERTICAL);
                t.setPadding(24, 22, 24, 22);
                return t;
            }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> a, View v, int pos, long id) {
                BluetoothDevice d = devices.get(pos);
                BtConnectActivity.prefs(BtPickActivity.this).edit()
                        .putString(BtConnectActivity.KEY_ADDR, d.getAddress())
                        .putString(BtConnectActivity.KEY_NAME, d.getName() == null ? d.getAddress() : d.getName())
                        .apply();
                startActivity(new Intent(BtPickActivity.this, BtConnectActivity.class));
                finish();
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        list.requestFocus();
    }
}
