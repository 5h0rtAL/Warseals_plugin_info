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
        if (top) menu.handle(e);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        if (menu instanceof dev.warseals.mythic.AltarMenu am) { am.drag(e); return; }
        if (menu instanceof DepositMenu dm && dm.allow(e)) { later(dm::changed); return; }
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
