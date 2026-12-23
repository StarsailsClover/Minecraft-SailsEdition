#!/usr/bin/env python3
"""v0.5i board — new mob voidcrystal frog + rename lamp to voidcrystal froglamp."""
import os, re
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
MCSE_ART = os.path.abspath(os.path.join(HERE, "..", ".."))
OUT = os.path.join(HERE, "final")
FROG = os.path.join(HERE, "frog")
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


def fit_box(path, bw, bh, pad=0.02, bg=None):
    im = Image.open(path).convert("RGBA")
    im = im.crop(im.getbbox())
    sc = min((bw * (1 - 2 * pad)) / im.width, (bh * (1 - 2 * pad)) / im.height)
    nw, nh = max(1, int(im.width * sc)), max(1, int(im.height * sc))
    im = im.resize((nw, nh), Image.LANCZOS)
    box = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
    box.paste(im, ((bw - nw) // 2, (bh - nh) // 2), im)
    return box


def tex(path, s):
    im = Image.open(path).convert("RGBA")
    return im.resize((im.width * s, im.height * s), Image.NEAREST)


W, H = 1680, 1480
img = Image.new("RGB", (W, H), BG_MAIN)
d = ImageDraw.Draw(img)
M = 64

d.rectangle((0, 0, W, 146), fill=(18, 15, 32))
d.text((M, 22), "MCSE Drop 1 · v0.5i — 新生物「虚晶蛙」＋ 虚晶灯更名「虚晶蛙明灯」", font=serif(42), fill=C_TITLE)
d.text((M + 2, 92), "以原版青蛙（frog_temperate，48×48 UV）为底重染星尘夜紫 · Blockbench 用 26.4.1 FrogModel 几何实测渲染 · 虚晶蛙产出虚晶蛙明灯（定稿 B 蛙明灯式）· 仅预览，未入库", font=sans(20), fill=C_SUB)
d.rectangle((M, 146, W - M, 148), fill=RULE)

# ---- left: hero render + texture sheet ----
hx0, hy0, hs = M, 172, 600
d.rounded_rectangle((hx0 - 6, hy0 - 6, hx0 + hs + 6, hy0 + hs + 6), radius=14, fill=BG_BAND, outline=RULE2)
hero = fit_box(os.path.join(FROG, "frog_hero.png"), hs, hs, 0.03)
img.paste(hero, (hx0, hy0), hero)
d.text((hx0, hy0 + hs + 16), "Blockbench 实测渲染 · 正前 3/4 视角（FrogModel 8 个主盒体：body / head / eyes / 双臂 / 双腿；原版零厚度脚垫与舌未参与本次静态预览）", font=sans(16), fill=C_DIM)

ty = hy0 + hs + 60
d.text((hx0, ty), "voidcrystal_frog.png · 48×48（原版 48×48 盒式 UV，未改任何 UV 区域）", font=sans(18), fill=C_BODY)
sheet = tex(os.path.join(FROG, "voidcrystal_frog.png"), 5)   # 240
sheet_bg = Image.new("RGB", (sheet.width + 16, sheet.height + 16), (22, 18, 38))
sheet_bg.paste(sheet, (8, 8), sheet)
img.paste(sheet_bg, (hx0, ty + 30))

# side view thumbnail
if os.path.exists(os.path.join(FROG, "frog_side.png")):
    side = fit_box(os.path.join(FROG, "frog_side.png"), 216, 216, 0.02)
    sb = Image.new("RGB", (232, 232), BG_BAND)
    sb.paste(side, (8, 8), side)
    img.paste(sb, (hx0 + 272, ty + 28))
    d.text((hx0 + 272, ty + 266), "侧视 96×96 缩略", font=sans(15), fill=C_DIM)

# ---- right column ----
rx = hx0 + hs + 46
rw = W - M - rx
ry = hy0
d.text((rx, ry), "虚晶蛙 voidcrystal_frog · 实体贴图 48×48", font=serif(30), fill=C_TITLE)
ry += 46
bul = [
    "① 原型：原版青蛙（frog_temperate）的 48×48 实体贴图与 26.4.1 FrogModel 几何全部复用，只换配色不改形 —— 原版青蛙的跳跃 / 游泳 / 鸣叫 / 吐舌动画可直接沿用。",
    "② 配色（星尘夜紫，与虚晶系同源）：背 / 体侧 #5b4575 → #795c96 → #9c7bb8，高光 #bfa1d4；腹部浅紫 #bfa1d4 / #e4d1ed；深缝 #1c1630；眼睛保留原版深色，口腔 / 舌改为粉紫 #f6d9f0。",
    "③ 与末地契合：整体是低饱和的星尘紫，趴在末地石上偏灰紫、不刺眼；腹部浅紫朝下，从上方看是沉静的紫青蛙，翻肚或腾空时露出一抹亮紫。",
    "④ 定位：末地小生物，会产出「虚晶蛙明灯」。默认血量 10（5 心）与普通青蛙一致（数值可改）。",
]
for b in bul:
    for ln in wrap(d, b, sans(19), rw):
        d.text((rx, ry), ln, font=sans(19), fill=C_BODY)
        ry += 28
    ry += 8

# ---- lamp rename section ----
ly = ry + 18
d.rectangle((rx, ly - 10, W - M, ly - 9), fill=RULE2)
d.text((rx, ly + 4), "虚晶蛙明灯 voidcrystal_froglight（原「虚晶灯 voidcrystal_lamp」更名）", font=serif(28), fill=C_TITLE)
ly += 56
ls = tex(os.path.join(OUT, "voidcrystal_lamp_froglight_side.png"), 6)
lt = tex(os.path.join(OUT, "voidcrystal_lamp_froglight_top.png"), 6)
img.paste(ls, (rx, ly), ls)
img.paste(lt, (rx + 108, ly), lt)
d.text((rx, ly + 102), "side", font=sans(15), fill=C_DIM)
d.text((rx + 108, ly + 102), "top", font=sans(15), fill=C_DIM)
# tiled mini
mini = Image.new("RGB", (108, 108), (0, 0, 0))
t3 = tex(os.path.join(OUT, "voidcrystal_lamp_froglight_side.png"), 3)
for a in range(2):
    for b in range(2):
        mini.paste(t3, (6 + a * 48, 6 + b * 48), t3)
img.paste(mini, (rx + 232, ly))

nrx = rx + 360
nrw = W - M - nrx
notes = [
    "中文名定稿：不再叫「虚晶灯」，统一叫「虚晶蛙明灯」。id 建议随名改成 voidcrystal_froglight（原 voidcrystal_lamp）。",
    "外观沿用已定稿的 B 案：pearlescent froglight 的 side / top 织体重染星尘夜紫 —— 侧面竖向晶丝柔光，顶面轮辐状柔光；亮度 15，静态 16×16。",
    "获取：由虚晶蛙产出，不再靠工作台合成（原合成配方作废，以你后续定的机制为准）。",
]
ny = ly + 4
for n in notes:
    for ln in wrap(d, n, sans(18), nrw):
        d.text((nrx, ny), ln, font=sans(18), fill=C_BODY)
        ny += 26
    ny += 8

# ---- bottom: open question box ----
by = max(ty + 330, ny + 22)
d.rectangle((rx, by, W - M, by + 1), fill=RULE2)
d.text((rx, by + 14), "待你定：虚晶蛙「制作」虚晶蛙明灯的方式", font=sans(21), fill=C_ACC)
opts = [
    "方案 1（仿原版青蛙）：像青蛙吃岩浆怪掉蛙明灯那样 —— 虚晶蛙吃下末影螨后，过一会掉落 1 个虚晶蛙明灯（可再调成概率掉落）。",
    "方案 2（凝结产出）：虚晶蛙在虚晶矿石 / 虚晶块附近鸣叫一段时间后，原地凝出一个虚晶蛙明灯。",
    "方案 3（直接掉落）：没有吃的行为，随时间或受击直接掉落。你选一个，或直接告诉我你想要的触发方式。",
]
oy2 = by + 50
for o in opts:
    for ln in wrap(d, o, sans(18), rw - 30):
        d.text((rx, oy2), ln, font=sans(18), fill=C_BODY)
        oy2 += 26
    oy2 += 6

H2 = max(H, oy2 + 30)
if H2 > H:
    big = Image.new("RGB", (W, H2), BG_MAIN)
    big.paste(img, (0, 0))
    img = big

os.makedirs(PREVIEW, exist_ok=True)
outp = os.path.join(PREVIEW, "v05i_frog.png")
img.save(outp)
print("saved", outp, img.size, "bottom", oy2)