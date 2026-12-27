package com.ciube.glass.redbull.receiver;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.TextView;

import com.google.android.glass.touchpad.Gesture;
import com.google.android.glass.touchpad.GestureDetector;

public class NavigationActivity extends Activity implements RedbullService.NavListener {
    private GestureDetector mGestureDetector;

    // Pre-cached views (zero inflation on updates)
    private ManeuverView maneuverView;
    private TextView tvDistance;
    private TextView tvInstruction;
    private TextView tvEta;
    private TextView tvStatus;
    private boolean keepScreenOn = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_navigation);

        maneuverView = findViewById(R.id.maneuver_view);
        tvDistance = findViewById(R.id.tv_distance);
        tvInstruction = findViewById(R.id.tv_instruction);
        tvEta = findViewById(R.id.tv_eta);
        tvStatus = findViewById(R.id.tv_status);

        mGestureDetector = new GestureDetector(this);
        mGestureDetector.setBaseListener(gesture -> {
            if (gesture == Gesture.TAP) {
                openOptionsMenu();
                return true;
            } else if (gesture == Gesture.SWIPE_DOWN) {
                finish();
                return true;
            }
            return false;
        });

        // Start background LiveCard & RFCOMM service
        startService(new Intent(this, RedbullService.class));
    }

    @Override
    protected void onResume() {
        super.onResume();
        RedbullService.addListener(this);
    }

    @Override
    protected void onPause() {
        RedbullService.removeListener(this);
        super.onPause();
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (mGestureDetector != null) {
            return mGestureDetector.onMotionEvent(event);
        }
        return super.onGenericMotionEvent(event);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.nav_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_reconnect) {
            RedbullService.requestReconnect();
            return true;
        } else if (id == R.id.action_toggle_screen) {
            keepScreenOn = !keepScreenOn;
            if (keepScreenOn) {
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
            return true;
        } else if (id == R.id.action_stop) {
            stopService(new Intent(this, RedbullService.class));
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onNavStateChanged(NavState state, boolean connected, String statusText) {
        if (state == null || !state.active) {
            maneuverView.setManeuver("UNKNOWN", 0);
            tvDistance.setText("Redbull");
            tvInstruction.setText(statusText);
            tvEta.setText(connected ? "Phone connected" : "Pair phone & start companion");
            tvStatus.setText(connected ? "BT: OK" : "BT: OFF");
            return;
        }

        maneuverView.setManeuver(state.maneuver, state.roundaboutExit);
        tvDistance.setText(TextUtils.isEmpty(state.distance) ? state.maneuver : state.distance);
        tvInstruction.setText(TextUtils.isEmpty(state.instruction) ? state.maneuver : state.instruction);
        tvEta.setText(state.eta);
        tvStatus.setText(connected ? "LIVE" : "BT: LOST");
    }
}
