package view.page;

import controller.ClientController;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Image;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import model.enums.GamePhase;
import view.CircleAvatar;
import view.PlayerViewData;
import view.RoundedPanel;
import view.UiTheme;

final class StagePlayerCard extends RoundedPanel {
    private static final long serialVersionUID = 1L;

    static final class ThemePalette {
        final Color cardBgColor;
        final Color borderColor;
        final Color accentColor;
        final Color accentBase;
        final Color accentDeep;
        final Color selectedCardBg;

        ThemePalette(
                Color cardBgColor,
                Color borderColor,
                Color accentColor,
                Color accentBase,
                Color accentDeep,
                Color selectedCardBg
        ) {
            this.cardBgColor = cardBgColor;
            this.borderColor = borderColor;
            this.accentColor = accentColor;
            this.accentBase = accentBase;
            this.accentDeep = accentDeep;
            this.selectedCardBg = selectedCardBg;
        }
    }

    private final ClientController controller;
    private final PlayerViewData player;
    private final ThemePalette palette;
    private final Map<Integer, Integer> seatByPlayerId;
    private final Set<Integer> lockedVoters;
    private final boolean selectable;
    private final boolean isSelf;
    private final boolean isSelected;
    private final boolean isCommitted;
    private final boolean isLocked;
    private boolean hovered;

    StagePlayerCard(
            ClientController controller,
            PlayerViewData player,
            int seatNumber,
            boolean selectable,
            int selectedTargetId,
            int committedTargetId,
            boolean actionLockedLocally,
            Map<Integer, Integer> voterToTarget,
            Set<Integer> lockedVoters,
            Map<Integer, List<Integer>> votersByTarget,
            Map<Integer, Integer> seatByPlayerId,
            ThemePalette palette,
            IntConsumer onSelectPlayer
    ) {
        super(new BorderLayout(0, 2), palette.cardBgColor, palette.borderColor, 12, 1.1f);
        this.controller = controller;
        this.player = player;
        this.palette = palette;
        this.seatByPlayerId = seatByPlayerId;
        this.lockedVoters = lockedVoters;
        boolean votingPhase = controller.getCurrentPhase() == GamePhase.DAY_VOTING;
        this.selectable = selectable;
        this.isSelf = player.getId() == controller.getPlayerId();
        this.isSelected = player.getId() == selectedTargetId;
        this.isCommitted = player.getId() == committedTargetId;
        this.isLocked = isCommitted && actionLockedLocally;

        List<Integer> rawVoters = votersByTarget.get(player.getId());
        List<Integer> incomingVoterIds = rawVoters == null ? new ArrayList<>() : new ArrayList<>(rawVoters);
        int votedTargetId = voterToTarget.getOrDefault(player.getId(), -1);
        boolean voterVoteLocked = lockedVoters.contains(player.getId());
        boolean alive = player.isAlive();
        boolean revealRole = !alive || isSelf;
        boolean showVotedPill = votingPhase && alive && votedTargetId > 0;

        setBorder(new EmptyBorder(6, 8, 7, 8));
        setPreferredSize(new Dimension(170, 114));
        setMinimumSize(new Dimension(130, 102));
        applyCardColors();

        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);

        JLabel seatLabel = new JLabel("#" + seatNumber);
        seatLabel.setFont(UiTheme.monoFont(Font.BOLD, 11));
        seatLabel.setForeground(alive ? UiTheme.GAME_TEXT_FOG : UiTheme.GAME_TEXT_DIM);
        if (player.isHost()) {
            seatLabel.setIcon(UiTheme.loadIcon("host_crown.png", 13));
            seatLabel.setHorizontalTextPosition(SwingConstants.LEFT);
            seatLabel.setIconTextGap(4);
        }
        topRow.add(seatLabel, BorderLayout.WEST);

        Component badge = buildStatusBadge(incomingVoterIds.size(), alive);
        if (badge != null) {
            JPanel badgeHolder = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 2));
            badgeHolder.setOpaque(false);
            badgeHolder.add(badge);
            topRow.add(badgeHolder, BorderLayout.EAST);
        }

        JPanel centerBox = new JPanel();
        centerBox.setOpaque(false);
        centerBox.setLayout(new BoxLayout(centerBox, BoxLayout.Y_AXIS));

        ImageIcon avatarIcon = UiTheme.loadPlayerAvatar(player, revealRole, 48);
        Image avatarImage = avatarIcon == null ? null : avatarIcon.getImage();
        Color ringColor = !alive
            ? UiTheme.GAME_BORDER_DEAD
            : (isSelected || isLocked ? palette.accentColor : (isSelf ? UiTheme.GAME_SILVER : new Color(96, 86, 98)));
        int avatarSize = showVotedPill ? 40 : 48;
        CircleAvatar avatar = new CircleAvatar(avatarImage, avatarSize, ringColor, isSelected || isLocked ? 2.0f : 1.3f);
        avatar.setImageAlpha(alive ? 1.0f : 0.36f);
        avatar.setAlignmentX(Component.CENTER_ALIGNMENT);

        centerBox.add(Box.createVerticalGlue());
        centerBox.add(avatar);
        if (showVotedPill) {
            centerBox.add(Box.createVerticalStrut(3));
            Component votePill = buildVotedPill(votedTargetId, voterVoteLocked);
            if (votePill instanceof javax.swing.JComponent) {
                ((javax.swing.JComponent) votePill).setAlignmentX(Component.CENTER_ALIGNMENT);
            }
            centerBox.add(votePill);
        }
        centerBox.add(Box.createVerticalGlue());

        String labelText = trimName(player.getName(), 16);
        if (isSelf) {
            labelText = labelText + " (Kamu)";
        } else if (!alive) {
            labelText = trimName(player.getName(), 10) + " - " + trimName(controller.displayRoleName(player.getRole()), 8);
        }
        RoundedPanel namePlate = new RoundedPanel(
            new BorderLayout(),
            new Color(12, 10, 13, alive ? 195 : 140),
            alive ? UiTheme.withAlpha(palette.borderColor, 145) : UiTheme.GAME_BORDER_DEAD,
            7,
            1f
        );
        namePlate.setBorder(new EmptyBorder(3, 6, 3, 6));
        namePlate.setPreferredSize(new Dimension(100, 24));
        JLabel nameLabel = new JLabel(labelText, SwingConstants.CENTER);
        nameLabel.setFont(UiTheme.uiFont(Font.BOLD, 11));
        nameLabel.setForeground(alive ? UiTheme.GAME_TEXT_BONE : UiTheme.GAME_TEXT_DIM);
        namePlate.add(nameLabel, BorderLayout.CENTER);

        add(topRow, BorderLayout.NORTH);
        add(centerBox, BorderLayout.CENTER);
        add(namePlate, BorderLayout.SOUTH);

        setToolTipText(buildTooltip(seatNumber, revealRole, votingPhase, votedTargetId, voterVoteLocked, incomingVoterIds));
        if (selectable) {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (selectable) {
                    hovered = true;
                    applyCardColors();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hovered) {
                    hovered = false;
                    applyCardColors();
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (!selectable) {
                    return;
                }
                if (onSelectPlayer != null) {
                    onSelectPlayer.accept(player.getId());
                }
            }
        });
    }

    private void applyCardColors() {
        if (!player.isAlive()) {
            setStyle(UiTheme.withAlpha(UiTheme.GAME_CARD_DEAD, 210), UiTheme.GAME_BORDER_DEAD, 1.1f);
        } else if (isSelected || isLocked) {
            setStyle(UiTheme.withAlpha(palette.selectedCardBg, 238), palette.accentColor, 2.0f);
        } else if (isCommitted) {
            setStyle(UiTheme.withAlpha(palette.selectedCardBg, 210), UiTheme.withAlpha(palette.accentColor, 170), 1.5f);
        } else if (hovered && selectable) {
            setStyle(UiTheme.withAlpha(UiTheme.GAME_CARD_HOVER, 232), UiTheme.withAlpha(palette.accentColor, 165), 1.5f);
        } else if (isSelf) {
            setStyle(UiTheme.withAlpha(palette.cardBgColor, 228), UiTheme.withAlpha(UiTheme.GAME_SILVER, 120), 1.3f);
        } else {
            setStyle(UiTheme.withAlpha(palette.cardBgColor, 216), palette.borderColor, 1.1f);
        }
    }

    private Component buildStatusBadge(int votes, boolean alive) {
        if (votes > 0) {
            RoundedPanel badge = new RoundedPanel(new BorderLayout(), palette.accentBase, UiTheme.GAME_TEXT_BONE, 20, 1.2f);
            badge.setPreferredSize(new Dimension(21, 21));
            JLabel label = new JLabel(String.valueOf(votes), SwingConstants.CENTER);
            label.setFont(UiTheme.uiFont(Font.BOLD, 11));
            label.setForeground(UiTheme.GAME_TEXT_BONE);
            badge.add(label, BorderLayout.CENTER);
            return badge;
        }
        if (isLocked) {
            ImageIcon lockIcon = UiTheme.loadIcon("lock.png", 13);
            if (lockIcon != null) {
                RoundedPanel badge = new RoundedPanel(new BorderLayout(), palette.accentDeep, palette.accentColor, 20, 1f);
                badge.setPreferredSize(new Dimension(20, 20));
                badge.add(new JLabel(lockIcon, SwingConstants.CENTER), BorderLayout.CENTER);
                return badge;
            }
        }
        if (isSelected || isCommitted) {
            return createTagPill(
                isCommitted && !isSelected ? "PILIHAN" : "DIPILIH",
                palette.accentDeep,
                palette.accentColor,
                UiTheme.GAME_TEXT_BONE
            );
        }
        if (!alive) {
            return createTagPill("GUGUR", UiTheme.GAME_GHOST_DEEP, null, UiTheme.GAME_GHOST);
        }
        if (!player.isConnected()) {
            RoundedPanel dot = new RoundedPanel(UiTheme.GAME_CRIMSON_BRIGHT, null, 8);
            dot.setPreferredSize(new Dimension(8, 8));
            return dot;
        }
        return null;
    }

    private RoundedPanel buildVotedPill(int votedTargetId, boolean locked) {
        PlayerViewData votedTarget = controller.findPlayerById(votedTargetId);
        Integer tSeat = seatByPlayerId.get(votedTargetId);
        String tName = trimName(votedTarget != null ? votedTarget.getName() : "Pemain", 10);
        String voteText = (locked ? "KUNCI " : "VOTE ") + (tSeat != null ? "#" + tSeat + " " : "") + tName;
        Color fill = locked ? new Color(118, 30, 32) : new Color(92, 58, 32);
        Color border = locked ? new Color(235, 96, 98) : new Color(224, 162, 104);
        RoundedPanel pill = createTagPill(voteText, fill, border, new Color(252, 246, 236));
        pill.setMaximumSize(new Dimension(150, 19));
        return pill;
    }

    private static RoundedPanel createTagPill(String text, Color fill, Color border, Color fg) {
        RoundedPanel pill = new RoundedPanel(new BorderLayout(), fill, border, 8, border == null ? 0f : 1f);
        pill.setBorder(new EmptyBorder(1, 5, 1, 5));
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(UiTheme.uiFont(Font.BOLD, 9));
        label.setForeground(fg);
        pill.add(label, BorderLayout.CENTER);
        return pill;
    }

    private String buildTooltip(
            int seatNumber,
            boolean revealRole,
            boolean votingPhase,
            int votedTargetId,
            boolean voterVoteLocked,
            List<Integer> incomingVoterIds
    ) {
        String roleHint = revealRole ? controller.displayRoleName(player.getRole()) : "Peran Tersembunyi";
        StringBuilder tip = new StringBuilder("#" + seatNumber + " " + player.getName()
            + " - " + (player.isAlive() ? "Hidup" : "Gugur") + " (" + roleHint + ")");
        if (votingPhase && votedTargetId > 0) {
            PlayerViewData t = controller.findPlayerById(votedTargetId);
            Integer tSeat = seatByPlayerId.get(votedTargetId);
            String tLabel = (tSeat != null ? "#" + tSeat + " " : "") + (t != null ? t.getName() : "Pemain");
            tip.append(voterVoteLocked ? " | Mengunci vote: " : " | Memilih: ").append(tLabel);
        }
        if (votingPhase && !incomingVoterIds.isEmpty()) {
            tip.append(" | Divote oleh: ");
            for (int i = 0; i < incomingVoterIds.size(); i++) {
                if (i > 0) {
                    tip.append(", ");
                }
                int vId = incomingVoterIds.get(i);
                PlayerViewData v = controller.findPlayerById(vId);
                Integer vSeat = seatByPlayerId.get(vId);
                tip.append(vSeat != null ? "#" + vSeat + " " : "").append(v != null ? v.getName() : "Pemain");
                if (lockedVoters.contains(vId)) {
                    tip.append(" [kunci]");
                }
            }
        }
        return tip.toString();
    }

    static String trimName(String name, int maxLen) {
        if (name == null) {
            return "Pemain";
        }
        String trimmed = name.trim();
        if (trimmed.length() <= maxLen) {
            return trimmed;
        }
        return trimmed.substring(0, Math.max(1, maxLen - 2)) + "..";
    }
}
