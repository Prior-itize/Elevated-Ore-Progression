# 0.11.0 (2026-11-29)

Jar: `elevated-ore-progression-neoforge-1.21.1-0.11.0.jar` · Source commit: `15ef5c8` (PR #5)

- **Ocean trenches reworked.** The world is split into 15x15-chunk regions. Each region has a 50% chance of one trench, never more than one, and every 30x30-chunk area always gets at least one if it has deep enough water.
- Trenches only go under water at least 8 blocks deep in ocean, river or lake biomes, and now work in lakes above sea level too.
- `/locate structure oredeposits:ore_trench` points at the trench itself.
- Region size, chance and minimum depth are in `config/oredeposits-worldgen.json`.
- **Millstone**: milling rich cobblestone gives 6 to 12 nuggets of its ore (iron, copper, gold, zinc). Andesite-rich cobblestone mills into 2 andesite.
