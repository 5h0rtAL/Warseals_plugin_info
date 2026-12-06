package dev.warseals.model;

import java.util.Locale;
import java.util.Optional;

public enum Tier {
    SQUIRE("Squire", "I"), KNIGHT("Knight", "II"), CHAMPION("Champion", "III");

    private final String displayName;
    private final String numeral;

    Tier(String displayName, String numeral) { this.displayName = displayName; this.numeral = numeral; }

    public String displayName() { return displayName; }
    public String numeral() { return numeral; }
    public int index() { return ordinal(); }
    public String id() { return name().toLowerCase(Locale.ROOT); }
    public boolean atLeast(Tier other) { return ordinal() >= other.ordinal(); }

    public Optional<Tier> next() {
        return ordinal() + 1 < values().length ? Optional.of(values()[ordinal() + 1]) : Optional.empty();
    }

    public static Tier byIndex(int i) { return values()[Math.max(0, Math.min(values().length - 1, i))]; }

    public static Optional<Tier> parse(String s) {
        if (s == null) return Optional.empty();
        String v = s.trim();
        for (Tier t : values()) {
            if (t.id().equalsIgnoreCase(v) || t.numeral.equalsIgnoreCase(v) || String.valueOf(t.ordinal() + 1).equals(v)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }
}
