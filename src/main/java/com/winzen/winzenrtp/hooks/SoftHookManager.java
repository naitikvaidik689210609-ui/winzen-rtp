package com.winzen.winzenrtp.hooks;

import java.lang.reflect.Method;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** PlaceholderAPI is optional; reflection avoids a compile dependency. */
public final class SoftHookManager {

    private final Plugin plugin;

    public SoftHookManager(Plugin plugin) {
        this.plugin = plugin;
    }

    public String apply(Player player, String text) {
        if (!plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return text;
        }
        try {
            Class<?> api = Class.forName("me.clip.placeholderapi.PlaceholderAPI", true,
                    plugin.getServer().getPluginManager().getPlugin("PlaceholderAPI").getClass().getClassLoader());
            Method method = api.getMethod("setPlaceholders", Player.class, String.class);
            return (String) method.invoke(null, player, text);
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().warning("PlaceholderAPI hook failed: " + exception.getMessage());
            return text;
        }
    }
}
