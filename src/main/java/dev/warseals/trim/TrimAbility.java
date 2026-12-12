package dev.warseals.trim;

/** A trim's activated ability. Return false if it could not fire: no cooldown is spent. */
@FunctionalInterface
public interface TrimAbility {
    boolean activate(TrimContext ctx);
}
