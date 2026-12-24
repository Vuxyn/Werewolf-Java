package view;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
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
import java.util.logging.Logger;
import javax.swing.ImageIcon;
import util.AppLogger;

public final class UiAssets {

    private static final Logger LOGGER = AppLogger.getLogger(UiAssets.class);
    private static final Map<String, ImageIcon> SCALED_ICON_CACHE = new HashMap<>();
    private static final Map<String, Image> BACKGROUND_CACHE = new HashMap<>();

    private UiAssets() {
    }

    public static BufferedImage loadSmoothImage(ImageIcon icon, int pixelSize) {
        if (icon == null || icon.getImage() == null) {
            return null;
        }
        int safe = Math.max(16, pixelSize);
        Image img = icon.getImage();
        if (img instanceof MultiResolutionImage) {
            Image variant = ((MultiResolutionImage) img).getResolutionVariant(safe, safe);
            return downscaleProgressive(variant, safe);
        }
        return downscaleProgressive(img, safe);
    }

    public static ImageIcon loadIcon(String fileName, int size) {
        if (fileName == null || fileName.trim().isEmpty()) {
            return null;
        }
        return loadScaledIconCached("icons/" + fileName.trim(), Math.max(12, size));
    }

    public static ImageIcon loadRoleAvatar(String role, int size) {
        int safeSize = Math.max(16, size);
        if (role != null) {
            String normalized = role.trim().toUpperCase(Locale.ROOT);
            if (!normalized.isEmpty() && !"UNKNOWN".equals(normalized) && !"UNASSIGNED".equals(normalized)) {
                String candidate = "avatars/roles/" + normalized.toLowerCase(Locale.ROOT) + ".png";
                ImageIcon found = loadScaledIconCached(candidate, safeSize);
                if (found != null) {
                    return found;
                }
            }
        }
        return loadScaledIconCached("avatars/roles/unknown.png", safeSize);
    }

    public static Image loadBackgroundImage(String fileName) {
        if (fileName == null || fileName.trim().isEmpty()) {
            return null;
        }
        String key = "backgrounds/" + fileName.trim();
        synchronized (BACKGROUND_CACHE) {
            if (BACKGROUND_CACHE.containsKey(key)) {
                return BACKGROUND_CACHE.get(key);
            }
            ImageIcon icon = loadProjectImageIcon(key);
            Image image = icon == null ? null : icon.getImage();
            BACKGROUND_CACHE.put(key, image);
            return image;
        }
    }

    public static ImageIcon loadScaledIconCached(String relativeResourcePath, int size) {
        String key = relativeResourcePath + ":" + size;
        synchronized (SCALED_ICON_CACHE) {
            if (SCALED_ICON_CACHE.containsKey(key)) {
                return SCALED_ICON_CACHE.get(key);
            }
        }
        ImageIcon icon = loadScaledIcon(relativeResourcePath, size);
        synchronized (SCALED_ICON_CACHE) {
            SCALED_ICON_CACHE.put(key, icon);
        }
        return icon;
    }

    public static ImageIcon loadScaledByHeight(String relativePath, int targetHeight) {
        if (relativePath == null || relativePath.trim().isEmpty()) {
            return null;
        }
        int safeH = Math.max(16, targetHeight);
        String key = "h:" + relativePath.trim() + ":" + safeH;
        synchronized (SCALED_ICON_CACHE) {
            if (SCALED_ICON_CACHE.containsKey(key)) {
                return SCALED_ICON_CACHE.get(key);
            }
        }
        ImageIcon original = loadProjectImageIcon(relativePath.trim());
        if (original == null || original.getIconWidth() <= 0 || original.getIconHeight() <= 0) {
            return null;
        }
        int safeW = Math.max(1, Math.round((float) original.getIconWidth() * safeH / original.getIconHeight()));
        BufferedImage img1x = scaleImage(original.getImage(), safeW, safeH);
        BufferedImage img2x = scaleImage(original.getImage(), safeW * 2, safeH * 2);
        ImageIcon icon = new ImageIcon(new BaseMultiResolutionImage(img1x, img2x));
        synchronized (SCALED_ICON_CACHE) {
            SCALED_ICON_CACHE.put(key, icon);
        }
        return icon;
    }

    public static ImageIcon loadScaledIcon(String relativeResourcePath, int size) {
        ImageIcon original = loadProjectImageIcon(relativeResourcePath);
        if (original == null || original.getIconWidth() <= 0 || original.getIconHeight() <= 0) {
            return null;
        }
        BufferedImage img1x = downscaleProgressive(original.getImage(), size);
        BufferedImage img2x = downscaleProgressive(original.getImage(), size * 2);
        return new ImageIcon(new BaseMultiResolutionImage(img1x, img2x));
    }

    public static Font loadFont(String relativePath, Font fallback) {
        try {
            Font loaded = null;
            try (InputStream stream = UiAssets.class.getResourceAsStream("/" + relativePath)) {
                if (stream != null) {
                    loaded = Font.createFont(Font.TRUETYPE_FONT, stream);
                }
            }
            if (loaded == null) {
                File file = findProjectResource(relativePath);
                if (file != null) {
                    loaded = Font.createFont(Font.TRUETYPE_FONT, file);
                }
            }
            if (loaded != null) {
                GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(loaded);
                return loaded;
            }
        } catch (Exception ignored) {
            // Fallback ke font bawaan sistem.
        }
        return fallback;
    }

    public static String resolveMonoFamily() {
        String[] preferred = { "Cascadia Mono", "Consolas", "Monospaced" };
        String[] available = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        for (String name : preferred) {
            for (String item : available) {
                if (name.equalsIgnoreCase(item)) {
                    return item;
                }
            }
        }
        return "Monospaced";
    }

    public static ImageIcon loadProjectImageIcon(String relativePath) {
        if (relativePath == null || relativePath.trim().isEmpty()) {
            throw new IllegalArgumentException("Path resource gambar tidak boleh kosong.");
        }

        URL resource = UiAssets.class.getResource("/" + relativePath.replace('\\', '/'));
        if (resource != null) {
            return new ImageIcon(resource);
        }

        File file = findProjectResource(relativePath);
        if (file != null) {
            return new ImageIcon(file.getAbsolutePath());
        }

        LOGGER.fine("Resource gambar tidak ditemukan: " + relativePath);
        return null;
    }

    static BufferedImage downscaleProgressive(Image source, int targetSize) {
        int size = Math.max(1, targetSize);
        return scaleImage(source, size, size);
    }

    static BufferedImage scaleImage(Image source, int targetW, int targetH) {
        int dstW = Math.max(1, targetW);
        int dstH = Math.max(1, targetH);
        int curW = Math.max(1, source.getWidth(null));
        int curH = Math.max(1, source.getHeight(null));
        Image current = source;

        while (curW > dstW * 2 || curH > dstH * 2) {
            curW = Math.max(dstW, curW / 2);
            curH = Math.max(dstH, curH / 2);
            current = drawScaled(current, curW, curH, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }
        return drawScaled(current, dstW, dstH, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    private static BufferedImage drawScaled(Image source, int width, int height, Object interpolationHint) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interpolationHint);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(source, 0, 0, width, height, null);
        g.dispose();
        return result;
    }

    private static File findProjectResource(String relativePath) {
        File workingDirectory = new File(System.getProperty("user.dir"));
        File found = findResourceFrom(workingDirectory, relativePath);
        if (found != null) {
            return found;
        }

        URL codeLocation = UiAssets.class.getProtectionDomain().getCodeSource() == null
            ? null
            : UiAssets.class.getProtectionDomain().getCodeSource().getLocation();
        if (codeLocation == null || !"file".equalsIgnoreCase(codeLocation.getProtocol())) {
            return null;
        }

        try {
            File location = new File(codeLocation.toURI());
            File classDirectory = location.isFile() ? location.getParentFile() : location;
            return findResourceFrom(classDirectory, relativePath);
        } catch (URISyntaxException e) {
            LOGGER.warning("Lokasi class aplikasi tidak valid saat mencari resource: " + e.getMessage());
            return null;
        }
    }

    private static File findResourceFrom(File directory, String relativePath) {
        for (int level = 0; directory != null && level < 6; level++, directory = directory.getParentFile()) {
            File candidate = new File(new File(directory, "resources"), relativePath);
            if (candidate.isFile()) {
                return candidate;
            }
        }
        return null;
    }
}
