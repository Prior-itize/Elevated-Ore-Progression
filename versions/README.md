# Version archive

Every released build of the mod, oldest to newest. Each folder holds the jar, its SHA-256 checksum and a short
`CHANGES.md`. The newest build is also in `release/` at the repo root.

All builds target **Minecraft 1.21.1**, **NeoForge 21.1.219+** (pack: 21.1.248) and **Create 6.0.10** (up to 6.1).
Mod id is `oredeposits` in every version, so worlds can be upgraded in place.

| Version | Date | Jar | Highlights | Source |
|---|---|---|---|---|
| [0.13.0](0.13.0/CHANGES.md) | 2027-01-01 | [jar](0.13.0/elevated-ore-progression-neoforge-1.21.1-0.13.0.jar) | Biome classes, quartz and redstone, oil, drill storage, augers, Geophysical Radar Plate | `a928451` |
| [0.12.0](0.12.0/CHANGES.md) | 2027-01-01 | [jar](0.12.0/elevated-ore-progression-neoforge-1.21.1-0.12.0.jar) | No metal farming, Riptide off, `/disable` | `abca220` |
| [0.11.0](0.11.0/CHANGES.md) | 2026-11-29 | [jar](0.11.0/elevated-ore-progression-neoforge-1.21.1-0.11.0.jar) | Trench regions, millstone nuggets | `15ef5c8` |
| [0.10.0](0.10.0/CHANGES.md) | 2026-11-29 | [jar](0.10.0/elevated-ore-progression-neoforge-1.21.1-0.10.0.jar) | Deposit Scanner, first CurseForge release | `390a65a` |
| [0.9.0](0.9.0/CHANGES.md) | 2026-11-29 | [jar](0.9.0/elevated-ore-progression-neoforge-1.21.1-0.9.0.jar) | Ponder scenes, server/client config screen | `cda531f` |
| [0.8.1](0.8.1/CHANGES.md) | 2026-11-28 | [jar](0.8.1/elevated-ore-progression-neoforge-1.21.1-0.8.1.jar) | Bottomless deposits replace bedrock, no vein | `03e45bb` |
| [0.8.0](0.8.0/CHANGES.md) | 2026-11-28 | [jar](0.8.0/elevated-ore-progression-neoforge-1.21.1-0.8.0.jar) | Incomplete drill, bit wear, drill screen, ship drilling | `95e0328` |
| [0.7.0](0.7.0/CHANGES.md) | 2026-11-28 | [jar](0.7.0/elevated-ore-progression-neoforge-1.21.1-0.7.0.jar) | Rename, per-biome config, clusters, Drill Core | `15829a5` |
| [0.6.1](0.6.1/CHANGES.md) | 2026-11-27 | [jar](0.6.1/oredeposits-0.6.1.jar) | First build ("Ore Deposits") | `47e29f2` |

## Adding a new version

1. Create `versions/<version>/` and copy in the released jar.
2. Write the checksum: `sha256sum <jar> > <jar>.sha256` (run inside the folder).
3. Add a `CHANGES.md` with the date, the source commit and the changes.
4. Add a row at the top of the table above.

Released jars are never changed or removed once archived.
