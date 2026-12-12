package dev.warseals.keys;

import java.util.Locale;
import java.util.Optional;

/** A key combination the server can see a player press. */
public enum Bind {
    F("f", "F", "Press F (swap hands)."),
    SHIFT_F("shift-f", "Shift+F", "Sneak and press F."),
    SHIFT_Q("shift-q", "Shift+Q", "Sneak and press Q. Hold any item: it isn't dropped."),
    DOUBLE_SHIFT("double-shift", "Double Shift", "Tap sneak twice quickly."),
    SHIFT_JUMP("shift-jump", "Shift+Jump", "Sneak and jump. Works with an empty hand.");

    private final String id;
    private final String label;
    private final String hint;

    Bind(String id, String label, String hint) {
        this.id = id;
        this.label = label;
        this.hint = hint;
    }

    public String id() { return id; }
    public String label() { return label; }
    public String hint() { return hint; }

    public Bind next() { return values()[(ordinal() + 1) % values().length]; }
    public Bind previous() { return values()[(ordinal() + values().length - 1) % values().length]; }

    /** Accepts the ids above plus the old trims.key names. */
    public static Optional<Bind> parse(String s) {
        if (s == null) return Optional.empty();
        String k = s.trim().toLowerCase(Locale.ROOT).replace('_', '-').replace('+', '-');
        return switch (k) {
            case "sneak-drop" -> Optional.of(SHIFT_Q);
            case "double-sneak" -> Optional.of(DOUBLE_SHIFT);
            case "swap" -> Optional.of(F);
            default -> {
                for (Bind b : values()) if (b.id.equals(k)) yield Optional.of(b);
                yield Optional.empty();
            }
        };
    }
}
