package dao;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;
import util.AppLogger;

public final class DatabaseManager {
    private static final String CONFIG_PROPERTY = "werewolf.db.config";
    private static final String DEFAULT_CONFIG_RESOURCE = "/db.properties";
    private static final int DEFAULT_MAX_POOL_SIZE = 10;
    private static final long DEFAULT_IDLE_TIMEOUT_MS = 300_000L;
    private static final Logger LOGGER = AppLogger.getLogger(DatabaseManager.class);

    private static final Object POOL_LOCK = new Object();
    private static final Deque<PooledEntry> IDLE_POOL = new ArrayDeque<>();

    private static volatile DbConfig cachedConfig;
    private static volatile ConnectionFactory connectionFactory = DriverManager::getConnection;
    private static int activeConnections;

    @FunctionalInterface
    public interface ConnectionFactory {
        Connection create(String url, String username, String password) throws SQLException;
    }

    private DatabaseManager() {
    }

    public static Connection getConnection() throws SQLException {
        DbConfig config = getConfig();
        long now = System.currentTimeMillis();

        while (true) {
            PooledEntry candidate = null;
            synchronized (POOL_LOCK) {
                while (!IDLE_POOL.isEmpty()) {
                    PooledEntry entry = IDLE_POOL.pollFirst();
                    if (now - entry.lastUsedMillis > config.idleTimeoutMs) {
                        closeQuietly(entry.connection);
                        continue;
                    }
                    candidate = entry;
                    activeConnections++;
                    break;
                }
            }

            if (candidate == null) {
                break;
            }

            if (isConnectionHealthy(candidate.connection)) {
                return wrapConnection(candidate.connection, config);
            }

            synchronized (POOL_LOCK) {
                activeConnections = Math.max(0, activeConnections - 1);
            }
            closeQuietly(candidate.connection);
        }

        Connection physical = connectionFactory.create(config.url, config.username, config.password);
        synchronized (POOL_LOCK) {
            activeConnections++;
        }
        return wrapConnection(physical, config);
    }

    public static void shutdownPool() {
        synchronized (POOL_LOCK) {
            while (!IDLE_POOL.isEmpty()) {
                closeQuietly(IDLE_POOL.pollFirst().connection);
            }
            activeConnections = 0;
        }
    }

    public static void reloadConfig() {
        synchronized (POOL_LOCK) {
            cachedConfig = null;
        }
        shutdownPool();
    }

    public static void configureForTesting(
            String url,
            String username,
            String password,
            int maxPoolSize,
            long idleTimeoutMs,
            ConnectionFactory factory
    ) {
        shutdownPool();
        synchronized (POOL_LOCK) {
            cachedConfig = new DbConfig(
                url,
                username,
                password,
                Math.max(1, maxPoolSize),
                Math.max(1000L, idleTimeoutMs)
            );
            connectionFactory = factory == null ? DriverManager::getConnection : factory;
        }
    }

    public static void resetDefaults() {
        shutdownPool();
        synchronized (POOL_LOCK) {
            cachedConfig = null;
            connectionFactory = DriverManager::getConnection;
        }
    }

    public static int getIdlePoolSize() {
        synchronized (POOL_LOCK) {
            return IDLE_POOL.size();
        }
    }

    public static int getActiveConnectionCount() {
        synchronized (POOL_LOCK) {
            return activeConnections;
        }
    }

    private static Connection wrapConnection(Connection physical, DbConfig config) {
        return (Connection) Proxy.newProxyInstance(
            Connection.class.getClassLoader(),
            new Class<?>[] { Connection.class },
            new PooledConnectionHandler(physical, config)
        );
    }

    private static void returnToPool(Connection physical, DbConfig config) {
        boolean shouldClose = false;
        try {
            if (physical.isClosed()) {
                shouldClose = true;
            } else {
                if (!physical.getAutoCommit()) {
                    try {
                        physical.rollback();
                    } catch (SQLException ignored) {
                        // Rollback gagal, koneksi akan ditutup.
                        shouldClose = true;
                    }
                    if (!shouldClose) {
                        physical.setAutoCommit(true);
                    }
                }
            }
        } catch (SQLException e) {
            shouldClose = true;
        }

        synchronized (POOL_LOCK) {
            activeConnections = Math.max(0, activeConnections - 1);
            if (!shouldClose && cachedConfig == config && IDLE_POOL.size() < config.maxPoolSize) {
                IDLE_POOL.offerFirst(new PooledEntry(physical, System.currentTimeMillis()));
                return;
            }
        }
        closeQuietly(physical);
    }

    private static boolean isConnectionHealthy(Connection connection) {
        try {
            return connection != null && !connection.isClosed() && connection.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    private static void closeQuietly(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException e) {
            LOGGER.fine("Gagal menutup koneksi DB: " + e.getMessage());
        }
    }

    private static DbConfig getConfig() throws SQLException {
        DbConfig config = cachedConfig;
        if (config != null) {
            return config;
        }
        synchronized (POOL_LOCK) {
            if (cachedConfig != null) {
                return cachedConfig;
            }
            Properties properties = loadProperties();
            String url = requiredProperty(properties, "db.url");
            String username = optionalProperty(properties, "db.user");
            if (username == null || username.trim().isEmpty()) {
                username = requiredProperty(properties, "db.username");
            } else {
                username = username.trim();
            }
            String password = properties.getProperty("db.password", "");
            int maxPoolSize = parseIntProperty(properties, "db.pool.maxSize", DEFAULT_MAX_POOL_SIZE);
            long idleTimeoutSeconds = parseIntProperty(
                properties,
                "db.pool.idleTimeoutSeconds",
                (int) (DEFAULT_IDLE_TIMEOUT_MS / 1000L)
            );
            cachedConfig = new DbConfig(
                url,
                username,
                password,
                Math.max(1, maxPoolSize),
                Math.max(10_000L, idleTimeoutSeconds * 1000L)
            );
            return cachedConfig;
        }
    }

    private static Properties loadProperties() throws SQLException {
        Properties properties = new Properties();
        String configuredPath = System.getProperty(CONFIG_PROPERTY);

        if (configuredPath != null && !configuredPath.trim().isEmpty()) {
            try (InputStream input = Files.newInputStream(Paths.get(configuredPath))) {
                properties.load(input);
                return properties;
            } catch (IOException | InvalidPathException e) {
                throw new SQLException("Unable to read database configuration at " + configuredPath + ".", e);
            }
        }

        try (InputStream input = DatabaseManager.class.getResourceAsStream(DEFAULT_CONFIG_RESOURCE)) {
            if (input == null) {
                throw new SQLException(
                    "Database configuration is missing. Copy resources/db.properties.example "
                        + "to resources/db.properties, or set -D" + CONFIG_PROPERTY + ".");
            }
            properties.load(input);
            return properties;
        } catch (IOException e) {
            throw new SQLException("Unable to read database configuration from the classpath.", e);
        }
    }

    private static String optionalProperty(Properties properties, String key) {
        return properties.getProperty(key);
    }

    private static String requiredProperty(Properties properties, String key) throws SQLException {
        String value = properties.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            throw new SQLException("Missing required database configuration property: " + key + ".");
        }
        return value.trim();
    }

    private static int parseIntProperty(Properties properties, String key, int defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static final class DbConfig {
        private final String url;
        private final String username;
        private final String password;
        private final int maxPoolSize;
        private final long idleTimeoutMs;

        private DbConfig(String url, String username, String password, int maxPoolSize, long idleTimeoutMs) {
            this.url = url;
            this.username = username;
            this.password = password;
            this.maxPoolSize = maxPoolSize;
            this.idleTimeoutMs = idleTimeoutMs;
        }
    }

    private static final class PooledEntry {
        private final Connection connection;
        private final long lastUsedMillis;

        private PooledEntry(Connection connection, long lastUsedMillis) {
            this.connection = connection;
            this.lastUsedMillis = lastUsedMillis;
        }
    }

    private static final class PooledConnectionHandler implements InvocationHandler {
        private final Connection physical;
        private final DbConfig config;
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private PooledConnectionHandler(Connection physical, DbConfig config) {
            this.physical = physical;
            this.config = config;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if ("close".equals(name) && method.getParameterCount() == 0) {
                if (closed.compareAndSet(false, true)) {
                    returnToPool(physical, config);
                }
                return null;
            }
            if ("isClosed".equals(name) && method.getParameterCount() == 0) {
                return closed.get() || physical.isClosed();
            }
            if (closed.get()) {
                throw new SQLException("Koneksi database sudah ditutup.");
            }
            try {
                return method.invoke(physical, args);
            } catch (InvocationTargetException e) {
                throw e.getTargetException();
            }
        }
    }
}
