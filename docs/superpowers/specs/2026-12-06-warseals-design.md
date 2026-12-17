# Warseals — Design (Paper 1.21.11)

Plugin name: **Warseals**. Each ability item is a **Warseal** — a war-seal pressed in wax and iron, granted to a warrior. Names were checked against Modrinth/CurseForge/Hangar/BuiltByBit to avoid the crowded "Relic", "Sigil" and "Gem" naming used by other SMP plugins.

## 1. Intent

A Paper 1.21.11 server plugin in the spirit of the "Bliss seals" SMP format: every player carries one ability seal that grants passives and two activated abilities, and the seal can be upgraded to get stronger. Unlike Bliss, abilities are built around **aggressive, high-impact PvP** — burst damage, armor-piercing damage, bleed, knockback/launch, crowd control, area denial, and loud visual destruction.

Target: a **medium-sized server** — so the design balances spectacle (big, flashy, satisfying) against fairness (every ability has a tell and a counter, admins can retune everything without code, abuse paths are closed).

The roster below is original, not a copy of Bliss's seals.

## 2. Goals / Non-goals / Anti-goals

**Goals**
- Server-side only. Clients need **only the resource pack** (pushed automatically on join).
- 6 seal types, 3 upgrade tiers, an valor (life) system that gives PvP stakes.
- Every damage/cooldown/radius/duration value in `config.yml`, reloadable live.
- Every ability has a visible/audible wind-up or tell, and at least one counterplay.

**Non-goals (v1)**
- No client mod, no custom keybinds, no custom GUI screens beyond vanilla inventories.
- No team/clan system of its own (respect existing protection plugins instead).
- No database; data lives on items and player data.

**Anti-goals (failure even if it "works")**
- Permanent terrain griefing from abilities.
- One-shot kills on full-health, full-netherite players.
- Valor farming via alts or repeat kills on the same player.
- Abilities working in spawn / PvP-disabled regions.

## 3. Constraints

- Paper API **1.21.11**, Java 21, Gradle (Kotlin DSL), `paper-plugin.yml` or `plugin.yml`.
- Seal items are a vanilla base item (e.g. `minecraft:amethyst_shard`) with the **`item_model` component** (`ItemMeta#setItemModel`) pointing to `warseals:<seal>_t<tier>`; seal data is stored in **PersistentDataContainer** keys.
- Resource pack: `assets/warseals/items/*.json` + models/textures for 6 seals × 3 tiers (+ Tarnished variant, Accolade Scroll, Champion's Writ, Valor Token, Pilgrim's Writ, Writ of Absolution, Conqueror's Ember). Delivered via `Player#addResourcePack` with URL + SHA-1 from config (or `server.properties`).
- Visual "destruction" uses `BlockDisplay` / `FallingBlock` entities that are removed and never placed — the world is never modified.
- Soft-depend on **WorldGuard** (respect `pvp` flag) — abilities are blocked anywhere PvP is denied.

## 4. Approaches considered

| Approach | Trade-off | Decision |
|---|---|---|
| **A. Hand-coded seals, config-driven numbers** | Fully custom violent effects; new seal types need code | **Chosen** |
| B. Generic YAML ability engine | New seals without code, but much bigger build and generic-feeling effects | Rejected |
| C. Built on MythicMobs skills | Heavy/partly paid dependency, update lag | Rejected |

Chosen by the user: **A**.

## 5. Core mechanics

### 5.1 Holding & activating
- The seal works only while in the **offhand**. That's the price: no shield or totem in offhand while your seal is active.
- **Primary ability:** press swap-hands (**F**) — `PlayerSwapHandItemsEvent`, cancelled.
- **Secondary ability:** **Shift + F**.
- Passives apply continuously while in offhand (refreshed every second; effects removed when it leaves the offhand).
- Cooldowns shown on the **action bar** (`⚔ Pyre Charge 6s | ☄ Siegefire READY`).

### 5.2 Ownership
- One seal per player. Random seal assigned on first join.
- Seal is **soulbound**: kept on death, cannot be dropped, put in containers, item frames, or hoppers; a stray copy in another player's inventory doesn't work for them (owner UUID in PDC) and is deleted on detection.
- **Pilgrim's Writ** (craftable, expensive) re-rolls seal type, keeping tier.

### 5.3 Tiers (upgrade path)
| Tier | Unlocks | How to get |
|---|---|---|
| I — Squire | Passive + Primary | Default |
| II — Knight | Secondary ability; all values scale up | **Accolade Scroll** — crafted (netherite ingot + 4 diamond blocks + 4 echo shards, configurable) |
| III — Champion | Stronger passive, ability upgrades listed per seal, new model/particles | **Champion's Writ** — requires a **Conqueror's Ember**, which drops only from PvP kills on players with ≥ 5 valor (anti-farm rules apply) |

Values scale per tier via config multipliers (defaults: Squire ×1.0, Knight ×1.25, Champion ×1.5 plus listed bonuses).

### 5.4 Valor (lives)
- Valor 0–10, stored on the **player** (PDC), starts at **5**.
- Any death: **−1**. Killing a player: **+1** to the killer (ability kills count; combat-tagged deaths credit the last attacker within 15 s).
- Valor modifies power: ≤2 → abilities −25% damage; 0 → seal **Tarnished** (passives and abilities disabled, tarnished model). ≥8 → +10% damage and −10% cooldowns.
- `/seal withdraw` turns 1 valor into a **Valor Token** item (tradeable, right-click to absorb). Can't withdraw below 1. Config toggle.
- Revival: a Tarnished player can craft a **Writ of Absolution** (expensive) to return to 1 valor.

### 5.5 Anti-abuse (medium-server rules)
- Killing the same player again within **30 min** gives no valor or Core.
- Optional same-IP kill block (config, default on).
- **Battle Mark** 15 s after dealing/taking player damage: logging out = death (valor loss, killer credited).
- Abilities blocked in PvP-off regions, at spawn radius (config), and against players in creative/spectator or with spawn protection.
- Global damage cap per ability hit (config, default 12 HP before armor); armor-piercing ("true") damage capped at 6 HP per instance and never bypasses totems.

## 6. Seal roster

Format per ability: **effect** · tell · counter · default Squire / Knight / Champion values. All numbers are config defaults.

### 6.1 Pyrebrand Seal (fire, burst & zoning)
- **Passive:** Fire Resistance; melee ignites for 3 s. *Champion:* attacking burning targets deals +15%.
- **Primary — Pyre Charge:** dash 8 blocks forward, striking anyone in the way for 4 / 5 / 6 HP and setting them alight, leaving a 4 s fire trail (damages 2 HP/s to enemies standing in it). Tell: flame burst + blaze sound. Counter: water, fire resistance, stepping off the line. CD 14 / 12 / 10 s.
- **Secondary — Siegefire:** mark a block within 30 blocks; after a 1.5 s warning ring of particles, a flaming trebuchet stone (display entity) slams down: 8 / 10 / 12 HP in 4-block radius, launches up, ignites; fake crater debris flies out (BlockDisplays, removed after 3 s). Counter: leave the warning ring. CD 60 / 50 / 45 s. *Champion:* leaves **Smoldering Ruin**, a 5 s magma field (slowness + 1 HP/s).

### 6.2 Tempest Seal (lightning, chaining burst)
- **Passive:** Speed I; 15% chance on melee to spark for 2 extra HP (armor-piercing).
- **Primary — Herald's Arc:** bolt to looked-at player (20 blocks), chains to 2 / 3 / 4 more within 6 blocks; 6 HP first target, −1 per jump. Tell: crackle charge 0.4 s. Counter: spread out, line-of-sight. CD 18 / 15 / 12 s.
- **Secondary — Tourney Ring:** ring of lightning (radius 6) for 5 s. Enemies crossing the edge take 5 HP + 2 s Slowness III and are knocked back inside. Counter: break LoS to caster isn't enough — must kill/out-wait; ender pearls cross freely (deliberate counter). CD 70 / 60 / 50 s. *Champion:* ring shrinks to radius 3 over its duration.

### 6.3 Bloodtithe Seal (lifesteal, bleed, sustain)
- **Passive:** 10% / 12% / 15% melee lifesteal.
- **Primary — Barbed Edge:** next 3 melee hits within 8 s apply **Bloodletting**: 1 HP every 1 s for 5 s, armor-piercing, stacks up to 3. Tell: red particles drip off the caster's weapon. Counter: milk/golden apple clears Bloodletting (config), disengage. CD 20 / 17 / 14 s.
- **Secondary — Tithe of Blood:** rip 4 / 5 / 6 HP from every enemy within 6 blocks (armor-piercing, capped), heal 2 HP per enemy hit. Tell: 0.8 s blood-ring wind-up with heartbeat sound. Counter: get out of the ring during wind-up. CD 75 / 65 / 55 s. *Champion:* overheal becomes absorption hearts (max 4).

### 6.4 Giantsblood Seal (strength, knockback, armor break)
- **Passive:** Strength I; 50% knockback resistance. *Champion:* Strength II when below 50% HP.
- **Primary — Sundering Blow:** leap up, then slam: 6 / 7 / 8 HP in 5-block radius, launches enemies upward; fake broken-ground debris. Caster takes no fall damage from it. Tell: leap itself. Counter: be airborne / out of radius. CD 16 / 14 / 12 s.
- **Secondary — Mailbreaker:** next melee hit within 6 s inflicts **Rent Mail**: target's armor attribute −30% / −40% / −50% for 8 s and their armor takes 3× durability damage from that hit. Tell: weapon glows, anvil-break sound on hit. Counter: dodge the one empowered hit. CD 50 / 45 / 40 s.

### 6.5 Nightshroud Seal (mobility, assassination)
- **Passive:** Night Vision; immune to own ender pearl damage. *Champion:* first hit after teleporting is a guaranteed critical.
- **Drawbacks (added after playtesting):**
  - **Exposed:** after every Knave's Step the bearer glows for 3 s and takes +15% damage from every source.
  - **Sunlight:** under the open daytime sky the bearer loses pearl-damage immunity and the Champion crit. Rain, the Nether and the End don't count. The HUD shows ◉ Exposed or ☀ Sunlit.
- **Primary — Knave's Step:** blink behind the looked-at player within 15 blocks (or 10 blocks forward if none). Next hit within 3 s deals +4 HP. Tell: purple puff + enderman sound at both ends. Counter: back against a wall (blink fails if no safe spot). CD 15 / 13 / 11 s.
- **Secondary — Abyss Maw:** spawn a black hole at a spot within 20 blocks; it pulls enemies within 8 blocks inward for 3 s, then implodes for 8 / 10 / 12 HP in 3 blocks. Tell: loud pull sound and visible vortex. Counter: sprint/pearl out, blocks to anchor. CD 70 / 60 / 50 s.

### 6.6 Winterbound Seal (control, shatter combos)
- **Passive (buffed after playtesting):** immune to freezing/powder snow.
  - **Melee slow:** Slowness I at Squire, Slowness II at Knight and Champion, for 2.5 s.
  - **Chill:** every 4th hit on the same foe within 6 s freezes them for 0.75 / 1 / 1.25 s. Champion freezes on every 3rd hit. The next hit shatters the ice for 2 / 3 / 4 HP armor-piercing, less than Rime Shackles' 6.
  - **Frostbite:** anyone who melees the bearer gets Slowness I and Mining Fatigue I for 1.5 / 2 / 2.5 s.
  - *Champion:* hits on slowed or frozen targets deal +15%.
- **Primary — Hoarfrost Pikes:** line of ice pikes erupts 12 blocks forward (display entities): 5 / 6 / 7 HP, launches slightly, 3 s Slowness II. Tell: frost cracks race along the ground 0.3 s ahead. Counter: sidestep. CD 14 / 12 / 10 s.
- **Secondary — Rime Shackles:** **shackle** enemies within 5 blocks in place for 1.5 / 2 / 2.5 s (can't move/jump; can still attack/eat). The next hit on a frozen target **shatters** it: +6 HP armor-piercing (capped) and ends the freeze. Tell: 0.5 s ice wind-up. Counter: leave radius during wind-up; fire/lava thaws instantly. CD 65 / 55 / 50 s.

### 6.1.1 Siegefire rework (after playtesting)
Siegefire is now pure area damage. The impact hits everyone within 5 blocks for 8 / 10 / 12 as `falling_anvil` damage, which shields can't block (armor still counts). The ground then burns for 3 / 4 / 5 s at 1 / 1.5 / 2 armor-piercing damage per second, at every rank (Smoldering Ruin used to be Champion-only). If it hurts no one, the caster is told why, on the HUD and in chat: nobody in range, the target is in creative mode, PvP is off, spawn protection, or a protection plugin.

The stone follows the foe it was aimed at: for the first 1.0 s of the 1.5 s fall, the stone and its warning ring (orange) move with the foe. 0.5 s before landing (`lock-seconds`) it locks in place: the ring turns red and an anvil sound plays. That last half second is the dodge window. It also stops following, and locks where it is, if the foe dies, changes world or gets out of reach (range + radius from the caster, e.g. by ender pearl). A cast at empty ground doesn't move.

### 6.6.1 Aiming ground-targeted abilities (fixed after playtesting)
Siegefire and Abyss Maw land at the feet of whoever is under your crosshair, even someone they can't hurt. Otherwise they land on the block you're looking at. Before this fix, aiming at a player sent the ray straight past them, so the ability landed 12–19 blocks behind them or nowhere. Abyss Maw sets each caught foe's velocity toward the core every tick (`pull-speed`), so running away can't cancel the pull out, and it holds them in the core until the implosion. Ender pearls and walls still get you out.

### 6.7 World hazards (added after playtesting)
Every part of an ability that changes the scenery also hurts. Damage is credited to the caster and goes through the same protection checks and caps as everything else.
- **Debris** (Siegefire, Sundering Blow): each flying chunk damages a foe it hits, 1.5 HP, at most 3 chunks per foe per cast.
- **Standing ice pikes** (Hoarfrost Pikes): touching one deals 2 / 2.5 / 3 HP and slows, at most once a second per foe.
- **Vortex** (Abyss Maw): 1 / 1.5 / 2 HP per second of armor-piercing damage while being dragged in.
- **Edge bolts** (Tourney Ring): the bolt that strikes the edge each second deals 4 / 5 / 6 HP within 2.5 blocks and ignites.
- Pyre Charge's fire trail and Smoldering Ruin already hurt on contact.

### 6.8 Trims (added from "Trims SMP plugin ideas")
A second, independent power system built on vanilla armor trims. Its numbers follow the source document exactly; the cooldowns are the builder's call. All of it lives in `config.yml` under `trims:`.
- **Who has a trim:** someone wearing all 4 armor pieces with the same trim pattern (`pieces-needed: 4`), any material. Recomputed on every armor change, join and respawn. Passives are refreshed every 10 ticks as short ambient effects, so taking a piece off ends them within a second.
- **Seals vs trims:** top-level `mode: both | seals | trims`. With `seals` off, no seal is given, seal passives and abilities are inert, and `/seal` points to `/trim`.
- **Activation:** Shift+Q by default, cancelling the drop (needs an item in the main hand: an empty-hand drop sends no packet). Players can rebind it (§6.9). One cooldown per player for the trim ability.
- **Damage:** trim abilities use exact damage (no Valor scaling or seal damage caps), and still go through the usual PvP and protection checks. With `combat.abilities-pierce-armor: true` (default) every seal and trim ability hit is armor-piercing true damage; a lethal hit is delivered as a damage event so the kill is credited and a totem can pop.
- **Per trim:** see the README table. Implementation notes:
  - Rework (Dec 2026, from the owner's list):
    - Vex: Vex Swarm (fang line plus timed vexes that only hurt the owner's focus target, with per-vex hit delays). The perk gives emeralds and emerald blocks per kill and an elytra punch-boost that, by default, only works while combat-tagged.
    - Wild: Tiger Bite (pounce, bite, bleed, slow). The perk turns the old vine into a 45-block grapple fired by punching with a vine in hand (10s cooldown).
    - Bolt: Conduct's spear is drawn from particles with jolting arcs; the dash is longer and faster and deals 16. Perk: +0.5 attack speed while holding a trident (sword timing), Impaling adds Sharpness damage to every target, and the owner ignores lightning and lightning fire.
    - Shaper: Earth Spikes deals 4 on a 15s cooldown. The perk is the Exchange, a deposit menu that values plain items (`perks.exchange.values`) and sells items from `perks.exchange.shop` for the same value; leftover value is kept as credit.
    - Silence: Warden Mode (2 minutes of Strength II, Speed II, Fire Resistance). Seal abilities are blocked and the seal keys and trim key become Sonic Screech, Seismic Slam and Shriek, each with its own cooldown.
    - Eye: Void Gaze (a channelled beam that breaks if the target leaves your sight, then pulls them in front of you). The pearl heal cooldown equals the pearl throw cooldown. The perk gives pearls and gold per kill.
    - Sentry: Sniper Shot (a 1.5s scope with a red laser, then a hitscan shot with a headshot multiplier). The perk gives arrowless bows at Power V damage, with a per-shot bow cooldown; the phantom arrow can't be dropped, stored or kept.
    - Raiser: Uprising (lift, hold, slam) plus +25% melee damage against airborne targets.
    - Ward: Haste II passive; Guard has a larger radius, stronger knockback and gives Haste IV.
    - Wayfinder: The Hunt. Items are tagged with their maker (craft or smithing) and owner (pickup or inventory), and depositing such an item tracks that player with a private particle trail. Both players get messages at the start and at 100 blocks.
    - Host: Regeneration II with no hunger steal. The perk gives cobwebs per kill and Fortune III on any pickaxe (applied only for the block break, then restored).
    - Combat timer: the HUD shows the remaining combat tag and chat gives enter/leave messages. Logging out in combat kills the player and is announced.
  - Flow triple jump reads the jump key from the player's input packets (`PlayerInputEvent`): each fresh press in mid-air launches up (0.8) and toward the look direction (0.6), twice, refilled on landing. No flight toggling, so it never clashes with flying.
  - Shaper (changed after playtesting): Earth Spikes replaces Flashbang. The ground cracks under every enemy within 8 blocks for 0.5s, then a pointed-dripstone spike (block displays) bursts up from each crack: 4 damage (was 7) and an upward launch to whoever is on it. Passive: Resistance I and Haste I.
  - Balance after playtesting: Trap cooldown 90s → 60s, Eye Beam 6 → 10 damage, Conduct 8 → 12 damage.
  - Coast water-walking sends fake waterlogged barriers under the player, so nothing real is placed.
  - Silence hides the player with `unlistPlayer`.
  - Tide's riptide works out of water through `startRiptideAttack`; sneak to throw a trident normally.
  - Raiser halves the knockback it takes.
  - Chop Lop throws one golden axe item display; its damage is `min(cap, base + per-block × distance)`, and a blocking target's shield is lowered and put on cooldown before the hit.
- **Safety defaults:** Dune TNT doesn't break blocks. Heavenscent and Spire Dash cancel the fall damage of their own landing. Trapped (Host) players can't pearl or chorus out.

### 6.9 Keybinds
Each player picks the key for each ability (seal primary, seal secondary, trim) in `/seal` → Keybinds. Keys the server can see: F, Shift+F, Shift+Q (needs an item in hand), Double Shift (two sneak taps within 350 ms) and Shift+Jump (from input packets, works with an empty hand).
- Choices are stored on the player (PDC). Anything unchosen uses the defaults in `keybinds:`. `allow-custom: false` locks everyone to the defaults.
- No two abilities share a key: picking a taken key swaps the two, and clashes from changed defaults are resolved in favour of the player's choice.
- A key fires its ability only when it can: seal abilities need the seal in the offhand, the trim ability needs a trim. Otherwise the key does its normal thing (F still swaps, Q still drops).
- The seal item's lore, `/seal info`, the menus and the codexes show each player's own keys.

## 7. Commands & permissions
- `/seal info` — your seal, tier, valor, cooldowns.
- `/seal withdraw [amount]` — valor → Valor Tokens.
- `/sealadmin give <player> <seal> [tier]`, `settier`, `setvalor`, `reroll`, `resetcd`, `trim <player> <trim|none>`, `reload`.
- `/trim` (your trim page), `/trim info`, `/trim codex` (all 18 trims), `/trim keys`; `/seal trims`, `/seal keys`.
- Permissions: `warseals.use` (default true), `warseals.admin` (op), `warseals.bypass.cooldown`.

## 8. Config shape (sketch)
```yaml
resource-pack: { url: "...", sha1: "...", required: true, prompt: "Warseals pack" }
valor: { start: 5, max: 10, kill-gain: 1, death-loss: 1, repeat-kill-cooldown-minutes: 30, same-ip-block: true }
combat: { tag-seconds: 15, damage-cap: 12.0, true-damage-cap: 6.0, spawn-protection-radius: 50 }
tiers: { multipliers: { 1: 1.0, 2: 1.25, 3: 1.5 } }
seals:
  pyrebrand:
    enabled: true
    primary:  { cooldown: [14, 12, 10], dash-distance: 8, trail-seconds: 4, trail-dps: 2.0 }
    secondary: { cooldown: [60, 50, 45], damage: [8, 10, 12], radius: 4, warning-seconds: 1.5 }
  # ...one block per seal
recipes: { accolade-scroll: {...}, champions-writ: {...}, pilgrims-writ: {...}, writ-of-absolution: {...} }
```

## 9. Code structure (builder's call, suggested)
- `Warseals` (main) · `SealType` enum · `SealItem` (create/read PDC, item_model) · `PlayerData` (valor, cooldowns)
- `ability/Ability` interface (`activate(Player, int tier)`, `cooldown(tier)`) with one class per ability
- `listener/` — offhand swap activation, passive ticker, soulbound protection, death/kill valor, combat tag
- `effect/` — shared helpers: armor-piercing damage, bleed/freeze status manager, debris display spawner, warning rings
- `config/` — typed config loader + `/sealadmin reload`
- `resourcepack/` — separate folder, zipped by a Gradle task, SHA-1 printed for config

## 10. Left to the builder
- Exact particle/sound choices, model and texture art.
- Recipe specifics beyond the defaults above.
- Whether status effects (bleed, freeze, armor crack) show via vanilla effect icons or action bar.
- Balancing numbers after playtesting — defaults are a starting point.

## 11. Later additions
- Mythical Weapons (one per seal, the Altar, the Warheart): see `2026-12-17-mythical-weapons-design.md`.
