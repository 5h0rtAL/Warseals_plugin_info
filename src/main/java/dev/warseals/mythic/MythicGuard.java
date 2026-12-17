package dev.warseals.mythic;

import dev.warseals.Warseals;
import dev.warseals.gui.Menu;
import dev.warseals.lang.Lang;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps Mythical Weapons from being lost, and removes copies whose claim was reset.
 * On the ground a weapon is invulnerable (fire, lava, cactus, explosions), never despawns,
 * and is carried back up if it falls into the void.
 */
public final class MythicGuard implements Listener {
    private final Warseals plugin;
    private final Set<UUID> tracked = new HashSet<>();

    public MythicGuard(Warseals plugin) {
        this.plugin = plugin;
        for (World w : Bukkit.getWorlds()) for (Item i : w.getEntitiesByClass(Item.class)) protect(i);
        Bukkit.getScheduler().runTaskTimer(plugin, this::watchGround, 5, 5);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> Bukkit.getOnlinePlayers().forEach(this::verify), 20, 20);
    }

    private boolean live(ItemStack it) {
        Optional<MythicWeapon> w = MythicItems.weapon(it);
        Optional<UUID> inst = MythicItems.instance(it);
        return w.isPresent() && inst.isPresent() && plugin.mythics().book().isLive(w.get().id(), inst.get());
    }

    // ------------------------------------------------------------------ in inventories

    /** Shatters dead copies in the player's inventory, cursor and open container; refreshes stale text. */
    public void verify(Player p) {
        boolean shattered = scan(p, p.getInventory());
        ItemStack cursor = p.getItemOnCursor();
        if (MythicItems.isMythic(cursor) && !live(cursor)) { p.setItemOnCursor(null); shattered |= tell(p, cursor); }
        Inventory top = p.getOpenInventory().getTopInventory();
        if (!(top.getHolder() instanceof Menu) && top != p.getInventory()) shattered |= scan(p, top);
        if (shattered) p.updateInventory();
    }

    private boolean scan(Player p, Inventory inv) {
        boolean any = false;
        ItemStack[] contents = inv.getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack it = contents[i];
            if (!MythicItems.isMythic(it)) continue;
            if (!live(it)) {
                inv.setItem(i, null);
                any |= tell(p, it);
            } else {
                MythicItems.refreshIfStale(it, plugin.cfg());
            }
        }
        return any;
    }

    private boolean tell(Player p, ItemStack it) {
        MythicItems.weapon(it).ifPresent(w -> p.sendMessage(Lang.msg("mythic.shattered", Lang.comp("weapon", MythicItems.name(w)))));
        p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        return true;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) { Bukkit.getScheduler().runTask(plugin, () -> verify(e.getPlayer())); }

    @EventHandler
    public void onHeld(PlayerItemHeldEvent e) { Bukkit.getScheduler().runTask(plugin, () -> verify(e.getPlayer())); }

    @EventHandler
    public void onOpen(InventoryOpenEvent e) {
        if (e.getPlayer() instanceof Player p) Bukkit.getScheduler().runTask(plugin, () -> verify(p));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        ItemStack it = e.getItem().getItemStack();
        if (!MythicItems.isMythic(it) || live(it)) return;
        e.setCancelled(true);
        e.getItem().remove();
        if (e.getEntity() instanceof Player p) tell(p, it);
    }

    // ------------------------------------------------------------------ on the ground

    private void protect(Item item) {
        if (!MythicItems.isMythic(item.getItemStack())) return;
        item.setInvulnerable(true);
        item.setUnlimitedLifetime(true);
        tracked.add(item.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(ItemSpawnEvent e) { protect(e.getEntity()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) { protect(e.getItemDrop()); }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) if (en instanceof Item i) protect(i);
    }

    private void watchGround() {
        for (Iterator<UUID> it = tracked.iterator(); it.hasNext(); ) {
            Entity e = Bukkit.getEntity(it.next());
            if (!(e instanceof Item item) || !item.isValid()) { it.remove(); continue; }
            if (!live(item.getItemStack())) { item.remove(); it.remove(); continue; }
            if (item.getLocation().getY() < item.getWorld().getMinHeight() - 5) rescue(item);
        }
    }

    /** Out of the void: to the thrower's spawn point if they're online, else the surface above, else world spawn. */
    private void rescue(Item item) {
        Location to = null;
        UUID thrower = item.getThrower();
        Player owner = thrower == null ? null : Bukkit.getPlayer(thrower);
        if (owner != null) {
            to = owner.getRespawnLocation();
            if (to == null) to = owner.getWorld().getSpawnLocation();
        } else {
            World w = item.getWorld();
            Block top = w.getHighestBlockAt(item.getLocation().getBlockX(), item.getLocation().getBlockZ());
            if (!top.getType().isAir() && top.getY() > w.getMinHeight()) to = top.getLocation().add(0.5, 1.2, 0.5);
            else to = w.getSpawnLocation();
        }
        item.setVelocity(new Vector());
        item.teleport(to);
        item.setFallDistance(0);
        if (owner != null) {
            Player who = owner;
            MythicItems.weapon(item.getItemStack()).ifPresent(w ->
                    who.sendMessage(Lang.msg("mythic.returned", Lang.comp("weapon", MythicItems.name(w)), Lang.str("player", who.getName()))));
        }
    }
}
