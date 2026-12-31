package com.winzen.winzenrtp.bootstrap;

import com.winzen.winzenrtp.WinZenRTPPlugin;
import com.winzen.winzenrtp.commands.MainCommand;
import com.winzen.winzenrtp.gui.MenuManager;
import com.winzen.winzenrtp.hooks.SoftHookManager;
import com.winzen.winzenrtp.listeners.GameplayListener;
import com.winzen.winzenrtp.managers.FeatureManager;
import com.winzen.winzenrtp.storage.ConfigManager;
import com.winzen.winzenrtp.storage.DataRepository;
import com.winzen.winzenrtp.utils.SchedulerUtil;
import java.util.List;
import java.util.Objects;
import org.bukkit.command.PluginCommand;

public final class ServiceRegistry {

    private final WinZenRTPPlugin plugin;
    private ConfigManager config;
    private DataRepository data;
    private FeatureManager features;
    private MenuManager menus;

    public ServiceRegistry(WinZenRTPPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        SchedulerUtil scheduler = new SchedulerUtil(plugin);
        SoftHookManager hooks = new SoftHookManager(plugin);
        config = new ConfigManager(plugin, hooks, scheduler);
        config.reload();
        data = new DataRepository(plugin, scheduler);
        data.load();
        features = new FeatureManager(plugin, config, data, scheduler);
        menus = new MenuManager(plugin, config, data, features, scheduler);

        plugin.getServer().getPluginManager()
                .registerEvents(new GameplayListener(config, features, menus), plugin);

        MainCommand command = new MainCommand(plugin, config, data, features, menus);
        for (String name : List.of("rtp", "rtplock", "rtpunlock", "winzenrtp")) {
            PluginCommand registered = Objects.requireNonNull(plugin.getCommand(name), name);
            registered.setExecutor(command);
            registered.setTabCompleter(command);
        }
    }

    public void reload() {
        features.cancelAll();
        menus.closeAll();
        config.reload();
    }

    public void stop() {
        if (features != null) {
            features.shutdown();
        }
        if (menus != null) {
            menus.closeAll();
        }
        if (data != null) {
            data.saveNow();
        }
    }
}
