package com.rzx.core.data;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds per-player data in a thread-safe structure.
 * <p>
 * Timestamps ({@code firstJoin}, {@code lastSeen}) are stored as epoch milliseconds.
 * Extra data is stored as a two-level map: namespace &rarr; key &rarr; serialized value.
 */
public class PlayerData {

    private final UUID uuid;
    private String username;
    private final long firstJoin;
    private long lastSeen;
    private final Map<String, Map<String, String>> extraData;
    private final Set<String> deletedExtraKeys;

    public PlayerData(UUID uuid, String username, long firstJoin, long lastSeen) {
        this.uuid = uuid;
        this.username = username;
        this.firstJoin = firstJoin;
        this.lastSeen = lastSeen;
        this.extraData = new ConcurrentHashMap<>();
        this.deletedExtraKeys = ConcurrentHashMap.newKeySet();
    }

    public UUID getUuid() { return uuid; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public long getFirstJoin() { return firstJoin; }
    public long getLastSeen() { return lastSeen; }
    public void setLastSeen(long lastSeen) { this.lastSeen = lastSeen; }

    public String getExtraData(String namespace, String key) {
        Map<String, String> ns = extraData.get(namespace);
        return ns != null ? ns.get(key) : null;
    }

    public int getInt(String namespace, String key, int defaultValue) {
        String val = getExtraData(namespace, key);
        if (val == null) return defaultValue;
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public long getLong(String namespace, String key, long defaultValue) {
        String val = getExtraData(namespace, key);
        if (val == null) return defaultValue;
        try {
            return Long.parseLong(val);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public double getDouble(String namespace, String key, double defaultValue) {
        String val = getExtraData(namespace, key);
        if (val == null) return defaultValue;
        try {
            return Double.parseDouble(val);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public boolean getBoolean(String namespace, String key, boolean defaultValue) {
        String val = getExtraData(namespace, key);
        if (val == null) return defaultValue;
        return Boolean.parseBoolean(val);
    }

    public UUID getUUID(String namespace, String key) {
        String val = getExtraData(namespace, key);
        if (val == null) return null;
        try {
            return UUID.fromString(val);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public boolean hasExtraData(String namespace, String key) {
        Map<String, String> ns = extraData.get(namespace);
        return ns != null && ns.containsKey(key);
    }

    public void setExtraData(String namespace, String key, String value) {
        deletedExtraKeys.remove(namespace + "\u0000" + key);
        extraData.computeIfAbsent(namespace, k -> new ConcurrentHashMap<>()).put(key, value);
    }

    public void removeExtraData(String namespace, String key) {
        Map<String, String> ns = extraData.get(namespace);
        if (ns != null) {
            ns.remove(key);
            if (ns.isEmpty()) {
                extraData.remove(namespace);
            }
        }
        deletedExtraKeys.add(namespace + "\u0000" + key);
    }

    public Set<String> getDeletedExtraKeys() {
        return deletedExtraKeys;
    }

    public Map<String, Map<String, String>> getAllExtraData() {
        return Collections.unmodifiableMap(extraData);
    }
}
