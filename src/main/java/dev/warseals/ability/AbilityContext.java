package dev.warseals.ability;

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

    public void later(int delay, Runnable r) { plugin.getServer().getScheduler().runTaskLater(plugin, r, delay); }

    public static boolean safeSpot(Location feet) {
        Block f = feet.getBlock();
        return f.isPassable() && f.getRelative(0, 1, 0).isPassable() && f.getRelative(0, -1, 0).getType().isSolid();
    }
}
