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

Ready-built files are in [`dist/`](dist): `warseals-1.1.5.jar` and `Warseals-ResourcePack.zip` (SHA-1 `3cafa5f321fe45610255c87c17d07f4a40f504b6`).

1. Put `warseals-1.1.5.jar` in your server's `plugins/` folder and start the server once.
2. That's it: by default the plugin serves its own resource pack on port 8163 (allow it through your firewall). To host the pack elsewhere instead, set `resource-pack.self-host: false` plus `url` and `sha1` in `plugins/Warseals/config.yml`, then run `/sealadmin reload`.

Without the pack, seals show up as amethyst shards and scrolls as paper. Everything still works.

## Run your own private server

[`server-kit/`](server-kit) is a ready-to-run, whitelisted Paper 1.21.11 server with Warseals preinstalled. Double-click `start.bat` (Windows) or `start.command` (Mac), or run `./start.sh` (Linux). Players on your home network join with the address the server window prints, and the plugin hands them the resource pack itself. Full steps are in [`server-kit/HOW-TO.md`](server-kit/HOW-TO.md).

With `resource-pack.self-host: true` (the default), the plugin serves its bundled pack on port 8163. That works for any server, not only LAN. Set it to `false` and fill in `url`/`sha1` to use your own hosting.

## Trims

Besides seals, the plugin adds **18 armor-trim powers**. Wear a full set of armor (all 4 pieces) carrying the same trim pattern, in any material, and you get that trim's passives and one ability. Press **Shift+Q** (drop while sneaking) to cast it; the item in your hand is not dropped. Shift+Q needs an item in your hand, because with an empty hand the game sends the server nothing. Players who want an empty-hand key can pick **Shift+Jump** or **Double Shift** in Keybinds.

One armor trim smithing template applies **4 trims** before it's used up, enough for a full set. Its lore shows the uses left (`Uses left: 3/4`), and an untouched template has no tag, so templates from loot still stack. Change the number with `trims.template-uses` in `config.yml` (`1` is vanilla).

`mode` at the top of `config.yml` picks what the server runs: `both` (default), `seals` or `trims`. Every number below, plus the cooldowns, is in the `trims:` section of `config.yml`, and each trim can be turned off on its own.

| Trim | Passives | Ability (cooldown) |
|---|---|---|
| Rib | Fire Resistance; Strength I + Speed I in the Nether | Ghast Bomb (45s): a fireball meteor dealing 4 hearts of armor-piercing damage to everyone in its blast |
| Vex | No fall damage; Hero of the Village VII | Vex Swarm (45s): a line of evoker fangs rips toward your target (2 hearts each) and 3 vexes join you for 10s, hunting whoever you aim at |
| Wild | Absorption you gain is 1 level higher; Speed II | Tiger Bite (20s): pounce at the player in your crosshair and bite for 3.5 hearts, making them bleed and slowing them |
| Bolt | Speed II; trident melee hits strike lightning | Conduct (30s): a crackling lightning spear made of particles jolts forward and you dash 22 blocks behind it; it deals 8 hearts and calls lightning down on what it hits |
| Flow | No fall damage. Triple jump: tap jump in mid-air to launch up and forward, twice before landing; 25% chance a thrown wind charge is refunded | Heavenscent (40s): fly up and forward 25–45 blocks, landing safely |
| Dune | Crossbows fire TNT; Haste II | Reed Javelins (40s): draw 6 sugar cane javelins that fan out behind your shoulders for 30s; punch to throw one. A hit deals 2.5 hearts of armor-piercing damage and sends the target flying. Thrown javelins don't come back; a miss sticks in the ground |
| Shaper | Resistance I; Haste I | Earth Spikes (15s): the ground cracks under every enemy within 8 blocks, then 0.5s later stone spikes burst up, dealing 2 hearts and launching them into the air. Step off a crack in time to dodge |
| Host | Regeneration II | Trap (60s): everyone within 8 blocks can't move or jump for 10s |
| Wayfinder | Speed I, Night Vision | The Hunt (60s): put an item another player made or owned into the menu and a particle trail only you can see leads you to them for 120s. They're told they're being hunted, and within 100 blocks both of you get an ominous warning |
| Tide | Throwing a trident riptides you, anywhere (sneak to throw normally); Dolphin's Grace | Whirlpool (45s): sucks in and damages nearby enemies, then flings them away |
| Ward | +2 hearts; Absorption I after eating; Haste II | Guard (30s): blast every enemy within 10 blocks far away and gain Haste IV |
| Silence | Immune to negative effects; hidden from the tab list and from join, quit, kill and death messages | Warden Mode (240s): for 2 minutes you have Strength II, Speed II and Fire Resistance, and your seal keys and trim key become warden moves instead: Sonic Screech (trim key, 8s: a sonic boom at your target, 5 hearts), Seismic Slam (seal primary, 12s: a shockwave around you, 3 hearts and a launch) and Shriek (seal secondary, 20s: Darkness, Glowing and Slowness on everyone nearby). Seal abilities can't be used during the mode |
| Eye | Invisibility without particles; ender pearls heal 2 hearts instead of teleporting, on the same cooldown as throwing a pearl | Void Gaze (25s): lock a beam on the player in your crosshair for 3s, burning 1 heart every half second while you keep them in sight, then rip them through the void to just in front of you (2 more hearts and Blindness) |
| Sentry | Arrows deal +1 heart of armor-piercing damage and curve toward the nearest entity | Sniper Shot (30s): scope in for 1.5s (you slow down and a red laser shows your aim), then fire a hitscan shot up to 150 blocks: 6 hearts, ×1.5 on a headshot |
| Coast | Walk on water; Water Breathing | Wave (35s): a huge wave that hits harder the further it travels |
| Raiser | Jump Boost II, half knockback; +25% melee damage to targets that are in the air | Uprising (35s): rip every enemy within 7 blocks 8 blocks into the air, hold them there for 1.5s, then slam them into the ground for 4 hearts |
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

  The menu also has a **Reload config** button, a "give items to yourself" page, an **Item IDs** cheat sheet and the **Recipe editor**.
- **Recipe editor** (`/sealadmin` → **Recipe editor**, or `/sealadmin recipes`): every crafting table recipe and every 4x4 Altar recipe. Right-click one to switch it on or off; left-click to edit it. In the editor, click a grid slot while holding any item to put a copy of it there (you keep the item), drag across slots to fill several, shift-click an item in your inventory to drop it in the next free slot, and click with an empty hand to clear a slot. Set how many one craft makes, switch the recipe on or off, load Warseals' default, then **Save**: it's written to `config.yml` and live at once. Items that have no recipe yet (like the Conqueror's Ember) can be given one here.

## Item IDs and /give

Every Warseals item has its own ID, shown at the bottom of its tooltip (`Minecraft:Netherite_Sword [warseals:gravebreaker]`). Use it with `/give` just like a vanilla item:

```
/give @s warseals:gravebreaker
/give Steve warseals:pyrebrand_champion
/give @a warseals:valor_token 16
```

Type `/give @s warseals:` and press Tab for the full list:

| Items | IDs |
|---|---|
| The Gravebreaker | `warseals:gravebreaker` |
| Custom items | `warseals:accolade_scroll`, `champions_writ`, `conquerors_ember`, `valor_token`, `pilgrims_writ`, `writ_of_absolution`, `warheart`, `altar` |
| Seals (one per rank, plus tarnished) | `warseals:<seal>_<squire\|knight\|champion\|tarnished>`, e.g. `warseals:tempest_knight`. The seal is bound to the player who receives it. |
| Mythical Weapons | `warseals:emberfall`, `skyrend`, `tithereaper`, `worldbreaker`, `duskfang`, `hoarfang` (admin spares: they don't use up the one-per-world claim) |

How it works: Minecraft can't be taught brand-new item IDs by a plugin, so Warseals puts its own `/give` in front of the vanilla one. A `warseals:` item is made by Warseals; every other `/give` (`/give @s diamond 64`, items with components...) is passed to Minecraft's `/give` unchanged, and `minecraft:give` always reaches vanilla directly. Turn this off with `give-command: false`. Because these items aren't real new item types, `warseals:` IDs work in `/give` (and `/sealadmin item`) but not in other vanilla commands like `/clear` or `/execute if items`. For those, every item also stores its ID in its item data as `warseals:id`: `/clear @s *[custom_data~{PublicBukkitValues:{"warseals:id":"gravebreaker"}}]`.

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
| Vex | Every kill gives you emeralds (a player: 6 emeralds and 2 emerald blocks; a mob: 1–3 emeralds and a 10% chance of a block). Elytra boost: while gliding in combat, punch to boost like a rocket |
| Wild | Grapple: hold a vine (or twisting/weeping vines, glow berries) and punch to fire a 45-block grapple that pulls you to the block or player it hits (10s cooldown) |
| Bolt | Tridents swing as fast as swords; Impaling works like Sharpness on every target; your own lightning (and its fire) never hurts you |
| Flow | You get hungry half as fast |
| Dune | Sand, red sand, gravel and clay drop double |
| Shaper | **Exchange** (`/exchange`, or the button on your trim page): put in any items and trade their value for an item of equal worth |
| Host | Every pickaxe you mine with counts as Fortune III; every kill gives you cobwebs (3 for a player, 1 for a mob) |
| Wayfinder | Luck II: better chest loot and fishing |
| Tide | Fish bite twice as fast |
| Ward | Armor wears out half as fast |
| Silence | You never set off sculk sensors or shriekers |
| Eye | Every kill gives you ender pearls and gold (a player: 4 pearls and 8 gold ingots; a mob: 1 pearl and 1–3 gold) |
| Sentry | Bows and crossbows need no arrows and always hit like Power V, but each shot puts your bow on a short cooldown so you can't spam it |
| Coast | No mining slowdown underwater |
| Raiser | Animals you breed have a 25% chance of twins |
| Snout | Chop a tree's bottom log with an axe to fell the whole tree (sneak to chop one log) |
| Spire | Shulkers drop an extra shell |

## Mythical Weapons

Six legendary weapons, one per seal. Each is **one of a kind**: once someone forges it, nobody else on the server can (set `mythical-weapons-unique-per-world: false` to allow one per player instead).

**How to get one**
1. Become a **Champion** of the matching seal (and not Tarnished).
2. Craft a **Warheart** in a crafting table: gold blocks, a nether star, echo shards, a Conqueror's Ember and a Heart of the Sea (`GSG / ECE / GHG`).
3. Craft an **Altar** (crying obsidian, a diamond block, obsidian and a lodestone: `CDC / OLO / OOO`) and place it. It stands as a carved stone pedestal, drawn over a lodestone block, with a glow of enchanting motes above it.
4. Right-click the Altar for its **4x4 grid**. Lay out the weapon's recipe around the Warheart and take it from the result slot. The whole server sees who claimed it.

The Altar also crafts every normal 3x3 recipe. `/seal` → Recipes shows the Warheart, the Altar and all six 4x4 layouts, with who has claimed each weapon.

| Weapon | Seal | Type | Passive | Active (right-click) | Cooldown |
|---|---|---|---|---|---|
| **Emberfall** | Pyrebrand | Sword | Sets targets on fire; +15% damage to burning targets | **Pyre Wave**: an 8-block cone of fire, 3 hearts, leaves burning ground | 20s |
| **Skyrend** | Tempest | Trident (Loyalty III, Channeling) | Thrown hits deal 6 hearts and call down lightning (looks only, no fires) | **Stormcall** (sneak + right-click): lightning chains through up to 5 enemies, 2.5 hearts each | 22s |
| **Tithereaper** | Bloodtithe | Scythe | 15% lifesteal; hits cause Bloodletting | **Reaping**: a 5-block sweep, 2.5 hearts each, heals you for half | 22s |
| **Worldbreaker** | Giantsblood | Mace | Knockback immunity; hits tear armor (Rent Mail) | **Earthsplitter**: a 12-block fissure that launches enemies for 3 hearts | 25s |
| **Duskfang** | Nightshroud | Fang sword | +40% damage from behind | **Shadowstep**: teleport behind a target within 20 blocks, vanish 3s, next hit crits | 18s |
| **Hoarfang** | Winterbound | Axe | Every 3rd hit freezes; attackers get frostbite | **Absolute Zero**: a 6-block blizzard for 5s, then shatters frozen foes | 30s |

**Rules**
- Weapons are unbreakable, ignore fire, lava, cactus and explosions, never despawn, and come back from the void (to the thrower's spawn if they're online, otherwise to the surface).
- They **drop on death** like any item and work fully for whoever holds them. The lore always shows who first claimed it and when.
- `/mythical reset` destroys the old copy the moment anyone sees it, so there's never more than one live copy.
- Turning `enable-mythical-weapons` off keeps the weapons' stats but turns off their abilities, and the Altar won't make new ones.

**Config:** the two toggles are at the very top of `config.yml`. Damage, cooldowns, ranges and durations per weapon are under `mythics.weapons.<weapon>`, with global `ability-damage-multiplier` and `cooldown-multiplier`. The 4x4 recipes are under `altar-recipes:`. Claims are saved in `plugins/Warseals/mythics.yml`. All the text is in `plugins/Warseals/lang/en_us.yml`.

## Commands & permissions

| Command | Permission | |
|---|---|---|
| `/seal` | `warseals.use` (default: everyone) | Opens the menu |
| `/seal info` / `withdraw [n]` / `codex` / `recipes` / `trims` / `keys` | `warseals.use` | |
| `/sealed start` | `warseals.admin` | Hands out the seals: everyone online gets a fresh random seal (Squire, starting Valor), and every player joining for the first time after that gets one too. Until you run it, nobody new gets a seal. |
| `/sealed stop` / `status` | `warseals.admin` | `stop` pauses handing seals to new players (existing seals stay); `status` shows whether seals have started |
| `/sealadmin` | `warseals.admin` (default: op) | Opens the admin menu |
| `/sealadmin give <player> <seal> [tier]` | `warseals.admin` | Also works from console |
| `/sealadmin settier <player> <squire\|knight\|champion>` | `warseals.admin` | |
| `/sealadmin setvalor <player> <n>` | `warseals.admin` | |
| `/sealadmin reroll <player>` / `resetcd <player>` | `warseals.admin` | |
| `/sealadmin item <player> <item> [n]` | `warseals.admin` | Any Warseals item ID (see Item IDs), e.g. `gravebreaker`, `valor_token`, `pyrebrand_knight` |
| `/trim` / `trim info` / `codex` / `keys` | `warseals.use` | Your trim page / in chat / all trims / keybinds |
| `/exchange` (or `/trim exchange`) | `warseals.use` | Shaper's Exchange menu |
| `/sealadmin trim <player> <trim\|none>` | `warseals.admin` | Gives a full enchanted diamond set with that trim |
| `/sealadmin recipes` | `warseals.admin` | Opens the recipe editor |
| `/give <player> warseals:<item> [n]` | op (`minecraft.command.give`) or `warseals.admin` | Gives a Warseals item by ID; other items go to vanilla `/give` |
| `/sealadmin reload` | `warseals.admin` | |
| `/mythical list` | `warseals.admin` | Who has claimed each Mythical Weapon, and when |
| `/mythical reset <weapon\|all>` | `warseals.admin` | Frees a weapon to be forged again; the old copy shatters |
| `/mythical give <player> <weapon>` | `warseals.admin` | Records a claim for that player and gives the weapon |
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
- **Every seal and trim ability ignores armor, Protection and shields** (`combat.abilities-pierce-armor`). Seal ability damage is capped at 12 HP per hit; lethal damage still lets a totem pop.
- **Combat timer** (15 s after a PvP hit): the action bar shows `⚔ Combat Ns` and chat tells you when you enter and leave combat. **Combat logging**: logging out while in combat kills you, your last attacker gets the credit and the server is told. Toggles: `combat.combat-timer-hud`, `combat-messages`, `combat-log-kills`.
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

This produces `build/libs/warseals-1.1.5.jar` and `build/resourcepack/Warseals-ResourcePack.zip`, and prints the pack's SHA-1. To regenerate textures after editing `tools/gen_textures.py` (needs Pillow):

```bash
python3 tools/gen_textures.py
```
