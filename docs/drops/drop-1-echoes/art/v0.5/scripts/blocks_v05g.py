#!/usr/bin/env python3
"""v0.5g  voidcrystal_block vein/cluster PRESETS.

Idea (owner): the top-face vein can sit at several preset pixel positions (some presets
expose no vein at all).  The void-crystal cluster is NOT hand-placed any more: each plate
is derived from the vein's core pixels (world pixel grid 0..15, north-up), so its base
strip is centered on / clipped to the vein that feeds it.

World pixel (wx, wz) -> world block unit center (wx+0.5, wz+0.5); north = -z, east = +x.
The atlas top face is the 180-degree rotation of the world-view top face (measured in BB).

Outputs -> final5/
  presets_atlas.png          256x128 combined preview atlas (tile 64x48, 3 cols x 2 rows)
  p{0..5}.png                64x64 standalone atlas per preset (same layout, tile at 0,0)
  presets.json               geometry + pixel map metadata
  apply_presets.js           Blockbench risky_eval script (grid preview, needs TEX path)
  topw_p{i}.png              16x16 top face in WORLD orientation (what you see from above)
  schematic_p{i}.png         256x256 world-top schematic with plate footprint overlay
"""
import os, sys, json, math, random
from pathlib import Path
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
MCSE_ART = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(MCSE_ART / "scripts"))
sys.path.insert(0, HERE)
import variants as va

OUT = os.path.join(HERE, "final5")
os.makedirs(OUT, exist_ok=True)
SQ2 = math.sqrt(2) / 2


def hx(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))

K = ["#241631", "#553474", "#7f57a2", "#a97cc8", "#cda6e2", "#ebd3f3", "#fffaff"]
E = va.E
CROP = 3


def faces(u, v, w, h, d):
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h),
        "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h),
        "back": (u + d + w + d, v + d, w, h),
    }


def base_tex():
    """plain ore base, identical to the base under the original ore texture (seed 8801)."""
    rnd = random.Random(8801)
    n = va.fbm(rnd)
    im = Image.new("RGB", (16, 16))
    p = im.load()
    for y in range(16):
        for x in range(16):
            v = n[y][x]
            idx = 1 if v < 0.36 else (2 if v < 0.48 else (3 if v < 0.60 else (4 if v < 0.72 else (5 if v < 0.85 else 6))))
            p[x, y] = hx(E[idx])
    return im


BASE = base_tex()
ORIG_TOP = Image.open(os.path.join(HERE, "final2", "v05_voidcrystal_ore.png")).convert("RGB")


def top_from_world(strokes_w, studs_w=()):
    """paint veins given in WORLD pixel coords onto a texture-orientation 16x16 image."""
    im = BASE.copy()
    p = im.load()

    def vein(path_tex):
        for (x, y) in path_tex:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                p[(x + dx) % 16, (y + dy) % 16] = hx(K[1])
        for i, (x, y) in enumerate(path_tex):
            c = K[5] if i % 4 == 0 else (K[4] if i % 2 == 0 else K[3])
            p[x % 16, y % 16] = hx(c)

    for st in strokes_w:
        vein([(15 - wx, 15 - wz) for (wx, wz) in st])
    for (wx, wz) in studs_w:
        p[15 - wx, 15 - wz] = hx(K[6])
    return im


# ------------------------------------------------------------------ sprites
VEIN_PAL = {"k": hx(K[1]), "m": hx(K[3]), "l": hx(K[4]), "h": hx(K[5]), "w": hx(K[6])}


def shard(sp, rows):
    for i, (r, x0, x1) in enumerate(rows):
        n = x1 - x0
        for x in range(x0, x1 + 1):
            t = (x - x0) / n if n else 0.0
            if i == 0:
                c = "w"
            elif t <= 0.14:
                c = "h"
            elif t <= 0.42:
                c = "l"
            elif t <= 0.72:
                c = "m"
            else:
                c = "k"
            sp[x, r] = VEIN_PAL[c] + (255,)


def finish_sprite(sp, base_xs, base_row, accents=()):
    for x in base_xs:
        r, g, b, a = sp[x, base_row]
        if a:
            sp[x, base_row] = (int(r * 0.82), int(g * 0.82), int(b * 0.82), 255)
        else:
            sp[x, base_row] = hx(K[1]) + (255,)
    for (x, y) in accents:
        sp[x, y] = hx(K[1]) + (255,)


def make_sprites():
    out = {}
    # full cluster 16x7
    s = Image.new("RGBA", (16, 7), (0, 0, 0, 0)); sp = s.load()
    shard(sp, [(2, 2, 2), (3, 1, 3), (4, 0, 4), (5, 0, 5), (6, 0, 5)])
    shard(sp, [(3, 13, 13), (4, 12, 14), (5, 11, 15), (6, 11, 15)])
    shard(sp, [(4, 5, 5), (5, 4, 7), (6, 4, 8)])
    shard(sp, [(0, 8, 8), (1, 7, 9), (2, 6, 10), (3, 6, 10), (4, 5, 11), (5, 5, 11), (6, 4, 12)])
    finish_sprite(sp, range(0, 16), 6, [(9, 2), (10, 3), (11, 4)])
    out["full"] = s

    # half cluster 8x7 (crop of the SW half from v0.5f sprite B cols 8..15)
    s = Image.new("RGBA", (16, 7), (0, 0, 0, 0)); sp = s.load()
    shard(sp, [(4, 10, 10), (5, 9, 11), (6, 9, 12)])
    shard(sp, [(2, 13, 13), (3, 12, 14), (4, 11, 15), (5, 11, 15), (6, 10, 15)])
    shard(sp, [(5, 8, 8), (6, 8, 9)])
    finish_sprite(sp, range(8, 16), 6, [(13, 3), (12, 4), (11, 4)])
    out["half"] = s.crop((8, 0, 16, 7))

    # mini cluster 5x5 (short vein, small growth)
    s = Image.new("RGBA", (5, 5), (0, 0, 0, 0)); sp = s.load()
    shard(sp, [(1, 1, 1), (2, 0, 2), (3, 0, 2), (4, 0, 3)])
    shard(sp, [(3, 4, 4), (4, 3, 4)])
    finish_sprite(sp, range(0, 5), 4)
    out["mini"] = s
    return out


SPRITES = make_sprites()

# ------------------------------------------------------------------ geometry


def plate_geom(pts_w, kind, uv_dv):
    """derive plate placement from WORLD core vein pixels.
    kind: 'full'(16x7 len16) | 'half'(8x7 len8) | 'mini'(5x5 len5)"""
    if kind == "full":
        w, h, length, y0 = 16, 7, 16.0, 9.0
    elif kind == "half":
        w, h, length, y0 = 8, 7, 8.0, 9.0
    else:
        w, h, length, y0 = 5, 5, 5.0, 11.0
    dx = pts_w[-1][0] - pts_w[0][0]
    dz = pts_w[-1][1] - pts_w[0][1]
    if dx * dz > 0:
        u = (SQ2, SQ2)
    else:
        u = (SQ2, -SQ2)
    n = (-u[1], u[0])
    ts = [(wx + 0.5) * u[0] + (wz + 0.5) * u[1] for wx, wz in pts_w]
    ps = [(wx + 0.5) * n[0] + (wz + 0.5) * n[1] for wx, wz in pts_w]
    tmid = (min(ts) + max(ts)) / 2
    pmean = sum(ps) / len(ps)
    cx = tmid * u[0] + pmean * n[0]
    cz = tmid * u[1] + pmean * n[1]
    theta = math.degrees(math.atan2(-u[1], u[0]))
    return {
        "kind": kind, "w": w, "h": h, "len": length, "y0": y0,
        "cx": round(cx, 3), "cz": round(cz, 3), "rot": round(theta, 1),
        "t_range": [round(min(ts), 2), round(max(ts), 2)],
        "p_mean": round(pmean, 3), "dv": uv_dv,
    }


# ------------------------------------------------------------------ presets (world pixel coords, wx east, wz south)
W1 = [(13, 13), (12, 13), (11, 12), (10, 12), (9, 11), (9, 10), (8, 9)]            # orig S1 world
W2 = [(5, 6), (4, 5), (3, 5), (2, 4), (2, 3), (1, 2), (1, 1)]                       # orig S2 world
W3 = [(3, 13), (4, 12), (4, 11), (5, 10)]                                           # orig S3 world
MAIN_FULL = W2[::-1] + [(6, 7), (7, 8)] + W1[::-1]                                  # NW -> SE, 16 pts
ANTI = [(12, 2), (11, 2), (10, 3), (9, 3), (8, 4), (7, 5), (7, 6), (6, 6), (5, 7), (4, 8), (4, 9), (3, 9), (2, 10), (2, 11), (2, 12)]
MINI = [(10, 3), (11, 3), (11, 4), (12, 5), (13, 5), (13, 6)]
STUDS_MAIN = [(10, 12), (2, 4)]
STUDS_BRANCH = [(4, 12)]
STUDS_ANTI = [(8, 4), (3, 9)]
STUDS_MINI = [(11, 3)]

PRESETS = [
    dict(id="p0", name="原脉 · 双枝", en="original twin-arm", weight=30,
         desc="原始虚晶矿石顶面：NW–SE 主脉 + SW 短枝。主脉立全簇，短枝立半簇（沿用 v0.5f 形态）。",
         strokes=[W1, W2, W3], studs=STUDS_MAIN + STUDS_BRANCH,
         plates=[(MAIN_FULL, "full"), (W3, "half")], sides="ore", is_original=True),
    dict(id="p1", name="单斜 · 通贯", en="single long vein", weight=25,
         desc="只有一条 NW–SE 通贯斜脉，无分枝。一整簇沿脉全长铺开。",
         strokes=[MAIN_FULL], studs=STUDS_MAIN,
         plates=[(MAIN_FULL, "full")], sides="ore"),
    dict(id="p2", name="反斜 · 通贯", en="mirrored diagonal", weight=25,
         desc="换成 NE–SW 对角脉（镜像方向）。整簇旋转 +45° 沿这条脉铺开。",
         strokes=[ANTI], studs=STUDS_ANTI,
         plates=[(ANTI, "full")], sides="ore"),
    dict(id="p3", name="双斜 · 十字", en="crossing veins", weight=12,
         desc="两条对角脉在中心相交成 X，交点上两片全簇成十字（像小型紫晶芽晶洞）。",
         strokes=[MAIN_FULL, ANTI], studs=STUDS_MAIN + STUDS_ANTI,
         plates=[(MAIN_FULL, "full"), (ANTI, "full")], sides="ore"),
    dict(id="p4", name="偏角 · 小簇", en="offset short vein", weight=15,
         desc="短脉只暴露在东北偏上的 4–5 格，位置偏离中心。小簇按像素位置长在短脉上，其余顶面素面。",
         strokes=[MINI], studs=STUDS_MINI,
         plates=[(MINI, "mini")], sides="ore"),
    dict(id="p5", name="素面 · 隐脉", en="plain cap, no vein", weight=18,
         desc="顶面不露脉（四周侧面也不露脉），只有矿化基座，不长晶簇。用作隐脉块/过渡块。",
         strokes=[], studs=[],
         plates=[], sides="plain", is_original=False),
]

# ------------------------------------------------------------------ build atlases & metadata
COLS = 3
TILE_W, TILE_H = 64, 48
combined = Image.new("RGBA", (256, 128), (0, 0, 0, 0))
px = combined.load()


def put(r, i, j, c, a=255):
    if 0 <= i < r[2] and 0 <= j < r[3]:
        px[r[0] + i, r[1] + j] = tuple(c) + (a,)


def paint_preset(top_tex, sides_tex, plates, tx, ty):
    fv = faces(tx, ty, 16, 9, 16)
    tp = top_tex.load(); sp = sides_tex.load()
    for key in ("top", "bottom"):
        r = fv[key]
        for j in range(16):
            for i in range(16):
                put(r, i, j, tp[i % 16, j % 16])
    for key in ("right", "front", "left", "back"):
        r = fv[key]
        for j in range(9):
            for i in range(16):
                put(r, i, j, sp[i % 16, CROP + j])
    for pl in plates:
        g = faces(tx, ty + pl["dv"], pl["w"], pl["h"], 1)
        spr = SPRITES[pl["kind"]]
        spp = spr.load()
        for key in ("front", "back"):
            r = g[key]
            for j in range(pl["h"]):
                for i in range(pl["w"]):
                    cr, cg, cb, ca = spp[i, j] if (i < spr.width and j < spr.height) else (0, 0, 0, 0)
                    if ca:
                        put(r, i, j, (cr, cg, cb))
                    else:
                        px[r[0] + i, r[1] + j] = (0, 0, 0, 0)
        for key in ("right", "left", "top", "bottom"):
            r = g[key]
            for j in range(r[3]):
                for i in range(r[2]):
                    px[r[0] + i, r[1] + j] = (0, 0, 0, 0)


meta = []
for i, P in enumerate(PRESETS):
    col, row = i % COLS, i // COLS
    tx, ty = col * TILE_W, row * TILE_H
    top_tex = top_from_world(P["strokes"], P["studs"])
    sides_tex = ORIG_TOP if P["sides"] == "ore" else BASE
    if P.get("is_original"):
        assert list(top_tex.getdata()) == list(ORIG_TOP.getdata()), "P0 must reproduce the original ore top exactly"
    plates = [plate_geom(pts, kind, 26 if k == 0 else 36) for k, (pts, kind) in enumerate(P["plates"])]
    paint_preset(top_tex, sides_tex, plates, tx, ty)

    tile = combined.crop((tx, ty, tx + TILE_W, ty + TILE_H))
    alone = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    alone.paste(tile, (0, 0))
    alone.save(os.path.join(OUT, f"voidcrystal_block_{P['id']}.png"))
    top_w = top_tex.rotate(180)
    top_w.save(os.path.join(OUT, f"topw_{P['id']}.png"))

    S = 16
    sch = Image.new("RGB", (16 * S, 16 * S), (30, 26, 46))
    sch.paste(top_w.resize((16 * S, 16 * S), Image.NEAREST), (0, 0))
    dr = ImageDraw.Draw(sch, "RGBA")
    outlines = [(120, 235, 255, 235), (255, 240, 170, 235)]
    for k, pl in enumerate(plates):
        cx, cz = pl["cx"], pl["cz"]
        L = pl["len"]; th = 1.0
        u = (SQ2, SQ2) if pl["rot"] == -45 else (SQ2, -SQ2)
        n = (-u[1], u[0])
        corners = []
        for (a, b) in ((-L / 2, -th / 2), (L / 2, -th / 2), (L / 2, th / 2), (-L / 2, th / 2)):
            corners.append(((cx + u[0] * a + n[0] * b) * S, (cz + u[1] * a + n[1] * b) * S))
        dr.polygon(corners, fill=outlines[k][:3] + (70,), outline=outlines[k], width=2)
    sch.save(os.path.join(OUT, f"schematic_{P['id']}.png"))

    meta.append(dict(id=P["id"], name=P["name"], en=P["en"], weight=P["weight"], desc=P["desc"],
                     tile=[tx, ty], top_tex=[tx + 16, ty], world_top=f"topw_{P['id']}.png",
                     schematic=f"schematic_{P['id']}.png", atlas=f"voidcrystal_block_{P['id']}.png",
                     strokes=P["strokes"], studs=P["studs"], plates=plates))

combined.save(os.path.join(OUT, "presets_atlas.png"))
bg = Image.new("RGB", combined.size, (30, 26, 46)); bg.paste(combined, (0, 0), combined)
bg.save(os.path.join(OUT, "presets_atlas_look.png"))

strip = Image.new("RGB", (16 * 24 * 2 + 40, 7 * 24 + 20), (30, 26, 46))
x = 10
for k, s in SPRITES.items():
    big = s.resize((s.width * 24, s.height * 24), Image.NEAREST)
    strip.paste(big, (x, 10), big)
    x += big.width + 20
strip.save(os.path.join(OUT, "sprites_look.png"))

with open(os.path.join(OUT, "presets.json"), "w") as f:
    json.dump(dict(texture=[256, 128], tile=[TILE_W, TILE_H], cols=COLS, presets=meta), f, ensure_ascii=False, indent=1)

# ------------------------------------------------------------------ Blockbench apply script (grid of 6, offsets 24 apart)
GAP = 24
spec_js = []
for i, M in enumerate(meta):
    ox = (i % COLS) * GAP
    oz = (i // COLS) * GAP
    tx, ty = M["tile"]
    spec_js.append({"name": f"{M['id']}_plinth", "from": [ox, 0, oz], "to": [ox + 16, 9, oz + 16],
                    "origin": [ox + 8, 0, oz + 8], "rot": [0, 0, 0], "uv": [tx, ty]})
    for k, pl in enumerate(M["plates"]):
        cx, cz = pl["cx"] + ox, pl["cz"] + oz
        L = pl["len"]; y0 = pl["y0"]
        spec_js.append({"name": f"{M['id']}_plate{k}_{pl['kind']}", "from": [cx - L / 2, y0, cz - 0.5],
                        "to": [cx + L / 2, 16, cz + 0.5], "origin": [cx, y0, cz], "rot": [0, pl["rot"], 0],
                        "uv": [tx, ty + pl["dv"]]})

TEX_WIN = r"C:\Users\Sails\Doubao\chats\2026-12-23\new-chat-32\presets_atlas.png"
js = """(function(){
 try{
  var TEX=%s;
  var tex=Texture.all[0];
  if(!tex){ tex=new Texture({name:"presets_atlas"}).add(); }
  tex.fromPath(TEX); tex.name="presets_atlas";
  tex.uv_width=256; tex.uv_height=128;
  Project.texture_width=256; Project.texture_height=128;
  Undo.initEdit({elements:Group.all.concat(Cube.all)});
  Cube.all.slice().forEach(function(c){ c.remove(false); });
  var SPEC=%s;
  var made=[];
  SPEC.forEach(function(s){
    var c=new Cube({name:s.name, from:s.from, to:s.to, origin:s.origin, rotation:s.rot, uv_offset:s.uv, autouv:0});
    c.init();
    made.push(c);
  });
  made.forEach(function(c){ Object.keys(c.faces).forEach(function(k){ c.faces[k].texture=0; }); });
  Undo.finishEdit("v0.5g vein presets grid");
  try{ Canvas.updateAllUVs(); }catch(e){}
  try{ Canvas.updateAllFaces(); }catch(e){}
  try{ Canvas.updateView({elements:Group.all.concat(Cube.all), element:null}); }catch(e){}
  return JSON.stringify({ok:true, n:made.length, names:made.map(function(c){return c.name;}), firstFaces:made[0].faces.north.uv});
 }catch(e){ return JSON.stringify({ok:false, err:String(e), stack:(e&&e.stack)?String(e.stack):""}); }
})()""" % (json.dumps(TEX_WIN), json.dumps(spec_js, ensure_ascii=False))
with open(os.path.join(OUT, "apply_presets.js"), "w", encoding="ascii", errors="replace") as f:
    f.write(js)

print("done. presets:", [m["id"] + " " + m["name"] for m in meta])
for m in meta:
    print(m["id"], [(pl["kind"], pl["cx"], pl["cz"], pl["rot"]) for pl in m["plates"]])