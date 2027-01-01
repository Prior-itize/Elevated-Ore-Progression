# 0.13.0 (2027-01-01)

Jar: `elevated-ore-progression-neoforge-1.21.1-0.13.0.jar` · Source commit: `a928451`

- **Biome classes.** Biomes are sorted into hot, warm, temperate, cold, freezing and underground, and the class decides what you find: oil and gold in deserts and badlands, copper in jungles and savannas, iron in plains and forests, zinc in taigas, windswept hills and swamps, nether quartz in the snow.
- **Two new deposits:** nether quartz, and redstone on the floors of cave biomes (deep dark, dripstone, lush and sulfur caves).
- **Nothing near spawn.** No deposits, ravines or oil within 5,000 blocks of world spawn.
- **Deep sea ravines** hold every mineral's bottomless deposit with equal chances.
- **Drill storage.** The Deposit Drill has a barrel-sized inventory. It fills that first, then empties into containers next to it.
- **Auger Shafts** (Create: Aeronautics). One on the back of the drill powers it and carries the ore away.
- **Prospector's Radar.** The Deposit Scanner's new name. It now covers 16x16 chunks and shows which mineral each dot is. With Create: Radars it is crafted from radar parts.
- **Geophysical Radar Plate** (Create: Radars). Works like a normal radar plate. With at least one in a radar, its monitor also shows the chunk grid, a coloured dot per deposit, and shaded oil chunks.
- **Oil** (Create: Diesel Generators). Oil chunks now come in fields that follow the same biome and distance rules as deposits. Ocean fields have a bottomless middle.

Updating a world: only new chunks get the new deposits. `config/oredeposits-worldgen.json` is replaced once; your old file is kept as `oredeposits-worldgen.before-0.13.json`. Oil in chunks nobody has pumped follows the new rules right away.
