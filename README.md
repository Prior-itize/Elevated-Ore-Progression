# Ore Deposits & Drill Rig

A NeoForge addon for Create (Elevated SMP). Adds finite and bottomless ore deposits that spawn in
mineral-specific biomes, and a Create-powered Deposit Drill that extracts mineral-rich cobblestone from them.

## Versions

| | |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.248 (declares `[21.1.219,)`) |
| Create | 6.0.10 (declares `[6.0.10,6.1)`) |
| Create Aeronautics / Sable | 1.3.1 / 2.0.5 in the pack. No code dependency; handled with tags |
| Java | 21 |

Mod id `oredeposits`, package `com.example.oredeposits` (both placeholders from PLAN.md).

## Build and test

```
./gradlew build               # jar in build/libs/
./gradlew runGameTestServer   # 6 server-side game tests
./gradlew runServer / runClient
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

- `./gradlew runGameTestServer`: 6 tests (finite drilling into a chest, bottomless never depletes, depletion to
  stone, full output pauses without consuming, unpowered does nothing, broken deposits drop nothing).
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

## Config (`config/oredeposits-common.toml`)

per-tier `amount` and `weight`, `finiteCycleTicks`, `bottomlessCycleTicks`, `stressImpact`, and a spawn
multiplier per mineral.

## Not done yet

- A real play-test on the Elevated SMP server. Compatibility with the pack's Sable 2.0.5 and Aeronautics 1.3.1 is
  checked with `./gradlew runGameTestServer -PwithAeronautics` (server starts, tests pass, deposits are in
  `#simulated:non_movable`), but nobody has tried assembling a ship over a deposit yet.
- Copper and zinc biome groups are still the proposals from PLAN.md.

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
