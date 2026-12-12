package dev.warseals.trim.ability;

import dev.warseals.Warseals;
import dev.warseals.data.ValorService;
import dev.warseals.gui.Menu;
import dev.warseals.item.Keys;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Wayfinder: pick a player's head from a menu; a compass then points at them for a while. */
public final class WayfinderCompass {
    private record Track(UUID target, long until) { }

    private final Warseals plugin;
    private final Map<UUID, Track> tracks = new HashMap<>();

    public WayfinderCompass(Warseals plugin) { this.plugin = plugin; }

    /** Opens the menu. The cooldown starts only once a player is picked, so this returns false. */
    public boolean open(TrimContext c) {
        Player p = c.player();
        List<Player> others = new ArrayList<>();
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (!o.equals(p) && o.getGameMode() != GameMode.SPECTATOR) others.add(o);
        }
        if (others.isEmpty()) { c.fail("There is nobody else online to track."); return false; }
        int rows = Math.min(6, Math.max(1, (others.size() + 8) / 9));
        Menu m = new Menu(rows, "<dark_gray>Wayfinder: who do you seek?");
        for (int i = 0; i < Math.min(others.size(), rows * 9); i++) {
            Player o = others.get(i);
            ItemStack head = Menu.icon(Material.PLAYER_HEAD, "<gold>" + o.getName(),
                    "<gray>Track " + o.getName() + " for " + (int) c.stat("track-seconds") + "s.", "", "<yellow>Click to track");
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(o);
            head.setItemMeta(meta);
            UUID id = o.getUniqueId();
            m.button(i, head, e -> {
                p.closeInventory();
                Player target = Bukkit.getPlayer(id);
                if (target == null) { p.sendMessage(Text.msg("<red>They left.")); return; }
                if (!plugin.trims().has(p, TrimType.WAYFINDER)) return;
                if (plugin.trims().remainingMillis(p) > 0 && !p.hasPermission("warseals.bypass.cooldown")) return;
                start(p, target, c.stat("track-seconds"));
                plugin.trims().startCooldown(p);
            });
        }
        m.open(p);
        return false;
    }

    private void start(Player p, Player target, double seconds) {
        tracks.put(p.getUniqueId(), new Track(target.getUniqueId(), System.currentTimeMillis() + (long) (seconds * 1000)));
        ItemStack compass = findCompass(p);
        if (compass == null) {
            compass = Menu.icon(Material.COMPASS, "<#B5874A>Wayfinder's Compass", "<gray>Points at the player you seek.");
            compass.editPersistentDataContainer(pdc -> pdc.set(Keys.WAYFINDER, PersistentDataType.BYTE, (byte) 1));
            ValorService.giveOrDrop(p, compass);
        }
        update(p);
        p.sendMessage(Text.msg("<#B5874A>Your compass now seeks <gold>" + target.getName() + "</gold> for " + (int) seconds + "s."));
    }

    public void tick() {
        long now = System.currentTimeMillis();
        for (UUID id : tracks.keySet().toArray(new UUID[0])) {
            Player p = Bukkit.getPlayer(id);
            Track t = tracks.get(id);
            if (p == null) { tracks.remove(id); continue; }
            if (t.until <= now || Bukkit.getPlayer(t.target) == null) { stop(p); continue; }
            update(p);
        }
    }

    private void update(Player p) {
        Track t = tracks.get(p.getUniqueId());
        Player target = t == null ? null : Bukkit.getPlayer(t.target);
        if (target == null) return;
        ItemStack[] items = p.getInventory().getContents();
        for (int i = 0; i < items.length; i++) {
            if (!isCompass(items[i])) continue;
            CompassMeta meta = (CompassMeta) items[i].getItemMeta();
            meta.setLodestone(target.getLocation());
            meta.setLodestoneTracked(false);
            meta.displayName(Text.item("<#B5874A>Seeking: <gold>" + target.getName()));
            items[i].setItemMeta(meta);
            p.getInventory().setItem(i, items[i]);
        }
    }

    public void stop(Player p) {
        Track t = tracks.remove(p.getUniqueId());
        ItemStack[] items = p.getInventory().getContents();
        for (int i = 0; i < items.length; i++) if (isCompass(items[i])) p.getInventory().setItem(i, null);
        if (t != null) p.sendMessage(Text.msg("<gray>Your Wayfinder's Compass fades."));
    }

    private ItemStack findCompass(Player p) {
        for (ItemStack it : p.getInventory().getContents()) if (isCompass(it)) return it;
        return null;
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
        Location a = p.getLocation(), b = target.getLocation();
        return "<#B5874A>⌖ " + target.getName() + " " + Math.round(a.distance(b)) + "m " + left + "s";
    }

    private static String worldName(World w) {
        return switch (w.getEnvironment()) {
            case NETHER -> "the Nether";
            case THE_END -> "the End";
            default -> w.getName();
        };
    }
}
