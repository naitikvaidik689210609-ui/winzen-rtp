package com.winzen.winzenrtp.managers;

import com.winzen.winzenrtp.storage.ConfigManager;
import com.winzen.winzenrtp.storage.DataRepository;
import com.winzen.winzenrtp.utils.SchedulerUtil;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;

public final class FeatureManager {

    public enum Dimension {
        OVERWORLD("overworld", World.Environment.NORMAL),
        NETHER("nether", World.Environment.NETHER),
        END("end", World.Environment.THE_END);

        private final String id;
        private final World.Environment environment;

        Dimension(String id, World.Environment environment) {
            this.id = id;
            this.environment = environment;
        }

        public String id() {
            return id;
        }

        public static Optional<Dimension> parse(String input) {
            return switch (input.toLowerCase(Locale.ROOT)) {
                case "overworld", "world" -> Optional.of(OVERWORLD);
                case "nether", "neather" -> Optional.of(NETHER);
                case "end", "the_end" -> Optional.of(END);
                default -> Optional.empty();
            };
        }
    }

    private static final class Session {
        private final Dimension dimension;
        private final Location start;
        private final int seconds;
        private final Player player;
        private final BossBar bar = BossBar.bossBar(Component.empty(), 1f,
                BossBar.Color.PURPLE, BossBar.Overlay.NOTCHED_10);
        private volatile ScheduledTask task;
        private int frame;
        private boolean searching;

        private Session(Player player, Dimension dimension, Location start, int seconds) {
            this.player = player;
            this.dimension = dimension;
            this.start = start;
            this.seconds = seconds;
        }

        private void stopTask() {
            ScheduledTask current = task;
            if (current != null) {
                current.cancel();
            }
            player.hideBossBar(bar);
        }
    }

    private static final Title.Times TIMES =
            Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ofMillis(200));

    private static final String[] SPINNER = {"◐", "◓", "◑", "◒"};

    private final Plugin plugin;
    private final ConfigManager config;
    private final DataRepository data;
    private final SchedulerUtil scheduler;
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, Long> protection = new ConcurrentHashMap<>();

    public FeatureManager(Plugin plugin, ConfigManager config, DataRepository data, SchedulerUtil scheduler) {
        this.plugin = plugin;
        this.config = config;
        this.data = data;
        this.scheduler = scheduler;
    }

    public long cooldownSeconds(Player player) {
        if (player.hasPermission("winzenrtp.bypass.cooldown")) {
            return 0;
        }
        long millis = data.cooldownEnd(player.getUniqueId()) - System.currentTimeMillis();
        return millis <= 0 ? 0 : (millis + 999) / 1000;
    }

    public String displayName(Dimension dimension) {
        return switch (dimension) {
            case OVERWORLD -> "Overworld";
            case NETHER -> "Nether";
            case END -> "The End";
        };
    }

    public void request(Player player, Dimension dimension) {
        if (!player.hasPermission("winzenrtp.use")) {
            config.send(player, "no-permission");
            return;
        }
        if (isBlocked(player, dimension)) {
            config.send(player, "locked", "dimension", displayName(dimension));
            return;
        }
        long wait = cooldownSeconds(player);
        if (wait > 0) {
            config.send(player, "cooldown", "seconds", Long.toString(wait));
            return;
        }
        if (findWorld(dimension) == null) {
            config.send(player, "no-world", "dimension", displayName(dimension));
            return;
        }
        int seconds = Math.max(0, config.config().getInt("countdown-seconds", 5));
        Session session = new Session(player, dimension, player.getLocation(), seconds);
        if (sessions.putIfAbsent(player.getUniqueId(), session) != null) {
            config.send(player, "busy");
            return;
        }
        session.task = scheduler.repeatForPlayer(player, () -> tick(player, session), 2L);
        if (session.task == null) {
            sessions.remove(player.getUniqueId(), session);
        }
    }

    private void tick(Player player, Session session) {
        if (sessions.get(player.getUniqueId()) != session) {
            session.stopTask();
            return;
        }
        int frame = session.frame++;
        String name = displayName(session.dimension);
        if (session.searching) {
            String spinner = SPINNER[frame % SPINNER.length];
            session.bar.name(config.frame("bossbar-searching", frame, "spinner", spinner));
            return;
        }
        int total = session.seconds * 10;
        if (frame >= total) {
            session.searching = true;
            World world = findWorld(session.dimension);
            if (world == null) {
                fail(player, session, "no-world");
                return;
            }
            session.bar.progress(1f);
            player.clearTitle();
            config.send(player, "searching");
            search(player, session, world, Math.max(1, config.config().getInt("max-attempts", 40)));
            return;
        }
        int left = session.seconds - frame / 10;
        String number = Integer.toString(left);
        boolean pulse = frame % 10 < 5;
        player.showTitle(Title.title(
                config.frame("countdown-title", frame, "seconds", number,
                        "left", pulse ? "»»" : "›", "right", pulse ? "««" : "‹"),
                config.frame("countdown-subtitle", frame, "dimension", name),
                TIMES));
        session.bar.name(config.frame("bossbar", frame, "seconds", number, "dimension", name));
        session.bar.progress(Math.max(0f, 1f - (float) frame / total));
        player.showBossBar(session.bar);
        if (frame % 10 == 0) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f,
                    Math.min(2f, 0.8f + 0.2f * (session.seconds - left)));
        }
        // Rising double helix around the player
        double angle = frame * 0.5;
        double height = (frame % 20) * 0.11;
        for (int side = 0; side < 2; side++) {
            double turn = angle + side * Math.PI;
            player.getWorld().spawnParticle(Particle.END_ROD,
                    player.getLocation().add(Math.cos(turn), height, Math.sin(turn)), 1, 0, 0, 0, 0);
        }
    }

    private void celebrate(Player player, Location target) {
        String word = config.raw("success-word");
        String x = Integer.toString(target.getBlockX());
        String y = Integer.toString(target.getBlockY());
        String z = Integer.toString(target.getBlockZ());
        player.playSound(target, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
        player.playSound(target, Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.4f);
        player.spawnParticle(Particle.TOTEM_OF_UNDYING, target.clone().add(0, 1, 0), 80, 0.5, 0.8, 0.5, 0.3);
        // Typewriter reveal followed by a shimmer
        scheduler.animate(player, 2L, frame -> {
            player.showTitle(Title.title(
                    config.frame("success-title", frame, "word",
                            word.substring(0, Math.min(word.length(), frame + 1))),
                    config.frame("success-subtitle", frame, "x", x, "y", y, "z", z),
                    TIMES));
            return frame < 30;
        });
    }

    private void search(Player player, Session session, World world, int attemptsLeft) {
        if (sessions.get(player.getUniqueId()) != session) {
            return;
        }
        if (attemptsLeft <= 0) {
            fail(player, session, "no-safe-location");
            return;
        }
        String path = "dimensions." + session.dimension.id() + ".";
        int min = Math.max(0, config.config().getInt(path + "min-radius", 500));
        int max = Math.max(min + 1, config.config().getInt(path + "max-radius", 5000));
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double angle = random.nextDouble(Math.PI * 2);
        // sqrt spreads points evenly over the area
        double radius = Math.sqrt(random.nextDouble((double) min * min, (double) max * max));
        int x = config.config().getInt(path + "center-x") + (int) Math.round(Math.cos(angle) * radius);
        int z = config.config().getInt(path + "center-z") + (int) Math.round(Math.sin(angle) * radius);

        if (!world.getWorldBorder().isInside(new Location(world, x + 0.5, 64, z + 0.5))) {
            // Outside the border: retry on the next tick
            scheduler.forPlayer(player, () -> search(player, session, world, attemptsLeft - 1));
            return;
        }
        world.getChunkAtAsync(x >> 4, z >> 4).whenComplete((chunk, error) -> {
            if (error != null) {
                scheduler.forPlayer(player, () -> search(player, session, world, attemptsLeft - 1));
                return;
            }
            scheduler.region(world, x >> 4, z >> 4, () -> {
                Location safe = findSafe(world, session.dimension, x, z);
                scheduler.forPlayer(player, () -> {
                    if (safe == null) {
                        search(player, session, world, attemptsLeft - 1);
                    } else {
                        teleport(player, session, safe);
                    }
                });
            });
        });
    }

    private Location findSafe(World world, Dimension dimension, int x, int z) {
        if (dimension != Dimension.NETHER) {
            int y = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            return y > world.getMinHeight() && isSafe(world, x, y, z) ? new Location(world, x + 0.5, y + 1, z + 0.5) : null;
        }
        // Scan downward from below the Nether roof
        for (int y = Math.min(120, world.getMaxHeight() - 3); y > world.getMinHeight() + 1; y--) {
            if (isSafe(world, x, y, z)) {
                return new Location(world, x + 0.5, y + 1, z + 0.5);
            }
        }
        return null;
    }

    private boolean isSafe(World world, int x, int floorY, int z) {
        Block floor = world.getBlockAt(x, floorY, z);
        Material type = floor.getType();
        if (!type.isSolid() || type == Material.MAGMA_BLOCK || type == Material.CACTUS
                || type == Material.CAMPFIRE || type == Material.SOUL_CAMPFIRE
                || type == Material.POINTED_DRIPSTONE || type == Material.BEDROCK) {
            return false;
        }
        return isClear(floor.getRelative(0, 1, 0)) && isClear(floor.getRelative(0, 2, 0));
    }

    private boolean isClear(Block block) {
        Material type = block.getType();
        return block.isPassable() && !block.isLiquid() && type != Material.FIRE && type != Material.SOUL_FIRE
                && type != Material.POWDER_SNOW && type != Material.SWEET_BERRY_BUSH
                && type != Material.NETHER_PORTAL && type != Material.END_PORTAL;
    }

    private void teleport(Player player, Session session, Location target) {
        if (sessions.get(player.getUniqueId()) != session) {
            return;
        }
        if (isBlocked(player, session.dimension)) {
            fail(player, session, "locked");
            return;
        }
        target.setYaw(player.getLocation().getYaw());
        player.teleportAsync(target, PlayerTeleportEvent.TeleportCause.PLUGIN).whenComplete((success, error) -> {
            sessions.remove(player.getUniqueId(), session);
            scheduler.forPlayer(player, () -> {
                session.stopTask();
                if (error != null || !Boolean.TRUE.equals(success)) {
                    config.send(player, "cancel-generic");
                    return;
                }
                long now = System.currentTimeMillis();
                long cooldown = Math.max(0, config.config().getLong("cooldown-seconds", 60));
                data.setCooldownEnd(player.getUniqueId(), now + cooldown * 1000);
                protection.put(player.getUniqueId(),
                        now + Math.max(0, config.config().getLong("protection-seconds", 8)) * 1000);
                player.setFallDistance(0f);
                celebrate(player, target);
            });
        });
    }

    private void fail(Player player, Session session, String messageKey) {
        if (sessions.remove(player.getUniqueId(), session)) {
            session.stopTask();
            player.clearTitle();
            config.send(player, messageKey, "dimension", displayName(session.dimension));
        }
    }

    public boolean isBlocked(Player player, Dimension dimension) {
        return data.isLocked(dimension) && !player.hasPermission("winzenrtp.bypass.lock");
    }

    private World findWorld(Dimension dimension) {
        String name = config.config().getString("dimensions." + dimension.id() + ".world", "");
        World configured = Bukkit.getWorld(name);
        if (configured != null && configured.getEnvironment() == dimension.environment) {
            return configured;
        }
        return Bukkit.getWorlds().stream()
                .filter(world -> world.getEnvironment() == dimension.environment)
                .findFirst().orElse(null);
    }

    public Location startOf(Player player) {
        Session session = sessions.get(player.getUniqueId());
        return session == null ? null : session.start;
    }

    public void cancel(Player player, String messageKey) {
        Session session = sessions.remove(player.getUniqueId());
        if (session != null) {
            session.stopTask();
            player.clearTitle();
            config.send(player, messageKey);
        }
    }

    public void cancelDimension(Dimension dimension) {
        sessions.forEach((id, session) -> {
            Player player = Bukkit.getPlayer(id);
            if (session.dimension == dimension && player != null) {
                scheduler.forPlayer(player, () -> {
                    if (sessions.get(id) == session && isBlocked(player, dimension)) {
                        fail(player, session, "locked");
                    }
                });
            }
        });
    }

    public boolean isProtected(UUID id) {
        Long end = protection.get(id);
        if (end == null) {
            return false;
        }
        if (end <= System.currentTimeMillis()) {
            protection.remove(id);
            return false;
        }
        return true;
    }

    public void forget(UUID id) {
        Session session = sessions.remove(id);
        if (session != null) {
            session.stopTask();
        }
        protection.remove(id);
    }

    public void cancelAll() {
        sessions.values().forEach(Session::stopTask);
        sessions.clear();
    }

    public void shutdown() {
        cancelAll();
        protection.clear();
        scheduler.cancelAll();
        plugin.getLogger().info("All RTP tasks stopped.");
    }
}
