package dao;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DatabaseManagerPoolTest {

    @AfterEach
    void tearDown() {
        DatabaseManager.resetDefaults();
    }

    private static Connection createStubConnection(AtomicInteger closeCalls) {
        AtomicBoolean closed = new AtomicBoolean(false);
        AtomicBoolean autoCommit = new AtomicBoolean(true);
        return (Connection) Proxy.newProxyInstance(
            Connection.class.getClassLoader(),
            new Class<?>[] { Connection.class },
            (proxy, method, args) -> {
                String name = method.getName();
                if ("close".equals(name)) {
                    closed.set(true);
                    closeCalls.incrementAndGet();
                    return null;
                }
                if ("isClosed".equals(name)) {
                    return closed.get();
                }
                if ("isValid".equals(name)) {
                    return !closed.get();
                }
                if ("getAutoCommit".equals(name)) {
                    return autoCommit.get();
                }
                if ("setAutoCommit".equals(name)) {
                    autoCommit.set((Boolean) args[0]);
                    return null;
                }
                if ("rollback".equals(name)) {
                    return null;
                }
                return null;
            }
        );
    }

    @Test
    void reusesPooledConnectionAndResetsAutoCommit() throws Exception {
        AtomicInteger createdCount = new AtomicInteger();
        AtomicInteger closedCount = new AtomicInteger();

        DatabaseManager.configureForTesting(
            "jdbc:stub://test",
            "user",
            "pass",
            2,
            60_000L,
            (url, u, p) -> {
                createdCount.incrementAndGet();
                return createStubConnection(closedCount);
            }
        );

        try (Connection c1 = DatabaseManager.getConnection()) {
            c1.setAutoCommit(false);
            assertEquals(1, DatabaseManager.getActiveConnectionCount());
        }
        assertEquals(0, DatabaseManager.getActiveConnectionCount());
        assertEquals(1, DatabaseManager.getIdlePoolSize());
        assertEquals(1, createdCount.get());
        assertEquals(0, closedCount.get());

        try (Connection c2 = DatabaseManager.getConnection()) {
            assertTrue(c2.getAutoCommit(), "AutoCommit harus kembali true saat dipinjam lagi dari pool.");
        }
        assertEquals(1, createdCount.get(), "Koneksi dari pool harus dipakai ulang.");

        DatabaseManager.shutdownPool();
        assertEquals(0, DatabaseManager.getIdlePoolSize());
        assertEquals(1, closedCount.get());
    }
}
