package dev.warseals.listener;

import dev.warseals.Warseals;
import dev.warseals.gui.Menu;
import dev.warseals.item.SealItems;
import dev.warseals.item.SpecialItem;
import dev.warseals.item.Text;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.Keyed;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/** Seal lifecycle: joining, death, logging out, activation, soulbound rules and item use. */
public final class SealListener implements Listener {
    /** Containers where Warseals special items (not seals) may be stored or crafted. */
    private static final Set<InventoryType> SPECIAL_OK = EnumSet.of(InventoryType.CHEST, InventoryType.BARREL,
            InventoryType.ENDER_CHEST, InventoryType.SHULKER_BOX, InventoryType.WORKBENCH, InventoryType.CRAFTING,
            InventoryType.HOPPER, InventoryType.DISPENSER, InventoryType.DROPPER, InventoryType.PLAYER);

    private final Warseals plugin;

    public SealListener(Warseals plugin) { this.plugin = plugin; }

    // ------------------------------------------------------------------ lifecycle

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        boolean had = plugin.store().hasSeal(p);
        plugin.store().ensureSeal(p);
        if (plugin.cfg().sealsOn()) {
            if (!had && plugin.store().hasSeal(p)) {
                // First join after /sealed start: show which seal they got once they've loaded in.
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (p.isOnline()) dev.warseals.command.SealedCommand.announce(p, plugin.store().type(p));
                }, 60L);
            } else if (!plugin.startState().started() && p.hasPermission("warseals.admin")) {
                p.sendMessage(Text.msg("<yellow>Seals haven't been handed out yet. <gray>Run <white>/sealed start<gray> to give everyone a random seal."));
            }
        }
        plugin.recipes().discover(p);
        sendPack(p);
    }

    private void sendPack(Player p) {
        String url;
        String hash;
        if (plugin.cfg().packSelfHost() && plugin.packHost().running()) {
            url = plugin.packHost().urlFor(p);
            hash = plugin.packHost().sha1();
        } else {
            url = plugin.cfg().packUrl();
            hash = plugin.cfg().packSha1() == null ? "" : plugin.cfg().packSha1();
        }
        if (url == null || url.isBlank()) return;
        try {
            ResourcePackInfo info = ResourcePackInfo.resourcePackInfo()
                    .id(UUID.nameUUIDFromBytes(("warseals:" + hash).getBytes(StandardCharsets.UTF_8)))
                    .uri(URI.create(url))
                    .hash(hash)
                    .build();
            p.sendResourcePacks(ResourcePackRequest.resourcePackRequest()
                    .packs(info).required(plugin.cfg().packRequired()).prompt(Text.mm(plugin.cfg().packPrompt())).build());
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Invalid resource pack URL '" + url + "': " + ex.getMessage());
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) plugin.store().ensureSeal(p); });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        e.getDrops().removeIf(SealItems::isSeal); // soulbound: re-given on respawn
        plugin.valor().onDeath(p);
        cleanup(p);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        plugin.abilities().forgetCombat(p.getUniqueId());
        if (plugin.cfg().combatLogKills() && plugin.combat().isMarked(p) && !p.isDead() && p.getHealth() > 0) {
            if (!plugin.trims().hidesMessages(p, "hide-death-messages")) {
                Bukkit.broadcast(Text.msg("<gold>" + p.getName() + "</gold> <gray>logged out in combat and was cut down."));
            }
            p.setHealth(0); // runs the death logic, last attacker gets the credit
        }
        cleanup(p);
        plugin.passives().remove(p);
        plugin.abilities().forget(p.getUniqueId());
        plugin.passives().forgetChill(p.getUniqueId());
    }

    private void cleanup(Player p) {
        plugin.status().clear(p.getUniqueId());
        plugin.hits().clear(p.getUniqueId());
        plugin.combat().clearMark(p);
    }

    // ------------------------------------------------------------------ activation


    // ------------------------------------------------------------------ soulbound

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (SealItems.isSeal(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
            plugin.abilities().notice(e.getPlayer(), Text.mm("<dark_purple>Your seal is soulbound."));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory top = e.getView().getTopInventory();
        if (top.getHolder() instanceof Menu) return; // GUI listener owns these
        ItemStack current = e.getCurrentItem();
        ItemStack cursor = e.getCursor();
        ItemStack hotbar = e.getClick() == ClickType.NUMBER_KEY ? p.getInventory().getItem(e.getHotbarButton()) : null;
        ItemStack offhand = e.getClick() == ClickType.SWAP_OFFHAND ? p.getInventory().getItemInOffHand() : null;

        // Dropping a seal out of the inventory screen.
        boolean dropAction = e.getAction() == InventoryAction.DROP_ALL_SLOT || e.getAction() == InventoryAction.DROP_ONE_SLOT
                || e.getAction() == InventoryAction.DROP_ALL_CURSOR || e.getAction() == InventoryAction.DROP_ONE_CURSOR;
        if (dropAction && (SealItems.isSeal(current) || SealItems.isSeal(cursor))) { e.setCancelled(true); return; }

        // Bundles could carry a seal out of the inventory.
        if ((isBundle(cursor) && SealItems.isSeal(current)) || (SealItems.isSeal(cursor) && isBundle(current))) {
            e.setCancelled(true);
            return;
        }

        boolean clickedTop = e.getClickedInventory() != null && e.getClickedInventory().equals(top);
        boolean ownInventoryView = top.getType() == InventoryType.CRAFTING;
        if (blocks(top.getType(), cursor, clickedTop, false)
                || blocks(top.getType(), hotbar, clickedTop, false)
                || blocks(top.getType(), offhand, clickedTop, false)
                || (e.isShiftClick() && !clickedTop && !ownInventoryView && blocks(top.getType(), current, true, true))) {
            e.setCancelled(true);
        }
    }

    private static boolean isBundle(ItemStack item) {
        return item != null && item.getType().name().endsWith("BUNDLE");
    }

    /** Would putting this item into the top inventory break the rules? */
    private static boolean blocks(InventoryType top, ItemStack item, boolean intoTop, boolean shift) {
        if (!intoTop || item == null) return false;
        if (SealItems.isSeal(item)) return true;
        return SpecialItem.of(item).isPresent() && !SPECIAL_OK.contains(top);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (top.getHolder() instanceof Menu) return;
        ItemStack item = e.getOldCursor();
        boolean seal = SealItems.isSeal(item);
        boolean special = SpecialItem.of(item).isPresent() && !SPECIAL_OK.contains(top.getType());
        if (!seal && !special) return;
        for (int raw : e.getRawSlots()) {
            if (raw < top.getSize()) { e.setCancelled(true); return; }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        ItemStack hand = e.getPlayer().getInventory().getItem(e.getHand());
        if (SealItems.isSeal(hand) || SpecialItem.of(hand).isPresent()) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent e) {
        if (SealItems.isSeal(e.getPlayerItem()) || SpecialItem.of(e.getPlayerItem()).isPresent()) e.setCancelled(true);
    }

    @EventHandler
    public void onCraft(PrepareItemCraftEvent e) {
        boolean seal = false, special = false;
        for (ItemStack it : e.getInventory().getMatrix()) {
            if (SealItems.isSeal(it)) seal = true;
            else if (SpecialItem.of(it).isPresent()) special = true;
        }
        Recipe r = e.getRecipe();
        boolean ours = r instanceof Keyed k && k.getKey().getNamespace().equals("warseals");
        if (seal || (special && !ours)) e.getInventory().setResult(null);
    }

    // ------------------------------------------------------------------ item use

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack hand = e.getPlayer().getInventory().getItemInMainHand();
        SpecialItem.of(hand).ifPresent(item -> {
            if (item == SpecialItem.ALTAR) return; // placed like a block (see AltarBlocks)
            e.setCancelled(true);
            if (plugin.valor().use(e.getPlayer(), item)) hand.setAmount(hand.getAmount() - 1);
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent e) {
        Material m = e.getItem().getType();
        if (plugin.cfg().bleedClearedByMilkOrApple()
                && (m == Material.MILK_BUCKET || m == Material.GOLDEN_APPLE || m == Material.ENCHANTED_GOLDEN_APPLE)) {
            if (plugin.status().clearBleed(e.getPlayer().getUniqueId())) {
                e.getPlayer().sendMessage(Text.msg("<gray>Your Bloodletting stops."));
            }
        }
    }
}
