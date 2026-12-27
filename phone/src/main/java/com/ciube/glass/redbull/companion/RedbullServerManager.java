package com.ciube.glass.redbull.companion;

import android.content.Context;
import android.util.Log;

import com.ciube.glass.redbull.companion.transport.RedbullTransport;
import com.ciube.glass.redbull.companion.transport.RfcommServer;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class RedbullServerManager implements RedbullTransport.Listener {
    private static final String TAG = "RedbullServerManager";
    private static RedbullServerManager instance;

    public interface StatusListener {
        void onServerStateChanged(boolean running, boolean connected, String message);
        void onNavUpdated(NavInstruction nav);
    }

    private final Context context;
    private RedbullTransport transport;
    private boolean isRunning = false;
    private boolean isConnected = false;
    private NavInstruction lastNav = NavInstruction.inactive();
    private final List<StatusListener> listeners = new CopyOnWriteArrayList<>();

    private RedbullServerManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public static synchronized RedbullServerManager getInstance(Context context) {
        if (instance == null) {
            instance = new RedbullServerManager(context);
        }
        return instance;
    }

    public void addListener(StatusListener listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(StatusListener listener) {
        listeners.remove(listener);
    }

    public synchronized void startServer() {
        if (isRunning && transport != null) {
            return;
        }
        isRunning = true;
        isConnected = false;
        transport = new RfcommServer(this);
        transport.start();
        notifyState("Listening for Glass over Bluetooth...");
    }

    public synchronized void stopServer() {
        isRunning = false;
        isConnected = false;
        if (transport != null) {
            transport.stop();
            transport = null;
        }
        notifyState("Server stopped");
    }

    public synchronized boolean isRunning() {
        return isRunning;
    }

    public synchronized boolean isConnected() {
        return isConnected;
    }

    public synchronized NavInstruction getLastNav() {
        return lastNav;
    }

    public synchronized void publishNavInstruction(NavInstruction nav) {
        if (nav == null) return;
        if (nav.sameContent(lastNav)) {
            return;
        }
        lastNav = nav;
        for (StatusListener l : listeners) {
            l.onNavUpdated(nav);
        }
        sendNavToGlass(nav);
    }

    private void sendNavToGlass(NavInstruction nav) {
        if (transport != null && isConnected) {
            byte[] payload = nav.toJson().getBytes(StandardCharsets.UTF_8);
            transport.sendData(payload, RedbullTransport.TYPE_NAV_UPDATE);
            Log.d(TAG, "Sent nav to Glass: " + nav.maneuver + " | " + nav.distance + " | " + nav.instruction);
        }
    }

    private void notifyState(String msg) {
        for (StatusListener l : listeners) {
            l.onServerStateChanged(isRunning, isConnected, msg);
        }
    }

    @Override
    public void onConnected() {
        isConnected = true;
        notifyState("Glass connected");
        if (lastNav != null && lastNav.active) {
            sendNavToGlass(lastNav);
        }
    }

    @Override
    public void onDisconnected() {
        isConnected = false;
        notifyState(isRunning ? "Glass disconnected — listening..." : "Server stopped");
    }

    @Override
    public void onDataReceived(byte[] data, byte type) {
        if (type == RedbullTransport.TYPE_CONTROL) {
            String cmd = new String(data, StandardCharsets.UTF_8);
            Log.d(TAG, "Control from Glass: " + cmd);
            if ("SYNC_NAV".equals(cmd) && lastNav != null) {
                sendNavToGlass(lastNav);
            }
        }
    }

    @Override
    public void onError(String message) {
        Log.e(TAG, "Transport error: " + message);
        notifyState("Error: " + message);
    }
}
