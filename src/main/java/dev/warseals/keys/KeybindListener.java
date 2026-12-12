package dev.warseals.keys;

import dev.warseals.Warseals;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

/** Turns key presses into abilities, using each player's keybinds. */
public final class KeybindListener implements Listener {
    private final Warseals plugin;

    public KeybindListener(Warseals plugin) { this.plugin = plugin; }

    private Keybinds keys() { return plugin.keybinds(); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (keys().press(p, p.isSneaking() ? Bind.SHIFT_F : Bind.F)) e.setCancelled(true);
    }

    // LOWEST: before the soulbound-seal and Wayfinder-compass rules cancel the drop
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        if (p.isSneaking() && keys().press(p, Bind.SHIFT_Q)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking() && keys().doubleSneak(e.getPlayer())) keys().press(e.getPlayer(), Bind.DOUBLE_SHIFT);
    }

    @EventHandler
    public void onInput(PlayerInputEvent e) {
        Player p = e.getPlayer();
        if (!keys().jumpPressed(p, e.getInput().isJump())) return;
        if (e.getInput().isSneak() && keys().press(p, Bind.SHIFT_JUMP)) return;
        plugin.trims().airJump(p); // Flow's triple jump
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { keys().forget(e.getPlayer().getUniqueId()); }
}
