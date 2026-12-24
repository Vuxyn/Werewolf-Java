package controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import model.MatchHistoryEntry;
import model.PlayerProfile;
import model.PlayerStatistics;
import model.Room;
import model.RoomSettings;
import model.enums.AccountStatus;
import model.enums.ChatChannel;
import model.enums.Faction;
import model.enums.GamePhase;
import model.enums.MatchOutcome;
import model.enums.RoleType;
import network.MessageType;
import network.NetworkMessage;
import view.PlayerViewData;
import view.page.GamePanel;
import view.page.LobbyPanel;

final class ClientMessageDispatcher {

    private final ClientController controller;
    private final ClientSession session;

    ClientMessageDispatcher(ClientController controller, ClientSession session) {
        this.controller = controller;
        this.session = session;
    }

    void dispatch(NetworkMessage message) {
        if (message == null) {
            return;
        }

        LobbyPanel lobbyPanel = controller.getLobbyPanel();
        GamePanel gamePanel = controller.getGamePanel();

        switch (message.getType()) {
            case AUTH_OK:
                handleAuthOk(message, lobbyPanel, gamePanel);
                break;
            case AUTH_FAILED:
                ClientController.AuthListener authListener = controller.getAuthListener();
                if (authListener != null) {
                    authListener.onAuthFailure(message.getField(0));
                } else {
                    controller.showConnectionError(message.getField(0));
                }
                break;
            case ERROR:
                controller.clearPendingActions();
                controller.deliverRequestFailure(message.getRequestId(), message.getField(0));
                controller.showConnectionError(message.getField(0));
                break;
            case PROFILE_RESPONSE:
                handleProfileResponse(message);
                break;
            case PROFILE_AVATAR_UPDATED:
                handleAvatarUpdated(message);
                break;
            case LEADERBOARD_RESPONSE:
                handleLeaderboardResponse(message);
                break;
            case MATCH_HISTORY_RESPONSE:
                handleMatchHistoryResponse(message);
                break;
            case ROOM_CREATED:
            case ROOM_JOINED:
                handleRoomEntered(message, lobbyPanel);
                break;
            case ROOM_UPDATED:
                handleRoomUpdated(message, lobbyPanel, gamePanel);
                break;
            case ROOM_SETTINGS_UPDATED:
                handleRoomSettingsUpdated(message, lobbyPanel);
                break;
            case PLAYER_INFO:
                handlePlayerInfo(message, lobbyPanel, gamePanel);
                break;
            case PLAYER_REMOVED:
            case ROOM_LEFT:
            case ROOM_CLOSED:
                handleRoomExited(message.getField(0), lobbyPanel, gamePanel);
                break;
            case PHASE_CHANGED:
                handlePhaseChanged(message, gamePanel);
                break;
            case ROLE_ASSIGNED:
                session.setLocalRole(message.getField(0));
                session.setLocalFaction(message.getField(1));
                if (gamePanel != null) {
                    gamePanel.refreshRoleAndControls();
                }
                break;
            case ACTION_RESULT:
                handleActionResult(Boolean.parseBoolean(message.getField(0)), message.getField(1), gamePanel);
                break;
            case VOTE_RESULT:
                handleVoteResult(Boolean.parseBoolean(message.getField(0)), message.getField(1), gamePanel);
                break;
            case VOTE_UPDATE:
                handleVoteUpdate(message, gamePanel);
                break;
            case CHAT_MESSAGE:
                handleChatMessage(message, lobbyPanel, gamePanel);
                break;
            case PRIVATE_NOTICE:
                if (gamePanel != null) {
                    String targetName = message.getField(1);
                    String roleCode = message.getField(2);
                    if (targetName != null && !targetName.isEmpty() && roleCode != null && !roleCode.isEmpty()) {
                        gamePanel.showSeerInspection(targetName, roleCode);
                    } else {
                        gamePanel.showPrivateNotice(message.getField(0));
                    }
                }
                break;
            case PLAYER_ELIMINATED:
                handlePlayerEliminated(message, gamePanel);
                break;
            case ROLE_REVEAL:
                if (gamePanel != null) {
                    gamePanel.addFinalRole(
                        parseInt(message.getField(0), -1),
                        message.getField(1),
                        message.getField(2),
                        message.getField(3)
                    );
                }
                break;
            case MATCH_FINISHED:
                session.setCurrentPhase(GamePhase.FINISHED);
                if (gamePanel != null) {
                    gamePanel.showMatchResult(message.getField(0), message.getField(1));
                }
                break;
            default:
                break;
        }
    }

    private void handleAuthOk(NetworkMessage message, LobbyPanel lobbyPanel, GamePanel gamePanel) {
        int id = parseInt(message.getField(0), -1);
        String name = message.getField(1);
        int avatar = parseInt(message.getField(2), 1);
        if (avatar < 1 || avatar > 12) {
            avatar = 1;
        }
        controller.setLocalAvatarIndex(avatar);
        session.setPlayerId(id);
        session.setUsername(name);
        if (lobbyPanel != null) {
            lobbyPanel.setLocalPlayerId(id);
        }
        if (gamePanel != null) {
            gamePanel.setLocalPlayerId(id);
        }
        ClientController.AuthListener authListener = controller.getAuthListener();
        if (authListener != null) {
            authListener.onAuthSuccess(id, session.getUsername());
        }
    }

    private void handleRoomEntered(NetworkMessage message, LobbyPanel lobbyPanel) {
        session.setRoomCode(message.getField(0));
        session.setRoomStatus(message.getField(1) == null ? "WAITING" : message.getField(1));
        session.setMaxPlayers(parseInt(message.getField(2), Room.MAX_PLAYERS));
        if (lobbyPanel != null) {
            lobbyPanel.setRoomInfo(
                session.getRoomCode(),
                session.getRoomStatus(),
                Math.max(1, session.getPlayerCount()),
                session.getMaxPlayers()
            );
            lobbyPanel.showStatus(
                message.getType() == MessageType.ROOM_CREATED
                    ? "Room berhasil dibuat. Bagikan kode kepada teman."
                    : "Berhasil bergabung ke room."
            );
        }
    }

    private void handleRoomUpdated(NetworkMessage message, LobbyPanel lobbyPanel, GamePanel gamePanel) {
        session.setRoomCode(message.getField(0));
        session.setRoomStatus(message.getField(1));
        int count = parseInt(message.getField(2), 0);
        session.setMaxPlayers(parseInt(message.getField(3), Room.MAX_PLAYERS));
        session.clearPlayersForSnapshot();

        if (lobbyPanel != null) {
            lobbyPanel.beginPlayerSnapshot();
            lobbyPanel.setRoomInfo(session.getRoomCode(), session.getRoomStatus(), count, session.getMaxPlayers());
        }
        if (gamePanel != null) {
            gamePanel.beginPlayerSnapshot();
        }
    }

    private void handleRoomSettingsUpdated(NetworkMessage message, LobbyPanel lobbyPanel) {
        RoomSettings settings = new RoomSettings(
            parseInt(message.getField(0), RoomSettings.DEFAULT_NIGHT_SECONDS),
            parseInt(message.getField(1), RoomSettings.DEFAULT_DISCUSSION_SECONDS),
            parseInt(message.getField(2), RoomSettings.DEFAULT_VOTING_SECONDS),
            parseInt(message.getField(3), RoomSettings.DEFAULT_MAX_PLAYERS),
            Boolean.parseBoolean(message.getField(4))
        );
        int botCount = parseInt(message.getField(5), 0);
        session.setRoomSettings(settings);
        session.setBotCount(botCount);
        if (lobbyPanel != null) {
            lobbyPanel.updateRoomSettings(settings, botCount);
        }
    }

    private void handlePlayerInfo(NetworkMessage message, LobbyPanel lobbyPanel, GamePanel gamePanel) {
        int id = parseInt(message.getField(0), -1);
        boolean alive = Boolean.parseBoolean(message.getField(3));
        boolean host = Boolean.parseBoolean(message.getField(4));
        String role = message.getField(5);
        int avatarIndex = parseInt(message.getField(6), Math.floorMod(id - 1, 12) + 1);
        String username = message.getField(7);

        session.upsertPlayer(new PlayerViewData(
            id,
            message.getField(1),
            username,
            message.getField(2),
            alive,
            host,
            role,
            avatarIndex
        ));

        if (id == session.getPlayerId()) {
            session.setLocalHost(host);
            session.setLocalAlive(alive);
            if (role != null && !"UNKNOWN".equals(role) && !"UNASSIGNED".equals(role)) {
                session.setLocalRole(role);
            }
            if (!alive && session.isInGame() && !session.isEliminatedNotified()) {
                controller.markLocalEliminated();
            }
        }

        ArrayList<PlayerViewData> snapshot = session.copyPlayers();
        if (lobbyPanel != null) {
            lobbyPanel.refreshPlayers(snapshot);
        }
        if (gamePanel != null) {
            gamePanel.refreshPlayers(snapshot);
        }
    }

    private void handleProfileResponse(NetworkMessage message) {
        ClientController.ProfileCallback callback = controller.removeProfileCallback(message.getRequestId());
        if (callback == null) {
            return;
        }

        try {
            PlayerProfile profile = new PlayerProfile(
                parseInt(message.getField(0), -1),
                message.getField(1),
                message.getField(2),
                AccountStatus.valueOf(message.getField(3)),
                parseInt(message.getField(4), 1),
                parseInt(message.getField(5), 0),
                parseInt(message.getField(6), 0),
                parseInt(message.getField(7), 0),
                parseInt(message.getField(8), 0),
                parseInt(message.getField(9), 0),
                parseInt(message.getField(10), 0),
                message.getField(11),
                parseInt(message.getField(12), 0)
            );
            callback.onSuccess(profile);
        } catch (Exception e) {
            callback.onFailure("Data profil dari server tidak dapat dibaca.");
        }
    }

    private void handleAvatarUpdated(NetworkMessage message) {
        ClientController.AvatarUpdateCallback callback = controller.removeAvatarCallback(message.getRequestId());
        boolean success = Boolean.parseBoolean(message.getField(0));
        int avatarIndex = parseInt(message.getField(1), -1);
        String status = message.getField(2);
        if (success && avatarIndex >= 1 && avatarIndex <= 12) {
            controller.notifyLocalAvatarUpdated(avatarIndex);
        }
        if (callback != null) {
            callback.onComplete(success, avatarIndex, status);
        }
    }

    private void handleLeaderboardResponse(NetworkMessage message) {
        ClientController.LeaderboardCallback callback = controller.removeLeaderboardCallback(message.getRequestId());
        if (callback == null) {
            return;
        }
        ArrayList<PlayerStatistics> rows = new ArrayList<>();
        String[] fields = message.getFields();
        if (fields != null) {
            for (String row : fields) {
                if (row == null || row.isEmpty()) {
                    continue;
                }
                String[] parts = row.split(",", -1);
                if (parts.length < 6) {
                    continue;
                }
                rows.add(new PlayerStatistics(
                    parseInt(parts[0], 0),
                    parts[1],
                    parseInt(parts[2], 0),
                    parseInt(parts[3], 0),
                    parseInt(parts[5], 0),
                    parseInt(parts[4], 0)
                ));
            }
        }
        callback.onSuccess(rows);
    }

    private void handleMatchHistoryResponse(NetworkMessage message) {
        ClientController.MatchHistoryCallback callback = controller.removeMatchHistoryCallback(message.getRequestId());
        if (callback == null) {
            return;
        }
        ArrayList<MatchHistoryEntry> entries = new ArrayList<>();
        String[] fields = message.getFields();
        if (fields != null) {
            for (String row : fields) {
                if (row == null || row.isEmpty()) {
                    continue;
                }
                String[] parts = row.split(",", -1);
                if (parts.length < 9) {
                    continue;
                }
                entries.add(new MatchHistoryEntry(
                    parseInt(parts[0], 0),
                    parseFaction(parts[1]),
                    parseOutcome(parts[2]),
                    null,
                    parseDateTime(parts[8]),
                    parseInt(parts[3], 0),
                    parseLong(parts[4], 0L),
                    parseRoleType(parts[5]),
                    parseFaction(parts[6]),
                    parts[7]
                ));
            }
        }
        callback.onSuccess(entries);
    }

    private void handleRoomExited(String reason, LobbyPanel lobbyPanel, GamePanel gamePanel) {
        session.resetRoom();
        if (lobbyPanel != null) {
            lobbyPanel.clearRoom();
            lobbyPanel.showStatus(reason);
        }
        if (gamePanel != null) {
            gamePanel.stopTimers();
        }
        controller.notifyRoomExited();
    }

    private void handlePhaseChanged(NetworkMessage message, GamePanel gamePanel) {
        String phaseName = message.getField(0);
        int round = parseInt(message.getField(1), 0);
        int duration = parseInt(message.getField(2), 0);

        GamePhase next;
        try {
            next = GamePhase.valueOf(phaseName);
        } catch (Exception ex) {
            controller.showConnectionError("Fase permainan tidak dikenali: " + phaseName);
            return;
        }

        boolean isNewMatch = next != GamePhase.LOBBY
            && next != GamePhase.FINISHED
            && (!session.isInGame() || message.getMatchId() != session.getCurrentMatchId());

        session.setCurrentMatchId(message.getMatchId());
        session.setCurrentPhaseId(message.getPhaseId());

        if (isNewMatch) {
            session.prepareForNewMatch();
            if (gamePanel != null) {
                gamePanel.resetForNewMatch();
            }
            controller.notifyMatchStarted();
        }

        GamePhase oldPhase = session.getCurrentPhase();
        session.onPhaseEntered(next, round);
        if (gamePanel != null) {
            gamePanel.updatePhase(oldPhase, next, round, duration);
        }
    }

    private void handleActionResult(boolean accepted, String message, GamePanel gamePanel) {
        session.setNightActionPending(false);
        if (accepted && session.locksAfterFirstNightAction()) {
            session.setNightActionLocked(true);
        }
        if (gamePanel != null) {
            gamePanel.updateActionResult(accepted, message);
        }
    }

    private void handleVoteResult(boolean accepted, String message, GamePanel gamePanel) {
        session.setDayVotePending(false);
        String displayMessage = accepted ? session.recordVoteAccepted() : message;
        if (gamePanel != null) {
            gamePanel.updateVoteResult(accepted, displayMessage);
        }
    }

    private void handleVoteUpdate(NetworkMessage message, GamePanel gamePanel) {
        if (message.getMatchId() != session.getCurrentMatchId()
                || message.getPhaseId() != session.getCurrentPhaseId()) {
            return;
        }
        Map<Integer, Integer> voterToTarget = new LinkedHashMap<>();
        Set<Integer> lockedVoters = new HashSet<>();
        String[] fields = message.getFields();
        if (fields != null) {
            for (String entry : fields) {
                if (entry == null || entry.isEmpty()) {
                    continue;
                }
                String[] parts = entry.split(",", -1);
                if (parts.length < 2) {
                    continue;
                }
                int voterId = parseInt(parts[0], -1);
                int targetId = parseInt(parts[1], -1);
                boolean locked = parts.length >= 3 && Boolean.parseBoolean(parts[2]);
                if (voterId > 0 && targetId > 0) {
                    voterToTarget.put(voterId, targetId);
                    if (locked) {
                        lockedVoters.add(voterId);
                    }
                }
            }
        }
        if (gamePanel != null) {
            gamePanel.updateDayVotes(voterToTarget, lockedVoters);
        }
    }

    private void handleChatMessage(NetworkMessage message, LobbyPanel lobbyPanel, GamePanel gamePanel) {
        String sender = message.getField(1);
        ChatChannel channel;
        try {
            channel = ChatChannel.valueOf(message.getField(2));
        } catch (Exception ex) {
            return;
        }
        String content = message.getField(3);

        if (gamePanel != null) {
            gamePanel.appendChatMessage(channel, sender, content);
        }
        if (lobbyPanel != null) {
            if (channel == ChatChannel.SYSTEM_LOG) {
                lobbyPanel.appendSystemLog(content);
            } else if (channel == ChatChannel.LOBBY) {
                lobbyPanel.appendLobbyChat(sender, content, false);
            }
        }
    }

    private void handlePlayerEliminated(NetworkMessage message, GamePanel gamePanel) {
        int id = parseInt(message.getField(0), -1);
        String cause = message.getField(1);
        boolean blocked = Boolean.parseBoolean(message.getField(2));
        String role = message.getField(3);

        if (!blocked) {
            PlayerViewData target = session.findPlayerById(id);
            if (target != null) {
                target.setAlive(false);
                target.setRole(role);
            }
            if (id == session.getPlayerId()) {
                controller.markLocalEliminated();
            }
        }
        if (gamePanel != null) {
            gamePanel.showElimination(id, cause, blocked, role);
        }
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static long parseLong(String value, long fallback) {
        try {
            return Long.parseLong(value);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static Faction parseFaction(String raw) {
        if (raw == null || raw.isEmpty() || "NONE".equals(raw)) {
            return null;
        }
        try {
            return Faction.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static MatchOutcome parseOutcome(String raw) {
        try {
            return MatchOutcome.valueOf(raw);
        } catch (Exception e) {
            return MatchOutcome.DRAW;
        }
    }

    private static RoleType parseRoleType(String raw) {
        if (raw == null || raw.isEmpty() || "UNKNOWN".equals(raw)) {
            return null;
        }
        try {
            return RoleType.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static LocalDateTime parseDateTime(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(raw);
        } catch (Exception e) {
            return null;
        }
    }
}
