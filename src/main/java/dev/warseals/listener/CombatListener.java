package dev.warseals.listener;

import dev.warseals.Warseals;
import dev.warseals.item.Keys;
import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class CombatListener implements Listener {
    private final Warseals plugin;

    public CombatListener(Warseals plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (plugin.combat().isInternalEvent()) return;
        Player attacker = null;
        if (e.getDamager() instanceof Player p) attacker = p;
        else if (e.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) attacker = p;
        if (attacker == null || !(e.getEntity() instanceof LivingEntity victim)) return;
        if (victim instanceof Player vp) plugin.combat().mark(attacker, vp);
        boolean melee = e.getDamager() == attacker && (e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || e.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK);
        boolean secret = melee && plugin.secret().onHit(e, attacker, victim);
        if (melee && !secret) plugin.passives().onMelee(e, attacker, victim);
        if (melee && victim instanceof Player vp) plugin.passives().onMeleeTaken(vp, attacker);
    }

    /** Nightshroud's Exposed: +X% damage taken from every source. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExposedDamage(EntityDamageEvent e) {
        double mult = plugin.hits().incomingMultiplier(e.getEntity().getUniqueId());
        if (mult != 1.0) e.setDamage(e.getDamage() * mult);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        DamageType type = e.getDamageSource().getDamageType();
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && plugin.hits().noFall(p.getUniqueId())) {
            e.setCancelled(true);
        } else if (type == DamageType.ENDER_PEARL && plugin.passives().immuneToPearlDamage(p)) {
            e.setCancelled(true);
        } else if (type == DamageType.FREEZE && plugin.passives().immuneToFreeze(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL) plugin.passives().onTeleport(e.getPlayer());
    }

    /**
     * Ender pearl cooldown from combat.ender-pearl-cooldown. Vanilla sets its own 1 second cooldown right
     * after this event, so ours is applied a tick later to replace it. The Eye trim cancels the throw and
     * sets its own cooldown, so cancelled throws are skipped.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPearlThrow(PlayerLaunchProjectileEvent e) {
        if (!(e.getProjectile() instanceof EnderPearl)) return;
        int ticks = (int) Math.round(plugin.cfg().enderPearlCooldown() * 20);
        if (ticks == 20) return; // vanilla already does this
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            p.setCooldown(Material.ENDER_PEARL, ticks);
            p.setCooldown(new ItemStack(Material.ENDER_PEARL), ticks);
        });
    }

    /** Debris never turns into blocks. */
    @EventHandler
    public void onDebrisLand(EntityChangeBlockEvent e) {
        if (e.getEntity() instanceof FallingBlock fb
                && fb.getPersistentDataContainer().has(Keys.DEBRIS, PersistentDataType.BYTE)) {
            e.setCancelled(true);
            fb.remove();
        }
    }
}
