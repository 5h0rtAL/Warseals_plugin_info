package dev.warseals.ability;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.combat.StatusService;
import dev.warseals.item.Keys;
import dev.warseals.model.AbilitySlot;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Always-on seal effects and on-hit effects (including armed hits from abilities). */
public final class Passives {
    private static final int SHORT = 60;      // 3 s, refreshed every second
    private static final int NIGHT = 400;     // night vision flickers below 10 s

    private final Warseals plugin;
    private final Set<UUID> applied = new HashSet<>();
    /** Winterbound Chill: attacker -> victim -> [hits, lastHitMillis] */
    private final java.util.Map<UUID, java.util.Map<UUID, long[]>> chill = new java.util.HashMap<>();

    public Passives(Warseals plugin) { this.plugin = plugin; }

    public void start() { Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20, 20); }

    private boolean active(Player p) {
        return plugin.cfg().sealsOn() && plugin.store().sealInOffhand(p) && !plugin.store().tarnished(p) && plugin.cfg().enabled(plugin.store().type(p));
    }

    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            plugin.store().sweep(p);
            if (!active(p)) { remove(p); continue; }
            SealType type = plugin.store().type(p);
            Tier tier = plugin.store().tier(p);
            applied.add(p.getUniqueId());
            removeMods(p); // re-added below if still Giantsblood
            bloodHealth(p, type == SealType.BLOODTITHE ? plugin.cfg().passive(type, "extra-health", tier) : 0);
            switch (type) {
                case PYREBRAND -> give(p, PotionEffectType.FIRE_RESISTANCE, 0, SHORT);
                case TEMPEST -> give(p, PotionEffectType.SPEED, 0, SHORT);
                case GIANTSBLOOD -> {
                    // Champion: permanent Strength II
                    give(p, PotionEffectType.STRENGTH, tier == Tier.CHAMPION ? 1 : 0, SHORT);
                    AttributeInstance kb = p.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
                    if (kb != null) kb.addTransientModifier(new AttributeModifier(Keys.MOD_GIANT_KB,
                            plugin.cfg().passive(type, "knockback-resistance", tier), AttributeModifier.Operation.ADD_NUMBER));
                }
                case NIGHTSHROUD -> {
                    PotionEffect nv = p.getPotionEffect(PotionEffectType.NIGHT_VISION);
                    if (nv == null || nv.getDuration() < NIGHT - 40) give(p, PotionEffectType.NIGHT_VISION, 0, NIGHT);
                }
                case WINTERBOUND -> p.setFreezeTicks(0);
                case BLOODTITHE -> { }
            }
        }
    }

    private static void give(Player p, PotionEffectType type, int amp, int ticks) {
        PotionEffect cur = p.getPotionEffect(type);
        // Never overwrite a stronger or longer effect from potions/beacons.
        if (cur != null && (cur.getAmplifier() > amp || (!cur.isAmbient() && cur.getDuration() > ticks))) return;
        p.addPotionEffect(new PotionEffect(type, ticks, amp, true, false, true));
    }

    /** Removes only effects that look like ours (ambient, short). */
    public void remove(Player p) {
        bloodHealth(p, 0);
        if (!applied.remove(p.getUniqueId())) return;
        for (PotionEffectType t : new PotionEffectType[]{PotionEffectType.FIRE_RESISTANCE, PotionEffectType.SPEED,
                PotionEffectType.STRENGTH, PotionEffectType.NIGHT_VISION}) {
            PotionEffect cur = p.getPotionEffect(t);
            if (cur != null && cur.isAmbient() && cur.getDuration() <= NIGHT) p.removePotionEffect(t);
        }
        removeMods(p);
    }

    /** Bloodtithe: extra max health, changed only when the amount differs (re-adding it would cut health). */
    private static void bloodHealth(Player p, double amount) {
        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
        if (max == null) return;
        AttributeModifier cur = max.getModifier(Keys.MOD_BLOOD_HEALTH);
        if (cur == null ? amount <= 0 : Math.abs(cur.getAmount() - amount) < 1e-6) return;
        if (cur != null) max.removeModifier(Keys.MOD_BLOOD_HEALTH);
        if (amount > 0) max.addTransientModifier(new AttributeModifier(Keys.MOD_BLOOD_HEALTH, amount, AttributeModifier.Operation.ADD_NUMBER));
        if (p.getHealth() > max.getValue()) p.setHealth(max.getValue());
    }

    /** Whether this player's seal of this type is working right now (offhand, not tarnished, enabled). */
    public boolean sealActive(Player p, SealType type) { return active(p) && plugin.store().type(p) == type; }

    private static void removeMods(Player p) {
        StatusService.removeMod(p, Attribute.KNOCKBACK_RESISTANCE, Keys.MOD_GIANT_KB);
    }

    // ------------------------------------------------------------------ melee

    /** Called for real melee hits (never for ability damage). May modify the event's damage. */
    public void onMelee(EntityDamageByEntityEvent event, Player attacker, LivingEntity victim) {
        UUID id = attacker.getUniqueId();

        // Shatter works for anyone hitting a shackled foe.
        if (plugin.status().isShackled(victim)) {
            double shatter = plugin.status().shatterDamage(victim,
                    plugin.cfg().stat(SealType.WINTERBOUND, AbilitySlot.SECONDARY, "shatter-damage", Tier.KNIGHT));
            plugin.status().unshackle(victim.getUniqueId());
            victim.getWorld().playSound(victim.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.5f, 0.7f);
            Particles.spawn(victim.getWorld(), Particle.BLOCK, victim.getLocation().add(0, 1, 0), 40, 0.3, 0.6, 0.3,
                    org.bukkit.Material.PACKED_ICE.createBlockData());
            later(() -> plugin.combat().trueDamage(attacker, victim, shatter));
        }

        if (!active(attacker)) return;
        SealType type = plugin.store().type(attacker);
        Tier tier = plugin.store().tier(attacker);
        double dmg = event.getDamage();

        switch (type) {
            case PYREBRAND -> {
                if (tier == Tier.CHAMPION && victim.getFireTicks() > 0) dmg *= 1 + p(type, "champion-burning-bonus", tier);
                victim.setFireTicks(Math.max(victim.getFireTicks(), (int) (p(type, "ignite-seconds", tier) * 20)));
            }
            case TEMPEST -> {
                if (ThreadLocalRandom.current().nextDouble() < p(type, "spark-chance", tier)) {
                    double spark = p(type, "spark-damage", tier);
                    Particles.spawn(victim.getWorld(), Particle.ELECTRIC_SPARK, victim.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.2);
                    victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.6f, 2f);
                    later(() -> plugin.combat().trueDamage(attacker, victim, spark));
                }
            }
            case BLOODTITHE -> {
                if (plugin.hits().useBarbed(id)) {
                    plugin.status().addBleed(attacker, victim,
                            (int) s(type, AbilitySlot.PRIMARY, "bleed-seconds", tier),
                            s(type, AbilitySlot.PRIMARY, "bleed-dps", tier),
                            (int) s(type, AbilitySlot.PRIMARY, "max-stacks", tier));
                    Particles.spawn(victim.getWorld(), Particle.BLOCK, victim.getLocation().add(0, 1, 0), 25, 0.3, 0.5, 0.3,
                            org.bukkit.Material.REDSTONE_BLOCK.createBlockData());
                }
            }
            case GIANTSBLOOD -> {
                if (plugin.hits().useMail(id)) {
                    plugin.status().rentMail(attacker, victim, s(type, AbilitySlot.SECONDARY, "armor-reduction", tier),
                            (int) (s(type, AbilitySlot.SECONDARY, "duration", tier) * 20));
                    int dur = (int) s(type, AbilitySlot.SECONDARY, "durability-damage", tier);
                    for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                        if (victim.getEquipment() != null && !victim.getEquipment().getItem(slot).getType().isAir()) {
                            victim.damageItemStack(slot, dur);
                        }
                    }
                    victim.getWorld().playSound(victim.getLocation(), Sound.BLOCK_ANVIL_DESTROY, 1.2f, 0.8f);
                    Particles.spawn(victim.getWorld(), Particle.CRIT, victim.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.3);
                }
            }
            case NIGHTSHROUD -> {
                dmg += plugin.hits().useKnave(id);
                if (tier == Tier.CHAMPION && plugin.hits().useCrit(id)) {
                    dmg *= p(type, "champion-crit-multiplier", tier);
                    Particles.spawn(victim.getWorld(), Particle.CRIT, victim.getLocation().add(0, 1, 0), 25, 0.4, 0.5, 0.4, 0.3);
                }
            }
            case WINTERBOUND -> {
                boolean slowed = victim.hasPotionEffect(PotionEffectType.SLOWNESS) || plugin.status().isShackled(victim);
                if (tier == Tier.CHAMPION && slowed) dmg *= 1 + p(type, "champion-slowed-bonus", tier);
                victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) (p(type, "slow-seconds", tier) * 20),
                        (int) p(type, "slow-amplifier", tier)));
                chillHit(attacker, victim, tier);
            }
        }
        if (dmg != event.getDamage()) event.setDamage(dmg);

        if (type == SealType.BLOODTITHE) {
            double pct = p(type, "lifesteal", tier);
            later(() -> {
                if (attacker.isDead()) return;
                double max = attacker.getAttribute(Attribute.MAX_HEALTH).getValue();
                attacker.setHealth(Math.min(max, attacker.getHealth() + event.getFinalDamage() * pct));
            });
        }
    }

    /** Winterbound Chill: every Nth hit on the same foe within the window freezes them (shatterable). */
    private void chillHit(Player attacker, LivingEntity victim, Tier tier) {
        SealType w = SealType.WINTERBOUND;
        long now = System.currentTimeMillis();
        long window = (long) (p(w, "chill-window", tier) * 1000);
        long[] c = chill.computeIfAbsent(attacker.getUniqueId(), k -> new java.util.HashMap<>())
                .computeIfAbsent(victim.getUniqueId(), k -> new long[2]);
        if (now - c[1] > window) c[0] = 0;
        c[0]++;
        c[1] = now;
        int needed = Math.max(1, (int) p(w, "chill-hits", tier));
        if (c[0] < needed) {
            Particles.spawn(victim.getWorld(), Particle.SNOWFLAKE, victim.getLocation().add(0, 1, 0), (int) c[0] * 4, 0.3, 0.5, 0.3, 0.01);
            return;
        }
        c[0] = 0;
        plugin.status().shackle(attacker, victim, (int) (p(w, "chill-freeze-seconds", tier) * 20), p(w, "chill-shatter-damage", tier));
        victim.getWorld().playSound(victim.getLocation(), Sound.BLOCK_GLASS_PLACE, 1.2f, 0.6f);
        Particles.spawn(victim.getWorld(), Particle.SNOWFLAKE, victim.getLocation().add(0, 1, 0), 40, 0.4, 0.7, 0.4, 0.05);
    }

    /** Winterbound Frostbite: whoever melees a Winterbound bearer is slowed and fatigued. */
    public void onMeleeTaken(Player victim, Player attacker) {
        if (!active(victim) || plugin.store().type(victim) != SealType.WINTERBOUND) return;
        int ticks = (int) (p(SealType.WINTERBOUND, "frostbite-seconds", plugin.store().tier(victim)) * 20);
        if (ticks <= 0) return;
        attacker.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 0));
        attacker.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, ticks, 0));
        Particles.spawn(attacker.getWorld(), Particle.SNOWFLAKE, attacker.getLocation().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0.01);
    }

    /** Nightshroud's weakness: standing in direct daylight. */
    public boolean sunlit(Player p) {
        if (!plugin.cfg().raw().getBoolean("seals.nightshroud.passive.sunlight-weakens", true)) return false;
        org.bukkit.World w = p.getWorld();
        return w.getEnvironment() == org.bukkit.World.Environment.NORMAL && w.isDayTime() && !w.hasStorm()
                && p.getEyeLocation().getBlock().getLightFromSky() >= 15;
    }

    public void forgetChill(UUID id) {
        chill.remove(id);
        chill.values().forEach(m -> m.remove(id));
    }

    /** Nightshroud Champion: any teleport (ender pearl, Knave's Step) primes a guaranteed critical. */
    public void onTeleport(Player p) {
        if (active(p) && plugin.store().type(p) == SealType.NIGHTSHROUD && plugin.store().tier(p) == Tier.CHAMPION && !sunlit(p)) {
            plugin.hits().armCrit(p.getUniqueId(), p(SealType.NIGHTSHROUD, "crit-window", Tier.CHAMPION));
        }
    }

    public boolean immuneToPearlDamage(Player p) { return active(p) && plugin.store().type(p) == SealType.NIGHTSHROUD && !sunlit(p); }
    public boolean immuneToFreeze(Player p) { return active(p) && plugin.store().type(p) == SealType.WINTERBOUND; }

    private double p(SealType t, String key, Tier tier) { return plugin.cfg().passive(t, key, tier); }
    private double s(SealType t, AbilitySlot slot, String key, Tier tier) { return plugin.cfg().stat(t, slot, key, tier); }
    private void later(Runnable r) { Bukkit.getScheduler().runTask(plugin, r); }
}
