package com.ciube.glass.redbull.companion.transport;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.util.Log;

import com.ciube.glass.redbull.companion.RedbullConstants;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressLint("MissingPermission")
public class RfcommServer implements RedbullTransport {
    private static final String TAG = "RedbullRfcommServer";

    private final BluetoothAdapter bluetoothAdapter;
    private final Listener listener;
    private AcceptThread acceptThread;
    private ConnectedThread connectedThread;
    private volatile boolean isRunning = false;
    private volatile boolean isConnected = false;

    public RfcommServer(Listener listener) {
        this.listener = listener;
        this.bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
    }

    @Override
    public synchronized void start() {
        if (isRunning) return;
        isRunning = true;
        Log.d(TAG, "Starting RFCOMM Server...");

        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) {
            isRunning = false;
            listener.onError("Bluetooth is not enabled");
            return;
        }

        acceptThread = new AcceptThread();
        acceptThread.start();
    }

    @Override
    public synchronized void stop() {
        isRunning = false;
        isConnected = false;
        Log.d(TAG, "Stopping RFCOMM Server...");
        if (acceptThread != null) {
            acceptThread.cancel();
            acceptThread = null;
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

    private synchronized void clientConnected(BluetoothSocket socket) {
        if (!isRunning) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            return;
        }

        if (acceptThread != null) {
            acceptThread.cancel();
            acceptThread = null;
        }

        connectedThread = new ConnectedThread(socket);
        connectedThread.start();
        isConnected = true;
        listener.onConnected();
    }

    private synchronized void connectionLost() {
        boolean wasRunning = isRunning;
        isConnected = false;
        listener.onDisconnected();
        if (wasRunning) {
            Log.d(TAG, "Connection lost, restarting accept loop...");
            if (connectedThread != null) {
                connectedThread.cancel();
                connectedThread = null;
            }
            acceptThread = new AcceptThread();
            acceptThread.start();
        }
    }

    private class AcceptThread extends Thread {
        private final BluetoothServerSocket serverSocket;

        public AcceptThread() {
            BluetoothServerSocket tmp = null;
            try {
                tmp = bluetoothAdapter.listenUsingRfcommWithServiceRecord(
                        "RedbullServer", RedbullConstants.REDBULL_UUID);
            } catch (IOException | SecurityException e) {
                Log.e(TAG, "Server Socket listen() failed", e);
                listener.onError("Bluetooth listen failed: " + e.getMessage());
            }
            serverSocket = tmp;
        }

        @Override
        public void run() {
            setName("RedbullAcceptThread");
            while (isRunning && !isConnected) {
                if (serverSocket == null) {
                    break;
                }
                try {
                    BluetoothSocket socket = serverSocket.accept();
                    if (socket != null) {
                        clientConnected(socket);
                        break;
                    }
                } catch (IOException e) {
                    if (isRunning) {
                        Log.e(TAG, "Server Socket accept() failed", e);
                    }
                    break;
                }
            }
        }

        public void cancel() {
            try {
                if (serverSocket != null) {
                    serverSocket.close();
                }
            } catch (IOException e) {
                Log.e(TAG, "Server Socket close() failed", e);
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
                    if ((byte) b != RedbullConstants.MAGIC_BYTE) {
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
                        Log.e(TAG, "Invalid packet length: " + length);
                        continue;
                    }

                    byte[] payload = readExact(inputStream, length);
                    if (payload == null) {
                        connectionLost();
                        break;
                    }

                    listener.onDataReceived(payload, type);
                } catch (IOException e) {
                    if (isRunning) {
                        Log.d(TAG, "Client disconnected");
                    }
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
                    header[0] = RedbullConstants.MAGIC_BYTE;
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
                    Log.e(TAG, "Error during RFCOMM write", e);
                    connectionLost();
                }
            });
        }

        public void cancel() {
            try {
                writeExecutor.shutdownNow();
                socket.close();
            } catch (IOException e) {
                Log.e(TAG, "Socket close() failed", e);
            }
        }
    }
}
