package com.rzx.core.lang;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;

/**
 * Manages localization messages with MiniMessage parsing and legacy color code fallback.
 * Supports string lists, placeholders, direct sending/broadcasting, action bars, and titles.
 */
public class MessageManager {

    private final Plugin plugin;
    private final String locale;
    private final File langFile;
    private FileConfiguration langConfig;

    /**
     * Constructs a MessageManager for a specific locale.
     *
     * @param plugin the plugin instance
     * @param locale the locale name (e.g. "en_US")
     */
    public MessageManager(Plugin plugin, String locale) {
        this.plugin = plugin;
        this.locale = locale;
        this.langFile = new File(plugin.getDataFolder(), "lang/" + locale + ".yml");
        load();
    }

    private void load() {
        String resourcePath = "lang/" + locale + ".yml";

        if (!langFile.exists()) {
            langFile.getParentFile().mkdirs();
            if (plugin.getResource(resourcePath) != null) {
                plugin.saveResource(resourcePath, false);
            } else {
                plugin.getLogger().warning("Locale file " + resourcePath + " not found in jar resources.");
            }
        }

        langConfig = YamlConfiguration.loadConfiguration(langFile);

        // Merge defaults from JAR if available
        InputStream defaultStream = plugin.getResource(resourcePath);
        if (defaultStream != null) {
            YamlConfiguration defaultConfig = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(defaultStream, StandardCharsets.UTF_8));
            langConfig.setDefaults(defaultConfig);
            langConfig.options().copyDefaults(true);
            try {
                langConfig.save(langFile);
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Could not save merged lang defaults to " + langFile, e);
            }
        }
    }

    /** Reloads the language file from disk. */
    public void reload() {
        load();
    }

    /**
     * Gets a raw, unprocessed string message from the language file.
     */
    public String getRawMessage(String key) {
        return langConfig.getString(key);
    }

    /**
     * Gets a raw list of strings from the language file.
     */
    public List<String> getRawMessageList(String key) {
        return langConfig.getStringList(key);
    }

    /**
     * Retrieves a parsed Component for the given key, applying placeholders.
     */
    public Component getMessage(String key, String... placeholders) {
        String text = getRawMessage(key);
        if (text == null) {
            return LegacyComponentSerializer.legacyAmpersand().deserialize("&cMissing message: " + key);
        }
        return parseLine(text, placeholders);
    }

    /**
     * Retrieves a list of parsed Components for a multi-line message key.
     */
    public List<Component> getMessageList(String key, String... placeholders) {
        List<String> lines = getRawMessageList(key);
        if (lines != null && !lines.isEmpty()) {
            List<Component> components = new ArrayList<>(lines.size());
            for (String line : lines) {
                components.add(parseLine(line, placeholders));
            }
            return components;
        }

        String single = getRawMessage(key);
        if (single != null) {
            return List.of(parseLine(single, placeholders));
        }

        return List.of(LegacyComponentSerializer.legacyAmpersand().deserialize("&cMissing message list: " + key));
    }

    private Component parseLine(String text, String... placeholders) {
        if (placeholders != null) {
            for (int i = 0; i < placeholders.length - 1; i += 2) {
                String pKey = "%" + placeholders[i] + "%";
                String pValue = placeholders[i + 1] != null ? placeholders[i + 1] : "";
                text = text.replace(pKey, pValue);
            }
        }

        if (text.contains("%prefix%")) {
            String prefix = getRawMessage("prefix");
            if (prefix != null) {
                text = text.replace("%prefix%", prefix);
            }
        }

        try {
            if (text.contains("<") && text.contains(">")) {
                return MiniMessage.miniMessage().deserialize(text);
            }
            return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
        } catch (Exception e) {
            return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
        }
    }

    /**
     * Sends a localized message or message list to the recipient.
     */
    public void sendMessage(CommandSender sender, String key, String... placeholders) {
        List<String> list = getRawMessageList(key);
        if (list != null && !list.isEmpty()) {
            for (Component line : getMessageList(key, placeholders)) {
                sender.sendMessage(line);
            }
        } else {
            sender.sendMessage(getMessage(key, placeholders));
        }
    }

    /**
     * Broadcasts a localized message or message list to all players and console.
     */
    public void broadcastMessage(String key, String... placeholders) {
        List<String> list = getRawMessageList(key);
        if (list != null && !list.isEmpty()) {
            List<Component> lines = getMessageList(key, placeholders);
            for (Component line : lines) {
                Bukkit.broadcast(line);
            }
        } else {
            Bukkit.broadcast(getMessage(key, placeholders));
        }
    }

    /**
     * Sends a localized action bar message to a player.
     */
    public void sendActionBar(Player player, String key, String... placeholders) {
        player.sendActionBar(getMessage(key, placeholders));
    }

    /**
     * Displays a localized title and subtitle to a player with custom timing.
     */
    public void sendTitle(Player player, String titleKey, String subTitleKey,
                          Duration fadeIn, Duration stay, Duration fadeOut, String... placeholders) {
        Component titleComp = titleKey != null && !titleKey.isEmpty() ? getMessage(titleKey, placeholders) : Component.empty();
        Component subComp = subTitleKey != null && !subTitleKey.isEmpty() ? getMessage(subTitleKey, placeholders) : Component.empty();
        Title title = Title.title(titleComp, subComp, Title.Times.times(fadeIn, stay, fadeOut));
        player.showTitle(title);
    }
}
