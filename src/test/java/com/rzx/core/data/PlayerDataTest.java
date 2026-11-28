package com.rzx.core.data;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlayerDataTest {

    private PlayerData playerData;
    private final UUID testUUID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        playerData = new PlayerData(testUUID, "Steve", 1000L, 2000L);
    }

    @Test
    void testBasicProperties() {
        assertEquals(testUUID, playerData.getUuid());
        assertEquals("Steve", playerData.getUsername());
        assertEquals(1000L, playerData.getFirstJoin());
        assertEquals(2000L, playerData.getLastSeen());

        playerData.setUsername("Alex");
        assertEquals("Alex", playerData.getUsername());
        playerData.setLastSeen(3000L);
        assertEquals(3000L, playerData.getLastSeen());
    }

    @Test
    void testExtraDataStringOperations() {
        assertNull(playerData.getExtraData("stats", "level"));
        assertFalse(playerData.hasExtraData("stats", "level"));

        playerData.setExtraData("stats", "level", "50");
        assertTrue(playerData.hasExtraData("stats", "level"));
        assertEquals("50", playerData.getExtraData("stats", "level"));

        playerData.removeExtraData("stats", "level");
        assertNull(playerData.getExtraData("stats", "level"));
        assertFalse(playerData.hasExtraData("stats", "level"));
        assertTrue(playerData.getDeletedExtraKeys().contains("stats\u0000level"));
    }

    @Test
    void testTypedAccessorsWithDefaults() {
        playerData.setExtraData("wallet", "coins", "1500");
        assertEquals(1500, playerData.getInt("wallet", "coins", 0));
        assertEquals(1500L, playerData.getLong("wallet", "coins", 0L));

        playerData.setExtraData("wallet", "ratio", "3.1415");
        assertEquals(3.1415, playerData.getDouble("wallet", "ratio", 1.0), 0.0001);

        playerData.setExtraData("flags", "vip", "true");
        assertTrue(playerData.getBoolean("flags", "vip", false));

        UUID friendId = UUID.randomUUID();
        playerData.setExtraData("social", "best_friend", friendId.toString());
        assertEquals(friendId, playerData.getUUID("social", "best_friend"));

        // Fallbacks on invalid numbers or missing keys
        assertEquals(99, playerData.getInt("wallet", "missing", 99));
        playerData.setExtraData("wallet", "invalid_int", "not_a_number");
        assertEquals(42, playerData.getInt("wallet", "invalid_int", 42));
        assertNull(playerData.getUUID("social", "invalid_uuid"));
    }
}
