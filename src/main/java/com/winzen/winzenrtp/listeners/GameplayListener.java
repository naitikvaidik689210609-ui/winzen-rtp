package com.winzen.winzenrtp.listeners;

import com.winzen.winzenrtp.gui.MenuManager;
import com.winzen.winzenrtp.managers.FeatureManager;
import com.winzen.winzenrtp.storage.ConfigManager;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class GameplayListener implements Listener {

    private final ConfigManager config;
    private final FeatureManager features;
    private final MenuManager menus;

    public GameplayListener(ConfigManager config, FeatureManager features, MenuManager menus) {
        this.config = config;
        this.features = features;
        this.menus = menus;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuManager.Menu)) {
            return;
        }
        event.setCancelled(true);
        if (event.getWhoClicked() instanceof Player player) {
            menus.click(player, event.getRawSlot());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuManager.Menu) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!config.config().getBoolean("cancel-on-move", true)) {
            return;
        }
        Location start = features.startOf(event.getPlayer());
        Location to = event.getTo();
        if (start == null || !start.getWorld().equals(to.getWorld())) {
            return;
        }
        if (start.getBlockX() != to.getBlockX() || start.getBlockZ() != to.getBlockZ()
                || Math.abs(start.getY() - to.getY()) > 1.5) {
            features.cancel(event.getPlayer(), "cancel-move");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (features.isProtected(player.getUniqueId())
                && event.getCause() != EntityDamageEvent.DamageCause.VOID
                && event.getCause() != EntityDamageEvent.DamageCause.KILL) {
            event.setCancelled(true);
            return;
        }
        if (config.config().getBoolean("cancel-on-damage", true)) {
            features.cancel(player, "cancel-damage");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        features.forget(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        features.forget(event.getEntity().getUniqueId());
    }
}
