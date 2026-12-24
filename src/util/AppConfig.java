package util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Logger;

public final class AppConfig {

    public static final String CONFIG_FILE_PROPERTY = "werewolf.config";
    private static final String DEFAULT_CONFIG_RESOURCE = "/config.properties";
    private static final Logger LOGGER = AppLogger.getLogger(AppConfig.class);

    private static final String DEFAULT_ONLINE_DISCOVERY_URL =
        "https://8080-agrgbtkaebt7b2jdv3pfvoyp2a.instabox.tech/endpoint.txt";

    private static volatile Properties cachedProperties;

    private AppConfig() {
    }

    public static String getOnlineDiscoveryUrl() {
        return getString("online.discovery.url", DEFAULT_ONLINE_DISCOVERY_URL);
    }

    public static List<String> getOnlineAutoDiscoverSuffixes() {
        String raw = getString("online.auto.discover.suffixes", ".pinggy-free.link");
        List<String> result = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) {
            return result;
        }
        for (String token : raw.split(",")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    public static boolean isTlsEnabled() {
        return getBoolean("network.tls.enabled", false);
    }

    public static String getTlsKeystorePath() {
        return getString("network.tls.keystore", "");
    }

    public static String getTlsKeystorePassword() {
        return getString("network.tls.keystore.password", "");
    }

    public static String getTlsTruststorePath() {
        return getString("network.tls.truststore", "");
    }

    public static String getTlsTruststorePassword() {
        return getString("network.tls.truststore.password", "");
    }

    public static int getHeartbeatIntervalMs() {
        return Math.max(1000, getInt("network.heartbeat.interval.ms", 10_000));
    }

    public static int getHeartbeatTimeoutMs() {
        return Math.max(3000, getInt("network.heartbeat.timeout.ms", 35_000));
    }

    public static int getReconnectGraceSeconds() {
        return Math.max(0, getInt("server.reconnect.grace.seconds", 45));
    }

    public static int getAuthRateLimitMaxAttempts() {
        return Math.max(1, getInt("auth.ratelimit.max.attempts", 5));
    }

    public static int getAuthRateLimitWindowSeconds() {
        return Math.max(5, getInt("auth.ratelimit.window.seconds", 60));
    }

    public static int getAuthRateLimitBlockSeconds() {
        return Math.max(5, getInt("auth.ratelimit.block.seconds", 60));
    }

    public static String getString(String key, String defaultValue) {
        String sysOverride = System.getProperty("werewolf." + key);
        if (sysOverride != null && !sysOverride.trim().isEmpty()) {
            return sysOverride.trim();
        }
        String directOverride = System.getProperty(key);
        if (directOverride != null && !directOverride.trim().isEmpty()) {
            return directOverride.trim();
        }
        String value = load().getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        return value.trim();
    }

    public static int getInt(String key, int defaultValue) {
        String raw = getString(key, null);
        if (raw == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static boolean getBoolean(String key, boolean defaultValue) {
        String raw = getString(key, null);
        if (raw == null) {
            return defaultValue;
        }
        return Boolean.parseBoolean(raw);
    }

    public static synchronized void reload() {
        cachedProperties = null;
        load();
    }

    private static Properties load() {
        Properties props = cachedProperties;
        if (props != null) {
            return props;
        }
        synchronized (AppConfig.class) {
            if (cachedProperties != null) {
                return cachedProperties;
            }
            Properties loaded = new Properties();
            String externalPath = System.getProperty(CONFIG_FILE_PROPERTY);
            if (externalPath != null && !externalPath.trim().isEmpty()) {
                try (InputStream in = Files.newInputStream(Paths.get(externalPath.trim()))) {
                    loaded.load(in);
                } catch (IOException | InvalidPathException e) {
                    LOGGER.warning("Gagal membaca config eksternal di " + externalPath + ": " + e.getMessage());
                }
            } else {
                try (InputStream in = AppConfig.class.getResourceAsStream(DEFAULT_CONFIG_RESOURCE)) {
                    if (in != null) {
                        loaded.load(in);
                    }
                } catch (IOException e) {
                    LOGGER.warning("Gagal membaca config.properties dari classpath: " + e.getMessage());
                }
            }
            cachedProperties = loaded;
            return loaded;
        }
    }
}
