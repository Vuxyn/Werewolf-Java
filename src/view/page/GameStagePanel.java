package view.page;

import controller.ClientController;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import model.enums.ActionType;
import model.enums.GamePhase;
import view.CircleAvatar;
import view.PlayerViewData;
import view.RoundedButton;
import view.RoundedPanel;
import view.UiTheme;
import view.dialog.ConfirmActionDialog;


class GameStagePanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private final ClientController controller;

    private final JLabel roleChipLabel;
    private final JLabel instructionLabel;

    private final ScrollableGridPanel playerGrid;
    private final JScrollPane gridScroll;
    private final RoundedButton primaryActionButton;

    private final JLabel timerLabel;
    private final JProgressBar timerBar;
    private final JLabel infoLabel;
    private final RoundedPanel infoBox;
    private final RoundedPanel roleStrip;

    private final Map<Integer, Integer> voterToTarget = new LinkedHashMap<>();
    private final Set<Integer> lockedVoters = new HashSet<>();
    private final Map<Integer, List<Integer>> votersByTarget = new HashMap<>();
    private final Map<Integer, Integer> seatByPlayerId = new HashMap<>();
    private ArrayList<PlayerViewData> latestPlayers = new ArrayList<>();

    private int selectedTargetId = -1;
    private int committedTargetId = -1;
    private boolean actionLockedLocally;
    private int totalDurationSeconds;
    private int remainingSeconds;
    private boolean timerUrgent;

    private Timer toastTimer;
    private Color toastBorderOverride;
    private String baseInfoText = "Menunggu dimulainya pertandingan...";

    private Color surfaceColor = UiTheme.GAME_SURFACE_NIGHT;
    private Color cardBgColor = UiTheme.GAME_CARD_NIGHT;
    private Color borderColor = UiTheme.GAME_BORDER_ASH;
    private Color accentColor = UiTheme.GAME_CRIMSON_BRIGHT;
    private Color accentBase = UiTheme.GAME_CRIMSON;
    private Color accentDeep = UiTheme.GAME_CRIMSON_DEEP;
    private Color selectedCardBg = UiTheme.GAME_CRIMSON_CARD;

    GameStagePanel(ClientController controller) {
        this.controller = controller;

        setOpaque(false);
        setLayout(new BorderLayout(0, 10));

        roleStrip = new RoundedPanel(new BorderLayout(12, 0), surfaceColor, borderColor, 12, 1f);
        roleStrip.setBorder(new EmptyBorder(7, 12, 7, 10));

        roleChipLabel = new JLabel("Peran: -");
        roleChipLabel.setForeground(UiTheme.GAME_TEXT_BONE);
        roleChipLabel.setFont(UiTheme.displayFont(Font.BOLD, 13));
        roleChipLabel.setIconTextGap(8);
        roleChipLabel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 0, 1, UiTheme.GAME_BORDER_ASH),
            new EmptyBorder(0, 0, 0, 12)
        ));

        instructionLabel = new JLabel("Menunggu pembagian peran...");
        instructionLabel.setForeground(UiTheme.GAME_TEXT_FOG);
        instructionLabel.setFont(UiTheme.uiFont(Font.PLAIN, 12));
        instructionLabel.setMinimumSize(new Dimension(60, 20));

        JPanel stripLeft = new JPanel(new BorderLayout(12, 0));
        stripLeft.setOpaque(false);
        stripLeft.add(roleChipLabel, BorderLayout.WEST);
        stripLeft.add(instructionLabel, BorderLayout.CENTER);

        roleStrip.add(stripLeft, BorderLayout.CENTER);

        // 2. Player card grid (3 columns x N rows, fits 12 cleanly)
        playerGrid = new ScrollableGridPanel();
        playerGrid.setOpaque(false);
        playerGrid.setBorder(new EmptyBorder(2, 2, 2, 6));

        JPanel gridHolder = new JPanel(new BorderLayout());
        gridHolder.setOpaque(false);
        gridHolder.add(playerGrid, BorderLayout.NORTH);

        gridScroll = new JScrollPane(gridHolder);
        gridScroll.setOpaque(false);
        gridScroll.getViewport().setOpaque(false);
        gridScroll.setBorder(null);
        gridScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        gridScroll.getVerticalScrollBar().setUnitIncrement(18);
        UiTheme.applyThinScrollBar(gridScroll, new Color(102, 90, 100, 185), new Color(0, 0, 0, 0));

        primaryActionButton = new RoundedButton("Vote / Pilih Player");
        primaryActionButton.setFont(UiTheme.displayFont(Font.BOLD, 14));
        primaryActionButton.setIconTextGap(9);
        primaryActionButton.setPreferredSize(new Dimension(380, 40));
        primaryActionButton.setColors(accentBase, accentColor, accentDeep, UiTheme.withAlpha(accentColor, 165), UiTheme.withAlpha(accentColor, 225));
        primaryActionButton.addActionListener(e -> handlePrimaryAction());

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        actionRow.setOpaque(false);
        actionRow.add(primaryActionButton);

        JPanel timerBlock = new JPanel();
        timerBlock.setOpaque(false);
        timerBlock.setLayout(new BoxLayout(timerBlock, BoxLayout.Y_AXIS));

        timerLabel = new JLabel("00:00:00");
        timerLabel.setIcon(UiTheme.loadIcon("timer.png", 24));
        timerLabel.setIconTextGap(8);
        timerLabel.setForeground(UiTheme.GAME_TEXT_BONE);
        timerLabel.setFont(UiTheme.monoFont(Font.BOLD, 25));

        timerBar = new JProgressBar(0, 1000);
        timerBar.setValue(0);
        timerBar.setBorderPainted(false);
        timerBar.setBackground(new Color(42, 37, 44));
        timerBar.setForeground(accentColor);
        timerBar.setPreferredSize(new Dimension(172, 4));
        timerBar.setMaximumSize(new Dimension(210, 4));
        timerBar.setAlignmentX(LEFT_ALIGNMENT);
        timerLabel.setAlignmentX(LEFT_ALIGNMENT);

        timerBlock.add(timerLabel);
        timerBlock.add(Box.createVerticalStrut(4));
        timerBlock.add(timerBar);

        infoBox = new RoundedPanel(new BorderLayout(), surfaceColor, borderColor, 10, 1f);
        infoBox.setBorder(new EmptyBorder(10, 14, 10, 14));

        infoLabel = new JLabel(baseInfoText);
        infoLabel.setForeground(UiTheme.GAME_TEXT_FOG);
        infoLabel.setFont(UiTheme.uiFont(Font.PLAIN, 12));
        infoBox.add(infoLabel, BorderLayout.CENTER);

        JPanel statusRow = new JPanel(new BorderLayout(16, 0));
        statusRow.setOpaque(false);
        statusRow.setBorder(new EmptyBorder(4, 2, 0, 2));
        statusRow.add(timerBlock, BorderLayout.WEST);
        statusRow.add(infoBox, BorderLayout.CENTER);

        JPanel bottomSection = new JPanel(new BorderLayout(0, 8));
        bottomSection.setOpaque(false);
        bottomSection.add(actionRow, BorderLayout.NORTH);
        bottomSection.add(statusRow, BorderLayout.SOUTH);

        add(roleStrip, BorderLayout.NORTH);
        add(gridScroll, BorderLayout.CENTER);
        add(bottomSection, BorderLayout.SOUTH);
    }

    void resetForNewMatch() {
        selectedTargetId = -1;
        committedTargetId = -1;
        actionLockedLocally = false;
        clearVotes();
        totalDurationSeconds = 0;
        remainingSeconds = 0;
        timerUrgent = false;
        stopToastTimer();
        baseInfoText = "Pertandingan dimulai. Perhatikan peranmu.";
        infoLabel.setText(baseInfoText);
        infoLabel.setForeground(UiTheme.GAME_TEXT_FOG);
        toastBorderOverride = null;
        infoBox.setBorderStyle(borderColor, 1f);
        timerLabel.setText("00:00:00");
        timerLabel.setForeground(UiTheme.GAME_TEXT_BONE);
        timerBar.setValue(0);
        updateRoleDisplay();
        rebuildGrid();
        updatePrimaryActionButton();
    }

    void onPhaseChanged(GamePhase phase, int durationSeconds) {
        selectedTargetId = -1;
        committedTargetId = -1;
        actionLockedLocally = false;
        clearVotes();
        totalDurationSeconds = Math.max(0, durationSeconds);
        remainingSeconds = totalDurationSeconds;
        applyPhaseTheme(phase);
        baseInfoText = defaultInfoForPhase(phase);
        if (toastTimer == null || !toastTimer.isRunning()) {
            infoLabel.setText(baseInfoText);
            infoLabel.setForeground(UiTheme.GAME_TEXT_FOG);
            toastBorderOverride = null;
            infoBox.setBorderStyle(borderColor, 1f);
        }
        updateTimerText(remainingSeconds);
        updateRoleDisplay();
        rebuildGrid();
        updatePrimaryActionButton();
    }

    private void applyPhaseTheme(GamePhase phase) {
        if (phase == GamePhase.DAWN) {
            surfaceColor = UiTheme.GAME_SURFACE_DAWN;
            cardBgColor = UiTheme.GAME_CARD_DAY;
            borderColor = UiTheme.GAME_BORDER_DAY;
            accentBase = UiTheme.GAME_BRONZE;
            accentColor = UiTheme.GAME_BRONZE_BRIGHT;
            accentDeep = UiTheme.GAME_BRONZE_DEEP;
            selectedCardBg = new Color(58, 37, 29);
        } else if (phase == GamePhase.DAY_DISCUSSION) {
            surfaceColor = UiTheme.GAME_SURFACE_DAY;
            cardBgColor = UiTheme.GAME_CARD_DAY;
            borderColor = UiTheme.GAME_BORDER_DAY;
            accentBase = UiTheme.GAME_BRONZE;
            accentColor = UiTheme.GAME_BRONZE_BRIGHT;
            accentDeep = UiTheme.GAME_BRONZE_DEEP;
            selectedCardBg = new Color(58, 40, 30);
        } else if (phase == GamePhase.DAY_VOTING) {
            surfaceColor = UiTheme.GAME_SURFACE_DAY;
            cardBgColor = UiTheme.GAME_CARD_DAY;
            borderColor = UiTheme.GAME_BORDER_DAY;
            accentBase = UiTheme.GAME_CRIMSON;
            accentColor = UiTheme.GAME_CRIMSON_BRIGHT;
            accentDeep = UiTheme.GAME_CRIMSON_DEEP;
            selectedCardBg = new Color(64, 29, 26);
        } else {
            surfaceColor = UiTheme.GAME_SURFACE_NIGHT;
            cardBgColor = UiTheme.GAME_CARD_NIGHT;
            borderColor = UiTheme.GAME_BORDER_ASH;
            accentBase = UiTheme.GAME_CRIMSON;
            accentColor = UiTheme.GAME_CRIMSON_BRIGHT;
            accentDeep = UiTheme.GAME_CRIMSON_DEEP;
            selectedCardBg = UiTheme.GAME_CRIMSON_CARD;
        }
        roleStrip.setStyle(surfaceColor, borderColor, 1f);
        infoBox.setStyle(surfaceColor, toastBorderOverride != null ? toastBorderOverride : borderColor, toastBorderOverride != null ? 1.5f : 1f);
        primaryActionButton.setColors(accentBase, accentColor, accentDeep, UiTheme.withAlpha(accentColor, 165), UiTheme.withAlpha(accentColor, 225));
        timerBar.setForeground(timerUrgent ? UiTheme.GAME_CRIMSON_BRIGHT : accentColor);
    }

    private String defaultInfoForPhase(GamePhase phase) {
        if (phase == null) {
            return "Menunggu dimulainya pertandingan...";
        }
        switch (phase) {
            case NIGHT:
                return "Informasi Selanjutnya: Setelah malam berakhir, korban akan diumumkan saat fajar.";
            case DAWN:
                return "Informasi Selanjutnya: Host sedang menyelesaikan hasil malam sebelum sidang desa dimulai.";
            case DAY_DISCUSSION:
                return "Informasi Selanjutnya: Setelah diskusi selesai, desa akan memasuki sesi voting.";
            case DAY_VOTING:
                return "Informasi Selanjutnya: Pilih tersangka, lalu tekan tombol untuk memilih dan mengunci suara.";
            case FINISHED:
                return "Pertandingan telah berakhir. Tekan Kembali ke Lobby untuk bermain lagi.";
            default:
                return "Menunggu Host memulai pertandingan...";
        }
    }

    void updateRoleDisplay() {
        String role = controller.getLocalRole();
        String faction = controller.getLocalFaction();
        boolean alive = controller.isLocalAlive();

        if (role == null || role.trim().isEmpty()) {
            roleChipLabel.setText("Peran: Menunggu");
            roleChipLabel.setIcon(UiTheme.loadRoleAvatar("UNKNOWN", 22));
            roleChipLabel.setForeground(UiTheme.GAME_TEXT_FOG);
        } else {
            String display = controller.displayRoleName(role);
            String stateSuffix = alive ? "" : " (Gugur)";
            roleChipLabel.setText(display + stateSuffix);
            roleChipLabel.setIcon(alive ? UiTheme.loadRoleAvatar(role, 22) : UiTheme.loadRoleAvatar("GHOST", 22));
            if (!alive) {
                roleChipLabel.setForeground(UiTheme.GAME_GHOST);
            } else if ("VILLAIN".equalsIgnoreCase(faction)) {
                roleChipLabel.setForeground(UiTheme.GAME_CRIMSON_BRIGHT);
            } else if ("HERO".equalsIgnoreCase(faction)) {
                roleChipLabel.setForeground(UiTheme.GAME_SAGE);
            } else {
                roleChipLabel.setForeground(UiTheme.GAME_TEXT_BONE);
            }
        }

        GamePhase phase = controller.getCurrentPhase();
        if (!alive && phase != GamePhase.LOBBY && phase != GamePhase.FINISHED) {
            instructionLabel.setText("Kamu telah gugur. Gunakan tab Arwah untuk berbincang dengan pemain gugur lain.");
        } else if (phase == GamePhase.NIGHT) {
            instructionLabel.setText(controller.getRoleInstruction());
        } else if (phase == GamePhase.DAY_DISCUSSION) {
            instructionLabel.setText("Diskusikan kejadian malam melalui Room Chat.");
        } else if (phase == GamePhase.DAY_VOTING) {
            if (!controller.canSubmitDayVoteNow() && controller.hasDayVote()) {
                instructionLabel.setText("Suaramu telah terkunci. Menunggu warga lain.");
            } else if (controller.hasDayVote()) {
                instructionLabel.setText("Pilihan sementara tersimpan. Pilih sekali lagi untuk mengunci suara.");
            } else {
                instructionLabel.setText("Pilih satu pemain hidup yang dicurigai, lalu tekan Vote / Pilih Player.");
            }
        } else if (phase == GamePhase.DAWN) {
            instructionLabel.setText("Fajar menyingsing. Menunggu laporan malam...");
        } else if (phase == GamePhase.FINISHED) {
            instructionLabel.setText("Pertandingan selesai.");
        } else {
            instructionLabel.setText("Menunggu pembagian peran...");
        }
    }

    void updateTimerText(int seconds) {
        remainingSeconds = Math.max(0, seconds);
        int hours = remainingSeconds / 3600;
        int minutes = (remainingSeconds % 3600) / 60;
        int secs = remainingSeconds % 60;
        timerLabel.setText(String.format("%02d:%02d:%02d", hours, minutes, secs));
        timerUrgent = remainingSeconds > 0 && remainingSeconds <= 10;
        timerLabel.setForeground(timerUrgent ? UiTheme.GAME_CRIMSON_BRIGHT : UiTheme.GAME_TEXT_BONE);
        int progress = totalDurationSeconds <= 0 ? 0 : Math.min(1000, remainingSeconds * 1000 / totalDurationSeconds);
        timerBar.setValue(progress);
        timerBar.setForeground(timerUrgent ? UiTheme.GAME_CRIMSON_BRIGHT : accentColor);
    }

    void clearSelectedTarget() {
        selectedTargetId = -1;
        rebuildGrid();
        updatePrimaryActionButton();
    }

    void onActionResult(boolean accepted, String message) {
        if (accepted) {
            if (selectedTargetId > 0) {
                committedTargetId = selectedTargetId;
            }
            if (!controller.canSubmitNightActionNow()) {
                actionLockedLocally = true;
            }
            showToast(message != null ? message : "Aksi diterima Host.", UiTheme.GAME_SAGE);
        } else {
            selectedTargetId = -1;
            showToast(message != null ? message : "Aksi ditolak Host.", UiTheme.GAME_CRIMSON_BRIGHT);
        }
        updateRoleDisplay();
        rebuildGrid();
        updatePrimaryActionButton();
    }

    void onVoteResult(boolean accepted, String message) {
        if (accepted) {
            if (selectedTargetId > 0) {
                committedTargetId = selectedTargetId;
            }
            if (!controller.canSubmitDayVoteNow()) {
                actionLockedLocally = true;
            }
            showToast(message != null ? message : "Suara diterima Host.", UiTheme.GAME_SAGE);
        } else {
            if (!controller.hasDayVote()) {
                selectedTargetId = -1;
            }
            showToast(message != null ? message : "Voting ditolak Host.", UiTheme.GAME_CRIMSON_BRIGHT);
        }
        updateRoleDisplay();
        rebuildGrid();
        updatePrimaryActionButton();
    }

    void updateDayVotes(Map<Integer, Integer> latestVoterToTarget, Set<Integer> latestLockedVoters) {
        clearVotes();
        if (latestVoterToTarget != null) {
            for (Map.Entry<Integer, Integer> entry : latestVoterToTarget.entrySet()) {
                Integer voterId = entry.getKey();
                Integer targetId = entry.getValue();
                if (voterId != null && targetId != null && voterId > 0 && targetId > 0) {
                    voterToTarget.put(voterId, targetId);
                    votersByTarget.computeIfAbsent(targetId, k -> new ArrayList<>()).add(voterId);
                }
            }
        }
        if (latestLockedVoters != null) {
            lockedVoters.addAll(latestLockedVoters);
        }
        rebuildGrid();
    }

    private void clearVotes() {
        voterToTarget.clear();
        lockedVoters.clear();
        votersByTarget.clear();
    }

    void refreshTargetCards(ArrayList<PlayerViewData> players) {
        this.latestPlayers = players == null ? new ArrayList<>() : new ArrayList<>(players);
        if (selectedTargetId >= 0) {
            PlayerViewData selected = controller.findPlayerById(selectedTargetId);
            if (selected == null || !selected.isAlive() || !isPlayerSelectable(selected)) {
                selectedTargetId = -1;
            }
        }
        updateRoleDisplay();
        rebuildGrid();
        updatePrimaryActionButton();
    }

    private boolean isPlayerSelectable(PlayerViewData player) {
        if (player == null || !player.isAlive() || !controller.isLocalAlive()) {
            return false;
        }
        GamePhase phase = controller.getCurrentPhase();
        if (phase == GamePhase.NIGHT) {
            return controller.canSubmitNightActionNow() && controller.canTargetAtNight(player);
        }
        if (phase == GamePhase.DAY_VOTING) {
            return controller.canSubmitDayVoteNow() && player.getId() != controller.getPlayerId();
        }
        return false;
    }

    private void rebuildGrid() {
        playerGrid.removeAll();
        seatByPlayerId.clear();
        int seat = 1;
        for (PlayerViewData player : latestPlayers) {
            if (player != null) {
                seatByPlayerId.put(player.getId(), seat++);
            }
        }
        StagePlayerCard.ThemePalette palette = new StagePlayerCard.ThemePalette(
            cardBgColor,
            borderColor,
            accentColor,
            accentBase,
            accentDeep,
            selectedCardBg
        );
        for (PlayerViewData player : latestPlayers) {
            if (player == null) {
                continue;
            }
            playerGrid.add(new StagePlayerCard(
                controller,
                player,
                seatByPlayerId.get(player.getId()),
                isPlayerSelectable(player),
                selectedTargetId,
                committedTargetId,
                actionLockedLocally,
                voterToTarget,
                lockedVoters,
                votersByTarget,
                seatByPlayerId,
                palette,
                clickedId -> {
                    selectedTargetId = (selectedTargetId == clickedId) ? -1 : clickedId;
                    rebuildGrid();
                    updatePrimaryActionButton();
                }
            ));
        }
        playerGrid.revalidate();
        playerGrid.repaint();
    }

    private void updatePrimaryActionButton() {
        GamePhase phase = controller.getCurrentPhase();
        if (phase == GamePhase.FINISHED) {
            primaryActionButton.setText("Kembali ke Lobby");
            primaryActionButton.setIcon(UiTheme.loadIcon("victory_crest.png", 18));
            primaryActionButton.setEnabled(true);
            primaryActionButton.repaint();
            return;
        }
        if (phase == GamePhase.DAY_DISCUSSION) {
            primaryActionButton.setText("Diskusi Sedang Berlangsung");
            primaryActionButton.setIcon(UiTheme.loadIcon("chat_public.png", 18));
            primaryActionButton.setEnabled(false);
            primaryActionButton.repaint();
            return;
        }
        if (!controller.isLocalAlive()) {
            primaryActionButton.setText("Kamu Telah Gugur");
            primaryActionButton.setIcon(UiTheme.loadRoleAvatar("GHOST", 18));
            primaryActionButton.setEnabled(false);
            primaryActionButton.repaint();
            return;
        }

        if (phase == GamePhase.DAY_VOTING) {
            if (!controller.canSubmitDayVoteNow() && controller.hasDayVote()) {
                primaryActionButton.setText("Suara Terkunci");
                primaryActionButton.setIcon(UiTheme.loadIcon("lock.png", 17));
                primaryActionButton.setEnabled(false);
            } else if (selectedTargetId > 0) {
                PlayerViewData target = controller.findPlayerById(selectedTargetId);
                String name = target == null ? ("#" + selectedTargetId) : trimName(target.getName(), 14);
                String prefix = controller.hasDayVote() ? "Kunci Suara - " : "Vote - ";
                primaryActionButton.setText(prefix + name);
                primaryActionButton.setIcon(UiTheme.loadIcon("vote.png", 18));
                primaryActionButton.setEnabled(controller.canSubmitDayVoteNow());
            } else {
                primaryActionButton.setText("Vote / Pilih Player");
                primaryActionButton.setIcon(UiTheme.loadIcon("vote.png", 18));
                primaryActionButton.setEnabled(false);
            }
            primaryActionButton.repaint();
            return;
        }

        if (phase == GamePhase.NIGHT) {
            ActionType action = controller.getLocalNightActionType();
            if (action == ActionType.NONE) {
                primaryActionButton.setText("Tidak ada yang bisa dilakukan, tidur lagi");
                primaryActionButton.setIcon(UiTheme.loadIcon("phase_night.png", 17));
                primaryActionButton.setEnabled(false);
            } else if (actionLockedLocally || (!controller.canSubmitNightActionNow() && committedTargetId > 0)) {
                primaryActionButton.setText("Aksi Malam Terkunci");
                primaryActionButton.setIcon(UiTheme.loadIcon("lock.png", 17));
                primaryActionButton.setEnabled(false);
            } else {
                String verb = actionVerb(action);
                if (selectedTargetId > 0) {
                    PlayerViewData target = controller.findPlayerById(selectedTargetId);
                    String name = target == null ? ("#" + selectedTargetId) : trimName(target.getName(), 14);
                    primaryActionButton.setText(verb + " - " + name);
                } else {
                    primaryActionButton.setText(verb + " / Pilih Player");
                }
                primaryActionButton.setIcon(UiTheme.loadRoleAvatar(controller.getLocalRole(), 18));
                primaryActionButton.setEnabled(selectedTargetId > 0 && controller.canSubmitNightActionNow());
            }
            primaryActionButton.repaint();
            return;
        }

        primaryActionButton.setText("Menunggu Fase...");
        primaryActionButton.setIcon(UiTheme.loadIcon("phase_day.png", 17));
        primaryActionButton.setEnabled(false);
        primaryActionButton.repaint();
    }

    private String actionVerb(ActionType action) {
        switch (action) {
            case KILL: return "Pilih Korban";
            case INSPECT: return "Periksa";
            case PROTECT: return "Lindungi";
            case MARK: return "Tandai";
            case FRAME: return "Fitnah";
            default: return "Pilih Player";
        }
    }

    private void handlePrimaryAction() {
        GamePhase phase = controller.getCurrentPhase();
        if (phase == GamePhase.FINISHED) {
            controller.returnToLobby();
            return;
        }
        if (phase == GamePhase.NIGHT) {
            submitNightAction();
        } else if (phase == GamePhase.DAY_VOTING) {
            submitDayVote();
        }
    }

    private void submitNightAction() {
        if (selectedTargetId < 0 || !controller.canSubmitNightActionNow()) {
            return;
        }
        if (controller.needsNightActionConfirmation()) {
            PlayerViewData target = controller.findPlayerById(selectedTargetId);
            String name = target == null ? ("Pemain #" + selectedTargetId) : target.getName();
            boolean ok = ConfirmActionDialog.show(
                this,
                "Segel Perlindungan",
                "Melindungi " + name + " akan langsung terkunci dan tidak dapat diubah malam ini. Lanjutkan?"
            );
            if (!ok) {
                return;
            }
        }
        if (controller.submitNightAction(selectedTargetId)) {
            updatePrimaryActionButton();
            showToast("Aksi dikirim ke Host. Menunggu validasi...", accentColor);
        }
    }

    private void submitDayVote() {
        if (selectedTargetId < 0 || !controller.canSubmitDayVoteNow()) {
            return;
        }
        if (controller.submitDayVote(selectedTargetId)) {
            updatePrimaryActionButton();
            showToast("Mengirim suara ke Host...", accentColor);
        }
    }

    void showToast(String message) {
        showToast(message, accentColor);
    }

    void showToast(String message, Color highlightBorder) {
        String text = (message == null || message.trim().isEmpty()) ? baseInfoText : message.trim();
        infoLabel.setText(text);
        infoLabel.setForeground(UiTheme.GAME_TEXT_BONE);
        toastBorderOverride = highlightBorder;
        infoBox.setBorderStyle(highlightBorder != null ? highlightBorder : borderColor, highlightBorder != null ? 1.5f : 1f);

        if (toastTimer != null) {
            toastTimer.stop();
        }
        toastTimer = new Timer(3600, e -> {
            infoLabel.setText(baseInfoText);
            infoLabel.setForeground(UiTheme.GAME_TEXT_FOG);
            toastBorderOverride = null;
            infoBox.setBorderStyle(borderColor, 1f);
            toastTimer.stop();
        });
        toastTimer.setRepeats(false);
        toastTimer.start();
    }

    void stopToastTimer() {
        if (toastTimer != null) {
            toastTimer.stop();
        }
    }

    private static String trimName(String name, int maxLen) {
        if (name == null) {
            return "Pemain";
        }
        String trimmed = name.trim();
        if (trimmed.length() <= maxLen) {
            return trimmed;
        }
        return trimmed.substring(0, Math.max(1, maxLen - 2)) + "..";
    }

    private static final class ScrollableGridPanel extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        private ScrollableGridPanel() {
            super(new GridLayout(0, 3, 10, 10));
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(60, visibleRect.height - 24);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
