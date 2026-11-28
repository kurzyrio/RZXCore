package com.rzx.core.command.internal;

import com.rzx.core.RZXCore;
import com.rzx.core.command.Command;
import com.rzx.core.command.SubCommand;
import com.rzx.core.command.TabComplete;
import com.rzx.core.lang.MessageManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * Built-in administrative command for RZXCore (/rzxcore, /rzx, /core).
 */
public class RZXCoreCommand {

    private final RZXCore plugin;
    private final MessageManager messageManager;

    public RZXCoreCommand(RZXCore plugin, MessageManager messageManager) {
        this.plugin = plugin;
        this.messageManager = messageManager;
    }

    @Command(
            name = "rzxcore",
            permission = "rzxcore.admin",
            aliases = {"rzx", "core"},
            description = "Main management command for RZXCore",
            usage = "/rzxcore <reload|status|saveall|version>"
    )
    public void onCommand(CommandSender sender, String[] args) {
        sender.sendMessage(Component.text("RZXCore v" + plugin.getPluginMeta().getVersion(), NamedTextColor.GOLD)
                .append(Component.text(" - Use ", NamedTextColor.GRAY))
                .append(Component.text("/rzxcore help", NamedTextColor.YELLOW))
                .append(Component.text(" for a list of subcommands.", NamedTextColor.GRAY)));
    }

    @SubCommand(
            parent = "rzxcore",
            name = "reload",
            aliases = {"rl"},
            permission = "rzxcore.admin",
            description = "Reloads RZXCore configuration and language files"
    )
    public void onReload(CommandSender sender, String[] args) {
        try {
            plugin.reloadPluginConfig();
            messageManager.sendMessage(sender, "reload-success");
        } catch (Exception e) {
            messageManager.sendMessage(sender, "reload-fail");
        }
    }

    @SubCommand(
            parent = "rzxcore",
            name = "status",
            permission = "rzxcore.admin",
            description = "Displays database connection and cache statistics"
    )
    public void onStatus(CommandSender sender, String[] args) {
        sender.sendMessage(Component.text("----- RZXCore System Status -----", NamedTextColor.GOLD));
        boolean dbConnected = plugin.getDatabaseManager() != null && plugin.getDatabaseManager().isConnected();
        sender.sendMessage(Component.text("Database: ", NamedTextColor.GRAY)
                .append(dbConnected ? Component.text("CONNECTED", NamedTextColor.GREEN) : Component.text("DISCONNECTED", NamedTextColor.RED)));
        sender.sendMessage(Component.text("Cached Players: ", NamedTextColor.GRAY)
                .append(Component.text(plugin.getPlayerDataService().getCachedPlayerCount(), NamedTextColor.AQUA)));
        sender.sendMessage(Component.text("Pending Writes: ", NamedTextColor.GRAY)
                .append(Component.text(plugin.getPlayerDataService().getDirtyPlayerCount(), NamedTextColor.YELLOW)));
        sender.sendMessage(Component.text("Vault Economy: ", NamedTextColor.GRAY)
                .append(plugin.getHookManager().isVaultEnabled() ? Component.text("ENABLED", NamedTextColor.GREEN) : Component.text("DISABLED", NamedTextColor.RED)));
        sender.sendMessage(Component.text("PlaceholderAPI: ", NamedTextColor.GRAY)
                .append(plugin.getHookManager().isPlaceholderAPIEnabled() ? Component.text("ENABLED", NamedTextColor.GREEN) : Component.text("DISABLED", NamedTextColor.RED)));
    }

    @SubCommand(
            parent = "rzxcore",
            name = "saveall",
            permission = "rzxcore.admin",
            description = "Forces an immediate save of all modified player data"
    )
    public void onSaveAll(CommandSender sender, String[] args) {
        int dirty = plugin.getPlayerDataService().getDirtyPlayerCount();
        plugin.getPlayerDataService().autoSaveDirtyPlayers();
        sender.sendMessage(Component.text("Flushed " + dirty + " dirty player record(s) to database.", NamedTextColor.GREEN));
    }

    @SubCommand(
            parent = "rzxcore",
            name = "version",
            aliases = {"ver", "v"},
            permission = "rzxcore.admin",
            description = "Displays the current plugin and API version"
    )
    public void onVersion(CommandSender sender, String[] args) {
        sender.sendMessage(Component.text("RZXCore v" + plugin.getPluginMeta().getVersion(), NamedTextColor.GREEN)
                .append(Component.text(" (API v1.0.0)", NamedTextColor.GRAY)));
    }

    @TabComplete(name = "rzxcore")
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return List.of("reload", "status", "saveall", "version", "help");
        }
        return List.of();
    }
}
