package com.rzx.core.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MenuBuilderTest {

    @Test
    void testSizeRoundingAndClamping() {
        // Less than 9 is clamped to 9
        MenuBuilder builder1 = new MenuBuilder("Title", 5);
        assertEquals(9, builder1.build().getSize());

        // Exact multiple of 9 is kept
        MenuBuilder builder2 = new MenuBuilder("Title", 27);
        assertEquals(27, builder2.build().getSize());

        // Non-multiple of 9 is rounded up
        MenuBuilder builder3 = new MenuBuilder("Title", 28);
        assertEquals(36, builder3.build().getSize());

        // Above 54 is clamped to 54
        MenuBuilder builder4 = new MenuBuilder("Title", 64);
        assertEquals(54, builder4.build().getSize());
    }

    @Test
    void testBasicProperties() {
        MenuBuilder builder = new MenuBuilder("My Custom Menu", 27);
        builder.allowBottomInventory(true);
        Menu menu = builder.build();

        assertEquals("My Custom Menu", menu.getTitle());
        assertEquals(27, menu.getSize());
        assertTrue(menu.isAllowBottomInventoryClicks());
        assertEquals(0, menu.getCurrentPage());
        assertEquals(1, menu.getTotalPages());
    }
}
