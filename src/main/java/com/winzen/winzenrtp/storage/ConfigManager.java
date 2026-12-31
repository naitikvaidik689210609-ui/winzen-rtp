package com.winzen.winzenrtp.storage;

import com.winzen.winzenrtp.hooks.SoftHookManager;
import com.winzen.winzenrtp.utils.SchedulerUtil;
import com.winzen.winzenrtp.utils.TextUtil;
import java.io.File;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class ConfigManager {

    private final JavaPlugin plugin;
    private final SoftHookManager hooks;
    private volatile FileConfiguration config;
    private volatile FileConfiguration messages;

    private final SchedulerUtil scheduler;
    private final Map<UUID, Integer> latest = new ConcurrentHashMap<>();

    public ConfigManager(JavaPlugin plugin, SoftHookManager hooks, SchedulerUtil scheduler) {
        this.scheduler = scheduler;
        this.plugin = plugin;
        this.hooks = hooks;
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        if (!file.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        plugin.reloadConfig();
        config = plugin.getConfig();
        messages = YamlConfiguration.loadConfiguration(file);
        TextUtil.setSmallCaps(config.getBoolean("small-caps", true));
    }

    public FileConfiguration config() {
        return config;
    }

    public String raw(String key) {
        return messages.getString(key, "<red>Missing message: " + key);
    }

    public Component text(String key, String... pairs) {
        return TextUtil.parse(raw(key), pairs);
    }

    public static String phase(int frame) {
        return String.format(Locale.ROOT, "%.1f", (frame % 20) / 10.0 - 1.0);
    }

    public Component frame(String key, int frame, String... pairs) {
        return TextUtil.parse(raw(key).replace("{phase}", phase(frame)), pairs);
    }

    /** Sends a chat line, plus a shimmering action bar copy for players. */
    public void send(CommandSender sender, String key, String... pairs) {
        String raw = raw("prefix") + raw(key);
        if (!(sender instanceof Player player)) {
            sender.sendMessage(TextUtil.parse(raw, pairs));
            return;
        }
        player.sendMessage(TextUtil.parse(hooks.apply(player, raw), pairs));
        if (!config.getBoolean("animations", true)) {
            return;
        }
        // A newer message replaces the older animation
        int id = latest.merge(player.getUniqueId(), 1, Integer::sum);
        scheduler.animate(player, 2L, frame -> {
            if (latest.getOrDefault(player.getUniqueId(), 0) != id || frame >= 25) {
                return false;
            }
            player.sendActionBar(frame(key, frame, pairs));
            return true;
        });
    }
}
