package view;

import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.awt.image.MultiResolutionImage;
import java.io.File;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicToggleButtonUI;

public final class UiTheme {

    // Palet gothic Werewolf (obsidian, besi tempa, crimson darah, kayu asap, perkamen).
    public static final Color GAME_BG_OBSIDIAN = new Color(14, 13, 16);
    public static final Color GAME_SURFACE_NIGHT = new Color(20, 17, 21, 224);
    public static final Color GAME_SURFACE_DAWN = new Color(28, 21, 22, 224);
    public static final Color GAME_SURFACE_DAY = new Color(27, 23, 19, 228);
    public static final Color GAME_SURFACE_SOLID = new Color(22, 19, 23);
    public static final Color GAME_CARD_NIGHT = new Color(31, 27, 33);
    public static final Color GAME_CARD_DAY = new Color(39, 33, 28);
    public static final Color GAME_CARD_DEAD = new Color(19, 17, 21);
    public static final Color GAME_CARD_HOVER = new Color(46, 40, 47);
    public static final Color GAME_BORDER_ASH = new Color(66, 59, 68);
    public static final Color GAME_BORDER_DAY = new Color(86, 73, 61);
    public static final Color GAME_BORDER_DEAD = new Color(44, 40, 49);
    public static final Color GAME_TEXT_BONE = new Color(236, 230, 220);
    public static final Color GAME_TEXT_FOG = new Color(165, 157, 149);
    public static final Color GAME_TEXT_DIM = new Color(112, 105, 99);
    public static final Color GAME_CRIMSON = new Color(156, 42, 44);
    public static final Color GAME_CRIMSON_BRIGHT = new Color(198, 68, 70);
    public static final Color GAME_CRIMSON_DEEP = new Color(66, 21, 23);
    public static final Color GAME_CRIMSON_CARD = new Color(54, 24, 27);
    public static final Color GAME_BRONZE = new Color(164, 112, 74);
    public static final Color GAME_BRONZE_BRIGHT = new Color(192, 137, 96);
    public static final Color GAME_BRONZE_DEEP = new Color(64, 43, 30);
    public static final Color GAME_SILVER = new Color(196, 200, 206);
    public static final Color GAME_SAGE = new Color(91, 138, 111);
    public static final Color GAME_SAGE_DEEP = new Color(29, 46, 37);
    public static final Color GAME_GHOST = new Color(140, 130, 156);
    public static final Color GAME_GHOST_DEEP = new Color(40, 36, 48);
    public static final Color GAME_INPUT_BG = new Color(15, 13, 16);

    // Alias palet lama agar seluruh layar (auth, menu, lobby, dialog) seragam dengan tema match.
    public static final Color NIGHT_BG = GAME_BG_OBSIDIAN;
    public static final Color NIGHT_PANEL = GAME_SURFACE_SOLID;
    public static final Color NIGHT_CARD = GAME_CARD_NIGHT;
    public static final Color DAY_BG = new Color(36, 28, 22);
    public static final Color DAY_PANEL = new Color(46, 36, 29);
    public static final Color DAY_CARD = GAME_CARD_DAY;
    public static final Color BORDER = GAME_BORDER_ASH;
    public static final Color TEXT = GAME_TEXT_BONE;
    public static final Color MUTED = GAME_TEXT_FOG;
    public static final Color GOLD = GAME_BRONZE_BRIGHT;
    public static final Color GREEN = GAME_SAGE;
    public static final Color RED = GAME_CRIMSON_BRIGHT;
    public static final Color BLUE = GAME_BRONZE;

    public static final Color AUTH_BACKGROUND = GAME_BG_OBSIDIAN;
    public static final Color AUTH_SURFACE = GAME_SURFACE_NIGHT;
    public static final Color AUTH_CARD = GAME_CARD_NIGHT;
    public static final Color AUTH_INPUT = GAME_INPUT_BG;
    public static final Color AUTH_BORDER = GAME_BORDER_ASH;
    public static final Color AUTH_TEXT = GAME_TEXT_BONE;
    public static final Color AUTH_MUTED = GAME_TEXT_FOG;
    public static final Color AUTH_ACCENT = GAME_CRIMSON;
    public static final Color AUTH_ACCENT_HOVER = GAME_CRIMSON_BRIGHT;
    public static final Color AUTH_PURPLE = GAME_BRONZE;
    public static final Color AUTH_ERROR = GAME_CRIMSON_BRIGHT;
    public static final Color AUTH_SUCCESS = GAME_SAGE;

    private static final int AVATAR_SIZE = 36;
    private static final ImageIcon[] VILLAGER_CACHE = new ImageIcon[12];
    private static final Font DISPLAY_REGULAR = UiAssets.loadFont("fonts/Cinzel-Regular.ttf", new Font("Palatino Linotype", Font.PLAIN, 16));
    private static final Font DISPLAY_BOLD = UiAssets.loadFont("fonts/Cinzel-Bold.ttf", new Font("Palatino Linotype", Font.BOLD, 16));
    private static final Font UI_REGULAR = UiAssets.loadFont("fonts/Lato-Regular.ttf", new Font("Segoe UI", Font.PLAIN, 13));
    private static final Font UI_BOLD = UiAssets.loadFont("fonts/Lato-Bold.ttf", new Font("Segoe UI", Font.BOLD, 13));
    private static final Font UI_ITALIC = UiAssets.loadFont("fonts/Lato-Italic.ttf", new Font("Segoe UI", Font.ITALIC, 13));
    private static final String MONO_FAMILY = UiAssets.resolveMonoFamily();
    private static Image backgroundImage;
    private static ImageIcon werewolfIcon;
    private static ImageIcon seerIcon;
    private static ImageIcon guardianIcon;
    private static ImageIcon hunterIcon;
    private static ImageIcon framerIcon;

    private UiTheme() {
    }

    public static Font displayFont(int style, int size) {
        Font base = (style & Font.BOLD) != 0 ? DISPLAY_BOLD : DISPLAY_REGULAR;
        return base.deriveFont((float) Math.max(8, size));
    }

    public static Font uiFont(int style, int size) {
        Font base;
        if ((style & Font.BOLD) != 0) {
            base = UI_BOLD;
        } else if ((style & Font.ITALIC) != 0) {
            base = UI_ITALIC;
        } else {
            base = UI_REGULAR;
        }
        return base.deriveFont((float) Math.max(8, size));
    }

    public static Font monoFont(int style, int size) {
        return new Font(MONO_FAMILY, style, Math.max(8, size));
    }

    public static Color withAlpha(Color color, int alpha) {
        Color safe = color == null ? Color.BLACK : color;
        int clamped = Math.max(0, Math.min(255, alpha));
        return new Color(safe.getRed(), safe.getGreen(), safe.getBlue(), clamped);
    }

    public static void drawCoverImage(Graphics2D g, Image image, int width, int height) {
        if (g == null || image == null || width <= 0 || height <= 0) {
            return;
        }
        int imgW = image.getWidth(null);
        int imgH = image.getHeight(null);
        if (imgW <= 0 || imgH <= 0) {
            return;
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        double scale = Math.max((double) width / imgW, (double) height / imgH);
        int drawW = (int) Math.ceil(imgW * scale);
        int drawH = (int) Math.ceil(imgH * scale);
        g.drawImage(image, (width - drawW) / 2, (height - drawH) / 2, drawW, drawH, null);
    }

    public static JPanel createBackdrop(String backgroundFileName, Color topScrim, Color bottomScrim) {
        Image image = backgroundFileName == null ? null : loadBackgroundImage(backgroundFileName);
        JPanel panel = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                int w = getWidth();
                int h = getHeight();
                drawCoverImage(g, image, w, h);
                Color top = topScrim == null ? new Color(10, 9, 12, 165) : topScrim;
                Color bottom = bottomScrim == null ? new Color(6, 5, 8, 225) : bottomScrim;
                g.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
                g.fillRect(0, 0, w, h);
                g.dispose();
            }
        };
        panel.setBackground(GAME_BG_OBSIDIAN);
        return panel;
    }

    public static JPanel cardPanel(Color color) {
        RoundedPanel panel = new RoundedPanel(new BorderLayout(), color, BORDER, 12, 1f);
        panel.setBorder(new EmptyBorder(8, 8, 8, 8));
        return panel;
    }

    public static JLabel heading(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(TEXT);
        label.setFont(displayFont(Font.BOLD, 18));
        return label;
    }

    public static JLabel bodyLabel(String text, Color color) {
        JLabel label = new JLabel(text);
        label.setForeground(color);
        label.setFont(uiFont(Font.PLAIN, 12));
        return label;
    }

    public static void styleButton(JButton button, Color bg, Color fg) {
        button.setBackground(bg);
        button.setForeground(fg);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setFont(uiFont(Font.BOLD, 12));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(GAME_BORDER_ASH, 1, true),
            new EmptyBorder(9, 13, 9, 13)
        ));
    }

    public static void styleToggle(JToggleButton button) {
        button.setUI(new BasicToggleButtonUI());
        button.setBackground(NIGHT_CARD);
        button.setForeground(TEXT);
        button.setFont(uiFont(Font.BOLD, 12));
        button.setOpaque(true);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(GAME_BORDER_ASH, 1, true),
            new EmptyBorder(6, 10, 6, 10)
        ));
    }

    public static JPanel createAuthBackdrop() {
        return createBackdrop(
            "04-main-menu-background.jpg",
            new Color(12, 10, 14, 155),
            new Color(6, 5, 8, 232)
        );
    }

    public static JPanel createMainMenuBackdrop() {
        return createAuthBackdrop();
    }

    public static JPanel authCard() {
        RoundedPanel panel = new RoundedPanel(new BorderLayout(), GAME_SURFACE_NIGHT, GAME_BORDER_ASH, 16, 1.2f);
        panel.setBorder(new EmptyBorder(24, 28, 24, 28));
        return panel;
    }

    public static void styleAuthInput(JTextField field) {
        field.setBackground(AUTH_INPUT);
        field.setForeground(AUTH_TEXT);
        field.setCaretColor(AUTH_TEXT);
        field.setSelectionColor(AUTH_ACCENT);
        field.setSelectedTextColor(GAME_TEXT_BONE);
        field.setFont(uiFont(Font.PLAIN, 14));
        field.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(AUTH_BORDER, 1, true),
                new EmptyBorder(9, 12, 9, 12)));
    }

    public static void styleAuthInput(JPasswordField field) {
        styleAuthInput((JTextField) field);
    }

    public static void styleAuthButton(JButton button, boolean primary) {
        if (button instanceof RoundedButton) {
            RoundedButton rb = (RoundedButton) button;
            if (primary) {
                rb.applyPrimaryColors();
                rb.setFont(displayFont(Font.BOLD, 13));
            } else {
                rb.applySecondaryColors();
                rb.setFont(uiFont(Font.BOLD, 13));
            }
            return;
        }
        button.setBackground(primary ? AUTH_ACCENT : AUTH_CARD);
        button.setForeground(AUTH_TEXT);
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setFocusPainted(false);
        button.setFont(primary ? displayFont(Font.BOLD, 13) : uiFont(Font.BOLD, 13));
        button.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(primary ? AUTH_ACCENT_HOVER : AUTH_BORDER, 1, true),
                new EmptyBorder(10, 14, 10, 14)));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public static JLabel authHeading(String text, int size) {
        JLabel label = new JLabel(text);
        label.setForeground(AUTH_TEXT);
        label.setFont(displayFont(Font.BOLD, size));
        return label;
    }

    public static JLabel authBody(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(AUTH_MUTED);
        label.setFont(uiFont(Font.PLAIN, 13));
        return label;
    }

    public static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;");
    }

    public static ImageIcon loadVillagerAvatar(int playerId) {
        int index = Math.floorMod(playerId - 1, 12) + 1;
        return loadVillagerAvatarByIndex(index);
    }

    public static ImageIcon loadVillagerAvatarByIndex(int avatarIndex) {
        return loadVillagerAvatarByIndex(avatarIndex, AVATAR_SIZE);
    }

    public static ImageIcon loadVillagerAvatarByIndex(int avatarIndex, int size) {
        int safeIndex = avatarIndex < 1 || avatarIndex > 12 ? 1 : avatarIndex;
        String relative = String.format("avatars/villagers/villager_%02d.png", safeIndex);

        if (size == AVATAR_SIZE) {
            int cacheIndex = safeIndex - 1;
            if (VILLAGER_CACHE[cacheIndex] == null) {
                VILLAGER_CACHE[cacheIndex] = loadScaledIcon(relative, AVATAR_SIZE);
            }
            return VILLAGER_CACHE[cacheIndex];
        }

        return loadScaledIconCached(relative, Math.max(16, size));
    }

    public static ImageIcon loadPlayerAvatar(PlayerViewData player, boolean revealRole) {
        if (player == null) {
            return null;
        }
        String role = player.getRole();
        if (!revealRole || role == null || "UNKNOWN".equals(role) || "UNASSIGNED".equals(role) || "VILLAGER".equals(role)) {
            return loadVillagerAvatarByIndex(player.getAvatarIndex());
        }

        if ("WEREWOLF".equals(role)) {
            if (werewolfIcon == null) {
                werewolfIcon = loadScaledIcon("avatars/roles/werewolf.png", AVATAR_SIZE);
            }
            return werewolfIcon;
        }
        if ("SEER".equals(role)) {
            if (seerIcon == null) {
                seerIcon = loadScaledIcon("avatars/roles/seer.png", AVATAR_SIZE);
            }
            return seerIcon;
        }
        if ("GUARDIAN".equals(role)) {
            if (guardianIcon == null) {
                guardianIcon = loadScaledIcon("avatars/roles/guardian.png", AVATAR_SIZE);
            }
            return guardianIcon;
        }
        if ("HUNTER".equals(role)) {
            if (hunterIcon == null) {
                hunterIcon = loadScaledIcon("avatars/roles/hunter.png", AVATAR_SIZE);
            }
            return hunterIcon;
        }
        if ("FRAMER".equals(role)) {
            if (framerIcon == null) {
                framerIcon = loadScaledIcon("avatars/roles/framer.png", AVATAR_SIZE);
            }
            return framerIcon;
        }
        return loadVillagerAvatarByIndex(player.getAvatarIndex());
    }

    public static ImageIcon createDimmedIcon(ImageIcon source, float alpha) {
        if (source == null || source.getIconWidth() <= 0 || source.getIconHeight() <= 0) {
            return null;
        }
        float safeAlpha = Math.max(0.05f, Math.min(1.0f, alpha));
        Image img = source.getImage();
        if (img instanceof MultiResolutionImage) {
            MultiResolutionImage mri = (MultiResolutionImage) img;
            java.util.List<Image> variants = mri.getResolutionVariants();
            Image[] dimmed = new Image[variants.size()];
            for (int i = 0; i < variants.size(); i++) {
                dimmed[i] = dimImage(variants.get(i), safeAlpha);
            }
            return new ImageIcon(new BaseMultiResolutionImage(dimmed));
        }
        return new ImageIcon(dimImage(img, safeAlpha));
    }

    private static BufferedImage dimImage(Image img, float alpha) {
        int w = Math.max(1, img.getWidth(null));
        int h = Math.max(1, img.getHeight(null));
        BufferedImage canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        g.setComposite(AlphaComposite.SrcOver.derive(alpha));
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();
        return canvas;
    }

    public static BufferedImage loadSmoothImage(ImageIcon icon, int pixelSize) {
        return UiAssets.loadSmoothImage(icon, pixelSize);
    }

    public static ImageIcon loadIcon(String fileName, int size) {
        return UiAssets.loadIcon(fileName, size);
    }

    public static ImageIcon loadRoleAvatar(String role, int size) {
        return UiAssets.loadRoleAvatar(role, size);
    }

    public static ImageIcon loadPlayerAvatar(PlayerViewData player, boolean revealRole, int size) {
        if (player == null) {
            return UiAssets.loadScaledIconCached("avatars/roles/unknown.png", Math.max(16, size));
        }
        String role = player.getRole();
        if (!revealRole || role == null || "UNKNOWN".equals(role) || "UNASSIGNED".equals(role) || "VILLAGER".equals(role)) {
            return loadVillagerAvatarByIndex(player.getAvatarIndex(), size);
        }
        ImageIcon roleIcon = loadRoleAvatar(role, size);
        return roleIcon != null ? roleIcon : loadVillagerAvatarByIndex(player.getAvatarIndex(), size);
    }

    public static Image loadBackgroundImage(String fileName) {
        return UiAssets.loadBackgroundImage(fileName);
    }

    public static void applyThinScrollBar(JScrollPane scrollPane, Color thumb, Color track) {
        if (scrollPane == null) {
            return;
        }
        JScrollBar vertical = scrollPane.getVerticalScrollBar();
        if (vertical != null) {
            vertical.setPreferredSize(new Dimension(7, 0));
            vertical.setOpaque(false);
            vertical.setUI(new ThinScrollBarUI(thumb, track));
        }
        JScrollBar horizontal = scrollPane.getHorizontalScrollBar();
        if (horizontal != null) {
            horizontal.setPreferredSize(new Dimension(0, 7));
            horizontal.setOpaque(false);
            horizontal.setUI(new ThinScrollBarUI(thumb, track));
        }
    }

    public static JPanel createRoundedPanel(Color fill, Color border, int radius, int borderWidth) {
        return new RoundedPanel(new BorderLayout(), fill, border, radius, borderWidth);
    }

    private static ImageIcon loadScaledIconCached(String relativeResourcePath, int size) {
        return UiAssets.loadScaledIconCached(relativeResourcePath, size);
    }

    public static ImageIcon loadTitleLogo(int targetHeight) {
        return UiAssets.loadScaledByHeight("title.png", targetHeight);
    }

    public static ImageIcon loadAppIcon(int size) {
        return UiAssets.loadScaledIconCached("icon.png", Math.max(16, size));
    }

    public static ImageIcon loadScaledByHeight(String relativePath, int targetHeight) {
        return UiAssets.loadScaledByHeight(relativePath, targetHeight);
    }

    private static ImageIcon loadScaledIcon(String relativeResourcePath, int size) {
        return UiAssets.loadScaledIcon(relativeResourcePath, size);
    }

    private static final class ThinScrollBarUI extends BasicScrollBarUI {
        private final Color thumbColorCustom;
        private final Color trackColorCustom;

        private ThinScrollBarUI(Color thumb, Color track) {
            this.thumbColorCustom = thumb;
            this.trackColorCustom = track;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return zeroButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return zeroButton();
        }

        private static JButton zeroButton() {
            JButton button = new JButton();
            button.setPreferredSize(new Dimension(0, 0));
            button.setMinimumSize(new Dimension(0, 0));
            button.setMaximumSize(new Dimension(0, 0));
            return button;
        }

        @Override
        protected void paintTrack(Graphics graphics, JComponent c, Rectangle trackBounds) {
            if (trackColorCustom == null || trackColorCustom.getAlpha() == 0) {
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            g.setColor(trackColorCustom);
            g.fillRoundRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height, 6, 6);
            g.dispose();
        }

        @Override
        protected void paintThumb(Graphics graphics, JComponent c, Rectangle thumbBounds) {
            if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(thumbColorCustom);
            g.fillRoundRect(thumbBounds.x + 1, thumbBounds.y + 2, thumbBounds.width - 2, thumbBounds.height - 4, 6, 6);
            g.dispose();
        }
    }

    private static Image getBackgroundImage() {
        if (backgroundImage != null) {
            return backgroundImage;
        }
        ImageIcon icon = loadProjectImageIcon("backgrounds/04-main-menu-background.jpg");
        if (icon != null) {
            backgroundImage = icon.getImage();
        }
        return backgroundImage;
    }

    public static ImageIcon loadProjectImageIcon(String relativePath) {
        return UiAssets.loadProjectImageIcon(relativePath);
    }
}
