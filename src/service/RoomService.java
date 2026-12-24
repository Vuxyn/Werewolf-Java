package service;

import java.util.ArrayList;
import java.util.Random;
import model.Player;
import model.Room;
import model.RoomSettings;
import model.enums.ConnectionStatus;
import model.enums.RoomStatus;

public class RoomService {

    private final ArrayList<Room> rooms;
    private final Random random;

    private int nextRoomId;

    public RoomService() {
        rooms = new ArrayList<>();
        random = new Random();
        nextRoomId = 0;
    }

    public synchronized Room createRoom(Player hostPlayer) {
        if (hostPlayer == null || !hostPlayer.isConnected() || hostPlayer.isBot()) {
            return null;
        }

        if (findRoomByPlayerId(hostPlayer.getId()) != null) {
            return null;
        }

        String code = generateRoomCode();

        Room room = new Room(
            ++nextRoomId,
            code,
            hostPlayer
        );

        rooms.add(room);

        return room;
    }

    public synchronized Room joinRoom(String roomCode, Player player) {
        if (roomCode == null || player == null || !player.isConnected()) {
            return null;
        }

        if (findRoomByPlayerId(player.getId()) != null) {
            return null;
        }

        Room room = findRoomByCode(roomCode.trim().toUpperCase());

        if (room == null || room.getStatus() != RoomStatus.WAITING) {
            return null;
        }

        if (!room.addPlayer(player)) {
            return null;
        }

        return room;
    }

    public synchronized boolean removePlayer(Player requester, int targetPlayerId) {
        if (requester == null || !requester.isHost()) {
            return false;
        }

        Room room = findRoomByPlayerId(requester.getId());

        if (room == null || room.getStatus() != RoomStatus.WAITING) {
            return false;
        }

        if (!room.isHost(requester)) {
            return false;
        }

        return room.removePlayer(targetPlayerId);
    }

    public synchronized boolean addBot(Player requester, Player botPlayer) {
        if (requester == null || botPlayer == null || !botPlayer.isBot()) {
            return false;
        }
        Room room = findRoomByPlayerId(requester.getId());
        if (room == null || room.getStatus() != RoomStatus.WAITING || !room.isHost(requester)) {
            return false;
        }
        return room.addPlayer(botPlayer);
    }

    public synchronized Player removeBot(Player requester) {
        if (requester == null) {
            return null;
        }
        Room room = findRoomByPlayerId(requester.getId());
        if (room == null || room.getStatus() != RoomStatus.WAITING || !room.isHost(requester)) {
            return null;
        }
        return room.removeLastBot();
    }

    public synchronized boolean updateSettings(Player requester, RoomSettings settings) {
        if (requester == null || settings == null) {
            return false;
        }
        Room room = findRoomByPlayerId(requester.getId());
        if (room == null || room.getStatus() != RoomStatus.WAITING || !room.isHost(requester)) {
            return false;
        }
        return room.updateSettings(settings);
    }

    public synchronized boolean leaveRoom(Player player) {
        if (player == null) {
            return false;
        }

        Room room = findRoomByPlayerId(player.getId());
        if (room == null || room.getStatus() != RoomStatus.WAITING) {
            return false;
        }

        if (room.isHost(player)) {
            if (room.removeHostAndMigrate()) {
                return true;
            }
            room.close();
            rooms.remove(room);
            return true;
        }
        return room.removePlayer(player.getId());
    }

    public synchronized boolean canStart(Room room) {
        return room != null && room.canStart();
    }

    public synchronized boolean markPlaying(Player requester) {
        if (requester == null || !requester.isHost()) {
            return false;
        }

        Room room = findRoomByPlayerId(requester.getId());

        if (room == null || !room.canStart() || !room.isHost(requester)) {
            return false;
        }

        room.markPlaying();

        return room.getStatus() == RoomStatus.PLAYING;
    }

    public synchronized Room findRoomByCode(String roomCode) {
        if (roomCode == null) {
            return null;
        }

        for (Room room : rooms) {
            if (room.getStatus() != RoomStatus.CLOSED && room.getRoomCode().equalsIgnoreCase(roomCode)) {
                return room;
            }
        }

        return null;
    }

    public synchronized Room findRoomByPlayerId(int playerId) {
        for (Room room : rooms) {
            if (room.getStatus() == RoomStatus.CLOSED) {
                continue;
            }
            if (room.findPlayerById(playerId) != null) {
                return room;
            }
        }

        return null;
    }

    public synchronized Room findRoomByAccountId(int accountId) {
        if (accountId <= 0) {
            return null;
        }
        for (Room room : rooms) {
            if (room.getStatus() == RoomStatus.CLOSED) {
                continue;
            }
            if (room.findPlayerByAccountId(accountId) != null) {
                return room;
            }
        }
        return null;
    }

    public synchronized Room getRoomForPlayer(int playerId) {
        return findRoomByPlayerId(playerId);
    }

    public synchronized ArrayList<Room> getRooms() {
        return new ArrayList<>(rooms);
    }

    public synchronized boolean closeRoom(Player requester) {
        if (requester == null) {
            return false;
        }

        Room room = findRoomByPlayerId(requester.getId());

        if (room == null || !room.isHost(requester)) {
            return false;
        }

        if (room.getStatus() == RoomStatus.PLAYING) {
            return false;
        }

        room.close();
        rooms.remove(room);

        return true;
    }

    public synchronized void handleDisconnect(Player player) {
        if (player == null) {
            return;
        }

        player.setConnectionStatus(ConnectionStatus.DISCONNECTED);

        Room room = findRoomByPlayerId(player.getId());

        if (room == null) {
            return;
        }

        if (room.getStatus() == RoomStatus.WAITING) {
            if (room.isHost(player)) {
                if (!room.removeHostAndMigrate()) {
                    room.close();
                    rooms.remove(room);
                }
            } else {
                room.removePlayer(player.getId());
            }
        }
    }

    public synchronized void finishMatchRoom(Room room) {
        if (room == null) {
            return;
        }

        room.removeDisconnectedPlayers();

        if (room.getConnectedHumanCount() == 0) {
            room.close();
            rooms.remove(room);
            return;
        }

        if (room.getHostPlayer() == null
                || !room.getHostPlayer().isConnected()
                || room.findPlayerById(room.getHostPlayerId()) == null) {
            Player nextHost = room.transferHostToNextConnectedHuman();
            if (nextHost == null) {
                room.close();
                rooms.remove(room);
                return;
            }
        }

        for (Player player : room.getPlayers()) {
            player.resetForNewMatch();
        }
        room.resetToWaiting();
    }

    private String generateRoomCode() {
        String code;

        do {
            code = String.format("%06d", random.nextInt(1_000_000));
        } while (findRoomByCode(code) != null);

        return code;
    }
}
