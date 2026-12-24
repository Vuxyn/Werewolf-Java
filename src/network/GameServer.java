package network;

import dao.DatabaseManager;
import dao.contracts.MatchDao;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Player;
import model.PlayerAccount;
import model.Room;
import model.enums.ConnectionStatus;
import model.enums.RoomStatus;
import service.AccountService;
import service.BotAiService;
import service.ChatService;
import service.GameEngine;
import service.LeaderboardService;
import service.PlayerProfileService;
import service.RoomService;
import util.AppConfig;
import util.AppLogger;
import util.AuthRateLimiter;

public class GameServer {

    public static final int DEFAULT_PORT = 5000;
    private static final Logger LOGGER = AppLogger.getLogger(GameServer.class);

    private final RoomService roomService;
    private final GameEngine templateGameEngine;
    private final MatchDao matchDao;
    private final ServerMessageRouter router;
    private final PlayerProfileService profileService;
    private final LeaderboardService leaderboardService;
    private final AuthRateLimiter authRateLimiter;

    private final ArrayList<ClientHandler> clients;
    private final Map<Integer, RoomRuntime> roomRuntimes;
    private final Map<Integer, ScheduledFuture<?>> pendingDisconnectTimers;
    private final ScheduledExecutorService reconnectScheduler;

    private ServerSocket serverSocket;
    private Thread acceptThread;

    private volatile boolean running;
    private int nextPlayerId;

    public GameServer(
            AccountService accountService,
            RoomService roomService,
            GameEngine gameEngine
    ) {
        if (accountService == null || roomService == null || gameEngine == null) {
            throw new IllegalArgumentException(
                "Service dan GameEngine tidak boleh null."
            );
        }

        this.roomService = roomService;
        this.templateGameEngine = gameEngine;
        this.matchDao = gameEngine.getMatchDao();

        this.clients = new ArrayList<>();
        this.roomRuntimes = new ConcurrentHashMap<>();
        this.pendingDisconnectTimers = new ConcurrentHashMap<>();
        this.reconnectScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "werewolf-reconnect-grace");
            t.setDaemon(true);
            return t;
        });

        this.running = false;
        this.nextPlayerId = 0;

        this.profileService = new PlayerProfileService();
        this.leaderboardService = new LeaderboardService();
        this.authRateLimiter = new AuthRateLimiter();
        this.router = new ServerMessageRouter(
            this,
            accountService,
            roomService,
            profileService,
            leaderboardService,
            authRateLimiter
        );
    }

    public synchronized void startServer() throws IOException {
        startServer(DEFAULT_PORT);
    }

    public synchronized void startServer(int port) throws IOException {
        if (running) {
            return;
        }

        serverSocket = SocketTransportFactory.createServerSocket(port);
        running = true;

        acceptThread = new Thread(
            () -> acceptConnections(),
            "werewolf-server-accept"
        );

        acceptThread.setDaemon(true);
        acceptThread.start();
        LOGGER.info("GameServer aktif di port " + port + " (TLS=" + AppConfig.isTlsEnabled() + ").");
    }

    private void acceptConnections() {
        while (running) {
            Socket socket = null;
            try {
                socket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(this, socket);

                synchronized (clients) {
                    if (!running) {
                        handler.closeConnection();
                        return;
                    }
                    clients.add(handler);
                }

                handler.start();

            } catch (IOException e) {
                if (socket != null) {
                    try {
                        socket.close();
                    } catch (IOException ignored) {
                        // Socket gagal ditutup.
                    }
                }
                if (running) {
                    LOGGER.log(Level.WARNING, "Gagal menerima koneksi: " + e.getMessage(), e);
                }
            }
        }
    }

    public synchronized void stopServer() {
        running = false;
        templateGameEngine.getPhaseTimer().stop();

        for (ScheduledFuture<?> timer : pendingDisconnectTimers.values()) {
            timer.cancel(false);
        }
        pendingDisconnectTimers.clear();
        reconnectScheduler.shutdownNow();

        for (RoomRuntime runtime : roomRuntimes.values()) {
            runtime.stop();
        }
        roomRuntimes.clear();

        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException e) {
            LOGGER.warning("Gagal menutup server socket: " + e.getMessage());
        }

        ArrayList<ClientHandler> copy = snapshotClients();
        synchronized (clients) {
            clients.clear();
        }
        for (ClientHandler client : copy) {
            client.closeConnection();
        }

        DatabaseManager.shutdownPool();
    }

    public boolean isRunning() {
        return running;
    }

    public void handleMessage(ClientHandler handler, NetworkMessage message) {
        router.route(handler, message);
    }

    RoomRuntime getOrCreateRuntime(Room room) {
        if (room == null) {
            return null;
        }
        return roomRuntimes.computeIfAbsent(room.getId(), id -> {
            ChatService chat = new ChatService();
            GameEngine engine = new GameEngine(null, chat, matchDao);
            engine.applySettings(room.getSettings());
            BotAiService botAi = new BotAiService();
            ServerGameBroadcaster broadcaster = new ServerGameBroadcaster(
                this,
                room,
                roomService,
                engine,
                chat,
                botAi
            );
            return new RoomRuntime(room, engine, chat, broadcaster, botAi);
        });
    }

    RoomRuntime getRuntime(Room room) {
        return room == null ? null : roomRuntimes.get(room.getId());
    }

    void cleanupClosedRoom(int roomId) {
        RoomRuntime removed = roomRuntimes.remove(roomId);
        if (removed != null) {
            removed.stop();
        }
    }

    synchronized Player createBotPlayer(Room room) {
        int botIndex = room == null ? 0 : room.getBotCount();
        String name = BotAiService.nextBotName(botIndex);
        while (room != null && hasDisplayName(room, name)) {
            botIndex++;
            name = BotAiService.nextBotName(botIndex);
        }
        return new Player(++nextPlayerId, null, name, false, true);
    }

    private static boolean hasDisplayName(Room room, String name) {
        for (Player existing : room.getPlayers()) {
            if (name.equalsIgnoreCase(existing.getDisplayName())) {
                return true;
            }
        }
        return false;
    }

    public void handleClientDisconnected(ClientHandler handler) {
        synchronized (clients) {
            clients.remove(handler);
        }

        if (!running) {
            return;
        }

        Player player = handler.getPlayer();
        if (player == null) {
            return;
        }

        // Jika handler ini sudah digantikan oleh koneksi reconnect baru, abaikan.
        ClientHandler activeHandler = findHandler(player.getId());
        if (activeHandler != null && activeHandler != handler) {
            return;
        }

        Room room = roomService.getRoomForPlayer(player.getId());
        boolean wasPlaying = room != null && room.getStatus() == RoomStatus.PLAYING;
        int previousHostId = room == null ? -1 : room.getHostPlayerId();

        roomService.handleDisconnect(player);

        if (room == null) {
            return;
        }

        RoomRuntime runtime = getRuntime(room);
        if (room.getStatus() == RoomStatus.CLOSED) {
            if (!wasPlaying) {
                broadcastToRoom(
                    room,
                    new NetworkMessage(
                        MessageType.ROOM_CLOSED,
                        0, 0, 0,
                        "Seluruh pemain telah keluar. Room ditutup."
                    )
                );
            }
            cleanupClosedRoom(room.getId());
            return;
        }

        if (wasPlaying && runtime != null) {
            int graceSeconds = AppConfig.getReconnectGraceSeconds();
            int accountId = player.getAccount() == null ? -1 : player.getAccount().getId();
            if (graceSeconds > 0 && accountId > 0 && !reconnectScheduler.isShutdown()) {
                scheduleReconnectTimeout(room, runtime, player, accountId, graceSeconds);
                runtime.getBroadcaster().addSystemLog(
                    room,
                    player.getDisplayName() + " terputus. Menunggu reconnect selama " + graceSeconds + " detik."
                );
                runtime.getBroadcaster().sendRoomSnapshot(room);
                return;
            }
            runtime.getGameEngine().handlePlayerDisconnect(player.getId());
        }

        if (runtime != null) {
            if (!wasPlaying && previousHostId != room.getHostPlayerId() && room.getHostPlayer() != null) {
                runtime.getBroadcaster().addSystemLog(
                    room,
                    player.getDisplayName() + " terputus. Host dipindahkan ke "
                        + room.getHostPlayer().getDisplayName() + "."
                );
            } else {
                runtime.getBroadcaster().addSystemLog(
                    room,
                    player.getDisplayName() + " terputus dari server."
                );
            }
            runtime.getBroadcaster().sendRoomSnapshot(room);
            if (wasPlaying) {
                runtime.getBroadcaster().broadcastVoteSnapshot(room);
            }
        }
    }

    private void scheduleReconnectTimeout(
            Room room,
            RoomRuntime runtime,
            Player player,
            int accountId,
            int graceSeconds
    ) {
        cancelReconnectTimer(accountId);
        ScheduledFuture<?> future = reconnectScheduler.schedule(() -> {
            pendingDisconnectTimers.remove(accountId);
            if (!running || player.isConnected() || room.getStatus() != RoomStatus.PLAYING) {
                return;
            }
            runtime.getGameEngine().handlePlayerDisconnect(player.getId());
            runtime.getBroadcaster().addSystemLog(
                room,
                player.getDisplayName() + " gagal reconnect tepat waktu dan dinyatakan gugur."
            );
            runtime.getBroadcaster().sendRoomSnapshot(room);
            runtime.getBroadcaster().broadcastVoteSnapshot(room);
        }, graceSeconds, TimeUnit.SECONDS);
        pendingDisconnectTimers.put(accountId, future);
    }

    void cancelReconnectTimer(int accountId) {
        if (accountId <= 0) {
            return;
        }
        ScheduledFuture<?> existing = pendingDisconnectTimers.remove(accountId);
        if (existing != null) {
            existing.cancel(false);
        }
    }

    ArrayList<ClientHandler> snapshotClients() {
        synchronized (clients) {
            return new ArrayList<>(clients);
        }
    }

    boolean isAccountLoggedIn(int accountId) {
        if (accountId <= 0) {
            return false;
        }
        for (ClientHandler client : snapshotClients()) {
            Player player = client.getPlayer();
            if (player != null
                    && player.getAccount() != null
                    && player.getAccount().getId() == accountId
                    && client.isRunning()) {
                return true;
            }
        }
        return false;
    }

    synchronized Player tryRegisterAuthenticatedPlayer(
            ClientHandler handler,
            PlayerAccount account,
            String displayName
    ) {
        if (account != null && isAccountLoggedIn(account.getId())) {
            return null;
        }

        // Cek apakah pemain sedang dalam grace period reconnect pada pertandingan aktif.
        if (account != null) {
            Room existingRoom = roomService.findRoomByAccountId(account.getId());
            if (existingRoom != null && existingRoom.getStatus() == RoomStatus.PLAYING) {
                Player existingPlayer = existingRoom.findPlayerByAccountId(account.getId());
                if (existingPlayer != null && !existingPlayer.isConnected()) {
                    cancelReconnectTimer(account.getId());
                    existingPlayer.setConnectionStatus(ConnectionStatus.CONNECTED);
                    handler.setPlayer(existingPlayer);
                    return existingPlayer;
                }
            }
        }

        Player player = new Player(++nextPlayerId, account, displayName, false);
        handler.setPlayer(player);
        return player;
    }

    ClientHandler findHandler(int playerId) {
        for (ClientHandler client : snapshotClients()) {
            Player player = client.getPlayer();
            if (player != null && player.getId() == playerId) {
                return client;
            }
        }
        return null;
    }

    void sendError(ClientHandler handler, int requestId, String message) {
        handler.send(new NetworkMessage(
            MessageType.ERROR,
            0, 0, requestId,
            message
        ));
    }

    void broadcastToRoom(Room room, NetworkMessage message) {
        for (ClientHandler client : snapshotClients()) {
            Player player = client.getPlayer();
            if (player != null && room.findPlayerById(player.getId()) != null) {
                client.send(message);
            }
        }
    }

    public void broadcast(NetworkMessage message) {
        for (ClientHandler client : snapshotClients()) {
            client.send(message);
        }
    }

    public void broadcast(String message) {
        for (ClientHandler client : snapshotClients()) {
            client.sendRaw(message);
        }
    }

    public void sendPrivate(int playerId, String message) {
        sendPrivate(
            playerId,
            new NetworkMessage(
                MessageType.PRIVATE_NOTICE,
                0, 0, 0,
                message
            )
        );
    }

    public void sendPrivate(int playerId, NetworkMessage message) {
        ClientHandler handler = findHandler(playerId);
        if (handler != null) {
            handler.send(message);
        }
    }

    public int getActiveRoomRuntimeCount() {
        return roomRuntimes.size();
    }
}
