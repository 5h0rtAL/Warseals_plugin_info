package dev.warseals.mythic;

import dev.warseals.model.SealType;
import org.bukkit.Material;

import java.util.Locale;
import java.util.Optional;

/** The six Mythical Weapons, one per seal. Names and text live in lang/en_us.yml, numbers in config.yml (mythics.weapons). */
public enum MythicWeapon {
    EMBERFALL(SealType.PYREBRAND, Material.NETHERITE_SWORD, false),
    SKYREND(SealType.TEMPEST, Material.TRIDENT, true),
    TITHEREAPER(SealType.BLOODTITHE, Material.NETHERITE_HOE, false),
    WORLDBREAKER(SealType.GIANTSBLOOD, Material.MACE, false),
    DUSKFANG(SealType.NIGHTSHROUD, Material.NETHERITE_SWORD, false),
    HOARFANG(SealType.WINTERBOUND, Material.NETHERITE_AXE, false);

    private final SealType seal;
    private final Material base;
    private final boolean sneakToCast;

    MythicWeapon(SealType seal, Material base, boolean sneakToCast) { this.seal = seal; this.base = base; this.sneakToCast = sneakToCast; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public SealType seal() { return seal; }
    public Material base() { return base; }
    /** The trident's plain right-click throws it, so its ability is sneak + right-click. */
    public boolean sneakToCast() { return sneakToCast; }

    public static Optional<MythicWeapon> parse(String s) {
        if (s == null) return Optional.empty();
        for (MythicWeapon w : values()) if (w.id().equalsIgnoreCase(s.trim())) return Optional.of(w);
        return Optional.empty();
    }

    public static Optional<MythicWeapon> of(SealType seal) {
        for (MythicWeapon w : values()) if (w.seal == seal) return Optional.of(w);
        return Optional.empty();
    }
}
