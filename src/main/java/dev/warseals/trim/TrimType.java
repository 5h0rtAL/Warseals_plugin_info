package dev.warseals.trim;

import org.bukkit.Material;
import org.bukkit.inventory.meta.trim.TrimPattern;

import java.util.Locale;
import java.util.Optional;

/** The 18 vanilla armor trim patterns, each a set of powers. Numbers live in config.yml under trims. */
public enum TrimType {
    RIB("Rib", "Ghast Bomb", 0xC1440E, Material.RIB_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Permanent Fire Resistance. Strength I and Speed I in the Nether.",
            "Launch a meteor that deals 4 hearts of armor-piercing damage to everyone where it explodes."),
    VEX("Vex", "Wings", 0x9EB3C7, Material.VEX_ARMOR_TRIM_SMITHING_TEMPLATE,
            "No fall damage. Hero of the Village VII.",
            "Your chestplate becomes an elytra (same protection) for 15s. Punch to boost like a rocket: costs saturation, then health."),
    WILD("Wild", "Vine", 0x4F7A28, Material.WILD_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Permanent Speed II. Every Absorption you get is one level higher.",
            "Shoot a vine: it damages the player it hits and pulls you to them, or pulls you to the block it hits."),
    BOLT("Bolt", "Conduct", 0xF2D43A, Material.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Permanent Speed II. Every melee hit with a trident strikes lightning.",
            "Dash forward behind a lightning spear, damaging everyone in your way."),
    FLOW("Flow", "Heavenscent", 0x7FD6E8, Material.FLOW_ARMOR_TRIM_SMITHING_TEMPLATE,
            "No fall damage. Triple jump: tap jump in mid-air to launch up and forward, twice. Wind charges have a 25% chance to come back.",
            "Fly high up and forward 25 to 45 blocks (random)."),
    DUNE("Dune", "Reed Javelins", 0xD9C27E, Material.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Permanent Haste II. Crossbows load TNT that explodes on impact.",
            "Draw 6 sugar cane javelins; punch to throw one. Each hit deals armor-piercing damage and sends the target flying. They don't come back."),
    SHAPER("Shaper", "Earth Spikes", 0xE6E6E6, Material.SHAPER_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Permanent Resistance I and Haste I.",
            "The ground cracks under every enemy near you, then stone spikes burst up, damaging them and launching them into the air. Step off a crack in time to dodge."),
    HOST("Host", "Trap", 0x8C6A4F, Material.HOST_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Regeneration I. Melee hits on players steal 2 hunger for you.",
            "Trap everyone around you: they can't move for 10s."),
    WAYFINDER("Wayfinder", "Compass", 0xB5874A, Material.WAYFINDER_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Permanent Speed I and Night Vision.",
            "Pick a player's head from a menu, then a compass tracks their location."),
    TIDE("Tide", "Whirlpool", 0x2F6FB5, Material.TIDE_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Every trident is a riptide trident, even out of water. Permanent Dolphin's Grace.",
            "A whirlpool sucks in enemies around you and hurts them, then flings them all away."),
    WARD("Ward", "Guard", 0x3B4A6B, Material.WARD_ARMOR_TRIM_SMITHING_TEMPLATE,
            "2 extra hearts. Absorption I after eating anything.",
            "Knock every enemy around you away and gain Haste II."),
    SILENCE("Silence", "Sonic Screech", 0x0F5257, Material.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Immune to negative effects. Hidden from the tab list, join, kill and death messages.",
            "True invisibility (armor and items too), Strength II, Speed II and Fire Resistance, and a roar that damages everyone around you."),
    EYE("Eye", "Eye Beam", 0x6B3FA0, Material.EYE_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Permanent invisibility (no particles). Ender pearls heal you instead of teleporting.",
            "Teleport behind the entity under your crosshair and hit them with a beam."),
    SENTRY("Sentry", "Explosive Arrows", 0x7A7A7A, Material.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Arrows deal 1 heart of armor-piercing damage and curve toward the closest entity.",
            "Every arrow you shoot in the next 5s explodes."),
    COAST("Coast", "Wave", 0x4FA3A5, Material.COAST_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Walk on water (sneak to sink). Permanent Water Breathing.",
            "Unleash a massive wave that deals more damage the further it goes."),
    RAISER("Raiser", "Reverse Knockback", 0xA0522D, Material.RAISER_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Permanent Jump Boost II. You take half knockback.",
            "For 20s your knockback is reversed: hits pull enemies toward you."),
    SNOUT("Snout", "Chop Lop", 0x5A3A2A, Material.SNOUT_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Strength I. Faster axe attack cooldown.",
            "Throw a golden axe where you look. It breaks shields and hits harder the further it flies (up to 9 hearts)."),
    SPIRE("Spire", "Spire Dash", 0xA36FA3, Material.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE,
            "Eat chorus fruit faster. Permanent invisibility, Night Vision and Fire Resistance.",
            "Dash up 6 blocks and forward 9 blocks.");

    private final String displayName, abilityName, passive, ability;
    private final int color;
    private final Material icon;

    TrimType(String displayName, String abilityName, int color, Material icon, String passive, String ability) {
        this.displayName = displayName;
        this.abilityName = abilityName;
        this.color = color;
        this.icon = icon;
        this.passive = passive;
        this.ability = ability;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String displayName() { return displayName; }
    public String abilityName() { return abilityName; }
    public String hex() { return String.format("#%06X", color); }
    public int rgb() { return color; }
    public Material icon() { return icon; }
    public String passiveText() { return passive; }
    public String perkText() { return dev.warseals.perk.PerkText.of(id()); }
    public String abilityText() { return ability; }

    public TrimPattern pattern() {
        return switch (this) {
            case RIB -> TrimPattern.RIB; case VEX -> TrimPattern.VEX; case WILD -> TrimPattern.WILD;
            case BOLT -> TrimPattern.BOLT; case FLOW -> TrimPattern.FLOW; case DUNE -> TrimPattern.DUNE;
            case SHAPER -> TrimPattern.SHAPER; case HOST -> TrimPattern.HOST; case WAYFINDER -> TrimPattern.WAYFINDER;
            case TIDE -> TrimPattern.TIDE; case WARD -> TrimPattern.WARD; case SILENCE -> TrimPattern.SILENCE;
            case EYE -> TrimPattern.EYE; case SENTRY -> TrimPattern.SENTRY; case COAST -> TrimPattern.COAST;
            case RAISER -> TrimPattern.RAISER; case SNOUT -> TrimPattern.SNOUT; case SPIRE -> TrimPattern.SPIRE;
        };
    }

    public static Optional<TrimType> of(TrimPattern p) {
        for (TrimType t : values()) if (t.pattern().equals(p)) return Optional.of(t);
        return Optional.empty();
    }

    public static Optional<TrimType> parse(String s) {
        for (TrimType t : values()) if (t.id().equalsIgnoreCase(s) || t.displayName.equalsIgnoreCase(s)) return Optional.of(t);
        return Optional.empty();
    }
}
