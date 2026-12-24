package network;

import java.util.ArrayList;
import model.ChatMessage;
import model.DeathEvent;
import model.GameState;
import model.MatchResult;
import model.Player;
import model.Room;
import model.RoomSettings;
import model.VoteRecord;
import model.enums.GamePhase;
import model.enums.RoleType;
import model.enums.RoomStatus;
import model.roles.Role;
import service.BotAiService;
import service.ChatService;
import service.GameEngine;
import service.GameEventListener;
import service.RoomService;

class ServerGameBroadcaster implements GameEventListener {

    private final GameServer server;
    private final Room room;
    private final RoomService roomService;
    private final GameEngine gameEngine;
    private final ChatService chatService;
    private final BotAiService botAiService;

    ServerGameBroadcaster(
            GameServer server,
            Room room,
            RoomService roomService,
            GameEngine gameEngine,
            ChatService chatService,
            BotAiService botAiService
    ) {
        this.server = server;
        this.room = room;
        this.roomService = roomService;
        this.gameEngine = gameEngine;
        this.chatService = chatService;
        this.botAiService = botAiService;
    }

    void broadcastChatToAuthorizedPlayers(Room targetRoom, ChatMessage chat) {
        Room activeRoom = targetRoom == null ? this.room : targetRoom;
        if (activeRoom == null || chat == null) {
            return;
        }
        GameState state = gameEngine.getState();
        int matchId = state == null ? 0 : state.getMatchId();
        int phaseId = state == null ? 0 : state.getPhaseId();

        NetworkMessage message = new NetworkMessage(
            MessageType.CHAT_MESSAGE,
            matchId,
            phaseId,
            0,
            String.valueOf(chat.getId()),
            chat.getSenderName(),
            chat.getChannel().name(),
            chat.getContent(),
            chat.getSentAt().toString()
        );

        for (ClientHandler client : server.snapshotClients()) {
            Player recipient = client.getPlayer();
            if (recipient == null) {
                continue;
            }
            if (activeRoom.findPlayerById(recipient.getId()) == null) {
                continue;
            }
            if (chatService.canRead(recipient, chat.getChannel())) {
                client.send(message);
            }
        }
    }

    void addSystemLog(Room targetRoom, String content) {
        Room activeRoom = targetRoom == null ? this.room : targetRoom;
        ChatMessage message = chatService.addSystemLog(content);
        if (message != null && activeRoom != null) {
            broadcastChatToAuthorizedPlayers(activeRoom, message);
        }
    }

    void broadcastVoteSnapshot(Room targetRoom) {
        Room activeRoom = targetRoom == null ? this.room : targetRoom;
        if (activeRoom == null) {
            return;
        }
        GameState state = gameEngine.getState();
        if (state == null || state.getDayVotingState() == null || state.getGamePhase() != GamePhase.DAY_VOTING) {
            return;
        }
        ArrayList<VoteRecord> votes = new ArrayList<>(state.getDayVotingState().getVotes());
        String[] fields = new String[votes.size()];
        for (int i = 0; i < votes.size(); i++) {
            VoteRecord vote = votes.get(i);
            fields[i] = vote.getVoterId() + "," + vote.getTargetId() + "," + vote.isLocked();
        }
        server.broadcastToRoom(activeRoom, new NetworkMessage(
            MessageType.VOTE_UPDATE,
            state.getMatchId(),
            state.getPhaseId(),
            0,
            fields
        ));
    }

    void sendRoomSettings(Room targetRoom) {
        Room activeRoom = targetRoom == null ? this.room : targetRoom;
        if (activeRoom == null) {
            return;
        }
        RoomSettings settings = activeRoom.getSettings();
        server.broadcastToRoom(activeRoom, buildSettingsMessage(activeRoom, settings));
    }

    private NetworkMessage buildSettingsMessage(Room targetRoom, RoomSettings settings) {
        return new NetworkMessage(
            MessageType.ROOM_SETTINGS_UPDATED,
            0,
            0,
            0,
            String.valueOf(settings.getNightDurationSeconds()),
            String.valueOf(settings.getDiscussionDurationSeconds()),
            String.valueOf(settings.getVotingDurationSeconds()),
            String.valueOf(settings.getMaxPlayers()),
            String.valueOf(settings.isEarlyAdvanceEnabled()),
            String.valueOf(targetRoom.getBotCount())
        );
    }

    void sendRoomSnapshot(Room targetRoom) {
        Room activeRoom = targetRoom == null ? this.room : targetRoom;
        if (activeRoom == null) {
            return;
        }

        GameState state = gameEngine.getState();
        int matchId = state == null ? 0 : state.getMatchId();
        int phaseId = state == null ? 0 : state.getPhaseId();
        ArrayList<Player> roomPlayers = activeRoom.getPlayers();

        for (ClientHandler client : server.snapshotClients()) {
            Player recipient = client.getPlayer();
            if (recipient == null || activeRoom.findPlayerById(recipient.getId()) == null) {
                continue;
            }
            sendRoomSnapshotToClient(client, recipient, activeRoom, roomPlayers, matchId, phaseId);
        }
    }

    private void sendRoomSnapshotToClient(
            ClientHandler client,
            Player recipient,
            Room activeRoom,
            ArrayList<Player> roomPlayers,
            int matchId,
            int phaseId
    ) {
        client.send(new NetworkMessage(
            MessageType.ROOM_UPDATED,
            matchId,
            phaseId,
            0,
            activeRoom.getRoomCode(),
            activeRoom.getStatus().name(),
            String.valueOf(activeRoom.getPlayerCount()),
            String.valueOf(activeRoom.getMaxPlayers())
        ));

        for (Player target : roomPlayers) {
            String roleName = visibleRoleName(recipient, target);
            client.send(new NetworkMessage(
                MessageType.PLAYER_INFO,
                matchId,
                phaseId,
                0,
                String.valueOf(target.getId()),
                target.getDisplayName(),
                target.getConnectionStatus().name(),
                String.valueOf(target.isAlive()),
                String.valueOf(target.isHost()),
                roleName,
                String.valueOf(target.getAvatarIndex()),
                target.getAccount() == null ? target.getDisplayName() : target.getAccount().getUsername()
            ));
        }
    }

    void resyncPlayerToMatch(ClientHandler handler, Room activeRoom, Player player) {
        if (handler == null || activeRoom == null || player == null) {
            return;
        }
        GameState state = gameEngine.getState();
        int matchId = state == null ? 0 : state.getMatchId();
        int phaseId = state == null ? 0 : state.getPhaseId();

        handler.send(new NetworkMessage(
            MessageType.ROOM_JOINED,
            matchId,
            phaseId,
            0,
            activeRoom.getRoomCode(),
            activeRoom.getStatus().name(),
            String.valueOf(activeRoom.getMaxPlayers())
        ));
        handler.send(buildSettingsMessage(activeRoom, activeRoom.getSettings()));
        sendRoomSnapshotToClient(handler, player, activeRoom, activeRoom.getPlayers(), matchId, phaseId);

        if (state != null && activeRoom.getStatus() == RoomStatus.PLAYING) {
            Role role = player.getRole();
            if (role != null) {
                handler.send(new NetworkMessage(
                    MessageType.ROLE_ASSIGNED,
                    state.getMatchId(),
                    state.getPhaseId(),
                    0,
                    role.getRoleType().name(),
                    role.getFaction().name()
                ));
            }
            handler.send(new NetworkMessage(
                MessageType.PHASE_CHANGED,
                state.getMatchId(),
                state.getPhaseId(),
                0,
                state.getGamePhase().name(),
                String.valueOf(state.getRoundNumber()),
                String.valueOf(gameEngine.getRemainingPhaseSeconds())
            ));
            if (state.getGamePhase() == GamePhase.DAY_VOTING) {
                broadcastVoteSnapshot(activeRoom);
            }
        }
    }

    private String visibleRoleName(Player recipient, Player target) {
        if (target.getRole() == null) {
            return "UNASSIGNED";
        }
        if (target.getId() == recipient.getId() || !target.isAlive()) {
            return target.getRole().getRoleType().name();
        }
        return "UNKNOWN";
    }

    // Callback dari GameEngine.

    @Override
    public void onRolesAssigned(GameState state) {
        if (state == null) {
            return;
        }

        // Role hanya dikirim kepada pemilik role tersebut.
        for (Player player : state.getPlayers()) {
            Role role = player.getRole();
            if (role != null && !player.isBot()) {
                server.sendPrivate(player.getId(), new NetworkMessage(
                    MessageType.ROLE_ASSIGNED,
                    state.getMatchId(),
                    state.getPhaseId(),
                    0,
                    role.getRoleType().name(),
                    role.getFaction().name()
                ));
            }
        }
    }

    @Override
    public void onPhaseChanged(
            GamePhase phase,
            int roundNumber,
            int phaseId,
            int durationSeconds
    ) {
        GameState state = gameEngine.getState();
        Room activeRoom = resolveRoom();
        if (state == null || activeRoom == null) {
            return;
        }

        server.broadcastToRoom(activeRoom, new NetworkMessage(
            MessageType.PHASE_CHANGED,
            state.getMatchId(),
            phaseId,
            0,
            phase.name(),
            String.valueOf(roundNumber),
            String.valueOf(durationSeconds)
        ));

        if (botAiService != null && activeRoom.getBotCount() > 0) {
            botAiService.onPhaseStarted(
                gameEngine,
                chatService,
                phase,
                roundNumber,
                phaseId,
                new BotAiService.BotEventHook() {
                    @Override
                    public void onBotChat(ChatMessage message) {
                        broadcastChatToAuthorizedPlayers(activeRoom, message);
                    }

                    @Override
                    public void onBotVoteUpdated() {
                        broadcastVoteSnapshot(activeRoom);
                    }
                }
            );
        }
    }

    @Override
    public void onEliminationsResolved(GamePhase phase, ArrayList<DeathEvent> events) {
        GameState state = gameEngine.getState();
        Room activeRoom = resolveRoom();
        if (state == null || activeRoom == null) {
            return;
        }

        for (DeathEvent event : events) {
            // Serangan yang diblokir Guardian tidak diumumkan agar target tetap rahasia.
            if (event.isBlocked()) {
                continue;
            }

            Player target = state.findPlayerById(event.getTargetId());
            if (target == null) {
                continue;
            }

            String roleName = (!target.isAlive() && target.getRole() != null)
                    ? target.getRole().getRoleType().name()
                    : "UNKNOWN";

            server.broadcastToRoom(activeRoom, new NetworkMessage(
                MessageType.PLAYER_ELIMINATED,
                state.getMatchId(),
                state.getPhaseId(),
                0,
                String.valueOf(target.getId()),
                event.getCause().name(),
                "false",
                roleName
            ));
        }

        sendRoomSnapshot(activeRoom);
    }

    @Override
    public void onSeerInspection(int seerId, String targetName, RoleType detectedRole) {
        GameState state = gameEngine.getState();
        int matchId = state == null ? 0 : state.getMatchId();
        int phaseId = state == null ? 0 : state.getPhaseId();
        String roleCode = detectedRole == null ? "UNKNOWN" : detectedRole.name();
        String fallback = "Role " + targetName + ": " + roleCode + ".";
        server.sendPrivate(seerId, new NetworkMessage(
            MessageType.PRIVATE_NOTICE,
            matchId,
            phaseId,
            0,
            fallback,
            targetName,
            roleCode
        ));
    }

    @Override
    public void onPrivateNotice(int playerId, String message) {
        server.sendPrivate(playerId, message);
    }

    @Override
    public void onMatchFinished(MatchResult result) {
        Room activeRoom = resolveRoom();
        if (activeRoom == null || result == null) {
            return;
        }

        GameState state = gameEngine.getState();
        if (state != null) {
            for (Player player : state.getPlayers()) {
                Role role = player.getRole();
                if (role == null) {
                    continue;
                }

                server.broadcastToRoom(activeRoom, new NetworkMessage(
                    MessageType.ROLE_REVEAL,
                    result.getMatchId(),
                    state.getPhaseId(),
                    0,
                    String.valueOf(player.getId()),
                    player.getDisplayName(),
                    role.getRoleType().name(),
                    role.getFaction().name()
                ));
            }
        }

        String winner = result.getWinner() == null ? "NONE" : result.getWinner().name();
        server.broadcastToRoom(activeRoom, new NetworkMessage(
            MessageType.MATCH_FINISHED,
            result.getMatchId(),
            state == null ? 0 : state.getPhaseId(),
            0,
            winner,
            result.getOutcome().name(),
            String.valueOf(result.getTotalRounds()),
            result.getStartedAt() == null ? "" : result.getStartedAt().toString(),
            result.getFinishedAt() == null ? "" : result.getFinishedAt().toString()
        ));

        roomService.finishMatchRoom(activeRoom);
        if (activeRoom.getStatus() == RoomStatus.CLOSED) {
            server.cleanupClosedRoom(activeRoom.getId());
            return;
        }
        sendRoomSnapshot(activeRoom);
        sendRoomSettings(activeRoom);
    }

    private Room resolveRoom() {
        if (this.room != null) {
            return this.room;
        }
        ArrayList<Room> allRooms = roomService.getRooms();
        for (Room candidate : allRooms) {
            if (candidate.getStatus() == RoomStatus.PLAYING) {
                return candidate;
            }
        }
        return null;
    }
}
