package dev.warseals.perk;

import java.util.Map;

/** Player-facing descriptions of the gameplay perks, by seal or trim id. */
public final class PerkText {
    private PerkText() { }

    private static final Map<String, String> TEXT = Map.ofEntries(
            Map.entry("pyrebrand", "Smelter: raw iron, gold and copper you mine drop as ingots; animals drop cooked meat."),
            Map.entry("tempest", "Quick Study: +50% experience."),
            Map.entry("bloodtithe", "Blood Harvest: every mob you kill heals you 1 heart."),
            Map.entry("giantsblood", "Prospector: 25% chance for double ore drops."),
            Map.entry("nightshroud", "Unseen: hostile mobs ignore you while you sneak, until you hit them."),
            Map.entry("winterbound", "Frost Walk: water freezes under your feet (sneak to swim)."),
            Map.entry("rib", "Nether quartz and gold ore drop double half the time; ancient debris 15%."),
            Map.entry("vex", "Mobs you kill have a 10% chance to drop an emerald."),
            Map.entry("wild", "Fully grown crops you break replant themselves, and 30% of the time drop double."),
            Map.entry("bolt", "Copper ore drops double; creepers you kill drop extra gunpowder."),
            Map.entry("flow", "You get hungry half as fast."),
            Map.entry("dune", "Sand, red sand, gravel and clay drop double."),
            Map.entry("shaper", "Pickaxes and shovels wear out half as fast."),
            Map.entry("host", "Mobs you kill have a 25% chance to drop their loot twice."),
            Map.entry("wayfinder", "Luck II: better chest loot and fishing."),
            Map.entry("tide", "Fish bite twice as fast."),
            Map.entry("ward", "Your armor wears out half as fast."),
            Map.entry("silence", "You never set off sculk sensors or shriekers."),
            Map.entry("eye", "Endermen never get angry at you, and drop an extra pearl."),
            Map.entry("sentry", "Half your shots don't use up an arrow."),
            Map.entry("coast", "No mining slowdown underwater."),
            Map.entry("raiser", "Animals you breed have a 25% chance of twins."),
            Map.entry("snout", "Chop a tree's log with an axe to fell the whole tree (sneak to chop one log)."),
            Map.entry("spire", "Shulkers you kill drop an extra shell."));

    public static String of(String id) { return TEXT.getOrDefault(id, ""); }
}
