package com.rzx.core.data;

import com.rzx.core.event.PlayerDataLoadedEvent;
import com.rzx.core.storage.DatabaseManager;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.plugin.Plugin;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Manages player data with an in-memory cache backed by asynchronous database I/O.
 * Supports auto-saving, dirty tracking, offline player data lookup, and atomic transaction updates.
 */
public class PlayerDataService {

    private final Plugin plugin;
    private final DatabaseManager databaseManager;
    private final ConcurrentHashMap<UUID, PlayerData> cache = new ConcurrentHashMap<>();
    private final Set<UUID> dirtyPlayers = ConcurrentHashMap.newKeySet();
    private ScheduledTask autoSaveTask = null;

    public PlayerDataService(Plugin plugin, DatabaseManager databaseManager) {
        this.plugin = plugin;
        this.databaseManager = databaseManager;
    }

    /** Creates the required database tables if they don't exist. */
    public void initialize() {
        try (Connection conn = databaseManager.getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.execute("CREATE TABLE IF NOT EXISTS player_data ("
                    + "uuid VARCHAR(36) PRIMARY KEY, "
                    + "username VARCHAR(16) NOT NULL, "
                    + "first_join BIGINT NOT NULL, "
                    + "last_seen BIGINT NOT NULL"
                    + ")");

            stmt.execute("CREATE TABLE IF NOT EXISTS player_data_extra ("
                    + "uuid VARCHAR(36) NOT NULL, "
                    + "namespace VARCHAR(64) NOT NULL, "
                    + "data_key VARCHAR(128) NOT NULL, "
                    + "data_value TEXT, "
                    + "PRIMARY KEY (uuid, namespace, data_key)"
                    + ")");
        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to initialize database tables: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Starts the periodic auto-save task for dirty players.
     *
     * @param intervalMinutes interval in minutes between auto-saves
     */
    public void startAutoSaveTask(long intervalMinutes) {
        stopAutoSaveTask();
        if (intervalMinutes <= 0) return;

        autoSaveTask = plugin.getServer().getAsyncScheduler().runAtFixedRate(
                plugin,
                task -> autoSaveDirtyPlayers(),
                intervalMinutes,
                intervalMinutes,
                TimeUnit.MINUTES
        );
        plugin.getLogger().info("Started periodic player data auto-save (every " + intervalMinutes + " minutes).");
    }

    /** Stops the periodic auto-save task if running. */
    public void stopAutoSaveTask() {
        if (autoSaveTask != null) {
            autoSaveTask.cancel();
            autoSaveTask = null;
        }
    }

    /** Saves all currently dirty cached players asynchronously. */
    public void autoSaveDirtyPlayers() {
        List<UUID> dirtyList = new ArrayList<>(dirtyPlayers);
        if (dirtyList.isEmpty()) return;

        int savedCount = 0;
        for (UUID uuid : dirtyList) {
            if (dirtyPlayers.contains(uuid)) {
                performSave(uuid);
                savedCount++;
            }
        }
        if (savedCount > 0) {
            plugin.getLogger().fine("Auto-saved " + savedCount + " dirty player record(s).");
        }
    }

    /**
     * Loads a player's data from the database asynchronously and caches it.
     * Fires {@link PlayerDataLoadedEvent} when loaded.
     *
     * @return CompletableFuture resolving with the loaded PlayerData
     */
    public CompletableFuture<PlayerData> loadPlayer(UUID uuid, String username) {
        CompletableFuture<PlayerData> future = new CompletableFuture<>();
        plugin.getServer().getAsyncScheduler().runNow(plugin, task -> {
            try (Connection conn = databaseManager.getConnection()) {
                PlayerData playerData = queryPlayerData(conn, uuid);

                if (playerData != null) {
                    loadExtraData(conn, playerData);
                    playerData.setUsername(username);
                    playerData.setLastSeen(System.currentTimeMillis());
                    dirtyPlayers.add(uuid);
                } else {
                    long now = System.currentTimeMillis();
                    playerData = new PlayerData(uuid, username, now, now);
                    dirtyPlayers.add(uuid);
                }

                cache.put(uuid, playerData);
                final PlayerData finalData = playerData;

                // Fire event on main thread or async
                plugin.getServer().getGlobalRegionScheduler().run(plugin, t -> {
                    plugin.getServer().getPluginManager().callEvent(new PlayerDataLoadedEvent(finalData, false));
                });

                future.complete(playerData);
            } catch (SQLException e) {
                plugin.getLogger().severe("Failed to load player data for " + uuid + ": " + e.getMessage());
                e.printStackTrace();
                future.completeExceptionally(e);
            }
        });
        return future;
    }

    /**
     * Retrieves player data from cache if present; otherwise fetches it from the database asynchronously.
     * Useful for accessing data of offline players.
     */
    public CompletableFuture<PlayerData> getOrLoadPlayerData(UUID uuid) {
        PlayerData cached = cache.get(uuid);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }

        CompletableFuture<PlayerData> future = new CompletableFuture<>();
        plugin.getServer().getAsyncScheduler().runNow(plugin, task -> {
            try (Connection conn = databaseManager.getConnection()) {
                PlayerData data = queryPlayerData(conn, uuid);
                if (data != null) {
                    loadExtraData(conn, data);
                    cache.put(uuid, data);
                }
                future.complete(data);
            } catch (SQLException e) {
                plugin.getLogger().severe("Failed to query offline player data for " + uuid + ": " + e.getMessage());
                future.completeExceptionally(e);
            }
        });
        return future;
    }

    private PlayerData queryPlayerData(Connection conn, UUID uuid) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT * FROM player_data WHERE uuid = ?")) {
            stmt.setString(1, uuid.toString());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new PlayerData(
                            uuid,
                            rs.getString("username"),
                            rs.getLong("first_join"),
                            rs.getLong("last_seen")
                    );
                }
            }
        }
        return null;
    }

    private void loadExtraData(Connection conn, PlayerData playerData) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT namespace, data_key, data_value FROM player_data_extra WHERE uuid = ?")) {
            stmt.setString(1, playerData.getUuid().toString());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    playerData.setExtraData(
                            rs.getString("namespace"),
                            rs.getString("data_key"),
                            rs.getString("data_value")
                    );
                }
            }
        }
    }

    /** Saves a single player's data asynchronously. */
    public CompletableFuture<Void> savePlayer(UUID uuid) {
        CompletableFuture<Void> future = new CompletableFuture<>();
        plugin.getServer().getAsyncScheduler().runNow(plugin, task -> {
            try {
                performSave(uuid);
                future.complete(null);
            } catch (Exception e) {
                future.completeExceptionally(e);
            }
        });
        return future;
    }

    /** Saves ALL cached player data synchronously (for server shutdown). */
    public void saveAllPlayers() {
        for (UUID uuid : cache.keySet()) {
            performSave(uuid);
        }
    }

    private void performSave(UUID uuid) {
        PlayerData data = cache.get(uuid);
        if (data == null) return;
        if (!dirtyPlayers.contains(uuid)) return;

        // Remove from dirty set first so concurrent modifications re-mark it as dirty
        dirtyPlayers.remove(uuid);

        try (Connection conn = databaseManager.getConnection()) {
            boolean autoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                // 1. Upsert player_data
                try (PreparedStatement update = conn.prepareStatement(
                        "UPDATE player_data SET username = ?, last_seen = ? WHERE uuid = ?")) {
                    update.setString(1, data.getUsername());
                    update.setLong(2, data.getLastSeen());
                    update.setString(3, uuid.toString());
                    int affected = update.executeUpdate();

                    if (affected == 0) {
                        try (PreparedStatement insert = conn.prepareStatement(
                                "INSERT INTO player_data (uuid, username, first_join, last_seen) VALUES (?, ?, ?, ?)")) {
                            insert.setString(1, uuid.toString());
                            insert.setString(2, data.getUsername());
                            insert.setLong(3, data.getFirstJoin());
                            insert.setLong(4, data.getLastSeen());
                            insert.executeUpdate();
                        }
                    }
                }

                // 2. Process deletions from player_data_extra
                Set<String> deletedKeys = data.getDeletedExtraKeys();
                if (!deletedKeys.isEmpty()) {
                    try (PreparedStatement del = conn.prepareStatement(
                            "DELETE FROM player_data_extra WHERE uuid = ? AND namespace = ? AND data_key = ?")) {
                        for (String compoundKey : deletedKeys) {
                            String[] parts = compoundKey.split("\u0000", 2);
                            if (parts.length == 2) {
                                del.setString(1, uuid.toString());
                                del.setString(2, parts[0]);
                                del.setString(3, parts[1]);
                                del.addBatch();
                            }
                        }
                        del.executeBatch();
                    }
                    deletedKeys.clear();
                }

                // 3. Upsert extra data
                for (Map.Entry<String, Map<String, String>> nsEntry : data.getAllExtraData().entrySet()) {
                    String namespace = nsEntry.getKey();
                    for (Map.Entry<String, String> dataEntry : nsEntry.getValue().entrySet()) {
                        String dataKey = dataEntry.getKey();
                        String dataValue = dataEntry.getValue();

                        try (PreparedStatement update = conn.prepareStatement(
                                "UPDATE player_data_extra SET data_value = ? WHERE uuid = ? AND namespace = ? AND data_key = ?")) {
                            update.setString(1, dataValue);
                            update.setString(2, uuid.toString());
                            update.setString(3, namespace);
                            update.setString(4, dataKey);
                            int affected = update.executeUpdate();

                            if (affected == 0) {
                                try (PreparedStatement insert = conn.prepareStatement(
                                        "INSERT INTO player_data_extra (uuid, namespace, data_key, data_value) VALUES (?, ?, ?, ?)")) {
                                    insert.setString(1, uuid.toString());
                                    insert.setString(2, namespace);
                                    insert.setString(3, dataKey);
                                    insert.setString(4, dataValue);
                                    insert.executeUpdate();
                                }
                            }
                        }
                    }
                }

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                dirtyPlayers.add(uuid); // Re-flag dirty on failure
                throw e;
            } finally {
                conn.setAutoCommit(autoCommit);
            }

        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to save player data for " + uuid + ": " + e.getMessage());
            e.printStackTrace();
        }
    }

    /** Saves player data async and removes from cache on quit. */
    public void handlePlayerQuit(UUID uuid) {
        plugin.getServer().getAsyncScheduler().runNow(plugin, task -> {
            performSave(uuid);
            cache.remove(uuid);
        });
    }

    /** Gets cached player data (may be null if not yet loaded). */
    public PlayerData getPlayerData(UUID uuid) {
        return cache.get(uuid);
    }

    /** Gets a specific extra data value for a player. */
    public String getExtraData(UUID uuid, String namespace, String key) {
        PlayerData data = cache.get(uuid);
        return data != null ? data.getExtraData(namespace, key) : null;
    }

    public int getInt(UUID uuid, String namespace, String key, int defaultValue) {
        PlayerData data = cache.get(uuid);
        return data != null ? data.getInt(namespace, key, defaultValue) : defaultValue;
    }

    public long getLong(UUID uuid, String namespace, String key, long defaultValue) {
        PlayerData data = cache.get(uuid);
        return data != null ? data.getLong(namespace, key, defaultValue) : defaultValue;
    }

    public double getDouble(UUID uuid, String namespace, String key, double defaultValue) {
        PlayerData data = cache.get(uuid);
        return data != null ? data.getDouble(namespace, key, defaultValue) : defaultValue;
    }

    public boolean getBoolean(UUID uuid, String namespace, String key, boolean defaultValue) {
        PlayerData data = cache.get(uuid);
        return data != null ? data.getBoolean(namespace, key, defaultValue) : defaultValue;
    }

    public UUID getUUID(UUID uuid, String namespace, String key) {
        PlayerData data = cache.get(uuid);
        return data != null ? data.getUUID(namespace, key) : null;
    }

    public boolean hasExtraData(UUID uuid, String namespace, String key) {
        PlayerData data = cache.get(uuid);
        return data != null && data.hasExtraData(namespace, key);
    }

    /** Sets extra data and marks the player as dirty. */
    public void setExtraData(UUID uuid, String namespace, String key, Object value) {
        PlayerData data = cache.get(uuid);
        if (data != null) {
            data.setExtraData(namespace, key, String.valueOf(value));
            dirtyPlayers.add(uuid);
        }
    }

    /** Removes extra data and marks the player as dirty for persistence. */
    public void removeExtraData(UUID uuid, String namespace, String key) {
        PlayerData data = cache.get(uuid);
        if (data != null) {
            data.removeExtraData(namespace, key);
            dirtyPlayers.add(uuid);
        }
    }

    /** Returns the count of cached players currently held in memory. */
    public int getCachedPlayerCount() {
        return cache.size();
    }

    /** Returns the count of players with pending unsaved modifications. */
    public int getDirtyPlayerCount() {
        return dirtyPlayers.size();
    }
}
