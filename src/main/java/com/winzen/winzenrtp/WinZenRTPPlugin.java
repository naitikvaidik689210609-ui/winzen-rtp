package com.winzen.winzenrtp;

import com.winzen.winzenrtp.bootstrap.ServiceRegistry;
import org.bukkit.plugin.java.JavaPlugin;

public final class WinZenRTPPlugin extends JavaPlugin {

    private ServiceRegistry services;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        services = new ServiceRegistry(this);
        services.start();
    }

    @Override
    public void onDisable() {
        if (services != null) {
            services.stop();
        }
    }

    public void reload() {
        services.reload();
    }
}
