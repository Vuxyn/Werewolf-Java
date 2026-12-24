package view.dialog;

import controller.ClientController;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import model.PlayerStatistics;
import view.RoundedButton;
import view.UiTheme;

public final class LeaderboardDialog extends JDialog {

    private static final long serialVersionUID = 1L;
    private static final int DEFAULT_LIMIT = 20;

    private final ClientController controller;
    private final DefaultTableModel tableModel;
    private final JLabel statusLabel = new JLabel("Memuat papan peringkat dari server...");
    private final RoundedButton refreshButton = new RoundedButton("Muat Ulang");

    public LeaderboardDialog(Window owner, ClientController controller) {
        super(owner, "Papan Peringkat", Dialog.ModalityType.APPLICATION_MODAL);
        if (controller == null) {
            throw new IllegalArgumentException("ClientController tidak boleh null.");
        }
        this.controller = controller;
        this.tableModel = new DefaultTableModel(
            new Object[] { "#", "Pemain", "Menang", "Seri", "Kalah", "Total", "Win Rate" },
            0
        ) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        buildInterface();
        loadLeaderboard();
    }

    private void buildInterface() {
        setUndecorated(true);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.NIGHT_PANEL);
        root.setBorder(new LineBorder(UiTheme.GOLD, 2, true));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(UiTheme.NIGHT_CARD);
        header.setBorder(new EmptyBorder(14, 18, 14, 18));

        JLabel heading = new JLabel("PAPAN PERINGKAT DESA");
        heading.setForeground(UiTheme.GOLD);
        heading.setFont(UiTheme.displayFont(Font.BOLD, 17));

        JButton closeButton = new JButton("X");
        closeButton.setForeground(UiTheme.TEXT);
        closeButton.setBackground(UiTheme.NIGHT_PANEL);
        closeButton.setFocusPainted(false);
        closeButton.setBorder(new EmptyBorder(4, 10, 4, 10));
        closeButton.addActionListener(e -> dispose());

        header.add(heading, BorderLayout.WEST);
        header.add(closeButton, BorderLayout.EAST);

        JTable table = new JTable(tableModel);
        table.setBackground(UiTheme.NIGHT_CARD);
        table.setForeground(UiTheme.TEXT);
        table.setGridColor(UiTheme.BORDER);
        table.setRowHeight(30);
        table.setFont(UiTheme.uiFont(Font.PLAIN, 13));
        table.setSelectionBackground(UiTheme.GAME_CRIMSON_CARD);
        table.setSelectionForeground(UiTheme.GAME_TEXT_BONE);
        table.getTableHeader().setBackground(UiTheme.GAME_SURFACE_SOLID);
        table.getTableHeader().setForeground(UiTheme.GOLD);
        table.getTableHeader().setFont(UiTheme.uiFont(Font.BOLD, 12));
        table.getTableHeader().setReorderingAllowed(false);

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        centerRenderer.setBackground(UiTheme.NIGHT_CARD);
        centerRenderer.setForeground(UiTheme.TEXT);

        table.getColumnModel().getColumn(0).setPreferredWidth(42);
        table.getColumnModel().getColumn(1).setPreferredWidth(190);
        table.getColumnModel().getColumn(0).setCellRenderer(centerRenderer);
        for (int col = 2; col <= 6; col++) {
            table.getColumnModel().getColumn(col).setCellRenderer(centerRenderer);
        }

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        scroll.setBackground(UiTheme.NIGHT_PANEL);
        scroll.getViewport().setBackground(UiTheme.NIGHT_CARD);
        UiTheme.applyThinScrollBar(scroll, new Color(96, 86, 98), UiTheme.NIGHT_PANEL);

        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setBackground(UiTheme.NIGHT_CARD);
        footer.setBorder(new EmptyBorder(10, 18, 10, 18));

        statusLabel.setForeground(UiTheme.MUTED);
        statusLabel.setFont(UiTheme.uiFont(Font.PLAIN, 12));

        refreshButton.applyBronzeColors();
        refreshButton.addActionListener(e -> loadLeaderboard());

        RoundedButton closeFooter = new RoundedButton("Tutup");
        closeFooter.applySecondaryColors();
        closeFooter.addActionListener(e -> dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(refreshButton);
        buttons.add(closeFooter);

        footer.add(statusLabel, BorderLayout.CENTER);
        footer.add(buttons, BorderLayout.EAST);

        root.add(header, BorderLayout.NORTH);
        root.add(scroll, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
        setSize(680, 500);
        setMinimumSize(new Dimension(560, 420));
        setLocationRelativeTo(getOwner());
    }

    private void loadLeaderboard() {
        refreshButton.setEnabled(false);
        statusLabel.setText("Memuat papan peringkat dari server...");
        controller.requestLeaderboard(DEFAULT_LIMIT, new ClientController.LeaderboardCallback() {
            @Override
            public void onSuccess(ArrayList<PlayerStatistics> entries) {
                SwingUtilities.invokeLater(() -> {
                    tableModel.setRowCount(0);
                    if (entries != null) {
                        for (int i = 0; i < entries.size(); i++) {
                            PlayerStatistics stat = entries.get(i);
                            String name = stat.getDisplayName() == null || stat.getDisplayName().isEmpty()
                                ? "Pemain #" + stat.getAccountId()
                                : stat.getDisplayName();
                            tableModel.addRow(new Object[] {
                                i + 1,
                                name,
                                stat.getWins(),
                                stat.getDraws(),
                                stat.getLosses(),
                                stat.getTotalMatches(),
                                String.format("%.1f%%", stat.getWinRate())
                            });
                        }
                    }
                    refreshButton.setEnabled(true);
                    statusLabel.setText(tableModel.getRowCount() == 0
                        ? "Belum ada data pertandingan di papan peringkat."
                        : "Menampilkan " + tableModel.getRowCount() + " pemain teratas.");
                });
            }

            @Override
            public void onFailure(String message) {
                SwingUtilities.invokeLater(() -> {
                    refreshButton.setEnabled(true);
                    statusLabel.setText(message == null ? "Gagal memuat papan peringkat." : message);
                });
            }
        });
    }
}
