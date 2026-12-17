# Mythical Weapons — design

## Intent
Give each of the six seals a one-of-a-kind endgame weapon: the strongest expression of the seal's theme, earned by reaching
Champion with that seal and claimed at an Altar. Each weapon exists once per server, so it becomes a trophy that people fight over.

## Decided by the owner
- One weapon per seal, crafted only by a Champion of that seal, at an Altar with a 4x4 grid. Each recipe uses one Heart plus themed ingredients.
- One per server (toggle `mythical-weapons-unique-per-world`; false = once per player). Record who claimed each weapon and when. Broadcast a message on claim.
- Weapons are protected from accidental loss: fire, lava, cactus, explosions, despawning and the void. They are unbreakable, and the tooltip shows who first claimed them.
- **Weapons drop on death like normal items, and work fully for whoever holds them** (owner's answer).
- Op commands `/mythical list` and `/mythical reset <weapon|all>`.
- The main toggle sits at the very top of the config, with the uniqueness toggle under it, then the balance numbers.
- New text goes in a language file.
- The weapon table (names, types, stats, abilities, ingredients, 4x4 patterns) was reviewed and accepted as proposed. It is reproduced below.

## Constraints (Paper plugin, vanilla clients)
- **No new block types.** The Altar is a placed vanilla **lodestone** that the plugin remembers (in the chunk's PDC). A floating item display
  with a custom model and ambient particles marks it. Breaking it returns the Altar item. It is immune to explosions and pistons.
- **No real 4x4 crafting grid on the client.** The Altar opens a 6-row chest-style menu. A resource-pack font glyph in the title draws an altar
  background (toggle `altar-gui-texture`), and it falls back to glass panes when the toggle is off.
- **No datapack recipe types or JEI/REI/EMI** (vanilla clients). The 4x4 recipes are data-driven in `config.yml` under `altar-recipes:`, the same
  way the existing `recipes:` section works. They are also shown on the `/seal` → Recipes page.
- **No SavedData.** Claims live in `plugins/Warseals/mythics.yml`, which is written on every change.
- **No existing lang files.** A new `lang/en_us.yml` is added for all mythic text (copied to the data folder, with jar defaults as fallback).
  Existing text is not refactored.
- **Config keys use dashes**, following the file's style.

## Approaches considered
1. **Lodestone base and chest-menu grid (chosen).** It works on vanilla clients, it's the pattern the plugin already uses (Exchange menu,
   DepositMenu), and every check runs on the server.
2. A custom block via a barrier block plus a display entity. This gives a fully custom look, but barriers can't be mined in survival, so it would
   need a fake mining system. Rejected: fragile.
3. Reusing a vanilla crafter or crafting table. These have 3x3 grids only. Rejected.

## The Altar
- **Item:** a lodestone item carrying PDC `warseals:special = altar` and a custom name. Recipe (3x3, config `recipes.altar`):
  `["CDC","OLO","OOO"]`, where C = crying obsidian, D = diamond block, O = obsidian, L = lodestone.
- **Placing it** records the block position in the chunk PDC and spawns a tagged ItemDisplay above it (model `warseals:altar_sigil`).
  Breaking it, in creative or survival, removes the record and the display. In survival it drops the Altar item instead of a lodestone.
  Explosions skip Altar blocks, and pistons can't move them. If a display goes missing, the chunk-load check respawns it.
- **Right-clicking** opens the Altar menu, and the lodestone's own behaviour (compass linking) is cancelled. Sneaking with a block in hand places the block, as vanilla does.
- **Menu (6 rows):** the grid is rows 1–4, columns 1–4 (slots 10–13, 19–22, 28–31, 37–40), and the output is slot 25.
  - Clicking or dragging works inside the grid.
  - Shift-clicking from the player inventory fills the grid: matching stacks first, then empty slots.
  - Shift-clicking the output crafts as many as possible into the inventory. Mythic recipes craft once.
  - When the menu closes, leftover items go back to the player, or drop if the inventory is full.
- **Matching (server side, the tick after any change):**
  1. Mythic shaped recipes. The pattern is trimmed to its bounding box, can sit anywhere in the grid, and also matches mirrored, as vanilla does.
     Ingredients are matched by Material or by a `warseals:<special>` item.
  2. Otherwise, a vanilla 3x3 recipe, if every item sits inside some 3x3 window. This uses `Bukkit.craftItemResult` on a copy for the
     preview, and the real call on take, so container items come back the vanilla way.
  3. When a mythic recipe matches but can't be crafted, the output shows a barrier item that explains why. An action-bar message says the same:
     - mythics are disabled
     - Champion is required ("Requires a Champion of the <seal>")
     - the seal is Tarnished
     - the weapon is already claimed ("The <weapon> has already been claimed by <player>.")
     - the player has already claimed it (per-player mode)
- **Taking a mythic result:**
  - Everything is checked again.
  - One item is consumed from each used slot. A container remainder (bucket) replaces the item, or goes to the inventory when the stack was larger than 1.
  - The claim is recorded and the weapon goes to the cursor, or the inventory on shift-click.
  - The claim is broadcast with a sound, and a themed particle and sound burst plays at the Altar.

## Claims (`mythics.yml`)
```yaml
claims:
  emberfall: { player: <uuid>, name: Steve, time: 1765900000000, instance: <uuid> }
per-player:                 # used when mythical-weapons-unique-per-world is false
  <player-uuid>:
    emberfall: { time: ..., instance: <uuid> }
```
- Every weapon item carries `warseals:mythic` (its id), `warseals:mythic_instance` (a UUID), and the claimer's name and time for the tooltip.
- **Shattering:** a weapon whose instance no longer matches a live claim is removed with a message the next time it is seen (join, held-item change,
  pickup, inventory open, or the 1s holder scan). That makes `/mythical reset` safe: the old copy can't sit next to a newly crafted one.
- `/mythical list` shows each weapon with its claimer and time, or "unclaimed". `/mythical reset <weapon|all>` clears the claim(s).
  `/mythical give <player> <weapon>` creates and records a claim (op, for testing and for replacing a weapon lost to a bug). Permission `warseals.admin`.

## Protection
On `ItemSpawnEvent` (and when entities load) for a mythic item entity:
- the item is made invulnerable, so fire, lava, cactus and explosions can't destroy it
- it gets an unlimited lifetime, so it never despawns
- it is tracked by the plugin

The item itself also has the damage-resistant `is_fire` component and is unbreakable.

A 5-tick scan of tracked items moves any item that falls below the world's minimum height:
- to the thrower's respawn point, if the thrower is online
- otherwise to the highest block at its x/z
- otherwise to the world spawn

Hoppers, chests and so on behave normally.

## Toggle off (`enable-mythical-weapons: false`)
- The Altar no longer makes mythic weapons; it still crafts vanilla recipes. The Warheart and Altar recipes stay.
- Weapons that already exist **keep their base stats** (they are items with attributes) but **their passive and active abilities do nothing**,
  and their tooltip notes this. Nothing is deleted, and turning the toggle back on restores everything.

## The Heart: Warheart
A new special item (`warseals:warheart`, PAPER base with a custom model). 3x3 recipe `["GSG","ECE","GHG"]`:
G = gold block, S = nether star, E = echo shard, C = Conqueror's Ember, H = Heart of the Sea.

## Weapons
All are unbreakable, have a glint, and are named in their seal's colour. Abilities go through `CombatService` (protection checks, combat tag;
armor-piercing when `combat.abilities-pierce-armor` is on). The active ability is used by right-clicking with the weapon in the main hand
(the trident uses sneak + right-click). The event is cancelled so the vanilla use (tilling, stripping, throwing) doesn't also happen.
Each weapon has its own `use_cooldown` group (`warseals:<id>`), so the client shows the cooldown on that weapon only. The HUD shows the
cooldown while the weapon is held. Every number lives under `mythics.weapons.<id>` in config.

| Seal | Weapon | Base | Dmg / speed | Passive | Active (cd) |
|---|---|---|---|---|---|
| Pyrebrand | Emberfall, the Pyre-Sworn Blade | netherite sword | 10 / 1.6 | Hits ignite 5s; burning targets take +15% from you | Pyre Wave (20s): 8-block cone, 6 dmg, burning ground 4s |
| Tempest | Skyrend, Herald of the Storm | trident (Loyalty III, Channeling) | 11 / 1.1, thrown 12 | Thrown Skyrend always returns and calls lightning in any weather | Stormcall (22s): chain lightning through up to 5 enemies, 5 dmg each |
| Bloodtithe | Tithereaper, the Crimson Harvest | netherite hoe | 10 / 1.2 | Heal 15% of damage dealt; hits inflict Bloodletting | Reaping (22s): 360° sweep r5, 5 dmg each, heal 50% of dealt |
| Giantsblood | Worldbreaker, Maul of the First Giants | mace | 9 / 0.7 (+vanilla smash) | Full knockback resistance; hits inflict Rent Mail | Earthsplitter (25s): 12-block fissure forward, launch + 6 dmg |
| Nightshroud | Duskfang, the Moonless Edge | netherite sword | 7 / 2.2 | Hits from behind +40% | Shadowstep (18s): teleport behind the crosshair target ≤20 blocks, invisible 3s, next hit crits |
| Winterbound | Hoarfang, the Glacier's Oath | netherite axe | 12 / 1.0 | Every 3rd hit freezes (Slowness IV 1.5s); attackers get frostbite | Absolute Zero (30s): r6 blizzard 5s, slow + 1 dmg/s, then frozen enemies shatter for 6 |

### 4x4 recipes (`H` = Warheart, `.` = empty)
```
Emberfall   F=fire charge M=magma block B=blaze rod N=netherite ingot L=lava bucket
  .F.B / FMH. / .NMF / L.F.
Skyrend     R=lightning rod T=trident W=breeze rod C=wind charge N=netherite ingot
  RTRC / CH.. / .W.C / CN..
Tithereaper W=nether wart block G=ghast tear C=crimson stem R=redstone block N=netherite ingot
  WWWN / .GH. / .C.R / C.R.
Worldbreaker I=iron block K=heavy core B=breeze rod N=netherite ingot
  IIII / IHKI / .B.. / .N..
Duskfang    E=echo shard Y=ender eye P=phantom membrane N=netherite ingot C=crying obsidian
  .EEC / EHY. / EPN. / .EEC
Hoarfang    B=blue ice W=powder snow bucket P=packed ice N=netherite ingot
  BW.B / .HP. / .PN. / B.WB
```

## Visuals
`tools/gen_textures.py` gains:
- 32x32 pixel-art handheld sprites for the six weapons
- the Warheart
- the Altar item and sigil
- a 176x222 altar menu background, used as a font glyph (`warseals:gui`, ascent 13, with negative-space advances)

Item models go in `resourcepack/assets/warseals/items|models|textures`. The thrown Skyrend still renders as the vanilla trident entity
(the client draws thrown tridents itself).

## Config (top of `config.yml`)
```yaml
# Mythical Weapons: one legendary weapon per seal, crafted at the Altar by a Champion of that seal.
# false = the Altar won't make them; existing ones keep their stats but their abilities stop working.
enable-mythical-weapons: true
# true = each weapon can be crafted once for the whole server; false = once per player.
mythical-weapons-unique-per-world: true
```
- The rest goes under `mythics:` (altar-gui-texture, ability multipliers, and per-weapon stats and cooldowns), plus `altar-recipes:`, with the Warheart and Altar recipes in `recipes:`.
- Existing config files get the two top keys inserted after the header comment on load, so they are visible. Other new keys fall back to the jar defaults.

## Non-goals / anti-goals
- No client mod, no recipe-viewer integration.
- No change to existing seals, ranks, trims or config keys.
- Never more than one live copy of a weapon in unique mode.
- Weapon abilities must not bypass protection (spawn protection, WorldGuard and so on).

## Left to the builder
Exact particle and sound choices, sprite art, menu filler layout, internal class split, and test scripts.
