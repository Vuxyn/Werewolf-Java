package view.page;

import controller.ClientController;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import model.RoomSettings;
import view.CircleAvatar;
import view.PlayerViewData;
import view.RoundedButton;
import view.RoundedPanel;
import view.UiTheme;
import view.dialog.ConfirmActionDialog;
import view.dialog.PlayerProfileDialog;
import view.dialog.RoomSettingsDialog;


public class LobbyPanel extends JPanel {

    private static final int COUNTDOWN_SECONDS = 5;

    private final ClientController controller;
    private final Map<Integer, PlayerViewData> players = new LinkedHashMap<>();
    private final Set<Integer> selectedPlayerIds = new LinkedHashSet<>();

    private final JPanel backgroundPanel;
    private final JPanel playerGrid = new JPanel(new GridBagLayout());
    private final JTextArea chatArea = new JTextArea();
    private final JTextField chatInput = new JTextField();

    private final JLabel roomCodeLabel = new JLabel("ROOM: -");
    private final JLabel playerCountLabel = new JLabel("0 / 12 PEMAIN");
    private final JLabel serverAddressLabel = new JLabel("Server belum terhubung");
    private final JLabel roomStatusLabel = new JLabel("MENUNGGU PEMAIN");
    private final JLabel settingsSummaryLabel = new JLabel("Malam 45d | Diskusi 60d | Voting 30d");
    private final JLabel selectedInfoLabel = new JLabel("Belum ada pemain dipilih");
    private final JLabel statusLabel = new JLabel("Buat room atau gabung ke room teman.");

    private final RoundedButton copyCodeButton = new RoundedButton("Salin Kode");
    private final RoundedButton exitButton = new RoundedButton("Keluar Room");
    private final RoundedButton viewProfileButton = new RoundedButton("Lihat Profil");
    private final RoundedButton settingsButton = new RoundedButton("Pengaturan");
    private final RoundedButton addBotButton = new RoundedButton("+ Bot");
    private final RoundedButton removeBotButton = new RoundedButton("- Bot");
    private final RoundedButton kickButton = new RoundedButton("Keluarkan Pemain");
    private final RoundedButton startButton = new RoundedButton("Mulai Pertandingan");
    private final RoundedButton sendChatButton = new RoundedButton("Kirim");

    private int localPlayerId = -1;
    private int maxPlayers = 12;
    private int serverPlayerCount;
    private int botCount;
    private RoomSettings roomSettings = new RoomSettings();
    private String roomCode = "";
    private String roomStatus = "CLOSED";
    private String serverAddress = "";

    private boolean startCountdownActive;
    private int countdownRemaining;
    private Timer countdownTimer;
    private Runnable onLogout;

    public LobbyPanel(ClientController controller) {
        if (controller == null) {
            throw new IllegalArgumentException("ClientController tidak boleh null.");
        }
        this.controller = controller;
        this.localPlayerId = controller.getPlayerId();
        this.backgroundPanel = UiTheme.createBackdrop(
            "01-lobby-hall-background.jpg",
            new Color(11, 10, 14, 175),
            new Color(6, 5, 8, 232)
        );

        setLayout(new BorderLayout());
        setOpaque(false);
        backgroundPanel.setLayout(new BorderLayout(12, 12));
        backgroundPanel.setBorder(new EmptyBorder(16, 18, 16, 18));
        add(backgroundPanel, BorderLayout.CENTER);

        buildInterface();
        controller.setLobbyPanel(this);
        updateControls();
    }

    private void buildInterface() {
        backgroundPanel.add(buildHeader(), BorderLayout.NORTH);
        backgroundPanel.add(buildMainContent(), BorderLayout.CENTER);
    }

    private JPanel buildHeader() {
        RoundedPanel header = new RoundedPanel(new BorderLayout(16, 6), UiTheme.GAME_SURFACE_NIGHT, UiTheme.GAME_BORDER_ASH, 14, 1.2f);
        header.setBorder(new EmptyBorder(12, 18, 12, 18));

        JPanel identity = new JPanel();
        identity.setOpaque(false);
        identity.setLayout(new BoxLayout(identity, BoxLayout.Y_AXIS));

        ImageIcon titleIcon = UiTheme.loadTitleLogo(56);
        JLabel title = titleIcon != null ? new JLabel(titleIcon) : new JLabel("BALAI DESA HOLLOW NIGHT");
        title.setForeground(UiTheme.GAME_TEXT_BONE);
        title.setFont(UiTheme.displayFont(Font.BOLD, 21));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        roomCodeLabel.setForeground(UiTheme.GAME_BRONZE_BRIGHT);
        roomCodeLabel.setFont(UiTheme.monoFont(Font.BOLD, 13));
        playerCountLabel.setForeground(UiTheme.GAME_BRONZE_BRIGHT);
        playerCountLabel.setFont(UiTheme.uiFont(Font.BOLD, 12));
        serverAddressLabel.setForeground(UiTheme.GAME_TEXT_FOG);
        serverAddressLabel.setFont(UiTheme.uiFont(Font.PLAIN, 11));
        serverAddressLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        settingsSummaryLabel.setForeground(UiTheme.GAME_TEXT_FOG);
        settingsSummaryLabel.setFont(UiTheme.uiFont(Font.PLAIN, 11));
        settingsSummaryLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        copyCodeButton.applySecondaryColors();
        copyCodeButton.setBorder(new EmptyBorder(5, 10, 5, 10));
        copyCodeButton.setFont(UiTheme.uiFont(Font.BOLD, 11));

        JPanel roomInfo = new JPanel();
        roomInfo.setOpaque(false);
        roomInfo.setLayout(new BoxLayout(roomInfo, BoxLayout.X_AXIS));
        roomInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        roomInfo.add(roomCodeLabel);
        roomInfo.add(Box.createHorizontalStrut(10));
        roomInfo.add(copyCodeButton);
        roomInfo.add(Box.createHorizontalStrut(12));
        roomInfo.add(playerCountLabel);

        identity.add(title);
        identity.add(Box.createVerticalStrut(6));
        identity.add(roomInfo);
        identity.add(Box.createVerticalStrut(4));
        identity.add(serverAddressLabel);
        identity.add(Box.createVerticalStrut(2));
        identity.add(settingsSummaryLabel);

        roomStatusLabel.setForeground(UiTheme.GAME_SAGE);
        roomStatusLabel.setFont(UiTheme.uiFont(Font.BOLD, 11));

        exitButton.setColors(
            new Color(78, 26, 29, 235),
            new Color(132, 36, 38),
            UiTheme.GAME_CRIMSON_DEEP,
            new Color(142, 56, 58),
            UiTheme.GAME_CRIMSON_BRIGHT
        );
        exitButton.setIcon(UiTheme.loadIcon("exit_door.png", 16));
        exitButton.setIconTextGap(6);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        roomStatusLabel.setAlignmentX(Component.RIGHT_ALIGNMENT);
        exitButton.setAlignmentX(Component.RIGHT_ALIGNMENT);
        right.add(roomStatusLabel);
        right.add(Box.createVerticalStrut(8));
        right.add(exitButton);

        header.add(identity, BorderLayout.CENTER);
        header.add(right, BorderLayout.EAST);

        copyCodeButton.addActionListener(e -> copyRoomCode());
        exitButton.addActionListener(e -> leaveRoom());
        return header;
    }

    private JPanel buildMainContent() {
        JPanel left = buildPlayerArea();
        JPanel right = buildChatArea();
        right.setPreferredSize(new Dimension(346, 0));
        right.setMinimumSize(new Dimension(300, 300));

        JPanel body = new JPanel(new BorderLayout(16, 0));
        body.setOpaque(false);
        body.add(left, BorderLayout.CENTER);
        body.add(right, BorderLayout.EAST);
        return body;
    }

    private JPanel buildPlayerArea() {
        JPanel panel = new JPanel(new BorderLayout(9, 9));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(2, 0, 2, 8));

        JPanel titleBar = new JPanel(new BorderLayout(8, 5));
        titleBar.setOpaque(false);

        JLabel title = new JLabel("WARGA DI BALAI DESA");
        title.setForeground(UiTheme.GAME_TEXT_BONE);
        title.setFont(UiTheme.displayFont(Font.BOLD, 18));

        selectedInfoLabel.setForeground(UiTheme.GAME_TEXT_FOG);
        selectedInfoLabel.setFont(UiTheme.uiFont(Font.PLAIN, 12));

        titleBar.add(title, BorderLayout.WEST);
        titleBar.add(selectedInfoLabel, BorderLayout.EAST);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(titleBar, BorderLayout.CENTER);

        viewProfileButton.applySecondaryColors();
        settingsButton.applySecondaryColors();
        addBotButton.applySecondaryColors();
        removeBotButton.applySecondaryColors();
        kickButton.setColors(
            new Color(98, 30, 34),
            UiTheme.GAME_CRIMSON_BRIGHT,
            UiTheme.GAME_CRIMSON_DEEP,
            UiTheme.GAME_CRIMSON,
            UiTheme.GAME_TEXT_BONE
        );

        playerGrid.setOpaque(false);
        JScrollPane gridScroll = new JScrollPane(playerGrid);
        gridScroll.setBorder(new EmptyBorder(6, 6, 6, 6));
        gridScroll.setOpaque(false);
        gridScroll.getViewport().setOpaque(false);
        gridScroll.getVerticalScrollBar().setUnitIncrement(18);
        UiTheme.applyThinScrollBar(gridScroll, new Color(102, 90, 100, 185), new Color(0, 0, 0, 0));

        RoundedPanel gridWrapper = new RoundedPanel(new BorderLayout(), new Color(16, 14, 18, 150), UiTheme.withAlpha(UiTheme.GAME_BORDER_ASH, 150), 14, 1f);
        gridWrapper.add(gridScroll, BorderLayout.CENTER);

        RoundedPanel footer = new RoundedPanel(new BorderLayout(8, 8), UiTheme.GAME_SURFACE_NIGHT, UiTheme.GAME_BORDER_ASH, 12, 1f);
        footer.setBorder(new EmptyBorder(10, 14, 10, 14));

        statusLabel.setForeground(UiTheme.GAME_TEXT_FOG);
        statusLabel.setFont(UiTheme.uiFont(Font.PLAIN, 12));

        startButton.applyPrimaryColors();
        startButton.setPreferredSize(new Dimension(220, 42));
        startButton.setFont(UiTheme.displayFont(Font.BOLD, 13));

        JPanel actionButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        actionButtons.setOpaque(false);
        actionButtons.add(viewProfileButton);
        actionButtons.add(settingsButton);
        actionButtons.add(addBotButton);
        actionButtons.add(removeBotButton);
        actionButtons.add(kickButton);

        JPanel bottomControls = new JPanel(new BorderLayout(8, 0));
        bottomControls.setOpaque(false);
        bottomControls.add(actionButtons, BorderLayout.WEST);
        bottomControls.add(startButton, BorderLayout.EAST);

        JPanel footerContent = new JPanel(new BorderLayout(5, 7));
        footerContent.setOpaque(false);
        footerContent.add(statusLabel, BorderLayout.NORTH);
        footerContent.add(bottomControls, BorderLayout.SOUTH);
        footer.add(footerContent, BorderLayout.CENTER);

        panel.add(top, BorderLayout.NORTH);
        panel.add(gridWrapper, BorderLayout.CENTER);
        panel.add(footer, BorderLayout.SOUTH);

        viewProfileButton.addActionListener(e -> openSelectedProfile());
        settingsButton.addActionListener(e -> openRoomSettings());
        addBotButton.addActionListener(e -> controller.addBot());
        removeBotButton.addActionListener(e -> controller.removeBot());
        kickButton.addActionListener(e -> kickSelectedPlayers());
        startButton.addActionListener(e -> toggleStartCountdown());

        return panel;
    }

    private JPanel buildChatArea() {
        RoundedPanel panel = new RoundedPanel(new BorderLayout(8, 8), UiTheme.GAME_SURFACE_NIGHT, UiTheme.GAME_BORDER_ASH, 16, 1.2f);
        panel.setBorder(new EmptyBorder(14, 14, 14, 14));

        JPanel heading = new JPanel(new BorderLayout(5, 3));
        heading.setOpaque(false);

        JLabel title = new JLabel("RUANG OBROLAN");
        title.setForeground(UiTheme.GAME_TEXT_BONE);
        title.setFont(UiTheme.displayFont(Font.BOLD, 17));
        title.setIcon(UiTheme.loadIcon("chat_public.png", 18));
        title.setIconTextGap(8);

        JLabel subtitle = new JLabel("Chat Lobby dan catatan sistem");
        subtitle.setForeground(UiTheme.GAME_TEXT_FOG);
        subtitle.setFont(UiTheme.uiFont(Font.PLAIN, 11));

        JPanel headingText = new JPanel();
        headingText.setOpaque(false);
        headingText.setLayout(new BoxLayout(headingText, BoxLayout.Y_AXIS));
        headingText.add(title);
        headingText.add(Box.createVerticalStrut(4));
        headingText.add(subtitle);
        heading.add(headingText, BorderLayout.CENTER);

        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setOpaque(false);
        chatArea.setForeground(UiTheme.GAME_TEXT_BONE);
        chatArea.setCaretColor(UiTheme.GAME_TEXT_BONE);
        chatArea.setFont(UiTheme.uiFont(Font.PLAIN, 12));
        chatArea.setBorder(new EmptyBorder(10, 10, 10, 10));
        chatArea.setText("Selamat datang di Balai Desa.\n\n"
            + "Pesan pemain dan aktivitas room akan muncul di sini.");

        JScrollPane chatScroll = new JScrollPane(chatArea);
        chatScroll.setBorder(null);
        chatScroll.setOpaque(false);
        chatScroll.getViewport().setOpaque(false);
        chatScroll.getVerticalScrollBar().setUnitIncrement(14);
        UiTheme.applyThinScrollBar(chatScroll, new Color(92, 82, 94, 180), new Color(0, 0, 0, 0));

        RoundedPanel chatWrapper = new RoundedPanel(new BorderLayout(), new Color(12, 10, 13, 185), UiTheme.withAlpha(UiTheme.GAME_BORDER_ASH, 120), 12, 1f);
        chatWrapper.add(chatScroll, BorderLayout.CENTER);

        sendChatButton.applyPrimaryColors();
        sendChatButton.setBorder(new EmptyBorder(8, 14, 8, 14));
        UiTheme.styleAuthInput(chatInput);
        chatInput.setFont(UiTheme.uiFont(Font.PLAIN, 12));
        chatInput.setToolTipText("Ketik pesan untuk semua pemain di lobby");

        JPanel composer = new JPanel(new BorderLayout(6, 0));
        composer.setOpaque(false);
        composer.add(chatInput, BorderLayout.CENTER);
        composer.add(sendChatButton, BorderLayout.EAST);

        panel.add(heading, BorderLayout.NORTH);
        panel.add(chatWrapper, BorderLayout.CENTER);
        panel.add(composer, BorderLayout.SOUTH);

        sendChatButton.addActionListener(e -> sendLobbyChat());
        chatInput.addActionListener(e -> sendLobbyChat());
        return panel;
    }

    public void setOnLogout(Runnable onLogout) {
        this.onLogout = onLogout;
    }

    public void setLocalPlayerId(int playerId) {
        this.localPlayerId = playerId;
        updateControls();
    }

    public void setServerAddress(String address) {
        serverAddress = address == null ? "" : address;
        serverAddressLabel.setText(
            serverAddress.isEmpty() ? "Server belum terhubung" : "Alamat Host: " + serverAddress
        );
    }

    public void setRoomInfo(String code, String status, int playerCount, int maxPlayers) {
        roomCode = code == null ? "" : code;
        roomStatus = status == null ? "CLOSED" : status;
        serverPlayerCount = Math.max(0, playerCount);
        this.maxPlayers = maxPlayers < 1 ? 12 : Math.min(12, maxPlayers);

        roomCodeLabel.setText("KODE ROOM: " + (roomCode.isEmpty() ? "-" : roomCode));
        playerCountLabel.setText(getDisplayedPlayerCount() + " / " + this.maxPlayers + " PEMAIN");
        roomStatusLabel.setText(displayRoomStatus(roomStatus));
        updateControls();
    }

    public void updateRoomSettings(RoomSettings settings, int bots) {
        if (settings != null) {
            this.roomSettings = settings;
            this.maxPlayers = settings.getMaxPlayers();
        }
        this.botCount = Math.max(0, bots);
        playerCountLabel.setText(getDisplayedPlayerCount() + " / " + this.maxPlayers + " PEMAIN");
        settingsSummaryLabel.setText(
            "Malam " + roomSettings.getNightDurationSeconds() + "d | Diskusi "
                + roomSettings.getDiscussionDurationSeconds() + "d | Voting "
                + roomSettings.getVotingDurationSeconds() + "d"
                + (roomSettings.isEarlyAdvanceEnabled() ? " | Auto-Lanjut" : "")
                + (botCount > 0 ? " | Bot: " + botCount : "")
        );
        updateControls();
    }

    public void beginPlayerSnapshot() {
        players.clear();
        selectedPlayerIds.clear();
        renderPlayerGrid();
        updateControls();
    }

    public void refreshPlayers(ArrayList<PlayerViewData> latestPlayers) {
        if (latestPlayers == null) {
            return;
        }

        players.clear();
        for (PlayerViewData player : latestPlayers) {
            if (player != null && players.size() < 12) {
                players.put(player.getId(), player);
            }
        }
        selectedPlayerIds.retainAll(players.keySet());
        serverPlayerCount = players.size();
        playerCountLabel.setText(getDisplayedPlayerCount() + " / " + maxPlayers + " PEMAIN");

        renderPlayerGrid();
        updateControls();
    }

    public void appendLobbyChat(String sender, String content, boolean systemMessage) {
        if (sender == null || sender.trim().isEmpty()) {
            sender = systemMessage ? "SISTEM" : "Pemain";
        }
        appendChatLine(sender, content, systemMessage);
    }

    public void appendSystemLog(String message) {
        if (message == null || message.trim().isEmpty()) {
            return;
        }
        appendChatLine("SISTEM", message, true);
    }

    public void showStatus(String message) {
        if (message == null || message.trim().isEmpty()) {
            return;
        }
        statusLabel.setText(message);
    }

    public void clearRoom() {
        cancelStartCountdown(null);
        roomCode = "";
        roomStatus = "CLOSED";
        serverPlayerCount = 0;
        botCount = 0;
        roomSettings = new RoomSettings();
        selectedPlayerIds.clear();
        players.clear();
        roomCodeLabel.setText("KODE ROOM: -");
        playerCountLabel.setText("0 / 12 PEMAIN");
        roomStatusLabel.setText("BELUM MEMILIKI ROOM");
        settingsSummaryLabel.setText("Malam 45d | Diskusi 60d | Voting 30d");
        chatArea.setText("Anda telah keluar dari room.\n\nBuat room atau gabung melalui menu utama.");
        statusLabel.setText("Buat room atau gabung menggunakan kode dari Host.");
        renderPlayerGrid();
        updateControls();
    }

    private void renderPlayerGrid() {
        playerGrid.removeAll();

        ArrayList<PlayerViewData> list = new ArrayList<>(players.values());
        int row = 0;

        for (int start = 0; start < list.size(); start += 3) {
            int count = Math.min(3, list.size() - start);
            int[] columns;
            if (count == 1) {
                columns = new int[]{1};
            } else if (count == 2) {
                columns = new int[]{0, 2};
            } else {
                columns = new int[]{0, 1, 2};
            }

            for (int column = 0; column < 3; column++) {
                PlayerViewData playerAtColumn = null;
                for (int i = 0; i < count; i++) {
                    if (columns[i] == column) {
                        playerAtColumn = list.get(start + i);
                        break;
                    }
                }

                Component cell;
                if (playerAtColumn == null) {
                    JPanel emptyCell = new JPanel();
                    emptyCell.setOpaque(false);
                    emptyCell.setPreferredSize(new Dimension(190, 104));
                    cell = emptyCell;
                } else {
                    cell = createPlayerCard(playerAtColumn);
                }

                GridBagConstraints constraints = new GridBagConstraints();
                constraints.gridx = column;
                constraints.gridy = row;
                constraints.weightx = 1;
                constraints.weighty = 0;
                constraints.fill = GridBagConstraints.HORIZONTAL;
                constraints.insets = new Insets(7, 7, 7, 7);
                playerGrid.add(cell, constraints);
            }
            row++;
        }

        GridBagConstraints filler = new GridBagConstraints();
        filler.gridx = 0;
        filler.gridy = Math.max(0, row);
        filler.gridwidth = 3;
        filler.weightx = 1;
        filler.weighty = 1;
        filler.fill = GridBagConstraints.BOTH;
        JPanel fillerPanel = new JPanel();
        fillerPanel.setOpaque(false);
        playerGrid.add(fillerPanel, filler);

        playerGrid.revalidate();
        playerGrid.repaint();
        selectedInfoLabel.setText(selectedPlayerIds.size() + " pemain dipilih");
    }

    private RoundedPanel createPlayerCard(PlayerViewData player) {
        boolean initiallySelected = selectedPlayerIds.contains(player.getId());
        return LobbyPlayerCardFactory.createCard(
            player,
            initiallySelected,
            this::togglePlayerSelection,
            this::openPlayerProfile
        );
    }

    private void togglePlayerSelection(int playerId, RoundedPanel card, CircleAvatar avatar) {
        if (!selectedPlayerIds.add(playerId)) {
            selectedPlayerIds.remove(playerId);
        }
        LobbyPlayerCardFactory.applyCardStyle(card, avatar, selectedPlayerIds.contains(playerId));
        selectedInfoLabel.setText(selectedPlayerIds.size() + " pemain dipilih");
        updateControls();
    }

    private void openRoomSettings() {
        if (!controller.isLocalHost()) {
            showStatus("Hanya Host yang dapat mengubah pengaturan room.");
            return;
        }
        RoomSettingsDialog dialog = new RoomSettingsDialog(
            SwingUtilities.getWindowAncestor(this),
            roomSettings,
            getDisplayedPlayerCount(),
            updated -> controller.updateRoomSettings(updated)
        );
        dialog.setVisible(true);
    }

    // Profil, kick, countdown, chat, dan tombol keluar.
    private void openSelectedProfile() {
        if (selectedPlayerIds.size() != 1) {
            showStatus("Pilih tepat satu pemain untuk melihat profil.");
            return;
        }
        int targetId = selectedPlayerIds.iterator().next();
        openPlayerProfile(targetId);
    }

    private void openPlayerProfile(int targetPlayerId) {
        if (!players.containsKey(targetPlayerId)) {
            showStatus("Pemain tidak lagi berada dalam room.");
            return;
        }
        boolean ownProfile = targetPlayerId == localPlayerId;
        PlayerProfileDialog dialog = new PlayerProfileDialog(
            SwingUtilities.getWindowAncestor(this),
            controller,
            ownProfile ? 0 : targetPlayerId,
            ownProfile,
            null
        );
        dialog.setVisible(true);
    }

    private void kickSelectedPlayers() {
        if (!controller.isLocalHost()) {
            showStatus("Hanya Host yang dapat mengeluarkan pemain.");
            return;
        }

        ArrayList<Integer> targets = new ArrayList<>();
        ArrayList<String> names = new ArrayList<>();
        for (Integer playerId : selectedPlayerIds) {
            if (playerId == null || playerId == localPlayerId) {
                continue;
            }
            PlayerViewData player = players.get(playerId);
            if (player != null && !player.isHost()) {
                targets.add(playerId);
                names.add(player.getName());
            }
        }

        if (targets.isEmpty()) {
            showStatus("Pilih satu atau beberapa pemain selain Host.");
            return;
        }

        String description;
        if (names.size() == 1) {
            description = "Keluarkan " + names.get(0) + " dari room?";
        } else {
            description = "Keluarkan " + names.size() + " pemain terpilih dari room?";
        }

        if (ConfirmActionDialog.show(this, "Keluarkan Pemain", description)) {
            controller.removePlayers(targets);
            selectedPlayerIds.clear();
            renderPlayerGrid();
            updateControls();
            showStatus("Permintaan mengeluarkan pemain dikirim ke server.");
        }
    }

    private void toggleStartCountdown() {
        if (!controller.isLocalHost()) {
            showStatus("Hanya Host yang dapat memulai pertandingan.");
            return;
        }

        if (startCountdownActive) {
            cancelStartCountdown("Hitung mundur dibatalkan oleh Host.");
            return;
        }

        if (!controller.canStartMatch()) {
            showStatus("Minimal 6 pemain harus terhubung dan aktif untuk memulai.");
            return;
        }

        startCountdownActive = true;
        countdownRemaining = COUNTDOWN_SECONDS;
        startButton.setText("Batalkan (" + countdownRemaining + ")");
        statusLabel.setText("Pertandingan dimulai dalam " + countdownRemaining
            + " detik. Klik Batalkan untuk membatalkan.");
        updateControls();

        countdownTimer = new Timer(1000, e -> {
            if (!controller.canStartMatch()) {
                cancelStartCountdown("Hitung mundur dibatalkan: pemain tidak lagi memenuhi syarat.");
                return;
            }

            countdownRemaining--;
            if (countdownRemaining <= 0) {
                stopCountdownTimer();
                startCountdownActive = false;
                startButton.setText("Memulai...");
                startButton.setEnabled(false);
                statusLabel.setText("Host memulai pertandingan...");
                controller.startMatch();
                return;
            }

            startButton.setText("Batalkan (" + countdownRemaining + ")");
            statusLabel.setText("Pertandingan dimulai dalam " + countdownRemaining
                + " detik. Klik Batalkan untuk membatalkan.");
        });
        countdownTimer.start();
    }

    private void cancelStartCountdown(String message) {
        stopCountdownTimer();
        boolean wasActive = startCountdownActive;
        startCountdownActive = false;
        countdownRemaining = 0;
        startButton.setText("Mulai Pertandingan");
        if (message != null && wasActive) {
            statusLabel.setText(message);
        }
        updateControls();
    }

    private void stopCountdownTimer() {
        if (countdownTimer != null) {
            countdownTimer.stop();
            countdownTimer = null;
        }
    }

    private void sendLobbyChat() {
        String content = chatInput.getText().trim();
        if (content.isEmpty()) {
            return;
        }
        if (roomCode.isEmpty() || !"WAITING".equals(roomStatus)) {
            showStatus("Chat lobby hanya tersedia ketika room menunggu pemain.");
            return;
        }
        if (content.length() > 500) {
            showStatus("Pesan maksimal 500 karakter.");
            return;
        }
        controller.sendLobbyChat(content);
        chatInput.setText("");
    }

    private void copyRoomCode() {
        if (roomCode == null || roomCode.isEmpty()) {
            showStatus("Kode room belum tersedia.");
            return;
        }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
            new StringSelection(roomCode), null
        );
        showStatus("Kode room " + roomCode + " berhasil disalin.");
    }

    private void leaveRoom() {
        if (roomCode.isEmpty()) {
            if (onLogout != null) {
                onLogout.run();
            }
            return;
        }
        if (ConfirmActionDialog.show(
                this,
                "Keluar Room",
                controller.isLocalHost()
                    ? "Keluar sebagai Host akan memindahkan Host ke pemain lain (atau menutup room jika kosong). Lanjutkan?"
                    : "Kamu akan meninggalkan room. Lanjutkan?")) {
            cancelStartCountdown(null);
            if (onLogout != null) {
                onLogout.run();
            }
        }
    }

    private void appendChatLine(String sender, String content, boolean systemMessage) {
        if (content == null || content.trim().isEmpty()) {
            return;
        }
        String time = LocalTime.now().withNano(0).toString();
        String prefix = systemMessage ? "[KRONIK] " : "[LOBBY] ";
        chatArea.append("[" + time + "] " + prefix + sender + ": " + content.trim() + "\n\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    private void updateControls() {
        boolean inRoom = roomCode != null && !roomCode.isEmpty();
        boolean host = controller.isLocalHost() && "WAITING".equals(roomStatus) && inRoom;
        boolean exactlyOneSelected = selectedPlayerIds.size() == 1;

        copyCodeButton.setEnabled(inRoom);
        viewProfileButton.setVisible(exactlyOneSelected);
        viewProfileButton.setEnabled(exactlyOneSelected);

        settingsButton.setVisible(host);
        settingsButton.setEnabled(host && !startCountdownActive);
        addBotButton.setVisible(host);
        addBotButton.setEnabled(host && !startCountdownActive && getDisplayedPlayerCount() < maxPlayers);
        removeBotButton.setVisible(host);
        removeBotButton.setEnabled(host && !startCountdownActive && botCount > 0);

        kickButton.setVisible(host);
        kickButton.setEnabled(host && hasKickableSelection());
        kickButton.setText("Keluarkan (" + countKickableSelection() + ")");

        startButton.setVisible(host);
        startButton.setEnabled(host && (startCountdownActive || controller.canStartMatch()));

        chatInput.setEnabled(inRoom && "WAITING".equals(roomStatus));
        sendChatButton.setEnabled(inRoom && "WAITING".equals(roomStatus));
        exitButton.setEnabled(true);

        if (!host && startCountdownActive) {
            cancelStartCountdown("Hitung mundur dibatalkan.");
        }
    }

    private boolean hasKickableSelection() {
        return countKickableSelection() > 0;
    }

    private int countKickableSelection() {
        int count = 0;
        for (Integer id : selectedPlayerIds) {
            PlayerViewData player = players.get(id);
            if (id != null && id != localPlayerId && player != null && !player.isHost()) {
                count++;
            }
        }
        return count;
    }

    private int getDisplayedPlayerCount() {
        return players.isEmpty() ? serverPlayerCount : players.size();
    }

    private String displayRoomStatus(String status) {
        if ("WAITING".equals(status)) {
            return "MENUNGGU PEMAIN";
        }
        if ("PLAYING".equals(status)) {
            return "PERTANDINGAN BERLANGSUNG";
        }
        if ("CLOSED".equals(status)) {
            return "ROOM DITUTUP";
        }
        return status;
    }
}
