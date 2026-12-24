package model;

import java.util.ArrayList;
import model.enums.RoomStatus;

public class Room {

    public static final int MIN_PLAYERS = 6;
    public static final int MAX_PLAYERS = 12;

    private final int id;
    private final String roomCode;
    private volatile Player hostPlayer;

    private volatile RoomSettings settings;
    private final ArrayList<Player> players;

    private volatile RoomStatus status;

    public Room(int id, String roomCode, Player hostPlayer) {
        this(id, roomCode, hostPlayer, MAX_PLAYERS);
    }

    public Room(int id, String roomCode, Player hostPlayer, int maxPlayers) {
        if (hostPlayer == null) {
            throw new IllegalArgumentException("Host tidak boleh kosong.");
        }

        if (maxPlayers < MIN_PLAYERS || maxPlayers > MAX_PLAYERS) {
            throw new IllegalArgumentException("Kapasitas room tidak valid.");
        }

        this.id = id;
        this.roomCode = roomCode;
        this.hostPlayer = hostPlayer;
        this.settings = new RoomSettings().withMaxPlayers(maxPlayers);

        this.players = new ArrayList<>();
        this.status = RoomStatus.WAITING;

        hostPlayer.setHost(true);
        players.add(hostPlayer);
    }

    public synchronized boolean addPlayer(Player player) {
        if (player == null || status != RoomStatus.WAITING) {
            return false;
        }

        if (players.size() >= settings.getMaxPlayers()) {
            return false;
        }

        if (findPlayerById(player.getId()) != null) {
            return false;
        }

        player.setHost(false);
        players.add(player);

        return true;
    }

    public synchronized boolean removePlayer(int playerId) {
        if (status != RoomStatus.WAITING) {
            return false;
        }

        if (hostPlayer != null && playerId == hostPlayer.getId()) {
            return false;
        }

        for (int i = 0; i < players.size(); i++) {
            if (players.get(i).getId() == playerId) {
                players.remove(i);
                return true;
            }
        }

        return false;
    }

    public synchronized Player removeLastBot() {
        if (status != RoomStatus.WAITING) {
            return null;
        }
        for (int i = players.size() - 1; i >= 0; i--) {
            Player candidate = players.get(i);
            if (candidate.isBot()) {
                players.remove(i);
                return candidate;
            }
        }
        return null;
    }

    public synchronized Player transferHostToNextConnectedHuman() {
        Player previousHost = this.hostPlayer;
        for (Player candidate : players) {
            if (previousHost != null && candidate.getId() == previousHost.getId()) {
                continue;
            }
            if (!candidate.isBot() && candidate.isConnected()) {
                if (previousHost != null) {
                    previousHost.setHost(false);
                }
                candidate.setHost(true);
                this.hostPlayer = candidate;
                return candidate;
            }
        }
        return null;
    }

    public synchronized boolean removeHostAndMigrate() {
        if (status != RoomStatus.WAITING || hostPlayer == null) {
            return false;
        }
        Player oldHost = hostPlayer;
        Player nextHost = transferHostToNextConnectedHuman();
        if (nextHost == null) {
            return false;
        }
        players.removeIf(p -> p.getId() == oldHost.getId());
        return true;
    }

    public synchronized boolean updateSettings(RoomSettings newSettings) {
        if (newSettings == null || status != RoomStatus.WAITING) {
            return false;
        }
        if (newSettings.getMaxPlayers() < players.size()) {
            return false;
        }
        this.settings = newSettings;
        return true;
    }

    public synchronized Player findPlayerById(int playerId) {
        for (Player player : players) {
            if (player.getId() == playerId) {
                return player;
            }
        }

        return null;
    }

    public synchronized Player findPlayerByAccountId(int accountId) {
        if (accountId <= 0) {
            return null;
        }
        for (Player player : players) {
            if (player.getAccount() != null && player.getAccount().getId() == accountId) {
                return player;
            }
        }
        return null;
    }

    public synchronized boolean canStart() {
        if (status != RoomStatus.WAITING) {
            return false;
        }

        if (players.size() < MIN_PLAYERS || players.size() > settings.getMaxPlayers()) {
            return false;
        }

        if (hostPlayer == null || !hostPlayer.isConnected()) {
            return false;
        }

        for (Player player : players) {
            if (!player.isConnected()) {
                return false;
            }
        }

        return true;
    }

    public synchronized void markPlaying() {
        if (canStart()) {
            status = RoomStatus.PLAYING;
        }
    }

    public synchronized void close() {
        status = RoomStatus.CLOSED;
    }

    public synchronized void resetToWaiting() {
        if (status == RoomStatus.PLAYING) {
            status = RoomStatus.WAITING;
        }
    }

    public synchronized void removeDisconnectedPlayers() {
        for (int i = players.size() - 1; i >= 0; i--) {
            if (!players.get(i).isConnected()) {
                players.remove(i);
            }
        }
    }

    public boolean isHost(Player player) {
        Player currentHost = this.hostPlayer;
        return player != null
                && currentHost != null
                && player.getId() == currentHost.getId();
    }

    public int getId() {
        return id;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public Player getHostPlayer() {
        return hostPlayer;
    }

    public int getHostPlayerId() {
        Player currentHost = this.hostPlayer;
        return currentHost == null ? -1 : currentHost.getId();
    }

    public RoomSettings getSettings() {
        return settings;
    }

    public int getMaxPlayers() {
        return settings.getMaxPlayers();
    }

    public synchronized int getPlayerCount() {
        return players.size();
    }

    public synchronized int getBotCount() {
        int count = 0;
        for (Player player : players) {
            if (player.isBot()) {
                count++;
            }
        }
        return count;
    }

    public synchronized int getConnectedHumanCount() {
        int count = 0;
        for (Player player : players) {
            if (!player.isBot() && player.isConnected()) {
                count++;
            }
        }
        return count;
    }

    public synchronized ArrayList<Player> getPlayers() {
        return new ArrayList<>(players);
    }

    public RoomStatus getStatus() {
        return status;
    }

    public synchronized int getConnectedCount() {
        int count = 0;

        for (Player player : players) {
            if (player.isConnected()) {
                count++;
            }
        }

        return count;
    }
}
