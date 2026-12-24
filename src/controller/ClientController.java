package controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntConsumer;
import javax.swing.SwingUtilities;
import model.MatchHistoryEntry;
import model.PlayerProfile;
import model.PlayerStatistics;
import model.RoomSettings;
import model.enums.ActionType;
import model.enums.ChatChannel;
import model.enums.GamePhase;
import network.GameClient;
import network.GameClientListener;
import network.MessageType;
import network.NetworkMessage;
import view.PlayerViewData;
import view.page.GamePanel;
import view.page.LobbyPanel;

public class ClientController implements GameClientListener {

    private final GameClient client;
    private final ExecutorService sendExecutor;
    private final ClientSession session;
    private final ClientMessageDispatcher dispatcher;

    private LobbyPanel lobbyPanel;
    private GamePanel gamePanel;
    private int nextRequestId;
    private volatile int localAvatarIndex = 1;
    private IntConsumer onAvatarUpdated;

    private Runnable onMatchStarted;
    private Runnable onReturnToLobby;
    private Runnable onRoomExited;
    private Runnable onDisconnectedToLogin;
    private AuthListener authListener;
    private final Map<Integer, ProfileCallback> profileCallbacks = new HashMap<>();
    private final Map<Integer, AvatarUpdateCallback> avatarCallbacks = new HashMap<>();
    private final Map<Integer, LeaderboardCallback> leaderboardCallbacks = new HashMap<>();
    private final Map<Integer, MatchHistoryCallback> matchHistoryCallbacks = new HashMap<>();

    public interface ProfileCallback {
        void onSuccess(PlayerProfile profile);
        void onFailure(String message);
    }

    public interface AvatarUpdateCallback {
        void onComplete(boolean success, int avatarIndex, String message);
    }

    public interface LeaderboardCallback {
        void onSuccess(ArrayList<PlayerStatistics> entries);
        void onFailure(String message);
    }

    public interface MatchHistoryCallback {
        void onSuccess(ArrayList<MatchHistoryEntry> entries);
        void onFailure(String message);
    }

    public interface AuthListener {
        void onAuthSuccess(int playerId, String username);
        void onAuthFailure(String reason);
    }

    public ClientController() {
        this(new GameClient());
    }

    public ClientController(GameClient client) {
        if (client == null) {
            throw new IllegalArgumentException("GameClient tidak boleh null.");
        }
        this.client = client;
        this.session = new ClientSession();
        this.dispatcher = new ClientMessageDispatcher(this, session);
        this.client.setListener(this);
        this.sendExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "werewolf-client-sender");
            t.setDaemon(true);
            return t;
        });
    }

    // ---------- Koneksi ----------

    public void connect(String host, int port) throws IOException {
        client.connect(host, port);
        String address = host + ":" + port;
        session.setConnectedAddress(address);
        SwingUtilities.invokeLater(() -> {
            if (lobbyPanel != null) {
                lobbyPanel.setServerAddress(address);
            }
        });
    }

    public void connectToServer(String host, int port) throws IOException {
        connect(host, port);
    }

    public void disconnect() {
        client.disconnect();
        runOnEdt(() -> {
            session.resetAll();
            if (lobbyPanel != null) {
                lobbyPanel.clearRoom();
            }
            if (gamePanel != null) {
                gamePanel.stopTimers();
            }
        });
    }

    public boolean isConnected() {
        return client.isConnected();
    }

    public String getConnectedAddress() {
        return session.getConnectedAddress();
    }

    // ---------- Autentikasi ----------

    public void login(String username, String password) {
        send(MessageType.AUTH_LOGIN, 0, 0, username, password);
    }

    public void register(String username, String password, String displayName) {
        send(MessageType.AUTH_REGISTER, 0, 0, username, password, displayName);
    }

    // ---------- Room & Pengaturan ----------

    public void createRoom() {
        send(MessageType.CREATE_ROOM, 0, 0);
    }

    public void joinRoom(String roomCode) {
        send(MessageType.JOIN_ROOM, 0, 0, roomCode);
    }

    public void leaveRoom() {
        send(MessageType.LEAVE_ROOM, 0, 0);
    }

    public void removePlayer(int targetPlayerId) {
        send(MessageType.REMOVE_PLAYER, 0, 0, String.valueOf(targetPlayerId));
    }

    public void removePlayers(ArrayList<Integer> targetPlayerIds) {
        if (targetPlayerIds == null) {
            return;
        }
        for (Integer targetId : targetPlayerIds) {
            if (targetId != null && targetId > 0 && targetId != getPlayerId()) {
                removePlayer(targetId);
            }
        }
    }

    public void updateRoomSettings(RoomSettings settings) {
        if (settings == null) {
            return;
        }
        send(
            MessageType.ROOM_SETTINGS_UPDATE,
            0,
            0,
            String.valueOf(settings.getNightDurationSeconds()),
            String.valueOf(settings.getDiscussionDurationSeconds()),
            String.valueOf(settings.getVotingDurationSeconds()),
            String.valueOf(settings.getMaxPlayers()),
            String.valueOf(settings.isEarlyAdvanceEnabled())
        );
    }

    public void addBot() {
        send(MessageType.ADD_BOT, 0, 0);
    }

    public void removeBot() {
        send(MessageType.REMOVE_BOT, 0, 0);
    }

    public void startMatch() {
        send(MessageType.START_MATCH, 0, 0);
    }

    public void returnToLobby() {
        session.resetMatchState();
        if (gamePanel != null) {
            gamePanel.stopTimers();
        }
        if ("CLOSED".equals(session.getRoomStatus())) {
            session.resetRoom();
            if (lobbyPanel != null) {
                lobbyPanel.clearRoom();
                lobbyPanel.showStatus("Room telah ditutup.");
            }
        }
        if (onReturnToLobby != null) {
            onReturnToLobby.run();
        }
    }

    // ---------- Aksi pertandingan ----------

    public boolean submitNightAction(int targetId) {
        ActionType actionType = session.getLocalNightActionType();
        if (!session.canSubmitNightActionNow()) {
            return false;
        }
        session.setNightActionPending(true);
        send(
            MessageType.NIGHT_ACTION,
            session.getCurrentMatchId(),
            session.getCurrentPhaseId(),
            actionType.name(),
            String.valueOf(targetId)
        );
        return true;
    }

    public void submitNightAction(ActionType actionType, int targetId) {
        if (actionType == null || !session.canSubmitNightActionNow()) {
            return;
        }
        session.setNightActionPending(true);
        send(
            MessageType.NIGHT_ACTION,
            session.getCurrentMatchId(),
            session.getCurrentPhaseId(),
            actionType.name(),
            String.valueOf(targetId)
        );
    }

    public boolean submitDayVote(int targetId) {
        if (!session.canSubmitDayVoteNow()) {
            return false;
        }
        session.setDayVotePending(true);
        send(
            MessageType.DAY_VOTE,
            session.getCurrentMatchId(),
            session.getCurrentPhaseId(),
            String.valueOf(targetId)
        );
        return true;
    }

    public void sendChat(ChatChannel channel, String content) {
        if (channel == null || content == null || content.trim().isEmpty()) {
            return;
        }
        send(
            MessageType.CHAT_SEND,
            session.getCurrentMatchId(),
            session.getCurrentPhaseId(),
            channel.name(),
            content.trim()
        );
    }

    public void sendLobbyChat(String content) {
        if (content == null || content.trim().isEmpty()) {
            return;
        }
        send(MessageType.CHAT_SEND, 0, 0, ChatChannel.LOBBY.name(), content.trim());
    }

    // ---------- Profil, Leaderboard & Riwayat ----------

    public void requestPlayerProfile(int targetPlayerId, ProfileCallback callback) {
        int requestId = nextRequestId();
        if (callback != null) {
            synchronized (profileCallbacks) {
                profileCallbacks.put(requestId, callback);
            }
        }
        sendWithRequestId(
            MessageType.PROFILE_REQUEST,
            0,
            0,
            requestId,
            String.valueOf(Math.max(0, targetPlayerId))
        );
    }

    public void updateAvatarIndex(int avatarIndex, AvatarUpdateCallback callback) {
        if (avatarIndex < 1 || avatarIndex > 12) {
            if (callback != null) {
                callback.onComplete(false, avatarIndex, "Nomor avatar harus 1 sampai 12.");
            }
            return;
        }

        int requestId = nextRequestId();
        if (callback != null) {
            synchronized (avatarCallbacks) {
                avatarCallbacks.put(requestId, callback);
            }
        }
        sendWithRequestId(
            MessageType.PROFILE_AVATAR_UPDATE,
            0,
            0,
            requestId,
            String.valueOf(avatarIndex)
        );
    }

    public void requestLeaderboard(int limit, LeaderboardCallback callback) {
        int requestId = nextRequestId();
        if (callback != null) {
            synchronized (leaderboardCallbacks) {
                leaderboardCallbacks.put(requestId, callback);
            }
        }
        sendWithRequestId(
            MessageType.LEADERBOARD_REQUEST,
            0,
            0,
            requestId,
            String.valueOf(Math.max(1, limit))
        );
    }

    public void requestMatchHistory(int targetPlayerId, int limit, MatchHistoryCallback callback) {
        int requestId = nextRequestId();
        if (callback != null) {
            synchronized (matchHistoryCallbacks) {
                matchHistoryCallbacks.put(requestId, callback);
            }
        }
        sendWithRequestId(
            MessageType.MATCH_HISTORY_REQUEST,
            0,
            0,
            requestId,
            String.valueOf(Math.max(0, targetPlayerId)),
            String.valueOf(Math.max(1, limit))
        );
    }

    private int nextRequestId() {
        synchronized (this) {
            return ++nextRequestId;
        }
    }

    private void send(MessageType type, int matchId, int phaseId, String... fields) {
        int requestId = nextRequestId();
        sendWithRequestId(type, matchId, phaseId, requestId, fields);
    }

    private void sendWithRequestId(
            MessageType type,
            int matchId,
            int phaseId,
            int requestId,
            String... fields
    ) {
        NetworkMessage message = new NetworkMessage(type, matchId, phaseId, requestId, fields);

        sendExecutor.submit(() -> {
            try {
                client.send(message);
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    clearPendingActions();
                    deliverRequestFailure(requestId, "Tidak dapat mengirim pesan: " + e.getMessage());
                    showConnectionError("Tidak dapat mengirim pesan: " + e.getMessage());
                });
            }
        });
    }

    void deliverRequestFailure(int requestId, String reason) {
        ProfileCallback profileCallback = removeProfileCallback(requestId);
        if (profileCallback != null) {
            profileCallback.onFailure(reason);
        }

        AvatarUpdateCallback avatarCallback = removeAvatarCallback(requestId);
        if (avatarCallback != null) {
            avatarCallback.onComplete(false, -1, reason);
        }

        LeaderboardCallback leaderboardCallback = removeLeaderboardCallback(requestId);
        if (leaderboardCallback != null) {
            leaderboardCallback.onFailure(reason);
        }

        MatchHistoryCallback historyCallback = removeMatchHistoryCallback(requestId);
        if (historyCallback != null) {
            historyCallback.onFailure(reason);
        }
    }

    ProfileCallback removeProfileCallback(int requestId) {
        synchronized (profileCallbacks) {
            return profileCallbacks.remove(requestId);
        }
    }

    AvatarUpdateCallback removeAvatarCallback(int requestId) {
        synchronized (avatarCallbacks) {
            return avatarCallbacks.remove(requestId);
        }
    }

    LeaderboardCallback removeLeaderboardCallback(int requestId) {
        synchronized (leaderboardCallbacks) {
            return leaderboardCallbacks.remove(requestId);
        }
    }

    MatchHistoryCallback removeMatchHistoryCallback(int requestId) {
        synchronized (matchHistoryCallbacks) {
            return matchHistoryCallbacks.remove(requestId);
        }
    }

    // ---------- Registrasi View ----------

    public void setLobbyPanel(LobbyPanel lobbyPanel) {
        this.lobbyPanel = lobbyPanel;
        if (lobbyPanel != null) {
            lobbyPanel.setLocalPlayerId(session.getPlayerId());
            if (!session.getConnectedAddress().isEmpty()) {
                lobbyPanel.setServerAddress(session.getConnectedAddress());
            }
        }
    }

    public void setGamePanel(GamePanel gamePanel) {
        this.gamePanel = gamePanel;
    }

    public void setOnMatchStarted(Runnable onMatchStarted) {
        this.onMatchStarted = onMatchStarted;
    }

    public void setOnReturnToLobby(Runnable onReturnToLobby) {
        this.onReturnToLobby = onReturnToLobby;
    }

    public void setOnRoomExited(Runnable onRoomExited) {
        this.onRoomExited = onRoomExited;
    }

    public void setOnDisconnectedToLogin(Runnable onDisconnectedToLogin) {
        this.onDisconnectedToLogin = onDisconnectedToLogin;
    }

    public void setAuthListener(AuthListener authListener) {
        this.authListener = authListener;
    }

    public void setOnAvatarUpdated(IntConsumer onAvatarUpdated) {
        this.onAvatarUpdated = onAvatarUpdated;
    }

    public int getLocalAvatarIndex() {
        return localAvatarIndex;
    }

    void setLocalAvatarIndex(int avatarIndex) {
        this.localAvatarIndex = avatarIndex;
    }

    void notifyLocalAvatarUpdated(int avatarIndex) {
        this.localAvatarIndex = avatarIndex;
        if (onAvatarUpdated != null) {
            onAvatarUpdated.accept(avatarIndex);
        }
    }

    LobbyPanel getLobbyPanel() {
        return lobbyPanel;
    }

    GamePanel getGamePanel() {
        return gamePanel;
    }

    AuthListener getAuthListener() {
        return authListener;
    }

    void notifyMatchStarted() {
        if (onMatchStarted != null) {
            onMatchStarted.run();
        }
    }

    void notifyRoomExited() {
        if (onRoomExited != null) {
            onRoomExited.run();
        }
    }

    void markLocalEliminated() {
        session.markLocalEliminated();
        if (gamePanel != null) {
            gamePanel.onLocalEliminated();
        }
    }

    void clearPendingActions() {
        session.clearPendingActions();
        if (gamePanel != null) {
            gamePanel.refreshControls();
        }
    }

    void showConnectionError(String message) {
        String safeMessage = message == null ? "Terjadi kesalahan." : message;
        if (session.getPlayerId() < 0 && authListener != null) {
            authListener.onAuthFailure(safeMessage);
            return;
        }
        if (session.isInGame() && gamePanel != null) {
            gamePanel.showStatus(safeMessage);
        } else if (lobbyPanel != null) {
            lobbyPanel.showStatus(safeMessage);
        } else if (gamePanel != null) {
            gamePanel.showStatus(safeMessage);
        }
    }

    // ---------- Callback GameClient ----------

    @Override
    public void onMessage(NetworkMessage message) {
        SwingUtilities.invokeLater(() -> dispatcher.dispatch(message));
    }

    @Override
    public void onDisconnected(String reason) {
        SwingUtilities.invokeLater(() -> {
            session.resetAll();
            if (lobbyPanel != null) {
                lobbyPanel.clearRoom();
                lobbyPanel.showStatus(reason);
            }
            if (gamePanel != null) {
                gamePanel.stopTimers();
                gamePanel.showStatus(reason);
            }
            if (onDisconnectedToLogin != null) {
                onDisconnectedToLogin.run();
            }
            if (authListener != null) {
                authListener.onAuthFailure(reason);
            }
        });
    }

    private static void runOnEdt(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }

    // ---------- Query View ke ClientSession ----------

    public boolean canStartMatch() { return session.canStartMatch(); }
    public boolean isValidRoomCode(String code) { return session.isValidRoomCode(code); }
    public ActionType getLocalNightActionType() { return session.getLocalNightActionType(); }
    public boolean canTargetAtNight(PlayerViewData target) { return session.canTargetAtNight(target); }
    public boolean needsNightActionConfirmation() { return session.needsNightActionConfirmation(); }
    public boolean canWriteChat(ChatChannel channel) { return session.canWriteChat(channel); }
    public boolean canAccessWerewolfChat() { return session.canAccessWerewolfChat(); }
    public boolean canAccessGhostChat() { return session.canAccessGhostChat(); }
    public boolean canSubmitNightActionNow() { return session.canSubmitNightActionNow(); }
    public boolean canSubmitDayVoteNow() { return session.canSubmitDayVoteNow(); }
    public boolean hasDayVote() { return session.hasDayVote(); }
    public String getRoleInstruction() { return session.getRoleInstruction(); }
    public String getRoleDescription() { return session.getRoleDescription(); }
    public String displayRoleName(String role) { return session.displayRoleName(role); }
    public String displayPhaseName(GamePhase phase) { return session.displayPhaseName(phase); }
    public ArrayList<PlayerViewData> getPlayers() { return session.copyPlayers(); }
    public PlayerViewData findPlayerById(int id) { return session.findPlayerById(id); }

    public int getPlayerId() { return session.getPlayerId(); }
    public String getUsername() { return session.getUsername(); }
    public String getLocalRole() { return session.getLocalRole(); }
    public String getLocalFaction() { return session.getLocalFaction(); }
    public boolean isLocalAlive() { return session.isLocalAlive(); }
    public boolean isLocalHost() { return session.isLocalHost(); }
    public GamePhase getCurrentPhase() { return session.getCurrentPhase(); }
    public int getCurrentRound() { return session.getCurrentRound(); }
    public String getRoomCode() { return session.getRoomCode(); }
    public String getRoomStatus() { return session.getRoomStatus(); }
    public int getMaxPlayers() { return session.getMaxPlayers(); }
    public RoomSettings getRoomSettings() { return session.getRoomSettings(); }
    public int getBotCount() { return session.getBotCount(); }
    public GameClient getGameClient() { return client; }
}
