"""Textures and models for Ore Deposits (art pass 3).

Style rules (DarkSlime, 2026-11-27): deposits must look like the real 1.21.1 ore blocks, the rich cobblestone like
the real 1.21.1 cobblestone, and the drill body like Create's own casings. So the models *reference* the game's own
textures (minecraft:block/iron_ore, create:block/copper_casing, ...) and only add our own pixels on top:

- deposits: the vanilla/Create ore texture, plus a cutout overlay of extra ore clusters drawn in that ore's palette,
  so a deposit reads as "the ore, but richer". Bottomless deposits use the deepslate ore with a denser overlay.
- rich cobblestone: minecraft:block/cobblestone plus a cutout overlay of small ore flecks.
- deposit drill: Create's andesite or copper casing on the body, our own iron bit as the spinning head partial.

Nothing from Minecraft or Create is copied into the mod. The reference textures are only read at generation time
(to keep our clusters off the existing ore pixels), from a folder with the 1.21.1 client jar's and Create 6.0.10
jar's assets extracted into it (assets/minecraft/..., assets/create/...).

Usage: python3 tools/gen_textures.py <mod root> <reference assets folder>
"""
import json, os, sys
import numpy as np
from PIL import Image

ROOT, REF = sys.argv[1], sys.argv[2]
MOD = "oredeposits"
A = f"{ROOT}/src/main/resources/assets/{MOD}"
N = 16
DIRS = ("north", "south", "east", "west", "up", "down")


def save(arr, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGBA").save(path)


def wjson(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2); f.write("\n")


def ref(rl):
    ns, p = rl.split(":")
    return np.array(Image.open(f"{REF}/assets/{ns}/textures/{p}.png").convert("RGBA"))[:N, :N].astype(float)


# ------------------------------------------------------------------ ore clusters
BLOBS = [  # vanilla-ore-sized clusters
    [".#", "##", "#."], ["##.", ".##"], ["#.", "##", ".#"], [".##", "##.", ".#."], ["##", "##"],
    ["#..", "###", ".#."], [".#.", "##.", ".##"], [".##", "###", "#.."],
]


def cells_of(shape):
    return [(x, y) for y, row in enumerate(shape) for x, ch in enumerate(row) if ch == "#"]


def place_clusters(img, rng, palettes, count, used, contact):
    """Shaded clusters with tile wrap, lit from the top-left like vanilla ores.
    palettes: list of (highlight, light, mid, shadow); contact: colour of the dark pixel under/right of a cluster."""
    placed, tries = 0, 0
    while placed < count and tries < 2000:
        tries += 1
        cells = cells_of(BLOBS[rng.integers(len(BLOBS))])
        ox, oy = int(rng.integers(N)), int(rng.integers(N))
        pts = {((ox + x) % N, (oy + y) % N) for x, y in cells}
        grow = {((px + dx) % N, (py + dy) % N) for px, py in pts for dx in (-1, 0, 1) for dy in (-1, 0, 1)}
        if grow & used:
            continue
        hi, li, mid, sh = palettes[placed % len(palettes)]
        local = set(cells)
        for x, y in cells:
            up, left = (x, y - 1) in local, (x - 1, y) in local
            down, right = (x, y + 1) in local, (x + 1, y) in local
            c = hi if (not up and not left) else li if (not up or not left) else sh if (not down or not right) else mid
            px, py = (ox + x) % N, (oy + y) % N
            img[py, px] = (*c, 255)
        for x, y in cells:
            for dx, dy in ((1, 0), (0, 1)):
                if (x + dx, y + dy) not in local and rng.random() < 0.7:
                    qx, qy = (ox + x + dx) % N, (oy + y + dy) % N
                    if img[qy, qx, 3] == 0:
                        img[qy, qx] = (*contact, 255)
        used |= grow
        placed += 1
    return placed


# Palettes are colours sampled from the real ore textures, so the extra clusters match the ore they sit on.
STONE_PAL = {(104, 104, 104), (116, 116, 116), (127, 127, 127), (143, 143, 143)}
DEEP_PAL = {(47, 47, 55), (61, 61, 67), (81, 81, 81), (100, 100, 100), (121, 121, 121)}
MINERALS = {
    "iron": dict(base="minecraft:block/iron_ore", deep="minecraft:block/deepslate_iron_ore",
                 pal=[((226, 192, 170), (216, 175, 147), (175, 142, 119), (136, 116, 85))]),
    "copper": dict(base="minecraft:block/copper_ore", deep="minecraft:block/deepslate_copper_ore",
                   pal=[((243, 130, 104), (224, 115, 77), (193, 103, 70), (129, 128, 88)),
                        ((79, 186, 152), (89, 149, 129), (58, 118, 99), (58, 104, 90))]),
    "gold": dict(base="minecraft:block/gold_ore", deep="minecraft:block/deepslate_gold_ore",
                 pal=[((255, 255, 181), (252, 238, 75), (235, 157, 14), (156, 112, 32))]),
    "zinc": dict(base="create:block/zinc_ore", deep="create:block/deepslate_zinc_ore",
                 pal=[((224, 224, 218), (209, 236, 215), (150, 184, 158), (95, 132, 120))]),
    # Andesite has no ore block: stone/deepslate with chunks in andesite's own colours.
    "andesite": dict(base="minecraft:block/stone", deep="minecraft:block/deepslate",
                     pal=[((206, 206, 200), (182, 184, 172), (160, 160, 160), (124, 124, 128))], extra=2),
    # Nether quartz in overworld rock: stone/deepslate with quartz in the nether ore's colours.
    "quartz": dict(base="minecraft:block/stone", deep="minecraft:block/deepslate",
                   pal=[((247, 243, 237), (233, 225, 214), (208, 190, 175), (160, 132, 120))], extra=2),
    "redstone": dict(base="minecraft:block/redstone_ore", deep="minecraft:block/deepslate_redstone_ore",
                     pal=[((255, 140, 120), (255, 30, 20), (190, 8, 2), (112, 8, 4))]),
}
SEED = {m: i * 101 + 7 for i, m in enumerate(MINERALS)}


def occupied(base_rl, host):
    """Pixels of the reference ore that are not plain host rock (its own ore clusters), so we avoid them."""
    t = ref(base_rl)
    return {(x, y) for y in range(N) for x in range(N) if tuple(int(v) for v in t[y, x, :3]) not in host}


def ore_overlay(m, d, deep):
    rng = np.random.default_rng(SEED[m] + (50 if deep else 0))
    img = np.zeros((N, N, 4))
    used = occupied(d["deep"] if deep else d["base"], DEEP_PAL if deep else STONE_PAL)
    contact = (47, 47, 55) if deep else (92, 92, 92)
    place_clusters(img, rng, d["pal"], (6 if deep else 3) + d.get("extra", 0), used, contact)
    return img


def andesite_cobble_overlay():
    """Andesite-rich cobblestone sits on minecraft:block/andesite instead of cobblestone, so it reads as a different
    rock at a glance. Our overlay breaks the andesite into rounded stones (own layout, tileable) with dark mortar,
    lit/shaded rims and a few bright feldspar flecks."""
    rng = np.random.default_rng(777)
    seeds = [(3, 3), (11, 2), (7, 8), (14, 9), (2, 12), (10, 14)]
    seeds = [(x + rng.uniform(-0.3, 0.3), y + rng.uniform(-0.3, 0.3)) for x, y in seeds]
    mortar, shade, lit, fleck = (96, 96, 102), (122, 122, 126), (184, 186, 176), (214, 216, 206)

    def wd(a, b):
        d = abs(a - b); return min(d, N - d)
    img = np.zeros((N, N, 4))
    for y in range(N):
        for x in range(N):
            ds = sorted(((wd(x + 0.5, sx) ** 2 + wd(y + 0.5, sy) ** 2) ** 0.5, i) for i, (sx, sy) in enumerate(seeds))
            edge = ds[1][0] - ds[0][0]
            sx, sy = seeds[ds[0][1]]
            dx = (x + 0.5 - sx + N / 2) % N - N / 2; dy = (y + 0.5 - sy + N / 2) % N - N / 2
            if edge < 0.5:
                img[y, x] = (*mortar, 255)
            elif edge < 1.2 and (dx > 0.5 or dy > 0.5):
                img[y, x] = (*shade, 255)
            elif edge < 1.6 and dx < -0.5 and dy < -0.5:
                img[y, x] = (*lit, 255)
    placed = 0
    while placed < 5:
        x, y = int(rng.integers(N)), int(rng.integers(N))
        if img[y, x, 3] == 0 and img[y, (x + 1) % N, 3] == 0:
            img[y, x] = (*fleck, 255); img[y, (x + 1) % N] = (*lit, 255); placed += 1
    return img


def cobble_overlay(m, d):
    """Small ore flecks on the faces of the cobblestones (never on the mortar)."""
    rng = np.random.default_rng(SEED[m] + 900)
    t = ref("minecraft:block/cobblestone")
    img = np.zeros((N, N, 4))
    face = {(x, y) for y in range(N) for x in range(N) if t[y, x, 0] >= 136}
    shapes = [[(0, 0), (1, 0)], [(0, 0), (0, 1)], [(0, 0), (1, 0), (1, 1)], [(1, 0), (0, 1), (1, 1)]]
    used, placed, tries = set(), 0, 0
    while placed < 6 and tries < 2000:
        tries += 1
        x, y = int(rng.integers(N)), int(rng.integers(N))
        pts = [((x + a) % N, (y + b) % N) for a, b in shapes[int(rng.integers(len(shapes)))]]
        if not all(p in face and p not in used for p in pts):
            continue
        hi, li, mid, sh = d["pal"][placed % len(d["pal"])]
        for j, (px, py) in enumerate(pts):
            img[py, px] = (*(hi if j == 0 else li if j == 1 else mid), 255)
        bx, by = pts[-1]
        q = ((bx + 1) % N, (by + 1) % N)
        if q not in pts:
            img[q[1], q[0]] = (*sh, 255)
        used |= {(px + a, py + b) for px, py in pts for a in (-1, 0, 1) for b in (-1, 0, 1)}
        placed += 1
    return img


def layered_cube(base_rl, overlay_rl):
    """cube_all of the reference texture with our cutout overlay on the same faces (how vanilla grass does it)."""
    full = [0, 0, 16, 16]
    return {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
            "textures": {"particle": base_rl, "base": base_rl, "overlay": overlay_rl},
            "elements": [{"from": [0, 0, 0], "to": [16, 16, 16],
                          "faces": {d: {"uv": full, "texture": t, "cullface": d} for d in DIRS}}
                         for t in ("#base", "#overlay")]}


# Host rocks for bottomless deposits: trench floors (tuff), cave lava lakes (blackstone), the bedrock layer.
BOTTOMLESS_PALETTES = {"tuff": "minecraft:block/tuff", "blackstone": "minecraft:block/blackstone",
                       "bedrock": "minecraft:block/bedrock"}


def write_deposits():
    for m, d in MINERALS.items():
        for deep in (False, True):
            name = f"{'bottomless_' if deep else ''}{m}_deposit"
            save(ore_overlay(m, d, deep), f"{A}/textures/block/{name}_overlay.png")
            wjson(f"{A}/models/block/{name}.json",
                  layered_cube(d["deep"] if deep else d["base"], f"{MOD}:block/{name}_overlay"))
            old = f"{A}/textures/block/{name}.png"
            if os.path.exists(old):
                os.remove(old)
        # Bottomless palettes (0.8.0): same ore overlay on other host rocks. deepslate is the default (old worlds).
        bl = f"bottomless_{m}_deposit"
        variants = {"palette=deepslate": {"model": f"{MOD}:block/{bl}"}}
        for pal, base in BOTTOMLESS_PALETTES.items():
            wjson(f"{A}/models/block/{bl}_{pal}.json", layered_cube(base, f"{MOD}:block/{bl}_overlay"))
            variants[f"palette={pal}"] = {"model": f"{MOD}:block/{bl}_{pal}"}
        wjson(f"{A}/blockstates/{bl}.json", {"variants": variants})
        c = f"{m}_rich_cobblestone"
        save(andesite_cobble_overlay() if m == "andesite" else cobble_overlay(m, d), f"{A}/textures/block/{c}_overlay.png")
        wjson(f"{A}/blockstates/{c}.json", {"variants": {"": {"model": f"{MOD}:block/{c}"}}})
        cbase = "minecraft:block/andesite" if m == "andesite" else "minecraft:block/cobblestone"
        wjson(f"{A}/models/block/{c}.json", layered_cube(cbase, f"{MOD}:block/{c}_overlay"))
        wjson(f"{A}/models/item/{c}.json", {"parent": f"{MOD}:block/{c}"})
        for old in (f"{A}/textures/block/{c}.png", f"{A}/textures/item/{c}.png"):
            if os.path.exists(old):
                os.remove(old)


# ------------------------------------------------------------------ drill
STEEL = [(40, 42, 48), (58, 61, 68), (78, 82, 90), (100, 104, 112), (124, 128, 136), (150, 154, 160), (182, 186, 190)]
COPPER = [(92, 44, 28), (128, 64, 40), (164, 88, 54), (196, 114, 70), (226, 146, 96), (246, 186, 140)]


def drill_head_tex():
    """Iron bit with spiral flutes; rows 12-15 are the tooth tips."""
    img = np.zeros((N, N, 4)); img[..., 3] = 255
    for y in range(N):
        for x in range(N):
            img[y, x, :3] = (STEEL[6], STEEL[5], STEEL[4], STEEL[3], STEEL[2], STEEL[3])[(x + y) % 6]
    img[0, :, :3] = STEEL[6]
    img[12:16, :, :3] = STEEL[2]
    img[12, :, :3] = (220, 224, 228); img[13, :, :3] = (186, 190, 196)
    return img


def socket_tex():
    """Cutout overlay for the back face: the hole the input shaft goes into."""
    img = np.zeros((N, N, 4))
    img[5:11, 5:11] = (30, 30, 34, 255)
    img[5, 5:11] = img[5:11, 5] = (20, 20, 22, 255)
    return img


def face(uv, tex, cull=None, rot=None):
    f = {"uv": uv, "texture": tex}
    if cull:
        f["cullface"] = cull
    if rot:
        f["rotation"] = rot
    return f


def housing():
    """Body points UP (head side = +Y), 10px tall like Create's drill. The 10px sides are built from three bands
    of the 16px casing texture (bottom frame, middle, top frame), so the casing's frame shows unsquashed."""
    els = []
    for (y0, y1, v0, v1) in ((0, 2, 14, 16), (2, 8, 5, 11), (8, 10, 0, 2)):
        fs = {d: face([0, v0, 16, v1], "#casing", d) for d in ("north", "south", "east", "west")}
        if y0 == 0:
            fs["down"] = face([0, 0, 16, 16], "#casing", "down")
        if y1 == 10:
            fs["up"] = face([0, 0, 16, 16], "#casing")
        els.append({"from": [0, y0, 0], "to": [16, y1, 16], "faces": fs})
    # shaft socket drawn over the back face
    els.append({"from": [0, 0, 0], "to": [16, 2, 16], "faces": {"down": face([0, 0, 16, 16], "#socket", "down")}})
    # bearing collar the head spins on
    els.append({"from": [3, 10, 3], "to": [13, 12, 13], "faces": {
        **{d: face([3, 0, 13, 2], "#casing") for d in ("north", "south", "east", "west")},
        "up": face([3, 3, 13, 13], "#casing")}})
    return els


def head_south():
    """Drill head partial, pointing SOUTH (+Z) like Create's partials expect. Sits on the collar (z 12).
    Built the way Create's own mechanical drill head is: steel parts use the vanilla anvil texture (as Create does),
    a 45-degree-turned stepped cone with four cutting fins around it, and a diamond tip, because the rig is made
    with a Diamond Drill Bit. Reaches 4px into the block in front, like Create's drill head."""
    S, D, X = "#steel", "#tip", "#axis"

    def box(frm, to, tex, uv_side, uv_end, rot=None, back=True):
        fs = {d: face(uv_side, tex) for d in ("east", "west", "up", "down")}
        fs["south"] = face(uv_end, tex)
        if back:
            fs["north"] = face(uv_end, tex)
        el = {"from": frm, "to": to, "faces": fs}
        if rot is not None:
            el["rotation"] = {"angle": rot, "axis": "z", "origin": [8, 8, 8]}
        return el
    els = [
        box([6, 6, 12], [10, 10, 13], X, [6, 0, 10, 1], [6, 6, 10, 10]),                       # shaft stub
        box([4.5, 4.5, 12.5], [11.5, 11.5, 14], S, [0, 0, 7, 1.5], [4.5, 4.5, 11.5, 11.5], 45),   # base plate
        box([5.5, 5.5, 14], [10.5, 10.5, 16], S, [0, 2, 5, 4], [1, 2, 6, 7], 45),                # steel body
        box([6, 6, 16], [10, 10, 17.5], D, [0, 0, 4, 1.5], [0, 0, 4, 4], 22.5),                  # diamond tip
        box([6.5, 6.5, 17.5], [9.5, 9.5, 19], D, [4, 0, 7, 1.5], [4, 4, 7, 7], 45),
        box([7, 7, 19], [9, 9, 20], D, [8, 0, 10, 1], [8, 8, 10, 10], 22.5),
    ]
    # four cutting fins, turned like Create's
    for frm, to in (([6.5, 3, 13], [9.5, 4.5, 16]), ([6.5, 11.5, 13], [9.5, 13, 16]),
                    ([3, 6.5, 13], [4.5, 9.5, 16]), ([11.5, 6.5, 13], [13, 9.5, 16])):
        w_, h_ = to[0] - frm[0], to[1] - frm[1]
        els.append(box(frm, to, S, [0, 8, 3, 9.5], [0, 8, w_, 8 + h_], -45))
    return els


def south_to_up(el):
    """Rotate an element so +Z becomes +Y (for the item model, which shows the head on top)."""
    (x0, y0, z0), (x1, y1, z1) = el["from"], el["to"]
    remap = {"south": "up", "north": "down", "up": "north", "down": "south", "east": "east", "west": "west"}
    out = {"from": [x0, z0, 16 - y1], "to": [x1, z1, 16 - y0],
           "faces": {remap[k]: v for k, v in el["faces"].items()}}
    if "rotation" in el:
        r = el["rotation"]
        out["rotation"] = {"angle": -r["angle"], "axis": "y", "origin": [8, 8, 8]}
    return out


CASINGS = {"copper": "create:block/copper_casing"}  # DarkSlime picked copper (2026-11-27); andesite was the other option
DRILL_CASING = "copper"


def write_drill():
    head_rl = f"{MOD}:block/deposit_drill/head"
    head_tex = {"steel": "minecraft:block/anvil", "tip": "minecraft:block/diamond_block", "axis": "create:block/axis"}
    sock_rl = f"{MOD}:block/deposit_drill/socket"
    p = f"{A}/textures/block/deposit_drill/head.png"  # old hand-drawn bit texture, replaced by Create-style parts
    if os.path.exists(p):
        os.remove(p)
    save(socket_tex(), f"{A}/textures/block/deposit_drill/socket.png")
    for old in ("side", "front", "back"):
        p = f"{A}/textures/block/deposit_drill/{old}.png"
        if os.path.exists(p):
            os.remove(p)
    for f in ("block.json", "item.json", "block_andesite.json", "item_andesite.json"):  # superseded models
        p = f"{A}/models/block/deposit_drill/{f}"
        if os.path.exists(p):
            os.remove(p)
    wjson(f"{A}/models/block/deposit_drill/head.json",
          {"textures": {"particle": "minecraft:block/anvil", **head_tex}, "elements": head_south()})
    for kind, casing in CASINGS.items():
        tex = {"particle": casing, "casing": casing, "socket": sock_rl}
        wjson(f"{A}/models/block/deposit_drill/block_{kind}.json",
              {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": tex,
               "elements": housing()})
        wjson(f"{A}/models/block/deposit_drill/item_{kind}.json",
              {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
               "textures": {**tex, **head_tex},
               "elements": housing() + [south_to_up(e) for e in head_south()]})
    wjson(f"{A}/models/item/deposit_drill.json", {"parent": f"{MOD}:block/deposit_drill/item_{DRILL_CASING}"})
    # Incomplete Drill (0.8.0): the same copper body with no bit; a Diamond Drill Bit is applied to it in world.
    wjson(f"{A}/models/item/incomplete_drill.json", {"parent": f"{MOD}:block/deposit_drill/block_{DRILL_CASING}"})
    wjson(f"{A}/blockstates/incomplete_drill.json", {"variants": {
        f"facing={f}": {"model": f"{MOD}:block/deposit_drill/block_{DRILL_CASING}", **r} for f, r in {
            "up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
            "east": {"x": 90, "y": 90}, "west": {"x": 90, "y": 270}}.items()}})
    rot = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
           "east": {"x": 90, "y": 90}, "west": {"x": 90, "y": 270}}
    # Lava vents: shown while powered (light 1..15, set by the block from its RPM), full-bright and animated.
    save(lava_vent_frames(), f"{A}/textures/block/deposit_drill/lava_vent.png")
    with open(f"{A}/textures/block/deposit_drill/lava_vent.png.mcmeta", "w") as fh:
        json.dump({"animation": {"frametime": 3, "interpolate": True}}, fh, indent=2); fh.write("\n")
    vent = f"{MOD}:block/deposit_drill/lava_vent"
    e = 0.01  # a hair outside the casing so the vents never z-fight with it
    wjson(f"{A}/models/block/deposit_drill/lava_vents.json", {
        "render_type": "minecraft:cutout", "ambientocclusion": False,
        "textures": {"particle": vent, "vent": vent},
        "elements": [{"from": [-e, 2, -e], "to": [16 + e, 8, 16 + e], "shade": False,
                      "neoforge_data": {"block_light": 15, "sky_light": 15},
                      "faces": {d: face([0, 5, 16, 11], "#vent", d) for d in ("north", "south", "east", "west")}}]})
    lit = "|".join(str(i) for i in range(1, 16))
    parts = []
    for f, r in rot.items():
        parts.append({"when": {"facing": f}, "apply": {"model": f"{MOD}:block/deposit_drill/block_{DRILL_CASING}", **r}})
        parts.append({"when": {"facing": f, "light": lit}, "apply": {"model": f"{MOD}:block/deposit_drill/lava_vents", **r}})
    wjson(f"{A}/blockstates/deposit_drill.json", {"multipart": parts})


def lava_vent_frames(frames=16):
    """Two glowing slits across the casing's middle panel (texture rows 6-7 and 9-10, cols 3-12), lava flowing
    sideways. Colours are the vanilla lava palette. Everything else is transparent."""
    lava = [(199, 52, 5), (207, 70, 9), (215, 94, 18), (223, 124, 36), (231, 158, 58), (240, 196, 90), (252, 230, 140)]
    rim = (40, 22, 16)
    img = np.zeros((N * frames, N, 4))
    for t in range(frames):
        for y0 in (6, 9):
            for x in range(3, 13):
                for dy in (-1, 2):  # dark lip above and below each slit
                    img[t * N + y0 + dy, x] = (*rim, 255)
            for y in (y0, y0 + 1):
                img[t * N + y, 3] = img[t * N + y, 12] = (*rim, 255)
                for x in range(4, 12):
                    ph = 2 * np.pi * (x / 8 - t / frames) + (1.7 if y0 == 9 else 0)
                    v = 0.5 + 0.35 * np.sin(ph) + 0.15 * np.sin(3 * ph + y)
                    k = int(np.clip(v, 0, 0.999) * (len(lava) - 1)) + (1 if y == y0 else 0)
                    img[t * N + y, x] = (*lava[min(k, len(lava) - 1)], 255)
    return img


# ------------------------------------------------------------------ bore mechanism items
# Composition follows Create's mechanism items: a flat disc seen at an angle, bright rim, a detailed face, the
# disc's thickness along the bottom and a shaft stub at the lower right. Ours is copper with an obsidian face and
# glowing lava channels around a copper hub, because the recipe spouts lava onto it. Obsidian and lava colours are
# sampled from the vanilla textures. The incomplete one has the obsidian face set but no lava and no hub yet.
BORE_PAL = {
    "O": (110, 52, 30), "U": (70, 32, 20),                         # outline (lit side / shadow side)
    "H": (255, 214, 176), "R": (246, 176, 126),                    # rim
    "C": (214, 126, 78), "D": (160, 84, 52),                       # copper body
    "K": (6, 3, 11), "k": (16, 12, 28), "p": (39, 30, 61), "P": (59, 39, 84),   # obsidian
    "L": (252, 220, 120), "l": (231, 158, 58), "m": (215, 94, 18), "n": (199, 52, 5),  # lava
    "1": (46, 48, 50), "2": (88, 90, 92), "3": (128, 130, 134), "4": (176, 178, 182), "5": (214, 216, 218),
}
BORE = [
    "................",
    "................",
    "......OOOOOO....",
    "....OOHHHHRRO...",
    "...OHkpPkkPRCO..",
    "..OHkPmllmkPRCO.",
    ".OHkpmnLLnmpkRO.",
    ".OHpmLHCCDLmkRO.",
    ".OHkmLCCDDLm111.",
    ".ORkpnmllmn14321",
    ".ORpkkmnnmk15321",
    ".UDHHHRRRRR14321",
    "..UCCCCCDDD13221",
    "...UCCDDDDDU111.",
    "....UUUUUUUU....",
    "................",
]
# incomplete: lava channels and hub not fitted yet, so the face is bare obsidian with an empty socket
UNFINISHED = {"L": "p", "l": "k", "m": "k", "n": "p", "H": "K", "C": "K", "D": "K"}


def bore_mechanism(complete=True):
    img = np.zeros((N, N, 4))
    for y, row in enumerate(BORE):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            # only the face (rows 4-10, inside the rim) changes for the incomplete version
            face = 4 <= y <= 10 and ch in UNFINISHED and 3 <= x <= 11 and row[x - 1] not in "O."
            if not complete and face and not (ch == "H" and x <= 3):
                ch = UNFINISHED[ch]
            img[y, x] = (*BORE_PAL[ch], 255)
    return img


def write_bore():
    for old in ("bore_mechanism", "incomplete_bore_mechanism"):  # renamed to Drill Core in 0.7.0
        for p in (f"{A}/textures/item/{old}.png", f"{A}/models/item/{old}.json"):
            if os.path.exists(p):
                os.remove(p)
    for name, complete in (("drill_core", True), ("incomplete_drill_core", False)):
        save(bore_mechanism(complete), f"{A}/textures/item/{name}.png")
        wjson(f"{A}/models/item/{name}.json",
              {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{name}"}})


# ------------------------------------------------------------------ diamond drill bit items
# A fluted diamond cone on a short steel shank, held like a vanilla tool (shank bottom-left, tip top-right).
# Diamond colours are vanilla's diamond block palette; steel is the anvil palette Create's drill head uses.
DIA = [(10, 64, 66), (14, 150, 160), (21, 194, 198), (61, 224, 229), (112, 251, 240), (213, 255, 246), (255, 255, 255)]
STEEL_BIT = [(34, 34, 36), (56, 56, 56), (82, 82, 82), (120, 120, 122), (168, 168, 170)]


def drill_bit(complete=True):
    import math
    img = np.zeros((N, N, 4))
    bx, by, tx, ty = 5.0, 10.0, 14.2, 0.8           # cone base centre and tip
    L = math.hypot(tx - bx, ty - by)
    ux, uy = (tx - bx) / L, (ty - by) / L             # axis
    vx, vy = -uy, ux                                  # perpendicular (points up-left = lit side)
    inside = np.zeros((N, N), int)                    # 0 empty, 1 shank, 2 collar, 3 diamond
    shade = np.zeros((N, N))
    for y in range(N):
        for x in range(N):
            px, py = x + 0.5 - bx, y + 0.5 - by
            t, d = px * ux + py * uy, px * vx + py * vy
            if complete:
                r = 3.4 * (1 - t / L) if 0 <= t <= L else -1
            else:
                r = 3.0 if 0 <= t <= L * 0.7 else -1          # uncut blank: a pressed diamond rod
            if r > 0 and abs(d) <= r:
                inside[y, x] = 3
                if complete:
                    band = (t * 0.9 - d * 0.9) % 3.0          # twisted flutes
                    shade[y, x] = 0.25 + 0.5 * (d / max(r, 0.5)) * 0.5 + (0.35 if band < 1.0 else -0.05 if band < 2 else -0.3)
                else:
                    shade[y, x] = 0.45 + 0.35 * (d / r)
            elif -1.4 <= t < 0 and abs(d) <= 3.6:
                inside[y, x] = 2
                shade[y, x] = 0.5 + 0.3 * d / 3.6
            elif -5.6 <= t < -1.4 and abs(d) <= 1.3:
                inside[y, x] = 1
                shade[y, x] = 0.5 + 0.35 * d / 1.3
    for y in range(N):
        for x in range(N):
            k = inside[y, x]
            if k == 3:
                pal = DIA[1:]
            elif k:
                pal = STEEL_BIT[1:]
            else:
                if any(0 <= x + dx < N and 0 <= y + dy < N and inside[y + dy, x + dx]
                       for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    nb = max(inside[min(N - 1, max(0, y + dy)), min(N - 1, max(0, x + dx))]
                             for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                    img[y, x] = (*(DIA[0] if nb == 3 else STEEL_BIT[0]), 255)
                continue
            i = int(np.clip(shade[y, x], 0, 0.999) * len(pal))
            img[y, x] = (*pal[i], 255)
    return img


def write_drill_bit():
    for name, complete in (("diamond_drill_bit", True), ("incomplete_diamond_drill_bit", False)):
        save(drill_bit(complete), f"{A}/textures/item/{name}.png")
        wjson(f"{A}/models/item/{name}.json",
              {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/{name}"}})


def scanner():
    """Prospector's Radar: a brass handheld with a green radar screen, chunk grid, sweep and coloured blips."""
    img = np.zeros((N, N, 4))
    BR = [(92, 58, 28), (150, 101, 46), (201, 147, 66), (236, 196, 106)]  # brass, dark to light
    for y in range(2, 15):
        for x in range(2, 14):
            edge = x in (2, 13) or y in (2, 14)
            img[y, x] = (*(BR[0] if edge else BR[2 if (x + y) % 5 else 3]), 255)
    for y in range(3, 14):                  # bevel
        img[y, 3] = (*BR[3], 255); img[y, 12] = (*BR[1], 255)
    for x in range(3, 13):
        img[3, x] = (*BR[3], 255); img[13, x] = (*BR[1], 255)
    img[0:2, 11] = (*BR[0], 255); img[0, 11] = (230, 60, 50, 255)  # antenna with a red tip
    for y in range(4, 11):                  # screen
        for x in range(4, 12):
            img[y, x] = (14, 46, 24, 255)
    for i in range(4, 12):                  # chunk grid
        img[7, i] = (30, 92, 48, 255)
        img[i if i < 11 else 10, 8] = (30, 92, 48, 255)
    for d in range(3):                      # sweep
        img[7 - d, 8 + d] = (90, 230, 120, 255)
    img[5, 5] = (90, 220, 90, 255); img[9, 10] = (250, 200, 60, 255); img[5, 10] = (240, 70, 60, 255)
    img[11, 5] = (60, 170, 70, 255); img[11, 10] = (180, 60, 50, 255)  # buttons
    return img


def write_scanner():
    save(scanner(), f"{A}/textures/item/deposit_scanner.png")
    wjson(f"{A}/models/item/deposit_scanner.json",
          {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/deposit_scanner"}})


def radar_plate():
    """Our pixels over Create: Radars' plate (which the model only references): copper rings around a redstone eye on
    the front, with observer-like corner studs, and a redstone dot on the back."""
    front, back = np.zeros((N, N, 4)), np.zeros((N, N, 4))
    for y in range(N):
        for x in range(N):
            r = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if r < 1.6:
                front[y, x] = (*((255, 90, 70) if x < 8 and y < 8 else (214, 20, 12)), 255)
            elif r < 2.6:
                front[y, x] = (70, 16, 14, 255)
            elif 3.9 <= r < 4.9 or 6.3 <= r < 7.2:
                front[y, x] = (*(COPPER[4] if x + y < 15 else COPPER[2]), 255)
            if r < 2.2:
                back[y, x] = (*((214, 20, 12) if r < 1.2 else (70, 16, 14)), 255)
    for cx in (1, 13):
        for cy in (1, 13):
            for dx in (0, 1):
                for dy in (0, 1):
                    front[cy + dy, cx + dx] = (*((98, 98, 98) if dx + dy < 2 else (52, 52, 52)), 255)
            front[cy, cx] = (196, 32, 24, 255)
    return front, back


def write_radar_plate():
    name = "geophysical_radar_plate"
    front, back = radar_plate()
    save(front, f"{A}/textures/block/{name}_front.png")
    save(back, f"{A}/textures/block/{name}_back.png")
    side = {"uv": [4, 0, 6, 4], "rotation": 270, "texture": "#plate"}
    box = {"from": [0, 4, 0], "to": [16, 12, 16]}
    def rot(r, s, t=None):
        return {"rotation": r, **({"translation": t} if t else {}), "scale": [s] * 3}
    wjson(f"{A}/models/block/{name}.json", {
        "parent": "minecraft:block/block", "render_type": "minecraft:cutout",
        "textures": {"plate": "create_radar:block/radar_plate_block", "particle": "create_radar:block/radar_plate_block",
                     "front": f"{MOD}:block/{name}_front", "back": f"{MOD}:block/{name}_back"},
        "elements": [
            {**box, "faces": {**{d: side for d in DIRS[:4]},
                              "up": {"uv": [0, 0, 4, 4], "rotation": 180, "texture": "#plate"},
                              "down": {"uv": [0, 4, 4, 8], "texture": "#plate"}}},
            {**box, "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#front"},
                              "down": {"uv": [0, 0, 16, 16], "texture": "#back"}}}],
        "display": {"thirdperson_righthand": rot([75, 45, -90], 0.375, [0, 2.5, 0]),
                    "thirdperson_lefthand": rot([75, 45, -90], 0.375, [0, 2.5, 0]),
                    "firstperson_righthand": rot([0, 45, 90], 0.4), "firstperson_lefthand": rot([0, 45, 90], 0.4),
                    "ground": rot([0, 0, 90], 0.25), "gui": rot([30, 135, 90], 0.625), "fixed": rot([0, -90, 90], 0.5)}})
    wjson(f"{A}/models/item/{name}.json", {"parent": f"{MOD}:block/{name}"})
    model = f"{MOD}:block/{name}"
    wjson(f"{A}/blockstates/{name}.json", {"variants": {
        "facing=up": {"model": model}, "facing=down": {"model": model, "x": 180},
        "facing=south": {"model": model, "x": 90}, "facing=west": {"model": model, "x": 90, "y": 90},
        "facing=north": {"model": model, "x": 90, "y": 180}, "facing=east": {"model": model, "x": 90, "y": 270}}})


if __name__ == "__main__":
    write_radar_plate()
    write_scanner()
    write_drill_bit()
    write_deposits()
    write_drill()
    write_bore()
    print("textures and models written; drill casing:", DRILL_CASING)
