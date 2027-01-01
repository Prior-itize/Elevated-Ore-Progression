# Elevated: Ore Progression

**Ore you have to go out and find.** Deposits of iron, copper, gold, zinc, andesite, nether quartz and redstone
spawn in the biomes that fit them, far from spawn. You can't mine them by hand: you bring a Create-powered drill rig, and it pulls ore-rich cobblestone
out until the deposit runs dry. The rare **bottomless** deposits, deep in ocean trenches and under cave lava lakes,
never run dry at all.

Made for the Elevated SMP, a Create: Aeronautics server, so the drill also works on ships: fly to a deposit,
dock on it with a redstone signal, and mine it from the air.

![Deposit cluster in a savanna](https://raw.githubusercontent.com/Prior-itize/Elevated-Ore-Progression/main/docs/screenshots/0.8.1/01_copper_cluster.png)

## Deposits

- **Seven minerals by climate**: gold (and oil) in deserts and badlands, copper in jungles and savannas, iron in plains
  and forests, zinc in taigas, hills and swamps, nether quartz in the snow, redstone on the floors of cave biomes.
- **Nothing near spawn**: the first deposits are 5,000 blocks out (configurable).
- **Clusters**: one Large or GIGANTIC deposit in a wide crater, with 2 to 4 smaller ones around it.
- **Finite sizes**: Small 128, Moderate 256, Large 512, GIGANTIC 768 blocks of rich cobblestone. A drained
  deposit turns to stone.
- **Bottomless deposits** sit at the bottom of ocean trenches (about y 30) and in the bed under big cave lava lakes.
  They are slower to drill but never deplete.
- Breaking a deposit by hand gives nothing. Create contraptions and Aeronautics ships can't move or carry them off.

## The Deposit Drill

- A Create kinetic block with a barrel's worth of storage. Point its head at a deposit and give it rotation. It empties
  into any inventory next to it, or up an **Auger Shaft** (Create: Aeronautics) that powers it at the same time.
- Speed follows RPM (full speed at 256 RPM): 1 block per second on finite deposits, 1 per 3 seconds on bottomless.
- Built in steps: a **Drill Core** (sequenced assembly with lava and water), an **Incomplete Drill**, and a
  **Diamond Drill Bit** to finish it. The bit wears a little every time you pick the drill up.
- Engineer's goggles (and aviator's goggles) show stress, a countdown to the next block and how much is left.
  Right-click the drill for a full status screen.
- The drill glows with lava vents while it runs.

![Drill with goggles](https://raw.githubusercontent.com/Prior-itize/Elevated-Ore-Progression/main/docs/images/in-game/drill-goggles-lava.png)

## On ships

With Create: Aeronautics, a drill on an assembled ship mines whatever deposit its head touches. Turn on
**Dock with redstone** in the drill screen and a redstone signal locks the ship onto the deposit until you cut it.

## Prospector's Radar

A handheld radar. Right-click to see every known deposit in the 16x16 chunks around you, coloured by size (green Small,
yellow Moderate, orange Large, red GIGANTIC, purple Bottomless). Hover a dot for its mineral, distance and height.

![Prospector's Radar](https://raw.githubusercontent.com/Prior-itize/Elevated-Ore-Progression/main/docs/screenshots/0.13.0/prospectors_radar.png)

## With Create: Radars and Create: Diesel Generators

Build a **Geophysical Radar Plate** into a radar and its monitor also shows the chunk grid, a dot per deposit coloured by
mineral, and oil chunks as shaded squares. Oil comes in fields that follow the same biome rules as the deposits.

![Radar monitor](https://raw.githubusercontent.com/Prior-itize/Elevated-Ore-Progression/main/docs/screenshots/0.13.0/monitor_screen.png)

## Processing

Crush rich cobblestone with Create's crushing wheels: 1 raw ore plus a 50% chance of a second (andesite gives 2
andesite, redstone 4 to 6).

## Ponder and config

Every step has a Ponder scene (hold W over the item). Settings are in Create's config screen from the Mods list:
deposit sizes, drill speed and stress, bit wear, ship docking, radar range, and worldgen on/off. Where deposits
spawn is set per biome class in `config/oredeposits-worldgen.json`, with fallback rows for modded and world-type biomes
(tested with Archipelago World's biome tags).

## Requirements

- Minecraft 1.21.1, NeoForge 21.1.219 or newer
- **Create 6.0.10** (any 6.0.x)
- Optional: Create: Aeronautics for ship drilling and Auger Shafts, Create: Radars, Create: Diesel Generators
- Install on both the server and the clients.

## Links

Source and issues: https://github.com/Prior-itize/Elevated-Ore-Progression
