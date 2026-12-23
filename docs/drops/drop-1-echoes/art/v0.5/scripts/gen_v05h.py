#!/usr/bin/env python3
"""MCSE Drop 1 — v0.5h new/changed art per user decisions (2026-12-23).

  * rename  voidcrystal_block (ore+cluster)  -> voidcrystal_ore   (虚晶矿石)
  * NEW     voidcrystal_block  真·虚晶块   (storage block from 虚晶石; amethyst-block-like solid crystal, cool indigo "star-dust" ramp)
  * REDO    voidcrystal_bricks 8px big bricks (option b), recoloured cool indigo (away from amethyst)
  * REDO    chiseled_voidcrystal_bricks, same ramp
  * echo_bricks 回响砖: keep the v0.5-decided look (A1 purpur-kin grey-pink crystal bricks, 4px courses) — copied from v05/final/v05_echo_bricks.png
  * REDO    voidcrystal_lamp:  A = glowstone-based (cube_all), B = froglight-based (side/top)
  * NEW     items: 虚晶石 voidcrystal, 精虚晶 refined_voidcrystal, 虚晶望远镜 voidcrystal_spyglass (+model),
                 虚晶矛 voidcrystal_spear (+in_hand)
Outputs -> work/v05h/final/
"""
import os, math, shutil, random
from pathlib import Path
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
MCSE_ART = Path(__file__).resolve().parents[2]
REF = Path(HERE) / "ref"
OUT = os.path.join(HERE, "final")
os.makedirs(OUT, exist_ok=True)


def hx(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def clamp(v):
    return max(0, min(255, int(round(v))))


def adj(c, d):
    return tuple(clamp(v + d) for v in c)


# ---------------------------------------------------------------------------
# v0.4 agreed palette B "星尘夜紫" (spec/palette.json voidcrystal v0..v10).
# (the short-lived cool-indigo ramp was rejected as too dark)
# ---------------------------------------------------------------------------
RAMP = [hx(c) for c in ["#0c0912", "#140f1c", "#20192b", "#2e233d", "#413257",
                        "#5b4575", "#795c96", "#9c7bb8", "#bfa1d4", "#e4d1ed", "#fbf2fc"]]
V0_5_PINK = hx("#f6d9f0")
CYAN = hx("#9fe8ff")


def lum_rank(img):
    src = img.convert("RGB")
    p = src.load()
    w, h = src.size
    lum = [[0.299 * p[x, y][0] + 0.587 * p[x, y][1] + 0.114 * p[x, y][2] for x in range(w)] for y in range(h)]
    flat = sorted((lum[y][x], y, x) for y in range(h) for x in range(w))
    rank = [[0] * w for _ in range(h)]
    for r, (_, y, x) in enumerate(flat):
        rank[y][x] = r
    return rank, w * h


def idx_img_from_rank(rank, n, ramp, idx_lo, idx_hi, gamma=1.0):
    h, w = len(rank), len(rank[0])
    out = Image.new("RGBA", (w, h))
    p = out.load()
    for y in range(h):
        for x in range(w):
            t = (rank[y][x] / max(1, n - 1)) ** gamma
            i = int(round(idx_lo + (idx_hi - idx_lo) * t))
            i = max(0, min(len(ramp) - 1, i))
            p[x, y] = ramp[i] + (255,)
    return out


def remap_ramp(img, ramp, idx_lo=1, idx_hi=10, gamma=1.0):
    rank, n = lum_rank(img)
    return idx_img_from_rank(rank, n, ramp, idx_lo, idx_hi, gamma)


def calm(img_rgba, ramp, strength=0.5):
    """blend each pixel's ramp index with its 3x3 (wrap) neighbourhood mean -> calmer face texture."""
    w, h = img_rgba.size
    look = {c + (255,): i for i, c in enumerate(ramp)}
    p = img_rgba.load()
    idx = [[look.get(p[x, y], 0) for x in range(w)] for y in range(h)]
    out = Image.new("RGBA", (w, h))
    q = out.load()
    for y in range(h):
        for x in range(w):
            s = 0
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    s += idx[(y + dy) % h][(x + dx) % w]
            m = s / 9.0
            v = int(round(idx[y][x] * (1 - strength) + m * strength))
            q[x, y] = ramp[max(0, min(len(ramp) - 1, v))] + (255,)
    return out


# ===========================================================================
# 1) voidcrystal_block  真·虚晶块  (16x16)
# ===========================================================================
amat = Image.open(REF / "amethyst_block.png").convert("RGB")
true_block = remap_ramp(amat, RAMP, 2, 9, 0.95)
tb = true_block.load()
for (gx, gy) in [(3, 4), (11, 9)]:                # restrained glints
    tb[gx, gy] = (246, 230, 250, 255)
tb[8, 13] = V0_5_PINK + (255,)
true_block.save(os.path.join(OUT, "voidcrystal_block.png"))

calm_base = calm(true_block, RAMP, 0.55)

# ===========================================================================
# 2) voidcrystal_bricks  (8px big bricks, option b)
# ===========================================================================
J0, J1 = hx("#171021"), hx("#241a33")


def bricks_big(base, seed=7719):
    rnd = random.Random(seed)
    bp = base.load()
    im = Image.new("RGBA", (16, 16))
    p = im.load()
    for y in range(16):
        course = y // 8
        yy = y % 8
        for x in range(16):
            if yy == 7:
                p[x, y] = (J0 if (x + course) % 3 else J1) + (255,)
                continue
            joint = (x in (3, 11)) if course % 2 == 0 else (x in (7, 15))
            if joint:
                p[x, y] = (J1 if rnd.random() < 0.8 else J0) + (255,)
                continue
            c = bp[x, y][:3]
            if yy == 0:
                c = adj(c, 24)
            elif yy in (5, 6):
                c = adj(c, -16)
            elif yy == 1:
                c = adj(c, 8)
            left_edge = (4, 12) if course == 0 else (8, 0)
            if x in left_edge:
                c = adj(c, 10)
            elif x in ((left_edge[0] - 1) % 16, (left_edge[1] - 1) % 16):
                c = adj(c, -10)
            if rnd.random() < 0.015:
                c = RAMP[7]
            p[x, y] = c + (255,)
    return im


bricks = bricks_big(calm_base)
bricks.save(os.path.join(OUT, "voidcrystal_bricks.png"))


# ===========================================================================
# 3) chiseled_voidcrystal_bricks
# ===========================================================================
def chiseled(base):
    im = Image.new("RGBA", (16, 16))
    p = im.load()
    bp = base.load()
    for y in range(16):
        for x in range(16):
            p[x, y] = adj(bp[x, y][:3], -26) + (255,)
    v = RAMP
    for i in range(16):
        p[i, 0] = v[4] + (255,)
        p[0, i] = v[4] + (255,)
        p[i, 15] = v[1] + (255,)
        p[15, i] = v[1] + (255,)
    for (x, y, c) in [(1, 1, v[7]), (14, 1, v[4]), (1, 14, v[2]), (14, 14, v[1])]:
        p[x, y] = c + (255,)
    for i in range(2, 14):
        p[i, 2] = v[8] + (255,)
        p[2, i] = v[7] + (255,)
        p[i, 13] = v[2] + (255,)
        p[13, i] = v[2] + (255,)
    for y in range(3, 13):
        for x in range(3, 13):
            p[x, y] = adj(bp[x, y][:3], 4) + (255,)
    star = {}
    for y in (4, 5, 6, 9, 10, 11):
        star[(7, y)] = v[9] if y in (4, 11) else v[8]
        star[(8, y)] = v[8] if y in (4, 11) else v[6]
    star[(7, 3)] = v[10]; star[(8, 3)] = v[8]
    for x in (4, 5, 6, 9, 10, 11):
        star[(x, 7)] = v[9] if x in (4, 11) else v[8]
        star[(x, 8)] = v[8] if x in (4, 11) else v[6]
    star[(3, 7)] = v[10]; star[(3, 8)] = v[8]
    for (x, y, c) in [(5, 5, v[7]), (6, 6, v[8]), (9, 9, v[6]), (10, 10, v[5]),
                      (10, 5, v[6]), (9, 6, v[7]), (5, 10, v[6]), (6, 9, v[7])]:
        star[(x, y)] = c
    star[(7, 7)] = v[10]; star[(8, 7)] = v[9]; star[(7, 8)] = v[9]; star[(8, 8)] = v[8]
    keys = set(star.keys())
    for (x, y) in list(keys):
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            q = (x + dx, y + dy)
            if 3 <= q[0] <= 12 and 3 <= q[1] <= 12 and q not in keys:
                p[q[0], q[1]] = v[1] + (255,)
    for (x, y), c in star.items():
        p[x, y] = c + (255,)
    return im


chis = chiseled(calm_base)
chis.save(os.path.join(OUT, "chiseled_voidcrystal_bricks.png"))


# ===========================================================================
# 4) echo_bricks — 沿用 v0.5 已定稿样式（A1 purpur-kin grey-pink crystal bricks, work/v05/final/v05_echo_bricks.png）
#    用户指出该样式早先已定，不再用「下界砖重染」的暗茄紫方案。
# ===========================================================================
shutil.copyfile(Path(HERE).parent / "v05" / "final" / "v05_echo_bricks.png", os.path.join(OUT, "echo_bricks.png"))


# ===========================================================================
# 5) voidcrystal_lamp candidates
# ===========================================================================
GLOW_RAMP = [hx(c) for c in ["#17112b", "#251b46", "#3a2c68", "#564590", "#7a68b8", "#a493da",
                             "#c9bbef", "#e9e0fb", "#fbf6ff", "#ffffff"]]
gl = Image.open(REF / "glowstone.png").convert("RGB")
lamp_a = remap_ramp(gl, GLOW_RAMP, 1, 9, 0.9)
la = lamp_a.load()
rank_g, ng = lum_rank(gl)
for y in range(16):
    for x in range(16):
        if rank_g[y][x] > ng - 14:
            la[x, y] = GLOW_RAMP[9] + (255,)
lamp_a.save(os.path.join(OUT, "voidcrystal_lamp_glowstone.png"))

FROG_RAMP = [hx(c) for c in ["#2a2144", "#46386f", "#6a589c", "#9482c4", "#bcadda", "#dcd2f2",
                             "#f1ecfc", "#fffdff"]]
pear_s = Image.open(REF / "pearlescent_froglight_side.png").convert("RGB")
pear_t = Image.open(REF / "pearlescent_froglight_top.png").convert("RGB")
remap_ramp(pear_s, FROG_RAMP, 1, 7, 1.0).save(os.path.join(OUT, "voidcrystal_lamp_froglight_side.png"))
remap_ramp(pear_t, FROG_RAMP, 1, 7, 1.0).save(os.path.join(OUT, "voidcrystal_lamp_froglight_top.png"))

# ===========================================================================
# 6) ore preset rename copies
# ===========================================================================
f5 = Path(HERE).parent / "v05" / "final5"
for i in range(6):
    shutil.copyfile(f5 / f"voidcrystal_block_p{i}.png", os.path.join(OUT, f"voidcrystal_ore_p{i}.png"))

# ===========================================================================
# 7) items
# ===========================================================================
PAL = {
    "o": hx("#191226"), "k": hx("#0e0a17"), "a": RAMP[2], "b": RAMP[3], "c": RAMP[4], "d": RAMP[5],
    "e": RAMP[6], "f": RAMP[7], "g": RAMP[8], "h": RAMP[9], "w": RAMP[10],
    "p": V0_5_PINK, "t": CYAN, "u": hx("#dff7ff"),
}


def new_sprite():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def put(im, x, y, ch):
    if 0 <= x < im.width and 0 <= y < im.height and ch != ".":
        im.load()[x, y] = PAL[ch] + (255,)


# ---- 7a) 虚晶石 voidcrystal — faceted kite-cut gem ------------------------
def gem():
    im = new_sprite()
    cx = 7.5
    prof = {1: 0, 2: 1, 3: 2, 4: 3, 5: 4, 6: 5, 7: 6, 8: 5, 9: 4, 10: 3, 11: 2, 12: 1}
    for y, hw in prof.items():
        xl, xr = int(cx - hw), int(cx + hw + 1)
        for x in range(xl, xr + 1):
            if x == xl or x == xr:
                put(im, x, y, "o")
                continue
            t = (x - xl) / max(1, (xr - xl))      # 0 left .. 1 right
            if y <= 7:
                if t < 0.30:
                    ch = "h" if t < 0.16 else "g"
                elif t < 0.52:
                    ch = "g"
                elif t < 0.78:
                    ch = "f"
                else:
                    ch = "e"
            else:
                if t < 0.28:
                    ch = "e" if t < 0.14 else "d"
                elif t < 0.55:
                    ch = "d" if t < 0.38 else "c"
                elif t < 0.8:
                    ch = "c"
                else:
                    ch = "b"
            # facet ridge: bright centre-left line + white glints
            if x == 7 and y <= 4:
                ch = "w"
            if x == 6 and y in (5, 6):
                ch = "w"
            put(im, x, y, ch)
    # tips
    put(im, 7, 1, "o"); put(im, 8, 1, "o")
    put(im, 7, 2, "w"); put(im, 8, 2, "g")
    put(im, 7, 12, "c"); put(im, 8, 12, "b")
    put(im, 7, 13, "o"); put(im, 8, 13, "o")
    # pink sparkle
    put(im, 11, 4, "p")
    return im


gem_img = gem()
gem_img.save(os.path.join(OUT, "voidcrystal.png"))


# ---- 7b) 精虚晶 refined_voidcrystal — tall faceted prism with echo-light core
def refined():
    im = new_sprite()
    plan = {
        1: [(7, "o"), (8, "o")],
        2: [(6, "o"), (7, "w"), (8, "g"), (9, "o")],
        3: [(5, "o"), (6, "h"), (7, "w"), (8, "g"), (9, "f"), (10, "o")],
        4: [(5, "o"), (6, "w"), (7, "g"), (8, "f"), (9, "e"), (10, "o")],
        5: [(5, "o"), (6, "h"), (7, "t"), (8, "f"), (9, "e"), (10, "o")],
        6: [(5, "o"), (6, "g"), (7, "t"), (8, "t"), (9, "e"), (10, "o")],
        7: [(5, "o"), (6, "h"), (7, "t"), (8, "t"), (9, "e"), (10, "o")],
        8: [(5, "o"), (6, "g"), (7, "u"), (8, "t"), (9, "e"), (10, "o")],
        9: [(5, "o"), (6, "g"), (7, "f"), (8, "e"), (9, "d"), (10, "o")],
        10: [(5, "o"), (6, "f"), (7, "e"), (8, "d"), (9, "c"), (10, "o")],
        11: [(6, "o"), (7, "e"), (8, "d"), (9, "o")],
        12: [(6, "o"), (7, "d"), (8, "c"), (9, "o")],
        13: [(7, "o"), (8, "o")],
    }
    for y, row in plan.items():
        for x, ch in row:
            put(im, x, y, ch)
    put(im, 9, 3, "e"); put(im, 9, 4, "d")
    for (x, y, ch) in [(12, 3, "g"), (11, 3, "h"), (13, 3, "h"), (12, 2, "h"), (12, 4, "f"),
                       (3, 10, "g"), (2, 10, "h"), (4, 10, "h"), (3, 9, "h"), (3, 11, "f")]:
        put(im, x, y, ch)
    return im


refined().save(os.path.join(OUT, "refined_voidcrystal.png"))


# ---- 7c) spyglass & spear colour remaps -----------------------------------
def color_map_img(img_path, table):
    im = Image.open(img_path).convert("RGBA")
    p = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = p[x, y]
            if a == 0:
                continue
            key = "#%02x%02x%02x" % (r, g, b)
            if key in table:
                p[x, y] = hx(table[key]) + (a,)
    return im


SPY_MAP = {
    "#f4e063": "#eadffa", "#de923a": "#bda6e2", "#bd6a28": "#8f7ac4",
    "#a05611": "#6e5aa5", "#532b0b": "#3a2d62",
    "#a85f58": "#6f5c9e", "#7e3f39": "#493b75", "#552925": "#2f2752", "#773832": "#3e3263",
    "#a05111": "#6e5aa5", "#331712": "#191428",
    "#68bdbd": "#c8f2ff", "#339090": "#8fd8ee", "#1e6566": "#4f95bb",
    "#bfd4eb": "#d8f4ff", "#96b5d6": "#a8e2f3", "#e2effd": "#f0fcff", "#ffffff": "#ffffff",
}
color_map_img(REF / "spyglass.png", SPY_MAP).save(os.path.join(OUT, "voidcrystal_spyglass.png"))
color_map_img(REF / "spyglass_model.png", SPY_MAP).save(os.path.join(OUT, "voidcrystal_spyglass_model.png"))

SPEAR_MAP = {
    "#082520": "#191226", "#0e3f36": "#33274f", "#1e8a77": "#5b488e",
    "#2bc7ac": "#8a72c2", "#33ebcb": "#b79fe0", "#a4fdf0": "#e3d2f4",
    "#f2fffd": "#fdf8ff",
}
color_map_img(REF / "diamond_spear.png", SPEAR_MAP).save(os.path.join(OUT, "voidcrystal_spear.png"))
color_map_img(REF / "diamond_spear_in_hand.png", SPEAR_MAP).save(os.path.join(OUT, "voidcrystal_spear_in_hand.png"))

print("done ->", OUT)
for f in sorted(os.listdir(OUT)):
    im = Image.open(os.path.join(OUT, f))
    print(" ", f, im.size, im.mode)