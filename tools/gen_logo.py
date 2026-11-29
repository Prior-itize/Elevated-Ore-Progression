"""Draws the mod logo (src/main/resources/logo.png, also used as the CurseForge project avatar).

Isometric pile of deposit blocks drawn from the real block textures (vanilla ore base + our overlay).
Vanilla textures come from build/ref (tools/fetch_ref_textures.sh), the same as gen_textures.py.
Usage: python3 tools/gen_logo.py [ref_dir]
"""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REF = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "build/ref/assets")
OURS = os.path.join(ROOT, "src/main/resources/assets/oredeposits/textures/block")
SIZE = 400
SS = 4  # supersample for the background only; blocks are pixel-exact (nearest)


def tex(base, overlay):
    ns, _, name = base.rpartition(":")
    b = Image.open(os.path.join(REF, ns or "minecraft", "textures/block", name + ".png")).convert("RGBA").crop((0, 0, 16, 16))
    o = Image.open(os.path.join(OURS, overlay + ".png")).convert("RGBA").crop((0, 0, 16, 16))
    return Image.alpha_composite(b, o)


def shade(img, f):
    a = np.asarray(img).astype(float)
    a[..., :3] *= f
    return Image.fromarray(a.clip(0, 255).astype(np.uint8))


def face(canvas, t, origin, ex, ey):
    """Draw texture t so texel (u,v) lands at origin + u/16*ex + v/16*ey."""
    o, ex, ey = np.array(origin, float), np.array(ex, float), np.array(ey, float)
    M = np.array([[ex[0] / 16, ey[0] / 16], [ex[1] / 16, ey[1] / 16]])
    inv = np.linalg.inv(M)
    pts = [o, o + ex, o + ey, o + ex + ey]
    x0, y0 = np.floor(np.min(pts, axis=0)).astype(int)
    x1, y1 = np.ceil(np.max(pts, axis=0)).astype(int)
    w, h = x1 - x0, y1 - y0
    # output (x,y) -> input (u,v): [u,v] = inv @ ([x,y] + [x0,y0] - o)
    off = np.array([x0, y0]) - o
    c = inv @ off
    data = (inv[0, 0], inv[0, 1], c[0], inv[1, 0], inv[1, 1], c[1])
    big = t.resize((16, 16), Image.NEAREST)
    out = big.transform((w, h), Image.AFFINE, data, resample=Image.NEAREST)
    # mask off anything sampled outside the texture
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).polygon([tuple(p - [x0, y0]) for p in [pts[0], pts[1], pts[3], pts[2]]], fill=255)
    a = np.minimum(np.asarray(out.split()[3]), np.asarray(mask))
    out.putalpha(Image.fromarray(a))
    canvas.alpha_composite(out, (int(x0), int(y0)))


def cube(canvas, t, cx, top, s):
    """Isometric cube whose top vertex is (cx, top) and edge length s (screen px for a half-width)."""
    ex = (s, s / 2)       # +x: right-down
    ez = (-s, s / 2)      # +z: left-down
    down = (0, s * 1.15)
    tv = np.array([cx, top], float)
    # top: origin is the far corner
    face(canvas, t, tv, ex, ez)
    left_o = tv + np.array(ez)
    face(canvas, shade(t, 0.78), left_o, ex, down)
    right_o = tv + np.array(ex)
    face(canvas, shade(t, 0.6), right_o, ez, down)


def main():
    bg = Image.new("RGBA", (SIZE * SS, SIZE * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(bg)
    r = 40 * SS
    d.rounded_rectangle((0, 0, SIZE * SS - 1, SIZE * SS - 1), radius=r, fill=(38, 30, 28, 255))
    # warm glow behind the pile, like the drill's lava vents
    glow = Image.new("RGBA", bg.size, (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse((70 * SS, 90 * SS, 330 * SS, 350 * SS), fill=(214, 110, 56, 150))
    glow = glow.filter(ImageFilter.GaussianBlur(45 * SS))
    shape = Image.new("L", bg.size, 0)
    ImageDraw.Draw(shape).rounded_rectangle((0, 0, SIZE * SS - 1, SIZE * SS - 1), radius=r, fill=255)
    glow.putalpha(Image.fromarray(np.minimum(np.asarray(glow.split()[3]), np.asarray(shape))))
    bg.alpha_composite(glow)
    bg = bg.resize((SIZE, SIZE), Image.LANCZOS)

    s = 60
    h = s * 1.15
    top0 = (SIZE - (2 * s + 2 * h + 27)) / 2
    blocks = [  # (gx, gz, level, texture)
        (0, 0, 0, tex("iron_ore", "iron_deposit_overlay")),
        (1, 0, 0, tex("gold_ore", "gold_deposit_overlay")),
        (0, 1, 0, tex("create:zinc_ore", "zinc_deposit_overlay")),
        (1, 1, 0, tex("copper_ore", "copper_deposit_overlay")),
        (0, 0, 1, tex("deepslate_iron_ore", "bottomless_iron_deposit_overlay")),
    ]
    for gx, gz, lvl, t in sorted(blocks, key=lambda b: (b[0] + b[1], b[2])):
        g = s + 9  # small gap so each deposit reads as its own block
        cube(bg, t, SIZE / 2 + (gx - gz) * g, top0 + h + (gx + gz) * g / 2 - lvl * (h + 9), s)
    out = os.path.join(ROOT, "src/main/resources/logo.png")
    bg.save(out)
    print("wrote", out)


if __name__ == "__main__":
    main()
