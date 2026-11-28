package com.rzx.core.event;

import com.rzx.core.data.PlayerData;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Fired when a player's data has finished loading from the database and is cached in memory.
 */
public class PlayerDataLoadedEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final PlayerData playerData;

    public PlayerDataLoadedEvent(@NotNull PlayerData playerData, boolean async) {
        super(async);
        this.playerData = playerData;
    }

    public @NotNull PlayerData getPlayerData() {
        return playerData;
    }

    public @NotNull UUID getUniqueId() {
        return playerData.getUuid();
    }

    public @NotNull String getUsername() {
        return playerData.getUsername();
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
