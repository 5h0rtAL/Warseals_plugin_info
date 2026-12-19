package dev.warseals.mythic;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.lang.Lang;
import dev.warseals.rules.Cooldowns;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Mythical Weapon passives (on hit) and actives (right-click; Skyrend: sneak + right-click). */
public final class MythicPowers implements Listener {
    private final Warseals plugin;
    private final MythicAbilities abilities;
    private final Cooldowns cooldowns = new Cooldowns();
    private final Map<UUID, Long> critUntil = new HashMap<>();
    /** attacker -> (target -> hits) for Hoarfang's every-third-hit freeze */
    private final Map<UUID, Map<UUID, Integer>> frostHits = new HashMap<>();
    private final Map<UUID, Long> readyNotice = new HashMap<>();

    public MythicPowers(Warseals plugin) {
        this.plugin = plugin;
        this.abilities = new MythicAbilities(plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::readyPings, 20, 10);
    }

    /** The mythic in the player's main hand, if mythics are on. */
    public Optional<MythicWeapon> active(Player p) {
        if (!plugin.cfg().mythicsEnabled()) return Optional.empty();
        return MythicItems.weapon(p.getInventory().getItemInMainHand());
    }

    private double num(MythicWeapon w, String key, double def) { return plugin.cfg().mythicNum(w.id(), key, def); }

    private static String key(MythicWeapon w) { return "mythic:" + w.id(); }

    public long remainingMillis(Player p, MythicWeapon w) {
        return cooldowns.remainingMillis(p.getUniqueId(), key(w), System.currentTimeMillis());
    }

    // ------------------------------------------------------------------ actives

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() != null && AltarBlocks.isAltar(e.getClickedBlock())) return;
        Player p = e.getPlayer();
        Optional<MythicWeapon> w = active(p);
        if (w.isEmpty()) return;
        if (w.get().sneakToCast() && !p.isSneaking()) return; // Skyrend: a plain right-click throws it
        e.setCancelled(true);
        cast(p, w.get());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onUseEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        Optional<MythicWeapon> w = active(p);
        if (w.isEmpty() || (w.get().sneakToCast() && !p.isSneaking())) return;
        e.setCancelled(true);
        cast(p, w.get());
    }

    private void cast(Player p, MythicWeapon w) {
        long now = System.currentTimeMillis();
        long left = cooldowns.remainingMillis(p.getUniqueId(), key(w), now);
        if (left > 0) {
            p.sendActionBar(Lang.get("mythic.hud-cooldown", Lang.comp("weapon", MythicItems.name(w)), Lang.str("cooldown", String.valueOf((left + 999) / 1000))));
            return;
        }
        boolean done = switch (w) {
                case EMBERFALL -> abilities.pyreWave(p);
                case SKYREND -> abilities.stormcall(p);
                case TITHEREAPER -> abilities.reaping(p);
                case WORLDBREAKER -> abilities.earthsplitter(p);
                case DUSKFANG -> abilities.shadowstep(p, this);
                case HOARFANG -> abilities.absoluteZero(p);
            };
        if (!done) {
            p.sendActionBar(Lang.get("mythic.no-target"));
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.6f);
            return;
        }
        double secs = num(w, "cooldown", 20) * plugin.cfg().mythicGlobal("cooldown-multiplier", 1);
        long ms = Math.max(0, Math.round(secs * 1000));
        cooldowns.start(p.getUniqueId(), key(w), ms, now);
        readyNotice.put(p.getUniqueId(), now + ms);
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (ms > 0) p.setCooldown(hand, (int) (ms / 50));
    }

    void armCrit(Player p, double seconds) { critUntil.put(p.getUniqueId(), System.currentTimeMillis() + Math.round(seconds * 1000)); }

    private void readyPings() {
        long now = System.currentTimeMillis();
        readyNotice.entrySet().removeIf(en -> {
            if (en.getValue() > now) return false;
            Player p = Bukkit.getPlayer(en.getKey());
            if (p != null) active(p).ifPresent(w -> {
                if (remainingMillis(p, w) <= 0) p.sendMessage(Lang.msg("mythic.ready", Lang.comp("weapon", MythicItems.name(w))));
            });
            return true;
        });
    }

    /** Action-bar text for the cooldown of the held mythic, or null when it is ready or nothing is held. */
    public String hud(Player p) {
        Optional<MythicWeapon> w = active(p);
        if (w.isEmpty()) return null;
        long left = remainingMillis(p, w.get());
        if (left <= 0) return null;
        return Lang.raw("mythic.hud-cooldown")
                .replace("<weapon>", Lang.raw("mythic." + w.get().id() + ".name"))
                .replace("<cooldown>", String.valueOf((left + 999) / 1000));
    }

    // ------------------------------------------------------------------ passives

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (plugin.combat().isInternalEvent()) return;
        if (!(e.getEntity() instanceof LivingEntity target)) return;
        frostbite(e, target);
        if (e.getDamager() instanceof Trident t && t.getShooter() instanceof Player thrower
                && MythicItems.weapon(t.getItemStack()).orElse(null) == MythicWeapon.SKYREND && plugin.cfg().mythicsEnabled()) {
            e.setDamage(num(MythicWeapon.SKYREND, "thrown-damage", 12));
            return;
        }
        if (!(e.getDamager() instanceof Player p)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        Optional<MythicWeapon> held = active(p);
        if (held.isEmpty()) return;
        MythicWeapon w = held.get();
        switch (w) {
            case EMBERFALL -> {
                if (target.getFireTicks() > 0) e.setDamage(e.getDamage() * (1 + num(w, "burning-bonus", 0.15)));
                int ticks = (int) (num(w, "ignite-seconds", 5) * 20);
                Bukkit.getScheduler().runTask(plugin, () -> target.setFireTicks(Math.max(target.getFireTicks(), ticks)));
            }
            case TITHEREAPER -> {
                double heal = e.getFinalDamage() * num(w, "lifesteal", 0.15);
                double max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                p.setHealth(Math.min(max, p.getHealth() + heal));
                plugin.status().addBleed(p, target, (int) num(w, "bleed-seconds", 4), num(w, "bleed-dps", 1), (int) num(w, "bleed-max-stacks", 2));
            }
            case WORLDBREAKER -> plugin.status().rentMail(p, target, num(w, "rent-mail", 0.15) * armor(target),
                    (int) (num(w, "rent-mail-seconds", 5) * 20));
            case DUSKFANG -> {
                double mult = 1;
                if (behind(p, target)) mult += num(w, "backstab-bonus", 0.4);
                Long until = critUntil.remove(p.getUniqueId());
                if (until != null && until > System.currentTimeMillis()) {
                    mult += num(w, "crit-bonus", 0.5);
                    Particles.spawn(target.getWorld(), org.bukkit.Particle.CRIT, target.getLocation().add(0, 1.2, 0), 20, 0.3, 0.4, 0.3, 0.2);
                    p.removePotionEffect(PotionEffectType.INVISIBILITY);
                }
                e.setDamage(e.getDamage() * mult);
            }
            case HOARFANG -> {
                Map<UUID, Integer> hits = frostHits.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
                int n = hits.merge(target.getUniqueId(), 1, Integer::sum);
                int every = Math.max(1, (int) num(w, "freeze-every", 3));
                if (n >= every) {
                    hits.remove(target.getUniqueId());
                    int ticks = (int) (num(w, "freeze-seconds", 1.5) * 20);
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 3, false, true, true));
                    target.setFreezeTicks(Math.max(target.getFreezeTicks(), target.getMaxFreezeTicks() + ticks));
                    Particles.spawn(target.getWorld(), org.bukkit.Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0), 30, 0.3, 0.5, 0.3, 0.05);
                    plugin.fx().spokes(target.getLocation().add(0, 1, 0), 0.9, 8, 0xFFFFFF, 0xBFEFFF, 4);
                    target.getWorld().playSound(target.getLocation(), Sound.BLOCK_GLASS_PLACE, 1f, 1.6f);
                }
            }
            case SKYREND -> { }
        }
    }

    /** Hoarfang's holder: melee attackers get frostbite. */
    private void frostbite(EntityDamageByEntityEvent e, LivingEntity victim) {
        if (!(victim instanceof Player holder) || !(e.getDamager() instanceof LivingEntity attacker)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (active(holder).orElse(null) != MythicWeapon.HOARFANG) return;
        int ticks = (int) (num(MythicWeapon.HOARFANG, "frostbite-seconds", 3) * 20);
        attacker.setFreezeTicks(Math.max(attacker.getFreezeTicks(), attacker.getMaxFreezeTicks() + ticks));
        attacker.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 0, false, true, true));
    }

    private static double armor(LivingEntity t) {
        var a = t.getAttribute(org.bukkit.attribute.Attribute.ARMOR);
        return a == null ? 0 : a.getValue();
    }

    private static boolean behind(Player p, LivingEntity t) {
        Vector facing = t.getLocation().getDirection().setY(0);
        Vector toAttacker = p.getLocation().toVector().subtract(t.getLocation().toVector()).setY(0);
        if (facing.lengthSquared() < 1e-6 || toAttacker.lengthSquared() < 1e-6) return false;
        return facing.normalize().dot(toAttacker.normalize()) < -0.3;
    }

    @EventHandler
    public void onTridentLand(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Trident t)) return;
        if (MythicItems.weapon(t.getItemStack()).orElse(null) != MythicWeapon.SKYREND || !plugin.cfg().mythicsEnabled()) return;
        Player thrower = t.getShooter() instanceof Player p ? p : null;
        Location at = e.getHitEntity() != null ? e.getHitEntity().getLocation() : t.getLocation();
        abilities.skyrendImpact(thrower, at);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        critUntil.remove(id);
        frostHits.remove(id);
        readyNotice.remove(id);
    }
}
