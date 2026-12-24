package network;

import java.util.ArrayList;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.ChatMessage;
import model.GameState;
import model.MatchHistoryEntry;
import model.NightAction;
import model.Player;
import model.PlayerAccount;
import model.PlayerProfile;
import model.PlayerStatistics;
import model.Room;
import model.RoomSettings;
import model.VoteRecord;
import model.enums.ActionType;
import model.enums.ChatChannel;
import model.enums.GamePhase;
import model.enums.RoomStatus;
import model.enums.VoteType;
import service.AccountService;
import service.ChatService;
import service.GameEngine;
import service.LeaderboardService;
import service.PlayerProfileService;
import service.RoomService;
import util.AppLogger;
import util.AuthRateLimiter;

class ServerMessageRouter {

    private static final Logger LOGGER = AppLogger.getLogger(ServerMessageRouter.class);

    private final GameServer server;
    private final AccountService accountService;
    private final RoomService roomService;
    private final PlayerProfileService profileService;
    private final LeaderboardService leaderboardService;
    private final AuthRateLimiter authRateLimiter;

    ServerMessageRouter(
            GameServer server,
            AccountService accountService,
            RoomService roomService,
            PlayerProfileService profileService,
            LeaderboardService leaderboardService,
            AuthRateLimiter authRateLimiter
    ) {
        this.server = server;
        this.accountService = accountService;
        this.roomService = roomService;
        this.profileService = profileService;
        this.leaderboardService = leaderboardService;
        this.authRateLimiter = authRateLimiter;
    }

    void route(ClientHandler handler, NetworkMessage message) {
        if (handler == null || message == null) {
            return;
        }

        MessageType type = message.getType();
        try {
            // Autentikasi adalah satu-satunya operasi sebelum login.
            if (type == MessageType.AUTH_LOGIN) {
                handleLogin(handler, message);
                return;
            }
            if (type == MessageType.AUTH_REGISTER) {
                handleRegister(handler, message);
                return;
            }

            Player player = handler.getPlayer();
            if (player == null) {
                server.sendError(handler, message.getRequestId(), "Silakan login terlebih dahulu.");
                return;
            }

            switch (type) {
                case PROFILE_REQUEST:
                    handleProfileRequest(handler, message);
                    break;
                case PROFILE_AVATAR_UPDATE:
                    handleAvatarUpdate(handler, message);
                    break;
                case LEADERBOARD_REQUEST:
                    handleLeaderboardRequest(handler, message);
                    break;
                case MATCH_HISTORY_REQUEST:
                    handleMatchHistoryRequest(handler, message);
                    break;
                case CREATE_ROOM:
                    handleCreateRoom(handler, message);
                    break;
                case JOIN_ROOM:
                    handleJoinRoom(handler, message);
                    break;
                case LEAVE_ROOM:
                    handleLeaveRoom(handler, message);
                    break;
                case REMOVE_PLAYER:
                    handleRemovePlayer(handler, message);
                    break;
                case ROOM_SETTINGS_UPDATE:
                    handleRoomSettingsUpdate(handler, message);
                    break;
                case ADD_BOT:
                    handleAddBot(handler, message);
                    break;
                case REMOVE_BOT:
                    handleRemoveBot(handler, message);
                    break;
                case START_MATCH:
                    handleStartMatch(handler, message);
                    break;
                case NIGHT_ACTION:
                    handleNightAction(handler, message);
                    break;
                case DAY_VOTE:
                    handleDayVote(handler, message);
                    break;
                case CHAT_SEND:
                    handleChat(handler, message);
                    break;
                default:
                    server.sendError(handler, message.getRequestId(), "Jenis permintaan tidak dikenal.");
                    break;
            }
        } catch (Exception e) {
            server.sendError(handler, message.getRequestId(), "Permintaan gagal diproses.");
            LOGGER.log(Level.WARNING, "Server error saat memproses " + type + ": " + e.getMessage(), e);
        }
    }

    private void handleLogin(ClientHandler handler, NetworkMessage message) {
        if (handler.isAuthenticated()) {
            server.sendError(handler, message.getRequestId(), "Anda sudah login.");
            return;
        }

        String username = message.getField(0);
        String password = message.getField(1);
        if (username == null || password == null) {
            server.sendError(handler, message.getRequestId(), "Data login tidak lengkap.");
            return;
        }

        String ipKey = "ip:" + handler.getRemoteAddress();
        String userKey = "user:" + username.trim().toLowerCase(Locale.ROOT);
        if (authRateLimiter.isBlocked(ipKey) || authRateLimiter.isBlocked(userKey)) {
            long wait = Math.max(
                authRateLimiter.remainingBlockSeconds(ipKey),
                authRateLimiter.remainingBlockSeconds(userKey)
            );
            handler.send(new NetworkMessage(
                MessageType.AUTH_FAILED,
                0, 0, message.getRequestId(),
                "Terlalu banyak percobaan login. Coba lagi dalam " + Math.max(1, wait) + " detik."
            ));
            return;
        }

        PlayerAccount account = accountService.authenticate(username, password);
        if (account == null) {
            authRateLimiter.recordFailure(ipKey);
            authRateLimiter.recordFailure(userKey);
            handler.send(new NetworkMessage(
                MessageType.AUTH_FAILED,
                0, 0, message.getRequestId(),
                "Username atau password salah."
            ));
            return;
        }

        authRateLimiter.recordSuccess(ipKey);
        authRateLimiter.recordSuccess(userKey);
        authenticatePlayer(handler, account, message.getRequestId());
    }

    private void handleRegister(ClientHandler handler, NetworkMessage message) {
        if (handler.isAuthenticated()) {
            server.sendError(handler, message.getRequestId(), "Anda sudah login.");
            return;
        }

        String ipKey = "reg:" + handler.getRemoteAddress();
        if (authRateLimiter.isBlocked(ipKey)) {
            long wait = authRateLimiter.remainingBlockSeconds(ipKey);
            handler.send(new NetworkMessage(
                MessageType.AUTH_FAILED,
                0, 0, message.getRequestId(),
                "Terlalu banyak percobaan registrasi. Coba lagi dalam " + Math.max(1, wait) + " detik."
            ));
            return;
        }

        String username = message.getField(0);
        String password = message.getField(1);
        String displayName = message.getField(2);
        if (username == null || password == null || displayName == null) {
            server.sendError(handler, message.getRequestId(), "Data registrasi tidak lengkap.");
            return;
        }

        PlayerAccount account = accountService.register(username, password, displayName);
        if (account == null) {
            authRateLimiter.recordFailure(ipKey);
            handler.send(new NetworkMessage(
                MessageType.AUTH_FAILED,
                0, 0, message.getRequestId(),
                "Registrasi gagal. Periksa username."
            ));
            return;
        }

        authRateLimiter.recordSuccess(ipKey);
        authenticatePlayer(handler, account, message.getRequestId());
    }

    private void authenticatePlayer(ClientHandler handler, PlayerAccount account, int requestId) {
        String displayName = account.getDisplayName();
        Player player = server.tryRegisterAuthenticatedPlayer(handler, account, displayName);
        if (player == null) {
            handler.send(new NetworkMessage(
                MessageType.AUTH_FAILED,
                0, 0, requestId,
                "Akun ini sedang digunakan pada perangkat lain."
            ));
            return;
        }

        PlayerProfile profile = profileService.getProfile(account.getId());
        if (profile != null) {
            player.setAvatarIndex(profile.getAvatarIndex());
        }

        handler.send(new NetworkMessage(
            MessageType.AUTH_OK,
            0, 0, requestId,
            String.valueOf(player.getId()),
            player.getDisplayName(),
            String.valueOf(player.getAvatarIndex())
        ));

        // Jika pemain terhubung kembali ke pertandingan yang sedang berjalan, sinkronkan state penuh.
        Room activeRoom = roomService.getRoomForPlayer(player.getId());
        if (activeRoom != null && activeRoom.getStatus() == RoomStatus.PLAYING) {
            RoomRuntime runtime = server.getRuntime(activeRoom);
            if (runtime != null) {
                runtime.getBroadcaster().resyncPlayerToMatch(handler, activeRoom, player);
                runtime.getBroadcaster().addSystemLog(activeRoom, player.getDisplayName() + " berhasil terhubung kembali.");
                runtime.getBroadcaster().sendRoomSnapshot(activeRoom);
            }
        }
    }

    private void handleProfileRequest(ClientHandler handler, NetworkMessage message) {
        Player requester = handler.getPlayer();
        int targetPlayerId = parseOptionalInt(message.getField(0), 0);
        Player target = requester;

        if (targetPlayerId > 0 && targetPlayerId != requester.getId()) {
            Room requesterRoom = roomService.getRoomForPlayer(requester.getId());
            if (requesterRoom == null) {
                server.sendError(handler, message.getRequestId(), "Profil pemain lain hanya dapat dilihat dari room yang sama.");
                return;
            }
            target = requesterRoom.findPlayerById(targetPlayerId);
            if (target == null) {
                server.sendError(handler, message.getRequestId(), "Pemain tidak ditemukan dalam room.");
                return;
            }
        }

        if (target.isBot() || target.getAccount() == null) {
            server.sendError(handler, message.getRequestId(), "Data akun tidak tersedia untuk pemain bot.");
            return;
        }

        PlayerProfile profile = profileService.getProfile(target.getAccount().getId());
        if (profile == null) {
            server.sendError(handler, message.getRequestId(), "Data profil belum tersedia. Periksa tabel profil database.");
            return;
        }

        sendProfileResponse(handler, message.getRequestId(), profile);
    }

    private void handleAvatarUpdate(ClientHandler handler, NetworkMessage message) {
        Player player = handler.getPlayer();
        int avatarIndex = parseOptionalInt(message.getField(0), -1);
        if (avatarIndex < 1 || avatarIndex > 12) {
            server.sendError(handler, message.getRequestId(), "Pilihan avatar tidak valid.");
            return;
        }
        if (player.getAccount() == null || !profileService.changeAvatar(player.getAccount().getId(), avatarIndex)) {
            handler.send(new NetworkMessage(
                MessageType.PROFILE_AVATAR_UPDATED,
                0, 0, message.getRequestId(),
                "false", String.valueOf(player.getAvatarIndex()),
                "Avatar gagal disimpan. Periksa koneksi database."
            ));
            return;
        }

        player.setAvatarIndex(avatarIndex);
        handler.send(new NetworkMessage(
            MessageType.PROFILE_AVATAR_UPDATED,
            0, 0, message.getRequestId(),
            "true", String.valueOf(avatarIndex), "Avatar berhasil diperbarui."
        ));

        Room room = roomService.getRoomForPlayer(player.getId());
        if (room != null) {
            RoomRuntime runtime = server.getRuntime(room);
            if (runtime != null) {
                runtime.getBroadcaster().sendRoomSnapshot(room);
            }
        }
    }

    private void handleLeaderboardRequest(ClientHandler handler, NetworkMessage message) {
        int limit = parseOptionalInt(message.getField(0), 20);
        ArrayList<PlayerStatistics> rows = leaderboardService.getLeaderboard(limit);
        if (rows == null) {
            server.sendError(handler, message.getRequestId(), "Gagal memuat papan peringkat dari database.");
            return;
        }

        String[] fields = new String[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            PlayerStatistics s = rows.get(i);
            String safeName = s.getDisplayName() == null ? ("Akun #" + s.getAccountId()) : s.getDisplayName().replace(",", " ");
            fields[i] = s.getAccountId() + ","
                + safeName + ","
                + s.getTotalMatches() + ","
                + s.getWins() + ","
                + s.getDraws() + ","
                + s.getLosses();
        }
        handler.send(new NetworkMessage(
            MessageType.LEADERBOARD_RESPONSE,
            0, 0, message.getRequestId(),
            fields
        ));
    }

    private void handleMatchHistoryRequest(ClientHandler handler, NetworkMessage message) {
        Player requester = handler.getPlayer();
        int targetPlayerId = parseOptionalInt(message.getField(0), 0);
        int limit = parseOptionalInt(message.getField(1), 10);
        Player target = requester;

        if (targetPlayerId > 0 && targetPlayerId != requester.getId()) {
            Room room = roomService.getRoomForPlayer(requester.getId());
            if (room == null) {
                server.sendError(handler, message.getRequestId(), "Riwayat pemain lain hanya dapat dilihat dalam room.");
                return;
            }
            target = room.findPlayerById(targetPlayerId);
            if (target == null) {
                server.sendError(handler, message.getRequestId(), "Pemain tidak ditemukan.");
                return;
            }
        }

        if (target.isBot() || target.getAccount() == null) {
            handler.send(new NetworkMessage(MessageType.MATCH_HISTORY_RESPONSE, 0, 0, message.getRequestId()));
            return;
        }

        ArrayList<MatchHistoryEntry> entries = leaderboardService.getPlayerHistory(target.getAccount().getId(), limit);
        if (entries == null) {
            server.sendError(handler, message.getRequestId(), "Gagal memuat riwayat pertandingan.");
            return;
        }

        String[] fields = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            MatchHistoryEntry entry = entries.get(i);
            String winner = entry.getWinner() == null ? "NONE" : entry.getWinner().name();
            String outcome = entry.getOutcome() == null ? "DRAW" : entry.getOutcome().name();
            String role = entry.getPlayerRole() == null ? "UNKNOWN" : entry.getPlayerRole().name();
            String faction = entry.getPlayerFaction() == null ? "NONE" : entry.getPlayerFaction().name();
            String finishedAt = entry.getFinishedAt() == null ? "" : entry.getFinishedAt().toString();
            fields[i] = entry.getMatchId() + ","
                + winner + ","
                + outcome + ","
                + entry.getTotalRounds() + ","
                + entry.getDurationSeconds() + ","
                + role + ","
                + faction + ","
                + entry.getIndividualResult() + ","
                + finishedAt;
        }

        handler.send(new NetworkMessage(
            MessageType.MATCH_HISTORY_RESPONSE,
            0, 0, message.getRequestId(),
            fields
        ));
    }

    private void sendProfileResponse(ClientHandler handler, int requestId, PlayerProfile profile) {
        handler.send(new NetworkMessage(
            MessageType.PROFILE_RESPONSE,
            0, 0, requestId,
            String.valueOf(profile.getAccountId()),
            profile.getUsername(),
            profile.getDisplayName(),
            profile.getStatus().name(),
            String.valueOf(profile.getAvatarIndex()),
            String.valueOf(profile.getTotalMatches()),
            String.valueOf(profile.getWins()),
            String.valueOf(profile.getDraws()),
            String.valueOf(profile.getLosses()),
            String.valueOf(profile.getHeroWins()),
            String.valueOf(profile.getVillainWins()),
            profile.getMostPlayedRole(),
            String.valueOf(profile.getMostPlayedRoleCount())
        ));
    }

    private void handleCreateRoom(ClientHandler handler, NetworkMessage message) {
        Player player = handler.getPlayer();
        Room room = roomService.createRoom(player);
        if (room == null) {
            server.sendError(handler, message.getRequestId(), "Room tidak dapat dibuat.");
            return;
        }

        RoomRuntime runtime = server.getOrCreateRuntime(room);
        handler.send(new NetworkMessage(
            MessageType.ROOM_CREATED,
            0, 0, message.getRequestId(),
            room.getRoomCode(),
            room.getStatus().name(),
            String.valueOf(room.getMaxPlayers())
        ));

        runtime.getBroadcaster().addSystemLog(room, player.getDisplayName() + " membuat room.");
        runtime.getBroadcaster().sendRoomSnapshot(room);
        runtime.getBroadcaster().sendRoomSettings(room);
    }

    private void handleJoinRoom(ClientHandler handler, NetworkMessage message) {
        Player player = handler.getPlayer();
        String roomCode = message.getField(0);
        Room room = roomService.joinRoom(roomCode, player);
        if (room == null) {
            server.sendError(handler, message.getRequestId(), "Room tidak ditemukan atau sudah penuh.");
            return;
        }

        RoomRuntime runtime = server.getOrCreateRuntime(room);
        handler.send(new NetworkMessage(
            MessageType.ROOM_JOINED,
            0, 0, message.getRequestId(),
            room.getRoomCode(),
            room.getStatus().name(),
            String.valueOf(room.getMaxPlayers())
        ));

        runtime.getBroadcaster().addSystemLog(room, player.getDisplayName() + " bergabung ke room.");
        runtime.getBroadcaster().sendRoomSnapshot(room);
        runtime.getBroadcaster().sendRoomSettings(room);
    }

    private void handleLeaveRoom(ClientHandler handler, NetworkMessage message) {
        Player player = handler.getPlayer();
        Room room = roomService.getRoomForPlayer(player.getId());
        if (room == null || room.getStatus() != RoomStatus.WAITING) {
            server.sendError(handler, message.getRequestId(), "Room tidak dapat ditinggalkan saat ini.");
            return;
        }

        RoomRuntime runtime = server.getRuntime(room);
        boolean wasHost = room.isHost(player);
        roomService.leaveRoom(player);

        if (room.getStatus() == RoomStatus.CLOSED) {
            handler.send(new NetworkMessage(
                MessageType.ROOM_CLOSED,
                0, 0, message.getRequestId(),
                "Room ditutup. Kembali ke menu utama."
            ));
            server.cleanupClosedRoom(room.getId());
            return;
        }

        handler.send(new NetworkMessage(
            MessageType.ROOM_LEFT,
            0, 0, message.getRequestId(),
            "Kamu telah meninggalkan room."
        ));

        if (runtime != null) {
            if (wasHost && room.getHostPlayer() != null) {
                runtime.getBroadcaster().addSystemLog(
                    room,
                    player.getDisplayName() + " keluar. Host dipindahkan ke " + room.getHostPlayer().getDisplayName() + "."
                );
            } else {
                runtime.getBroadcaster().addSystemLog(room, player.getDisplayName() + " meninggalkan room.");
            }
            runtime.getBroadcaster().sendRoomSnapshot(room);
        }
    }

    private void handleRemovePlayer(ClientHandler handler, NetworkMessage message) {
        Player host = handler.getPlayer();
        int targetId = parsePositiveInt(message.getField(0));
        if (targetId <= 0) {
            server.sendError(handler, message.getRequestId(), "Target pemain tidak valid.");
            return;
        }

        Room room = roomService.getRoomForPlayer(host.getId());
        if (room == null) {
            server.sendError(handler, message.getRequestId(), "Anda tidak berada dalam room.");
            return;
        }

        Player targetPlayer = room.findPlayerById(targetId);
        if (targetPlayer == null) {
            server.sendError(handler, message.getRequestId(), "Pemain tidak ditemukan dalam room.");
            return;
        }
        String targetName = targetPlayer.getDisplayName();

        if (!roomService.removePlayer(host, targetId)) {
            server.sendError(handler, message.getRequestId(), "Anda tidak memiliki izin mengeluarkan pemain.");
            return;
        }

        ClientHandler targetHandler = server.findHandler(targetId);
        if (targetHandler != null) {
            targetHandler.send(new NetworkMessage(
                MessageType.PLAYER_REMOVED,
                0, 0, message.getRequestId(),
                "Anda dikeluarkan dari room."
            ));
        }

        RoomRuntime runtime = server.getRuntime(room);
        if (runtime != null) {
            runtime.getBroadcaster().addSystemLog(room, targetName + " dikeluarkan dari room oleh Host.");
            runtime.getBroadcaster().sendRoomSnapshot(room);
            runtime.getBroadcaster().sendRoomSettings(room);
        }
    }

    private void handleRoomSettingsUpdate(ClientHandler handler, NetworkMessage message) {
        Player host = handler.getPlayer();
        Room room = roomService.getRoomForPlayer(host.getId());
        if (room == null || !room.isHost(host) || room.getStatus() != RoomStatus.WAITING) {
            server.sendError(handler, message.getRequestId(), "Hanya Host yang dapat mengubah pengaturan room di lobby.");
            return;
        }

        RoomSettings current = room.getSettings();
        int nightSec = parseOptionalInt(message.getField(0), current.getNightDurationSeconds());
        int discussSec = parseOptionalInt(message.getField(1), current.getDiscussionDurationSeconds());
        int voteSec = parseOptionalInt(message.getField(2), current.getVotingDurationSeconds());
        int maxPlayers = parseOptionalInt(message.getField(3), current.getMaxPlayers());
        boolean earlyAdvance = message.getField(4) == null
            ? current.isEarlyAdvanceEnabled()
            : Boolean.parseBoolean(message.getField(4));

        RoomSettings updated = new RoomSettings(nightSec, discussSec, voteSec, maxPlayers, earlyAdvance);
        if (!roomService.updateSettings(host, updated)) {
            server.sendError(handler, message.getRequestId(), "Pengaturan tidak valid (maksimal pemain kurang dari jumlah saat ini).");
            return;
        }

        RoomRuntime runtime = server.getOrCreateRuntime(room);
        runtime.getGameEngine().applySettings(updated);
        runtime.getBroadcaster().addSystemLog(
            room,
            "Host memperbarui pengaturan room (Malam " + updated.getNightDurationSeconds()
                + "d, Diskusi " + updated.getDiscussionDurationSeconds()
                + "d, Voting " + updated.getVotingDurationSeconds()
                + "d, Maks " + updated.getMaxPlayers() + " pemain)."
        );
        runtime.getBroadcaster().sendRoomSettings(room);
        runtime.getBroadcaster().sendRoomSnapshot(room);
    }

    private void handleAddBot(ClientHandler handler, NetworkMessage message) {
        Player host = handler.getPlayer();
        Room room = roomService.getRoomForPlayer(host.getId());
        if (room == null || !room.isHost(host) || room.getStatus() != RoomStatus.WAITING) {
            server.sendError(handler, message.getRequestId(), "Hanya Host yang dapat menambahkan bot di lobby.");
            return;
        }

        Player bot = server.createBotPlayer(room);
        if (!roomService.addBot(host, bot)) {
            server.sendError(handler, message.getRequestId(), "Room sudah penuh, tidak dapat menambah bot.");
            return;
        }

        RoomRuntime runtime = server.getOrCreateRuntime(room);
        runtime.getBroadcaster().addSystemLog(room, bot.getDisplayName() + " bergabung (Bot Latihan).");
        runtime.getBroadcaster().sendRoomSnapshot(room);
        runtime.getBroadcaster().sendRoomSettings(room);
    }

    private void handleRemoveBot(ClientHandler handler, NetworkMessage message) {
        Player host = handler.getPlayer();
        Room room = roomService.getRoomForPlayer(host.getId());
        if (room == null || !room.isHost(host) || room.getStatus() != RoomStatus.WAITING) {
            server.sendError(handler, message.getRequestId(), "Hanya Host yang dapat menghapus bot di lobby.");
            return;
        }

        Player removed = roomService.removeBot(host);
        if (removed == null) {
            server.sendError(handler, message.getRequestId(), "Tidak ada bot di dalam room.");
            return;
        }

        RoomRuntime runtime = server.getRuntime(room);
        if (runtime != null) {
            runtime.getBroadcaster().addSystemLog(room, removed.getDisplayName() + " dikeluarkan dari room.");
            runtime.getBroadcaster().sendRoomSnapshot(room);
            runtime.getBroadcaster().sendRoomSettings(room);
        }
    }

    private void handleStartMatch(ClientHandler handler, NetworkMessage message) {
        Player host = handler.getPlayer();
        Room room = roomService.getRoomForPlayer(host.getId());
        if (room == null || !room.isHost(host)) {
            server.sendError(handler, message.getRequestId(), "Hanya Host yang dapat memulai pertandingan.");
            return;
        }

        if (!roomService.markPlaying(host)) {
            server.sendError(handler, message.getRequestId(), "Minimal 6 pemain terhubung diperlukan.");
            return;
        }

        RoomRuntime runtime = server.getOrCreateRuntime(room);
        runtime.getChatService().clear();
        runtime.getGameEngine().startMatch(room);

        GameState state = runtime.getGameEngine().getState();
        if (state == null) {
            room.resetToWaiting();
            server.sendError(handler, message.getRequestId(), "Game gagal dimulai.");
            return;
        }

        runtime.getBroadcaster().addSystemLog(room, "Pertandingan dimulai.");
        runtime.getBroadcaster().sendRoomSnapshot(room);
    }

    private void handleNightAction(ClientHandler handler, NetworkMessage message) {
        Player actor = handler.getPlayer();
        Room room = roomService.getRoomForPlayer(actor.getId());
        RoomRuntime runtime = server.getRuntime(room);
        GameEngine gameEngine = runtime == null ? null : runtime.getGameEngine();
        GameState state = gameEngine == null ? null : gameEngine.getState();

        if (state == null || message.getMatchId() != state.getMatchId()) {
            server.sendError(handler, message.getRequestId(), "Pertandingan tidak ditemukan.");
            return;
        }
        if (message.getPhaseId() != state.getPhaseId()) {
            server.sendError(handler, message.getRequestId(), "Permintaan berasal dari fase yang sudah berakhir.");
            return;
        }

        String actionName = message.getField(0);
        int targetId = parsePositiveInt(message.getField(1));
        if (actionName == null || targetId <= 0) {
            server.sendError(handler, message.getRequestId(), "Data aksi malam tidak valid.");
            return;
        }

        ActionType actionType;
        try {
            actionType = ActionType.valueOf(actionName);
        } catch (IllegalArgumentException e) {
            server.sendError(handler, message.getRequestId(), "Jenis aksi tidak dikenal.");
            return;
        }

        NightAction action = new NightAction(
            message.getRequestId(),
            actor.getId(),
            targetId,
            actionType,
            state.getRoundNumber(),
            message.getPhaseId()
        );

        boolean accepted = gameEngine.submitNightAction(action);
        handler.send(new NetworkMessage(
            MessageType.ACTION_RESULT,
            state.getMatchId(),
            state.getPhaseId(),
            message.getRequestId(),
            String.valueOf(accepted),
            accepted ? "Aksi diterima." : "Aksi ditolak."
        ));
    }

    private void handleDayVote(ClientHandler handler, NetworkMessage message) {
        Player voter = handler.getPlayer();
        Room room = roomService.getRoomForPlayer(voter.getId());
        RoomRuntime runtime = server.getRuntime(room);
        GameEngine gameEngine = runtime == null ? null : runtime.getGameEngine();
        GameState state = gameEngine == null ? null : gameEngine.getState();

        if (state == null || message.getMatchId() != state.getMatchId()) {
            server.sendError(handler, message.getRequestId(), "Pertandingan tidak ditemukan.");
            return;
        }
        if (message.getPhaseId() != state.getPhaseId()) {
            server.sendError(handler, message.getRequestId(), "Permintaan berasal dari fase yang sudah berakhir.");
            return;
        }

        int targetId = parsePositiveInt(message.getField(0));
        if (targetId <= 0) {
            server.sendError(handler, message.getRequestId(), "Target voting tidak valid.");
            return;
        }

        VoteRecord vote = new VoteRecord(voter.getId(), targetId, VoteType.DAY_LYNCH);
        boolean accepted = gameEngine.submitDayVote(vote, message.getPhaseId(), message.getRequestId());

        handler.send(new NetworkMessage(
            MessageType.VOTE_RESULT,
            state.getMatchId(),
            state.getPhaseId(),
            message.getRequestId(),
            String.valueOf(accepted),
            accepted ? "Vote diterima." : "Vote ditolak."
        ));

        if (accepted && room != null && runtime != null) {
            Player target = state.findPlayerById(targetId);
            String targetName = target == null ? ("Pemain #" + targetId) : target.getDisplayName();
            VoteRecord recorded = state.getDayVotingState().findVoteByVoter(voter.getId());
            boolean locked = recorded != null && recorded.isLocked();
            String actionText = locked
                ? voter.getDisplayName() + " mengunci suara untuk " + targetName + "."
                : voter.getDisplayName() + " memilih " + targetName + ".";
            runtime.getBroadcaster().broadcastVoteSnapshot(room);
            runtime.getBroadcaster().addSystemLog(room, actionText);
        }
    }

    private void handleChat(ClientHandler handler, NetworkMessage message) {
        Player sender = handler.getPlayer();
        Room room = roomService.getRoomForPlayer(sender.getId());
        if (room == null) {
            server.sendError(handler, message.getRequestId(), "Anda tidak berada dalam room.");
            return;
        }

        String channelName = message.getField(0);
        String content = message.getField(1);
        if (channelName == null || content == null) {
            server.sendError(handler, message.getRequestId(), "Data chat tidak lengkap.");
            return;
        }

        ChatChannel channel;
        try {
            channel = ChatChannel.valueOf(channelName.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            server.sendError(handler, message.getRequestId(), "Kanal chat tidak dikenal.");
            return;
        }

        RoomRuntime runtime = server.getOrCreateRuntime(room);
        GameEngine gameEngine = runtime.getGameEngine();
        ChatService chatService = runtime.getChatService();
        GameState state = gameEngine.getState();

        if (room.getStatus() == RoomStatus.PLAYING && state != null && !state.isFinished()) {
            if (message.getMatchId() != state.getMatchId() || message.getPhaseId() != state.getPhaseId()) {
                server.sendError(handler, message.getRequestId(), "Pesan chat berasal dari fase yang sudah berakhir.");
                return;
            }
        }

        GamePhase phase = (room.getStatus() != RoomStatus.PLAYING || state == null)
            ? GamePhase.LOBBY
            : state.getGamePhase();
        ChatMessage chat = chatService.sendMessage(sender, channel, content, phase);
        if (chat == null) {
            server.sendError(handler, message.getRequestId(), "Anda tidak memiliki izin mengirim pesan.");
            return;
        }

        runtime.getBroadcaster().broadcastChatToAuthorizedPlayers(room, chat);
    }

    private static int parseOptionalInt(String raw, int fallback) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int parsePositiveInt(String raw) {
        if (raw == null) {
            return -1;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
