package view.page;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.IntConsumer;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import view.CircleAvatar;
import view.PlayerViewData;
import view.RoundedPanel;
import view.UiTheme;

final class LobbyPlayerCardFactory {

    private LobbyPlayerCardFactory() {
    }

    interface SelectionHandler {
        void onToggleSelect(int playerId, RoundedPanel card, CircleAvatar avatar);
    }

    static RoundedPanel createCard(
            PlayerViewData player,
            boolean initiallySelected,
            SelectionHandler selectionHandler,
            IntConsumer onDoubleClickProfile
    ) {
        RoundedPanel card = new RoundedPanel(
            new BorderLayout(0, 6),
            UiTheme.GAME_CARD_NIGHT,
            UiTheme.GAME_BORDER_ASH,
            12,
            1.2f
        );
        card.setBorder(new EmptyBorder(10, 10, 8, 10));
        card.setPreferredSize(new Dimension(190, 110));
        card.setMinimumSize(new Dimension(160, 100));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.setToolTipText(buildTooltip(player));

        ImageIcon avatarIcon = UiTheme.loadVillagerAvatarByIndex(player.getAvatarIndex(), 54);
        Color ringColor = initiallySelected ? UiTheme.GAME_BRONZE_BRIGHT : new Color(96, 86, 98);
        CircleAvatar avatar = new CircleAvatar(
            avatarIcon == null ? null : avatarIcon.getImage(),
            54,
            ringColor,
            initiallySelected ? 2.0f : 1.4f
        );

        JPanel avatarHolder = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        avatarHolder.setOpaque(false);
        avatarHolder.add(avatar);

        RoundedPanel namePlate = new RoundedPanel(
            new BorderLayout(),
            new Color(12, 10, 13, 195),
            UiTheme.withAlpha(UiTheme.GAME_BORDER_ASH, 145),
            7,
            1f
        );
        namePlate.setBorder(new EmptyBorder(3, 6, 3, 6));
        JLabel nameLabel = new JLabel(player.getName(), SwingConstants.CENTER);
        nameLabel.setFont(UiTheme.uiFont(Font.BOLD, 12));
        nameLabel.setForeground(UiTheme.GAME_TEXT_BONE);
        if (player.isHost()) {
            nameLabel.setIcon(UiTheme.loadIcon("host_crown.png", 13));
            nameLabel.setIconTextGap(5);
        }
        namePlate.add(nameLabel, BorderLayout.CENTER);

        card.add(avatarHolder, BorderLayout.CENTER);
        card.add(namePlate, BorderLayout.SOUTH);
        applyCardStyle(card, avatar, initiallySelected);

        card.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                if (event.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                if (event.getClickCount() >= 2) {
                    if (onDoubleClickProfile != null) {
                        onDoubleClickProfile.accept(player.getId());
                    }
                    return;
                }
                if (selectionHandler != null) {
                    selectionHandler.onToggleSelect(player.getId(), card, avatar);
                }
            }
        });

        return card;
    }

    static void applyCardStyle(RoundedPanel card, CircleAvatar avatar, boolean selected) {
        if (selected) {
            card.setStyle(UiTheme.GAME_CRIMSON_CARD, UiTheme.GAME_BRONZE_BRIGHT, 2.0f);
            avatar.setRing(UiTheme.GAME_BRONZE_BRIGHT, 2.0f);
            return;
        }
        card.setStyle(UiTheme.withAlpha(UiTheme.GAME_CARD_NIGHT, 224), UiTheme.GAME_BORDER_ASH, 1.2f);
        avatar.setRing(new Color(96, 86, 98), 1.4f);
    }

    private static String buildTooltip(PlayerViewData player) {
        String status = player.isConnected() ? "Terhubung" : "Terputus";
        String host = player.isHost() ? " [HOST]" : "";
        return player.getName() + host + " (@" + player.getUsername() + ") - " + status
            + ". Klik untuk memilih, klik dua kali untuk melihat profil.";
    }
}
