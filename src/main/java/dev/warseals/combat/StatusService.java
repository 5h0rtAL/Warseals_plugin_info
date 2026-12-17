package dev.warseals.combat;

import dev.warseals.fx.Particles;
import dev.warseals.fx.Fx;
import dev.warseals.item.Keys;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Timed effects: Bloodletting (bleed), Rime Shackles, Rent Mail and damaging ground fields. */
public final class StatusService {
    private static final class Bleed { UUID source; int secondsLeft; double dps; }
    private record Timed(UUID source, long untilTick, double shatter) {
        Timed(UUID source, long untilTick) { this(source, untilTick, Double.NaN); }
    }
    /** A damaging area (fire trail, Smoldering Ruin...). */
    public static final class Field {
        final UUID source; final Location center; final double radius; final double damagePerHalfSecond;
        final long untilTick; final Particle particle; final BlockData blockParticle;
        final int igniteTicks; final int slowTicks;
        public Field(UUID source, Location center, double radius, double dps, long untilTick,
                     Particle particle, BlockData blockParticle, int igniteTicks, int slowTicks) {
            this.source = source; this.center = center; this.radius = radius; this.damagePerHalfSecond = dps / 2;
            this.untilTick = untilTick; this.particle = particle; this.blockParticle = blockParticle;
            this.igniteTicks = igniteTicks; this.slowTicks = slowTicks;
        }
    }

    private final Plugin plugin;
    private final CombatService combat;
    private final Map<UUID, List<Bleed>> bleeds = new HashMap<>();
    private final Map<UUID, Timed> shackles = new HashMap<>();
    private final Map<UUID, Timed> rentMail = new HashMap<>();
    private final List<Field> fields = new ArrayList<>();
    private long tick;
    private BukkitTask task;

    public StatusService(Plugin plugin, CombatService combat, Fx fx) {
        this.plugin = plugin;
        this.combat = combat;
    }

    public void start() { task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1); }

    public void stop() {
        if (task != null) task.cancel();
        for (UUID id : new HashSet<>(shackles.keySet())) unshackle(id);
        for (UUID id : new HashSet<>(rentMail.keySet())) removeRentMail(id);
        bleeds.clear();
        fields.clear();
    }

    public long now() { return tick; }

    // ------------------------------------------------------------------ bleed

    public void addBleed(Player source, LivingEntity target, int seconds, double dps, int maxStacks) {
        List<Bleed> list = bleeds.computeIfAbsent(target.getUniqueId(), k -> new ArrayList<>());
        if (list.size() >= maxStacks) list.remove(0);
        Bleed b = new Bleed();
        b.source = source.getUniqueId(); b.secondsLeft = seconds; b.dps = dps;
        list.add(b);
    }

    public boolean clearBleed(UUID target) { return bleeds.remove(target) != null; }

    // ------------------------------------------------------------------ shackles

    public void shackle(Player source, LivingEntity target, int ticks) { shackle(source, target, ticks, Double.NaN); }

    /** @param shatterDamage damage the next strike deals by shattering the ice (NaN = Rime Shackles' value) */
    public void shackle(Player source, LivingEntity target, int ticks, double shatterDamage) {
        boolean already = shackles.containsKey(target.getUniqueId());
        shackles.put(target.getUniqueId(), new Timed(source.getUniqueId(), tick + ticks, shatterDamage));
        if (!already) {
            addMod(target, Attribute.MOVEMENT_SPEED, Keys.MOD_SHACKLE_SPEED, -1.0);
            addMod(target, Attribute.JUMP_STRENGTH, Keys.MOD_SHACKLE_JUMP, -1.0);
        }
        target.setFreezeTicks(Math.max(target.getFreezeTicks(), 140));
    }

    public boolean isShackled(LivingEntity e) { return shackles.containsKey(e.getUniqueId()); }

    public double shatterDamage(LivingEntity e, double fallback) {
        Timed t = shackles.get(e.getUniqueId());
        return t == null || Double.isNaN(t.shatter()) ? fallback : t.shatter();
    }

    public void unshackle(UUID id) {
        if (shackles.remove(id) == null) return;
        Entity e = Bukkit.getEntity(id);
        if (e instanceof LivingEntity le) {
            removeMod(le, Attribute.MOVEMENT_SPEED, Keys.MOD_SHACKLE_SPEED);
            removeMod(le, Attribute.JUMP_STRENGTH, Keys.MOD_SHACKLE_JUMP);
            le.setFreezeTicks(0);
        }
    }

    // ------------------------------------------------------------------ rent mail

    public void rentMail(Player source, LivingEntity target, double reduction, int ticks) {
        removeMod(target, Attribute.ARMOR, Keys.MOD_RENT_MAIL);
        addMod(target, Attribute.ARMOR, Keys.MOD_RENT_MAIL, -reduction);
        rentMail.put(target.getUniqueId(), new Timed(source.getUniqueId(), tick + ticks));
    }

    private void removeRentMail(UUID id) {
        if (rentMail.remove(id) == null) return;
        if (Bukkit.getEntity(id) instanceof LivingEntity le) removeMod(le, Attribute.ARMOR, Keys.MOD_RENT_MAIL);
    }

    // ------------------------------------------------------------------ fields

    public void addField(Field f) { fields.add(f); }

    /** Drop everything attached to an entity (death, logout). */
    public void clear(UUID id) {
        bleeds.remove(id);
        unshackle(id);
        removeRentMail(id);
    }

    // ------------------------------------------------------------------ ticking

    private void tick() {
        tick++;
        // expiries every tick
        expire(shackles, this::unshackle, true);
        expire(rentMail, this::removeRentMail, false);
        if (tick % 10 == 0) tickFields();
        if (tick % 20 == 0) tickBleeds();
        if (tick % 4 == 0) {
            for (UUID id : shackles.keySet()) {
                if (Bukkit.getEntity(id) instanceof LivingEntity le) {
                    Particles.spawn(le.getWorld(), Particle.SNOWFLAKE, le.getLocation().add(0, 1, 0), 3, 0.3, 0.6, 0.3, 0);
                }
            }
        }
    }

    private void expire(Map<UUID, Timed> map, java.util.function.Consumer<UUID> remover, boolean thawCheck) {
        List<UUID> done = new ArrayList<>();
        for (Map.Entry<UUID, Timed> en : map.entrySet()) {
            Entity e = Bukkit.getEntity(en.getKey());
            boolean thaw = thawCheck && e instanceof LivingEntity le && (le.getFireTicks() > 0 || le.isInLava());
            if (en.getValue().untilTick() <= tick || e == null || e.isDead() || thaw) done.add(en.getKey());
        }
        done.forEach(remover);
    }

    private void tickBleeds() {
        Iterator<Map.Entry<UUID, List<Bleed>>> it = bleeds.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, List<Bleed>> en = it.next();
            Entity e = Bukkit.getEntity(en.getKey());
            if (!(e instanceof LivingEntity target) || target.isDead()) { it.remove(); continue; }
            for (Bleed b : new ArrayList<>(en.getValue())) {
                Player src = Bukkit.getPlayer(b.source);
                if (src != null) combat.trueDamage(src, target, b.dps);
                Particles.spawn(target.getWorld(), Particle.DAMAGE_INDICATOR, target.getLocation().add(0, 1, 0), 3, 0.3, 0.4, 0.3, 0);
                Particles.spawn(target.getWorld(), Particle.BLOCK, target.getLocation().add(0, 1, 0), 8, 0.3, 0.4, 0.3,
                        org.bukkit.Material.REDSTONE_BLOCK.createBlockData());
                if (--b.secondsLeft <= 0) en.getValue().remove(b);
            }
            if (en.getValue().isEmpty()) it.remove();
        }
    }

    private void tickFields() {
        // A target is hurt by at most one field per caster per half-second, however many overlap.
        Set<String> hitThisCycle = new HashSet<>();
        Iterator<Field> it = fields.iterator();
        while (it.hasNext()) {
            Field f = it.next();
            if (f.untilTick <= tick) { it.remove(); continue; }
            if (f.blockParticle != null) {
                Particles.spawn(f.center.getWorld(), Particle.BLOCK, f.center, (int) (f.radius * 6), f.radius / 2, 0.1, f.radius / 2, f.blockParticle);
            }
            Particles.spawn(f.center.getWorld(), f.particle, f.center, (int) Math.max(2, f.radius * 4), f.radius / 2, 0.15, f.radius / 2, 0.01);
            Player src = Bukkit.getPlayer(f.source);
            if (src == null) continue;
            for (LivingEntity e : combat.enemiesNear(src, f.center, f.radius)) {
                if (!hitThisCycle.add(f.source + ">" + e.getUniqueId())) continue;
                combat.trueDamage(src, e, f.damagePerHalfSecond);
                if (f.igniteTicks > 0) e.setFireTicks(Math.max(e.getFireTicks(), f.igniteTicks));
                if (f.slowTicks > 0) e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, f.slowTicks, 0));
            }
        }
        if (!fields.isEmpty() && tick % 40 == 0) {
            for (Field f : fields) f.center.getWorld().playSound(f.center, Sound.BLOCK_FIRE_AMBIENT, 0.6f, 1f);
        }
    }

    // ------------------------------------------------------------------ attribute helpers

    public static void addMod(LivingEntity e, Attribute attr, NamespacedKey key, double amount) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst == null || inst.getModifier(key) != null) return;
        inst.addTransientModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    public static void removeMod(LivingEntity e, Attribute attr, NamespacedKey key) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst != null) inst.removeModifier(key);
    }
}
