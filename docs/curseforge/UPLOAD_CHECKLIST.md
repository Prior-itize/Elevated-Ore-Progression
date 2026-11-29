# CurseForge upload checklist (Elevated: Ore Progression 0.10.0)

Everything below is ready in this folder except the steps only you can do while logged in.

## 1. Before uploading
- [ ] Merge the release PRs on GitHub so `main` holds 0.10.0 (the description's images load from `main`).
- [ ] Make sure the GitHub repo is **public**, or the description images and the source link won't load.

## 2. Create the project (https://authors.curseforge.com, sign in, "Create Project")
| Field | Value |
|---|---|
| Game / class | Minecraft / Mods |
| Name | Elevated: Ore Progression |
| Summary | Finite ore deposits mined by a Create drill rig |
| Main category | Ores and Resources |
| Extra categories | World Gen, Technology |
| License | All Rights Reserved |
| Avatar / logo | `logo.png` (400 x 400) |
| Description | paste `description.md` (switch the editor to Markdown) |
| Source link | https://github.com/Prior-itize/Elevated-Ore-Progression |
| Issues link | https://github.com/Prior-itize/Elevated-Ore-Progression/issues |

New projects go through CurseForge moderation before they are public (usually a few hours to a couple of days).
You can upload the first file while it waits.

## 3. Upload the file (project page, "Files", "Upload File")
| Field | Value |
|---|---|
| File | `elevated-ore-progression-neoforge-1.21.1-0.10.0.jar` |
| Display name | Elevated: Ore Progression 0.10.0 |
| Release type | **Beta** (no play-test on the live server yet; switch to Release for 1.0.0) |
| Game version | 1.21.1 |
| Mod loader | NeoForge |
| Java | Java 21 |
| Environment | Client and Server (both required) |
| Changelog | paste `changelog-0.10.0.md` (Markdown) |
| Related projects | Create: **Required Dependency**. Create: Aeronautics: **Optional Dependency** |

## 4. Gallery
Upload the images from `screenshots/` (title each with its file name). Suggested order:
copper cluster, drill with goggles, scanner, trench, lava-lake deposit, ponder, config screen.

## 5. Elevated SMP modpack
- [ ] If the pack is on CurseForge, add the project to it once moderation approves it. "All Rights Reserved" still
      lets CurseForge modpacks include it, as long as the project's "Allow in modpacks" option stays on (it is on by default).

## Notes
- Version 0.10.0, mod id `oredeposits`. Worlds from earlier test builds keep their blocks and items.
- Checked before handing over: `./gradlew build`, and all 15 game tests pass with and without Sable 2.0.5 +
  Create Aeronautics 1.3.1 loaded.
