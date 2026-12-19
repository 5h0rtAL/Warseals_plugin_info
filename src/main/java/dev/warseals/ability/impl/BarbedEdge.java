package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import dev.warseals.fx.Fx;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Bloodtithe primary: the next few melee hits inflict Bloodletting (handled in Passives.onMelee). */
public final class BarbedEdge implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        c.hits().armBarbed(p.getUniqueId(), (int) c.stat("charges"), c.stat("window"));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1f, 1.4f);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_RETURN, 0.8f, 0.6f);
        c.fx().helix(p.getLocation(), 0.6, 2.0, 0x8A0012, 10);
        Particles.spawn(p.getWorld(), Particle.DAMAGE_INDICATOR, p.getLocation().add(0, 1, 0), 8, 0.3, 0.4, 0.3, 0.1);
        Particle.DustOptions blood = Fx.dust(0x8A0012, 1.1f);
        c.repeat(4, t -> {
            if (!c.hits().barbedArmed(p.getUniqueId())) return false;
            Particles.spawn(p.getWorld(), Particle.DUST, p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(0.4)).add(0, 1.0, 0),
                    4, 0.15, 0.2, 0.15, 0, blood);
            Particles.spawn(p.getWorld(), Particle.DRIPPING_LAVA, p.getLocation().add(0, 1, 0), 1, 0.2, 0.2, 0.2, 0);
            return true;
        });
        return true;
    }
}
