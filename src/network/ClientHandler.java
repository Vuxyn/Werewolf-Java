package network;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import model.Player;
import util.AppConfig;

public class ClientHandler extends Thread {

    private final GameServer server;
    private final Socket socket;

    private BufferedReader reader;
    private PrintWriter writer;

    private volatile Player player;
    private volatile boolean running;

    public ClientHandler(GameServer server, Socket socket) throws IOException {
        this.server = server;
        this.socket = socket;
        setDaemon(true);

        socket.setSoTimeout(AppConfig.getHeartbeatTimeoutMs());

        this.reader = new BufferedReader(
            new InputStreamReader(
                socket.getInputStream(),
                StandardCharsets.UTF_8
            )
        );

        this.writer = new PrintWriter(
            socket.getOutputStream(),
            true,
            StandardCharsets.UTF_8
        );

        this.running = true;
    }

    @Override
    public void run() {
        String line;

        try {
            while (running && (line = reader.readLine()) != null) {
                try {
                    NetworkMessage message = ProtocolParser.parse(line);
                    if (message.getType() == MessageType.PING) {
                        send(new NetworkMessage(MessageType.PONG, 0, 0, message.getRequestId()));
                        continue;
                    }
                    if (message.getType() == MessageType.PONG) {
                        continue;
                    }
                    server.handleMessage(this, message);
                } catch (IllegalArgumentException e) {
                    send(new NetworkMessage(
                        MessageType.ERROR,
                        0, 0, 0,
                        "Format pesan tidak valid."
                    ));
                }
            }

        } catch (SocketTimeoutException e) {
            // Heartbeat timeout, koneksi tidak responsif.
        } catch (IOException e) {
            // Client terputus.
        } finally {
            closeConnection();
            server.handleClientDisconnected(this);
        }
    }

    public String getRemoteAddress() {
        if (socket == null || socket.getInetAddress() == null) {
            return "unknown";
        }
        return socket.getInetAddress().getHostAddress();
    }

    public synchronized void send(NetworkMessage message) {
        if (writer != null && message != null && running) {
            writer.println(message.toLine());
        }
    }

    public synchronized void sendRaw(String message) {
        if (writer != null && message != null && running) {
            String clean = message.replace("\r", "").replace("\n", "");
            writer.println(clean);
        }
    }

    public synchronized void closeConnection() {
        running = false;

        try {
            socket.close();
        } catch (IOException e) {
            // Socket sudah ditutup.
        }
    }

    public Player getPlayer() {
        return player;
    }

    public void setPlayer(Player player) {
        this.player = player;
    }

    public boolean isAuthenticated() {
        return player != null;
    }

    public boolean isRunning() {
        return running;
    }
}
