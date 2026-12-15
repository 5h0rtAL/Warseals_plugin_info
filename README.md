# Warseals

A Paper **1.21.11** plugin of medieval PvP ability seals. Every player is bound to one **Warseal**. Hold it in your offhand to gain its passive. Press **F** for its primary ability and **Shift+F** for its secondary (each player can change these keys in `/seal` → Keybinds). Seals rank up from **Squire** to **Knight** to **Champion**. **Valor** (0–10) is lost on death and won by slaying foes. At 0 your seal is **Tarnished** and stops working.

Server-side only. Players need only the resource pack, which the server can push to them on join.

| Seal | Passive | [F] Primary | [Shift+F] Secondary (Knight+) |
|---|---|---|---|
| Pyrebrand | Fire Resistance, ignite on hit | Pyre Charge: dash with a fire trail in any direction (look direction, or the way you're holding WASD) | Siegefire: a stone that follows its target, then an area strike shields can't block and burning ground |
| Tempest | Speed I, sparks on hit | Herald's Arc: chain lightning | Tourney Ring: lightning cage |
| Bloodtithe | Lifesteal, +1/+2/+3 hearts by rank | Barbed Edge: next hits inflict Bloodletting | Tithe of Blood: AoE life drain |
| Giantsblood | Strength I (Champion: permanent Strength II), knockback resistance | Sundering Blow: leap and slam; deals exponentially more damage the further you fall. Every block you fall counts, even a fall you were already in when you cast it: past 6 blocks, ×1.06 per block (16 blocks ×1.8, 26 blocks ×3.2), up to 30/36/40 damage by rank | Mailbreaker: next hit inflicts Rent Mail |
| Nightshroud | Night Vision, no pearl damage. *Drawbacks: Exposed after Knave's Step, weakened in sunlight* | Knave's Step: blink behind a foe | Abyss Maw: black hole |
| Winterbound | Slow on hit, Chill freeze every 4th hit, Frostbite on attackers, freeze immunity | Hoarfrost Pikes: line of ice pikes | Rime Shackles: freeze, then shatter |

The full design is in `docs/superpowers/specs/2026-12-06-warseals-design.md`.

## Install

Ready-built files are in [`dist/`](dist): `warseals-1.0.0.jar` and `Warseals-ResourcePack.zip` (SHA-1 `ed4d0d927a750d96733e466c0436ff083d798b1c`).

1. Put `warseals-1.0.0.jar` in your server's `plugins/` folder and start the server once.
2. That's it: by default the plugin serves its own resource pack on port 8163 (allow it through your firewall). To host the pack elsewhere instead, set `resource-pack.self-host: false` plus `url` and `sha1` in `plugins/Warseals/config.yml`, then run `/sealadmin reload`.

Without the pack, seals show up as amethyst shards and scrolls as paper. Everything still works.

## Run your own private server

[`server-kit/`](server-kit) is a ready-to-run, whitelisted Paper 1.21.11 server with Warseals preinstalled. Double-click `start.bat` (Windows) or `start.command` (Mac), or run `./start.sh` (Linux). Players on your home network join with the address the server window prints, and the plugin hands them the resource pack itself. Full steps are in [`server-kit/HOW-TO.md`](server-kit/HOW-TO.md).

With `resource-pack.self-host: true` (the default), the plugin serves its bundled pack on port 8163. That works for any server, not only LAN. Set it to `false` and fill in `url`/`sha1` to use your own hosting.

## Trims

Besides seals, the plugin adds **18 armor-trim powers**. Wear a full set of armor (all 4 pieces) carrying the same trim pattern, in any material, and you get that trim's passives and one ability. Press **Shift+Q** (drop while sneaking) to cast it; the item in your hand is not dropped. Shift+Q needs an item in your hand, because with an empty hand the game sends the server nothing. Players who want an empty-hand key can pick **Shift+Jump** or **Double Shift** in Keybinds.

`mode` at the top of `config.yml` picks what the server runs: `both` (default), `seals` or `trims`. Every number below, plus the cooldowns, is in the `trims:` section of `config.yml`, and each trim can be turned off on its own.

| Trim | Passives | Ability (cooldown) |
|---|---|---|
| Rib | Fire Resistance; Strength I + Speed I in the Nether | Ghast Bomb (45s): a fireball meteor dealing 4 hearts of armor-piercing damage to everyone in its blast |
| Vex | No fall damage; Hero of the Village VII | Wings (60s): your chestplate becomes an elytra (same protection) for 15s; punch the air to boost like a rocket, at the cost of hunger, then health |
| Wild | Absorption you gain is 1 level higher; Speed II | Vine (20s): a vine that damages the player it hits and pulls you to them, or to the block it hits |
| Bolt | Speed II; trident melee hits strike lightning | Conduct (30s): dash forward behind a lightning spear that deals 6 hearts to what it hits |
| Flow | No fall damage. Triple jump: tap jump in mid-air to launch up and forward, twice before landing; 25% chance a thrown wind charge is refunded | Heavenscent (40s): fly up and forward 25–45 blocks, landing safely |
| Dune | Crossbows fire TNT; Haste II | Reed Javelins (40s): draw 6 sugar cane javelins that fan out behind your shoulders for 30s; punch to throw one. A hit deals 2.5 hearts of armor-piercing damage and sends the target flying. Thrown javelins don't come back; a miss sticks in the ground |
| Shaper | Resistance I; Haste I | Earth Spikes (35s): the ground cracks under every enemy within 8 blocks, then 0.5s later stone spikes burst up, dealing 3.5 hearts and launching them into the air. Step off a crack in time to dodge |
| Host | Regeneration I; melee hits on players steal 2 hunger | Trap (60s): everyone within 8 blocks can't move or jump for 10s |
| Wayfinder | Speed I, Night Vision | Compass (30s): pick a player's head in a menu and track them for 60s |
| Tide | Throwing a trident riptides you, anywhere (sneak to throw normally); Dolphin's Grace | Whirlpool (45s): sucks in and damages nearby enemies, then flings them away |
| Ward | +2 hearts; Absorption I after eating | Guard (30s): knock every nearby enemy away and gain Haste II |
| Silence | Immune to negative effects; hidden from the tab list and from join, quit, kill and death messages | Sonic Screech (60s): 10s of true invisibility (armor and items hidden), Strength II, Speed II and Fire Resistance, plus a roar that damages everyone around |
| Eye | Ender pearls heal 2 hearts instead of teleporting (3s cooldown); invisibility without particles | Eye Beam (25s): teleport behind the target in your crosshair and hit it with a beam for 5 hearts |
| Sentry | Arrows deal +1 heart of armor-piercing damage and curve toward the nearest entity | Explosive Arrows (40s): every arrow you shoot in the next 5s explodes |
| Coast | Walk on water; Water Breathing | Wave (35s): a huge wave that hits harder the further it travels |
| Raiser | Jump Boost II, half knockback | Reverse Knockback (45s): for 20s your hits pull targets toward you instead of pushing them away |
| Snout | Strength I; faster axe attack cooldown | Chop Lop (20s): throw a golden axe that breaks the shield of anyone blocking it and hits harder the further it flies (4 damage plus 0.5 per block, up to 9 hearts). A golden axe floats at your side while it's ready |
| Spire | Chorus fruit eaten faster; invisibility, Night Vision and Fire Resistance | Spire Dash (20s): dash 6 blocks up and 9 blocks forward, landing safely |

Defaults worth knowing: Dune's TNT and Sentry's explosive arrows don't break blocks (`tnt-breaks-blocks` / `breaks-blocks`), and ability damage ignores the seal Valor scaling. **`/trim`** (or the **Your Trim** button in `/seal`) opens your trim page, and **`/sealadmin trim <player> <trim>`** dresses a player in a diamond set with that trim, enchanted with Protection IV, Unbreaking III and Mending (`none` takes it off).

## Keybinds

Every player can choose the key for each ability: open `/seal` → **Keybinds** (or `/seal keys`, `/trim keys`). Left-click an ability for the next key, right-click for the previous one. Two abilities can never share a key: taking a key that's in use swaps the two. The seal item's description always shows your current keys.

| Key | How |
|---|---|
| F | Press F (swap hands) |
| Shift+F | Sneak and press F |
| Shift+Q | Sneak and press Q. Needs an item in your hand; it isn't dropped |
| Double Shift | Tap sneak twice quickly |
| Shift+Jump | Sneak and jump. Works with an empty hand |

Defaults are F (seal), Shift+F (seal secondary) and Shift+Q (trim). Server owners set the defaults in the `keybinds:` section of `config.yml`, or lock everyone to them with `allow-custom: false`. Seal abilities only fire while the seal is in your offhand.

## GUIs

- **`/seal`**: your seal, both abilities with live cooldowns, passive, Valor, the rank path, Battle Mark status, a **Withdraw Valor** button, the **Seal Codex** (all six seals), a **Recipe** viewer, **Keybinds**, and **Your Trim**: your trim's ability with a live cooldown, its passives and the **Trim Codex** (all 18 trims). On a trims-only server `/seal` opens straight on the trim page.
- **`/sealadmin`**: every online player at a glance. Click one to:
  - assign any seal, or reroll at random
  - set their rank
  - adjust Valor (−1, +1, 0, max)
  - reset cooldowns
  - re-give a lost seal item
  - cleanse their Battle Mark and status effects
  - give them items
  - give them any trim (a full enchanted diamond set), remove it, or reset their trim cooldown. Clicking a trim also fills their inventory (not the hotbar) with the PvP loadout: enchanted trident, two diamond swords, a diamond spear, two maces, a netherite pickaxe, a diamond axe, a bow, a crossbow, arrows, golden and enchanted golden apples, cobwebs, steak, water buckets and Strength I, Swiftness I and Fire Resistance potions. Turn this off with `trims.admin-kit-loadout: false`
  - reset their keybinds

  The menu also has a **Reload config** button and a "give items to yourself" page.


## Gameplay perks

Every seal and trim also has one grinding or survival perk. A seal's perk works while it's in your offhand (and not Tarnished). A trim's perk works while you wear the full set. Turn any of them off under `perks:` in `config.yml`.

| Seal / trim | Perk |
| --- | --- |
| Pyrebrand | Raw iron, gold and copper you mine drop as ingots; animals drop cooked meat |
| Tempest | +50% experience |
| Bloodtithe | Every mob you kill heals you 1 heart |
| Giantsblood | 25% chance for double ore drops |
| Nightshroud | Hostile mobs ignore you while you sneak, until you hit them |
| Winterbound | Frost Walk: water freezes under your feet (sneak to swim) |
| Rib | Nether quartz and gold ore drop double half the time; ancient debris 15% |
| Vex | Mobs you kill have a 10% chance to drop an emerald |
| Wild | Fully grown crops replant themselves; 30% chance of double crops |
| Bolt | Copper ore drops double; creepers drop extra gunpowder |
| Flow | You get hungry half as fast |
| Dune | Sand, red sand, gravel and clay drop double |
| Shaper | Pickaxes and shovels wear out half as fast |
| Host | Mobs you kill have a 25% chance to drop their loot twice |
| Wayfinder | Luck II: better chest loot and fishing |
| Tide | Fish bite twice as fast |
| Ward | Armor wears out half as fast |
| Silence | You never set off sculk sensors or shriekers |
| Eye | Endermen never get angry at you, and drop an extra pearl |
| Sentry | Half your shots don't use up an arrow |
| Coast | No mining slowdown underwater |
| Raiser | Animals you breed have a 25% chance of twins |
| Snout | Chop a tree's bottom log with an axe to fell the whole tree (sneak to chop one log) |
| Spire | Shulkers drop an extra shell |

## Commands & permissions

| Command | Permission | |
|---|---|---|
| `/seal` | `warseals.use` (default: everyone) | Opens the menu |
| `/seal info` / `withdraw [n]` / `codex` / `recipes` / `trims` / `keys` | `warseals.use` | |
| `/sealadmin` | `warseals.admin` (default: op) | Opens the admin menu |
| `/sealadmin give <player> <seal> [tier]` | `warseals.admin` | Also works from console |
| `/sealadmin settier <player> <squire\|knight\|champion>` | `warseals.admin` | |
| `/sealadmin setvalor <player> <n>` | `warseals.admin` | |
| `/sealadmin reroll <player>` / `resetcd <player>` | `warseals.admin` | |
| `/sealadmin item <player> <item> [n]` | `warseals.admin` | Items: `accolade_scroll`, `champions_writ`, `conquerors_ember`, `valor_token`, `pilgrims_writ`, `writ_of_absolution` |
| `/trim` / `trim info` / `codex` / `keys` | `warseals.use` | Your trim page / in chat / all trims / keybinds |
| `/sealadmin trim <player> <trim\|none>` | `warseals.admin` | Gives a full enchanted diamond set with that trim |
| `/sealadmin reload` | `warseals.admin` | |
| — | `warseals.bypass.cooldown` (default: nobody) | Ignore cooldowns |

## Progression

- **Accolade Scroll** (crafted) raises Squire to Knight and unlocks the secondary ability.
- **Champion's Writ** raises Knight to Champion. You craft it around a **Conqueror's Ember**, which drops only when you kill a player who had 5+ Valor.
- A **Valor Token** comes from `/seal withdraw`, or is crafted from 4 diamonds around a gold block. It's tradeable. Right-click it for +1 Valor. It can't revive a Tarnished seal.
- A **Writ of Absolution** (crafted) restores a Tarnished seal to 1 Valor.
- A **Pilgrim's Writ** (crafted) rerolls your seal type and keeps your rank.

Every recipe is editable under `recipes:` in `config.yml`, and the `/seal` → Recipes page shows them.

## Balance & fairness rules (all configurable)

- Every damage, cooldown, radius and duration lives in `config.yml`. A value can be one number, or a `[Squire, Knight, Champion]` list.
- The HUD shows a 10-segment cooldown bar for each ability. A chime and a flash mark the moment one is ready again, and casting plays a flourish in the ability's colour. Turn these off under `visuals:` in `config.yml` (`cast-flourish`, `ready-ping`).
- Pyre Charge's any-direction dash is `seals.pyrebrand.primary.omnidirectional`. Sundering Blow's height scaling is `height-free`, `height-growth` and `max-damage` under `seals.giantsblood.primary`. Flow's fall immunity is `no-fall-damage` under its trim.
- Ability damage is capped at 12 HP per hit before armor. Armor-piercing damage is capped at 6 HP, and lethal armor-piercing damage still lets a totem pop.
- **Battle Mark** (15 s after a PvP hit): logging out while marked kills you, and your last attacker gets the credit.
- Killing the same player again within 30 minutes gives no Valor and no Ember. Kills between two players on the same IP give nothing.
- Abilities can't harm anyone inside world-spawn protection (50 blocks), or anywhere a protection plugin (WorldGuard, claims and so on) blocks PvP. The check asks those plugins directly, so no hook is needed.
- Seals are soulbound. They can't be dropped, stored, framed, bundled or crafted with. A lost seal is re-created automatically.
- Nightshroud pays for its mobility. After a Knave's Step you glow and take +15% damage for 3 s (**Exposed**). Under the open daytime sky you lose pearl immunity and the Champion crit (**Sunlit**).
- Siegefire and Abyss Maw land on the foe under your crosshair, or on the block you're looking at if there's no foe. Siegefire's stone follows that foe as it falls and locks in place 0.5 s before landing (`lock-seconds`), so a foe can still dodge it by leaving the ring in that last half second, or with an ender pearl. If Siegefire hurts no one, it tells the caster why (nobody in range, creative mode, PvP off, spawn or plugin protection).
- Terrain "destruction" never changes the world, but it does hurt: flying debris, standing ice pikes, the Abyss Maw vortex and Tourney Ring's edge bolts all damage foes they touch (capped, and credited to the caster).

## Build from source

Requires Java 21.

```bash
gradle build
```

This produces `build/libs/warseals-1.0.0.jar` and `build/resourcepack/Warseals-ResourcePack.zip`, and prints the pack's SHA-1. To regenerate textures after editing `tools/gen_textures.py` (needs Pillow):

```bash
python3 tools/gen_textures.py
```
