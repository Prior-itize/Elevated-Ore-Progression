# Elevated: Ore Progression

A NeoForge addon for Create (Elevated SMP). Adds finite and bottomless ore deposits that spawn in
mineral-specific biomes, and a Create-powered Deposit Drill that extracts mineral-rich cobblestone from them.

## Versions

| | |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.248 (declares `[21.1.219,)`) |
| Create | 6.0.10 (declares `[6.0.10,6.1)`) |
| Create Aeronautics / Sable | 1.3.1 / 2.0.5 in the pack. No code dependency; handled with tags |
| Create: Radars, Create: Diesel Generators, Vanilla Backport | 5.1.3, 1.3.16 and 1.2.2 tested. All optional |
| Java | 21 |

Mod id `oredeposits` (kept so existing worlds keep their blocks and items), display name "Elevated: Ore Progression",
jar `elevated-ore-progression-neoforge-1.21.1-<version>.jar`.

Every past release jar, with checksums and per-version notes, is archived in [`versions/`](versions/README.md).

## CurseForge

Release material (description, changelog, upload checklist) is in `docs/curseforge/`. The logo is
`src/main/resources/logo.png`, drawn by `tools/gen_logo.py`. License: All Rights Reserved (see `LICENSE`).

## Build and test

```
./gradlew build               # jar in build/libs/
./gradlew runGameTestServer   # 36 server-side game tests
./gradlew runServer / runClient
# add -PwithAeronautics -PwithRadars -PwithOil -PwithBackport -PwithJei to load the optional mods in any of these
```

## What is in it (milestone notes)

**Milestone 1, skeleton.** Five minerals (iron, copper, gold, andesite, zinc). Per mineral: `<m>_deposit`,
`bottomless_<m>_deposit`, `<m>_rich_cobblestone`. One `DepositBlock` class parameterised by `Mineral`.
Creative tab "Ore Deposits". Original textures from `tools/gen_textures.py`.

**Deposits.** Breakable with a stone pickaxe or better, but their loot tables are empty, so they drop nothing.
The only way to get rich cobblestone is the drill. A finite deposit rolls a size tier the first time it is drilled
(Small 1,024 units, Moderate 4,096, Large 8,192, GIGANTIC 12,288; weights 50/30/15/5, all in the config) and
turns into stone at 0. Tooltips list the tiers; goggles on the drill show the tier and units left. Bottomless deposits never deplete. Deposits cannot be pushed by pistons and are
tagged `create:non_movable`, `create:non_breakable` and `simulated:non_movable`, so Create contraptions, Create
drills, and Create Aeronautics assembly can't carry them away or mine them.

**Milestone 2, worldgen.** `oredeposits:deposit` feature places a 4 to 9 block patch sunk into the surface. Each
mineral has a biome tag `#oredeposits:spawns_<m>` and a biome modifier; add biomes to the tag to opt modded
biomes in. Per-chunk chance is in `worldgen/configured_feature/<m>_deposit.json` (`chance`, 8% bottomless), and
scaled by the per-mineral multiplier in the common config.

| Mineral | Biomes | Chance per chunk |
|---|---|---|
| Iron | plains, sunflower plains, forest, flower/birch/old-growth birch/dark forest, meadow, taiga | 0.12 |
| Gold | `#minecraft:is_badlands`, `#c:is_desert`, `#minecraft:is_savanna` | 0.04 |
| Copper (proposal) | `#c:is_windswept`, stony peaks, jagged peaks | 0.09 |
| Zinc (proposal) | snowy plains, snowy taiga, `#c:is_swamp`, `#minecraft:is_jungle` | 0.05 |
| Andesite | `#minecraft:is_river`, `#minecraft:is_beach`, stony shore | 0.06 |

**Milestone 3, drill.** `deposit_drill` is a Create kinetic block. Its head (FACING) points at the deposit; the
input shaft is on the back. Output goes into any inventory touching one of the four other sides, through the
NeoForge item handler capability (vaults, barrels, chests, modded containers). One rich cobblestone per cycle:
20 ticks on finite deposits, 60 on bottomless. If power is missing or over-stressed, or no adjacent inventory has
room, the cycle pauses and the deposit is not consumed. Stress impact 4.0 per RPM, registered through
`BlockStressValues.IMPACTS`. Goggles show the drill status. Crafting: andesite alloy around an andesite casing,
mechanical drill and iron block.

**Milestone 4, animation.** Flywheel visual plus a fallback renderer. The head spins with the shaft only while
the drill is actually drilling. The drill body and head are the mod's own models (`ModPartialModels.DRILL_HEAD`).

**Milestone 5, recipes.** Crushing (`create:crushing`, 250 ticks): each ore-rich cobblestone gives 1 raw ore plus
a 50% chance of a second (raw iron, raw copper, raw gold, `create:raw_zinc`). Andesite-rich cobblestone gives a flat
2 andesite. Loot tables for all blocks.

**Milestone 6, balance.** Iron raised to 0.12 per chunk so it is clearly the most common deposit; copper raised to
0.09 because its windswept and peak biomes are rarer (a scan found about 1 copper deposit per 30 windswept chunks
at 0.06). A finite deposit is one block of 1,024 to 12,288 units by tier, so one drill at
1 unit per second empties it in about 17 minutes (Small) to 3.4 hours (GIGANTIC). A bottomless deposit gives 1 unit per 3 seconds forever.
Stress stays at 4.0 per RPM, the same as Create's mechanical drill. All of these are in the config or the worldgen
JSON.

**Milestone 7, polish.** Deposit item tooltips (finite range or bottomless, drops nothing). Drill item tooltip
explaining the setup. Engineer's goggles on the drill show status (drilling, no power, output full, no deposit)
and the units left in the deposit, or "bottomless". Jade/WTHIT is not added because the goggles already show this
without an extra dependency.

## Testing

- `./gradlew runGameTestServer`: 11 tests (finite drilling into a chest, bottomless never depletes, depletion to
  stone, full output pauses without consuming, unpowered does nothing, broken deposits drop nothing, cluster
  shape and tiers, default biome table, Bore Mechanism alias, and more).
- Worldgen was checked on a dedicated server by scanning about 3,000 chunks across the biome groups.
- The client was started on a virtual display: the drill, deposits and the Flywheel drill head render and the head
  spins while drilling.
- `tools/gen_resources.py` regenerates the JSON data and lang; `tools/gen_textures.py` makes the textures; `tools/empty_nbt.py` makes the
  empty game test structure.

## 0.4.0 additions

- **Placeable rich cobblestone.** Each `<m>_rich_cobblestone` is a block (drops itself, stone pickaxe tier). Same id,
  so the drill output and crushing recipes are unchanged.
- **Vent craters.** Every deposit is a single block in a shallow crater (skipped next to water or lava so it
  can't flood), about 2 deep in the middle and 1 at the edge, floored
  with gravel, coarse dirt and tuff, with a broken gravel rim flush with the ground. The deposit sits in the
  middle of the floor. Purely visual; extraction is still drill-only.
- **Drill recipe ("Copper Rig").** Shaped: copper sheet / copper casing / copper sheet, fluid pipe / Bore Mechanism /
  fluid pipe, copper sheet / mechanical drill / copper sheet.
- **Bore Mechanism.** Sequenced assembly on a copper sheet, modelled on Create's precision mechanism, 3 loops of:
  deploy cogwheel, deploy powdered obsidian, spout 250 mB lava, press. 85% Bore Mechanism, otherwise copper
  nugget, cogwheel, powdered obsidian or shaft.
- **Art.** Deposits and rich cobblestone use the real vanilla/Create ore and cobblestone textures plus our overlays
  (`tools/gen_textures.py`, reference textures fetched by `tools/fetch_ref_textures.sh`, never packaged). The drill
  body is copper-cased to match the recipe.

## 0.6.0 additions

- **Lava glow.** The drill has a `light` blockstate property (0 unpowered, 1 to 15 powered). While powered it shows
  animated lava vents and emits light that rises with speed: about 4 at 16 RPM, 9 at 128 RPM, 15 at 256 RPM.
- **Goggle readout** (Create engineer's goggles, and Aeronautics aviator's goggles, which register through Create's
  goggle check): stress impact in SU at the current speed, drill status, "Next block in: Ns" countdown, and the
  deposit as `Tier [remaining b / starting b]` or "Bottomless".
- **Stress.** Default impact is now 16 SU per RPM, the same as a pair of crushing wheels. Existing config
  files keep their old value.
- Large tier is 8,192 units.

## 0.7.0 changes

- **Renamed** to "Elevated: Ore Progression" (display name, creative tab, jar name). The mod id is still
  `oredeposits`, so worlds made with older versions load fine.
- **Per-biome spawn table** in `config/oredeposits-worldgen.json` (written on first start, re-read on `/reload`).
  Every vanilla overworld land biome has a row with `clusterChance` (chance per chunk) and `ores` (percentages of
  iron/copper/gold/andesite/zinc). Rows can also be biome tags like `#c:is_plains` for modded biomes; an exact id
  wins over a tag. Biomes without a row get nothing. `globalChanceMultiplier` scales everything.
- **Clusters.** Deposits now spawn in clusters: one Large or GIGANTIC deposit in a wide crater in the middle, and
  2 to 4 Small or Moderate deposits in their own smaller craters 8 to 13 blocks around it. Still one deposit
  block per crater. Counts, spread and tier weights are in the `cluster` section.
- **Far fewer deposits.** Defaults are about one cluster per 100 chunks in iron and copper biomes, one per 140 in
  gold and zinc biomes, and one per 65 in river and shore biomes (andesite craters often fail next to water).
  Before this it was 4 to 12 single deposits per 100 chunks, everywhere in those biomes.
- **Bottomless deposits** no longer spawn on the surface. They only appear:
  - at the deepest point of an **ore trench**, a new structure: a 40 to 58 block long canyon, 12 to 18 blocks deep in the middle,
    cut into the deep ocean floor (only where the sea floor is at least 12 blocks under the surface, so the deposit ends up 25 to 35 blocks down). Biomes come from
    `#oredeposits:has_ore_trench` (deep oceans), spacing from `data/oredeposits/worldgen/structure_set/ore_trench.json`
    (one try per 32x32 chunks, at least 12 chunks apart). Works with `/locate structure oredeposits:ore_trench` and `/place structure`.
  - in the bed **under a cave lava lake** with at least 40 connected lava source blocks (2% of chunks are checked).
  Ore weights for both are in the `bottomless` section of the worldgen config.
- **Diamond Drill Bit.** New item, sequenced assembly on a diamond: press, cut, cut. Always gives the bit, no salvage.
- **Drill Core** (was Bore Mechanism; old items load as Drill Cores). New sequenced assembly on a copper sheet,
  3 loops of: cut, spout 250 mB lava, spout 250 mB water, press. 80% Drill Core, otherwise copper nugget (8%),
  powdered obsidian (6%), copper sheet (4%) or cobblestone (2%).
- **Drill recipe** is now copper sheet / copper casing / copper sheet, fluid pipe / Drill Core / fluid pipe,
  copper sheet / Diamond Drill Bit / copper sheet (the bit takes the mechanical drill's place).
- **Drill head** remodelled the way Create's own drill head is built: a steel cone and four cutting fins using the
  anvil texture Create uses, plus a diamond tip to match the Diamond Drill Bit.
- Bottomless deposit tooltips no longer list finite size tiers.
- **Archipelago World and other world-type mods.** The deposit features are added to every biome (then limited to
  the overworld dimension in code), so a world type's own biomes are not skipped. The default table ends with
  fallback rows on the common `#c:` biome tags (plains, forest, taiga, desert, badlands, savanna, windswept,
  mountain, swamp, jungle, snowy, river, beach, stony shores), and at server start the log lists every land biome
  that still has no row, so it can be added by hand. Trenches use the ocean biome tags.
  Not tested with the Archipelago World jar itself (CurseForge is not reachable from the build machine).
- **Multiplayer.** Checked on a dedicated server with a client connected over the network (see Testing). The
  worldgen config is server-side only; clients don't need it.

## 0.13.0 changes

- **Biome classes.** `config/oredeposits-worldgen.json` now groups biomes into classes that share a cluster chance and ore
  percentages. Modded biomes join a class by name (`*:red_sand_desert`) or by `#c:` tag.

  | Class | Deposits | Biomes |
  |---|---|---|
  | hot | 70% oil, 30% gold | badlands, desert, eroded and wooded badlands, red sand desert |
  | warm | 80% copper, 10% iron, 10% gold | jungles, savannas, mangrove swamp |
  | temperate | 90% iron, 10% andesite | beach, plains, forests, dark forest, pale garden, cherry grove, meadow |
  | cold | 80% zinc, 10% iron, 10% andesite | taigas, stony shore, windswept hills and forest, swamp |
  | freezing | 80% nether quartz, 20% iron | snowy biomes, ice spikes, grove, frozen and jagged peaks |
  | underground | 100% redstone, on cave floors | deep dark, dripstone, lush and sulfur caves |
  | ocean | oil only, with a bottomless middle chunk | every ocean |

  Rivers, stony peaks and mushroom fields are in no class and get no surface deposits. Without Create: Diesel
  Generators, a class's other ores take over oil's part. An older config file is kept as
  `oredeposits-worldgen.before-0.13.json` and replaced.
- **Empty ring around spawn.** `minDistanceFromSpawn` (5000): no clusters, lava-lake deposits, ravines or oil closer to
  world spawn than that.
- **Nether quartz and redstone deposits**, finite and bottomless, with their own rich cobblestone. Quartz-rich gives 1
  quartz plus a 50% second one (millstone: 1); redstone-rich gives 4 redstone plus 2 more at 50% each (millstone: 3).
- **Ravines** (ocean trenches) pick from all seven minerals with equal chances.
- **Drill storage.** 27 slots in the drill, shown in its screen. What it digs goes in there first and is then moved into
  containers on its four sides; hoppers and funnels can also pull from it. It drops its contents when broken.
- **Auger Shafts** (Create Simulated, part of Aeronautics). An auger on the drill's back powers it and pulls the ore out.
  Augers only lift in one direction of rotation; goggles and the drill screen say so if it needs reversing.
- **Prospector's Radar**, formerly the Deposit Scanner (same item id, so old ones keep working). Scans
  `scanner.areaChunks` (16, so 16x16) chunks and names the mineral. Recipe with Create: Radars: radar bearing, radar
  receiver, Geophysical Radar Plate and 2 electron tubes; without it the old recipe stays.
- **Geophysical Radar Plate** (only with Create: Radars): 1 radar plate, 2 andesite alloy, 2 redstone, 4 observers.
  Counts as a radar plate. With at least one in a radar (bearing or sky radar), linked monitors also draw the chunk grid,
  a dot per deposit coloured by mineral (white rim: bottomless) and oil chunks as shaded squares. The monitor's own
  screen adds a legend and names what you hover. It is drawn through Create: Radars' public monitor API.
  - Both radars read an index of deposits saved with the world. It knows every chunk that has been loaded since this
    version was installed, and nothing about chunks that were never generated.
- **Oil fields** (Create: Diesel Generators). A mixin answers its "how much oil does this untouched chunk have" with our
  fields: a middle chunk plus 2 to 4 of the chunks around it. Chunks that were already pumped keep their saved amount.
  `oil.control: false` gives oil back to Diesel Generators.

## 0.12.0 changes

- **No metal farming.** Renewable sources of iron, gold, copper, zinc and brass (item tag `#oredeposits:core_metals`)
  are off: mob drops (iron golems, zombies, husks, drowned, zombified piglins, and any modded mob), piglin bartering,
  fishing and gifts, villager offers that sell them, and these recipes: washing gravel, red sand and soul sand (they
  keep their flint, dead bush and quartz), and melting gear into nuggets. Redstone automation, ores, chest loot,
  deposits and ore processing are not touched. Crushing tuff, crimsite, ochrum, asurine and veridium still gives metal,
  because those stones can't be made, only dug up.
- **Riptide is off.** It can't be rolled, bought or found, and tridents that have it can be thrown but don't launch
  the player. Their tooltip says so.
- **`/disable [true|false]`** (operators). Turns off the item in your main hand: its recipes go away for everyone, it
  is taken out of loot, mob drops and trades, and players who are not operators don't see it in JEI. The parameter is
  whether it is also wiped from those players' inventories: `true` (the default) removes it from the inventory, armour,
  off hand, cursor and crafting grid and they can't pick it up; `false` leaves existing copies alone. Run it again to
  change the setting. `/disable list` shows what is off; `/enable [item]` turns the held or named item back on.
  Saved per world in `<world>/serverconfig/oredeposits-disabled-items.json`.
  - It works on the whole item, not on one enchantment or potion: disabling an enchanted book disables all of them.
  - A Create machine that is already running a recipe keeps going until its input changes or its chunk reloads.
  - With `false`, copies already sitting in chests in the world can still be taken.
- **Config**: server `farming` category (`disableMetalFarming`, `renewableMetalRecipes`, `disableRiptide`), applied
  without a restart. Add recipe ids from other mods to `renewableMetalRecipes` (in the file; the config screen can't edit lists).
- JEI is an optional dependency; `./gradlew runClient -PwithJei` loads it.

## 0.11.0 changes

- **Ocean trench regions.** The world is split into regions of `regionChunks` chunks (15x15). Each region has a
  `regionChance` (50%) of one trench and never more than one; every 2x2 group of regions (30x30 chunks) always gets at
  least one if it has deep enough water. A trench only goes under water at least `minWaterDepth` (8) deep in an ocean,
  river or lake biome (`#oredeposits:has_ore_trench`: vanilla and `#c:` ocean/river/aquatic tags plus `#c:is_lake`).
  Water depth is read from the world generator's own terrain heights (surface minus floor), not from sea level, so
  world types with their own terrain such as Archipelago World and lakes above sea level work. The structure set uses
  a new placement type `oredeposits:trench_regions`; `/locate` points at the trench. Settings in
  `config/oredeposits-worldgen.json` under `bottomless.oceanTrench`. A game test checks one per region and one per
  group on a real overworld generator.
- **Millstone.** Milling rich cobblestone gives 6 to 12 nuggets (6, plus 6 more at 50% each): iron, copper
  (Create), gold, zinc (Create). Andesite has no nugget and mills into 2 andesite.

## 0.10.0 changes

- **Deposit Scanner.** Crafted from an electron tube, a compass and four brass sheets
  (` E ` / `BCB` / ` B `). Right-click it to open a sonar screen: green rings and crosshair, a turning sweep, and a
  dot for every deposit in the 3x3 chunks around you (the faint grid is those chunks). Dot colour is the size: green
  Small, yellow Moderate, orange Large, red GIGANTIC, purple Bottomless. "SCAN DEG" and "TARGETS" sit on top with the
  range and the nearest deposit. Hover a dot for its size, distance, height and whether it is above or below you. The
  radar turns with you (up is the way you face, "N" marks north). It keeps updating while held and closes if you put
  it away. Ponder scene included.
- **Config**: server `scanner` category (enabled, radiusChunks 1 = 3x3 up to 4 = 9x9, intervalTicks, showsBottomless);
  client `radar` category (headingUp, sweepSeconds, legend).

## 0.9.0 changes

- **Ponder scenes** (hold W over an item, like Create): making the Drill Core, making the Diamond Drill Bit,
  assembling the drill and bit durability, mining deposits with the drill, the drill screen and docking ships,
  and the deposit types. Schematics and their lang text come from `tools/gen_ponder.py` (run after
  `gen_resources.py`).
- **Config screen and categories.** The Mods list's Config button opens Create's config screen. Settings moved to a
  **server** config (`<world>/serverconfig/oredeposits-server.toml`, synced to players) with categories:
  `deposits` (tier sizes and weights, depleted block, whether players can break deposits), `drill` (`speed`:
  full-speed RPM, minimum RPM, cycle times, items per cycle; stress impact; glow; `bit`: wear on/off, uses lost per
  mining), `ships` (drilling on ships, docking), `worldgen` (surface clusters, ocean trenches, lava-lake deposits on
  or off). A **client** config has goggle info, item tooltips and the head animation. The old
  `config/oredeposits-common.toml` is no longer read.
- **Deposits can't be moved by contraptions or ships.** They were already tagged `create:non_movable` and
  `simulated:non_movable`; a game test now glues a ship over deposits and assembles it the way the Physics
  Assembler does, and checks the deposits stay (`./gradlew runGameTestServer -PwithAeronautics`).

## 0.8.0 / 0.8.1 changes

- **Deposit sizes**: Small 128, Moderate 256, Large 512, GIGANTIC 768 units. A config still on the old defaults
  (1024 / 4096 / 8192 / 12288) is moved to the new ones when it loads; custom values are kept.
- **Incomplete Drill.** The drill recipe now makes an Incomplete Drill (copper sheet / copper casing / copper sheet,
  fluid pipe / Drill Core / fluid pipe, three copper sheets). Right-click a placed one with a Diamond Drill Bit to fit
  the bit (like andesite alloy on casing), or craft Incomplete Drill + Diamond Drill Bit for a fresh drill.
- **Drill bit wear.** The drill item shows "Drill Bit: x/8". A new drill is 8/8; every time the whole drill is mined
  (pickaxe or wrench) it drops with one use less. Mining a 1/8 drill gives back an Incomplete Drill.
- **Drill screen.** Right-click the drill (empty hand or any item but a wrench; sneak to skip) to open it. It shows
  status, RPM and drilling speed, stress, seconds per block, a progress bar, the deposit (tier and units left, or
  Bottomless), bit wear, whether the drill is on a Sable ship and whether it has a redstone signal, plus the
  **Dock with redstone** toggle.
- **Drills on Sable / Aeronautics ships.** A drill on an assembled ship mines the world deposit its head is touching
  while it gets rotation. With docking ON, a redstone signal to the drill locks the ship in place on the deposit
  (a Sable fixed constraint); turning the signal off releases it.
- **Speed follows RPM.** Drilling speed is RPM / 256 (config `fullSpeedRpm`), capped at full speed, which is still
  1 block per second on finite deposits (3 s on bottomless).
- **Ocean trenches** now spawn in any ocean (`#minecraft:is_ocean`, `#c:is_ocean`) with at least 8 blocks of water,
  and are cut down to about y 30 (`oceanTrench.bottomY`, +-3; always at least 8 blocks into the floor).
- **Bottomless deposits and bedrock** (0.8.1). A lava-lake deposit whose spot is bedrock now replaces that bedrock
  (bedrock palette) instead of being lost to it. The y -64 bottom layer is never replaced, so no one can dig to the
  void. (0.8.0 briefly gave every bottomless deposit a vein down to y -63; that was removed in 0.8.1.)
- **Bottomless palettes**: deepslate (old deposits), tuff (trenches), blackstone (lava lakes) and bedrock (where the
  deposit replaced bedrock).

## Config

`<world>/serverconfig/oredeposits-server.toml` (since 0.9.0; see above): per-tier `amount` and `weight`, `finiteCycleTicks`, `bottomlessCycleTicks`,
`stressImpact`. `config/oredeposits-worldgen.json`: everything about where deposits spawn (see 0.7.0 above).

## Not done yet

- A real play-test on the Elevated SMP server. Compatibility with the pack's Sable 2.0.5 and Aeronautics 1.3.1 is
  checked with `./gradlew runGameTestServer -PwithAeronautics` (server starts, tests pass, deposits are in
  `#simulated:non_movable`), but nobody has tried assembling a ship over a deposit yet.
- Copper and zinc biome groups are still the proposals from PLAN.md (now easy to change in the worldgen config).

## Screenshots

In-game client tests (v0.6.x):

| | |
|---|---|
| ![Deposit craters in a desert](docs/images/in-game/craters-desert.png) | ![Drill with goggles overlay and lava vents](docs/images/in-game/drill-goggles-lava.png) |
| ![Drill model in game](docs/images/in-game/drill-new-model.png) | ![Client check](docs/images/in-game/client-check.png) |

Texture previews:

| | |
|---|---|
| ![Deposit textures](docs/images/texture-previews/deposits_sheet_v3.png) | ![Drill textures](docs/images/texture-previews/drill_sheet_v3.png) |
| ![Drill lava animation](docs/images/texture-previews/drill_lava.gif) | ![Bore Mechanism](docs/images/texture-previews/bore_mechanism_v4.png) |
| ![Andesite rich cobblestone](docs/images/texture-previews/andesite_cobble_v5.png) | ![Tiling check](docs/images/texture-previews/tiling_v2.png) |
