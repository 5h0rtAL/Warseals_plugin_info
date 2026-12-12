package dev.warseals.keys;

import dev.warseals.model.AbilitySlot;

/** An ability a player can put on a key. */
public enum KeyAction {
    SEAL_PRIMARY("seal-primary", "Seal ability", Bind.F),
    SEAL_SECONDARY("seal-secondary", "Seal secondary ability", Bind.SHIFT_F),
    TRIM("trim", "Trim ability", Bind.SHIFT_Q);

    private final String id;
    private final String label;
    private final Bind fallback;

    KeyAction(String id, String label, Bind fallback) {
        this.id = id;
        this.label = label;
        this.fallback = fallback;
    }

    public String id() { return id; }
    public String label() { return label; }
    public Bind fallback() { return fallback; }
    public boolean seal() { return this != TRIM; }

    public static KeyAction of(AbilitySlot slot) { return slot == AbilitySlot.PRIMARY ? SEAL_PRIMARY : SEAL_SECONDARY; }
    public AbilitySlot slot() { return this == SEAL_SECONDARY ? AbilitySlot.SECONDARY : AbilitySlot.PRIMARY; }
}
