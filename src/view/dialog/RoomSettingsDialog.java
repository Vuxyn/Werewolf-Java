package view.dialog;

import java.awt.BorderLayout;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import model.Room;
import model.RoomSettings;
import view.RoundedButton;
import view.UiTheme;

public final class RoomSettingsDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final JSpinner nightSpinner;
    private final JSpinner discussionSpinner;
    private final JSpinner votingSpinner;
    private final JSpinner maxPlayersSpinner;
    private final JCheckBox earlyAdvanceCheckBox;
    private final Consumer<RoomSettings> onSave;

    public RoomSettingsDialog(
            Window owner,
            RoomSettings current,
            int currentPlayerCount,
            Consumer<RoomSettings> onSave
    ) {
        super(owner, "Pengaturan Room", Dialog.ModalityType.APPLICATION_MODAL);
        RoomSettings safe = current == null ? new RoomSettings() : current;
        this.onSave = onSave;

        int minAllowedMaxPlayers = Math.max(Room.MIN_PLAYERS, Math.min(Room.MAX_PLAYERS, currentPlayerCount));
        int initialMaxPlayers = Math.max(minAllowedMaxPlayers, safe.getMaxPlayers());

        this.nightSpinner = new JSpinner(new SpinnerNumberModel(
            safe.getNightDurationSeconds(),
            RoomSettings.MIN_PHASE_SECONDS,
            RoomSettings.MAX_NIGHT_SECONDS,
            5
        ));
        this.discussionSpinner = new JSpinner(new SpinnerNumberModel(
            safe.getDiscussionDurationSeconds(),
            RoomSettings.MIN_PHASE_SECONDS,
            RoomSettings.MAX_DISCUSSION_SECONDS,
            5
        ));
        this.votingSpinner = new JSpinner(new SpinnerNumberModel(
            safe.getVotingDurationSeconds(),
            RoomSettings.MIN_PHASE_SECONDS,
            RoomSettings.MAX_VOTING_SECONDS,
            5
        ));
        this.maxPlayersSpinner = new JSpinner(new SpinnerNumberModel(
            initialMaxPlayers,
            minAllowedMaxPlayers,
            Room.MAX_PLAYERS,
            1
        ));
        this.earlyAdvanceCheckBox = new JCheckBox(
            "Percepat fase otomatis saat semua aksi/suara selesai",
            safe.isEarlyAdvanceEnabled()
        );

        buildInterface();
    }

    private void buildInterface() {
        setUndecorated(true);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.NIGHT_PANEL);
        root.setBorder(new LineBorder(UiTheme.GOLD, 2, true));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(UiTheme.NIGHT_CARD);
        header.setBorder(new EmptyBorder(14, 18, 14, 18));

        JLabel title = new JLabel("PENGATURAN ROOM");
        title.setForeground(UiTheme.GOLD);
        title.setFont(UiTheme.displayFont(Font.BOLD, 16));

        JButton closeBtn = new JButton("X");
        closeBtn.setForeground(UiTheme.TEXT);
        closeBtn.setBackground(UiTheme.NIGHT_PANEL);
        closeBtn.setFocusPainted(false);
        closeBtn.setBorder(new EmptyBorder(4, 10, 4, 10));
        closeBtn.addActionListener(e -> dispose());

        header.add(title, BorderLayout.WEST);
        header.add(closeBtn, BorderLayout.EAST);

        JPanel form = new JPanel(new GridLayout(5, 1, 0, 12));
        form.setOpaque(false);
        form.setBorder(new EmptyBorder(18, 20, 18, 20));
        form.add(buildSpinnerRow("Durasi Fase Malam (detik)", nightSpinner));
        form.add(buildSpinnerRow("Durasi Diskusi Siang (detik)", discussionSpinner));
        form.add(buildSpinnerRow("Durasi Voting Siang (detik)", votingSpinner));
        form.add(buildSpinnerRow("Batas Maksimal Pemain", maxPlayersSpinner));

        earlyAdvanceCheckBox.setOpaque(false);
        earlyAdvanceCheckBox.setForeground(UiTheme.TEXT);
        earlyAdvanceCheckBox.setFont(UiTheme.uiFont(Font.PLAIN, 12));
        form.add(earlyAdvanceCheckBox);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setBackground(UiTheme.NIGHT_CARD);
        footer.setBorder(new EmptyBorder(10, 18, 10, 18));

        RoundedButton cancelBtn = new RoundedButton("Batal");
        cancelBtn.applySecondaryColors();
        cancelBtn.addActionListener(e -> dispose());

        RoundedButton saveBtn = new RoundedButton("Simpan Pengaturan");
        saveBtn.applyBronzeColors();
        saveBtn.addActionListener(e -> {
            RoomSettings updated = new RoomSettings(
                ((Number) nightSpinner.getValue()).intValue(),
                ((Number) discussionSpinner.getValue()).intValue(),
                ((Number) votingSpinner.getValue()).intValue(),
                ((Number) maxPlayersSpinner.getValue()).intValue(),
                earlyAdvanceCheckBox.isSelected()
            );
            if (onSave != null) {
                onSave.accept(updated);
            }
            dispose();
        });

        footer.add(cancelBtn);
        footer.add(saveBtn);

        root.add(header, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
        setSize(460, 360);
        setMinimumSize(new Dimension(420, 330));
        setLocationRelativeTo(getOwner());
    }

    private static JPanel buildSpinnerRow(String labelText, JSpinner spinner) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        JLabel label = new JLabel(labelText);
        label.setForeground(UiTheme.TEXT);
        label.setFont(UiTheme.uiFont(Font.PLAIN, 13));
        spinner.setPreferredSize(new Dimension(96, 30));
        row.add(label, BorderLayout.CENTER);
        row.add(spinner, BorderLayout.EAST);
        return row;
    }
}
