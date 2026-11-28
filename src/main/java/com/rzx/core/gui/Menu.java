package com.rzx.core.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Immutable menu snapshot: title, size, items, click handlers, pagination state,
 * close handler, and bottom inventory interaction policy.
 */
public class Menu implements InventoryHolder {

    private final String title;
    private final int size;
    private final Map<Integer, ItemStack> items;
    private final Map<Integer, BiConsumer<Player, ClickType>> clickHandlers;
    private final int currentPage;
    private final int totalPages;
    private final Consumer<Player> closeHandler;
    private final boolean allowBottomInventoryClicks;
    private Inventory inventory;

    Menu(String title, int size, Map<Integer, ItemStack> items,
         Map<Integer, BiConsumer<Player, ClickType>> clickHandlers, int currentPage, int totalPages,
         Consumer<Player> closeHandler, boolean allowBottomInventoryClicks) {
        this.title = title;
        this.size = size;
        this.items = items;
        this.clickHandlers = clickHandlers;
        this.currentPage = currentPage;
        this.totalPages = totalPages;
        this.closeHandler = closeHandler;
        this.allowBottomInventoryClicks = allowBottomInventoryClicks;
    }

    /** Opens this menu for the given player. */
    public void open(Player player) {
        this.inventory = Bukkit.createInventory(this, size, Component.text(title));
        for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
            if (entry.getKey() < size) {
                inventory.setItem(entry.getKey(), entry.getValue());
            }
        }
        MenuListener.registerMenu(player.getUniqueId(), this);
        player.openInventory(inventory);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /** Dispatches a click to the registered handler for the given slot. */
    public void handleClick(Player player, int slot, ClickType clickType) {
        BiConsumer<Player, ClickType> handler = clickHandlers.get(slot);
        if (handler != null) {
            handler.accept(player, clickType);
        }
    }

    /**
     * Updates an item dynamically in the active inventory without resetting the cursor.
     */
    public void updateItem(int slot, ItemStack item) {
        if (slot >= 0 && slot < size) {
            items.put(slot, item);
            if (inventory != null) {
                inventory.setItem(slot, item);
            }
        }
    }

    /** Dispatches the close event to the registered close callback. */
    public void handleClose(Player player) {
        if (closeHandler != null) {
            closeHandler.accept(player);
        }
    }

    public String getTitle() { return title; }
    public int getSize() { return size; }
    public int getCurrentPage() { return currentPage; }
    public int getTotalPages() { return totalPages; }
    public boolean isAllowBottomInventoryClicks() { return allowBottomInventoryClicks; }
}
