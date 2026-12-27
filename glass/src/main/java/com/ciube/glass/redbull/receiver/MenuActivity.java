package com.ciube.glass.redbull.receiver;

import android.app.Activity;
import android.content.Intent;
import android.view.Menu;
import android.view.MenuItem;

public class MenuActivity extends Activity {
    private boolean mAttachedToWindow;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        mAttachedToWindow = true;
        openOptionsMenu();
    }

    @Override
    public void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mAttachedToWindow = false;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.live_card_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.menu_open_hud) {
            Intent hud = new Intent(this, NavigationActivity.class);
            hud.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(hud);
            return true;
        } else if (id == R.id.menu_reconnect) {
            RedbullService.requestReconnect();
            return true;
        } else if (id == R.id.menu_stop_service) {
            stopService(new Intent(this, RedbullService.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onOptionsMenuClosed(Menu menu) {
        super.onOptionsMenuClosed(menu);
        if (mAttachedToWindow) {
            finish();
        }
    }
}
