package com.winzen.winzenrtp.storage;

import com.winzen.winzenrtp.managers.FeatureManager.Dimension;
import com.winzen.winzenrtp.utils.SchedulerUtil;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

public final class DataRepository {

    private final Plugin plugin;
    private final SchedulerUtil scheduler;
    private final File file;
    private final Set<Dimension> locked = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();

    public DataRepository(Plugin plugin, SchedulerUtil scheduler) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    /** Called once at startup, before players join. */
    public void load() {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String key : yaml.getStringList("locked")) {
            Dimension.parse(key).ifPresent(locked::add);
        }
        ConfigurationSection section = yaml.getConfigurationSection("cooldowns");
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            try {
                cooldowns.put(UUID.fromString(key), section.getLong(key));
            } catch (IllegalArgumentException exception) {
                plugin.getLogger().warning("Invalid UUID in data.yml: " + key);
            }
        }
    }

    public boolean isLocked(Dimension dimension) {
        return locked.contains(dimension);
    }

    public void setLocked(Dimension dimension, boolean value) {
        if (value) {
            locked.add(dimension);
        } else {
            locked.remove(dimension);
        }
        scheduler.async(this::saveNow);
    }

    public long cooldownEnd(UUID id) {
        return cooldowns.getOrDefault(id, 0L);
    }

    public void setCooldownEnd(UUID id, long epochMillis) {
        cooldowns.put(id, epochMillis);
        scheduler.async(this::saveNow);
    }

    public synchronized void saveNow() {
        long now = System.currentTimeMillis();
        cooldowns.values().removeIf(end -> end <= now);
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("locked", locked.stream().map(Dimension::id).toList());
        cooldowns.forEach((id, end) -> yaml.set("cooldowns." + id, end));
        try {
            Files.createDirectories(plugin.getDataFolder().toPath());
            File temp = new File(plugin.getDataFolder(), "data.yml.tmp");
            yaml.save(temp);
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            plugin.getLogger().severe("Could not save data.yml: " + exception.getMessage());
        }
    }
}
