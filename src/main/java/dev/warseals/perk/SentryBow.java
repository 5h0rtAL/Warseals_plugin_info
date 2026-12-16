package dev.warseals.perk;

import dev.warseals.Warseals;
import dev.warseals.item.Keys;
import dev.warseals.item.Text;
import dev.warseals.trim.TrimType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import io.papermc.paper.event.entity.EntityLoadCrossbowEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

/**
 * Sentry's perk: bows and crossbows never need arrows (a Sentry's Arrow appears while you hold one and vanishes
 * when you put it away) and every fully drawn shot hits like Power V. To stop spam, every shot puts the bow on a
 * short cooldown and shots don't leave arrows to pick up.
 */
public final class SentryBow implements Listener {
    private final Warseals plugin;

    public SentryBow(Warseals plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20, 5);
    }

    private boolean sentry(Player p) { return plugin.cfg().perk("sentry") && plugin.trims().has(p, TrimType.SENTRY); }

    private static boolean ranged(ItemStack it) {
        return it != null && (it.getType() == Material.BOW || it.getType() == Material.CROSSBOW);
    }

    // ------------------------------------------------------------------ the arrow that never runs out

    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean holding = sentry(p) && (ranged(p.getInventory().getItemInMainHand()) || ranged(p.getInventory().getItemInOffHand()));
            boolean phantom = false, real = false;
            for (ItemStack it : p.getInventory().getContents()) {
                if (it == null || !Tag.ITEMS_ARROWS.isTagged(it.getType())) continue;
                if (isPhantom(it)) phantom = true; else real = true;
            }
            if (!holding || real) { if (phantom) removePhantoms(p); continue; }
            if (!phantom) givePhantom(p.getInventory());
        }
    }

    private static void givePhantom(PlayerInventory inv) {
        ItemStack arrow = dev.warseals.gui.Menu.icon(Material.ARROW, "<gray>Sentry's Arrow", "<dark_gray>Never runs out.");
        arrow.editPersistentDataContainer(pdc -> pdc.set(Keys.PHANTOM_ARROW, PersistentDataType.BYTE, (byte) 1));
        for (int slot = 35; slot >= 9; slot--) {
            ItemStack cur = inv.getItem(slot);
            if (cur == null || cur.isEmpty()) { inv.setItem(slot, arrow); return; }
        }
        int free = inv.firstEmpty();
        if (free >= 0 && free < 36) inv.setItem(free, arrow);
    }

    public static boolean isPhantom(ItemStack it) {
        return it != null && !it.isEmpty() && it.getPersistentDataContainer().has(Keys.PHANTOM_ARROW, PersistentDataType.BYTE);
    }

    public static void removePhantoms(Player p) {
        ItemStack[] items = p.getInventory().getContents();
        for (int i = 0; i < items.length; i++) if (isPhantom(items[i])) p.getInventory().setItem(i, null);
        if (isPhantom(p.getItemOnCursor())) p.setItemOnCursor(null);
    }

    // ------------------------------------------------------------------ shooting

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || !sentry(p) || e.getBow() == null) return;
        e.setConsumeItem(false);
        if (e.getProjectile() instanceof AbstractArrow a) {
            a.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
            // a full draw hits like Power V (vanilla: 2 + 0.5 per level + 0.5)
            boolean full = e.getBow().getType() == Material.CROSSBOW || e.getForce() >= 0.95f;
            if (full) a.setDamage(Math.max(a.getDamage(), plugin.cfg().perkNum("sentry-full-draw-damage", 5.0)));
        }
        int cd = (int) Math.round(plugin.cfg().perkNum("sentry-bow-cooldown", 1.0) * 20);
        if (cd > 0) {
            p.setCooldown(Material.BOW, cd);
            p.setCooldown(Material.CROSSBOW, cd);
        }
        Bukkit.getScheduler().runTask(plugin, p::updateInventory);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLoad(EntityLoadCrossbowEvent e) {
        if (e.getEntity() instanceof Player p && sentry(p)) e.setConsumeItem(false);
    }

    // ------------------------------------------------------------------ the Sentry's Arrow stays put

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (isPhantom(e.getItemDrop().getItemStack())) e.getItemDrop().remove();
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) { e.getDrops().removeIf(SentryBow::isPhantom); }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) { removePhantoms(e.getPlayer()); }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (e.getView().getTopInventory().getType() == InventoryType.CRAFTING) return;   // just their own inventory
        if (isPhantom(e.getCurrentItem()) || isPhantom(e.getCursor())
                || (e.getHotbarButton() >= 0 && isPhantom(e.getWhoClicked().getInventory().getItem(e.getHotbarButton())))) {
            e.setCancelled(true);
            if (e.getWhoClicked() instanceof Player p) plugin.abilities().notice(p, Text.mm("<gray>The Sentry's Arrow can't leave your inventory."));
        }
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        for (ItemStack it : e.getInventory().getMatrix()) if (isPhantom(it)) { e.getInventory().setResult(null); return; }
    }
}
