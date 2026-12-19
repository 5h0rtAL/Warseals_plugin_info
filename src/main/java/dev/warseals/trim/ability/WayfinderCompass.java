package dev.warseals.trim.ability;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.fx.Fx;
import dev.warseals.gui.DepositMenu;
import dev.warseals.gui.Menu;
import dev.warseals.item.Keys;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Wayfinder: the Hunt. Put an item a player made or owned into the menu (or their head) and you pick up their trail:
 * a line of particles only you can see leads you to them. Both of you are told when the hunt starts, and an ominous
 * warning shows on both screens when you get within 100 blocks.
 */
public final class WayfinderCompass {
    private static final int INPUT = 13, INFO = 11, START = 15;

    private static final class Track {
        final UUID target;
        final long until;
        boolean warned;
        Track(UUID target, long until) { this.target = target; this.until = until; }
    }

    private final Warseals plugin;
    private final Map<UUID, Track> tracks = new HashMap<>();

    public WayfinderCompass(Warseals plugin) { this.plugin = plugin; }

    private double stat(String key) { return plugin.cfg().trimStat(TrimType.WAYFINDER, "ability." + key); }

    /** Opens the menu. The cooldown starts only once a hunt begins, so this returns false. */
    public boolean open(TrimContext c) {
        Player p = c.player();
        DepositMenu m = new DepositMenu(3, "<dark_gray>Wayfinder: whose trail?", Set.of(INPUT));
        m.set(INFO, Menu.icon(Material.COMPASS, "<#B5874A><bold>The Hunt",
                "<gray>Put in an item a player crafted",
                "<gray>or owned (tools, armor, weapons),",
                "<gray>or their head, then press Hunt.",
                "",
                "<gray>A trail only you can see leads you",
                "<gray>to them for " + (int) stat("track-seconds") + "s. You get the item back."));
        m.button(START, startIcon(null), e -> begin(p, m));
        m.onChange(() -> m.button(START, startIcon(ownerOf(m.getInventory().getItem(INPUT))), e -> begin(p, m)));
        m.frame(Material.BROWN_STAINED_GLASS_PANE, Material.BLACK_STAINED_GLASS_PANE);
        m.open(p);
        p.playSound(p.getLocation(), Sound.ITEM_LODESTONE_COMPASS_LOCK, 1f, 0.8f);
        return false;
    }

    private ItemStack startIcon(OfflinePlayer who) {
        if (who == null) {
            return Menu.icon(Material.GRAY_DYE, "<gray>Hunt", "<dark_gray>Put an item in the empty slot.");
        }
        String name = who.getName() == null ? "someone" : who.getName();
        return Menu.icon(Material.ENDER_EYE, "<gold>Hunt " + name,
                who.isOnline() ? "<green>" + name + " is online." : "<red>" + name + " is not online.", "", "<yellow>Click to start the hunt");
    }

    private void begin(Player p, DepositMenu m) {
        ItemStack item = m.getInventory().getItem(INPUT);
        OfflinePlayer who = ownerOf(item);
        if (who == null) { p.sendMessage(Text.msg("<red>That item carries no one's trail. Use something a player crafted or owned.")); return; }
        Player target = who.getPlayer();
        if (target == null) { p.sendMessage(Text.msg("<red>" + who.getName() + " is not online.")); return; }
        if (target.equals(p)) { p.sendMessage(Text.msg("<red>That trail leads back to you.")); return; }
        if (!plugin.trims().has(p, TrimType.WAYFINDER)) return;
        long left = plugin.trims().remainingMillis(p);
        if (left > 0 && !p.hasPermission("warseals.bypass.cooldown")) {
            p.sendMessage(Text.msg("<red>The Hunt is ready in " + (left + 999) / 1000 + "s."));
            return;
        }
        p.closeInventory();   // gives the item back
        start(p, target, stat("track-seconds"));
        plugin.trims().startCooldown(p);
    }

    /** Who an item leads to: the player who last owned it, else who made it, else whose head it is. */
    public static OfflinePlayer ownerOf(ItemStack it) {
        if (it == null || it.isEmpty()) return null;
        var pdc = it.getPersistentDataContainer();
        String id = pdc.get(Keys.OWNER, PersistentDataType.STRING);
        if (id == null) id = pdc.get(Keys.MAKER, PersistentDataType.STRING);
        if (id != null) {
            try { return Bukkit.getOfflinePlayer(UUID.fromString(id)); } catch (IllegalArgumentException ignored) { }
        }
        if (it.getType() == Material.PLAYER_HEAD && it.getItemMeta() instanceof SkullMeta sm && sm.getOwningPlayer() != null) {
            return sm.getOwningPlayer();
        }
        return null;
    }

    private void start(Player p, Player target, double seconds) {
        tracks.put(p.getUniqueId(), new Track(target.getUniqueId(), System.currentTimeMillis() + (long) (seconds * 1000)));
        p.sendMessage(Text.msg("<#B5874A>You picked up <gold>" + target.getName() + "</gold>'s trail. Follow the light for " + (int) seconds + "s."));
        p.playSound(p.getLocation(), Sound.ITEM_LODESTONE_COMPASS_LOCK, 1.2f, 0.6f);
        p.playSound(p.getLocation(), Sound.ENTITY_WOLF_GROWL, 0.6f, 0.8f);
        target.sendMessage(Text.msg("<dark_red>A chill runs down your spine. <gray>Someone has picked up your trail."));
        target.playSound(target.getLocation(), Sound.AMBIENT_CAVE, 1f, 0.7f);
        update(p, true);
    }

    /** Every 10 ticks: draw each hunter's trail and check the distance. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (UUID id : tracks.keySet().toArray(new UUID[0])) {
            Player p = Bukkit.getPlayer(id);
            Track t = tracks.get(id);
            if (p == null) { tracks.remove(id); continue; }
            if (t.until <= now || Bukkit.getPlayer(t.target) == null) { stop(p); continue; }
            update(p, false);
        }
    }

    private void update(Player p, boolean first) {
        Track t = tracks.get(p.getUniqueId());
        Player target = t == null ? null : Bukkit.getPlayer(t.target);
        if (target == null || !target.getWorld().equals(p.getWorld())) return;
        Location from = p.getLocation().add(0, 1.1, 0);
        Location to = target.getLocation().add(0, 1, 0);
        Vector d = to.toVector().subtract(from.toVector());
        double dist = d.length();
        if (dist < 0.5) return;
        Vector n = d.clone().multiply(1 / dist);
        // a trail of light only the hunter can see, from their chest toward the hunted
        Particle.DustOptions gold = Fx.dust(0xE8B04A, 0.9f), amber = Fx.dust(0xB5874A, 1.3f);
        double reach = Math.min(dist - 0.5, 14);
        for (double s = 1.2; s <= reach; s += 0.6) {
            Location l = from.clone().add(n.clone().multiply(s));
            l.add(0, Math.sin(s * 0.9 + System.currentTimeMillis() / 150.0) * 0.08, 0);
            Particles.spawnFor(p, Particle.DUST, l, 1, 0, 0, 0, 0, s > reach - 1.3 ? amber : gold);
        }
        Particles.spawnFor(p, Particle.END_ROD, from.clone().add(n.clone().multiply(Math.min(reach, 3))), 1, 0, 0, 0, 0);
        double near = stat("near-distance");
        if (dist <= near && !t.warned) {
            t.warned = true;
            Title.Times times = Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2500), Duration.ofMillis(900));
            p.showTitle(Title.title(Text.mm("<dark_red>They are close"), Text.mm("<gray>" + target.getName() + " is within " + (int) near + " blocks"), times));
            target.showTitle(Title.title(Text.mm("<dark_red>You are being hunted"), Text.mm("<gray>Something is closing in..."), times));
            p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.5f, 0.8f);
            target.playSound(target.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.5f, 0.8f);
            target.playSound(target.getLocation(), Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD, 1f, 0.6f);
        } else if (dist > near + 20 && t.warned) {
            t.warned = false;   // they got away: warn again next time
        }
    }

    public void stop(Player p) {
        Track t = tracks.remove(p.getUniqueId());
        // old compasses from before the hunt existed
        ItemStack[] items = p.getInventory().getContents();
        for (int i = 0; i < items.length; i++) if (isCompass(items[i])) p.getInventory().setItem(i, null);
        if (t != null && p.isOnline()) p.sendMessage(Text.msg("<gray>The trail goes cold."));
    }

    public static boolean isCompass(ItemStack it) {
        return it != null && it.getType() == Material.COMPASS
                && it.getPersistentDataContainer().has(Keys.WAYFINDER, PersistentDataType.BYTE);
    }

    public String hud(Player p) {
        Track t = tracks.get(p.getUniqueId());
        Player target = t == null ? null : Bukkit.getPlayer(t.target);
        if (target == null) return null;
        long left = (t.until - System.currentTimeMillis() + 999) / 1000;
        if (!target.getWorld().equals(p.getWorld())) {
            return "<#B5874A>⌖ " + target.getName() + " is in " + worldName(target.getWorld()) + " " + left + "s";
        }
        return "<#B5874A>⌖ " + target.getName() + " " + Math.round(p.getLocation().distance(target.getLocation())) + "m " + left + "s";
    }

    private static String worldName(World w) {
        return switch (w.getEnvironment()) {
            case NETHER -> "the Nether";
            case THE_END -> "the End";
            default -> w.getName();
        };
    }
}
