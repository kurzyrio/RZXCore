package com.rzx.core.command;

import com.rzx.core.lang.MessageManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/**
 * Reflection-based command framework. Scans handler objects for {@link Command}, {@link SubCommand},
 * and {@link TabComplete} annotations and registers them directly to Bukkit's internal CommandMap.
 * Supports subcommand aliases, dedicated subcommand tab-completers, and auto-generated help.
 */
public class CommandFramework {

    private final Plugin plugin;
    private final MessageManager messageManager;
    private final Map<String, Map<String, Method>> subCommands = new HashMap<>();
    private final Map<String, Method> tabCompleters = new HashMap<>();
    private final Map<String, Method> subTabCompleters = new HashMap<>();
    private final Map<String, Object> handlers = new HashMap<>();
    private final List<org.bukkit.command.Command> registeredCommands = new ArrayList<>();

    public CommandFramework(Plugin plugin, MessageManager messageManager) {
        this.plugin = plugin;
        this.messageManager = messageManager;
    }

    /**
     * Scans the handler for annotated methods and registers them.
     *
     * @param handler the object containing annotated command methods
     */
    public void registerCommands(Object handler) {
        Method[] methods = handler.getClass().getDeclaredMethods();

        // First pass: index subcommands and tab completers
        for (Method method : methods) {
            if (method.isAnnotationPresent(SubCommand.class)) {
                SubCommand sub = method.getAnnotation(SubCommand.class);
                String parent = sub.parent().toLowerCase();
                Map<String, Method> subs = subCommands.computeIfAbsent(parent, k -> new HashMap<>());
                subs.put(sub.name().toLowerCase(), method);
                for (String alias : sub.aliases()) {
                    subs.put(alias.toLowerCase(), method);
                }
            } else if (method.isAnnotationPresent(TabComplete.class)) {
                TabComplete tab = method.getAnnotation(TabComplete.class);
                if (tab.subCommand().isEmpty()) {
                    tabCompleters.put(tab.name().toLowerCase(), method);
                } else {
                    subTabCompleters.put(tab.name().toLowerCase() + "\u0000" + tab.subCommand().toLowerCase(), method);
                }
            }
        }

        // Second pass: register main commands
        for (Method method : methods) {
            if (method.isAnnotationPresent(Command.class)) {
                Command cmd = method.getAnnotation(Command.class);
                handlers.put(cmd.name().toLowerCase(), handler);
                registerBukkitCommand(cmd, method, handler);
            }
        }
    }

    private void registerBukkitCommand(Command cmdInfo, Method method, Object handler) {
        String name = cmdInfo.name();
        String permission = cmdInfo.permission();
        boolean playerOnly = cmdInfo.playerOnly();

        org.bukkit.command.Command bukkitCommand = new org.bukkit.command.Command(name) {
            @Override
            public boolean execute(CommandSender sender, String commandLabel, String[] args) {
                if (playerOnly && !(sender instanceof Player)) {
                    sender.sendMessage(messageManager.getMessage("player-only"));
                    return true;
                }

                if (!permission.isEmpty() && !sender.hasPermission(permission)) {
                    sender.sendMessage(messageManager.getMessage("no-permission"));
                    return true;
                }

                // Subcommand delegation
                if (args.length > 0) {
                    Map<String, Method> subs = subCommands.get(name.toLowerCase());
                    if (subs != null) {
                        String subName = args[0].toLowerCase();
                        Method subMethod = subs.get(subName);

                        if (subMethod != null) {
                            SubCommand subInfo = subMethod.getAnnotation(SubCommand.class);

                            if (subInfo.playerOnly() && !(sender instanceof Player)) {
                                sender.sendMessage(messageManager.getMessage("player-only"));
                                return true;
                            }
                            if (!subInfo.permission().isEmpty() && !sender.hasPermission(subInfo.permission())) {
                                sender.sendMessage(messageManager.getMessage("no-permission"));
                                return true;
                            }

                            try {
                                subMethod.setAccessible(true);
                                String[] subArgs = new String[args.length - 1];
                                System.arraycopy(args, 1, subArgs, 0, subArgs.length);
                                subMethod.invoke(handler, sender, subArgs);
                                return true;
                            } catch (Exception e) {
                                plugin.getLogger().log(Level.SEVERE, "Error executing subcommand " + subName, e);
                                return true;
                            }
                        } else if ("help".equalsIgnoreCase(subName)) {
                            sendHelp(sender, name, subs);
                            return true;
                        }
                    }
                }

                // Invoke main command handler
                try {
                    method.setAccessible(true);
                    method.invoke(handler, sender, args);
                } catch (Exception e) {
                    plugin.getLogger().log(Level.SEVERE, "Error executing command " + name, e);
                }
                return true;
            }

            @Override
            public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
                // 1. Subcommand specific tab completer
                if (args.length > 1) {
                    String subName = args[0].toLowerCase();
                    Method subTabMethod = subTabCompleters.get(name.toLowerCase() + "\u0000" + subName);
                    if (subTabMethod != null) {
                        try {
                            subTabMethod.setAccessible(true);
                            String[] subArgs = new String[args.length - 1];
                            System.arraycopy(args, 1, subArgs, 0, subArgs.length);
                            @SuppressWarnings("unchecked")
                            List<String> completions = (List<String>) subTabMethod.invoke(
                                    handlers.get(name.toLowerCase()), sender, subArgs);
                            return completions != null ? completions : Collections.emptyList();
                        } catch (Exception e) {
                            plugin.getLogger().log(Level.SEVERE, "Error executing sub-tab completer for " + name + " " + subName, e);
                        }
                    }
                }

                // 2. Main command tab completer
                Method tabMethod = tabCompleters.get(name.toLowerCase());
                if (tabMethod != null) {
                    try {
                        tabMethod.setAccessible(true);
                        @SuppressWarnings("unchecked")
                        List<String> completions = (List<String>) tabMethod.invoke(
                                handlers.get(name.toLowerCase()), sender, args);
                        if (completions != null && !completions.isEmpty()) {
                            return completions;
                        }
                    } catch (Exception e) {
                        plugin.getLogger().log(Level.SEVERE, "Error executing tab completer for " + name, e);
                    }
                }

                // 3. Auto tab-completion for registered subcommands if args.length == 1
                Map<String, Method> subs = subCommands.get(name.toLowerCase());
                if (subs != null && args.length == 1) {
                    String prefix = args[0].toLowerCase();
                    List<String> completions = new ArrayList<>();
                    for (Map.Entry<String, Method> entry : subs.entrySet()) {
                        SubCommand sub = entry.getValue().getAnnotation(SubCommand.class);
                        if (sub != null) {
                            if (sub.playerOnly() && !(sender instanceof Player)) continue;
                            if (!sub.permission().isEmpty() && !sender.hasPermission(sub.permission())) continue;
                        }
                        if (entry.getKey().startsWith(prefix) && !completions.contains(entry.getKey())) {
                            completions.add(entry.getKey());
                        }
                    }
                    Collections.sort(completions);
                    return completions;
                }

                return super.tabComplete(sender, alias, args);
            }
        };

        if (cmdInfo.aliases().length > 0) {
            bukkitCommand.setAliases(List.of(cmdInfo.aliases()));
        }
        if (!cmdInfo.description().isEmpty()) {
            bukkitCommand.setDescription(cmdInfo.description());
        }
        if (!cmdInfo.usage().isEmpty()) {
            bukkitCommand.setUsage(cmdInfo.usage());
        }

        try {
            CommandMap commandMap = Bukkit.getCommandMap();
            commandMap.register(plugin.getName().toLowerCase(), bukkitCommand);
            registeredCommands.add(bukkitCommand);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to register command " + name, e);
        }
    }

    private void sendHelp(CommandSender sender, String commandName, Map<String, Method> subs) {
        sender.sendMessage(Component.text("----- /" + commandName + " Help -----", NamedTextColor.GOLD));
        Map<Method, String> seen = new HashMap<>();

        for (Map.Entry<String, Method> entry : subs.entrySet()) {
            Method m = entry.getValue();
            if (seen.containsKey(m)) continue;
            SubCommand sub = m.getAnnotation(SubCommand.class);
            if (sub != null) {
                if (sub.playerOnly() && !(sender instanceof Player)) continue;
                if (!sub.permission().isEmpty() && !sender.hasPermission(sub.permission())) continue;

                String desc = sub.description().isEmpty() ? "No description" : sub.description();
                String aliasesStr = sub.aliases().length > 0 ? " (" + String.join(", ", sub.aliases()) + ")" : "";
                sender.sendMessage(Component.text("/" + commandName + " " + sub.name() + aliasesStr + " - ", NamedTextColor.YELLOW)
                        .append(Component.text(desc, NamedTextColor.GRAY)));
                seen.put(m, sub.name());
            }
        }
    }

    /**
     * Unregisters all commands registered through this framework instance.
     */
    public void unregisterCommands() {
        try {
            CommandMap commandMap = Bukkit.getCommandMap();
            Field knownCommandsField = commandMap.getClass().getDeclaredField("knownCommands");
            knownCommandsField.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<String, org.bukkit.command.Command> known = (Map<String, org.bukkit.command.Command>) knownCommandsField.get(commandMap);

            for (org.bukkit.command.Command cmd : registeredCommands) {
                cmd.unregister(commandMap);
                known.remove(cmd.getName().toLowerCase());
                for (String alias : cmd.getAliases()) {
                    known.remove(alias.toLowerCase());
                }
                known.remove(plugin.getName().toLowerCase() + ":" + cmd.getName().toLowerCase());
            }
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to cleanly unregister commands: " + e.getMessage());
        }
        registeredCommands.clear();
        subCommands.clear();
        tabCompleters.clear();
        subTabCompleters.clear();
        handlers.clear();
    }
}
