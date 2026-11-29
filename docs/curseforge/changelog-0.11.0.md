## 0.11.0

**Ocean trenches reworked.** The world is split into regions of 15x15 chunks. Each region has a 50% chance of one
trench and never more than one, and every 30x30-chunk area (2x2 regions) always gets at least one as long as it has
deep enough water. Trenches only go under water at least 8 blocks deep in ocean, river or lake biomes, and now work
in lakes above sea level too. `/locate structure oredeposits:ore_trench` points at the trench itself. Region size,
chance and minimum depth are in `config/oredeposits-worldgen.json`.

**Millstone.** Milling rich cobblestone gives 6 to 12 nuggets of its ore (iron, copper, gold, zinc). Andesite has no
nugget, so andesite-rich cobblestone mills into 2 andesite.
