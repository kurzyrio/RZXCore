package com.rzx.core.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CooldownManagerTest {

    private CooldownManager cooldownManager;
    private final UUID testUUID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        cooldownManager = new CooldownManager();
    }

    @Test
    void testCooldownFlow() {
        assertFalse(cooldownManager.isOnCooldown(testUUID, "heal"));
        assertEquals(0, cooldownManager.getRemaining(testUUID, "heal"));

        cooldownManager.setCooldown(testUUID, "heal", 5000L);
        assertTrue(cooldownManager.isOnCooldown(testUUID, "heal"));
        assertTrue(cooldownManager.getRemaining(testUUID, "heal") > 0);
        assertTrue(cooldownManager.getRemaining(testUUID, "heal") <= 5000L);

        cooldownManager.clearCooldowns(testUUID);
        assertFalse(cooldownManager.isOnCooldown(testUUID, "heal"));
        assertEquals(0, cooldownManager.getRemaining(testUUID, "heal"));
    }

    @Test
    void testMultipleActions() {
        cooldownManager.setCooldown(testUUID, "action1", 10000L);
        cooldownManager.setCooldown(testUUID, "action2", 20000L);

        assertTrue(cooldownManager.isOnCooldown(testUUID, "action1"));
        assertTrue(cooldownManager.isOnCooldown(testUUID, "action2"));

        UUID otherPlayer = UUID.randomUUID();
        assertFalse(cooldownManager.isOnCooldown(otherPlayer, "action1"));
    }
}
