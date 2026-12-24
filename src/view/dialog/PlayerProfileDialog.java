package view.dialog;

import controller.ClientController;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.plaf.basic.BasicToggleButtonUI;
import model.MatchHistoryEntry;
import model.PlayerProfile;
import model.roles.RoleRegistry;
import view.RoundedButton;
import view.UiTheme;

public final class PlayerProfileDialog extends JDialog {

    private final ClientController controller;
    private final int targetPlayerId;
    private final boolean avatarEditable;
    private final IntConsumer onAvatarChanged;

    private final JLabel avatarLabel = new JLabel("?", SwingConstants.CENTER);
    private final JLabel displayNameLabel = new JLabel("Memuat profil...");
    private final JLabel usernameLabel = new JLabel(" ");
    private final JLabel accountStatusLabel = new JLabel(" ");
    private final JLabel winsLabel = new JLabel("-");
    private final JLabel drawsLabel = new JLabel("-");
    private final JLabel lossesLabel = new JLabel("-");
    private final JLabel totalMatchesLabel = new JLabel("-");
    private final JLabel winRateLabel = new JLabel("-");
    private final JLabel factionWinsLabel = new JLabel("-");
    private final JLabel mostPlayedRoleLabel = new JLabel("-");
    private final JLabel profileStatusLabel = new JLabel("Mengambil data profil dari server...");

    private static final DateTimeFormatter HISTORY_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final JPanel avatarPickerPanel = new JPanel(new GridLayout(2, 6, 7, 7));
    private final ArrayList<JToggleButton> avatarButtons = new ArrayList<>();
    private final DefaultListModel<String> historyModel = new DefaultListModel<>();
    private final RoundedButton saveAvatarButton = new RoundedButton("Simpan Avatar");

    private PlayerProfile currentProfile;
    private int selectedAvatarIndex = 1;
    private boolean savingAvatar;

    public PlayerProfileDialog(
            Window owner,
            ClientController controller,
            int targetPlayerId,
            boolean avatarEditable,
            IntConsumer onAvatarChanged
    ) {
        super(owner, "Profil Pemain", Dialog.ModalityType.APPLICATION_MODAL);

        if (controller == null) {
            throw new IllegalArgumentException("ClientController tidak boleh null.");
        }

        this.controller = controller;
        this.targetPlayerId = Math.max(0, targetPlayerId);
        this.avatarEditable = avatarEditable;
        this.onAvatarChanged = onAvatarChanged;

        buildInterface();
        requestProfile();
        requestMatchHistory();
    }

    private void buildInterface() {
        setUndecorated(true);

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(UiTheme.NIGHT_PANEL);
        root.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(UiTheme.GOLD, 2, true),
            new EmptyBorder(0, 0, 0, 0)
        ));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(UiTheme.NIGHT_CARD);
        header.setBorder(new EmptyBorder(14, 18, 14, 18));

        JLabel heading = new JLabel("CATATAN PEMAIN");
        heading.setForeground(UiTheme.GOLD);
        heading.setFont(UiTheme.displayFont(Font.BOLD, 17));

        JButton closeButton = new JButton("×");
        closeButton.setForeground(UiTheme.TEXT);
        closeButton.setBackground(UiTheme.NIGHT_PANEL);
        closeButton.setFocusPainted(false);
        closeButton.setBorder(new EmptyBorder(4, 11, 4, 11));
        closeButton.addActionListener(e -> dispose());

        header.add(heading, BorderLayout.WEST);
        header.add(closeButton, BorderLayout.EAST);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new javax.swing.BoxLayout(body, javax.swing.BoxLayout.Y_AXIS));
        body.setBorder(new EmptyBorder(18, 20, 16, 20));

        JPanel identity = new JPanel(new BorderLayout(14, 4));
        identity.setOpaque(false);

        avatarLabel.setPreferredSize(new Dimension(82, 82));
        avatarLabel.setOpaque(true);
        avatarLabel.setBackground(UiTheme.NIGHT_CARD);
        avatarLabel.setForeground(UiTheme.TEXT);
        avatarLabel.setBorder(new LineBorder(UiTheme.GOLD, 2, true));

        JPanel identityText = new JPanel();
        identityText.setOpaque(false);
        identityText.setLayout(new javax.swing.BoxLayout(identityText, javax.swing.BoxLayout.Y_AXIS));

        displayNameLabel.setForeground(UiTheme.TEXT);
        displayNameLabel.setFont(UiTheme.displayFont(Font.BOLD, 22));
        usernameLabel.setForeground(UiTheme.MUTED);
        usernameLabel.setFont(UiTheme.uiFont(Font.PLAIN, 13));
        accountStatusLabel.setForeground(UiTheme.GREEN);
        accountStatusLabel.setFont(UiTheme.uiFont(Font.BOLD, 11));

        identityText.add(displayNameLabel);
        identityText.add(javax.swing.Box.createVerticalStrut(6));
        identityText.add(usernameLabel);
        identityText.add(javax.swing.Box.createVerticalStrut(7));
        identityText.add(accountStatusLabel);

        identity.add(avatarLabel, BorderLayout.WEST);
        identity.add(identityText, BorderLayout.CENTER);

        body.add(identity);
        body.add(javax.swing.Box.createVerticalStrut(18));
        body.add(sectionTitle("RINGKASAN PERTANDINGAN"));
        body.add(javax.swing.Box.createVerticalStrut(9));
        body.add(buildResultCards());
        body.add(javax.swing.Box.createVerticalStrut(10));
        body.add(buildMetricCards());
        body.add(javax.swing.Box.createVerticalStrut(18));
        body.add(sectionTitle("DETAIL PERMAINAN"));
        body.add(javax.swing.Box.createVerticalStrut(9));
        body.add(buildDetailPanel());
        body.add(javax.swing.Box.createVerticalStrut(18));
        body.add(sectionTitle("RIWAYAT PERTANDINGAN TERAKHIR"));
        body.add(javax.swing.Box.createVerticalStrut(8));
        body.add(buildHistoryPanel());

        if (avatarEditable) {
            body.add(javax.swing.Box.createVerticalStrut(18));
            body.add(sectionTitle("PILIH AVATAR"));
            body.add(javax.swing.Box.createVerticalStrut(8));
            body.add(buildAvatarPicker());
        }

        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(UiTheme.NIGHT_PANEL);
        scroll.setBackground(UiTheme.NIGHT_PANEL);
        scroll.getVerticalScrollBar().setUnitIncrement(15);
        UiTheme.applyThinScrollBar(scroll, new Color(96, 86, 98), UiTheme.NIGHT_PANEL);

        JPanel footer = new JPanel(new BorderLayout(8, 8));
        footer.setBackground(UiTheme.NIGHT_CARD);
        footer.setBorder(new EmptyBorder(10, 18, 10, 18));

        profileStatusLabel.setForeground(UiTheme.MUTED);
        profileStatusLabel.setFont(UiTheme.uiFont(Font.PLAIN, 11));

        RoundedButton closeFooterButton = new RoundedButton("Tutup");
        closeFooterButton.applySecondaryColors();
        closeFooterButton.addActionListener(e -> dispose());

        saveAvatarButton.applyBronzeColors();
        saveAvatarButton.setFont(UiTheme.displayFont(Font.BOLD, 12));
        saveAvatarButton.setVisible(avatarEditable);
        saveAvatarButton.setEnabled(false);
        saveAvatarButton.addActionListener(e -> saveSelectedAvatar());

        JPanel footerButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 7, 0));
        footerButtons.setOpaque(false);
        footerButtons.add(saveAvatarButton);
        footerButtons.add(closeFooterButton);

        footer.add(profileStatusLabel, BorderLayout.CENTER);
        footer.add(footerButtons, BorderLayout.EAST);

        root.add(header, BorderLayout.NORTH);
        root.add(scroll, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
        setSize(590, avatarEditable ? 690 : 575);
        setMinimumSize(new Dimension(530, 520));
        setLocationRelativeTo(getOwner());
    }

    private JPanel buildResultCards() {
        JPanel panel = new JPanel(new GridLayout(1, 3, 9, 0));
        panel.setOpaque(false);
        panel.add(statCard("MENANG", winsLabel, UiTheme.GREEN));
        panel.add(statCard("SERI", drawsLabel, UiTheme.MUTED));
        panel.add(statCard("KALAH", lossesLabel, UiTheme.RED));
        return panel;
    }

    private JPanel buildMetricCards() {
        JPanel panel = new JPanel(new GridLayout(1, 2, 9, 0));
        panel.setOpaque(false);
        panel.add(metricCard("TOTAL MATCH", totalMatchesLabel));
        panel.add(metricCard("WIN RATE", winRateLabel));
        return panel;
    }

    private JPanel buildDetailPanel() {
        JPanel panel = new JPanel(new GridLayout(2, 1, 0, 8));
        panel.setBackground(UiTheme.NIGHT_CARD);
        panel.setBorder(new LineBorder(UiTheme.BORDER, 1, true));
        panel.add(detailRow("Faksi dengan kemenangan terbanyak", factionWinsLabel));
        panel.add(detailRow("Role paling sering dimainkan", mostPlayedRoleLabel));
        return panel;
    }

    private JPanel buildHistoryPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UiTheme.NIGHT_CARD);
        panel.setBorder(new LineBorder(UiTheme.BORDER, 1, true));
        historyModel.addElement("Memuat riwayat pertandingan...");

        JList<String> list = new JList<>(historyModel);
        list.setBackground(UiTheme.NIGHT_CARD);
        list.setForeground(UiTheme.TEXT);
        list.setFont(UiTheme.monoFont(Font.PLAIN, 11));
        list.setBorder(new EmptyBorder(6, 10, 6, 10));
        list.setVisibleRowCount(4);

        JScrollPane scroll = new JScrollPane(list);
        scroll.setBorder(null);
        scroll.setPreferredSize(new Dimension(520, 100));
        scroll.getViewport().setBackground(UiTheme.NIGHT_CARD);
        UiTheme.applyThinScrollBar(scroll, new Color(96, 86, 98), UiTheme.NIGHT_CARD);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private void requestMatchHistory() {
        controller.requestMatchHistory(targetPlayerId, 10, new ClientController.MatchHistoryCallback() {
            @Override
            public void onSuccess(ArrayList<MatchHistoryEntry> entries) {
                SwingUtilities.invokeLater(() -> {
                    historyModel.clear();
                    if (entries == null || entries.isEmpty()) {
                        historyModel.addElement("Belum ada riwayat pertandingan tercatat.");
                        return;
                    }
                    for (MatchHistoryEntry entry : entries) {
                        String role = entry.getPlayerRole() == null
                            ? "-"
                            : RoleRegistry.getDisplayName(entry.getPlayerRole().name());
                        String time = entry.getFinishedAt() == null
                            ? "-"
                            : HISTORY_TIME_FORMAT.format(entry.getFinishedAt());
                        historyModel.addElement(String.format(
                            "#%d | %-4s | %-11s | %d ronde | %ds | %s",
                            entry.getMatchId(),
                            entry.getIndividualResult(),
                            role,
                            entry.getTotalRounds(),
                            entry.getDurationSeconds(),
                            time
                        ));
                    }
                });
            }

            @Override
            public void onFailure(String message) {
                SwingUtilities.invokeLater(() -> {
                    historyModel.clear();
                    historyModel.addElement(message == null ? "Riwayat tidak tersedia." : message);
                });
            }
        });
    }

    private JPanel buildAvatarPicker() {
        avatarPickerPanel.setOpaque(false);
        ButtonGroup group = new ButtonGroup();

        for (int index = 1; index <= 12; index++) {
            final int avatarIndex = index;
            JToggleButton button = new JToggleButton();
            button.setUI(new BasicToggleButtonUI());
            ImageIcon icon = UiTheme.loadVillagerAvatarByIndex(index, 54);
            button.setIcon(icon);
            button.setToolTipText("Avatar " + index);
            button.setOpaque(true);
            button.setFocusPainted(false);
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.setPreferredSize(new Dimension(70, 66));
            applyAvatarButtonStyle(button, false);
            button.addActionListener(e -> {
                selectedAvatarIndex = avatarIndex;
                updateAvatarPreview(avatarIndex);
                updateAvatarSelectionStyles();
                saveAvatarButton.setEnabled(
                    currentProfile != null
                        && avatarIndex != currentProfile.getAvatarIndex()
                        && !savingAvatar
                );
            });
            group.add(button);
            avatarButtons.add(button);
            avatarPickerPanel.add(button);
        }

        return avatarPickerPanel;
    }

    private void requestProfile() {
        profileStatusLabel.setText("Mengambil data profil dari server...");
        controller.requestPlayerProfile(targetPlayerId, new ClientController.ProfileCallback() {
            @Override
            public void onSuccess(PlayerProfile profile) {
                displayProfile(profile);
            }

            @Override
            public void onFailure(String message) {
                profileStatusLabel.setText(message == null ? "Profil tidak dapat dimuat." : message);
                displayNameLabel.setText("Profil belum tersedia");
            }
        });
    }

    private void displayProfile(PlayerProfile profile) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> displayProfile(profile));
            return;
        }
        if (profile == null) {
            profileStatusLabel.setText("Data profil tidak ditemukan.");
            return;
        }

        currentProfile = profile;
        selectedAvatarIndex = profile.getAvatarIndex();

        displayNameLabel.setText(profile.getDisplayName());
        usernameLabel.setText("@" + profile.getUsername());
        accountStatusLabel.setText("STATUS AKUN: " + profile.getStatus().name());

        winsLabel.setText(String.valueOf(profile.getWins()));
        drawsLabel.setText(String.valueOf(profile.getDraws()));
        lossesLabel.setText(String.valueOf(profile.getLosses()));
        totalMatchesLabel.setText(String.valueOf(profile.getTotalMatches()));
        winRateLabel.setText(String.format("%.1f%%", profile.getWinRate()));
        factionWinsLabel.setText(profile.getMostSuccessfulFaction()
            + "  (Hero " + profile.getHeroWins()
            + " · Villain " + profile.getVillainWins() + ")");

        String roleName = profile.getMostPlayedRole().isEmpty()
            ? "Belum ada role tercatat"
            : displayRole(profile.getMostPlayedRole())
                + " · " + profile.getMostPlayedRoleCount() + " kali";
        mostPlayedRoleLabel.setText(roleName);

        updateAvatarPreview(profile.getAvatarIndex());
        selectAvatarButton(profile.getAvatarIndex());

        profileStatusLabel.setText(profile.getTotalMatches() == 0
            ? "Belum ada pertandingan yang tercatat."
            : "Statistik diperbarui dari riwayat pertandingan.");
    }

    private void selectAvatarButton(int avatarIndex) {
        for (int i = 0; i < avatarButtons.size(); i++) {
            avatarButtons.get(i).setSelected(i + 1 == avatarIndex);
        }
        updateAvatarSelectionStyles();
    }

    private void updateAvatarSelectionStyles() {
        for (JToggleButton button : avatarButtons) {
            applyAvatarButtonStyle(button, button.isSelected());
        }
    }

    private void applyAvatarButtonStyle(JToggleButton button, boolean selected) {
        button.setBackground(selected ? UiTheme.GAME_CRIMSON_CARD : UiTheme.GAME_CARD_NIGHT);
        button.setBorder(new LineBorder(
            selected ? UiTheme.GAME_BRONZE_BRIGHT : UiTheme.GAME_BORDER_ASH,
            selected ? 2 : 1,
            true
        ));
    }

    private void updateAvatarPreview(int avatarIndex) {
        ImageIcon icon = UiTheme.loadVillagerAvatarByIndex(avatarIndex, 82);
        avatarLabel.setIcon(icon);
        avatarLabel.setText(icon == null ? "AV" : "");
    }

    private void saveSelectedAvatar() {
        if (!avatarEditable || currentProfile == null || savingAvatar) {
            return;
        }
        if (selectedAvatarIndex == currentProfile.getAvatarIndex()) {
            saveAvatarButton.setEnabled(false);
            return;
        }

        savingAvatar = true;
        saveAvatarButton.setEnabled(false);
        profileStatusLabel.setText("Menyimpan avatar...");

        controller.updateAvatarIndex(selectedAvatarIndex, new ClientController.AvatarUpdateCallback() {
            @Override
            public void onComplete(boolean success, int avatarIndex, String message) {
                savingAvatar = false;
                profileStatusLabel.setText(message == null ? "" : message);
                if (success) {
                    if (onAvatarChanged != null) {
                        onAvatarChanged.accept(avatarIndex);
                    }
                    requestProfile();
                } else {
                    saveAvatarButton.setEnabled(true);
                }
            }
        });
    }

    private JPanel statCard(String title, JLabel value, Color color) {
        JPanel panel = new JPanel(new BorderLayout(0, 5));
        panel.setBackground(UiTheme.NIGHT_CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(UiTheme.BORDER, 1, true),
            new EmptyBorder(10, 8, 10, 8)
        ));
        JLabel heading = new JLabel(title, SwingConstants.CENTER);
        heading.setForeground(UiTheme.MUTED);
        heading.setFont(UiTheme.uiFont(Font.BOLD, 10));
        value.setHorizontalAlignment(SwingConstants.CENTER);
        value.setForeground(color);
        value.setFont(UiTheme.displayFont(Font.BOLD, 26));
        panel.add(heading, BorderLayout.NORTH);
        panel.add(value, BorderLayout.CENTER);
        return panel;
    }

    private JPanel metricCard(String title, JLabel value) {
        JPanel panel = new JPanel(new BorderLayout(0, 5));
        panel.setBackground(UiTheme.NIGHT_CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(UiTheme.BORDER, 1, true),
            new EmptyBorder(9, 12, 9, 12)
        ));
        JLabel heading = new JLabel(title);
        heading.setForeground(UiTheme.MUTED);
        heading.setFont(UiTheme.uiFont(Font.BOLD, 10));
        value.setForeground(UiTheme.TEXT);
        value.setFont(UiTheme.displayFont(Font.BOLD, 20));
        panel.add(heading, BorderLayout.NORTH);
        panel.add(value, BorderLayout.CENTER);
        return panel;
    }

    private JPanel detailRow(String title, JLabel value) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(8, 11, 8, 11));
        JLabel heading = new JLabel(title);
        heading.setForeground(UiTheme.MUTED);
        heading.setFont(UiTheme.uiFont(Font.PLAIN, 12));
        value.setForeground(UiTheme.TEXT);
        value.setFont(UiTheme.uiFont(Font.BOLD, 12));
        row.add(heading, BorderLayout.WEST);
        row.add(value, BorderLayout.EAST);
        return row;
    }

    private JLabel sectionTitle(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(UiTheme.GOLD);
        label.setFont(UiTheme.displayFont(Font.BOLD, 11));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private String displayRole(String role) {
        if (role == null || role.isEmpty()) {
            return "-";
        }
        return RoleRegistry.getDisplayName(role);
    }
}
