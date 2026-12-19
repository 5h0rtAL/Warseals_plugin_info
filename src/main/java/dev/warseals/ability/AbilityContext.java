package dev.warseals.ability;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.combat.CombatService;
import dev.warseals.combat.StatusService;
import dev.warseals.fx.Fx;
import dev.warseals.item.Text;
import dev.warseals.model.AbilitySlot;
import dev.warseals.model.SealType;
import dev.warseals.model.Tier;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;

import java.util.function.IntPredicate;

public record AbilityContext(Warseals plugin, Player player, SealType type, Tier tier, AbilitySlot slot) {

    public double stat(String key) { return plugin.cfg().stat(type, slot, key, tier); }
    public double passive(String key) { return plugin.cfg().passive(type, key, tier); }
    public int ticks(String key) { return (int) Math.round(stat(key) * 20); }
    public boolean champion() { return tier == Tier.CHAMPION; }

    public CombatService combat() { return plugin.combat(); }
    public StatusService status() { return plugin.status(); }
    public Fx fx() { return plugin.fx(); }
    public HitState hits() { return plugin.hits(); }

    public void fail(String reason) { player.sendActionBar(Text.mm("<red>" + reason)); }

    /** First harmable living entity the player is looking at, blocked by walls. */
    public LivingEntity lookTarget(double range) {
        Location eye = player.getEyeLocation();
        RayTraceResult r = player.getWorld().rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true, 0.6,
                e -> e instanceof LivingEntity le && !e.equals(player) && combat().canHarm(player, le));
        return r != null && r.getHitEntity() instanceof LivingEntity le ? le : null;
    }

    /**
     * Where a ground-targeted ability should land: at the feet of the foe under the crosshair
     * (block rays pass straight through players, so aiming at someone would otherwise land far
     * behind them), or else the top-centre of the block the player is looking at. Null if neither.
     */
    public Location aimPoint(double range) {
        LivingEntity foe = aimEntity(range);
        return foe == null ? lookBlock(range) : groundUnder(foe);
    }

    /**
     * The living thing under the crosshair within range, or null. Any living thing counts, even one the
     * ability can't hurt: land where the player aimed, and let explainMiss say why it was spared.
     */
    public LivingEntity aimEntity(double range) {
        Location eye = player.getEyeLocation();
        RayTraceResult r = player.getWorld().rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true, 0.6,
                e -> e instanceof LivingEntity && !e.equals(player)
                        && !(e instanceof Player pl && pl.getGameMode() == org.bukkit.GameMode.SPECTATOR));
        return r != null && r.getHitEntity() instanceof LivingEntity le ? le : null;
    }

    /** The ground under an entity (so a foe who is jumping or on a ledge edge is still hit), or its feet. */
    public Location groundUnder(LivingEntity e) {
        Location feet = e.getLocation();
        for (int down = 0; down < 6; down++) {
            Block below = feet.clone().subtract(0, down + 0.01, 0).getBlock();
            if (below.getType().isSolid()) {
                Location l = feet.clone();
                l.setY(below.getY() + 1.0);
                l.setPitch(0); l.setYaw(0);
                return l;
            }
        }
        feet.setPitch(0); feet.setYaw(0);
        return feet;
    }

    /** Tells the caster why an area ability hurt nobody: nobody in range, or the first reason someone in range was spared. */
    public void explainMiss(String ability, Location at, double radius) {
        for (LivingEntity e : at.getNearbyLivingEntities(radius)) {
            if (e.equals(player) || e.getLocation().distanceSquared(at) > radius * radius) continue;
            String why = combat().harmBlocker(player, e);
            if (why != null) { missNotice(ability + " missed: " + e.getName() + " " + why + "."); return; }
        }
        missNotice(ability + " hit no one: nobody was within " + (int) Math.round(radius) + " blocks of where it landed.");
    }

    private void missNotice(String msg) {
        plugin.abilities().notice(player, Text.mm("<red>" + msg));   // held on the HUD for a moment
        player.sendMessage(Text.msg("<gray>" + msg));                 // and kept in chat
    }

    /** Top-centre of the block the player is looking at, or null. */
    public Location lookBlock(double range) {
        RayTraceResult r = player.rayTraceBlocks(range, FluidCollisionMode.NEVER);
        if (r == null || r.getHitBlock() == null) return null;
        Block b = r.getHitBlock();
        return b.getLocation().add(0.5, 1.0, 0.5);
    }

    /** Runs body(t) every period ticks with t = elapsed ticks; stops when it returns false or the player leaves. */
    public void repeat(int period, IntPredicate body) {
        new BukkitRunnable() {
            int t = 0;
            @Override public void run() {
                if (!player.isOnline() || !body.test(t)) { cancel(); return; }
                t += period;
            }
        }.runTaskTimer(plugin, 0, period);
    }

    /**
     * Debris that hurts: each flying chunk damages a foe it passes through (once per chunk),
     * and one cast can hit the same foe with at most maxHitsPerTarget chunks.
     */
    public void hurtfulDebris(Location center, double radius, int count, double damagePerChunk, int maxHitsPerTarget) {
        java.util.List<org.bukkit.entity.FallingBlock> chunks = fx().debris(center, radius, count);
        if (damagePerChunk <= 0 || maxHitsPerTarget <= 0) return;
        java.util.Map<java.util.UUID, Integer> hitsPerTarget = new java.util.HashMap<>();
        java.util.Set<String> chunkHits = new java.util.HashSet<>();
        repeat(1, t -> {
            boolean anyAlive = false;
            for (org.bukkit.entity.FallingBlock fb : chunks) {
                if (!fb.isValid()) continue;
                anyAlive = true;
                for (LivingEntity e : combat().enemiesNear(player, fb.getLocation(), 1.1)) {
                    if (hitsPerTarget.getOrDefault(e.getUniqueId(), 0) >= maxHitsPerTarget) continue;
                    if (!chunkHits.add(fb.getUniqueId() + ">" + e.getUniqueId())) continue;
                    hitsPerTarget.merge(e.getUniqueId(), 1, Integer::sum);
                    combat().damage(player, e, damagePerChunk);
                    Particles.spawn(e.getWorld(), org.bukkit.Particle.BLOCK, e.getLocation().add(0, 1, 0), 12, 0.3, 0.4, 0.3, fb.getBlockData());
                }
            }
            return anyAlive && t < 40;
        });
    }

    public void later(int delay, Runnable r) { plugin.getServer().getScheduler().runTaskLater(plugin, r, delay); }

    public static boolean safeSpot(Location feet) {
        Block f = feet.getBlock();
        return f.isPassable() && f.getRelative(0, 1, 0).isPassable() && f.getRelative(0, -1, 0).getType().isSolid();
    }
}
