package com.winzen.winzenrtp.commands;

import com.winzen.winzenrtp.WinZenRTPPlugin;
import com.winzen.winzenrtp.gui.MenuManager;
import com.winzen.winzenrtp.managers.FeatureManager;
import com.winzen.winzenrtp.managers.FeatureManager.Dimension;
import com.winzen.winzenrtp.storage.ConfigManager;
import com.winzen.winzenrtp.storage.DataRepository;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public final class MainCommand implements TabExecutor {

    private final WinZenRTPPlugin plugin;
    private final ConfigManager config;
    private final DataRepository data;
    private final FeatureManager features;
    private final MenuManager menus;

    public MainCommand(WinZenRTPPlugin plugin, ConfigManager config, DataRepository data,
                       FeatureManager features, MenuManager menus) {
        this.plugin = plugin;
        this.config = config;
        this.data = data;
        this.features = features;
        this.menus = menus;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "rtp" -> rtp(sender, args);
            case "rtplock" -> lock(sender, args, true);
            case "rtpunlock" -> lock(sender, args, false);
            case "winzenrtp" -> admin(sender, args);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void rtp(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            config.send(sender, "players-only");
            return;
        }
        if (!player.hasPermission("winzenrtp.use")) {
            config.send(player, "no-permission");
            return;
        }
        if (args.length == 0) {
            menus.open(player);
            return;
        }
        Dimension.parse(args[0]).ifPresentOrElse(
                dimension -> features.request(player, dimension),
                () -> config.send(player, "unknown-dimension"));
    }

    private void lock(CommandSender sender, String[] args, boolean value) {
        if (!sender.hasPermission(value ? "winzenrtp.lock" : "winzenrtp.unlock")) {
            config.send(sender, "no-permission");
            return;
        }
        Optional<Dimension> parsed = args.length == 1 ? Dimension.parse(args[0]) : Optional.empty();
        if (parsed.isEmpty()) {
            config.send(sender, "unknown-dimension");
            return;
        }
        Dimension dimension = parsed.get();
        data.setLocked(dimension, value);
        if (value) {
            features.cancelDimension(dimension);
        }
        config.send(sender, value ? "lock-done" : "unlock-done", "dimension", features.displayName(dimension));
    }

    private void admin(CommandSender sender, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!sub.equals("reload") && !sub.equals("status")) {
            config.send(sender, "usage", "usage", "/winzenrtp <reload|status>");
            return;
        }
        if (!sender.hasPermission("winzenrtp." + sub)) {
            config.send(sender, "no-permission");
            return;
        }
        if (sub.equals("reload")) {
            // On Folia, reload the config on the global thread
            plugin.getServer().getGlobalRegionScheduler().execute(plugin, () -> {
                plugin.reload();
                config.send(sender, "reloaded");
            });
            return;
        }
        for (Dimension dimension : Dimension.values()) {
            config.send(sender, "status", "dimension", features.displayName(dimension),
                    "state", data.isLocked(dimension) ? "LOCKED" : "OPEN");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String name = command.getName().toLowerCase(Locale.ROOT);
        List<String> options = switch (name) {
            case "rtp" -> sender.hasPermission("winzenrtp.use") ? List.of("overworld", "nether", "end") : List.of();
            case "rtplock" -> sender.hasPermission("winzenrtp.lock") ? List.of("overworld", "nether", "end") : List.of();
            case "rtpunlock" -> sender.hasPermission("winzenrtp.unlock") ? List.of("overworld", "nether", "end") : List.of();
            default -> List.of("reload", "status").stream()
                    .filter(sub -> sender.hasPermission("winzenrtp." + sub)).toList();
        };
        String typed = args[0].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.startsWith(typed)).toList();
    }
}
