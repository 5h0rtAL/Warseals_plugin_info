package dev.warseals.gui;

import dev.warseals.model.SealType;

/** Short player-facing descriptions (numbers live in config.yml). */
public final class Codex {
    private Codex() { }

    public record Entry(String passive, String champion, String primary, String secondary) { }

    public static Entry of(SealType t) {
        return switch (t) {
            case PYREBRAND -> new Entry(
                    "Fire Resistance. Your strikes set foes ablaze.",
                    "Champion: +15% damage to burning foes.",
                    "Pyre Charge: dash forward, leaving a trail of searing flame.",
                    "Siegefire: a flaming stone follows your target, locks on 0.5s before it lands, crushes everyone in the area (shields can't block it), then the ground burns.");
            case TEMPEST -> new Entry(
                    "Speed I. Strikes may spark for armor-piercing damage.",
                    "Champion: the Tourney Ring closes in on those trapped inside.",
                    "Herald's Arc: a bolt that leaps from foe to foe.",
                    "Tourney Ring: a lightning ring; bolts strike its edge, walking out hurts.");
            case BLOODTITHE -> new Entry(
                    "Lifesteal on every melee strike. Extra hearts that grow with rank.",
                    "Champion: Tithe of Blood overheals into absorption hearts.",
                    "Barbed Edge: your next 3 strikes inflict Bloodletting.",
                    "Tithe of Blood: rip life from every foe around you.");
            case GIANTSBLOOD -> new Entry(
                    "Strength I. Resists knockback.",
                    "Champion: permanent Strength II.",
                    "Sundering Blow: leap and crash down; foes and debris fly skyward. Hits exponentially harder the further you fall.",
                    "Mailbreaker: your next strike inflicts Rent Mail, breaking armor.");
            case NIGHTSHROUD -> new Entry(
                    "Night Vision. Pearls can't hurt you, except in sunlight.",
                    "Champion: first strike after a teleport crits (not in sunlight).",
                    "Knave's Step: blink behind a foe and strike harder, then glow and take +15% damage for 3s.",
                    "Abyss Maw: a black hole tears at foes as it drags them in, then implodes.");
            case WINTERBOUND -> new Entry(
                    "Strikes slow; every 4th strike freezes. Attackers get frostbite.",
                    "Champion: freeze every 3rd strike; +15% damage to slowed foes.",
                    "Hoarfrost Pikes: ice pikes burst from the ground and cut anyone who touches them.",
                    "Rime Shackles: freeze nearby foes; the next strike shatters them.");
        };
    }
}
