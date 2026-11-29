# 0.6.1 — "Ore Deposits" (2026-11-27)

Jar: `oredeposits-0.6.1.jar` · Source commit: `47e29f2` (jar added in `2cc985f`)

The first public build, before the rename. Mod id `oredeposits`, display name "Ore Deposits".

- Five minerals (iron, copper, gold, andesite, zinc), each with a finite deposit, a bottomless deposit and a rich cobblestone.
- Deposits drop nothing when broken. Rich cobblestone only comes from the drill.
- Finite size tiers: Small 1,024, Moderate 4,096, Large 8,192, GIGANTIC 12,288.
- Worldgen by biome tag (`#oredeposits:spawns_<mineral>`), sunk 4–9 block patches.
- Deposit Drill (Create kinetic block) outputs into adjacent inventories; goggles show status.
- Deposits are immovable by pistons, Create contraptions and Aeronautics assembly.
