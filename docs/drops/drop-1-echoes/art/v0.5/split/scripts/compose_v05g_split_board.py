#!/usr/bin/env python3
"""v0.5g-split board: 虚晶矿石 (standard full cube) + 虚晶簇 (separate plate-only block)."""
import os, re, json
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
MCSE_ART = os.path.abspath(os.path.join(HERE, "..", ".."))
W05 = os.path.join(HERE, "..", "v05")
SPLIT = os.path.join(HERE, "final_split")
PREVIEW = os.path.join(MCSE_ART, "preview")

BG_MAIN = (14, 12, 24)
BG_BAND = (22, 18, 38)
RULE = (121, 92, 150)
RULE2 = (46, 35, 61)
C_TITLE = (238, 228, 255)
C_SUB = (158, 140, 205)
C_BODY = (224, 209, 237)
C_DIM = (154, 150, 180)
C_ACC = (190, 178, 240)
SERIF = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Light.ttc"
SANS = "/usr/share/fonts/opentype/noto/NotoSansCJK-Light.ttc"


def serif(s): return ImageFont.truetype(SERIF, s, index=2)
def sans(s): return ImageFont.truetype(SANS, s, index=2)


def wrap(d, s, font, width):
    toks = re.findall(r"[A-Za-z0-9_./×−–°+·=]+|[\s\S]", s)
    lines, cur = [], ""
    for t in toks:
        if t == "\n":
            lines.append(cur); cur = ""; continue
        if d.textlength(cur + t, font=font) > width and cur:
            lines.append(cur.rstrip()); cur = t.lstrip()
        else:
            cur += t
    if cur:
        lines.append(cur.rstrip())
    return lines


def ctext(d, cx, y, s, font, fill):
    d.text((cx - d.textlength(s, font=font) / 2, y), s, font=font, fill=fill)


def pix(path, w, h, s):
    im = Image.open(path).convert("RGBA")
    return im.resize((w * s, h * s), Image.NEAREST)


W, H = 1680, 956
img = Image.new("RGB", (W, H), BG_MAIN)
d = ImageDraw.Draw(img)
M = 48

d.rectangle((0, 0, W, 150), fill=(18, 15, 32))
d.text((M, 24), "MCSE Drop 1 · v0.5g-split — 虚晶矿石（标准满方块）＋ 虚晶簇（独立方块）", font=serif(40), fill=C_TITLE)
d.text((M, 88), "矿石本体：标准 16³ 满方块，六套顶面晶脉贴图（preset=p0..p5）；虚晶簇：独立方块（preset=p0..p4），只含立板、不含矿基座，仅可附于矿石顶面 · 仅预览", font=sans(19), fill=C_SUB)
d.rectangle((M, 150, W - M, 152), fill=RULE)

presets = json.load(open(os.path.join(SPLIT, "geometry.json"), encoding="utf-8"))["presets"]
n = len(presets)
gap = 14
colw = (W - 2 * M - gap * (n - 1)) // n   # 255
schem = {p["preset"]: p for p in presets}

for i, P in enumerate(presets):
    pid = P["preset"]
    x0 = M + i * (colw + gap)
    cx = x0 + colw // 2
    y = 172
    d.text((x0, y), f"{pid} · {P['name']}", font=serif(25), fill=C_TITLE)
    d.text((x0, y + 38), f"权重 {P['weight']} · {P['en']}", font=sans(15), fill=C_DIM)
    y += 70

    # ---- A: ore body (full cube) ----
    d.rounded_rectangle((x0, y, x0 + colw, y + 176), radius=12, fill=BG_BAND, outline=RULE2)
    top = pix(os.path.join(SPLIT, f"ore/textures/block/voidcrystal_ore_{pid}_top.png"), 16, 16, 7)  # 112
    img.paste(top, (cx - 56, y + 12), top)
    d.text((x0 + 12, y + 130), "矿石本体 · voidcrystal_ore", font=sans(15), fill=C_BODY)
    d.text((x0 + 12, y + 150), f"preset={pid} · 满方块 16³ · 顶面 16×16", font=sans(14), fill=C_DIM)
    y += 190

    # ---- B: cluster (separate; plates only) ----
    d.rounded_rectangle((x0, y, x0 + colw, y + 108), radius=12, fill=BG_BAND, outline=RULE2)
    plates = P["plates"]
    base_ln = y + 102
    if plates:
        d.text((x0 + 12, y + 6), "虚晶簇 · 独立方块（仅立板）", font=sans(14), fill=C_BODY)
        sx = x0 + 12
        for pl in plates:
            kind = pl["kind"]; w = pl["w"]; h = pl["h"]
            sc = 5 if (kind == "full" and len(plates) == 2) else 6
            sp = pix(os.path.join(SPLIT, f"cluster/textures/block/voidcrystal_cluster_{kind}.png"), 16, 16, sc)
            sp = sp.crop((0, 0, w * sc, h * sc))
            img.paste(sp, (sx, base_ln - h * sc), sp)
            lbl = f"{kind} {w}×{h}" + (f" · {int(pl['rot']):+d}°" if kind != "mini" else "")
            d.text((sx, base_ln - h * sc - 15), lbl, font=sans(11), fill=C_DIM)
            sx += w * sc + 8
    else:
        d.text((x0 + 12, y + 12), "虚晶簇 · 无", font=sans(15), fill=C_BODY)
        d.text((x0 + 12, y + 44), "素面隐脉：没有晶簇变体", font=sans(16), fill=C_DIM)
        d.text((x0 + 12, y + 70), "（矿石仍为满方块 preset=p5）", font=sans(14), fill=C_DIM)
    y += 124
    # keep schematic aligned across columns despite varying panel height (none: all same 124)

    # ---- C: top-view composite check ----
    sch = Image.open(os.path.join(W05, "final5", f"schematic_{pid}.png")).convert("RGB").resize((184, 184), Image.LANCZOS)
    img.paste(sch, (cx - 92, y))
    d.rectangle((cx - 92, y, cx + 92, y + 184), outline=RULE2)
    d.text((x0 + 10, y + 190), "合成俯视：矿石顶面 + 晶簇立板落点", font=sans(14), fill=C_DIM)
    y += 224

    if plates:
        desc = {"p0": "主脉全簇 + 短枝半簇", "p1": "沿晶脉整条铺开", "p2": "沿晶脉整条铺开", "p3": "两片全簇交叉成十字", "p4": "偏角短脉上的小簇"}[pid]
        d.text((x0, y), f"cluster_model_p{pid[1:]}：{desc}", font=sans(14), fill=C_ACC)

# footer
fy = 868
d.rectangle((M, fy - 14, W - M, fy - 13), fill=RULE2)
d.text((M, fy), "接入要点：矿石 = 标准 16³ cube（顶面 voidcrystal_ore_pX_top.png · 侧面/底面 voidcrystal_ore_side.png）｜ 晶簇 = 独立 block + 独立物品，只能附于 voidcrystal_ore 顶面，preset 必须与矿石一致（p5 无簇）；矿石被破坏 / 变更预设时晶簇同步掉落。", font=sans(12), fill=C_DIM)
d.text((M, fy + 24), "素材：split/ore/*（6 套矿石模型）、split/cluster/*（p0–p4 五个仅立板模型）、split/geometry.json（几何 + 附着规则）。方块模型 JSON 直接可用：sails:block/voidcrystal_ore_pX、sails:block/voidcrystal_cluster_pX。", font=sans(12), fill=C_DIM)

outp = os.path.join(PREVIEW, "v05g_split_ore_cluster.png")
img.save(outp)
print("saved", outp, img.size)