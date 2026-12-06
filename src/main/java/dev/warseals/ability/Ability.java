package dev.warseals.ability;

/** One activated ability. Return false if it could not fire (e.g. no target): no cooldown is spent. */
@FunctionalInterface
public interface Ability {
    boolean activate(AbilityContext ctx);
}
