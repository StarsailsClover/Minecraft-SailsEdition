#!/usr/bin/env python3
"""v0.5g->split: export 虚晶矿石 (standard full cube) and 虚晶簇 (plate-only block)
as separate, game-ready Minecraft Java resources.

Output: work/v05h/final_split/
  ore/textures/block/voidcrystal_ore_p{0..5}_top.png   (16x16, world-view top face)
  ore/textures/block/voidcrystal_ore_side.png          (16x16, original ore texture: sides + bottom)
  ore/models/block/voidcrystal_ore_p{0..5}.json        (full 16^3 cube model)
  ore/blockstates/voidcrystal_ore.json                 (variant "preset=p0..p5")
  cluster/textures/block/voidcrystal_cluster_{full,half,mini}.png (16x16, sprite top-left)
  cluster/models/block/voidcrystal_cluster_p{0..4}.json (plates only; box rotation +/-45 on Y)
  cluster/blockstates/voidcrystal_cluster.json         (variant "preset=p0..p4")
  geometry.json                                        (per-preset plate geometry + attachment rules)
"""
import os, sys, json

HERE = os.path.dirname(os.path.abspath(__file__))
W05 = os.path.join(HERE, "..", "v05")
sys.path.insert(0, os.path.abspath(W05))
import blocks_v05g as g  # noqa: E402  (runs generation of final5, idempotent)

from PIL import Image

OUT = os.path.join(HERE, "final_split")
for sub in ("ore/textures/block", "ore/models/block", "ore/blockstates",
            "cluster/textures/block", "cluster/models/block", "cluster/blockstates"):
    os.makedirs(os.path.join(OUT, sub), exist_ok=True)

PRESETS = json.load(open(os.path.join(W05, "final5", "presets.json"), encoding="utf-8"))["presets"]

# ---------------------------------------------------------------- ORE (full cube)
SIDE = g.ORIG_TOP.convert("RGBA")          # original 16x16 ore texture (as in v0.4 cube_all)
SIDE.save(os.path.join(OUT, "ore/textures/block/voidcrystal_ore_side.png"))

ore_blockstate = {"variants": {}}
for P in PRESETS:
    pid = P["id"]
    top = Image.open(os.path.join(W05, "final5", f"topw_{pid}.png")).convert("RGBA")  # world-view top face
    assert top.size == (16, 16)
    top.save(os.path.join(OUT, f"ore/textures/block/voidcrystal_ore_{pid}_top.png"))
    model = {
        "textures": {
            "top": f"sails:block/voidcrystal_ore_{pid}_top",
            "side": "sails:block/voidcrystal_ore_side",
        },
        "elements": [{
            "from": [0, 0, 0], "to": [16, 16, 16],
            "faces": {
                "down":  {"texture": "#side", "cullface": "down"},
                "up":    {"texture": "#top",  "cullface": "up"},
                "north": {"texture": "#side", "cullface": "north"},
                "south": {"texture": "#side", "cullface": "south"},
                "west":  {"texture": "#side", "cullface": "west"},
                "east":  {"texture": "#side", "cullface": "east"},
            },
        }],
    }
    json.dump(model, open(os.path.join(OUT, f"ore/models/block/voidcrystal_ore_{pid}.json"), "w"), indent=2)
    ore_blockstate["variants"][f"preset={pid}"] = {"model": f"sails:block/voidcrystal_ore_{pid}"}
json.dump(ore_blockstate, open(os.path.join(OUT, "ore/blockstates/voidcrystal_ore.json"), "w"), indent=2)

# ---------------------------------------------------------------- CLUSTER (plates only)
SPR = g.SPRITES  # full 16x7, half 8x7, mini 5x5 (RGBA, transparent outside shards)
for kind, s in SPR.items():
    sheet = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    sheet.paste(s.convert("RGBA"), (0, 0))
    sheet.save(os.path.join(OUT, f"cluster/textures/block/voidcrystal_cluster_{kind}.png"))

cluster_bs = {"variants": {}}
geometry = {"units": "block-model units (0..16, y up); cx/cz in world pixels (east=+x, south=+z)",
            "notes": {
                "ore": "standard 16^3 cube; top face world-view texture = voidcrystal_ore_pX_top.png; sides/bottom = voidcrystal_ore_side.png",
                "cluster": "plates only, never contains the ore base. Plate box: from [cx-len/2, y0, cz-0.5] to [cx+len/2, 16, cz+0.5]; rotation about Y by 'rot' around origin [cx, y0, cz]; north+south faces use sprite texture with uv [0,0,w,h]",
                "attachment": "cluster can only exist on top of voidcrystal_ore; its preset must equal the ore's preset; p5 has no cluster; ore preset change / ore removed -> drop cluster",
                "sprites": {"full": [16, 7], "half": [8, 7], "mini": [5, 5]},
            },
            "presets": []}
for i, P in enumerate(PRESETS):
    pid = P["id"]
    plates = P.get("plates", [])
    geometry["presets"].append({
        "preset": pid, "name": P["name"], "en": P["en"], "weight": P["weight"],
        "ore_model": f"sails:block/voidcrystal_ore_{pid}",
        "cluster_model": (f"sails:block/voidcrystal_cluster_{pid}" if plates else None),
        "plates": [{k: pl[k] for k in ("kind", "w", "h", "len", "y0", "cx", "cz", "rot")} for pl in plates],
    })
    if not plates:
        continue  # p5: plain ore, no cluster variant
    elements = []
    for pl in plates:
        kind = pl["kind"]; w = pl["w"]; h = pl["h"]; L = pl["len"]; y0 = pl["y0"]
        cx, cz = pl["cx"], pl["cz"]; rot = pl["rot"]
        assert h == 16 - y0 and w == L, (pid, pl)
        tex = f"#cluster_{kind}"
        elements.append({
            "name": f"plate_{kind}",
            "from": [round(cx - L / 2, 4), y0, round(cz - 0.5, 4)],
            "to": [round(cx + L / 2, 4), 16, round(cz + 0.5, 4)],
            "rotation": {"origin": [cx, y0, cz], "axis": "y", "angle": rot},
            "faces": {
                "north": {"texture": tex, "uv": [0, 0, w, h]},
                "south": {"texture": tex, "uv": [0, 0, w, h]},
            },
        })
    used = sorted({pl["kind"] for pl in plates})
    model = {
        "textures": {
            **{f"cluster_{k}": f"sails:block/voidcrystal_cluster_{k}" for k in used},
            "particle": f"sails:block/voidcrystal_cluster_{used[0]}",
        },
        "elements": elements,
    }
    json.dump(model, open(os.path.join(OUT, f"cluster/models/block/voidcrystal_cluster_{pid}.json"), "w"), indent=2)
    cluster_bs["variants"][f"preset={pid}"] = {"model": f"sails:block/voidcrystal_cluster_{pid}"}
json.dump(cluster_bs, open(os.path.join(OUT, "cluster/blockstates/voidcrystal_cluster.json"), "w"), indent=2)
json.dump(geometry, open(os.path.join(OUT, "geometry.json"), "w"), ensure_ascii=False, indent=1)

# ---------------------------------------------------------------- quick self-checks
for P in geometry["presets"]:
    mp = os.path.join(OUT, f"cluster/models/block/voidcrystal_cluster_{P['preset']}.json")
    if os.path.exists(mp):
        m = json.load(open(mp))
        for el in m["elements"]:
            assert el["rotation"]["angle"] in (-45, 45)
print("ORE presets:", [p["preset"] for p in geometry["presets"]])
print("CLUSTER presets:", sorted(cluster_bs["variants"].keys()))
for P in geometry["presets"]:
    if P["plates"]:
        print(P["preset"], [(pl["kind"], pl["cx"], pl["cz"], pl["rot"], pl["len"], pl["y0"]) for pl in P["plates"]])