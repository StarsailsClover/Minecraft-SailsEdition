#!/usr/bin/env python3
"""Drop 1 'Echoes of the Void' field guide / compendium (white background) — v0.5."""
import os, re
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
MCSE_ART = os.path.abspath(os.path.join(HERE, "..", ".."))
W05 = os.path.join(HERE, "..", "v05")
OUT = os.path.join(HERE, "final")
V4 = os.path.join(MCSE_ART, "out", "assets", "sails", "textures")
PREVIEW = os.path.join(MCSE_ART, "preview")

BG = (255, 255, 255)
INK = (30, 24, 48)
SUB = (109, 99, 134)
ACC = (91, 69, 117)
ACC2 = (121, 92, 150)
RULE = (222, 214, 236)
PANEL = (247, 244, 252)
PANEL_LINE = (231, 224, 244)

SERIF = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Light.ttc"
SANS = "/usr/share/fonts/opentype/noto/NotoSansCJK-Light.ttc"


def serif(s):
    return ImageFont.truetype(SERIF, s, index=2)


def sans(s):
    return ImageFont.truetype(SANS, s, index=2)


def wrap(d, s, font, width):
    toks = re.findall(r"#[0-9a-fA-F]{6}|[A-Za-z0-9_./×−–°+·]+|[\s\S]", s)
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
    w = d.textlength(s, font=font)
    d.text((cx - w / 2, y), s, font=font, fill=fill)


def pix(path, size, nearest=True):
    im = Image.open(path).convert("RGBA")
    im = im.resize((size, size), Image.NEAREST if nearest else Image.LANCZOS)
    return im


def paste_center(img, im, cx, cy):
    img.paste(im, (int(cx - im.width / 2), int(cy - im.height / 2)), im)


def render_fit(path, box, pad=0.03):
    im = Image.open(path).convert("RGBA")
    im = im.crop(im.getbbox())
    sc = min(box * (1 - 2 * pad) / im.width, box * (1 - 2 * pad) / im.height)
    nw, nh = max(1, int(im.width * sc)), max(1, int(im.height * sc))
    return im.resize((nw, nh), Image.LANCZOS)


W = 1920
M = 110
CW = W - 2 * M   # 1700

img = Image.new("RGB", (W, 3000), BG)
d = ImageDraw.Draw(img)

# ------------------------------------------------------------------ header
y = 86
d.text((M, y), "MINECRAFT SAILS EDITION   ·   DROP 1   ·   ART v0.5", font=sans(21), fill=ACC2)
y += 44
d.text((M, y), "末地回响", font=serif(104), fill=INK)
d.text((M + 452, y + 52), "Echoes of the Void", font=serif(46), fill=ACC)
# right badge
badge = "图鉴"
bf = serif(40)
bw = d.textlength(badge, font=bf) + 56
d.rounded_rectangle((W - M - bw, y + 30, W - M, y + 106), radius=18, outline=ACC2, width=2, fill=(250, 247, 255))
d.text((W - M - bw + 28, y + 40), badge, font=bf, fill=ACC)
sub_badge = "星尘夜紫 · Stardust Night Purple"
d.text((W - M - d.textlength(sub_badge, font=sans(20)) - 2, y + 118), sub_badge, font=sans(20), fill=SUB)
y += 170
d.rectangle((M, y, W - M, y + 2), fill=INK)
y += 16
d.text((M, y), "方块 · 物品 · 生物 · 状态效果　｜　六套虚晶矿脉预设 · 虚晶蛙 · 虚晶蛙明灯 全收录", font=sans(22), fill=SUB)
y += 60


def section(y, no, cn, en, note=""):
    f = serif(40)
    d.text((M, y), no, font=serif(30), fill=ACC2)
    d.text((M + 64, y - 6), cn, font=f, fill=INK)
    tw = d.textlength(cn, font=f)
    d.text((M + 64 + tw + 24, y + 14), en, font=sans(18), fill=SUB)
    if note:
        d.text((W - M - d.textlength(note, font=sans(19)) - 2, y + 12), note, font=sans(19), fill=SUB)
    d.rectangle((M, y + 58, W - M, y + 59), fill=RULE)
    return y + 84


# ================================================================== BLOCKS
y = section(y, "壹", "方块", "BLOCKS", "9 项")

# ---- ore card with 6 presets
ore_y = y
card_h = 232
d.rounded_rectangle((M, ore_y, W - M, ore_y + card_h), radius=24, fill=PANEL, outline=PANEL_LINE, width=2)
tx = M + 40
ty = ore_y + 30
d.text((tx, ty), "虚晶矿石", font=serif(40), fill=INK)
d.text((tx + 174, ty + 14), "voidcrystal_ore", font=sans(22), fill=ACC2)
for j, ln in enumerate(wrap(d, "挖掘掉落虚晶石。放置时按权重随机取一套顶面晶脉预设；虚晶簇由晶脉像素派生落点与朝向，俯视时正好压在露头的脉上。", sans(19), 560)):
    d.text((tx, ty + 62 + j * 27), ln, font=sans(19), fill=SUB)

presets = [
    ("p0", "原脉 · 双枝", "权重 30"),
    ("p1", "单斜 · 通贯", "权重 25"),
    ("p2", "反斜 · 通贯", "权重 25"),
    ("p3", "双斜 · 十字", "权重 12"),
    ("p4", "偏角 · 小簇", "权重 15"),
    ("p5", "素面 · 隐脉", "权重 18"),
]
px0 = M + 640
pw = (W - M - 30 - px0) // 6
for i, (pid, nm, wt) in enumerate(presets):
    pcx = px0 + i * pw + pw // 2
    t = pix(os.path.join(W05, "final5", "topw_%s.png" % pid), 122)
    # panel behind tile
    d.rounded_rectangle((pcx - 69, ore_y + 22, pcx + 69, ore_y + 160), radius=12, fill=(255, 255, 255), outline=PANEL_LINE, width=2)
    paste_center(img, t, pcx, ore_y + 91)
    ctext(d, pcx, ore_y + 168, pid, sans(20), ACC2)
    ctext(d, pcx, ore_y + 192, nm, sans(18), INK)

y = ore_y + card_h + 36

# ---- 5 block entries
blocks = [
    (os.path.join(OUT, "voidcrystal_block.png"), "虚晶块", "voidcrystal_block",
     "虚晶石压成的储存块；紫水晶块织体重染星尘夜紫。"),
    (os.path.join(OUT, "voidcrystal_bricks.png"), "虚晶砖", "voidcrystal_bricks",
     "8px 大砖；2×2 四个虚晶块合成 1 个；切石机做楼梯 / 台阶 / 墙。"),
    (os.path.join(OUT, "chiseled_voidcrystal_bricks.png"), "雕纹虚晶砖", "chiseled_voidcrystal_bricks",
     "方框浮雕 + 四芒星雕纹；与虚晶砖同色阶，装饰用。"),
    (os.path.join(OUT, "echo_bricks.png"), "回响砖", "echo_bricks",
     "虚晶块×2 + 下界砖×2 合成；紫珀系灰粉紫细砖；切石机做楼梯 / 台阶 / 墙。"),
    (os.path.join(OUT, "voidcrystal_lamp_froglight_side.png"), "虚晶蛙明灯", "voidcrystal_froglight",
     "蛙明灯织体，竖向晶丝 + 顶面放射柔光；亮度 15；由虚晶蛙产出。"),
]
n = len(blocks)
gap = 20
colw = (CW - gap * (n - 1)) // n
bx = M
blocks_top = y
for i, (path, nm, idn, desc) in enumerate(blocks):
    y = blocks_top
    cx = bx + i * (colw + gap) + colw // 2
    # tile panel
    d.rounded_rectangle((cx - 88, y, cx + 88, y + 176), radius=20, fill=PANEL, outline=PANEL_LINE, width=2)
    t = pix(path, 140)
    paste_center(img, t, cx, y + 88)
    if nm == "虚晶蛙明灯":
        # mini top-texture badge at the lower-right of the panel
        sm = pix(os.path.join(OUT, "voidcrystal_lamp_froglight_top.png"), 46)
        d.rectangle((cx + 34, y + 120, cx + 84, y + 170), fill=(255, 255, 255))
        img.paste(sm, (cx + 36, y + 122), sm)
        d.rectangle((cx + 34, y + 120, cx + 84, y + 170), outline=ACC2, width=1)
    ctext(d, cx, y + 190, nm, serif(31), INK)
    ctext(d, cx, y + 236, idn, sans(15), ACC2)
    ty = y + 262
    for ln in wrap(d, desc, sans(17), colw - 24):
        ctext(d, cx, ty, ln, sans(17), SUB)
        ty += 25
y = blocks_top + 262 + 3 * 25 + 64

# ================================================================== ITEMS
y = section(y, "贰", "物品", "ITEMS", "11 项")
items = [
    (os.path.join(W05, "eye3.png"), "回响之眼", "eye_of_echo", "声波晶珠；指路末地城与星陨遗迹；每次投掷耗 1 虚晶碎片"),
    (os.path.join(W05, "shard2.png"), "虚晶碎片", "void_shard", "棱刃碎片；回响之眼的投掷路费"),
    (os.path.join(W05, "cluster2.png"), "虚晶簇", "voidcrystal_cluster", "三棱晶柱簇；可放置，也是虚晶矛的矛头材料"),
    (os.path.join(OUT, "voidcrystal.png"), "虚晶石", "voidcrystal", "挖掘虚晶矿石掉落；烧制成精虚晶，或合成虚晶块"),
    (os.path.join(OUT, "refined_voidcrystal.png"), "精虚晶", "refined_voidcrystal", "虚晶石烧制提纯；带冷光晶芯；合望远镜"),
    (os.path.join(OUT, "voidcrystal_spyglass.png"), "虚晶望远镜", "voidcrystal_spyglass", "原版望远镜配方（精虚晶）；视距为原版 2×"),
    (os.path.join(OUT, "voidcrystal_spear.png"), "虚晶矛", "voidcrystal_spear", "虚晶簇 + 原版矛配方；星尘夜紫晶矛头 + 原版木杆"),
    (os.path.join(W05, "roast2.png"), "烤紫颂果", "roasted_chorus_fruit", "爆裂紫颂果烤制；焦糖果肉 + 紫糖霜；随机安全传送 5–30 格"),
    (os.path.join(V4, "item", "chorus_fruit_stew.png"), "紫颂果煲", "chorus_fruit_stew", "紫颂果 + 爆裂紫颂果 + 碗；闪现 0:45"),
    (os.path.join(V4, "item", "chorus_mushroom_stew.png"), "紫颂蘑菇炖", "chorus_mushroom_stew", "紫颂果 + 棕蘑菇 + 碗；静视 0:30"),
    (os.path.join(V4, "item", "vial_of_still_gaze.png"), "静视之瓶", "vial_of_still_gaze", "宝箱专属；饮用后静视 1:00，返还玻璃瓶"),
]
cols = 6
igap = 18
iwidth = (CW - igap * (cols - 1)) // cols
row_h = 302
for i, (path, nm, idn, desc) in enumerate(items):
    r, c = divmod(i, cols)
    if r == 1 and i == 6 + cols:
        pass
    cx = M + c * (iwidth + igap) + iwidth // 2
    cy = y + r * row_h
    d.rounded_rectangle((cx - 76, cy, cx + 76, cy + 152), radius=20, fill=PANEL, outline=PANEL_LINE, width=2)
    im = Image.open(path).convert("RGBA")
    s = 100
    im = im.resize((s, s), Image.NEAREST)
    paste_center(img, im, cx, cy + 76)
    ctext(d, cx, cy + 162, nm, serif(30), INK)
    ctext(d, cx, cy + 206, idn, sans(15), ACC2)
    ty = cy + 232
    for ln in wrap(d, desc, sans(16), iwidth - 28):
        ctext(d, cx, ty, ln, sans(16), SUB)
        ty += 24
rows_used = (len(items) + cols - 1) // cols
y += rows_used * row_h + 16

# ================================================================== CREATURES
y = section(y, "叁", "生物", "CREATURES", "2 种")
creatures = [
    (os.path.join(W05, "shot_wisp05c_hero.png"), "回响灵", "echo_wisp", "v0.5 · 晶铃水母",
     ["不再沿用悦灵骨架换色：钟罩三级收分的紫晶水母，四片裙瓣镂空，中央粉白晶核与垂丝晶铃。",
      "星陨遗迹自带 2–4 只（不占群系刷怪表）；围绕生成点 / 虚晶簇 8 格内盘旋，玩家靠近 4 格或受击时短距瞬移到 8–16 格外并加速飘离。",
      "被动飞行 · 8 血 · 受惊瞬移（1.5 秒冷却）。"]),
    (os.path.join(HERE, "frog", "frog_hero.png"), "虚晶蛙", "voidcrystal_frog", "新生物 · 原版青蛙重染星尘夜紫",
     ["原版青蛙 48×48 UV 与 26.4.1 FrogModel 几何全部复用，只换配色：背 / 体侧星尘夜紫，腹部浅紫，舌粉紫。",
      "会吃下末影螨，片刻后掉落 1 个虚晶蛙明灯（仿原版青蛙吃岩浆怪掉蛙明灯）。",
      "末影螨新生成：紫颂树旁玩家活动时低权重生成；挖掘紫颂树时中权重刷新。"]),
]
cfloat = 0.0
cx0 = M
cwd = (CW - 30) // 2
card_h = 372
for path, nm, idn, tag, lines in creatures:
    x = M + int(cfloat)
    d.rounded_rectangle((x, y, x + cwd, y + card_h), radius=24, fill=PANEL, outline=PANEL_LINE, width=2)
    im = render_fit(path, 300, 0.03)
    # center render in left box 300x300
    lx, ly = x + 28, y + 36
    img.paste(im, (int(lx + 150 - im.width / 2), int(ly + 150 - im.height / 2)), im)
    rx = x + 348
    rw = cwd - 348 - 30
    ty = y + 30
    d.text((rx, ty), nm, font=serif(38), fill=INK)
    d.text((rx + d.textlength(nm, font=serif(38)) + 16, ty + 16), idn, font=sans(20), fill=ACC2)
    ty += 56
    d.text((rx, ty), tag, font=sans(19), fill=ACC)
    ty += 34
    d.rectangle((rx, ty, rx + 52, ty + 3), fill=ACC2)
    ty += 16
    for ln_src in lines:
        mk = "· "
        for j, ln in enumerate(wrap(d, mk + ln_src, sans(17), rw)):
            d.text((rx if j == 0 else rx + d.textlength(mk, font=sans(17)), ty), ln if j == 0 else ln, font=sans(17), fill=SUB)
            ty += 25
        ty += 8
    cfloat += cwd + 30
    y_end = max(y_end if 'y_end' in dir() else 0, ty)
y += card_h + 44

# ================================================================== STATUS EFFECTS
y = section(y, "肆", "状态效果", "STATUS EFFECTS", "2 项")
effects = [
    (os.path.join(V4, "mob_effect", "blink.png"), "闪现", "blink", "潜行 + 跳跃：沿朝向水平瞬移 4 格（黑名单方块不可穿过）；10 刻冷却。紫颂果煲 0:45 / 闪现药水。"),
    (os.path.join(V4, "mob_effect", "still_gaze.png"), "静视", "still_gaze", "直视末影人的眼睛不再激怒它（攻击、碰撞等其它途径照旧）；紫颂蘑菇炖 0:30 / 静视之瓶 1:00。"),
]
ef_w = (CW - 30) // 2
for i, (path, nm, idn, desc) in enumerate(effects):
    x = M + i * (ef_w + 30)
    d.rounded_rectangle((x, y, x + 96, y + 96), radius=18, fill=PANEL, outline=PANEL_LINE, width=2)
    icon = pix(path, 72)
    paste_center(img, icon, x + 48, y + 48)
    rx = x + 116
    d.text((rx, y + 2), nm, font=serif(30), fill=INK)
    d.text((rx + 86, y + 12), idn, font=sans(18), fill=ACC2)
    ty = y + 46
    for ln in wrap(d, desc, sans(17), ef_w - 120):
        d.text((rx, ty), ln, font=sans(17), fill=SUB)
        ty += 24
y += 118

# ================================================================== RECIPE NOTES
y += 14
d.rectangle((M, y, W - M, y + 1), fill=RULE)
y += 18
d.text((M, y), "机制速览", font=sans(22), fill=ACC2)
y += 38
flows = [
    "虚晶矿石 ──挖掘掉落──▶ 虚晶石 ──烧制──▶ 精虚晶 ──+ 望远镜配方──▶ 虚晶望远镜（原版 2×）",
    "虚晶石 ──▶ 虚晶块 ──2×2（×4）──▶ 虚晶砖　｜　虚晶块×2 + 下界砖×2 ──▶ 回响砖　｜　两者切石机 ▶ 楼梯 / 台阶 / 墙",
    "虚晶簇 + 原版「矛」通用配方 ──▶ 虚晶矛　｜　虚晶蛙 吃 末影螨 ──▶ 掉落 虚晶蛙明灯",
]
for ln in flows:
    d.text((M, y), ln, font=sans(18), fill=SUB)
    y += 30

y += 22
d.rectangle((M, y, W - M, y + 1), fill=RULE)
y += 14
d.text((M, y), "Minecraft Sails Edition · Drop 1 Echoes of the Void · 图鉴 v0.5（美术预览 · 未入库前的整理版）", font=sans(16), fill=ACC2)
foot = "白底图鉴 · 1920 px 宽 · 图标取 16×16 原始贴图 / Blockbench 实测渲染"
d.text((W - M - d.textlength(foot, font=sans(16)), y), foot, font=sans(16), fill=ACC2)
y += 60

final = img.crop((0, 0, W, y))
os.makedirs(PREVIEW, exist_ok=True)
outp = os.path.join(PREVIEW, "Drop1_末地回响图鉴_v0.5.png")
final.save(outp)
print("saved", outp, final.size)