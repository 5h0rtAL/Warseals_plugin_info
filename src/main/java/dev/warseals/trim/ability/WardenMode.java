package dev.warseals.trim.ability;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.ability.AbilityContext;
import dev.warseals.ability.AbilityService;
import dev.warseals.fx.Fx;
import dev.warseals.item.Text;
import dev.warseals.keys.KeyAction;
import dev.warseals.trim.TrimContext;
import dev.warseals.trim.TrimType;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Silence: Warden Mode. For 2 minutes you have Strength II, Speed II and Fire Resistance, your seal is silenced,
 * and your three ability keys become warden attacks: Sonic Screech (trim key), Seismic Slam (seal primary key)
 * and Shriek (seal secondary key), each with its own cooldown.
 */
public final class WardenMode {
    public enum Move {
        SCREECH("Sonic Screech", "screech"), SLAM("Seismic Slam", "slam"), SHRIEK("Shriek", "shriek");
        final String label, key;
        Move(String label, String key) { this.label = label; this.key = key; }
    }

    private static final PotionEffectType[] BUFFS = {PotionEffectType.STRENGTH, PotionEffectType.SPEED, PotionEffectType.FIRE_RESISTANCE};

    private final Warseals plugin;
    private final Map<UUID, Long> until = new HashMap<>();
    private final Map<String, Long> ready = new HashMap<>();
    private final Map<String, Long> total = new HashMap<>();

    public WardenMode(Warseals plugin) { this.plugin = plugin; }

    private double stat(String key) { return plugin.cfg().trimStat(TrimType.SILENCE, "ability." + key); }

    public boolean active(Player p) { return until.getOrDefault(p.getUniqueId(), 0L) > System.currentTimeMillis(); }

    /** The trim key outside the mode: become the warden. */
    public boolean enter(TrimContext c) {
        Player p = c.player();
        long ms = (long) (c.stat("duration") * 1000);
        until.put(p.getUniqueId(), System.currentTimeMillis() + ms);
        for (Move m : Move.values()) ready.remove(p.getUniqueId() + ":" + m.key);
        buffs(p);
        Location at = p.getLocation();
        p.getWorld().playSound(at, Sound.ENTITY_WARDEN_EMERGE, 1.6f, 1f);
        p.getWorld().playSound(at, Sound.ENTITY_WARDEN_ROAR, 1.6f, 0.9f);
        Particles.spawn(p.getWorld(), Particle.SCULK_SOUL, at.clone().add(0, 1, 0), 60, 0.6, 1, 0.6, 0.05);
        Particles.spawn(p.getWorld(), Particle.SCULK_CHARGE_POP, at.clone().add(0, 0.2, 0), 80, 1.5, 0.1, 1.5, 0.02);
        c.fx().shockwave(at, 5, 0x0F5257, 8);
        c.fx().vortex(at.clone().add(0, 0.2, 0), 5, 0x29DFEB, 0x0F5257, 16);
        p.showTitle(net.kyori.adventure.title.Title.title(Text.mm("<#29DFEB><bold>WARDEN"),
                Text.mm("<gray>[" + plugin.keybinds().label(p, KeyAction.TRIM) + "] Screech  [" + plugin.keybinds().label(p, KeyAction.SEAL_PRIMARY)
                        + "] Slam  [" + plugin.keybinds().label(p, KeyAction.SEAL_SECONDARY) + "] Shriek"),
                net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(150), java.time.Duration.ofMillis(2200), java.time.Duration.ofMillis(500))));
        return true;
    }

    private void buffs(Player p) {
        long left = until.getOrDefault(p.getUniqueId(), 0L) - System.currentTimeMillis();
        int ticks = (int) Math.max(1, left / 50);
        int str = (int) stat("strength-level"), spd = (int) stat("speed-level");
        if (str > 0) give(p, PotionEffectType.STRENGTH, ticks, str - 1);
        if (spd > 0) give(p, PotionEffectType.SPEED, ticks, spd - 1);
        give(p, PotionEffectType.FIRE_RESISTANCE, ticks, 0);
    }

    private static void give(Player p, PotionEffectType t, int ticks, int amp) {
        PotionEffect cur = p.getPotionEffect(t);
        if (cur != null && (cur.getAmplifier() > amp || (cur.getAmplifier() == amp && cur.getDuration() >= ticks - 30))) return;
        p.addPotionEffect(new PotionEffect(t, ticks, amp, false, true, true));
    }

    /** A key was pressed while in the mode. */
    public void use(Player p, Move m) {
        String id = p.getUniqueId() + ":" + m.key;
        long now = System.currentTimeMillis();
        long left = ready.getOrDefault(id, 0L) - now;
        if (left > 0 && !p.hasPermission("warseals.bypass.cooldown")) {
            plugin.abilities().notice(p, Text.mm("<red>" + m.label + " is ready in " + (left + 999) / 1000 + "s."));
            return;
        }
        boolean fired = switch (m) {
            case SCREECH -> screech(p);
            case SLAM -> slam(p);
            case SHRIEK -> shriek(p);
        };
        if (!fired) return;
        long cd = (long) (stat(m.key + "-cooldown") * 1000);
        ready.put(id, now + cd);
        total.put(id, cd);
    }

    // ------------------------------------------------------------------ the three moves

    /** A sonic boom at whoever is under the crosshair: armor-piercing, goes through shields, knocks back. */
    private boolean screech(Player p) {
        double range = stat("screech-range");
        AbilityContext h = new AbilityContext(plugin, p, null, null, null);
        LivingEntity target = h.lookTarget(range);
        Location eye = p.getEyeLocation();
        Location end;
        if (target != null) {
            end = target.getLocation().add(0, target.getHeight() * 0.6, 0);
        } else {
            RayTraceResult r = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true);
            end = r != null ? r.getHitPosition().toLocation(p.getWorld()) : eye.clone().add(eye.getDirection().multiply(range));
        }
        Vector d = end.toVector().subtract(eye.toVector());
        double len = d.length();
        Vector step = len < 1e-3 ? new Vector() : d.clone().multiply(1 / len);
        p.getWorld().playSound(eye, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.5f, 1.4f);
        p.getWorld().playSound(eye, Sound.ENTITY_WARDEN_SONIC_BOOM, 2.5f, 1f);
        for (double s = 1.2; s <= len; s += 0.8) {
            Particles.spawn(p.getWorld(), Particle.SONIC_BOOM, eye.clone().add(step.clone().multiply(s)), 1, 0, 0, 0, 0);
        }
        if (target == null) {
            plugin.abilities().notice(p, Text.mm("<gray>The screech hit nothing."));
            return true;
        }
        plugin.combat().damageExact(p, target, stat("screech-damage"), DamageType.SONIC_BOOM);
        plugin.combat().launch(target, step.clone().setY(0).multiply(stat("screech-knockback")).setY(0.45));
        return true;
    }

    /** Pound the ground: a shockwave that hurts and throws everyone near you into the air. */
    private boolean slam(Player p) {
        double radius = stat("slam-radius");
        Location at = p.getLocation();
        p.getWorld().playSound(at, Sound.ENTITY_WARDEN_ATTACK_IMPACT, 2f, 0.6f);
        p.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.6f);
        Particles.spawn(p.getWorld(), Particle.BLOCK, at, 120, radius / 2, 0.2, radius / 2, at.clone().subtract(0, 1, 0).getBlock().getBlockData());
        Particles.spawn(p.getWorld(), Particle.SCULK_CHARGE_POP, at.clone().add(0, 0.2, 0), 60, radius / 2, 0.1, radius / 2, 0.02);
        plugin.fx().shockwave(at, radius, 0x0F5257, 8);
        plugin.fx().shockwave(at, radius * 0.6, 0x29DFEB, 6);
        for (LivingEntity e : plugin.combat().enemiesNear(p, at, radius)) {
            Vector away = e.getLocation().toVector().subtract(at.toVector()).setY(0);
            if (away.lengthSquared() < 1e-4) away = MobilityAbilities.flatLook(p);
            plugin.combat().damageExact(p, e, stat("slam-damage"), DamageType.PLAYER_ATTACK);
            plugin.combat().launch(e, away.normalize().multiply(0.8).setY(stat("slam-launch")));
        }
        return true;
    }

    /** A shriek: everyone nearby is plunged into Darkness, glows for you and is slowed. */
    private boolean shriek(Player p) {
        double radius = stat("shriek-radius");
        int ticks = (int) Math.round(stat("shriek-seconds") * 20);
        Location at = p.getLocation();
        p.getWorld().playSound(at, Sound.BLOCK_SCULK_SHRIEKER_SHRIEK, 2f, 0.9f);
        p.getWorld().playSound(at, Sound.ENTITY_WARDEN_HEARTBEAT, 2f, 1f);
        for (int i = 0; i < 4; i++) {
            int delay = i * 3;
            double r = radius * (i + 1) / 4;
            Bukkit.getScheduler().runTaskLater(plugin, () -> plugin.fx().ring(at.clone().add(0, 1, 0), r, Fx.dust(0x0F5257, 1.6f)), delay);
        }
        Particles.spawn(p.getWorld(), Particle.SHRIEK, at.clone().add(0, 0.5, 0), 1, 0, 0, 0, 0, 0);
        Particles.spawn(p.getWorld(), Particle.SHRIEK, at.clone().add(0, 0.5, 0), 1, 0, 0, 0, 0, 5);
        int n = 0;
        for (LivingEntity e : plugin.combat().enemiesNear(p, at, radius)) {
            e.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, ticks, 0));
            e.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, ticks, 0));
            e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks / 2, 1));
            plugin.combat().damageExact(p, e, stat("shriek-damage"), DamageType.MAGIC);
            n++;
        }
        if (n == 0) plugin.abilities().notice(p, Text.mm("<gray>No one heard the shriek."));
        return true;
    }

    // ------------------------------------------------------------------ upkeep

    /** Every half second: keep the buffs on, show the warden aura, and end the mode when time is up. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (UUID id : until.keySet().toArray(new UUID[0])) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) { until.remove(id); continue; }
            if (until.get(id) <= now) { end(p, true); continue; }
            buffs(p);
            Particles.spawn(p.getWorld(), Particle.SCULK_SOUL, p.getLocation().add(0, 1.2, 0), 2, 0.3, 0.5, 0.3, 0.01);
            Particles.spawn(p.getWorld(), Particle.DUST, p.getLocation().add(0, 1, 0), 4, 0.35, 0.6, 0.35, 0, Fx.dust(0x0F5257, 1.2f));
        }
    }

    /** Ends the mode (time up, death, trim lost). */
    public void end(Player p, boolean announce) {
        if (until.remove(p.getUniqueId()) == null) return;
        for (Move m : Move.values()) ready.remove(p.getUniqueId() + ":" + m.key);
        for (PotionEffectType t : BUFFS) {
            PotionEffect cur = p.getPotionEffect(t);
            if (cur != null && !cur.isAmbient() && cur.getDuration() <= 2400 + 40) p.removePotionEffect(t);
        }
        if (announce && p.isOnline()) {
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_DIG, 1.2f, 1f);
            plugin.abilities().notice(p, Text.mm("<gray>The warden sinks back into the deep. Your seal wakes up."));
        }
    }

    public String hud(Player p, long now) {
        Long end = until.get(p.getUniqueId());
        if (end == null || end <= now) return null;
        StringBuilder sb = new StringBuilder("<#29DFEB>◈ Warden " + (end - now + 999) / 1000 + "s");
        for (Move m : Move.values()) {
            String id = p.getUniqueId() + ":" + m.key;
            long left = ready.getOrDefault(id, 0L) - now;
            sb.append(" <dark_gray>| <#29DFEB>").append(m.label).append(" ");
            sb.append(left > 0 ? AbilityService.bar(left, total.getOrDefault(id, left)) + " <gray>" + (left + 999) / 1000 + "s" : "<green>READY");
        }
        return sb.toString();
    }

    /** Used by the seal ability to say why it can't fire. */
    public static String silencedMessage() { return "<#29DFEB>Your seal is silenced while you are the warden."; }
}
