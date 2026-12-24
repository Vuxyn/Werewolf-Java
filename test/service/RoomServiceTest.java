package service;

import static org.junit.jupiter.api.Assertions.*;

import model.Player;
import model.Room;
import model.RoomSettings;
import model.enums.RoomStatus;
import org.junit.jupiter.api.Test;

class RoomServiceTest {

    @Test
    void supportsMultipleConcurrentRooms() {
        RoomService service = new RoomService();
        Player host1 = new Player(1, null, "Host1", false);
        Player host2 = new Player(2, null, "Host2", false);

        Room room1 = service.createRoom(host1);
        Room room2 = service.createRoom(host2);

        assertNotNull(room1);
        assertNotNull(room2);
        assertNotEquals(room1.getRoomCode(), room2.getRoomCode());
        assertEquals(2, service.getRooms().size());
    }

    @Test
    void hostMigrationOccursWhenHostLeavesOrDisconnects() {
        RoomService service = new RoomService();
        Player host = new Player(1, null, "Host", false);
        Player guest1 = new Player(2, null, "Guest1", false);
        Player guest2 = new Player(3, null, "Guest2", false);

        Room room = service.createRoom(host);
        assertNotNull(service.joinRoom(room.getRoomCode(), guest1));
        assertNotNull(service.joinRoom(room.getRoomCode(), guest2));

        assertTrue(service.leaveRoom(host));
        assertEquals(RoomStatus.WAITING, room.getStatus());
        assertEquals(guest1.getId(), room.getHostPlayerId());
        assertTrue(guest1.isHost());
        assertEquals(2, room.getPlayerCount());

        service.handleDisconnect(guest1);
        assertEquals(RoomStatus.WAITING, room.getStatus());
        assertEquals(guest2.getId(), room.getHostPlayerId());
        assertTrue(guest2.isHost());
    }

    @Test
    void roomClosesWhenLastHumanLeavesEvenWithBots() {
        RoomService service = new RoomService();
        Player host = new Player(1, null, "Host", false);
        Room room = service.createRoom(host);
        Player bot = new Player(2, null, "[Bot] Arka", false, true);

        assertTrue(service.addBot(host, bot));
        assertEquals(1, room.getBotCount());

        assertTrue(service.leaveRoom(host));
        assertEquals(RoomStatus.CLOSED, room.getStatus());
        assertTrue(service.getRooms().isEmpty());
    }

    @Test
    void hostCanUpdateRoomSettingsAndManageBots() {
        RoomService service = new RoomService();
        Player host = new Player(1, null, "Host", false);
        Player guest = new Player(2, null, "Guest", false);
        Room room = service.createRoom(host);
        service.joinRoom(room.getRoomCode(), guest);

        RoomSettings updated = new RoomSettings(30, 45, 25, 8, false);
        assertFalse(service.updateSettings(guest, updated), "Non-host tidak boleh ubah pengaturan.");
        assertTrue(service.updateSettings(host, updated));
        assertEquals(30, room.getSettings().getNightDurationSeconds());
        assertEquals(8, room.getMaxPlayers());

        Player bot = new Player(3, null, "[Bot] Bima", false, true);
        assertTrue(service.addBot(host, bot));
        assertEquals(1, room.getBotCount());
        assertNotNull(service.removeBot(host));
        assertEquals(0, room.getBotCount());
    }
}
