package dev.warseals.combat;

import dev.warseals.config.SealsConfig;
import dev.warseals.data.PlayerStore;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * All ability damage goes through here: protection checks, damage caps, valor scaling,
 * armor-piercing damage and Battle Mark bookkeeping.
 */
public final class CombatService {
    private record Mark(UUID lastAttacker, long expiresAt) { }

    private final Supplier<SealsConfig> config;
    private final PlayerStore store;
    private final Map<UUID, Mark> marks = new HashMap<>();
    private boolean probing;
    private java.util.function.ToDoubleFunction<LivingEntity> incoming = e -> 1.0;
    private int abilityDepth;

    public CombatService(Supplier<SealsConfig> config, PlayerStore store) {
        this.config = config;
        this.store = store;
    }

    /** Extra multiplier on armor-piercing damage a target takes (e.g. Nightshroud's Exposed). */
    public void setIncomingMultiplier(java.util.function.ToDoubleFunction<LivingEntity> f) { this.incoming = f; }

    /** True while a probe event or ability damage is being dispatched; melee hooks must ignore those events. */
    public boolean isInternalEvent() { return probing || abilityDepth > 0; }

    // ------------------------------------------------------------------ protection

    public boolean canHarm(Player caster, LivingEntity target) { return harmBlocker(caster, target) == null; }

    /** Why the caster's abilities can't hurt this target, or null if they can. Shown to players when an ability misses. */
    public String harmBlocker(Player caster, LivingEntity target) {
        if (target == null || target.isDead() || !target.isValid()) return "is gone";
        if (target.equals(caster)) return "is you";
        if (target instanceof ArmorStand) return "is an armor stand";
        if (target instanceof Player tp) {
            if (tp.getGameMode() != GameMode.SURVIVAL && tp.getGameMode() != GameMode.ADVENTURE)
                return "is in " + tp.getGameMode().name().toLowerCase() + " mode";
            if (Boolean.FALSE.equals(target.getWorld().getGameRuleValue(org.bukkit.GameRule.PVP)))
                return "can't be hurt: PvP is turned off in this world (/gamerule pvp true)";
        } else if (!config.get().hitMobs()) {
            return "is a mob, and abilities-hit-mobs is off";
        }
        if (inSpawnProtection(target.getLocation())) return "is inside spawn protection";
        if (inSpawnProtection(caster.getLocation())) return "can't be hurt while YOU are inside spawn protection";
        // Ask every protection plugin (WorldGuard, claims, ...) whether this hit would be allowed.
        DamageSource src = DamageSource.builder(DamageType.PLAYER_ATTACK)
                .withCausingEntity(caster).withDirectEntity(caster).build();
        @SuppressWarnings({"deprecation", "removal"})
        EntityDamageByEntityEvent probe = new EntityDamageByEntityEvent(caster, target,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK, src, 0.01);
        probing = true;
        try {
            probe.callEvent();
        } finally {
            probing = false;
        }
        return probe.isCancelled() ? "is protected here (a protection plugin blocked the hit)" : null;
    }

    public boolean inSpawnProtection(Location loc) {
        int r = config.get().spawnProtectionRadius();
        if (r <= 0 || loc.getWorld() == null) return false;
        World w = loc.getWorld();
        if (w.getEnvironment() != World.Environment.NORMAL) return false;
        Location spawn = w.getSpawnLocation();
        double dx = loc.getX() - spawn.getX(), dz = loc.getZ() - spawn.getZ();
        return dx * dx + dz * dz < (double) r * r;
    }

    /** Living things the caster may harm within radius of loc (sphere). */
    public List<LivingEntity> enemiesNear(Player caster, Location loc, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        double r2 = radius * radius;
        for (LivingEntity e : loc.getNearbyLivingEntities(radius)) {
            if (e.getLocation().distanceSquared(loc) <= r2 && canHarm(caster, e)) out.add(e);
        }
        return out;
    }

    // ------------------------------------------------------------------ damage

    public double scale(Player caster, double amount) {
        double mult = config.get().valorRules().damageMultiplier(store.valor(caster));
        return Math.min(amount * mult, config.get().damageCap());
    }

    /** Normal ability damage (armor applies). Caller should have filtered targets with canHarm. */
    public void damage(Player caster, LivingEntity target, double amount) { damage(caster, target, amount, DamageType.PLAYER_ATTACK); }

    /** Ability damage of a given type (e.g. one shields can't block). Armor still applies unless the type bypasses it. */
    public void damage(Player caster, LivingEntity target, double amount, DamageType type) {
        if (amount <= 0) return;
        damageExact(caster, target, scale(caster, amount), type);
    }

    /** Ability damage with Valor scaling but its own cap instead of the global one (e.g. Sundering Blow from a height). */
    public void damageCapped(Player caster, LivingEntity target, double amount, double cap, DamageType type) {
        if (amount <= 0) return;
        double mult = config.get().valorRules().damageMultiplier(store.valor(caster));
        damageExact(caster, target, Math.min(amount * mult, cap), type);
    }

    /** Ability damage of exactly this amount: no Valor scaling, no cap (trims use this). Armor still applies unless the type bypasses it. */
    public void damageExact(Player caster, LivingEntity target, double dmg, DamageType type) {
        if (dmg <= 0 || target.isDead()) return;
        if (config.get().abilitiesPierceArmor()) { trueDamageExact(caster, target, dmg); return; }
        markIfPlayer(caster, target);
        DamageSource src = DamageSource.builder(type)
                .withCausingEntity(caster).withDirectEntity(caster).build();
        target.setNoDamageTicks(0);
        abilityDepth++;
        try {
            target.damage(dmg, src);
        } finally {
            abilityDepth--;
        }
    }

    /**
     * Armor-piercing damage: ignores armor and Protection, eats absorption first, capped.
     * A lethal amount is delivered as real damage so totems still work and the kill is credited.
     */
    public void trueDamage(Player caster, LivingEntity target, double amount) {
        if (amount <= 0) return;
        trueDamageExact(caster, target, Math.min(scale(caster, amount), config.get().trueDamageCap()));
    }

    /** Armor-piercing damage of exactly this amount: no Valor scaling, no cap (trims use this). */
    public void trueDamageExact(Player caster, LivingEntity target, double amount) {
        if (amount <= 0 || target.isDead()) return;
        double dmg = amount * incoming.applyAsDouble(target);
        markIfPlayer(caster, target);
        double absorb = target.getAbsorptionAmount();
        double fromAbsorb = Math.min(absorb, dmg);
        target.setAbsorptionAmount(absorb - fromAbsorb);
        double rest = dmg - fromAbsorb;
        if (rest <= 0) { target.playHurtAnimation(0); return; }
        if (target.getHealth() - rest > 0.01) {
            target.setHealth(target.getHealth() - rest);
            target.playHurtAnimation(0);
            if (target instanceof Player tp) tp.playSound(tp.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_HURT, 1f, 1f);
            return;
        }
        DamageSource src = DamageSource.builder(DamageType.MAGIC)
                .withCausingEntity(caster).withDirectEntity(caster).build();
        target.setNoDamageTicks(0);
        abilityDepth++;
        try {
            target.damage(target.getHealth() + 1000, src);
        } finally {
            abilityDepth--;
        }
    }

    public void launch(Entity target, Vector velocity) {
        target.setVelocity(target.getVelocity().add(velocity));
    }

    // ------------------------------------------------------------------ battle mark

    private void markIfPlayer(Player attacker, LivingEntity target) {
        if (target instanceof Player victim) mark(attacker, victim);
    }

    public void mark(Player attacker, Player victim) {
        if (attacker.equals(victim)) return;
        long until = System.currentTimeMillis() + config.get().battleMarkSeconds() * 1000L;
        marks.put(victim.getUniqueId(), new Mark(attacker.getUniqueId(), until));
        Mark own = marks.get(attacker.getUniqueId());
        marks.put(attacker.getUniqueId(), new Mark(own == null ? null : own.lastAttacker(), until));
    }

    public boolean isMarked(Player p) {
        Mark m = marks.get(p.getUniqueId());
        return m != null && m.expiresAt() > System.currentTimeMillis();
    }

    public Optional<UUID> lastAttacker(Player p) {
        Mark m = marks.get(p.getUniqueId());
        if (m == null || m.expiresAt() <= System.currentTimeMillis()) return Optional.empty();
        return Optional.ofNullable(m.lastAttacker());
    }

    public long markRemainingMillis(Player p) {
        Mark m = marks.get(p.getUniqueId());
        return m == null ? 0 : Math.max(0, m.expiresAt() - System.currentTimeMillis());
    }

    public void clearMark(Player p) { marks.remove(p.getUniqueId()); }
}
