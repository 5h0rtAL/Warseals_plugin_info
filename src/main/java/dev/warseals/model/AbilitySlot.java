package dev.warseals.model;

public enum AbilitySlot {
    PRIMARY, SECONDARY;

    public String configKey() { return name().toLowerCase(java.util.Locale.ROOT); }
}
