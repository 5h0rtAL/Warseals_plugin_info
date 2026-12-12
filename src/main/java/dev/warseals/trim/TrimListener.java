package dev.warseals.trim;

import com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent;
import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import dev.warseals.Warseals;
import dev.warseals.item.Keys;
import dev.warseals.trim.ability.OffenseAbilities;
import dev.warseals.trim.ability.UtilityAbilities;
import dev.warseals.trim.ability.WayfinderCompass;
import dev.warseals.trim.ability.Wings;
import io.papermc.paper.event.entity.EntityLoadCrossbowEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Trident;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.util.Vector;

import java.util.Set;
import java.util.UUID;
import java.util.HashSet;
import java.util.concurrent.ThreadLocalRandom;

/** Trim passives that react to events, and the trim ability key. */
public final class TrimListener implements Listener {
    private final Warseals plugin;
    private final Set<UUID> boostingAbsorption = new HashSet<>();

    public TrimListener(Warseals plugin) { this.plugin = plugin; }

    private TrimService trims() { return plugin.trims(); }
    private boolean is(Player p, TrimType t) { return trims().has(p, t); }
    private double stat(TrimType t, String key) { return plugin.cfg().trimStat(t, key); }
    private boolean flag(TrimType t, String key) { return plugin.cfg().trimFlag(t, key, true); }

    // ------------------------------------------------------------------ which trim

    @EventHandler(priority = EventPriority.MONITOR)
    public void onArmor(PlayerArmorChangeEvent e) { trims().recomputeLater(e.getPlayer()); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Wings.stripAll(p.getInventory());   // wings never survive a logout
        for (int i = 0; i < p.getInventory().getSize(); i++) {
            if (WayfinderCompass.isCompass(p.getInventory().getItem(i))) p.getInventory().setItem(i, null);
        }
        trims().recompute(p);
        trims().onJoin(p);
        if (trims().hidesMessages(p, "hide-join-messages")) e.joinMessage(null);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (trims().hidesMessages(p, "hide-join-messages")) e.quitMessage(null);
        trims().forget(p);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) { trims().recomputeLater(e.getPlayer()); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        Player killer = p.getKiller();
        if (trims().hidesMessages(p, "hide-death-messages") || (killer != null && trims().hidesMessages(killer, "hide-death-messages"))) {
            e.deathMessage(null);
        }
        for (ItemStack it : e.getDrops()) if (Wings.isWinged(it)) Wings.strip(it);
        e.getDrops().removeIf(WayfinderCompass::isCompass);
        trims().wings().end(p);
        trims().chops().dismiss(p);
        trims().compass().stop(p);
    }

    @EventHandler(ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) { Wings.stripExpired(e.getInventory()); }

    // ------------------------------------------------------------------ ability key

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        if (WayfinderCompass.isCompass(e.getItemDrop().getItemStack())) { e.setCancelled(true); return; }
        if (!plugin.cfg().trimKey().equals("sneak-drop") || !p.isSneaking() || trims().trim(p) == null) return;
        e.setCancelled(true);
        trims().activate(p);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent e) {
        if (!e.isSneaking() || !plugin.cfg().trimKey().equals("double-sneak")) return;
        if (trims().trim(e.getPlayer()) != null && trims().doubleSneak(e.getPlayer())) trims().activate(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!plugin.cfg().trimKey().equals("swap") || trims().trim(p) == null) return;
        if (plugin.cfg().sealsOn() && plugin.store().sealInOffhand(p)) return; // the seal owns F
        e.setCancelled(true);
        trims().activate(p);
    }

    /** Punches: Vex boosts, Snout throws an axe. */
    @EventHandler
    public void onPunch(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.LEFT_CLICK_AIR && e.getAction() != Action.LEFT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        if (is(p, TrimType.VEX)) trims().wings().punch(p);
        if (is(p, TrimType.SNOUT)) trims().chops().punch(p);
    }

    // ------------------------------------------------------------------ damage-related passives

    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && is(p, TrimType.VEX) && flag(TrimType.VEX, "no-fall-damage")) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (plugin.combat().isInternalEvent() || !(e.getEntity() instanceof LivingEntity victim)) return;
        // Bolt: trident melee strikes lightning
        if (e.getDamager() instanceof Player p && is(p, TrimType.BOLT) && flag(TrimType.BOLT, "trident-lightning")
                && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && p.getInventory().getItemInMainHand().getType() == Material.TRIDENT) {
            victim.getWorld().strikeLightningEffect(victim.getLocation());
            e.setDamage(e.getDamage() + stat(TrimType.BOLT, "lightning-damage"));
            int fire = (int) Math.round(stat(TrimType.BOLT, "lightning-fire-seconds") * 20);
            if (fire > 0) victim.setFireTicks(Math.max(victim.getFireTicks(), fire));
        }
        // Sentry: arrows add armor-piercing damage
        if (e.getDamager() instanceof AbstractArrow arrow && !(arrow instanceof Trident)
                && arrow.getShooter() instanceof Player p && is(p, TrimType.SENTRY)) {
            double extra = stat(TrimType.SENTRY, "arrow-true-damage");
            if (extra > 0 && plugin.combat().canHarm(p, victim)) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (p.isOnline() && victim.isValid()) plugin.combat().trueDamageExact(p, victim, extra);
                });
            }
        }
    }

    /** Raiser: knockback from you pulls instead of pushes. */
    @EventHandler(ignoreCancelled = true)
    public void onKnockback(EntityKnockbackByEntityEvent e) {
        Entity by = e.getHitBy();
        Player p = by instanceof Player pl ? pl : by instanceof Projectile pr && pr.getShooter() instanceof Player pl2 ? pl2 : null;
        if (p == null || !is(p, TrimType.RAISER) || !trims().reversed(p)) return;
        Vector kb = e.getKnockback();
        e.setKnockback(new Vector(-kb.getX(), kb.getY(), -kb.getZ()));
    }

    // ------------------------------------------------------------------ potion passives

    @EventHandler(ignoreCancelled = true)
    public void onPotion(EntityPotionEffectEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        PotionEffect eff = e.getNewEffect();
        if (eff == null || (e.getAction() != EntityPotionEffectEvent.Action.ADDED && e.getAction() != EntityPotionEffectEvent.Action.CHANGED)) return;
        if (is(p, TrimType.SILENCE) && flag(TrimType.SILENCE, "immune-to-negative-effects")
                && eff.getType().getCategory() == PotionEffectTypeCategory.HARMFUL) {
            e.setCancelled(true);
            return;
        }
        if (is(p, TrimType.WILD) && eff.getType() == PotionEffectType.ABSORPTION && !boostingAbsorption.contains(p.getUniqueId())) {
            int bonus = (int) stat(TrimType.WILD, "absorption-bonus-levels");
            if (bonus <= 0) return;
            e.setCancelled(true);
            PotionEffect boosted = new PotionEffect(PotionEffectType.ABSORPTION, eff.getDuration(), eff.getAmplifier() + bonus,
                    eff.isAmbient(), eff.hasParticles(), eff.hasIcon());
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!p.isOnline()) return;
                boostingAbsorption.add(p.getUniqueId());
                try { p.addPotionEffect(boosted); } finally { boostingAbsorption.remove(p.getUniqueId()); }
            });
        }
    }

    /** Ward: Absorption after eating. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer();
        if (!is(p, TrimType.WARD) || !e.getItem().getType().isEdible()) return;
        int amp = (int) stat(TrimType.WARD, "eat-absorption-level") - 1;
        int ticks = (int) Math.round(stat(TrimType.WARD, "eat-absorption-seconds") * 20);
        if (amp < 0 || ticks <= 0) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            PotionEffect cur = p.getPotionEffect(PotionEffectType.ABSORPTION);
            if (cur != null && cur.getAmplifier() > amp) return;   // a golden apple's is stronger
            p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, ticks, amp));
        });
    }

    /** Spire: chorus fruit is eaten faster. */
    @EventHandler
    public void onChorus(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        if (!is(p, TrimType.SPIRE) || e.getItem() == null || e.getItem().getType() != Material.CHORUS_FRUIT) return;
        int fast = (int) Math.max(1, Math.round(stat(TrimType.SPIRE, "chorus-eat-seconds") * 20));
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.hasActiveItem() && p.getActiveItem().getType() == Material.CHORUS_FRUIT && p.getActiveItemRemainingTime() > fast) {
                p.setActiveItemRemainingTime(fast);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        if (is(p, TrimType.SNOUT)) Bukkit.getScheduler().runTask(plugin, () -> trims().updateAxeSpeed(p));
    }

    // ------------------------------------------------------------------ movement passives

    @EventHandler(ignoreCancelled = true)
    public void onFlightToggle(PlayerToggleFlightEvent e) {
        if (e.isFlying() && trims().airJump(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        PlayerTeleportEvent.TeleportCause c = e.getCause();
        if ((c == PlayerTeleportEvent.TeleportCause.ENDER_PEARL || c == PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT)
                && trims().trapped(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    // ------------------------------------------------------------------ projectiles

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerLaunch(PlayerLaunchProjectileEvent e) {
        Player p = e.getPlayer();
        // Eye: pearls heal instead of teleporting
        if (e.getProjectile() instanceof EnderPearl && is(p, TrimType.EYE)) {
            e.setCancelled(true);
            if (p.hasCooldown(Material.ENDER_PEARL)) return;
            if (p.getGameMode() != org.bukkit.GameMode.CREATIVE) {
                EquipmentSlot slot = p.getInventory().getItemInMainHand().getType() == Material.ENDER_PEARL
                        ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
                ItemStack held = p.getInventory().getItem(slot);
                if (held.getType() == Material.ENDER_PEARL) { held.setAmount(held.getAmount() - 1); p.getInventory().setItem(slot, held); }
            }
            double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
            p.setHealth(Math.min(max, p.getHealth() + stat(TrimType.EYE, "pearl-heal")));
            p.setCooldown(Material.ENDER_PEARL, (int) Math.round(stat(TrimType.EYE, "pearl-cooldown") * 20));
            p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 5, 0.4, 0.3, 0.4, 0);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_EYE_DEATH, 1f, 1.4f);
            return;
        }
        // Flow: wind charges may come back
        if (e.getProjectile() instanceof WindCharge && is(p, TrimType.FLOW)
                && ThreadLocalRandom.current().nextDouble() < stat(TrimType.FLOW, "wind-charge-refund-chance")) {
            e.setShouldConsume(false);
            p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.6f);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p)) return;
        // Tide: tridents riptide instead of flying
        if (e.getEntity() instanceof Trident tr && is(p, TrimType.TIDE) && flag(TrimType.TIDE, "riptide-anywhere")
                && !(p.isSneaking() && flag(TrimType.TIDE, "sneak-to-throw"))) {
            e.setCancelled(true);
            ItemStack item = tr.getItemStack();
            double level = stat(TrimType.TIDE, "riptide-level");
            Vector push = p.getLocation().getDirection().multiply(3.0 * ((1 + level) / 4.0));
            Vector v = p.getVelocity().add(push);
            if (p.isOnGround()) v.setY(Math.max(v.getY(), 0.5));
            p.setVelocity(v);
            p.startRiptideAttack(20, 8f, item);
            p.getWorld().playSound(p.getLocation(), level >= 3 ? Sound.ITEM_TRIDENT_RIPTIDE_3
                    : level >= 2 ? Sound.ITEM_TRIDENT_RIPTIDE_2 : Sound.ITEM_TRIDENT_RIPTIDE_1, 1f, 1f);
            Bukkit.getScheduler().runTask(plugin, () -> p.updateInventory());
            return;
        }
        if (e.getEntity() instanceof AbstractArrow arrow && !(arrow instanceof Trident) && is(p, TrimType.SENTRY)) {
            if (stat(TrimType.SENTRY, "homing-range") > 0) trims().trackHoming(arrow);
            if (trims().explosive(p)) arrow.getPersistentDataContainer().set(Keys.EXPLOSIVE_ARROW, PersistentDataType.BYTE, (byte) 1);
        }
    }

    /** Dune: crossbows fire TNT. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || !is(p, TrimType.DUNE) || !flag(TrimType.DUNE, "crossbow-tnt")) return;
        if (e.getBow() == null || e.getBow().getType() != Material.CROSSBOW) return;
        Entity arrow = e.getProjectile();
        TNTPrimed tnt = p.getWorld().spawn(arrow.getLocation(), TNTPrimed.class, t -> {
            t.setFuseTicks(200);
            t.setSource(p);
            t.setVelocity(arrow.getVelocity());
        });
        e.setProjectile(tnt);
        trims().trackTnt(tnt, p);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_TNT_PRIMED, 1f, 1.2f);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLoad(EntityLoadCrossbowEvent e) {
        if (e.getEntity() instanceof Player p && is(p, TrimType.DUNE) && flag(TrimType.DUNE, "crossbow-tnt")) {
            p.playSound(p.getLocation(), Sound.BLOCK_GRAVEL_PLACE, 0.8f, 0.6f);
            plugin.abilities().notice(p, dev.warseals.item.Text.mm("<#D9C27E>TNT loaded."));
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        Projectile pr = e.getEntity();
        var pdc = pr.getPersistentDataContainer();
        Player shooter = pr.getShooter() instanceof Player sp ? sp : null;
        if (pr instanceof LargeFireball && pdc.has(Keys.GHAST_BOMB, PersistentDataType.BYTE)) {
            OffenseAbilities.ghastBombHit(plugin, pr, shooter);
        } else if (pr instanceof Snowball && pdc.has(Keys.FLASHBANG, PersistentDataType.BYTE)) {
            UtilityAbilities.detonate(plugin, shooter, pr.getLocation());
        } else if (pr instanceof AbstractArrow && pdc.has(Keys.EXPLOSIVE_ARROW, PersistentDataType.BYTE)) {
            pdc.remove(Keys.EXPLOSIVE_ARROW);
            float power = (float) stat(TrimType.SENTRY, "ability.explosion-power");
            boolean breaks = plugin.cfg().trimFlag(TrimType.SENTRY, "ability.breaks-blocks", false);
            pr.getWorld().createExplosion(pr.getLocation(), power, false, breaks, shooter);
            pr.remove();
        }
    }
}
