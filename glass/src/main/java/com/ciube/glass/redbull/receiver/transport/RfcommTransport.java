package com.ciube.glass.redbull.receiver.transport;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RfcommTransport implements RedbullTransport {
    private static final String TAG = "RedbullRfcommClient";
    private static final UUID REDBULL_UUID = UUID.fromString("a1b2c3d4-5e6f-4a7b-8c9d-0e1f2a3b4c5d");
    private static final byte MAGIC_BYTE = 0x20;
    private static final int MAX_RETRIES = 6;
    private static final long INITIAL_RETRY_DELAY_MS = 2000;

    private final BluetoothAdapter bluetoothAdapter;
    private final Listener listener;
    private ConnectThread connectThread;
    private ConnectedThread connectedThread;
    private volatile boolean isRunning = false;
    private volatile boolean isConnected = false;
    private int retryCount = 0;
    private final Handler retryHandler = new Handler(Looper.getMainLooper());
    private List<BluetoothDevice> candidateDevices;
    private int currentDeviceIndex = 0;

    public RfcommTransport(Listener listener) {
        this.listener = listener;
        this.bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
    }

    @Override
    public synchronized void start() {
        if (isRunning) return;
        isRunning = true;
        retryCount = 0;
        currentDeviceIndex = 0;
        Log.d(TAG, "Starting RFCOMM Transport...");

        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) {
            isRunning = false;
            listener.onError("Bluetooth is disabled");
            return;
        }

        candidateDevices = new ArrayList<>();
        Set<BluetoothDevice> pairedDevices = bluetoothAdapter.getBondedDevices();
        if (pairedDevices != null) {
            for (BluetoothDevice device : pairedDevices) {
                candidateDevices.add(device);
            }
        }

        if (candidateDevices.isEmpty()) {
            isRunning = false;
            listener.onError("No paired phone found");
            return;
        }

        connectToNextCandidate();
    }

    private synchronized void connectToNextCandidate() {
        if (!isRunning || candidateDevices == null || candidateDevices.isEmpty()) return;
        BluetoothDevice targetDevice = candidateDevices.get(currentDeviceIndex);
        Log.d(TAG, "Connecting to " + targetDevice.getName() + " [" + targetDevice.getAddress() + "]");
        connectThread = new ConnectThread(targetDevice);
        connectThread.start();
    }

    @Override
    public synchronized void stop() {
        isRunning = false;
        isConnected = false;
        retryHandler.removeCallbacksAndMessages(null);
        if (connectThread != null) {
            connectThread.cancel();
            connectThread = null;
        }
        if (connectedThread != null) {
            connectedThread.cancel();
            connectedThread = null;
        }
    }

    @Override
    public synchronized void sendData(final byte[] data, final byte type) {
        if (connectedThread == null || !isConnected) {
            return;
        }
        connectedThread.write(data, type);
    }

    @Override
    public boolean isConnected() {
        return isConnected;
    }

    private synchronized void connectionSuccess(BluetoothSocket socket) {
        if (!isRunning) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            return;
        }
        connectThread = null;
        retryCount = 0;
        connectedThread = new ConnectedThread(socket);
        connectedThread.start();
        isConnected = true;
        listener.onConnected();
    }

    private synchronized void connectionFailed() {
        isConnected = false;
        if (!isRunning) return;

        currentDeviceIndex++;
        if (currentDeviceIndex < candidateDevices.size()) {
            connectToNextCandidate();
            return;
        }

        retryCount++;
        currentDeviceIndex = 0;
        if (retryCount >= MAX_RETRIES) {
            isRunning = false;
            listener.onError("Phone not reachable. Tap to reconnect.");
            return;
        }

        long delay = Math.min(INITIAL_RETRY_DELAY_MS * (1L << (retryCount - 1)), 16000L);
        retryHandler.postDelayed(this::connectToNextCandidate, delay);
    }

    private synchronized void connectionLost() {
        isConnected = false;
        listener.onDisconnected();
        if (isRunning) {
            if (connectedThread != null) {
                connectedThread.cancel();
                connectedThread = null;
            }
            retryCount = 0;
            currentDeviceIndex = 0;
            retryHandler.postDelayed(this::connectToNextCandidate, 2000L);
        }
    }

    private class ConnectThread extends Thread {
        private final BluetoothSocket socket;

        public ConnectThread(BluetoothDevice device) {
            BluetoothSocket tmp = null;
            try {
                tmp = device.createRfcommSocketToServiceRecord(REDBULL_UUID);
            } catch (IOException e) {
                Log.e(TAG, "Socket create() failed", e);
            }
            socket = tmp;
        }

        @Override
        public void run() {
            setName("RedbullConnectThread");
            if (socket == null) {
                connectionFailed();
                return;
            }
            if (bluetoothAdapter.isDiscovering()) {
                bluetoothAdapter.cancelDiscovery();
            }
            try {
                socket.connect();
                connectionSuccess(socket);
            } catch (IOException e) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
                connectionFailed();
            }
        }

        public void cancel() {
            try {
                if (socket != null) socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private class ConnectedThread extends Thread {
        private final BluetoothSocket socket;
        private final InputStream inputStream;
        private final OutputStream outputStream;
        private final ExecutorService writeExecutor = Executors.newSingleThreadExecutor();

        public ConnectedThread(BluetoothSocket socket) {
            this.socket = socket;
            InputStream tmpIn = null;
            OutputStream tmpOut = null;
            try {
                tmpIn = socket.getInputStream();
                tmpOut = socket.getOutputStream();
            } catch (IOException e) {
                Log.e(TAG, "Temp sockets not created", e);
            }
            this.inputStream = tmpIn;
            this.outputStream = tmpOut;
        }

        @Override
        public void run() {
            setName("RedbullConnectedThread");
            while (isRunning && isConnected) {
                try {
                    int b = inputStream.read();
                    if (b == -1) {
                        connectionLost();
                        break;
                    }
                    if ((byte) b != MAGIC_BYTE) {
                        continue;
                    }
                    int typeByte = inputStream.read();
                    if (typeByte == -1) {
                        connectionLost();
                        break;
                    }
                    byte type = (byte) typeByte;
                    byte[] lenBytes = readExact(inputStream, 4);
                    if (lenBytes == null) {
                        connectionLost();
                        break;
                    }
                    int length = ((lenBytes[0] & 0xFF) << 24)
                            | ((lenBytes[1] & 0xFF) << 16)
                            | ((lenBytes[2] & 0xFF) << 8)
                            | (lenBytes[3] & 0xFF);
                    if (length < 0 || length > 1024 * 1024) {
                        continue;
                    }
                    byte[] payload = readExact(inputStream, length);
                    if (payload == null) {
                        connectionLost();
                        break;
                    }
                    listener.onDataReceived(payload, type);
                } catch (IOException e) {
                    connectionLost();
                    break;
                }
            }
        }

        private byte[] readExact(InputStream is, int numBytes) throws IOException {
            byte[] buf = new byte[numBytes];
            int offset = 0;
            while (offset < numBytes) {
                int read = is.read(buf, offset, numBytes - offset);
                if (read == -1) return null;
                offset += read;
            }
            return buf;
        }

        public void write(final byte[] data, final byte type) {
            writeExecutor.execute(() -> {
                try {
                    byte[] header = new byte[6];
                    header[0] = MAGIC_BYTE;
                    header[1] = type;
                    int len = data.length;
                    header[2] = (byte) ((len >> 24) & 0xFF);
                    header[3] = (byte) ((len >> 16) & 0xFF);
                    header[4] = (byte) ((len >> 8) & 0xFF);
                    header[5] = (byte) (len & 0xFF);
                    outputStream.write(header);
                    outputStream.write(data);
                    outputStream.flush();
                } catch (IOException e) {
                    connectionLost();
                }
            });
        }

        public void cancel() {
            try {
                writeExecutor.shutdownNow();
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
