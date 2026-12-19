package dev.warseals.mythic;

import dev.warseals.fx.Particles;
import dev.warseals.Warseals;
import dev.warseals.config.SealsConfig;
import dev.warseals.data.PlayerStore;
import dev.warseals.fx.Fx;
import dev.warseals.lang.Lang;
import dev.warseals.model.Tier;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/** Who may forge which Mythical Weapon, recording claims, and the claim fanfare. */
public final class MythicService {
    private final Warseals plugin;
    private final ClaimStore claims;
    private AltarRecipes recipes;

    public MythicService(Warseals plugin) {
        this.plugin = plugin;
        this.claims = new ClaimStore(plugin);
        reload();
    }

    public void reload() {
        recipes = AltarRecipes.load(cfg().altarRecipes(), plugin.getLogger());
        MythicItems.bumpLore();
    }

    private SealsConfig cfg() { return plugin.cfg(); }

    public AltarRecipes recipes() { return recipes; }
    public ClaimStore claims() { return claims; }
    public ClaimBook book() { return claims.book(); }

    /** An admin-issued spare: a working copy that doesn't claim the weapon, so crafting stays one-per-world. */
    public ItemStack spare(MythicWeapon w) {
        ClaimBook.Claim c = new ClaimBook.Claim(w.id(), new java.util.UUID(0, 0), "admin", System.currentTimeMillis(),
                book().grantSpare(w.id()));
        claims.save();
        return MythicItems.create(cfg(), w, c);
    }

    /** Why this player can't forge this weapon right now, or empty when they can. */
    public Optional<Component> checkCraft(Player p, MythicWeapon w) {
        Component weapon = MythicItems.name(w);
        if (!cfg().mythicsEnabled()) return Optional.of(Lang.get("mythic.reason.disabled"));
        PlayerStore s = plugin.store();
        if (!cfg().sealsOn() || !s.hasSeal(p) || s.type(p) != w.seal() || s.tier(p) != Tier.CHAMPION) {
            String hex = w.seal().color().asHexString();
            return Optional.of(Lang.get("mythic.reason.champion", Lang.comp("weapon", weapon),
                    Lang.comp("seal", Lang.itemRaw("<" + hex + ">" + w.seal().displayName()))));
        }
        if (s.tarnished(p)) return Optional.of(Lang.get("mythic.reason.tarnished", Lang.comp("weapon", weapon)));
        boolean unique = cfg().mythicsUnique();
        if (!book().canClaim(w.id(), p.getUniqueId(), unique)) {
            if (unique) {
                String who = book().claim(w.id()).map(ClaimBook.Claim::name).orElse("?");
                return Optional.of(Lang.get("mythic.reason.claimed", Lang.comp("weapon", weapon), Lang.str("player", who)));
            }
            return Optional.of(Lang.get("mythic.reason.claimed-you", Lang.comp("weapon", weapon)));
        }
        return Optional.empty();
    }

    /** A look at the weapon for the Altar's output slot (not a real claim). */
    public ItemStack preview(Player p, MythicWeapon w) {
        return MythicItems.create(cfg(), w, new ClaimBook.Claim(w.id(), p.getUniqueId(), p.getName(), System.currentTimeMillis(), new java.util.UUID(0, 0)));
    }

    /** Records the claim, saves it, tells the server, and returns the weapon. Call checkCraft first. */
    public ItemStack claim(Player p, MythicWeapon w) {
        ClaimBook.Claim c = book().record(w.id(), p.getUniqueId(), p.getName(), System.currentTimeMillis(), cfg().mythicsUnique());
        claims.save();
        return give(p, w, c);
    }

    /** Builds the item for an existing claim and announces it. */
    public ItemStack give(Player p, MythicWeapon w, ClaimBook.Claim c) {
        Component msg = Lang.get("mythic.broadcast", Lang.str("player", p.getName()), Lang.comp("weapon", MythicItems.name(w)));
        Bukkit.broadcast(msg);
        if (cfg().raw().getBoolean("mythics.broadcast-sound", true)) {
            for (Player o : Bukkit.getOnlinePlayers()) o.playSound(o.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
        }
        plugin.getLogger().info(p.getName() + " claimed the " + w.id() + " (instance " + c.instance() + ")");
        return MythicItems.create(cfg(), w, c);
    }

    /** The seal-themed burst at the Altar when a weapon is forged. */
    public void craftEffect(Location altar, MythicWeapon w) {
        Location at = altar.clone().add(0.5, 1.2, 0.5);
        World world = at.getWorld();
        Fx fx = plugin.fx();
        int rgb = w.seal().color().value();
        fx.helix(altar.clone().add(0.5, 0, 0.5), 1.1, 3, rgb, 30);
        fx.shockwave(altar.clone().add(0.5, 0.1, 0.5), 4, rgb, 16);
        fx.vortex(altar.clone().add(0.5, 0.2, 0.5), 2.4, rgb, 0xFFFFFF, 24);
        fx.spokes(at, 3, 18, 0xFFFFFF, rgb, 10);
        fx.embers(altar.clone().add(0.5, 0.1, 0.5), 2.5, 40, rgb, 0x1A1A1A, 20);
        Particles.spawn(world, Particle.DUST, at, 60, 0.6, 0.8, 0.6, 0, new Particle.DustOptions(Color.fromRGB(rgb), 1.6f));
        world.playSound(at, Sound.BLOCK_BEACON_POWER_SELECT, 1.2f, 0.8f);
        switch (w) {
            case EMBERFALL -> {
                Particles.spawn(world, Particle.FLAME, at, 80, 0.5, 1.0, 0.5, 0.08);
                Particles.spawn(world, Particle.LAVA, at, 20, 0.4, 0.4, 0.4, 0);
                world.playSound(at, Sound.ENTITY_BLAZE_SHOOT, 1.2f, 0.6f);
            }
            case SKYREND -> {
                world.strikeLightningEffect(altar.clone().add(0.5, 1, 0.5));
                Particles.spawn(world, Particle.ELECTRIC_SPARK, at, 80, 0.6, 1.0, 0.6, 0.2);
                world.playSound(at, Sound.ITEM_TRIDENT_THUNDER, 1.2f, 1f);
            }
            case TITHEREAPER -> {
                Particles.spawn(world, Particle.DAMAGE_INDICATOR, at, 30, 0.6, 0.6, 0.6, 0.1);
                Particles.spawn(world, Particle.FALLING_DRIPSTONE_LAVA, at.clone().add(0, 1, 0), 40, 0.8, 0.2, 0.8, 0);
                world.playSound(at, Sound.ENTITY_WARDEN_HEARTBEAT, 2f, 0.7f);
            }
            case WORLDBREAKER -> {
                Particles.spawn(world, Particle.EXPLOSION, at, 3, 0.4, 0.2, 0.4, 0);
                Particles.spawn(world, Particle.BLOCK, at.clone().add(0, -1, 0), 80, 1.2, 0.2, 1.2, 0,
                        altar.clone().add(0, -1, 0).getBlock().getBlockData());
                world.playSound(at, Sound.BLOCK_ANVIL_LAND, 1.2f, 0.5f);
            }
            case DUSKFANG -> {
                Particles.spawn(world, Particle.REVERSE_PORTAL, at, 120, 0.4, 0.8, 0.4, 0.05);
                Particles.spawn(world, Particle.SQUID_INK, at, 30, 0.4, 0.4, 0.4, 0.02);
                world.playSound(at, Sound.ENTITY_ENDERMAN_TELEPORT, 1.2f, 0.5f);
            }
            case HOARFANG -> {
                Particles.spawn(world, Particle.SNOWFLAKE, at, 120, 0.8, 1.0, 0.8, 0.05);
                Particles.spawn(world, Particle.ITEM_SNOWBALL, at, 30, 0.5, 0.5, 0.5, 0.1);
                world.playSound(at, Sound.BLOCK_GLASS_BREAK, 1.2f, 0.6f);
                world.playSound(at, Sound.ENTITY_PLAYER_HURT_FREEZE, 1f, 0.8f);
            }
        }
    }
}
