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
NUGGETS = {"iron": "minecraft:iron_nugget", "copper": "create:copper_nugget", "gold": "minecraft:gold_nugget",
           "zinc": "create:zinc_nugget"}

# Textures and the drill's blockstate/models are drawn by tools/gen_textures.py (run it after this script).

lang = {"itemGroup.oredeposits": "Elevated: Ore Progression", "block.oredeposits.deposit_drill": "Deposit Drill",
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
        "oredeposits.drill.tooltip.3": "Right-click it for drill info and ship docking.",
        "oredeposits.drill.bit": "Drill Bit: %s/%s",
        "oredeposits.drill.bit.hint": "Loses 1/8 each time the drill is mined. At 0 it breaks off.",
        "oredeposits.incomplete_drill.tooltip": "Use a Diamond Drill Bit on it once placed, or craft them together.",
        "oredeposits.incomplete_drill.needs_bit": "Needs a Diamond Drill Bit",
        "oredeposits.drill.speed": "Speed: %s RPM (%s%% drilling speed)",
        "oredeposits.drill.rate": "Rate: %s s per block",
        "oredeposits.gui.title": "Deposit Drill",
        "oredeposits.gui.status": "Status: %s",
        "oredeposits.gui.stress": "Stress: %s SU",
        "oredeposits.gui.deposit.none": "Deposit: none in front of the head",
        "oredeposits.gui.ship.yes": "On a ship: yes",
        "oredeposits.gui.ship.no": "On a ship: no",
        "oredeposits.gui.redstone.on": "Redstone: powered",
        "oredeposits.gui.redstone.off": "Redstone: off",
        "oredeposits.gui.docked": "Docked to the deposit",
        "oredeposits.gui.dock.on": "Dock with redstone: ON",
        "oredeposits.gui.dock.off": "Dock with redstone: OFF",
        "oredeposits.gui.dock.help": "On a ship, a redstone signal locks the ship to the deposit it touches.",
        "oredeposits.deposit.tooltip.finite": "Finite: rolls a size when first drilled, then turns to stone",
        "oredeposits.deposit.tooltip.tier": "%s: %s units",
        "oredeposits.tier.small": "Small",
        "oredeposits.tier.moderate": "Moderate",
        "oredeposits.tier.large": "Large",
        "oredeposits.tier.gigantic": "GIGANTIC",
        "oredeposits.deposit.tooltip.bottomless": "Bottomless: never runs out, but drills 3x slower",
        "oredeposits.deposit.tooltip.bottomless_where": "Found in ocean trenches and under cave lava lakes",
        "oredeposits.deposit.tooltip.drill": "Drops nothing when broken. Mine it with a Deposit Drill.",
        "oredeposits.disable.done_wipe": "Disabled %s. It will be wiped from the inventories of players who are not operators.",
        "oredeposits.disable.done_keep": "Disabled %s. Copies players already have are left alone.",
        "oredeposits.disable.no_item": "Hold the item in your main hand first",
        "oredeposits.disable.not_disabled": "That item is not disabled",
        "oredeposits.disable.wiped": "%sx %s removed from your inventory: this item is disabled.",
        "oredeposits.disable.frame": "This item is disabled",
        "oredeposits.disable.list": "Disabled items (%s):",
        "oredeposits.disable.list.empty": "No items are disabled",
        "oredeposits.disable.list.wipe": "wiped from inventories",
        "oredeposits.disable.list.keep": "not wiped",
        "oredeposits.enable.done": "Enabled %s again",
        "oredeposits.riptide.disabled": "Riptide is disabled on this server"}

# Farming limits and /disable (the control package)
CORE_METALS = []
for m in ("iron", "gold", "copper", "zinc", "brass"):
    CORE_METALS += [f"#c:nuggets/{m}", f"#c:ingots/{m}", f"#c:storage_blocks/{m}"]
    if m != "brass":
        CORE_METALS += [f"#c:raw_materials/{m}", f"#c:storage_blocks/raw_{m}", f"create:crushed_raw_{m}"]
w(f"{D}/{MOD}/tags/item/core_metals.json", {"values": [{"id": i, "required": False} for i in CORE_METALS]})
w(f"{D}/{MOD}/loot_modifiers/item_control.json", {"type": f"{MOD}:item_control", "conditions": []})
w(f"{D}/neoforge/loot_modifiers/global_loot_modifiers.json", {"replace": False, "entries": [f"{MOD}:item_control"]})

deposit_blocks = []
for m, (name, rgb, result, chance, biomes) in MINERALS.items():
    for prefix in ["", "bottomless_"]:
        b = f"{prefix}{m}_deposit"
        deposit_blocks.append(f"{MOD}:{b}")
        if not prefix:  # bottomless blockstates (with their palettes) come from tools/gen_textures.py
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

    # Milling (millstone): 6 to 12 nuggets. 6 for sure, then 6 more at 50% each (Create rolls every item of a
    # chance stack on its own). Andesite has no nugget, so it mills into andesite like crushing does.
    nugget = NUGGETS.get(m)
    w(f"{D}/{MOD}/recipe/milling/{it}.json", {
        "type": "create:milling",
        "ingredients": [{"item": f"{MOD}:{it}"}],
        "processing_time": 200,
        "results": ([{"id": nugget, "count": 6}, {"id": nugget, "count": 6, "chance": 0.5}] if nugget
                    else [{"id": result, "count": 2}])})

    # Worldgen: deposits are no longer per-mineral features. One cluster feature reads the per-biome table in
    # config/oredeposits-worldgen.json; bottomless deposits come from the ore trench structure and lava pools.

# Drill blockstate and models: see tools/gen_textures.py.
w(f"{D}/{MOD}/loot_table/blocks/deposit_drill.json", {"type": "minecraft:block", "pools": [{
    "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:deposit_drill"}],
    "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
# Drill recipes (0.8.0): the shaped recipe makes the Incomplete Drill (no bit). A Diamond Drill Bit is either
# used on the placed Incomplete Drill, or crafted together with it here, giving a drill with a full 8/8 bit.
w(f"{D}/{MOD}/recipe/incomplete_drill.json", {
    "type": "minecraft:crafting_shaped", "category": "misc",
    "pattern": ["SCS", "PBP", "SSS"],
    "key": {"S": {"item": "create:copper_sheet"}, "C": {"item": "create:copper_casing"},
            "P": {"item": "create:fluid_pipe"}, "B": {"item": f"{MOD}:drill_core"}},
    "result": {"id": f"{MOD}:incomplete_drill", "count": 1}})
w(f"{D}/{MOD}/recipe/deposit_drill.json", {
    "type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [{"item": f"{MOD}:incomplete_drill"}, {"item": f"{MOD}:diamond_drill_bit"}],
    "result": {"id": f"{MOD}:deposit_drill", "count": 1}})
w(f"{D}/{MOD}/loot_table/blocks/incomplete_drill.json", {"type": "minecraft:block", "pools": [{
    "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:incomplete_drill"}],
    "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
lang[f"block.{MOD}.incomplete_drill"] = "Incomplete Drill"


def seq(item, ingredient, loops, results, steps):
    inc = {"item": f"{MOD}:incomplete_{item}"}
    out = [{"id": f"{MOD}:incomplete_{item}"}]
    seq_steps = []
    for st in steps:
        if st == "cut":
            seq_steps.append({"type": "create:cutting", "ingredients": [inc], "results": out, "processing_time": 50})
        elif st == "press":
            seq_steps.append({"type": "create:pressing", "ingredients": [inc], "results": out})
        else:  # spout a fluid
            seq_steps.append({"type": "create:filling", "ingredients": [inc, {"type": "neoforge:single", "amount": 250,
                              "fluid": f"minecraft:{st}"}], "results": out})
    w(f"{D}/{MOD}/recipe/sequenced_assembly/{item}.json", {
        "type": "create:sequenced_assembly", "ingredient": ingredient, "loops": loops,
        "results": results, "sequence": seq_steps, "transitional_item": {"id": f"{MOD}:incomplete_{item}"}})


# Drill Core (was Bore Mechanism): [saw, spout lava, spout water, press] x3 on a copper sheet. Lava + water make the
# obsidian face. Salvage is what that process would leave behind.
seq("drill_core", {"item": "create:copper_sheet"}, 3,
    [{"id": f"{MOD}:drill_core", "chance": 80.0}, {"id": "create:copper_nugget", "chance": 8.0},
     {"id": "create:powdered_obsidian", "chance": 6.0}, {"id": "create:copper_sheet", "chance": 4.0},
     {"id": "minecraft:cobblestone", "chance": 2.0}],
    ["cut", "lava", "water", "press"])
# Diamond Drill Bit: press, then cut twice. One pass, always succeeds, no salvage.
seq("diamond_drill_bit", {"item": "minecraft:diamond"}, 1,
    [{"id": f"{MOD}:diamond_drill_bit", "chance": 100.0}], ["press", "cut", "cut"])
for old in ("bore_mechanism",):
    p = f"{D}/{MOD}/recipe/sequenced_assembly/{old}.json"
    if os.path.exists(p):
        os.remove(p)
lang[f"item.{MOD}.drill_core"] = "Drill Core"
lang[f"item.{MOD}.incomplete_drill_core"] = "Incomplete Drill Core"
lang[f"item.{MOD}.diamond_drill_bit"] = "Diamond Drill Bit"
lang[f"item.{MOD}.deposit_scanner"] = "Deposit Scanner"
lang.update({
    f"{MOD}.scanner.tooltip.1": "Right-click to open a radar of the 3x3 chunks around you.",
    f"{MOD}.scanner.tooltip.2": "Each dot is a deposit, coloured by its size.",
    f"{MOD}.scanner.title": "Deposit Scanner",
    f"{MOD}.scanner.scan_deg": "SCAN DEG: %s\u00b0",
    f"{MOD}.scanner.targets": "TARGETS: %s",
    f"{MOD}.scanner.range": "RANGE: %s m",
    f"{MOD}.scanner.nearest": "NEAREST: %s m, y %s",
    f"{MOD}.scanner.none": "NO DEPOSITS IN RANGE",
    f"{MOD}.scanner.scanning": "SCANNING...",
    f"{MOD}.scanner.dot.deposit": "%s deposit",
    f"{MOD}.scanner.dot.bottomless": "Bottomless deposit",
    f"{MOD}.scanner.dot.where": "%s m away, y %s (%s)",
    f"{MOD}.scanner.dot.above": "%s above you",
    f"{MOD}.scanner.dot.below": "%s below you",
    f"{MOD}.scanner.dot.level": "at your level",
    f"{MOD}.scanner.legend.bottomless": "Bottomless",
})
# Deposit Scanner: electron tube on top, brass sheets around a compass, another brass sheet below.
w(f"{D}/{MOD}/recipe/deposit_scanner.json", {
    "type": "minecraft:crafting_shaped", "category": "equipment",
    "pattern": [" E ", "BCB", " B "],
    "key": {"E": {"item": "create:electron_tube"}, "B": {"item": "create:brass_sheet"}, "C": {"item": "minecraft:compass"}},
    "result": {"id": f"{MOD}:deposit_scanner", "count": 1}})
lang[f"item.{MOD}.incomplete_diamond_drill_bit"] = "Incomplete Diamond Drill Bit"

w(f"{A}/lang/en_us.json", dict(sorted(lang.items())))

# Tags: mining, and keep deposits out of contraptions, Create drills and Aeronautics/Simulated assembly.
w(f"{D}/minecraft/tags/block/mineable/pickaxe.json", {"replace": False, "values": deposit_blocks + [f"{MOD}:deposit_drill", f"{MOD}:incomplete_drill"] + [f"{MOD}:{m}_rich_cobblestone" for m in MINERALS]})
w(f"{D}/minecraft/tags/block/needs_stone_tool.json", {"replace": False, "values": deposit_blocks})
for path in ["create/tags/block/non_movable.json", "create/tags/block/non_breakable.json", "simulated/tags/block/non_movable.json"]:
    w(f"{D}/{path}", {"replace": False, "values": [{"id": b, "required": False} for b in deposit_blocks]})
w(f"{D}/{MOD}/tags/block/deposits.json", {"replace": False, "values": deposit_blocks})
w(f"{D}/{MOD}/tags/item/rich_cobblestone.json", {"replace": False, "values": [f"{MOD}:{m}_rich_cobblestone" for m in MINERALS]})
print("generated", len(deposit_blocks), "deposit blocks")
