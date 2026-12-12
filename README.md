# Warseals

A Paper **1.21.11** plugin of medieval PvP ability seals. Every player is bound to one **Warseal**. Hold it in your offhand to gain its passive. Press **F** for its primary ability and **Shift+F** for its secondary. Seals rank up from **Squire** to **Knight** to **Champion**. **Valor** (0–10) is lost on death and won by slaying foes. At 0 your seal is **Tarnished** and stops working.

Server-side only. Players need only the resource pack, which the server can push to them on join.

| Seal | Passive | [F] Primary | [Shift+F] Secondary (Knight+) |
|---|---|---|---|
| Pyrebrand | Fire Resistance, ignite on hit | Pyre Charge: dash with a fire trail | Siegefire: a stone that follows its target, then an area strike shields can't block and burning ground |
| Tempest | Speed I, sparks on hit | Herald's Arc: chain lightning | Tourney Ring: lightning cage |
| Bloodtithe | Lifesteal | Barbed Edge: next hits inflict Bloodletting | Tithe of Blood: AoE life drain |
| Giantsblood | Strength I, knockback resistance | Sundering Blow: leap and slam | Mailbreaker: next hit inflicts Rent Mail |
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

## GUIs

- **`/seal`**: your seal, both abilities with live cooldowns, passive, Valor, the rank path, Battle Mark status, a **Withdraw Valor** button, the **Seal Codex** (all six seals) and a **Recipe** viewer.
- **`/sealadmin`**: every online player at a glance. Click one to:
  - assign any seal, or reroll at random
  - set their rank
  - adjust Valor (−1, +1, 0, max)
  - reset cooldowns
  - re-give a lost seal item
  - cleanse their Battle Mark and status effects
  - give them items

  The menu also has a **Reload config** button and a "give items to yourself" page.

## Commands & permissions

| Command | Permission | |
|---|---|---|
| `/seal` | `warseals.use` (default: everyone) | Opens the menu |
| `/seal info` / `withdraw [n]` / `codex` / `recipes` | `warseals.use` | |
| `/sealadmin` | `warseals.admin` (default: op) | Opens the admin menu |
| `/sealadmin give <player> <seal> [tier]` | `warseals.admin` | Also works from console |
| `/sealadmin settier <player> <squire\|knight\|champion>` | `warseals.admin` | |
| `/sealadmin setvalor <player> <n>` | `warseals.admin` | |
| `/sealadmin reroll <player>` / `resetcd <player>` | `warseals.admin` | |
| `/sealadmin item <player> <item> [n]` | `warseals.admin` | Items: `accolade_scroll`, `champions_writ`, `conquerors_ember`, `valor_token`, `pilgrims_writ`, `writ_of_absolution` |
| `/sealadmin reload` | `warseals.admin` | |
| — | `warseals.bypass.cooldown` (default: nobody) | Ignore cooldowns |

## Progression

- **Accolade Scroll** (crafted) raises Squire to Knight and unlocks the secondary ability.
- **Champion's Writ** raises Knight to Champion. You craft it around a **Conqueror's Ember**, which drops only when you kill a player who had 5+ Valor.
- A **Valor Token** comes from `/seal withdraw` and is tradeable. Right-click it for +1 Valor. It can't revive a Tarnished seal.
- A **Writ of Absolution** (crafted) restores a Tarnished seal to 1 Valor.
- A **Pilgrim's Writ** (crafted) rerolls your seal type and keeps your rank.

Every recipe is editable under `recipes:` in `config.yml`, and the `/seal` → Recipes page shows them.

## Balance & fairness rules (all configurable)

- Every damage, cooldown, radius and duration lives in `config.yml`. A value can be one number, or a `[Squire, Knight, Champion]` list.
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
