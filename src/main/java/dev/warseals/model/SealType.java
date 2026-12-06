package dev.warseals.model;

import net.kyori.adventure.text.format.TextColor;

import java.util.Locale;
import java.util.Optional;

public enum SealType {
    PYREBRAND("Pyrebrand Seal", TextColor.color(0xFF5A1F), "Pyre Charge", "Siegefire"),
    TEMPEST("Tempest Seal", TextColor.color(0x7FD8FF), "Herald's Arc", "Tourney Ring"),
    BLOODTITHE("Bloodtithe Seal", TextColor.color(0xB0102A), "Barbed Edge", "Tithe of Blood"),
    GIANTSBLOOD("Giantsblood Seal", TextColor.color(0xC8A060), "Sundering Blow", "Mailbreaker"),
    NIGHTSHROUD("Nightshroud Seal", TextColor.color(0x8A3CFF), "Knave's Step", "Abyss Maw"),
    WINTERBOUND("Winterbound Seal", TextColor.color(0xBFEFFF), "Hoarfrost Pikes", "Rime Shackles");

    private final String displayName;
    private final TextColor color;
    private final String primaryName;
    private final String secondaryName;

    SealType(String displayName, TextColor color, String primaryName, String secondaryName) {
        this.displayName = displayName;
        this.color = color;
        this.primaryName = primaryName;
        this.secondaryName = secondaryName;
    }

    public String displayName() { return displayName; }
    public TextColor color() { return color; }
    public String abilityName(AbilitySlot slot) { return slot == AbilitySlot.PRIMARY ? primaryName : secondaryName; }
    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<SealType> parse(String s) {
        if (s == null) return Optional.empty();
        for (SealType t : values()) if (t.id().equalsIgnoreCase(s.trim())) return Optional.of(t);
        return Optional.empty();
    }
}
