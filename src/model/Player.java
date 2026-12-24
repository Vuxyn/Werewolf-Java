package model;

import model.enums.ConnectionStatus;
import model.roles.Role;

public class Player {

    private final int id;
    private final PlayerAccount account;
    private final boolean bot;
    private volatile String displayName;

    private volatile boolean isHost;
    private volatile boolean alive;
    private volatile int avatarIndex;

    private volatile ConnectionStatus connectionStatus;
    private volatile Role role;

    public Player(
            int id,
            PlayerAccount account,
            String displayName,
            boolean isHost
    ) {
        this(id, account, displayName, isHost, false);
    }

    public Player(
            int id,
            PlayerAccount account,
            String displayName,
            boolean isHost,
            boolean bot
    ) {
        this.id = id;
        this.account = account;
        this.bot = bot;
        this.displayName = displayName;
        this.isHost = isHost;
        this.alive = true;
        this.avatarIndex = account == null
            ? (Math.floorMod(id - 1, 12) + 1)
            : (Math.floorMod(account.getId() - 1, 12) + 1);
        this.connectionStatus = ConnectionStatus.CONNECTED;
        this.role = null;
    }

    public boolean isBot() {
        return bot;
    }

    public int getId() {
        return id;
    }

    public PlayerAccount getAccount() {
        return account;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        if (displayName != null && !displayName.trim().isEmpty()) {
            this.displayName = displayName.trim();
        }
    }

    public boolean isHost() {
        return isHost;
    }

    public void setHost(boolean isHost) {
        this.isHost = isHost;
    }

    public boolean isAlive() {
        return alive;
    }

    public void eliminate() {
        alive = false;
    }

    public void resetForNewMatch() {
        this.alive = true;
        this.role = null;
    }

    public int getAvatarIndex() {
        return avatarIndex;
    }

    public void setAvatarIndex(int avatarIndex) {
        if (avatarIndex >= 1 && avatarIndex <= 12) {
            this.avatarIndex = avatarIndex;
        }
    }

    public ConnectionStatus getConnectionStatus() {
        return connectionStatus;
    }

    public void setConnectionStatus(ConnectionStatus connectionStatus) {
        if (connectionStatus != null) {
            this.connectionStatus = connectionStatus;
        }
    }

    public boolean isConnected() {
        return connectionStatus == ConnectionStatus.CONNECTED;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
