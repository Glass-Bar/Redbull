package com.ciube.glass.redbull.receiver;

import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;
import android.widget.RemoteViews;

import com.ciube.glass.redbull.receiver.transport.RedbullTransport;
import com.ciube.glass.redbull.receiver.transport.RfcommTransport;
import com.google.android.glass.timeline.LiveCard;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class RedbullService extends Service implements RedbullTransport.Listener {
    private static final String TAG = "RedbullService";
    private static final String LIVE_CARD_TAG = "redbull_nav_card";

    public interface NavListener {
        void onNavStateChanged(NavState state, boolean connected, String statusText);
    }

    private static final List<NavListener> listeners = new CopyOnWriteArrayList<>();
    private static RedbullService activeInstance;
    private static NavState currentState = NavState.idle();
    private static boolean isConnected = false;
    private static String currentStatus = "Connecting to phone...";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private LiveCard mLiveCard;
    private RedbullTransport transport;

    public static void addListener(NavListener l) {
        if (!listeners.contains(l)) {
            listeners.add(l);
        }
        l.onNavStateChanged(currentState, isConnected, currentStatus);
    }

    public static void removeListener(NavListener l) {
        listeners.remove(l);
    }

    public static void requestReconnect() {
        if (activeInstance != null) {
            activeInstance.reconnectTransport();
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        activeInstance = this;
        transport = new RfcommTransport(this);
        transport.start();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        publishLiveCardIfNeeded();
        if (transport != null && !transport.isConnected()) {
            transport.start();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        activeInstance = null;
        if (transport != null) {
            transport.stop();
            transport = null;
        }
        if (mLiveCard != null && mLiveCard.isPublished()) {
            mLiveCard.unpublish();
            mLiveCard = null;
        }
        isConnected = false;
        currentStatus = "Stopped";
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void reconnectTransport() {
        if (transport != null) {
            transport.stop();
            currentStatus = "Reconnecting...";
            notifyListeners();
            updateLiveCard();
            transport.start();
        }
    }

    private void publishLiveCardIfNeeded() {
        if (mLiveCard == null) {
            mLiveCard = new LiveCard(this, LIVE_CARD_TAG);
            Intent menuIntent = new Intent(this, MenuActivity.class);
            menuIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            mLiveCard.setAction(PendingIntent.getActivity(this, 0, menuIntent, PendingIntent.FLAG_UPDATE_CURRENT));
            updateLiveCard();
            mLiveCard.publish(LiveCard.PublishMode.SILENT);
            Log.d(TAG, "Published Redbull LiveCard");
        }
    }

    private void updateLiveCard() {
        if (mLiveCard == null) return;
        RemoteViews views = new RemoteViews(getPackageName(), R.layout.live_card_nav);

        if (!currentState.active) {
            views.setImageViewResource(R.id.lc_icon, R.drawable.ic_nav_50);
            views.setTextViewText(R.id.lc_distance, "Redbull");
            views.setTextViewText(R.id.lc_instruction, currentStatus);
            views.setTextViewText(R.id.lc_eta, isConnected ? "Phone connected" : "Waiting for phone");
        } else {
            views.setImageViewResource(R.id.lc_icon, iconForManeuver(currentState.maneuver));
            views.setTextViewText(R.id.lc_distance,
                    TextUtils.isEmpty(currentState.distance) ? currentState.maneuver : currentState.distance);
            views.setTextViewText(R.id.lc_instruction,
                    TextUtils.isEmpty(currentState.instruction) ? currentState.maneuver : currentState.instruction);
            views.setTextViewText(R.id.lc_eta, currentState.eta);
        }

        mLiveCard.setViews(views);
    }

    private int iconForManeuver(String maneuver) {
        if (maneuver == null) return R.drawable.ic_nav_50;
        switch (maneuver) {
            case "TURN_LEFT":
            case "SLIGHT_LEFT":
            case "SHARP_LEFT":
                return R.drawable.ic_maneuver_left;
            case "TURN_RIGHT":
            case "SLIGHT_RIGHT":
            case "SHARP_RIGHT":
                return R.drawable.ic_maneuver_right;
            case "ROUNDABOUT":
                return R.drawable.ic_maneuver_roundabout;
            default:
                return R.drawable.ic_nav_50;
        }
    }

    private void notifyListeners() {
        mainHandler.post(() -> {
            for (NavListener l : listeners) {
                l.onNavStateChanged(currentState, isConnected, currentStatus);
            }
        });
    }

    @Override
    public void onConnected() {
        isConnected = true;
        currentStatus = "Connected — waiting for Maps";
        if (transport != null) {
            transport.sendData("SYNC_NAV".getBytes(StandardCharsets.UTF_8), RedbullTransport.TYPE_CONTROL);
        }
        mainHandler.post(() -> {
            updateLiveCard();
            notifyListeners();
        });
    }

    @Override
    public void onDisconnected() {
        isConnected = false;
        currentStatus = "Disconnected — retrying...";
        mainHandler.post(() -> {
            updateLiveCard();
            notifyListeners();
        });
    }

    @Override
    public void onDataReceived(byte[] data, byte type) {
        if (type == RedbullTransport.TYPE_NAV_UPDATE) {
            String json = new String(data, StandardCharsets.UTF_8);
            currentState = NavState.fromJson(json);
            if (!currentState.active) {
                currentStatus = "Connected — waiting for Maps";
            } else {
                currentStatus = "Navigating";
            }
            mainHandler.post(() -> {
                updateLiveCard();
                notifyListeners();
            });
        }
    }

    @Override
    public void onError(String message) {
        isConnected = false;
        currentStatus = message != null ? message : "Bluetooth error";
        mainHandler.post(() -> {
            updateLiveCard();
            notifyListeners();
        });
    }
}
