package controller;

import java.util.ArrayList;
import model.Room;
import model.RoomSettings;
import model.enums.ActionType;
import model.enums.ChatChannel;
import model.enums.GamePhase;
import model.roles.RoleRegistry;
import view.PlayerViewData;

class ClientSession {

    private int playerId = -1;
    private String username = "";
    private volatile String connectedAddress = "";
    private int currentMatchId;
    private int currentPhaseId;
    private int currentRound;

    private String roomCode = "";
    private String roomStatus = "CLOSED";
    private int maxPlayers = Room.MAX_PLAYERS;
    private RoomSettings roomSettings = new RoomSettings();
    private int botCount;
    private boolean localHost;
    private boolean inGame;

    private String localRole = "";
    private String localFaction = "";
    private boolean localAlive = true;
    private GamePhase currentPhase = GamePhase.LOBBY;
    private boolean eliminatedNotified;

    private boolean nightActionPending;
    private boolean nightActionLocked;
    private int dayVoteInteractions;
    private boolean dayVotePending;
    private boolean dayVoteLocked;

    private final ArrayList<PlayerViewData> players = new ArrayList<>();

    void resetAll() {
        playerId = -1;
        username = "";
        connectedAddress = "";
        maxPlayers = Room.MAX_PLAYERS;
        roomSettings = new RoomSettings();
        botCount = 0;
        resetRoom();
    }

    void resetRoom() {
        roomCode = "";
        roomStatus = "CLOSED";
        roomSettings = new RoomSettings();
        botCount = 0;
        localHost = false;
        players.clear();
        resetMatchState();
    }

    void resetMatchState() {
        inGame = false;
        currentMatchId = 0;
        currentPhaseId = 0;
        currentRound = 0;
        localRole = "";
        localFaction = "";
        localAlive = true;
        eliminatedNotified = false;
        currentPhase = GamePhase.LOBBY;
        nightActionPending = false;
        nightActionLocked = false;
        dayVoteInteractions = 0;
        dayVotePending = false;
        dayVoteLocked = false;
    }

    void prepareForNewMatch() {
        inGame = true;
        localAlive = true;
        eliminatedNotified = false;
        nightActionPending = false;
        nightActionLocked = false;
        dayVoteInteractions = 0;
        dayVotePending = false;
        dayVoteLocked = false;
    }

    void onPhaseEntered(GamePhase next, int round) {
        currentPhase = next;
        currentRound = round;
        if (next == GamePhase.NIGHT) {
            nightActionPending = false;
            nightActionLocked = false;
            dayVoteInteractions = 0;
            dayVotePending = false;
            dayVoteLocked = false;
        } else if (next == GamePhase.DAY_VOTING) {
            dayVoteInteractions = 0;
            dayVotePending = false;
            dayVoteLocked = false;
        }
    }

    void markLocalEliminated() {
        localAlive = false;
        eliminatedNotified = true;
        nightActionLocked = true;
        nightActionPending = false;
        dayVoteLocked = true;
        dayVotePending = false;
    }

    void clearPendingActions() {
        nightActionPending = false;
        dayVotePending = false;
    }

    void clearPlayersForSnapshot() {
        players.clear();
        localHost = false;
    }

    void upsertPlayer(PlayerViewData row) {
        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).getId() == row.getId()) {
                players.set(i, row);
                return;
            }
        }
        players.add(row);
    }

    PlayerViewData findPlayerById(int id) {
        for (PlayerViewData player : players) {
            if (player.getId() == id) {
                return player;
            }
        }
        return null;
    }

    ArrayList<PlayerViewData> copyPlayers() {
        return new ArrayList<>(players);
    }

    boolean canStartMatch() {
        if (!localHost || !"WAITING".equals(roomStatus) || roomCode.isEmpty()) {
            return false;
        }
        if (players.size() < Room.MIN_PLAYERS) {
            return false;
        }
        for (PlayerViewData player : players) {
            if (!player.isConnected()) {
                return false;
            }
        }
        return true;
    }

    boolean isValidRoomCode(String code) {
        if (code == null || code.length() != 6) {
            return false;
        }
        for (int i = 0; i < code.length(); i++) {
            if (!Character.isDigit(code.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    ActionType getLocalNightActionType() {
        return RoleRegistry.getNightAction(localRole);
    }

    boolean canTargetAtNight(PlayerViewData target) {
        if (target == null || !target.isAlive()) {
            return false;
        }
        if (target.getId() == playerId && !RoleRegistry.canTargetSelf(localRole)) {
            return false;
        }
        return true;
    }

    boolean needsNightActionConfirmation() {
        return RoleRegistry.needsNightConfirmation(localRole);
    }

    boolean locksAfterFirstNightAction() {
        return RoleRegistry.locksAfterFirstNightAction(localRole);
    }

    boolean canWriteChat(ChatChannel channel) {
        if (channel == ChatChannel.PUBLIC) {
            return localAlive && currentPhase == GamePhase.DAY_DISCUSSION;
        }
        if (channel == ChatChannel.WEREWOLF) {
            return localAlive && RoleRegistry.hasWerewolfChatAccess(localRole) && currentPhase == GamePhase.NIGHT;
        }
        if (channel == ChatChannel.GHOST) {
            return !localAlive
                && currentPhase != GamePhase.LOBBY
                && currentPhase != GamePhase.FINISHED;
        }
        return false;
    }

    boolean canAccessWerewolfChat() {
        return localAlive && RoleRegistry.hasWerewolfChatAccess(localRole);
    }

    boolean canAccessGhostChat() {
        return !localAlive;
    }

    boolean canSubmitNightActionNow() {
        return localAlive
            && currentPhase == GamePhase.NIGHT
            && !nightActionPending
            && !nightActionLocked
            && getLocalNightActionType() != ActionType.NONE;
    }

    boolean canSubmitDayVoteNow() {
        return localAlive
            && currentPhase == GamePhase.DAY_VOTING
            && !dayVotePending
            && !dayVoteLocked;
    }

    String getRoleInstruction() {
        return RoleRegistry.getInstruction(localRole);
    }

    String getRoleDescription() {
        return RoleRegistry.getDescription(localRole);
    }

    String displayRoleName(String role) {
        return RoleRegistry.getDisplayName(role);
    }

    String displayPhaseName(GamePhase phase) {
        if (phase == null) {
            return "Menunggu Pertandingan";
        }
        switch (phase) {
            case NIGHT: return "Malam Menyelimuti Desa";
            case DAWN: return "Fajar Menyingsing";
            case DAY_DISCUSSION: return "Sidang Desa";
            case DAY_VOTING: return "Voting Siang";
            case FINISHED: return "Pertandingan Selesai";
            default: return "Menunggu Pertandingan";
        }
    }

    String recordVoteAccepted() {
        dayVoteInteractions++;
        if (dayVoteInteractions >= 2) {
            dayVoteLocked = true;
            return "Suara berhasil dikunci.";
        }
        return "Pilihan sementara tersimpan. Pilih sekali lagi untuk mengunci.";
    }

    int getPlayerId() { return playerId; }
    void setPlayerId(int playerId) { this.playerId = playerId; }
    String getUsername() { return username; }
    void setUsername(String username) { this.username = username == null ? "" : username; }
    String getConnectedAddress() { return connectedAddress; }
    void setConnectedAddress(String address) { this.connectedAddress = address == null ? "" : address; }
    int getCurrentMatchId() { return currentMatchId; }
    void setCurrentMatchId(int matchId) { this.currentMatchId = matchId; }
    int getCurrentPhaseId() { return currentPhaseId; }
    void setCurrentPhaseId(int phaseId) { this.currentPhaseId = phaseId; }
    int getCurrentRound() { return currentRound; }
    String getRoomCode() { return roomCode; }
    void setRoomCode(String roomCode) { this.roomCode = roomCode == null ? "" : roomCode; }
    String getRoomStatus() { return roomStatus; }
    void setRoomStatus(String roomStatus) { this.roomStatus = roomStatus == null ? "CLOSED" : roomStatus; }
    int getMaxPlayers() { return maxPlayers; }
    void setMaxPlayers(int maxPlayers) { this.maxPlayers = maxPlayers; }
    RoomSettings getRoomSettings() { return roomSettings; }
    void setRoomSettings(RoomSettings settings) {
        if (settings != null) {
            this.roomSettings = settings;
            this.maxPlayers = settings.getMaxPlayers();
        }
    }
    int getBotCount() { return botCount; }
    void setBotCount(int botCount) { this.botCount = Math.max(0, botCount); }
    boolean isLocalHost() { return localHost; }
    void setLocalHost(boolean localHost) { this.localHost = localHost; }
    boolean isInGame() { return inGame; }
    void setInGame(boolean inGame) { this.inGame = inGame; }
    String getLocalRole() { return localRole; }
    void setLocalRole(String localRole) { this.localRole = localRole == null ? "" : localRole; }
    String getLocalFaction() { return localFaction; }
    void setLocalFaction(String localFaction) { this.localFaction = localFaction == null ? "" : localFaction; }
    boolean isLocalAlive() { return localAlive; }
    void setLocalAlive(boolean localAlive) { this.localAlive = localAlive; }
    boolean isEliminatedNotified() { return eliminatedNotified; }
    GamePhase getCurrentPhase() { return currentPhase; }
    void setCurrentPhase(GamePhase phase) { this.currentPhase = phase; }
    void setNightActionPending(boolean pending) { this.nightActionPending = pending; }
    void setNightActionLocked(boolean locked) { this.nightActionLocked = locked; }
    void setDayVotePending(boolean pending) { this.dayVotePending = pending; }
    boolean hasDayVote() { return dayVoteInteractions > 0; }
    int getPlayerCount() { return players.size(); }
}
