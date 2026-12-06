package dev.warseals.ability;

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

    public Passives(Warseals plugin) { this.plugin = plugin; }

    public void start() { Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20, 20); }

    private boolean active(Player p) {
        return plugin.store().sealInOffhand(p) && !plugin.store().tarnished(p) && plugin.cfg().enabled(plugin.store().type(p));
    }

    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            plugin.store().sweep(p);
            if (!active(p)) { remove(p); continue; }
            SealType type = plugin.store().type(p);
            Tier tier = plugin.store().tier(p);
            applied.add(p.getUniqueId());
            removeMods(p); // re-added below if still Giantsblood
            switch (type) {
                case PYREBRAND -> give(p, PotionEffectType.FIRE_RESISTANCE, 0, SHORT);
                case TEMPEST -> give(p, PotionEffectType.SPEED, 0, SHORT);
                case GIANTSBLOOD -> {
                    double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
                    boolean enraged = tier == Tier.CHAMPION && p.getHealth() < max / 2;
                    give(p, PotionEffectType.STRENGTH, enraged ? 1 : 0, SHORT);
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
        if (!applied.remove(p.getUniqueId())) return;
        for (PotionEffectType t : new PotionEffectType[]{PotionEffectType.FIRE_RESISTANCE, PotionEffectType.SPEED,
                PotionEffectType.STRENGTH, PotionEffectType.NIGHT_VISION}) {
            PotionEffect cur = p.getPotionEffect(t);
            if (cur != null && cur.isAmbient() && cur.getDuration() <= NIGHT) p.removePotionEffect(t);
        }
        removeMods(p);
    }

    private static void removeMods(Player p) {
        StatusService.removeMod(p, Attribute.KNOCKBACK_RESISTANCE, Keys.MOD_GIANT_KB);
    }

    // ------------------------------------------------------------------ melee

    /** Called for real melee hits (never for ability damage). May modify the event's damage. */
    public void onMelee(EntityDamageByEntityEvent event, Player attacker, LivingEntity victim) {
        UUID id = attacker.getUniqueId();

        // Shatter works for anyone hitting a shackled foe.
        if (plugin.status().isShackled(victim)) {
            plugin.status().unshackle(victim.getUniqueId());
            double shatter = plugin.cfg().stat(SealType.WINTERBOUND, AbilitySlot.SECONDARY, "shatter-damage", Tier.KNIGHT);
            victim.getWorld().playSound(victim.getLocation(), Sound.BLOCK_GLASS_BREAK, 1.5f, 0.7f);
            victim.getWorld().spawnParticle(Particle.BLOCK, victim.getLocation().add(0, 1, 0), 40, 0.3, 0.6, 0.3,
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
                    victim.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, victim.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.2);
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
                    victim.getWorld().spawnParticle(Particle.BLOCK, victim.getLocation().add(0, 1, 0), 25, 0.3, 0.5, 0.3,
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
                    victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.3);
                }
            }
            case NIGHTSHROUD -> {
                dmg += plugin.hits().useKnave(id);
                if (tier == Tier.CHAMPION && plugin.hits().useCrit(id)) {
                    dmg *= p(type, "champion-crit-multiplier", tier);
                    victim.getWorld().spawnParticle(Particle.CRIT, victim.getLocation().add(0, 1, 0), 25, 0.4, 0.5, 0.4, 0.3);
                }
            }
            case WINTERBOUND -> {
                boolean slowed = victim.hasPotionEffect(PotionEffectType.SLOWNESS);
                if (tier == Tier.CHAMPION && slowed) dmg *= 1 + p(type, "champion-slowed-bonus", tier);
                victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) (p(type, "slow-seconds", tier) * 20), 0));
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

    /** Nightshroud Champion: any teleport (ender pearl, Knave's Step) primes a guaranteed critical. */
    public void onTeleport(Player p) {
        if (active(p) && plugin.store().type(p) == SealType.NIGHTSHROUD && plugin.store().tier(p) == Tier.CHAMPION) {
            plugin.hits().armCrit(p.getUniqueId(), p(SealType.NIGHTSHROUD, "crit-window", Tier.CHAMPION));
        }
    }

    public boolean immuneToPearlDamage(Player p) { return active(p) && plugin.store().type(p) == SealType.NIGHTSHROUD; }
    public boolean immuneToFreeze(Player p) { return active(p) && plugin.store().type(p) == SealType.WINTERBOUND; }

    private double p(SealType t, String key, Tier tier) { return plugin.cfg().passive(t, key, tier); }
    private double s(SealType t, AbilitySlot slot, String key, Tier tier) { return plugin.cfg().stat(t, slot, key, tier); }
    private void later(Runnable r) { Bukkit.getScheduler().runTask(plugin, r); }
}
