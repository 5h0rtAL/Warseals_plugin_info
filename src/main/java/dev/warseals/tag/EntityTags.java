package dev.warseals.tag;

import dev.warseals.Warseals;
import dev.warseals.item.SealItems;
import dev.warseals.item.SpecialItem;
import dev.warseals.model.SealData;
import dev.warseals.mythic.MythicItems;
import dev.warseals.mythic.MythicWeapon;
import dev.warseals.secret.SecretBlade;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Warseals' own entity tags (the scoreboard tags that {@code /tag} and {@code @e[tag=...]} use). Every tag starts
 * with "warseals." and the plugin only ever adds or removes tags with that start, so tags of your own are left alone.
 *
 * <ul>
 *   <li>A dropped Warseals item (and a thrown Skyrend) gets {@code warseals.item} plus the item's own tags,
 *       e.g. {@code warseals.gravebreaker}, {@code warseals.valor_token}, {@code warseals.emberfall}.</li>
 *   <li>A player gets {@code warseals.seal.<seal>} and {@code warseals.rank.<rank>} for the seal they bear,
 *       and {@code warseals.holding.<item>} for each Warseals item in their main hand or offhand.</li>
 * </ul>
 */
public final class EntityTags implements Listener {
    public static final String PREFIX = "warseals.";
    private final Warseals plugin;
    private BukkitTask task;

    public EntityTags(Warseals plugin) { this.plugin = plugin; }

    private boolean on() { return plugin.cfg().raw().getBoolean("entity-tags", true); }

    // ------------------------------------------------------------------ what each item is called

    /**
     * The item's own tag names without the "warseals." start, most specific last. Empty for anything that
     * isn't a Warseals item. A seal is [seal, seal.pyrebrand, rank.knight]; a Mythical Weapon is [mythic, emberfall];
     * the Gravebreaker is [gravebreaker]; every other item is its id, e.g. [valor_token].
     */
    public static List<String> itemTags(ItemStack it) {
        List<String> out = new ArrayList<>();
        if (it == null || it.isEmpty() || !it.hasItemMeta()) return out;
        Optional<SealData> seal = SealItems.read(it);
        if (seal.isPresent()) {
            out.add("seal");
            out.add("seal." + seal.get().type().id());
            out.add("rank." + seal.get().tier().id());
            return out;
        }
        Optional<MythicWeapon> mythic = MythicItems.weapon(it);
        if (mythic.isPresent()) {
            out.add("mythic");
            out.add(mythic.get().id());
            return out;
        }
        if (SecretBlade.is(it)) { out.add(SecretBlade.ID); return out; }
        SpecialItem.of(it).ifPresent(s -> out.add(s.id()));
        return out;
    }

    /** The one tag that names this exact item: "seal.pyrebrand", "emberfall", "gravebreaker", "valor_token"... */
    public static Optional<String> mainTag(ItemStack it) {
        List<String> tags = itemTags(it);
        if (tags.isEmpty()) return Optional.empty();
        return Optional.of(tags.get(0).equals("seal") ? tags.get(1) : tags.get(tags.size() - 1));
    }

    /** Every tag name a server can see, for the admin menu and the docs. */
    public static List<String> allTagNames() {
        List<String> out = new ArrayList<>();
        out.add(PREFIX + "item");
        out.add(PREFIX + "seal");
        for (var t : dev.warseals.model.SealType.values()) out.add(PREFIX + "seal." + t.id());
        for (var t : dev.warseals.model.Tier.values()) out.add(PREFIX + "rank." + t.id());
        out.add(PREFIX + "tarnished");
        for (SpecialItem s : SpecialItem.values()) out.add(PREFIX + s.id());
        out.add(PREFIX + "mythic");
        for (MythicWeapon w : MythicWeapon.values()) out.add(PREFIX + w.id());
        out.add(PREFIX + SecretBlade.ID);
        out.add(PREFIX + "holding.<item>");
        return out;
    }

    // ------------------------------------------------------------------ applying them

    /** Makes the entity's "warseals." tags exactly the given set, leaving every other tag alone. */
    static void sync(Entity e, Set<String> wanted) {
        for (String t : new ArrayList<>(e.getScoreboardTags())) {
            if (t.startsWith(PREFIX) && !wanted.contains(t)) e.removeScoreboardTag(t);
        }
        for (String t : wanted) if (!e.getScoreboardTags().contains(t)) e.addScoreboardTag(t);
    }

    private static Set<String> forItem(ItemStack it) {
        Set<String> out = new LinkedHashSet<>();
        List<String> tags = itemTags(it);
        if (tags.isEmpty()) return out;
        out.add(PREFIX + "item");
        for (String t : tags) out.add(PREFIX + t);
        return out;
    }

    public void tagItemEntity(Item item) {
        if (!on()) return;
        Set<String> tags = forItem(item.getItemStack());
        if (!tags.isEmpty()) sync(item, tags);
    }

    public void tagPlayer(Player p) {
        Set<String> wanted = new LinkedHashSet<>();
        if (on()) {
            if (plugin.cfg().sealsOn()) {
                wanted.add(PREFIX + "seal." + plugin.store().type(p).id());
                wanted.add(PREFIX + "rank." + plugin.store().tier(p).id());
                if (plugin.store().tarnished(p)) wanted.add(PREFIX + "tarnished");
            }
            for (ItemStack held : new ItemStack[]{p.getInventory().getItemInMainHand(), p.getInventory().getItemInOffHand()}) {
                List<String> tags = itemTags(held);
                for (String t : tags) wanted.add(PREFIX + "holding." + t);
            }
        }
        sync(p, wanted);
    }

    /** Keeps every online player's tags current (twice a second: cheap, and catches every way a held item changes). */
    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) tagPlayer(p);
        }, 20, 10);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent e) { tagItemEntity(e.getEntity()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) { tagItemEntity(e.getItemDrop()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(EntitySpawnEvent e) {
        if (e.getEntity() instanceof Item item) tagItemEntity(item);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onThrow(ProjectileLaunchEvent e) {
        if (!on() || !(e.getEntity() instanceof Trident trident)) return;
        Set<String> tags = forItem(trident.getItemStack());
        if (!tags.isEmpty()) sync(trident, tags);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (e.getPlayer().isOnline()) tagPlayer(e.getPlayer()); }, 5);
    }
}
