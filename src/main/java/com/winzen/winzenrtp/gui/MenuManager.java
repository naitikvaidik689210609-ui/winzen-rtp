package com.winzen.winzenrtp.gui;

import com.winzen.winzenrtp.managers.FeatureManager;
import com.winzen.winzenrtp.managers.FeatureManager.Dimension;
import com.winzen.winzenrtp.storage.ConfigManager;
import com.winzen.winzenrtp.storage.DataRepository;
import com.winzen.winzenrtp.utils.SchedulerUtil;
import com.winzen.winzenrtp.utils.TextUtil;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

public final class MenuManager {

    public static final class Menu implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static final Map<Integer, Dimension> SLOTS =
            Map.of(11, Dimension.OVERWORLD, 13, Dimension.NETHER, 15, Dimension.END);

    // Clockwise order around a 3 row inventory
    private static final int[] BORDER =
            {0, 1, 2, 3, 5, 6, 7, 8, 17, 26, 25, 24, 23, 22, 21, 20, 19, 18, 9};

    private final Plugin plugin;
    private final ConfigManager config;
    private final DataRepository data;
    private final FeatureManager features;

    private final SchedulerUtil scheduler;

    public MenuManager(Plugin plugin, ConfigManager config, DataRepository data, FeatureManager features, SchedulerUtil scheduler) {
        this.scheduler = scheduler;
        this.plugin = plugin;
        this.config = config;
        this.data = data;
        this.features = features;
    }

    public void open(Player player) {
        Menu menu = new Menu();
        menu.inventory = Bukkit.createInventory(menu, 27, config.text("gui-title"));
        ItemStack filler = item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        for (int slot = 0; slot < 27; slot++) {
            menu.inventory.setItem(slot, filler);
        }
        SLOTS.forEach((slot, dimension) -> {
            Material icon = switch (dimension) {
                case OVERWORLD -> Material.GRASS_BLOCK;
                case NETHER -> Material.NETHERRACK;
                case END -> Material.END_STONE;
            };
            String lore = config.raw(data.isLocked(dimension) ? "lore-locked" : "lore-open");
            menu.inventory.setItem(slot, item(icon, config.raw("name-" + dimension.id()), List.of(lore)));
        });
        String seconds = Long.toString(features.cooldownSeconds(player));
        ItemStack clock = new ItemStack(Material.CLOCK);
        ItemMeta meta = clock.getItemMeta();
        meta.displayName(TextUtil.item(config.raw("info-name")));
        meta.lore(List.of(TextUtil.item(config.raw("info-lore"), "seconds", seconds)));
        clock.setItemMeta(meta);
        menu.inventory.setItem(4, clock);
        player.openInventory(menu.inventory);
        player.playSound(player.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.7f, 1.3f);
        if (config.config().getBoolean("animations", true)) {
            animateBorder(player, menu);
        }
    }

    /** A light wave runs around the menu border while it is open. */
    private void animateBorder(Player player, Menu menu) {
        ItemStack[] wave = {
            item(Material.CYAN_STAINED_GLASS_PANE, " ", List.of()),
            item(Material.LIGHT_BLUE_STAINED_GLASS_PANE, " ", List.of()),
            item(Material.PURPLE_STAINED_GLASS_PANE, " ", List.of()),
            item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of())
        };
        scheduler.animate(player, 3L, frame -> {
            if (player.getOpenInventory().getTopInventory().getHolder() != menu) {
                return false;
            }
            for (int i = 0; i < BORDER.length; i++) {
                menu.inventory.setItem(BORDER[i], wave[Math.floorMod(i - frame, BORDER.length) % wave.length]);
            }
            return true;
        });
    }

    private ItemStack item(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(TextUtil.item(name));
        meta.lore(lore.stream().map(line -> TextUtil.item(line)).toList());
        stack.setItemMeta(meta);
        return stack;
    }

    public void click(Player player, int rawSlot) {
        Dimension dimension = SLOTS.get(rawSlot);
        if (dimension == null) {
            return;
        }
        if (features.isBlocked(player, dimension)) {
            config.send(player, "locked", "dimension", features.displayName(dimension));
            return;
        }
        // Closing inside the click event is unsafe, so do it on the next tick
        player.getScheduler().run(plugin, task -> {
            player.closeInventory();
            features.request(player, dimension);
        }, null);
    }

    public void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (Bukkit.isOwnedByCurrentRegion(player)
                    && player.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                player.closeInventory();
            }
        }
    }
}
