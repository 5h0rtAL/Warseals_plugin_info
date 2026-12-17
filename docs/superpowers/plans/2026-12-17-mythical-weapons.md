# Mythical Weapons Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Six one-of-a-kind seal weapons, crafted by a Champion at a 4x4 Altar, recorded per server, protected from loss and admin-resettable.

**Architecture:** A new `dev.warseals.mythic` package.
- Pure-Java cores (pattern matching, the claim book, config header insertion) are unit-tested with JUnit.
- Bukkit-facing classes (Altar blocks, Altar menu, weapon items, protection, powers) are tested with the mineflayer bots against the test server.
- Text comes from a new `lang/en_us.yml`.

**Tech Stack:** Java 21, Paper API 1.21.11, JUnit 5, mineflayer bots (`scratchpad/bot`), Pillow (`tools/gen_textures.py`).

**Spec:** `docs/superpowers/specs/2026-12-17-mythical-weapons-design.md`

## Global Constraints
- Top of `config.yml`: `enable-mythical-weapons: true`, then `mythical-weapons-unique-per-world: true`, each with a comment.
- Champion check: the player has a seal, `store.type(p) == weapon.seal()`, `store.tier(p) == Tier.CHAMPION`, and `!store.tarnished(p)`.
- Weapons drop on death and work for any holder. Toggle off = base stats stay, abilities are inert, the Altar refuses mythics.
- All new player-facing text goes through `Lang` (`lang/en_us.yml`); MiniMessage placeholders are `<player>`, `<weapon>`, `<seal>`, `<time>`.
- Pure classes must not touch Bukkit types: `paper-api` is compileOnly and absent from the test classpath.
- Ability damage goes through `CombatService` (`damageExact`, `canHarm`, `enemiesNear`).
- Don't change existing config keys, seals, ranks or trims.

## Review Focus
- **Closing the Altar with items in the grid, or a full inventory:** every item comes back or drops; nothing is duplicated or deleted. → Task 3 bot test "close returns grid".
- **Two players claiming the same weapon at once at two Altars:** only the first succeeds. The second sees "already claimed" and keeps their items. → Task 3 bot test "second claim refused, items kept".
- **A shift-click from the inventory when the grid is full**, or with an item that can't stack: nothing goes to the output slot or to filler slots. → Task 3 bot test "shift-click never lands in output".
- **Reset while the old weapon is in someone's inventory:** the old copy shatters when seen, so there's never more than one live copy. → Task 4 bot test "reset shatters old copy".
- **A lava bucket or powder snow bucket in a recipe:** the empty bucket stays behind in its slot. → Task 3 bot test "bucket remainder".

---

### Task 1: Pure cores — pattern matcher, claim book, config header

**Files:**
- Create: `src/main/java/dev/warseals/mythic/AltarPattern.java`, `mythic/ClaimBook.java`, `mythic/ConfigHeader.java`
- Test: `src/test/java/dev/warseals/mythic/MythicCoreTest.java`

**Interfaces (produces):**
- `AltarPattern.match(List<String> shape, Map<Character,String> key, String[] grid) -> Optional<AltarPattern.Placement>`
  - `grid` has length 16, row-major 4x4, with `null` for empty slots. Ingredient ids look like `"minecraft:fire_charge"` or `"warseals:warheart"`.
  - `Placement(int row, int col, boolean mirrored, int[] usedSlots)`.
  - The shape is trimmed to its bounding box (spaces and `.` are empty). It matches at any offset, plain or mirrored. Every grid cell outside the placed shape must be empty.
- `AltarPattern.fitsIn3x3(String[] grid) -> OptionalInt`: the top-left slot of a 3x3 window that holds every non-empty cell, or empty.
- `ClaimBook`:
  - `record Claim(String weapon, UUID player, String name, long time, UUID instance)`
  - `Optional<Claim> claim(String weapon)`
  - `Optional<Claim> claimBy(UUID player, String weapon)`
  - `boolean canClaim(String weapon, UUID player, boolean unique)`
  - `Claim record(String weapon, UUID player, String name, long time, boolean unique)`: the instance is a random UUID; per-player when `!unique`.
  - `boolean isLive(String weapon, UUID instance)`: true if any claim (world or per-player) has that instance.
  - `int reset(String weapon)` and `int resetAll()`: these clear both maps and return how many claims were cleared.
  - `Map<String,Object> save()` and `static ClaimBook load(Map<String,?>)`: plain nested maps for YAML.
- `ConfigHeader.ensureTopToggles(String yaml) -> String`: if the text lacks `enable-mythical-weapons:`, insert the commented two-key block after the leading comment header (the first blank line after the `# ===` block). Otherwise return it unchanged.

- [ ] **Step 1: Write the failing tests** in `MythicCoreTest`:
  - `matchesExactAndMirrored`: the Emberfall pattern `.F.B/FMH./.NMF/L.F.` matches its grid, and also its mirrored grid (`mirrored == true`).
  - `rejectsExtraItem`: the same grid plus a stray `minecraft:dirt` in an empty cell → empty.
  - `smallPatternMatchesAnyOffset`: the Worldbreaker pattern, trimmed to 4 columns wide and 4 rows, placed in the grid as written → match with `row == 0`.
  - `fitsIn3x3`: a plank in slot 15 alone → present. Planks in slots 0 and 15 → empty.
  - `claimUniqueBlocksOthers`: after `record("emberfall", A, "Al", 1, true)`, `canClaim("emberfall", B, true)` is false.
  - `claimPerPlayerAllowsOthersOnce`: with `unique=false`, A claims, then `canClaim(A)` is false and `canClaim(B)` is true.
  - `resetFreesAndKillsInstance`: after `reset("emberfall")`, `isLive(oldInstance)` is false and `canClaim` is true.
  - `saveLoadRoundTrip`: `load(save())` gives equal claims.
  - `headerInsertedOnceAtTop`: inserting into `"# ===\n# x\n# ===\n\nresource-pack:\n"` puts `enable-mythical-weapons: true` before `resource-pack:`; a second call doesn't change the text.

- [ ] **Step 2: Run** `gradle test -q --offline` → FAIL (classes missing).
- [ ] **Step 3: Implement** the three classes.
- [ ] **Step 4: Run** `gradle test -q --offline` → PASS.
- [ ] **Step 5: Commit** "Mythic cores: Altar pattern matcher, claim book, config header".

### Task 2: Config, lang, weapon and special items

**Files:**
- Create:
  - `mythic/MythicWeapon.java`
  - `mythic/MythicItems.java`
  - `lang/Lang.java`
  - `src/main/resources/lang/en_us.yml`
- Modify:
  - `item/SpecialItem.java` (add `WARHEART`, and `ALTAR` with base `LODESTONE`; the constructor takes a base `Material`, defaulting to PAPER)
  - `item/Keys.java` (`MYTHIC`, `MYTHIC_INSTANCE`, `MYTHIC_CLAIMER`, `MYTHIC_TIME`, `ALTARS`, `ALTAR_DISPLAY`)
  - `config/SealsConfig.java` (`mythicsEnabled()`, `mythicsUnique()`, `mythicNum(String weapon, String key, double def)`, `altarGuiTexture()`, `altarRecipes()`)
  - `config.yml` (the two top keys, `mythics:` with per-weapon numbers, `altar-recipes:`, `recipes.warheart`, `recipes.altar`)
  - `Warseals.java` (run `ConfigHeader` on `config.yml` text before `saveDefaultConfig` loads; `Lang.init(this)`)

**Interfaces (produces):**
- `enum MythicWeapon { EMBERFALL, SKYREND, TITHEREAPER, WORLDBREAKER, DUSKFANG, HOARFANG }`:
  - `id()`, `seal()`, `base()` (Material), `static Optional<MythicWeapon> parse(String)`, `static Optional<MythicWeapon> of(SealType)`
  - Bases: netherite sword, trident, netherite hoe, mace, netherite sword, netherite axe.
- `MythicItems`:
  - `create(MythicWeapon w, ClaimBook.Claim c) -> ItemStack`
  - `Optional<MythicWeapon> weapon(ItemStack)`
  - `Optional<UUID> instance(ItemStack)`
  - `refreshLore(ItemStack, boolean enabled)`
- Each weapon item gets:
  - display name and lore from `Lang` (`mythic.<id>.name`, `.title`, `.lore`, `mythic.claimed-by`, `mythic.dormant`)
  - attributes from `mythics.weapons.<id>.damage` and `.speed`: ATTACK_DAMAGE `damage-1`, ATTACK_SPEED `speed-4`, main hand, with vanilla modifiers replaced
  - unbreakable, glint, rarity EPIC
  - damage-resistant `is_fire`
  - `use_cooldown` group `warseals:<id>`
  - item model `warseals:<id>`
  - Skyrend: Loyalty III and Channeling
- `Lang.get(String key, TagResolver...) -> Component`, `Lang.raw(String key) -> String`. It loads `plugins/Warseals/lang/en_us.yml`, with the jar copy as defaults.

- [ ] **Step 1: Write the bot test** `bot/mythic.js` section `items`:
  - `sealadmin item Alice warheart` and `... altar` give a paper item named "Warheart" and a lodestone named "Altar".
  - `/mythical give Alice emberfall` (stubbed in Task 4; for now, `MythicItems` behind `sealadmin item`) → a netherite sword with lore containing "Alice".
- [ ] **Step 2: Run** `bash ../cycle.sh` with the old jar, then `node mythic.js ... items` → FAIL.
- [ ] **Step 3: Implement** the files above. In `config.yml`, put the two keys right after the header comment, with the spec's comment text.
- [ ] **Step 4: Build, cycle the server, run** `node mythic.js ... items` → PASS. Also check that a config without the keys gets them inserted at the top (`head -12 plugins/Warseals/config.yml`).
- [ ] **Step 5: Commit** "Mythic items, Warheart, Altar item, lang file, config toggles".

### Task 3: The Altar — blocks, menu, crafting

**Files:**
- Create:
  - `mythic/AltarBlocks.java` (listener: place, break, explode, piston, interact, chunk load)
  - `mythic/AltarMenu.java` (extends `DepositMenu`)
  - `mythic/AltarRecipes.java` (loads `altar-recipes:` into `List<AltarRecipe(MythicWeapon weapon, List<String> shape, Map<Character,String> key)>`)
  - `mythic/MythicService.java` (holds `ClaimBook`, `AltarRecipes`, `checkCraft`, `claim`, `broadcast`, `craftEffect`)
- Modify:
  - `gui/Menu.java` (constructor `Menu(int rows, Component title)`)
  - `gui/GuiListener.java` (if the holder is an `AltarMenu`, call `am.click(e)` / `am.drag(e)` / `am.close(p)` and return)
  - `Warseals.java` (register; `mythics()` getter)

**Interfaces:**
- Slots: `AltarMenu.GRID = {10,11,12,13,19,20,21,22,28,29,30,31,37,38,39,40}`, `OUTPUT = 25`.
- `MythicService.checkCraft(Player p, MythicWeapon w) -> Optional<Component>`: empty when allowed, otherwise the reason. Reasons, in order:
  1. mythics disabled
  2. needs Champion of the seal
  3. tarnished
  4. claimed by another player
  5. already claimed by you (per-player mode)
- `MythicService.claim(Player p, MythicWeapon w) -> ItemStack`: records, saves, broadcasts `mythic.broadcast` with `UI_TOAST_CHALLENGE_COMPLETE` to everyone, and returns the item.
- `MythicService.craftEffect(Location altar, MythicWeapon w)`: a seal-themed particle and sound burst.
- Ingredient ids from an ItemStack: `warseals:<special>` when `SpecialItem.of` is present, otherwise `minecraft:<material key>`. Seals and mythic weapons are never valid ingredients.

- [ ] **Step 1: Write the bot tests** (`mythic.js` section `altar`):
  - Placing the Altar spawns an `item_display` tagged `warseals_altar` above it. Right-click opens a 54-slot window.
  - "vanilla 3x3": 1 oak log in slot 40 → output is 4 oak planks. Taking it empties slot 40.
  - "not champion": set the Alice seal to pyrebrand at Knight, lay out the Emberfall pattern → output is a barrier whose name contains "Champion". The action bar says the same. No items are consumed.
  - "champion crafts": set Champion → output is a netherite sword named Emberfall. After the take:
    - the grid is empty except a bucket in the lava-bucket slot ("bucket remainder")
    - chat has "Alice has claimed the Emberfall"
    - `mythics.yml` has `emberfall`
  - "second claim refused, items kept": Bob, a Pyrebrand Champion, lays out the pattern → a barrier with "already been claimed by Alice". After closing, Bob's inventory has all the ingredients back.
  - "close returns grid": 5 dirt in the grid, close → Alice has 5 dirt.
  - "shift-click never lands in output": fill all 16 grid slots, shift-click a stack from the inventory → slot 25 is unchanged and no filler slot changed.
  - Breaking the Altar in survival drops an Altar item and removes the display. TNT next to it leaves it standing.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement.**
  - The menu updates the output one tick after every change.
  - Taking the output:
    - re-runs the match and `checkCraft`
    - consumes 1 from each used slot; a remainder from `Material.getCraftingRemainingItem()` replaces a stack of 1, or goes to `giveOrDrop`
    - puts the result on the empty cursor (or in the inventory for a shift-click; a full inventory refuses)
  - Vanilla crafts use `Bukkit.craftItemResult(matrix9, world, player)` on the 3x3 window; the remaining matrix and overflow are written back.
- [ ] **Step 4: Build, cycle, run** `node mythic.js ... altar` → PASS.
- [ ] **Step 5: Commit** "Altar block and 4x4 crafting menu".

### Task 4: Claims file, /mythical, shattering, protection

**Files:**
- Create: `mythic/ClaimStore.java` (`mythics.yml` load and save around `ClaimBook`), `mythic/MythicGuard.java` (listener and 5-tick task), `command/MythicCommand.java`
- Modify: `plugin.yml` (`mythical` command, permission `warseals.admin`), `Warseals.java` (bind; save on disable)

**Interfaces:**
- `MythicGuard.verify(Player p)`: removes items whose `instance` is not live, and sends `mythic.shattered`. It runs on join, held-item change, pickup, inventory open, and every 20 ticks for online players.
- Item entities: invulnerable, unlimited lifetime, and tracked from `ItemSpawnEvent`, `EntitiesLoadEvent` and `PlayerDropItemEvent`. A tracked item below `world.getMinHeight() - 5` moves to the thrower's respawn location (if the thrower is online), else the highest block at its x/z (+1), else the world spawn.
- `/mythical list | reset <weapon|all> | give <player> <weapon>`, with tab completion.

- [ ] **Step 1: Write the bot tests** (`mythic.js` section `guard`):
  - `/mythical list` shows "Emberfall — Alice".
  - Restart the server → `/mythical list` still shows the claim.
  - "reset shatters old copy": `/mythical reset emberfall` → within 2s, Alice's Emberfall is gone and chat says "shattered".
  - The item dropped into lava still exists after 5s (`execute if entity @e[type=item,nbt={Item:{id:"minecraft:netherite_sword"}}]`). Same next to a cactus, and after `summon tnt` beside it.
  - Teleport the dropped item to y = -100 → after 1s its y ≥ -64.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Build, cycle, run** → PASS.
- [ ] **Step 5: Commit** "Mythic claims file, /mythical, shattering and loss protection".

### Task 5: Weapon powers

**Files:**
- Create: `mythic/MythicPowers.java` (listener: hits, right-click, thrown trident, passive tick), `mythic/MythicAbilities.java` (six actives)
- Modify:
  - `ability/AbilityService.java` (HUD: append `<weapon> Ns` while held and on cooldown)
  - `Warseals.java` (register)

**Interfaces:**
- `MythicPowers.active(Player p) -> Optional<MythicWeapon>`: the main-hand weapon, when mythics are enabled.
- Cooldowns use the existing `Cooldowns` key `"mythic:"+id`, plus `p.setCooldown(stack, ticks)` for the client overlay.
- The numbers come from `mythics.weapons.<id>.*`; the spec's table values are the config defaults.

- [ ] **Step 1: Write the bot tests** (`mythic.js` section `powers`; Bob has Health Boost so he survives, as in `trims.js`):
  - Emberfall: a hit sets Bob's Fire > 0. Right-click → Bob, 4 blocks in front, loses ≥ 5.5 within 1s.
  - Tithereaper: Alice at 10 HP hits Bob → her health rises. Right-click → Bob within 4 blocks loses ≥ 4.5.
  - Worldbreaker: Alice's knockback_resistance is 1 while she holds it. Right-click → Bob 6 blocks ahead loses ≥ 5.5.
  - Duskfang: right-click → Alice ends up ≤ 2 blocks from Bob, and has invisibility.
  - Hoarfang: three hits → Bob has slowness amplifier 3.
  - Skyrend: sneak + right-click with Bob and a zombie near → both lose ≥ 4.5.
  - Toggle off (`enable-mythical-weapons: false`, `/sealadmin reload`): right-click with Emberfall → no damage. The lore says "dormant".
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement** the passives and actives from the spec table.
- [ ] **Step 4: Build, cycle, run** → PASS. Also rerun `trims.js`, `keys.js`, `batch.js` → no new failures.
- [ ] **Step 5: Commit** "Mythic weapon passives and actives".

### Task 6: Art, GUI texture, recipe page, docs, ship

**Files:**
- Modify:
  - `tools/gen_textures.py`: 32x32 sprites for the six weapons; `warheart`, `altar`, `altar_sigil`; `gui/altar.png` (176x222); the font file `assets/warseals/font/gui.json` (bitmap `\uE000`, ascent 13, height 222; space advances `\uF801:-8`, `\uF802:-169`)
  - `resourcepack/assets/warseals/{items,models,textures,font}`
  - `gui/PlayerMenus.java` (the Recipes page lists the Altar, Warheart and the six 4x4 layouts)
  - `README.md` (Mythical Weapons section, commands, config), `docs/superpowers/specs/2026-12-06-warseals-design.md` (a short pointer)

- [ ] **Step 1: Run** `python3 tools/gen_textures.py` and check that every model json references an existing png (`python3` check script).
- [ ] **Step 2: Build.** The resource-pack zip contains `font/gui.json`.
- [ ] **Step 3: Run the full bot suite** (`mythic.js`, `trims.js`, `keys.js`, `batch.js`) → all pass.
- [ ] **Step 4: Ship:**
  1. Copy the jar to `dist/`.
  2. Commit and push.
  3. Rebuild the LAN zip.
  4. Copy the jar to `/home/user`.
  5. Send both files.
  6. Stop the server.
