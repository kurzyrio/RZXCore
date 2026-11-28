package com.rzx.core.hook;

import net.milkbowl.vault.chat.Chat;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.permission.Permission;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Wraps Vault's Economy, Permission, and Chat providers.
 * Guarded by class-existence check in {@link HookManager} to avoid NoClassDefFoundError.
 */
public class VaultHook {

    private Economy economy = null;
    private Permission permission = null;
    private Chat chat = null;

    public VaultHook(Plugin plugin) {
    }

    /** Sets up economy, permission, and chat hooks. Returns true if economy was found. */
    public boolean setup() {
        boolean hasEcon = setupEconomy();
        setupPermissions();
        setupChat();
        return hasEcon;
    }

    private boolean setupEconomy() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) return false;
        RegisteredServiceProvider<Economy> rsp =
                Bukkit.getServicesManager().getRegistration(Economy.class);
        if (rsp == null) return false;
        economy = rsp.getProvider();
        return economy != null;
    }

    private boolean setupPermissions() {
        RegisteredServiceProvider<Permission> rsp =
                Bukkit.getServicesManager().getRegistration(Permission.class);
        if (rsp == null) return false;
        permission = rsp.getProvider();
        return permission != null;
    }

    private boolean setupChat() {
        RegisteredServiceProvider<Chat> rsp =
                Bukkit.getServicesManager().getRegistration(Chat.class);
        if (rsp == null) return false;
        chat = rsp.getProvider();
        return chat != null;
    }

    public boolean hasEconomy() { return economy != null; }
    public boolean hasPermissions() { return permission != null; }
    public boolean hasChat() { return chat != null; }

    public Economy getEconomy() { return economy; }
    public Permission getPermissions() { return permission; }
    public Chat getChat() { return chat; }

    public double getBalance(Player player) {
        return getBalance((OfflinePlayer) player);
    }

    public double getBalance(OfflinePlayer player) {
        return hasEconomy() && player != null ? economy.getBalance(player) : 0.0;
    }

    public boolean withdraw(Player player, double amount) {
        return withdraw((OfflinePlayer) player, amount);
    }

    public boolean withdraw(OfflinePlayer player, double amount) {
        return hasEconomy() && player != null && economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    public boolean deposit(Player player, double amount) {
        return deposit((OfflinePlayer) player, amount);
    }

    public boolean deposit(OfflinePlayer player, double amount) {
        return hasEconomy() && player != null && economy.depositPlayer(player, amount).transactionSuccess();
    }

    public boolean hasPermission(Player player, String perm) {
        return hasPermissions() ? permission.has(player, perm) : player.hasPermission(perm);
    }

    public String getPrefix(Player player) {
        return hasChat() && player != null ? chat.getPlayerPrefix(player) : "";
    }

    public String getSuffix(Player player) {
        return hasChat() && player != null ? chat.getPlayerSuffix(player) : "";
    }

    public String getPrimaryGroup(Player player) {
        return hasChat() && player != null ? chat.getPrimaryGroup(player) : "";
    }
}
