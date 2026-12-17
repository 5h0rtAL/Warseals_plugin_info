package dev.warseals.ability.impl;

import dev.warseals.fx.Particles;
import dev.warseals.ability.Ability;
import dev.warseals.ability.AbilityContext;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Giantsblood secondary: the next melee hit inflicts Rent Mail (handled in Passives.onMelee). */
public final class Mailbreaker implements Ability {
    @Override public boolean activate(AbilityContext c) {
        Player p = c.player();
        c.hits().armMail(p.getUniqueId(), c.stat("window"));
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.7f, 0.6f);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_SMITHING_TABLE_USE, 1f, 0.7f);
        Particles.spawn(p.getWorld(), Particle.CRIT, p.getLocation().add(0, 1.1, 0), 30, 0.4, 0.5, 0.4, 0.3);
        c.repeat(2, t -> {
            if (!c.hits().mailArmed(p.getUniqueId())) return false;
            // sparks circling the weapon arm while the strike is primed
            double a = t * 0.5;
            org.bukkit.Location hand = p.getLocation().add(0, 1.1, 0).add(p.getLocation().getDirection().setY(0).normalize().multiply(0.45));
            Particles.spawn(p.getWorld(), Particle.ENCHANTED_HIT, hand.clone().add(Math.cos(a) * 0.3, Math.sin(a) * 0.3, 0), 2, 0.02, 0.02, 0.02, 0);
            if (t % 8 == 0) Particles.spawn(p.getWorld(), Particle.DUST, hand, 3, 0.1, 0.1, 0.1, 0, dev.warseals.fx.Fx.dust(0xC8A060, 1.1f));
            return true;
        });
        return true;
    }
}
