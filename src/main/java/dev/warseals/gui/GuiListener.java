package dev.warseals.gui;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class GuiListener implements Listener {
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        if (menu instanceof dev.warseals.mythic.AltarMenu am) { am.click(e); return; }
        boolean top = e.getClickedInventory() != null && e.getClickedInventory().equals(e.getView().getTopInventory());
        if (menu instanceof DepositMenu dm && dm.allow(e)) {
            later(dm::changed);
            return;
        }
        e.setCancelled(true);
        if (top) { menu.handle(e); return; }
        if (e.getClickedInventory() != null && menu.allowsOwnInventory()) {
            // Plain clicks in your own inventory work as normal; anything that would move items into or out of
            // the menu (shift-click, double-click collect) stays cancelled.
            if (e.isShiftClick()) menu.handleOwnInventoryShiftClick(e);
            else if (e.getAction() != org.bukkit.event.inventory.InventoryAction.COLLECT_TO_CURSOR) e.setCancelled(false);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        if (menu instanceof dev.warseals.mythic.AltarMenu am) { am.drag(e); return; }
        if (menu instanceof DepositMenu dm && dm.allow(e)) { later(dm::changed); return; }
        if (menu.allowsOwnInventory()) {
            int topSize = e.getView().getTopInventory().getSize();
            boolean onlyOwn = e.getRawSlots().stream().allMatch(s -> s >= topSize);
            if (onlyOwn) return;
            e.setCancelled(true);
            menu.handleTopDrag(e);
            return;
        }
        e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof DepositMenu dm && e.getPlayer() instanceof Player p) dm.giveBack(p);
    }

    private static void later(Runnable r) {
        Bukkit.getScheduler().runTask(JavaPlugin.getProvidingPlugin(GuiListener.class), r);
    }
}
