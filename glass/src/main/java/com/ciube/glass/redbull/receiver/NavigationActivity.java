package com.ciube.glass.redbull.receiver;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import com.google.android.glass.touchpad.Gesture;
import com.google.android.glass.touchpad.GestureDetector;

public class NavigationActivity extends Activity implements RedbullService.NavListener {
    private static final long SETTING_INDICATOR_TIMEOUT_MS = 2500L;

    private GestureDetector mGestureDetector;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    // Pre-cached views (zero inflation on updates)
    private ManeuverView maneuverView;
    private TextView tvDistance;
    private TextView tvEta;
    private TextView tvStatus;
    private TextView tvSettingIndicator;

    private boolean keepScreenOn = true;
    private boolean isNavigating = false;

    private final Runnable hideSettingIndicatorRunnable = () -> {
        if (tvSettingIndicator != null) {
            tvSettingIndicator.setVisibility(View.GONE);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyKeepScreenOnFlag();
        setContentView(R.layout.activity_navigation);

        maneuverView = findViewById(R.id.maneuver_view);
        tvDistance = findViewById(R.id.tv_distance);
        tvEta = findViewById(R.id.tv_eta);
        tvStatus = findViewById(R.id.tv_status);
        tvSettingIndicator = findViewById(R.id.tv_setting_indicator);

        mGestureDetector = new GestureDetector(this);
        mGestureDetector.setBaseListener(gesture -> {
            if (gesture == Gesture.TAP) {
                openOptionsMenu();
                return true;
            } else if (gesture == Gesture.SWIPE_DOWN) {
                RedbullService.setUserDismissedHud(true);
                finish();
                return true;
            }
            return false;
        });

        RedbullService.setUserDismissedHud(false);
        startService(new Intent(this, RedbullService.class));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        RedbullService.setUserDismissedHud(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyKeepScreenOnFlag();
        RedbullService.addListener(this);
    }

    @Override
    protected void onPause() {
        RedbullService.removeListener(this);
        uiHandler.removeCallbacks(hideSettingIndicatorRunnable);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        // Window-level flag only — ensure it is cleared and never alters OS system settings
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        super.onDestroy();
    }

    private void applyKeepScreenOnFlag() {
        if (keepScreenOn) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void showSettingIndicator(boolean autoHide) {
        uiHandler.removeCallbacks(hideSettingIndicatorRunnable);
        tvSettingIndicator.setText(keepScreenOn ? "Always On: ON" : "Always On: OFF");
        tvSettingIndicator.setTextColor(keepScreenOn ? 0xFF3DDC84 : 0xFFFFB020);
        tvSettingIndicator.setVisibility(View.VISIBLE);
        if (autoHide) {
            uiHandler.postDelayed(hideSettingIndicatorRunnable, SETTING_INDICATOR_TIMEOUT_MS);
        }
    }

    private void hideSettingIndicator() {
        uiHandler.removeCallbacks(hideSettingIndicatorRunnable);
        tvSettingIndicator.setVisibility(View.GONE);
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
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem toggleItem = menu.findItem(R.id.action_toggle_screen);
        if (toggleItem != null) {
            toggleItem.setTitle(keepScreenOn ? "Always On: ON" : "Always On: OFF");
        }
        showSettingIndicator(false);
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public void onOptionsMenuClosed(Menu menu) {
        super.onOptionsMenuClosed(menu);
        if (isNavigating) {
            hideSettingIndicator();
        } else {
            showSettingIndicator(true);
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_reconnect) {
            RedbullService.requestReconnect();
            return true;
        } else if (id == R.id.action_toggle_screen) {
            keepScreenOn = !keepScreenOn;
            applyKeepScreenOnFlag();
            showSettingIndicator(true);
            return true;
        } else if (id == R.id.action_stop) {
            RedbullService.setUserDismissedHud(true);
            stopService(new Intent(this, RedbullService.class));
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onNavStateChanged(NavState state, boolean connected, String statusText) {
        if (state == null || !state.active) {
            isNavigating = false;
            maneuverView.setManeuver("UNKNOWN", 0);
            tvDistance.setText(connected ? "Ready" : "Redbull");
            tvEta.setText(connected ? "Waiting for Maps" : "BT disconnected");
            tvStatus.setText(connected ? "BT: OK" : "BT: OFF");
            return;
        }

        isNavigating = true;
        hideSettingIndicator();
        maneuverView.setManeuver(state.maneuver, state.roundaboutExit);
        tvDistance.setText(TextUtils.isEmpty(state.distance) ? state.maneuver : state.distance);
        tvEta.setText(state.eta);
        tvStatus.setText(connected ? "LIVE" : "BT: LOST");
    }
}
