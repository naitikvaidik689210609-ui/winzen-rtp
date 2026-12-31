package com.winzen.winzenrtp.utils;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntPredicate;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Schedulers that work on both Paper and Folia. */
public final class SchedulerUtil {

    private final Plugin plugin;

    public SchedulerUtil(Plugin plugin) {
        this.plugin = plugin;
    }

    public ScheduledTask repeatForPlayer(Player player, Runnable task, long periodTicks) {
        return player.getScheduler().runAtFixedRate(plugin, scheduled -> task.run(), null, 1L, periodTicks);
    }

    /** Runs a frame every period ticks until the frame returns false. */
    public void animate(Player player, long periodTicks, IntPredicate frame) {
        AtomicInteger counter = new AtomicInteger();
        player.getScheduler().runAtFixedRate(plugin, task -> {
            if (!frame.test(counter.getAndIncrement())) {
                task.cancel();
            }
        }, null, 1L, periodTicks);
    }

    public void forPlayer(Player player, Runnable task) {
        player.getScheduler().run(plugin, scheduled -> task.run(), null);
    }

    public void region(World world, int chunkX, int chunkZ, Runnable task) {
        Bukkit.getRegionScheduler().execute(plugin, world, chunkX, chunkZ, task);
    }

    public void async(Runnable task) {
        Bukkit.getAsyncScheduler().runNow(plugin, scheduled -> task.run());
    }

    public void cancelAll() {
        Bukkit.getAsyncScheduler().cancelTasks(plugin);
        Bukkit.getGlobalRegionScheduler().cancelTasks(plugin);
    }
}
