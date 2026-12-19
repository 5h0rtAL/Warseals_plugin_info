package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Winterbound primary: a line of ice pikes bursts from the ground. */
public final class HoarfrostPikes implements Ability {
    private static final int TELL_TICKS = 6;

    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        Vector dir = p.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 1e-4) dir = new Vector(0, 0, 1);
        dir.normalize();
        int length = (int) c.stat("length");
        List<Location> points = new ArrayList<>();
        Location base = p.getLocation();
        for (int i = 1; i <= length; i++) {
            Location g = ground(base.clone().add(dir.clone().multiply(i)));
            if (g == null) break; // line stops at walls / cliffs
            points.add(g);
        }
        if (points.isEmpty()) { c.fail("No ground ahead."); return false; }
        // Tell: frost cracks race along the line first.
        for (Location l : points) {
            Particles.spawn(l.getWorld(), Particle.BLOCK, l, 6, 0.3, 0.05, 0.3, Material.ICE.createBlockData());
        }
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_POWDER_SNOW_STEP, 1.5f, 0.6f);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.6f);
        Particles.spawn(p.getWorld(), Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 30, 0.4, 0.5, 0.4, 0.05);
        Set<UUID> hit = new HashSet<>();
        java.util.Map<UUID, Long> contact = new java.util.HashMap<>(); // last contact-hit time per foe
        for (int i = 0; i < points.size(); i++) {
            Location l = points.get(i);
            c.later(TELL_TICKS + i, () -> erupt(c, l, hit, contact));
        }
        return true;
    }

    private void erupt(AbilityContext c, Location at, Set<UUID> hit, java.util.Map<UUID, Long> contact) {
        Player p = c.player();
        if (!p.isOnline()) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        c.fx().display(at, Material.PACKED_ICE.createBlockData(),
                new Vector3f(0.7f, (float) r.nextDouble(1.4, 2.2), 0.7f), (float) r.nextDouble(Math.PI), 50);
        at.getWorld().playSound(at, Sound.BLOCK_GLASS_BREAK, 0.8f, 1.4f);
        Particles.spawn(at.getWorld(), Particle.SNOWFLAKE, at.clone().add(0, 1, 0), 8, 0.3, 0.6, 0.3, 0.02);
        c.fx().spokes(at.clone().add(0, 0.4, 0), 1.2, 6, 0xFFFFFF, 0x7FD8FF, 5);
        for (LivingEntity e : c.combat().enemiesNear(p, at.clone().add(0, 0.5, 0), 1.5)) {
            if (!hit.add(e.getUniqueId())) continue;
            c.combat().damage(p, e, c.stat("damage"));
            e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, c.ticks("slow-seconds"), 1));
            c.combat().launch(e, new Vector(0, 0.45, 0));
            contact.put(e.getUniqueId(), System.currentTimeMillis());
        }
        // The pike keeps standing for ~2.5 s: touching it hurts, at most once a second per foe (across all pikes).
        double contactDamage = c.stat("pike-contact-damage");
        if (contactDamage <= 0) return;
        c.repeat(5, t -> {
            if (t < 5) return true;
            long now = System.currentTimeMillis();
            for (LivingEntity e : c.combat().enemiesNear(p, at.clone().add(0, 0.8, 0), 1.0)) {
                Long last = contact.get(e.getUniqueId());
                if (last != null && now - last < 1000) continue;
                contact.put(e.getUniqueId(), now);
                c.combat().damage(p, e, contactDamage);
                e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 1));
                e.getWorld().playSound(e.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.6f, 1.8f);
            }
            return t < 45;
        });
    }

    /** Standing surface near this column (within 3 blocks up/down), or null. */
    private static Location ground(Location l) {
        Block b = l.getBlock();
        for (int dy = 2; dy >= -3; dy--) {
            Block feet = b.getRelative(0, dy, 0);
            if (feet.isPassable() && feet.getRelative(0, -1, 0).getType().isSolid()) {
                return feet.getLocation().add(0.5, 0, 0.5);
            }
        }
        return null;
    }
}
