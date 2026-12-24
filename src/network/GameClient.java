package network;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import util.AppConfig;

public class GameClient implements Runnable {

    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;

    private Thread readerThread;
    private ScheduledExecutorService heartbeatExecutor;

    private volatile boolean connected;
    private volatile boolean intentionalDisconnect;
    private int connectionId;

    private volatile GameClientListener listener;

    public GameClient() {
        connected = false;
        connectionId = 0;
    }

    public synchronized void setListener(GameClientListener listener) {
        this.listener = listener;
    }

    public synchronized void connect(String host, int port) throws IOException {
        if (connected) {
            return;
        }

        intentionalDisconnect = false;
        int myConnectionId = ++connectionId;
        Socket newSocket = null;
        BufferedReader localReader;
        try {
            newSocket = SocketTransportFactory.createConnectedClientSocket(host, port, 5000);

            localReader = new BufferedReader(
                new InputStreamReader(
                    newSocket.getInputStream(),
                    StandardCharsets.UTF_8
                )
            );

            writer = new PrintWriter(
                newSocket.getOutputStream(),
                true,
                StandardCharsets.UTF_8
            );

            reader = localReader;
            socket = newSocket;
            connected = true;
        } catch (IOException e) {
            if (newSocket != null) {
                try {
                    newSocket.close();
                } catch (IOException ignored) {
                    // Socket gagal dibuka.
                }
            }
            socket = null;
            reader = null;
            writer = null;
            connected = false;
            throw e;
        }

        startHeartbeat(myConnectionId);

        readerThread = new Thread(
            () -> readLoop(myConnectionId, localReader),
            "werewolf-client-reader"
        );

        readerThread.setDaemon(true);
        readerThread.start();
    }

    private void startHeartbeat(int myConnectionId) {
        stopHeartbeat();
        int intervalMs = AppConfig.getHeartbeatIntervalMs();
        heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "werewolf-client-heartbeat");
            t.setDaemon(true);
            return t;
        });
        heartbeatExecutor.scheduleAtFixedRate(() -> {
            if (!isCurrentConnection(myConnectionId)) {
                return;
            }
            try {
                send(new NetworkMessage(MessageType.PING, 0, 0, 0));
            } catch (IOException e) {
                // Akan ditangani oleh readLoop ketika koneksi terputus.
            }
        }, intervalMs, intervalMs, TimeUnit.MILLISECONDS);
    }

    private void stopHeartbeat() {
        if (heartbeatExecutor != null) {
            heartbeatExecutor.shutdownNow();
            heartbeatExecutor = null;
        }
    }

    public synchronized void send(NetworkMessage message) throws IOException {
        if (!connected || writer == null || message == null) {
            throw new IOException("Client belum terhubung.");
        }

        writer.println(message.toLine());

        if (writer.checkError()) {
            throw new IOException("Gagal mengirim pesan ke server.");
        }
    }

    @Override
    public void run() {
        readLoop(connectionId, this.reader);
    }

    private void readLoop(int myConnectionId, BufferedReader localReader) {
        String line;

        try {
            while (isCurrentConnection(myConnectionId) && localReader != null && (line = localReader.readLine()) != null) {
                try {
                    NetworkMessage message = ProtocolParser.parse(line);
                    if (message.getType() == MessageType.PONG) {
                        continue;
                    }
                    if (message.getType() == MessageType.PING) {
                        try {
                            send(new NetworkMessage(MessageType.PONG, 0, 0, message.getRequestId()));
                        } catch (IOException ignored) {
                            // Abaikan jika gagal membalas PING.
                        }
                        continue;
                    }
                    GameClientListener currentListener = listener;
                    if (currentListener != null) {
                        currentListener.onMessage(message);
                    }
                } catch (IllegalArgumentException e) {
                    // Pesan tidak valid diabaikan.
                }
            }
        } catch (IOException e) {
            // Koneksi terputus.
        } finally {
            boolean shouldNotify = closeIfCurrent(myConnectionId);
            GameClientListener currentListener = listener;
            if (shouldNotify && currentListener != null) {
                currentListener.onDisconnected("Koneksi ke Host terputus.");
            }
        }
    }

    private synchronized boolean isCurrentConnection(int myConnectionId) {
        return connected && connectionId == myConnectionId;
    }

    private synchronized boolean closeIfCurrent(int myConnectionId) {
        if (connectionId != myConnectionId) {
            return false;
        }
        boolean wasIntentional = intentionalDisconnect;
        closeResources();
        return !wasIntentional;
    }

    public synchronized void disconnect() {
        connectionId++;
        intentionalDisconnect = true;
        closeResources();
    }

    private synchronized void closeResources() {
        connected = false;
        stopHeartbeat();

        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException e) {
            // Koneksi sudah ditutup.
        }

        socket = null;
        reader = null;
        writer = null;
    }

    public boolean isConnected() {
        return connected;
    }
}
