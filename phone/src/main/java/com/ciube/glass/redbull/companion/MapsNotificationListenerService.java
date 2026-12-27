package com.ciube.glass.redbull.companion;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

public class MapsNotificationListenerService extends NotificationListenerService {
    private static final String TAG = "MapsNotifListener";

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        Log.d(TAG, "NotificationListener connected");
        try {
            StatusBarNotification[] active = getActiveNotifications();
            if (active != null) {
                for (StatusBarNotification sbn : active) {
                    handlePosted(sbn);
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to inspect active notifications", e);
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        handlePosted(sbn);
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn != null && RedbullConstants.MAPS_PACKAGE.equals(sbn.getPackageName())) {
            NavInstruction parsed = MapsNotificationParser.parse(sbn);
            if (parsed != null || RedbullServerManager.getInstance(this).getLastNav().active) {
                Log.d(TAG, "Google Maps navigation notification removed");
                RedbullServerManager.getInstance(this).publishNavInstruction(NavInstruction.inactive());
            }
        }
    }

    private void handlePosted(StatusBarNotification sbn) {
        if (sbn == null || !RedbullConstants.MAPS_PACKAGE.equals(sbn.getPackageName())) {
            return;
        }
        NavInstruction nav = MapsNotificationParser.parse(sbn);
        if (nav != null) {
            RedbullServerManager.getInstance(this).publishNavInstruction(nav);
        }
    }
}
