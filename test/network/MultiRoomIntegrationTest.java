package network;

import static org.junit.jupiter.api.Assertions.*;

import dao.contracts.PlayerDao;
import java.io.IOException;
import java.net.ServerSocket;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import model.PlayerAccount;
import model.enums.AccountStatus;
import org.junit.jupiter.api.Test;
import service.AccountService;
import service.ChatService;
import service.GameEngine;
import service.RoomService;
import util.PasswordUtil;

class MultiRoomIntegrationTest {

    private static int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static final class InMemoryPlayerDao implements PlayerDao {
        private final Map<String, PlayerAccount> byUsername = new ConcurrentHashMap<>();
        private final AtomicInteger idSeq = new AtomicInteger(1);

        void seed(String username, String displayName, String password) {
            byte[] salt = PasswordUtil.generateSalt();
            byte[] hash = PasswordUtil.hashPassword(password.toCharArray(), salt);
            int id = idSeq.getAndIncrement();
            byUsername.put(username, new PlayerAccount(id, username, displayName, hash, salt, AccountStatus.ACTIVE, null));
        }

        @Override
        public boolean insert(PlayerAccount account) {
            return false;
        }

        @Override
        public PlayerAccount findById(int accountId) {
            for (PlayerAccount acc : byUsername.values()) {
                if (acc.getId() == accountId) {
                    return cloneAccount(acc);
                }
            }
            return null;
        }

        @Override
        public ArrayList<PlayerAccount> findAll() {
            return new ArrayList<>(byUsername.values());
        }

        @Override
        public boolean update(PlayerAccount account) {
            return false;
        }

        @Override
        public boolean delete(int accountId) {
            return false;
        }

        @Override
        public PlayerAccount findByUsername(String username) throws SQLException {
            PlayerAccount acc = byUsername.get(username);
            return acc == null ? null : cloneAccount(acc);
        }

        @Override
        public boolean updateStatus(int accountId, AccountStatus status) {
            return false;
        }

        private static PlayerAccount cloneAccount(PlayerAccount src) {
            return new PlayerAccount(
                src.getId(),
                src.getUsername(),
                src.getDisplayName(),
                src.getPasswordHash(),
                src.getPasswordSalt(),
                src.getStatus(),
                src.getCreatedAt()
            );
        }
    }

    private static NetworkMessage awaitType(BlockingQueue<NetworkMessage> queue, MessageType type) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000L;
        while (System.currentTimeMillis() < deadline) {
            NetworkMessage msg = queue.poll(200, TimeUnit.MILLISECONDS);
            if (msg != null && msg.getType() == type) {
                return msg;
            }
        }
        fail("Timeout menunggu pesan tipe " + type);
        return null;
    }

    @Test
    void multiRoomCreationRoomSettingsAndBotMatchStartWorkOverTcp() throws Exception {
        InMemoryPlayerDao dao = new InMemoryPlayerDao();
        dao.seed("alice", "Alice", "secret123");
        dao.seed("bob", "Bob", "secret123");

        AccountService accountService = new AccountService(dao);
        RoomService roomService = new RoomService();
        GameEngine templateEngine = new GameEngine(null, new ChatService(), null);
        GameServer server = new GameServer(accountService, roomService, templateEngine);

        int port = findFreePort();
        server.startServer(port);

        GameClient c1 = new GameClient();
        GameClient c2 = new GameClient();
        BlockingQueue<NetworkMessage> q1 = new LinkedBlockingQueue<>();
        BlockingQueue<NetworkMessage> q2 = new LinkedBlockingQueue<>();
        c1.setListener(new GameClientListener() {
            @Override public void onMessage(NetworkMessage message) { q1.offer(message); }
            @Override public void onDisconnected(String reason) { }
        });
        c2.setListener(new GameClientListener() {
            @Override public void onMessage(NetworkMessage message) { q2.offer(message); }
            @Override public void onDisconnected(String reason) { }
        });

        try {
            c1.connect("127.0.0.1", port);
            c2.connect("127.0.0.1", port);

            c1.send(new NetworkMessage(MessageType.AUTH_LOGIN, 0, 0, 1, "alice", "secret123"));
            c2.send(new NetworkMessage(MessageType.AUTH_LOGIN, 0, 0, 1, "bob", "secret123"));
            assertNotNull(awaitType(q1, MessageType.AUTH_OK));
            assertNotNull(awaitType(q2, MessageType.AUTH_OK));

            // Kedua pemain membuat room terpisah secara bersamaan (Multi-Room).
            c1.send(new NetworkMessage(MessageType.CREATE_ROOM, 0, 0, 2));
            c2.send(new NetworkMessage(MessageType.CREATE_ROOM, 0, 0, 2));
            NetworkMessage r1 = awaitType(q1, MessageType.ROOM_CREATED);
            NetworkMessage r2 = awaitType(q2, MessageType.ROOM_CREATED);
            assertNotEquals(r1.getField(0), r2.getField(0));
            assertEquals(2, server.getActiveRoomRuntimeCount());

            // Tunggu ROOM_SETTINGS_UPDATED awal dari CREATE_ROOM selesai diterima.
            NetworkMessage initialSettings = awaitType(q1, MessageType.ROOM_SETTINGS_UPDATED);
            assertEquals("45", initialSettings.getField(0));

            // Alice mengubah pengaturan room dan menambah 5 bot lalu memulai pertandingan.
            c1.send(new NetworkMessage(MessageType.ROOM_SETTINGS_UPDATE, 0, 0, 3, "20", "25", "20", "8", "true"));
            NetworkMessage settings = awaitType(q1, MessageType.ROOM_SETTINGS_UPDATED);
            assertEquals("20", settings.getField(0));
            assertEquals("8", settings.getField(3));

            for (int i = 0; i < 5; i++) {
                c1.send(new NetworkMessage(MessageType.ADD_BOT, 0, 0, 10 + i));
            }
            // Tunggu hingga bot ke-5 tercatat di ROOM_SETTINGS_UPDATED.
            boolean fiveBots = false;
            long deadline = System.currentTimeMillis() + 4000L;
            while (System.currentTimeMillis() < deadline) {
                NetworkMessage msg = q1.poll(200, TimeUnit.MILLISECONDS);
                if (msg != null && msg.getType() == MessageType.ROOM_SETTINGS_UPDATED && "5".equals(msg.getField(5))) {
                    fiveBots = true;
                    break;
                }
            }
            assertTrue(fiveBots, "Room Alice harus memiliki 5 bot.");

            c1.send(new NetworkMessage(MessageType.START_MATCH, 0, 0, 30));
            assertNotNull(awaitType(q1, MessageType.ROLE_ASSIGNED));
            NetworkMessage phase = awaitType(q1, MessageType.PHASE_CHANGED);
            assertEquals("NIGHT", phase.getField(0));

            // Uji Reconnect: Alice disconnect saat match aktif lalu login lagi dalam grace period.
            c1.disconnect();
            Thread.sleep(250);

            GameClient c1Reconnect = new GameClient();
            BlockingQueue<NetworkMessage> q1Re = new LinkedBlockingQueue<>();
            c1Reconnect.setListener(new GameClientListener() {
                @Override public void onMessage(NetworkMessage message) { q1Re.offer(message); }
                @Override public void onDisconnected(String reason) { }
            });
            try {
                c1Reconnect.connect("127.0.0.1", port);
                c1Reconnect.send(new NetworkMessage(MessageType.AUTH_LOGIN, 0, 0, 1, "alice", "secret123"));
                assertNotNull(awaitType(q1Re, MessageType.AUTH_OK));
                assertNotNull(awaitType(q1Re, MessageType.ROLE_ASSIGNED));
                assertNotNull(awaitType(q1Re, MessageType.PHASE_CHANGED));
            } finally {
                c1Reconnect.disconnect();
            }
        } finally {
            c1.disconnect();
            c2.disconnect();
            server.stopServer();
        }
    }
}
