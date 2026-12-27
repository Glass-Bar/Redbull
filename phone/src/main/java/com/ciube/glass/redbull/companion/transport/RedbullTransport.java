package com.ciube.glass.redbull.companion.transport;

public interface RedbullTransport {
    byte TYPE_NAV_UPDATE = 0x01;
    byte TYPE_CONTROL = 0x02;

    interface Listener {
        void onConnected();
        void onDisconnected();
        void onDataReceived(byte[] data, byte type);
        void onError(String message);
    }

    void start();
    void stop();
    void sendData(byte[] data, byte type);
    boolean isConnected();
}
