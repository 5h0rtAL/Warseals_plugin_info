package dev.warseals.trim;

import dev.warseals.Warseals;
import dev.warseals.item.Keys;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Remembers who made and who owns each tool, weapon and piece of armor (anything that doesn't stack), so a Wayfinder
 * can use it to pick up that player's trail. Stackable items are never marked, so they keep stacking.
 */
public final class OwnerTags implements Listener {
    private final Warseals plugin;

    public OwnerTags(Warseals plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::scan, 200, 600);
    }

    private static boolean taggable(ItemStack it) {
        if (it == null || it.isEmpty() || it.getMaxStackSize() > 1) return false;
        var pdc = it.getPersistentDataContainer();
        return !pdc.has(Keys.SEAL_TYPE) && !pdc.has(Keys.SPECIAL) && !pdc.has(Keys.WAYFINDER) && !pdc.has(Keys.PHANTOM_ARROW);
    }

    private static boolean tag(ItemStack it, org.bukkit.NamespacedKey key, Player p) {
        if (!taggable(it)) return false;
        String id = p.getUniqueId().toString();
        if (id.equals(it.getPersistentDataContainer().get(key, PersistentDataType.STRING))) return false;
        it.editPersistentDataContainer(pdc -> pdc.set(key, PersistentDataType.STRING, id));
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCraft(PrepareItemCraftEvent e) {
        ItemStack result = e.getInventory().getResult();
        if (!(e.getView().getPlayer() instanceof Player p) || result == null) return;
        if (tag(result, Keys.MAKER, p)) { tag(result, Keys.OWNER, p); e.getInventory().setResult(result); }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSmith(PrepareSmithingEvent e) {
        ItemStack result = e.getResult();
        if (!(e.getView().getPlayer() instanceof Player p) || result == null) return;
        if (tag(result, Keys.MAKER, p)) { tag(result, Keys.OWNER, p); e.setResult(result); }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        ItemStack it = e.getItem().getItemStack();
        if (tag(it, Keys.OWNER, p)) e.getItem().setItemStack(it);
    }

    /** Every 30 s: whatever someone carries is theirs now. */
    private void scan() {
        if (!plugin.cfg().trimsOn()) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            ItemStack[] items = p.getInventory().getContents();
            for (int i = 0; i < items.length; i++) {
                if (tag(items[i], Keys.OWNER, p)) p.getInventory().setItem(i, items[i]);
            }
        }
    }
}
