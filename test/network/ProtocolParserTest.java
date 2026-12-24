package network;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ProtocolParserTest {

    @Test
    void encodeDecodePreservesSpecialCharactersAndEmptyFields() {
        String encoded = ProtocolParser.encodeFields("hello:world|test", "", "Warga Desa", "baris1\nbaris2");
        String[] decoded = ProtocolParser.decodeFields(encoded);

        assertEquals(4, decoded.length);
        assertEquals("hello:world|test", decoded[0]);
        assertEquals("", decoded[1]);
        assertEquals("Warga Desa", decoded[2]);
        assertEquals("baris1\nbaris2", decoded[3]);
    }

    @Test
    void parseRoundTripForStandardAndNewMessageTypes() {
        NetworkMessage original = new NetworkMessage(
            MessageType.ROOM_SETTINGS_UPDATE,
            0, 0, 42,
            "30", "45", "25", "10", "true"
        );
        NetworkMessage parsed = ProtocolParser.parse(original.toLine());

        assertEquals(MessageType.ROOM_SETTINGS_UPDATE, parsed.getType());
        assertEquals(42, parsed.getRequestId());
        assertEquals("30", parsed.getField(0));
        assertEquals("true", parsed.getField(4));

        NetworkMessage ping = ProtocolParser.parse(new NetworkMessage(MessageType.PING, 0, 0, 7).toLine());
        assertEquals(MessageType.PING, ping.getType());
        assertEquals(7, ping.getRequestId());
    }

    @Test
    void parseRejectsInvalidVersionAndOversizedPayloads() {
        assertThrows(IllegalArgumentException.class, () -> ProtocolParser.parse("v2|PING|0|0|0|"));
        assertThrows(IllegalArgumentException.class, () -> ProtocolParser.parse("invalid-line"));
        String huge = "v1|CHAT_SEND|0|0|1|" + "a".repeat(17000);
        assertThrows(IllegalArgumentException.class, () -> ProtocolParser.parse(huge));
    }
}
