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
            w.spawnParticle(Particle.DUST, center.getX() + Math.cos(a) * radius, center.getY() + 0.1,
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

    public void line(Location from, Location to, Particle particle, double step) {
        Vector dir = to.toVector().subtract(from.toVector());
        double len = dir.length();
        if (len < 0.01) return;
        dir.normalize().multiply(step);
        Location p = from.clone();
        for (double d = 0; d < len; d += step) {
            from.getWorld().spawnParticle(particle, p, 1, 0.05, 0.05, 0.05, 0);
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
