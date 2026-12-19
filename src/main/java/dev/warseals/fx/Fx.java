package dev.warseals.fx;

import dev.warseals.item.Keys;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** Visual helpers. Every entity spawned here is temporary, non-persistent and never becomes a block. */
public final class Fx {
    private final Plugin plugin;
    private final Set<Entity> temporary = new HashSet<>();

    public Fx(Plugin plugin) { this.plugin = plugin; }

    public static Particle.DustOptions dust(int rgb, float size) { return new Particle.DustOptions(Color.fromRGB(rgb), size); }

    public void ring(Location center, double radius, Particle.DustOptions dust) {
        World w = center.getWorld();
        int points = (int) Math.max(16, radius * 10);
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points;
            Particles.spawn(w, Particle.DUST, center.getX() + Math.cos(a) * radius, center.getY() + 0.1,
                    center.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0, dust);
        }
    }

    /** A pulsing ring that warns players an ability is about to land. */
    public void warningRing(Location center, double radius, Particle.DustOptions dust, int ticks) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= ticks) { cancel(); return; }
                ring(center, radius, dust);
                ring(center, radius * (1 - (double) t / ticks), dust);
                t += 3;
            }
        }.runTaskTimer(plugin, 0, 3);
    }

    // ------------------------------------------------------------------ shared ability effects

    /** A colour fade from one RGB to another, for particles that glow then cool. */
    public static Particle.DustTransition fade(int from, int to, float size) {
        return new Particle.DustTransition(Color.fromRGB(from), Color.fromRGB(to), size);
    }

    /** Runs body(t) every tick for ticks ticks. */
    public void animate(int ticks, java.util.function.IntConsumer body) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (t >= ticks) { cancel(); return; }
                body.accept(t++);
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    /** A ring that races outward along the ground, kicking up the ground's blocks at its edge. */
    public void shockwave(Location center, double radius, int rgb, int ticks) {
        World w = center.getWorld();
        BlockData ground = center.clone().subtract(0, 0.5, 0).getBlock().getBlockData();
        boolean solid = ground.getMaterial().isSolid();
        Particle.DustTransition dust = fade(rgb, 0x2A2A2A, 1.6f);
        int steps = Math.max(2, ticks);
        animate(steps, t -> {
            double r = radius * (t + 1) / steps;
            int points = (int) Math.max(12, r * 8);
            for (int i = 0; i < points; i++) {
                double a = 2 * Math.PI * i / points;
                double x = center.getX() + Math.cos(a) * r, z = center.getZ() + Math.sin(a) * r;
                Particles.spawn(w, Particle.DUST_COLOR_TRANSITION, x, center.getY() + 0.15, z, 1, 0, 0.05, 0, 0, dust);
                if (solid && i % 3 == 0) Particles.spawn(w, Particle.BLOCK, x, center.getY() + 0.1, z, 1, 0.1, 0.05, 0.1, 0, ground);
            }
        });
    }

    /** Two strands spiralling up around a spot. */
    public void helix(Location base, double radius, double height, int rgb, int ticks) {
        World w = base.getWorld();
        Particle.DustTransition dust = fade(rgb, 0xFFFFFF, 1.0f);
        animate(ticks, t -> {
            double y = height * t / ticks;
            for (int s = 0; s < 2; s++) {
                double a = t * 0.7 + s * Math.PI;
                Particles.spawn(w, Particle.DUST_COLOR_TRANSITION, base.getX() + Math.cos(a) * radius, base.getY() + y,
                        base.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0, dust);
            }
        });
    }

    /** The flourish every ability gets when it fires: a ring at the feet and a quick helix in its colour. */
    public void cast(Location feet, int rgb) {
        ring(feet.clone().add(0, 0.05, 0), 0.9, dust(rgb, 1.2f));
        helix(feet, 0.65, 2.0, rgb, 8);
    }

    /** A jagged lightning bolt: a bright core with sparks, kinked at random like the real thing. */
    public void bolt(Location from, Location to, int rgb) {
        World w = from.getWorld();
        Vector dir = to.toVector().subtract(from.toVector());
        double len = dir.length();
        if (len < 0.01) return;
        int segments = (int) Math.max(3, len / 1.2);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Particle.DustOptions core = dust(rgb, 1.3f);
        Vector prev = from.toVector();
        for (int i = 1; i <= segments; i++) {
            Vector next = from.toVector().add(dir.clone().multiply((double) i / segments));
            if (i < segments) next.add(new Vector(r.nextDouble(-0.45, 0.45), r.nextDouble(-0.45, 0.45), r.nextDouble(-0.45, 0.45)));
            Vector step = next.clone().subtract(prev);
            double sl = step.length();
            int dots = (int) Math.max(2, sl / 0.18);
            for (int d = 0; d < dots; d++) {
                Vector pt = prev.clone().add(step.clone().multiply((double) d / dots));
                Particles.spawn(w, Particle.DUST, pt.getX(), pt.getY(), pt.getZ(), 1, 0, 0, 0, 0, core);
                if (d % 3 == 0) Particles.spawn(w, Particle.ELECTRIC_SPARK, pt.getX(), pt.getY(), pt.getZ(), 1, 0.05, 0.05, 0.05, 0.02);
            }
            prev = next;
        }
        Particles.spawn(w, Particle.FLASH, to, 1, 0, 0, 0, 0, Color.WHITE);
    }

    /** A stream that flies from one point to another along a curve (e.g. stolen blood). */
    public void stream(Location from, Location to, Particle.DustOptions dust, double lift, int ticks) {
        World w = from.getWorld();
        Vector a = from.toVector(), b = to.toVector();
        animate(ticks, t -> {
            for (int k = 0; k < 3; k++) {
                double f = Math.min(1, (t + k / 3.0) / ticks);
                Vector pt = a.clone().multiply(1 - f).add(b.clone().multiply(f)).add(new Vector(0, Math.sin(f * Math.PI) * lift, 0));
                Particles.spawn(w, Particle.DUST, pt.getX(), pt.getY(), pt.getZ(), 2, 0.05, 0.05, 0.05, 0, dust);
            }
        });
    }

    /** A burst of particles on a sphere's surface. */
    public void sphere(Location center, double radius, Particle.DustOptions dust, int points) {
        World w = center.getWorld();
        double golden = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < points; i++) {
            double y = 1 - (i / (double) (points - 1)) * 2, rr = Math.sqrt(1 - y * y), th = golden * i;
            Particles.spawn(w, Particle.DUST, center.getX() + Math.cos(th) * rr * radius, center.getY() + y * radius,
                    center.getZ() + Math.sin(th) * rr * radius, 1, 0, 0, 0, 0, dust);
        }
    }

    public void line(Location from, Location to, Particle particle, double step) {
        Vector dir = to.toVector().subtract(from.toVector());
        double len = dir.length();
        if (len < 0.01) return;
        dir.normalize().multiply(step);
        Location p = from.clone();
        for (double d = 0; d < len; d += step) {
            Particles.spawn(from.getWorld(), particle, p, 1, 0.05, 0.05, 0.05, 0);
            p.add(dir);
        }
    }

    /** Chunks of the ground fly up and vanish. Purely visual: they never land as blocks or drop items. */
    public java.util.List<FallingBlock> debris(Location center, double radius, int count) {
        java.util.List<FallingBlock> chunks = new java.util.ArrayList<>();
        World w = center.getWorld();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            double a = r.nextDouble(2 * Math.PI), d = r.nextDouble(radius);
            Location spot = center.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            Block ground = w.getHighestBlockAt(spot);
            if (Math.abs(ground.getY() - center.getY()) > 4) ground = spot.getBlock().getRelative(0, -1, 0);
            Material m = ground.getType();
            BlockData data = (m.isSolid() && m.isBlock() && !m.isAir()) ? ground.getBlockData() : Material.DIRT.createBlockData();
            Location from = ground.getLocation().add(0.5, 1.05, 0.5);
            FallingBlock fb = w.spawn(from, FallingBlock.class, e -> {
                e.setBlockData(data);
                e.setDropItem(false);
                e.setCancelDrop(true);
                e.setHurtEntities(false);
                e.setPersistent(false);
                e.getPersistentDataContainer().set(Keys.DEBRIS, PersistentDataType.BYTE, (byte) 1);
            });
            fb.setVelocity(new Vector(r.nextDouble(-0.25, 0.25), r.nextDouble(0.45, 0.85), r.nextDouble(-0.25, 0.25)));
            track(fb, 40);
            chunks.add(fb);
        }
        return chunks;
    }

    public BlockDisplay display(Location at, BlockData data, Vector3f scale, float yawRadians, int lifeTicks) {
        BlockDisplay bd = at.getWorld().spawn(at, BlockDisplay.class, e -> {
            e.setBlock(data);
            e.setPersistent(false);
            e.setTransformation(new Transformation(
                    new Vector3f(-scale.x / 2, 0, -scale.z / 2),
                    new AxisAngle4f(yawRadians, 0, 1, 0), scale, new AxisAngle4f()));
        });
        track(bd, lifeTicks);
        return bd;
    }

    /** A flare: thin spokes fanning out from a centre in three shells, brightest at the front, then fading. */
    public void spokes(Location c, double radius, int count, int from, int to, int ticks) {
        World w = c.getWorld();
        Particle.DustTransition dust = fade(from, to, 1.0f);
        double base = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        animate(ticks, t -> {
            double f = (double) (t + 1) / ticks;
            for (int i = 0; i < count; i++) {
                double a = base + i * 2 * Math.PI / count;
                for (int s = 0; s < 3; s++) {
                    double rr = radius * f * (0.5 + 0.25 * s);
                    Particles.spawn(w, Particle.DUST_COLOR_TRANSITION, c.getX() + Math.cos(a) * rr, c.getY() + 0.2 + 0.1 * s,
                            c.getZ() + Math.sin(a) * rr, 1, 0, 0, 0, 0, dust);
                }
            }
        });
    }

    /** Three strands of dust spiralling inward and upward into the centre: a pull, tightening as it goes. */
    public void vortex(Location center, double radius, int from, int to, int ticks) {
        World w = center.getWorld();
        Particle.DustTransition dust = fade(from, to, 1.0f);
        animate(ticks, t -> {
            double f = (double) t / ticks;
            double rr = radius * (1 - 0.8 * f);
            for (int s = 0; s < 3; s++) {
                double a = t * 0.9 + s * 2 * Math.PI / 3;
                Particles.spawn(w, Particle.DUST_COLOR_TRANSITION, center.getX() + Math.cos(a) * rr,
                        center.getY() + 0.2 + 1.2 * f, center.getZ() + Math.sin(a) * rr, 1, 0, 0, 0, 0, dust);
            }
        });
    }

    /** Embers that drift up out of an area, cooling as they rise. */
    public void embers(Location base, double radius, int count, int from, int to, int ticks) {
        World w = base.getWorld();
        Particle.DustTransition dust = fade(from, to, 0.9f);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        animate(ticks, t -> {
            int n = Math.max(1, count / Math.max(1, ticks));
            for (int i = 0; i < n; i++) {
                double a = r.nextDouble(Math.PI * 2), d = r.nextDouble(radius);
                Particles.spawn(w, Particle.DUST_COLOR_TRANSITION, base.getX() + Math.cos(a) * d,
                        base.getY() + r.nextDouble(0.2, 1.4), base.getZ() + Math.sin(a) * d, 1, 0.05, 0.12, 0.05, 0.02, dust);
            }
        });
    }

    public void track(Entity e, int lifeTicks) {
        temporary.add(e);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            e.remove();
            temporary.remove(e);
        }, lifeTicks);
    }

    public void removeAll() {
        temporary.forEach(Entity::remove);
        temporary.clear();
    }
}
