# 0.12.0 (2027-01-01)

Jar: `elevated-ore-progression-neoforge-1.21.1-0.12.0.jar` · Source commit: `abca220`

- **No metal farming.** Mobs, piglin bartering, villager trades and washing gravel, red sand or soul sand no longer give iron, gold, copper, zinc or brass, and gear no longer melts into nuggets. Redstone automation, ores, chest loot and deposits are not affected.
- **Riptide is disabled.** It can't be obtained, and tridents that have it no longer launch the player.
- **`/disable [true|false]`** for operators: removes every recipe for the held item, takes it out of loot and trades, and hides it from other players' JEI. `true` (default) also wipes it from their inventories; `false` leaves existing copies alone.
- **`/disable list`** and **`/enable [item]`** to see and undo it.
- New `farming` section in the server config.
