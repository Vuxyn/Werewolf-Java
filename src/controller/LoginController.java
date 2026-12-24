package controller;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import model.PlayerAccount;
import model.enums.AccountStatus;
import util.AppConfig;
import view.MainFrame;
import view.dialog.LeaderboardDialog;
import view.dialog.PlayerProfileDialog;
import view.page.LoginPanel;
import view.page.MainMenuPanel;
import view.page.ModePanel;
import view.page.RegisterPanel;

public final class LoginController implements ClientController.AuthListener {

    private final ClientController clientController;
    private final MainFrame mainFrame;
    private final ModePanel modePanel;
    private final LoginPanel loginPanel;
    private final RegisterPanel registerPanel;
    private final MainMenuPanel mainMenuPanel;
    private String lastUsername = "";
    private boolean registering;

    public LoginController(ClientController clientController, MainFrame mainFrame, LoginPanel loginPanel) {
        if (clientController == null || mainFrame == null || loginPanel == null) {
            throw new IllegalArgumentException("ClientController, main frame, and login panel are required.");
        }
        this.clientController = clientController;
        this.mainFrame = mainFrame;
        this.modePanel = mainFrame.getModePanel();
        this.loginPanel = loginPanel;
        this.registerPanel = mainFrame.getRegisterPanel();
        this.mainMenuPanel = mainFrame.getMainMenuPanel();
        mainFrame.setGameClient(clientController.getGameClient());
        clientController.setAuthListener(this);

        modePanel.setOnSelectMode(() -> {
            loginPanel.showMessage("");
            mainFrame.showLogin();
        });
        modePanel.setOnHostMode(() -> startHostServer());
        loginPanel.setOnLogin(() -> loginFromForm());
        loginPanel.setOnRegister(() -> {
            registerPanel.setUsername(loginPanel.getUsername());
            registerPanel.showMessage("");
            mainFrame.showRegister();
        });
        loginPanel.setOnBack(() -> mainFrame.showMode());
        registerPanel.setOnRegister(() -> registerFromForm());
        registerPanel.setOnLogin(() -> {
            registerPanel.clearPasswordFields();
            mainFrame.showLogin();
        });
        registerPanel.setOnBack(() -> {
            registerPanel.clearPasswordFields();
            mainFrame.showLogin();
        });

        mainMenuPanel.setOnCreateRoom(() -> createRoom());
        mainMenuPanel.setOnJoinRoom(() -> joinRoom());
        mainMenuPanel.setOnLogout(() -> logout());
        mainMenuPanel.setOnProfile(() -> openOwnProfile());
        mainMenuPanel.setOnLeaderboard(() -> openLeaderboard());
        clientController.setOnAvatarUpdated(avatarIndex -> mainMenuPanel.setProfileAvatarIndex(avatarIndex));
    }

    public void login(String username, char[] password) {
        if (username == null || username.trim().isEmpty() || password == null || password.length == 0) {
            loginPanel.showMessage("Username dan password wajib diisi.");
            return;
        }
        if (!validateConnectionFields()) {
            return;
        }
        String cleanUsername = username.trim();
        lastUsername = cleanUsername;
        registering = false;
        String rawPassword = new String(password);
        connectAndSend(() -> clientController.login(cleanUsername, rawPassword));
    }

    public void register(String username, String displayName, char[] password) {
        if (username == null || username.trim().isEmpty()
                || displayName == null || displayName.trim().isEmpty()
                || password == null || password.length < 6) {
            registerPanel.showMessage("Lengkapi data dan gunakan password minimal 6 karakter.");
            return;
        }
        if (!validateConnectionFields()) {
            return;
        }
        String cleanUsername = username.trim();
        String cleanDisplayName = displayName.trim();
        lastUsername = cleanUsername;
        registering = true;
        String rawPassword = new String(password);
        connectAndSend(() -> clientController.register(cleanUsername, rawPassword, cleanDisplayName));
    }

    public void logout() {
        mainMenuPanel.setBusy(true);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                clientController.disconnect();
                return null;
            }

            @Override
            protected void done() {
                mainMenuPanel.setBusy(false);
                mainFrame.setCurrentAccount(null);
                loginPanel.clearPasswordFields();
                registerPanel.clearFields();
                mainFrame.showMode();
                modePanel.showMessage("Anda telah keluar.");
            }
        }.execute();
    }

    @Override
    public void onAuthSuccess(int playerId, String displayName) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> onAuthSuccess(playerId, displayName));
            return;
        }
        loginPanel.setBusy(false);
        registerPanel.setBusy(false);
        loginPanel.clearPasswordFields();
        registerPanel.clearPasswordFields();

        String safeName = displayName == null || displayName.isEmpty() ? lastUsername : displayName;
        String safeUser = lastUsername.isEmpty() ? safeName : lastUsername;
        PlayerAccount account = new PlayerAccount(
                Math.max(0, playerId),
                safeUser,
                safeName,
                AccountStatus.ACTIVE);
        mainFrame.setCurrentAccount(account);
        mainMenuPanel.setProfileAvatarIndex(clientController.getLocalAvatarIndex());
        boolean wasRegistered = registering;
        registering = false;
        mainMenuPanel.setStatus(wasRegistered ? "Akun berhasil dibuat. Selamat datang!" : "Berhasil masuk.", false);
        mainFrame.showMainMenu();
    }

    @Override
    public void onAuthFailure(String reason) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> onAuthFailure(reason));
            return;
        }
        loginPanel.setBusy(false);
        registerPanel.setBusy(false);
        String message = reason == null || reason.trim().isEmpty() ? "Autentikasi gagal." : reason;
        if (registering) {
            registerPanel.showMessage(message);
        } else {
            loginPanel.showMessage(message);
        }
    }

    private void openOwnProfile() {
        PlayerProfileDialog dialog = new PlayerProfileDialog(
            mainFrame,
            clientController,
            0,
            true,
            avatarIndex -> mainMenuPanel.setProfileAvatarIndex(avatarIndex)
        );
        dialog.setVisible(true);
    }

    private void openLeaderboard() {
        if (!clientController.isConnected()) {
            mainMenuPanel.setStatus("Koneksi terputus. Silakan masuk kembali.", true);
            return;
        }
        LeaderboardDialog dialog = new LeaderboardDialog(mainFrame, clientController);
        dialog.setVisible(true);
    }

    private void startHostServer() {
        if (modePanel.isOnlineMode()) {
            modePanel.showMessage("Server Host lokal hanya tersedia pada mode LAN.");
            return;
        }
        int port;
        try {
            port = modePanel.getPort();
        } catch (IllegalArgumentException e) {
            modePanel.showMessage(e.getMessage());
            return;
        }

        modePanel.setBusy(true);
        modePanel.showMessage("Menjalankan server Host LAN...");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                mainFrame.startHostMode();
                return null;
            }

            @Override
            protected void done() {
                modePanel.setBusy(false);
                try {
                    get();
                    modePanel.setHostTarget("127.0.0.1", port);
                    modePanel.showMessage(
                            "Server Host LAN aktif (IP LAN: " + getLocalLanIp() + ", port " + port
                                    + "). Klik Masuk LAN untuk login.");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    modePanel.showMessage("Menjalankan server Host dibatalkan.");
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    modePanel.showMessage(cause == null || cause.getMessage() == null
                            ? "Gagal menjalankan server Host."
                            : cause.getMessage());
                }
            }
        }.execute();
    }

    private static String getLocalLanIp() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    private void loginFromForm() {
        char[] password = loginPanel.getPassword();
        try {
            login(loginPanel.getUsername(), password);
        } catch (IllegalArgumentException e) {
            loginPanel.showMessage(e.getMessage());
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private void registerFromForm() {
        char[] password = registerPanel.getPassword();
        char[] confirmation = registerPanel.getConfirmPassword();
        try {
            if (!Arrays.equals(password, confirmation)) {
                registerPanel.showMessage("Konfirmasi password tidak cocok.");
                return;
            }
            register(
                    registerPanel.getUsername(),
                    registerPanel.getDisplayName(),
                    password);
        } catch (IllegalArgumentException e) {
            registerPanel.showMessage(e.getMessage());
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(confirmation, '\0');
        }
    }

    private boolean validateConnectionFields() {
        if (shouldAutoDiscoverOnline()) {
            return true;
        }
        try {
            if (modePanel.getServerIp().isEmpty()) {
                throw new IllegalArgumentException("Alamat Host wajib diisi untuk koneksi ini.");
            }
            modePanel.getPort();
            return true;
        } catch (IllegalArgumentException e) {
            showAuthMessage(e.getMessage());
            return false;
        }
    }

    private boolean shouldAutoDiscoverOnline() {
        if (!modePanel.isOnlineMode()) {
            return false;
        }
        String ip = modePanel.getServerIp();
        if (ip.isEmpty()) {
            return true;
        }
        for (String suffix : AppConfig.getOnlineAutoDiscoverSuffixes()) {
            if (ip.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    private void connectAndSend(Runnable sendAction) {
        boolean autoDiscover = shouldAutoDiscoverOnline();
        String manualHost = modePanel.getServerIp();
        int manualPort = 0;
        if (!autoDiscover) {
            try {
                manualPort = modePanel.getPort();
            } catch (IllegalArgumentException e) {
                showAuthMessage(e.getMessage());
                return;
            }
        }

        final String initialHost = manualHost;
        final int initialPort = manualPort;
        setAuthBusy(true);
        showAuthMessage(autoDiscover
                ? "Mengambil alamat Server Online terbaru..."
                : modePanel.isOnlineMode()
                        ? "Menghubungkan ke Server Online..."
                        : "Menghubungkan ke Host LAN...");

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws IOException {
                String host = initialHost;
                int port = initialPort;
                if (autoDiscover) {
                    String endpoint = fetchOnlineEndpoint();
                    int colon = endpoint.lastIndexOf(':');
                    if (colon <= 0 || colon == endpoint.length() - 1) {
                        throw new IOException("Alamat Server Online tidak valid.");
                    }
                    host = endpoint.substring(0, colon).trim();
                    try {
                        port = Integer.parseInt(endpoint.substring(colon + 1).trim());
                    } catch (NumberFormatException e) {
                        throw new IOException("Port Server Online tidak valid.", e);
                    }
                    String resolvedHost = host;
                    int resolvedPort = port;
                    SwingUtilities.invokeLater(() -> modePanel.setServerTarget(resolvedHost, resolvedPort));
                }

                String targetAddress = host + ":" + port;
                if (clientController.isConnected()
                        && !targetAddress.equals(clientController.getConnectedAddress())) {
                    clientController.disconnect();
                }
                if (!clientController.isConnected()) {
                    clientController.connect(host, port);
                }
                sendAction.run();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    setAuthBusy(false);
                    showAuthMessage("Permintaan dibatalkan sebelum selesai.");
                } catch (ExecutionException e) {
                    setAuthBusy(false);
                    Throwable cause = e.getCause();
                    showAuthMessage(cause == null || cause.getMessage() == null
                            ? "Tidak dapat terhubung ke Host. Periksa IP dan port."
                            : cause.getMessage());
                }
            }
        }.execute();
    }

    private void setAuthBusy(boolean busy) {
        loginPanel.setBusy(busy);
        registerPanel.setBusy(busy);
    }

    private void showAuthMessage(String message) {
        if (registering) {
            registerPanel.showMessage(message);
        } else {
            loginPanel.showMessage(message);
        }
    }

    private void createRoom() {
        if (!clientController.isConnected()) {
            mainMenuPanel.setStatus("Koneksi terputus. Silakan masuk kembali.", true);
            return;
        }
        mainMenuPanel.setBusy(true);
        mainFrame.showLobby();
        clientController.createRoom();
    }

    private void joinRoom() {
        String roomCode = mainMenuPanel.getRoomCode();
        if (roomCode.isEmpty()) {
            mainMenuPanel.setStatus("Masukkan kode room terlebih dahulu.", true);
            return;
        }
        if (!clientController.isValidRoomCode(roomCode)) {
            mainMenuPanel.setStatus("Kode room harus terdiri dari 6 angka.", true);
            return;
        }
        if (!clientController.isConnected()) {
            mainMenuPanel.setStatus("Koneksi terputus. Silakan masuk kembali.", true);
            return;
        }
        mainMenuPanel.setBusy(true);
        mainFrame.showLobby();
        clientController.joinRoom(roomCode);
    }

    private static String fetchOnlineEndpoint() throws IOException {
        HttpURLConnection conn = (HttpURLConnection) URI.create(AppConfig.getOnlineDiscoveryUrl()).toURL().openConnection();
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);
        conn.setRequestMethod("GET");
        try {
            if (conn.getResponseCode() != 200) {
                throw new IOException("Server Online sedang offline. Pastikan Instabox aktif.");
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line = reader.readLine();
                if (line == null || line.trim().isEmpty()) {
                    throw new IOException("Alamat Server Online belum tersedia.");
                }
                return line.trim();
            }
        } finally {
            conn.disconnect();
        }
    }
}
