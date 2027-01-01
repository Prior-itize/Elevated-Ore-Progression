#!/usr/bin/env python3
"""Writes the Ponder schematics (assets/oredeposits/ponder/*.nbt) and copies the scene text from
ponder/DrillScenes.java into the English lang file (oredeposits.ponder.<scene>.header / text_N).
Run after gen_resources.py, which rewrites en_us.json. No dependencies."""
import gzip, io, json, os, re, struct

ROOT = os.path.join(os.path.dirname(__file__), "..")
RES = os.path.join(ROOT, "src/main/resources/assets/oredeposits")
SRC = os.path.join(ROOT, "src/main/java/io/github/prioritize/oredeposits/ponder/DrillScenes.java")
MOD = "oredeposits"
MINERALS = ["iron", "copper", "gold", "zinc", "andesite", "quartz", "redstone"]

# --- minimal NBT writer ---
def _s(v): b = v.encode(); return struct.pack(">H", len(b)) + b
def tag(t, name, payload): return bytes([t]) + _s(name) + payload
def p_int(v): return struct.pack(">i", v)
def p_str(v): return _s(v)
def p_compound(items): return b"".join(items) + b"\x00"
def p_list(t, payloads): return bytes([t]) + struct.pack(">i", len(payloads)) + b"".join(payloads)
def p_intlist(vals): return p_list(3, [p_int(v) for v in vals])

def write_structure(name, size, blocks):
    """blocks: {(x,y,z): 'ns:id[prop=val,...]'}"""
    palette, out = [], []
    for pos, state in sorted(blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
        if state not in palette:
            palette.append(state)
        out.append(p_compound([tag(9, "pos", p_intlist(list(pos))), tag(3, "state", p_int(palette.index(state)))]))
    pal = []
    for st in palette:
        m = re.match(r"([^\[]+)(?:\[(.*)\])?", st)
        items = [tag(8, "Name", p_str(m.group(1)))]
        if m.group(2):
            props = [tag(8, k, p_str(v)) for k, v in (kv.split("=") for kv in m.group(2).split(","))]
            items.append(tag(10, "Properties", p_compound(props)))
        pal.append(p_compound(items))
    root = tag(10, "", p_compound([
        tag(9, "size", p_intlist(list(size))),
        tag(9, "entities", p_list(10, [])),
        tag(9, "blocks", p_list(10, out)),
        tag(9, "palette", p_list(10, pal)),
        tag(3, "DataVersion", p_int(3955)),
    ]))
    os.makedirs(f"{RES}/ponder", exist_ok=True)
    with gzip.open(f"{RES}/ponder/{name}.nbt", "wb") as f:
        f.write(root)

def base(n=5):
    return {(x, 0, z): ("minecraft:white_concrete" if (x + z) % 2 == 0 else "minecraft:snow_block")
            for x in range(n) for z in range(n)}

S = (5, 5, 5)
b = base()
b.update({(0, 1, 2): "create:mechanical_saw[facing=up]",
          (1, 1, 2): "create:depot", (1, 3, 2): "create:spout",
          (3, 1, 2): "create:depot", (3, 3, 2): "create:spout",
          (4, 1, 2): "create:depot", (4, 3, 2): "create:mechanical_press[facing=north]"})
write_structure("drill_core", S, b)

b = base()
b.update({(1, 1, 2): "create:depot", (1, 3, 2): "create:mechanical_press[facing=north]",
          (3, 1, 2): "create:mechanical_saw[facing=up]"})
write_structure("drill_bit", S, b)

b = base()
b.update({(2, 1, 2): f"{MOD}:incomplete_drill[facing=up]"})
write_structure("drill_assembly", S, b)

b = base()
b.update({(2, 1, 2): f"{MOD}:iron_deposit", (2, 2, 2): f"{MOD}:deposit_drill[facing=down]",
          (2, 3, 2): "create:shaft[axis=y]", (2, 4, 2): "create:creative_motor[facing=down]",
          (3, 2, 2): "minecraft:chest[facing=west]"})
write_structure("drill_usage", S, b)

b = base()
b.update({(2, 1, 2): f"{MOD}:bottomless_gold_deposit[palette=tuff]", (2, 3, 2): f"{MOD}:deposit_drill[facing=down]",
          (1, 3, 2): "minecraft:lever[face=ceiling,facing=east,powered=false]"})
for x in range(1, 4):  # a beam, so the drill under it stays in view
    b[(x, 4, 2)] = "minecraft:oak_planks"
write_structure("drill_docking", S, b)

b = base(7)
for i, m in enumerate(MINERALS):
    b[(i, 1, 2)] = f"{MOD}:{m}_deposit"
    b[(i, 1, 4)] = f"{MOD}:bottomless_{m}_deposit[palette=deepslate]"
write_structure("deposits", (7, 5, 7), b)

b = base()
b.update({(0, 1, 0): f"{MOD}:iron_deposit", (4, 1, 1): f"{MOD}:copper_deposit",
          (1, 1, 4): f"{MOD}:zinc_deposit", (4, 1, 4): f"{MOD}:bottomless_gold_deposit[palette=deepslate]"})
write_structure("deposit_scanner", S, b)

# --- lang: scene header and text in call order ---
src = open(SRC).read()
lang_path = f"{RES}/lang/en_us.json"
lang = json.load(open(lang_path))
lang = {k: v for k, v in lang.items() if not k.startswith(f"{MOD}.ponder.")}
STR = r'"((?:[^"\\]|\\.)*)"'
TEXT = re.compile(r'\.text\(\s*' + STR + r'|step\((?:[^;"]|"(?:[^"\\]|\\.)*")*?' + STR + r'\s*\);')
for body in re.split(r"\n    public static void ", src)[1:]:
    t = re.search(r'scene\.title\("([^"]+)",\s*"([^"]+)"\)', body)
    if not t:
        continue
    scene = t.group(1)
    lang[f"{MOD}.ponder.{scene}.header"] = t.group(2)
    for n, m in enumerate(TEXT.finditer(body), 1):
        lang[f"{MOD}.ponder.{scene}.text_{n}"] = m.group(1) or m.group(2)
json.dump(dict(sorted(lang.items())), open(lang_path, "w"), indent=2, ensure_ascii=False)
open(lang_path, "a").write("\n")
print("ponder schematics and", sum(k.startswith(f"{MOD}.ponder.") for k in lang), "lang keys written")
