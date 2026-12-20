package com.nishustore.app;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;
import android.net.VpnService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import dev.dev7.lib.v2ray.V2rayController;
import dev.dev7.lib.v2ray.utils.Utilities;
import dev.dev7.lib.v2ray.utils.V2rayConfigs;
import dev.dev7.lib.v2ray.utils.V2rayConstants;

@RequiresApi(api = Build.VERSION_CODES.N)
public class NishuVpnTileService extends TileService {

    public static final String PREFS_NAME = "nishu_vpn_prefs";
    public static final String KEY_SAVED_CONFIG = "saved_config";
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final BroadcastReceiver tileBroadcastReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && intent.getExtras() != null) {
                Object stateObj = intent.getExtras().get(V2rayConstants.SERVICE_CONNECTION_STATE_BROADCAST_EXTRA);
                if (stateObj instanceof V2rayConstants.CONNECTION_STATES) {
                    V2rayConfigs.connectionState = (V2rayConstants.CONNECTION_STATES) stateObj;
                }
            }
            syncTileState();
        }
    };

    @Override
    public void onStartListening() {
        super.onStartListening();
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(tileBroadcastReceiver, new IntentFilter(V2rayConstants.V2RAY_SERVICE_STATICS_BROADCAST_INTENT), 2);
            } else {
                registerReceiver(tileBroadcastReceiver, new IntentFilter(V2rayConstants.V2RAY_SERVICE_STATICS_BROADCAST_INTENT));
            }
        } catch (Exception ignored) {}
        syncTileState();
    }

    @Override
    public void onStopListening() {
        super.onStopListening();
        try {
            unregisterReceiver(tileBroadcastReceiver);
        } catch (Exception ignored) {}
    }

    @Override
    public void onClick() {
        super.onClick();
        Tile tile = getQsTile();
        if (tile == null) return;

        V2rayConstants.CONNECTION_STATES state = V2rayController.getConnectionState();
        if (state == V2rayConstants.CONNECTION_STATES.CONNECTED || state == V2rayConstants.CONNECTION_STATES.CONNECTING) {
            // Disconnect
            V2rayController.stopV2ray(this);
            V2rayConfigs.connectionState = V2rayConstants.CONNECTION_STATES.DISCONNECTED;
            applyTile(Tile.STATE_INACTIVE, "Disconnected");
            Toast.makeText(this, "NxVPN Disconnected", Toast.LENGTH_SHORT).show();
        } else {
            // Connect
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            String config = prefs.getString(KEY_SAVED_CONFIG, "");

            if (config == null || config.trim().isEmpty()) {
                Toast.makeText(this, "Please import your VPN config in NxVPN first", Toast.LENGTH_LONG).show();
                openAppMainActivity();
                return;
            }

            Intent vpnPrepare = VpnService.prepare(this);
            if (vpnPrepare != null) {
                // VPN permission dialog needed, open MainActivity to prompt
                openAppMainActivity();
                return;
            }

            // Ensure V2Ray configuration model is initialized with app details
            if (V2rayConfigs.currentConfig.applicationIcon == 0) {
                V2rayConfigs.currentConfig.applicationIcon = R.drawable.ic_qs_nishu_vpn;
                V2rayConfigs.currentConfig.applicationName = "NxVPN";
                Utilities.copyAssets(this);
            }

            applyTile(Tile.STATE_UNAVAILABLE, "Connecting...");
            try {
                if (Utilities.refillV2rayConfig("Nishu Store VIP", config.trim(), null)) {
                    V2rayController.startTunnel(this);
                } else {
                    Toast.makeText(this, "Invalid VPN configuration", Toast.LENGTH_SHORT).show();
                    applyTile(Tile.STATE_INACTIVE, "Error");
                }
            } catch (Exception e) {
                Toast.makeText(this, "Connection failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                applyTile(Tile.STATE_INACTIVE, "Error");
            }
        }
    }

    private void openAppMainActivity() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            startActivityAndCollapse(intent);
        } catch (Exception e) {
            startActivity(intent);
        }
    }

    private void syncTileState() {
        handler.post(() -> {
            V2rayConstants.CONNECTION_STATES state = V2rayController.getConnectionState();
            if (state == V2rayConstants.CONNECTION_STATES.CONNECTED) {
                applyTile(Tile.STATE_ACTIVE, "Connected");
            } else if (state == V2rayConstants.CONNECTION_STATES.CONNECTING) {
                applyTile(Tile.STATE_UNAVAILABLE, "Connecting...");
            } else {
                applyTile(Tile.STATE_INACTIVE, "Disconnected");
            }
        });
    }

    @SuppressLint("NewApi")
    private void applyTile(int state, String subtitle) {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setState(state);
        tile.setLabel("NxVPN");
        try {
            tile.setIcon(Icon.createWithResource(this, R.drawable.ic_qs_nishu_vpn));
        } catch (Exception ignored) {}
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setSubtitle(subtitle);
        }
        tile.updateTile();
    }
}
