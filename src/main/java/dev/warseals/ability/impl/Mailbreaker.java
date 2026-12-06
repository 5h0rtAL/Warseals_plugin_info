package dev.warseals.ability.impl;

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
        c.repeat(4, t -> {
            if (!c.hits().mailArmed(p.getUniqueId())) return false;
            p.getWorld().spawnParticle(Particle.ENCHANTED_HIT, p.getLocation().add(0, 1.1, 0), 6, 0.3, 0.3, 0.3, 0.05);
            return true;
        });
        return true;
    }
}
