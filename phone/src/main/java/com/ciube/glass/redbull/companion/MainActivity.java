package com.ciube.glass.redbull.companion;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class MainActivity extends AppCompatActivity implements RedbullServerManager.StatusListener {
    private static final int REQ_PERMISSIONS = 1001;

    private RedbullServerManager serverManager;
    private TextView tvServerStatus;
    private TextView tvNotifStatus;
    private TextView tvNavManeuver;
    private TextView tvNavDistance;
    private TextView tvNavInstruction;
    private TextView tvNavEta;
    private Button btnToggleServer;
    private Button btnNotifAccess;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);

        View rootView = findViewById(R.id.root_scroll);
        final int baseLeft = rootView.getPaddingLeft();
        final int baseTop = rootView.getPaddingTop();
        final int baseRight = rootView.getPaddingRight();
        final int baseBottom = rootView.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(
                    baseLeft + bars.left,
                    baseTop + bars.top,
                    baseRight + bars.right,
                    baseBottom + bars.bottom
            );
            return insets;
        });

        serverManager = RedbullServerManager.getInstance(this);

        tvServerStatus = findViewById(R.id.tvServerStatus);
        tvNotifStatus = findViewById(R.id.tvNotifStatus);
        tvNavManeuver = findViewById(R.id.tvNavManeuver);
        tvNavDistance = findViewById(R.id.tvNavDistance);
        tvNavInstruction = findViewById(R.id.tvNavInstruction);
        tvNavEta = findViewById(R.id.tvNavEta);
        btnToggleServer = findViewById(R.id.btnToggleServer);
        btnNotifAccess = findViewById(R.id.btnNotifAccess);

        btnToggleServer.setOnClickListener(v -> toggleServer());
        btnNotifAccess.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        );

        findViewById(R.id.btnTestStraight).setOnClickListener(v ->
                sendTestNav(NavInstruction.Maneuver.STRAIGHT, 0, "350 m", "Continue straight on Corso Italia", "10 min (3.8 km)")
        );
        findViewById(R.id.btnTestLeft).setOnClickListener(v ->
                sendTestNav(NavInstruction.Maneuver.TURN_LEFT, 0, "120 m", "Turn left onto Via Garibaldi", "9 min (3.5 km)")
        );
        findViewById(R.id.btnTestRight).setOnClickListener(v ->
                sendTestNav(NavInstruction.Maneuver.TURN_RIGHT, 0, "80 m", "Turn right onto Via Roma", "8 min (3.4 km)")
        );
        findViewById(R.id.btnTestRoundabout).setOnClickListener(v ->
                sendTestNav(NavInstruction.Maneuver.ROUNDABOUT, 2, "200 m", "At the roundabout, take 2nd exit", "7 min (3.1 km)")
        );
        findViewById(R.id.btnTestClear).setOnClickListener(v ->
                serverManager.publishNavInstruction(NavInstruction.inactive())
        );

        requestNeededPermissions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        serverManager.addListener(this);
        updatePermissionStatus();
        updateServerUi(
                serverManager.isRunning(),
                serverManager.isConnected(),
                serverManager.isConnected() ? "Glass connected" :
                        (serverManager.isRunning() ? "Listening for Glass over Bluetooth..." : "Server stopped")
        );
        updateNavPreview(serverManager.getLastNav());
    }

    @Override
    protected void onPause() {
        super.onPause();
        serverManager.removeListener(this);
    }

    private void sendTestNav(NavInstruction.Maneuver maneuver, int exit, String dist, String instr, String eta) {
        serverManager.publishNavInstruction(new NavInstruction(true, maneuver, exit, dist, instr, eta));
    }

    private void toggleServer() {
        if (serverManager.isRunning()) {
            stopService(new Intent(this, RedbullServerService.class));
        } else {
            if (!hasBluetoothPermissions()) {
                requestNeededPermissions();
                Toast.makeText(this, "Please grant Bluetooth permissions first", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent svc = new Intent(this, RedbullServerService.class);
            ContextCompat.startForegroundService(this, svc);
        }
    }

    private void updatePermissionStatus() {
        Set<String> enabled = NotificationManagerCompat.getEnabledListenerPackages(this);
        boolean notifGranted = enabled.contains(getPackageName());
        tvNotifStatus.setText(notifGranted
                ? "Notification Access: Granted (Maps ready)"
                : "Notification Access: Missing (Tap below to enable)");
        btnNotifAccess.setText(notifGranted ? "Notification Settings" : "Grant Notification Access");
    }

    private void updateServerUi(boolean running, boolean connected, String message) {
        tvServerStatus.setText(message);
        btnToggleServer.setText(running ? "Stop Server" : "Start Server");
    }

    private void updateNavPreview(NavInstruction nav) {
        if (nav == null || !nav.active) {
            tvNavManeuver.setText("IDLE");
            tvNavDistance.setText("--");
            tvNavInstruction.setText("Waiting for Google Maps navigation...");
            tvNavEta.setText("");
            return;
        }
        String label = nav.maneuver;
        if ("ROUNDABOUT".equals(nav.maneuver) && nav.roundaboutExit > 0) {
            label = "ROUNDABOUT (Exit " + nav.roundaboutExit + ")";
        }
        tvNavManeuver.setText(label);
        tvNavDistance.setText(TextUtils.isEmpty(nav.distance) ? "--" : nav.distance);
        tvNavInstruction.setText(TextUtils.isEmpty(nav.instruction) ? "--" : nav.instruction);
        tvNavEta.setText(nav.eta);
    }

    private boolean hasBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private void requestNeededPermissions() {
        List<String> perms = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                    != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.BLUETOOTH_CONNECT);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN)
                    != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.BLUETOOTH_SCAN);
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
        if (!perms.isEmpty()) {
            ActivityCompat.requestPermissions(this, perms.toArray(new String[0]), REQ_PERMISSIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        updatePermissionStatus();
    }

    @Override
    public void onServerStateChanged(boolean running, boolean connected, String message) {
        runOnUiThread(() -> updateServerUi(running, connected, message));
    }

    @Override
    public void onNavUpdated(NavInstruction nav) {
        runOnUiThread(() -> updateNavPreview(nav));
    }
}
