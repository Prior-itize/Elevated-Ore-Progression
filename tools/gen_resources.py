import json, os, random, sys

ROOT = sys.argv[1]
MOD = "oredeposits"
A = f"{ROOT}/src/main/resources/assets/{MOD}"
D = f"{ROOT}/src/main/resources/data"

def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2); f.write("\n")

MINERALS = {
    # id: (display, speck rgb, crush result, worldgen chance, bottomless chance, biome tag values)
    "iron":     ("Iron",     (216, 175, 147), "minecraft:raw_iron", 0.12,
                 ["minecraft:plains", "minecraft:sunflower_plains", "minecraft:forest", "minecraft:flower_forest",
                  "minecraft:birch_forest", "minecraft:old_growth_birch_forest", "minecraft:dark_forest",
                  "minecraft:meadow", "minecraft:taiga"]),
    "copper":   ("Copper",   (224, 128, 80), "minecraft:raw_copper", 0.09,
                 ["#c:is_windswept", "minecraft:stony_peaks", "minecraft:jagged_peaks"]),
    "gold":     ("Gold",     (250, 214, 60), "minecraft:raw_gold", 0.04,
                 ["#minecraft:is_badlands", "#c:is_desert", "#minecraft:is_savanna"]),
    "andesite": ("Andesite", (170, 172, 170), "minecraft:andesite", 0.06,
                 ["#minecraft:is_river", "#minecraft:is_beach", "minecraft:stony_shore"]),
    "zinc":     ("Zinc",     (165, 214, 186), "create:raw_zinc", 0.05,
                 ["minecraft:snowy_plains", "minecraft:snowy_taiga", "#c:is_swamp", "#minecraft:is_jungle"]),
}
BOTTOMLESS_CHANCE = 0.08

# Textures and the drill's blockstate/models are drawn by tools/gen_textures.py (run it after this script).

lang = {"itemGroup.oredeposits": "Ore Deposits", "block.oredeposits.deposit_drill": "Deposit Drill",
        "oredeposits.drill.status.idle": "Idle",
        "oredeposits.drill.status.no_deposit": "No deposit in front of the drill head",
        "oredeposits.drill.status.no_power": "Needs rotational power",
        "oredeposits.drill.status.output_blocked": "Output full or no container on a side",
        "oredeposits.drill.status.running": "Drilling",
        "oredeposits.drill.deposit.units": "Deposit: %s %s",
        "oredeposits.drill.next": "Next block in: %s",
        "oredeposits.drill.deposit.bottomless": "Deposit: bottomless",
        "oredeposits.drill.tooltip.1": "Point the head at a deposit and power the shaft on the back.",
        "oredeposits.drill.tooltip.2": "Outputs into a container on any of the other four sides.",
        "oredeposits.deposit.tooltip.finite": "Finite: rolls a size when first drilled, then turns to stone",
        "oredeposits.deposit.tooltip.tier": "%s: %s units",
        "oredeposits.tier.small": "Small",
        "oredeposits.tier.moderate": "Moderate",
        "oredeposits.tier.large": "Large",
        "oredeposits.tier.gigantic": "GIGANTIC",
        "oredeposits.deposit.tooltip.bottomless": "Bottomless: never runs out, but drills 3x slower",
        "oredeposits.deposit.tooltip.drill": "Drops nothing when broken. Mine it with a Deposit Drill."}

deposit_blocks = []
for m, (name, rgb, result, chance, biomes) in MINERALS.items():
    for prefix in ["", "bottomless_"]:
        b = f"{prefix}{m}_deposit"
        deposit_blocks.append(f"{MOD}:{b}")
        w(f"{A}/blockstates/{b}.json", {"variants": {"": {"model": f"{MOD}:block/{b}"}}})
        # models/block/{b}.json (real ore texture + our overlay) comes from tools/gen_textures.py
        w(f"{A}/models/item/{b}.json", {"parent": f"{MOD}:block/{b}"})
        # Breakable, drops nothing: an explicit empty loot table.
        w(f"{D}/{MOD}/loot_table/blocks/{b}.json", {"type": "minecraft:block", "pools": []})
        lang[f"block.{MOD}.{b}"] = ("Bottomless " if prefix else "") + f"{name} Deposit"
    it = f"{m}_rich_cobblestone"
    # blockstate/models/texture for the placeable rich cobblestone block: tools/gen_textures.py
    lang[f"block.{MOD}.{it}"] = f"{name}-Rich Cobblestone"
    w(f"{D}/{MOD}/loot_table/blocks/{it}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{MOD}:{it}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})

    # Crushing (Create 6.0.10 format: processing_time, results use id/count/chance). Ratio TBD in balance pass.
    w(f"{D}/{MOD}/recipe/crushing/{it}.json", {
        "type": "create:crushing",
        "ingredients": [{"item": f"{MOD}:{it}"}],
        "processing_time": 250,
        # Andesite is a cheap stone, so it gives a flat 2; ores give 1 plus a 50% bonus.
        "results": ([{"id": result, "count": 2}] if m == "andesite" else [{"id": result}, {"id": result, "chance": 0.5}])})

    # Worldgen
    w(f"{D}/{MOD}/tags/worldgen/biome/spawns_{m}.json", {"replace": False, "values": biomes})
    w(f"{D}/{MOD}/worldgen/configured_feature/{m}_deposit.json", {
        "type": f"{MOD}:deposit",
        "config": {"finite_state": {"Name": f"{MOD}:{m}_deposit"},
                   "bottomless_state": {"Name": f"{MOD}:bottomless_{m}_deposit"},
                   "chance": chance, "bottomless_chance": BOTTOMLESS_CHANCE, "min_size": 1, "max_size": 1}})
    w(f"{D}/{MOD}/worldgen/placed_feature/{m}_deposit.json", {
        "feature": f"{MOD}:{m}_deposit",
        "placement": [{"type": "minecraft:in_square"},
                      {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
                      {"type": "minecraft:biome"}]})
    w(f"{D}/{MOD}/neoforge/biome_modifier/{m}_deposits.json", {
        "type": "neoforge:add_features", "biomes": f"#{MOD}:spawns_{m}",
        "features": f"{MOD}:{m}_deposit", "step": "local_modifications"})

# Drill blockstate and models: see tools/gen_textures.py.
w(f"{D}/{MOD}/loot_table/blocks/deposit_drill.json", {"type": "minecraft:block", "pools": [{
    "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:deposit_drill"}],
    "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
# Drill recipe and its Bore Mechanism (sequenced assembly). Chosen by DarkSlime: "Copper Rig with Bore Mechanism".
w(f"{D}/{MOD}/recipe/deposit_drill.json", {
    "type": "minecraft:crafting_shaped", "category": "misc",
    "pattern": ["SCS", "PBP", "SDS"],
    "key": {"S": {"item": "create:copper_sheet"}, "C": {"item": "create:copper_casing"},
            "P": {"item": "create:fluid_pipe"}, "B": {"item": f"{MOD}:bore_mechanism"},
            "D": {"item": "create:mechanical_drill"}},
    "result": {"id": f"{MOD}:deposit_drill", "count": 1}})
INC = {"item": f"{MOD}:incomplete_bore_mechanism"}
INC_OUT = [{"id": f"{MOD}:incomplete_bore_mechanism"}]
w(f"{D}/{MOD}/recipe/sequenced_assembly/bore_mechanism.json", {
    "type": "create:sequenced_assembly", "ingredient": {"item": "create:copper_sheet"}, "loops": 3,
    # Modelled on Create's precision mechanism: mostly the mechanism, the rest scrap from the parts used.
    "results": [{"id": f"{MOD}:bore_mechanism", "chance": 85.0}, {"id": "create:copper_nugget", "chance": 5.0},
                {"id": "create:cogwheel", "chance": 4.0}, {"id": "create:powdered_obsidian", "chance": 3.0},
                {"id": "create:shaft", "chance": 3.0}],
    "sequence": [
        {"type": "create:deploying", "ingredients": [INC, {"item": "create:cogwheel"}], "results": INC_OUT},
        {"type": "create:deploying", "ingredients": [INC, {"item": "create:powdered_obsidian"}], "results": INC_OUT},
        {"type": "create:filling", "ingredients": [INC, {"type": "neoforge:single", "amount": 250, "fluid": "minecraft:lava"}], "results": INC_OUT},
        {"type": "create:pressing", "ingredients": [INC], "results": INC_OUT}],
    "transitional_item": {"id": f"{MOD}:incomplete_bore_mechanism"}})
lang[f"item.{MOD}.bore_mechanism"] = "Bore Mechanism"
lang[f"item.{MOD}.incomplete_bore_mechanism"] = "Incomplete Bore Mechanism"

w(f"{A}/lang/en_us.json", dict(sorted(lang.items())))

# Tags: mining, and keep deposits out of contraptions, Create drills and Aeronautics/Simulated assembly.
w(f"{D}/minecraft/tags/block/mineable/pickaxe.json", {"replace": False, "values": deposit_blocks + [f"{MOD}:deposit_drill"] + [f"{MOD}:{m}_rich_cobblestone" for m in MINERALS]})
w(f"{D}/minecraft/tags/block/needs_stone_tool.json", {"replace": False, "values": deposit_blocks})
for path in ["create/tags/block/non_movable.json", "create/tags/block/non_breakable.json", "simulated/tags/block/non_movable.json"]:
    w(f"{D}/{path}", {"replace": False, "values": [{"id": b, "required": False} for b in deposit_blocks]})
w(f"{D}/{MOD}/tags/block/deposits.json", {"replace": False, "values": deposit_blocks})
w(f"{D}/{MOD}/tags/item/rich_cobblestone.json", {"replace": False, "values": [f"{MOD}:{m}_rich_cobblestone" for m in MINERALS]})
print("generated", len(deposit_blocks), "deposit blocks")
