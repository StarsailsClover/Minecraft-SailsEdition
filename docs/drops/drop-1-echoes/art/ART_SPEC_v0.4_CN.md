# Drop 1「末地回响」美术规范 v0.4

> 状态：**v0.4 已切到 B 案「星尘夜紫」，全部贴图已重跑校验；待游戏内验收** · 2026-12-22
> v0.2：回响灵改为基于原版悦灵 Allay 修改。 v0.3：反编译 26.4.1 `AllayModel` 在 Blockbench 重建 7 盒体/7 骨骼组并用官方 `allay.png` 同机位对照，按实际观感提亮翼膜（12 色）。
> **v0.4（B 案「星尘夜紫」）**：按末地原版色彩研究降低虚晶紫饱和度与明度（不再像紫水晶），全部颜色改由 `spec/palette.json` 的 B 色阶驱动；回响灵翼膜提亮方案保留。
> 基线：`Minecraft-SailsEdition` main `7127652`（`26.4.1-sails.4`），对照 `docs/drops/drop-1-echoes/DESIGN_CN.md` v1.0
> 工作区：`/home/user/Doubao/chats/38461469383678978/MCSE-Art/`（**未改动仓库**；资源在 `out/assets/sails/`，由 dev 以 `resource-copy` 注入）

---

## 1. 工作区与复现

```
MCSE-Art/
├─ reference/
│  ├─ jar/client-26.4.1.jar          官方 client.jar（sha1 c51ee711…372ac，42,629,497 B）
│  ├─ vanilla/                       抽取的原版参考（原始像素，未改）
│  │  ├─ textures/{block 40, item 22, mob_effect 18, entity 8}
│  │  ├─ models/{block 24, item 6}/   blockstates 7 / item_defs 15
│  ├─ contact_blocks.png / contact_items.png / contact_effects.png / contact_entity.png
├─ spec/palette.json                 主色板（虚晶 11 阶、辅助色、建议 tint；重上色映射表在 gen_textures.py 的 remap 调用里）
├─ spec/Drop1-美术规范-v0.4.md       本文档（末地色彩研究与 A/B/C 提案见 `spec/末地色彩研究与调色提案.md`）
├─ scripts/
│  ├─ extract_refs.py                从 jar 重建参考包 + 接触表
│  ├─ gen_textures.py                生成全部贴图 + 总览（`sheet` 只重拼总览，`blocks` 只重画方块）
│  ├─ gen_models.py                  生成 43 个资源 JSON（克隆 26.4.1 原版 JSON 改写）
│  └─ validate_resources.py          引用/尺寸校验（对 jar 解析 parent、texture、model）
├─ out/assets/sails/                 可注入资源树：textures 14 + JSON 43
├─ preview/overview_sheet.png        总览展示图（交付给策划/美术评审）
├─ preview/tiles/                    单张 12× 放大预览（含 echo_wisp.png）
├─ preview/tiling_check.png          方块 3×3 平铺检查
├─ preview/echo_wisp_vs_allay.png    原版悦灵 vs 回响灵贴图对比（2D）
├─ preview/echo_wisp_blockbench.png   Blockbench 渲染对照：官方悦灵 vs 回响灵 v0.4 星尘夜紫（同模型/同机位/同待机姿势）
└─ preview/blockbench/               Blockbench 5.2.4 离屏渲染原图（1024×1024 RGBA，透明底；v0.4 hero + back/front/top，v0.3 旧版归档）
```

复现：`python3 scripts/extract_refs.py && python3 scripts/gen_textures.py && python3 scripts/gen_models.py && python3 scripts/validate_resources.py`
（Pillow 10.4；所有随机数固定种子，重跑像素级一致。）

---

## 2. 色板（`spec/palette.json`）

**虚晶石 Voidcrystal（v0.4 · B 案「星尘夜紫」）**：v0.3 是 H≈256°、S≈65–70% 的亮蓝紫，和 `amethyst_block` 同源，太像主世界紫水晶；末地本体的紫是紫珀 H300°/S≈25–30%、潜影贝 S30%、末影水晶 H279°/S≈30–59%、末地天空 H264°/S≈48%，还有近黑的末影人/黑曜石与大面积末地石黄。B 案保留蓝紫方向、**把中调饱和度从 ~66% 降到 38–42%，明度略压一档**：更雾、更冷、更低语的紫。研究数据与 A/C 对照见 `spec/末地色彩研究与调色提案.md`、`spec/end_palette_stats.json`。

| 键 | HEX | HSV | 用途 |
| --- | --- | --- | --- |
| v0 | `#0c0912` | H260 S50 V7 | 最深：瞳孔、极少用 |
| v1 | `#140f1c` | H263 S46 V11 | 砖缝 / 轮廓 / 深裂隙 |
| v2 | `#20192b` | H263 S42 V17 | 暗面、边框、晶格缝 |
| v3 | `#2e233d` | H265 S43 V24 | 暗体 |
| v4 | `#413257` | H266 S42 V33 | 体块主色（暗） |
| v5 | `#5b4575` | H267 S41 V45 | 体块主色（中） |
| v6 | `#795c96` | H270 S38 V58 | 受光面 |
| v7 | `#9c7bb8` | H273 S32 V71 | 亮面 / 晶屑 |
| v8 | `#bfa1d4` | H275 S24 V83 | 高光 |
| v9 | `#e4d1ed` | H281 S12 V93 | 强高光 |
| v10 | `#fbf2fc` | H294 S4 V99 | 极白高光 / 液面（略带粉，呼应紫颂花 `#fbf3fe`） |

辅助色（`accents`）：`pink_glint #f6d9f0`（柔化后的粉白反光，v0.4 由 `#ffd9f5` 降饱和）、`echo_cyan #9fe8ff`（末影火花，克制点用）、`roast_0…6`（`#2e1810 → #ffe2a8` 烤紫颂果焦糖渐层）。

数据侧建议色值（`tints`，v0.4 同步换 B 系）：闪现药水 `#795c96`；回响灵刷怪蛋底色 `#2e233d`、斑点 `#bfa1d4`（沿用原版 `spawn_egg` 双色 tint，**不需要新贴图**）。

**像素规范**：方块/物品 16×16、状态图标 18×18；RGBA，硬边不抗锯齿、不留半透明过渡；透明背景只出现在图标、簇、瓶子/炖菜外轮廓；暗部不加纯黑（用 v1/v2），高光不超过 v10 的亮度。

---

## 3. 逐项设计与状态

### 3.1 方块（16×16）

| 资源 | 参考原版 | 设计说明 | 状态 |
| --- | --- | --- | --- |
| `voidcrystal_block` 虚晶块 | `amethyst_block` | 可平铺云雾噪声铺 v2–v7 体块 + 斜向晶面高光（2×2 主高光 9 处）+ 4 条暗裂；比紫水晶更暗、更碎。 | 首版 |
| `voidcrystal_bricks` 虚晶砖 | `deepslate_bricks` / `quartz_bricks` | 4 层错缝砖：层高 4px、砖长 8px、奇数层错 4px；v0/v1 暗缝，砖面上棱 v5/v6、下沿压暗，散点晶屑 v8/v9。 | 首版 |
| `chiseled_voidcrystal_bricks` 雕纹虚晶砖 | `chiseled_quartz_block` / `chiseled_tuff_bricks` | 1px 暗框 + 左上亮 / 右下暗的斜切内框 + 中央四芒虚晶星（竖长横短、近白核心），四角留暗面。 | 首版 |
| `voidcrystal_lamp` 虚晶灯 | `sea_lantern`（原版 16×80 五帧动画） | 静态 16×16：深靛晶格 3×3 晶胞，中心胞 v10 最亮、四角胞 v7/v8；亮度设定 15，游戏里由 `animateTick` 出末地烛粒子补动感。 | 首版（静态；动画帧为可选项，见 §5） |
| `voidcrystal_cluster` 虚晶簇 | `amethyst_cluster` | 沿用紫水晶簇轮廓重上色：深靛晶身（v2/v4/v5）+ 淡紫（v7/v8）+ 粉白尖（`#ffd9f5`）+ 近白 glint。 | 首版 |
| 楼梯 / 台阶 / 墙 | `purpur_stairs` / `slab` / `tuff_wall` | **无独立贴图**，全部复用 `voidcrystal_bricks`。 | 模型已生成 |

### 3.2 物品（16×16）

| 资源 | 参考原版 | 设计说明 | 状态 |
| --- | --- | --- | --- |
| `void_shard` 虚晶碎片 | `amethyst_shard` | 同轮廓换深靛色板：v2/v4 暗体、v6 中调、v8/v9 高光、粉白 glint；与虚晶块同族。 | 首版 |
| `eye_of_echo` 回响之眼 | `ender_eye` | 同轮廓，绿→紫：暗靛外环、紫罗兰虹膜、淡紫高光白；可辨识为「眼」，又与末影之眼的荧绿明显区隔。 | 首版 |
| `roasted_chorus_fruit` 烤紫颂果 | `popped_chorus_fruit` | 爆裂紫颂果的蓬松球体烤成焦糖棕（`roast_0…6`），右上受光面保留一簇淡紫糖霜（v7–v9 + 粉白反光）点明紫颂出身。 | 首版 |
| `chorus_fruit_stew` 紫颂果煲 | `mushroom_stew` | 木碗保留；内容物三色改紫（深阴影 v4 / 主色 v6 / 高光 v8），读作紫颂果块。 | 首版（v0.4 随 B 色板重上色） |
| `chorus_mushroom_stew` 紫颂蘑菇炖 | `rabbit_stew` | 木碗保留；兔肉煲的丰富配料整体换成紫白蘑菇块 + 亮紫汤底（13 个内容色全部重映射，无橙色残留）。 | 首版 |
| `vial_of_still_gaze` 静视之瓶 | `potion.png`（与 `glass_bottle` 同底） | 瓶身玻璃由天蓝改淡紫蓝；瓶内填 `v9→v8→v6` 纵向渐变药液，液面与左内壁留白高光；中央一枚淡紫光盘 + 深靛竖瞳的「猫眼」符记（第一版画成 3 行杏眼像幽灵脸，已改）。 | 首版 |

### 3.3 状态效果图标（18×18）

| 资源 | 视觉 | 状态 |
| --- | --- | --- |
| `blink` 闪现 | 右侧一颗紫晶主球（4.3px 半径，亮部 v8–v10）+ 两枚向左渐隐残影 + 三点青/粉末影火花，表达「短距瞬移的残像」。 | 首版 |
| `still_gaze` 静视 | 睁开的杏核眼：淡紫巩膜、紫宝石虹膜（上亮下暗）、深靛瞳孔 + 左上两点反光、下缘月牙反光；上眼睑一道冷光弧，没有原版「失明」的斜杠，读作「平静的注视」。 | 首版 |

### 3.4 生物：回响灵 Echo Wisp（基于悦灵 Allay，已在 Blockbench 5.2.4 验证）

**定稿方向（用户 2026-12-22 指示）：回响灵在悦灵的基础上修改。** 贴图直接以官方 `textures/entity/allay/allay.png`（32×32，29 色）为底，**UV 布局完全不变**；模型/渲染可直接套 `AllayModel`、`AllayRenderer`、`AllayRenderState`（26.4.1 jar 内均存在）或继承变体；行为/AI 仍按 `DESIGN_CN.md` §4 重写。`AllayRenderer.getBlockLightLevel()` 本就返回 15（全亮），「full-bright 紫色微光」天然继承，无需额外发光贴图。

**26.4.1 `AllayModel` 反编译几何（Blockbench 重建依据）**

| 部件 | texOffs (u,v) | 尺寸 dx×dy×dz | inflate | 枢轴（模型坐标，y 向下） | 父级 |
| --- | --- | --- | --- | --- | --- |
| root | — | — | — | (0, 23.5, 0) | 模型根 |
| head | (0, 0) | 5 × 5 × 5 | 0 | 相对 root (0, −3.99, 0) | root |
| body | (0, 10) | 3 × 4 × 2 | 0 | 相对 root (0, −4.0, 0) | root |
| body 第二盒（下摆内层） | (0, 16) | 3 × 5 × 2 | −0.2 | 相对 body 原点 (0, 0, 0) 起 5 高 | body |
| right_arm | (23, 0) | 1 × 4 × 2 | −0.01 | 相对 body (−1.75, 0.5, 0) | body |
| left_arm | (23, 6) | 1 × 4 × 2 | −0.01 | 相对 body (1.75, 0.5, 0) | body |
| right_wing | (16, 14) | 0 × 5 × 8（零厚度平面） | 0 | 相对 body (−0.5, 0, 0.6) | body |
| left_wing | (16, 14) | 0 × 5 × 8（零厚度平面） | 0 | 相对 body (0.5, 0, 0.6) | body |

待机姿势（`setupAnim`，取 ageInTicks≈4.5、walkAnimation 0、无手持、非跳舞）：右翼 xRot 25°、yRot −45°；左翼 xRot 25°、yRot +45°；右臂 zRot +16.2°、左臂 zRot −16.2°；head/body xRot 0。Blockbench 的 Modded Entity 组旋转写 `[−xRot, −yRot, +zRot]`（度）即与 Java 角度符号对齐（源码导出规则：`rx=−rot[0]`、`ry=−rot[1]`、`rz=+rot[2]`）。翅膀平面本身在局部 X 上零厚、沿 +Z 从 0.6 延伸 8 格，旋转后呈 V 字后掠。

**贴图分区（贴图坐标，实测 `allay.png`）**

| 区域 | UV 矩形 | 备注 |
| --- | --- | --- |
| head | u 0..19, v 0..9 | 5×5×5 盒式 UV |
| body | u 0..9, v 10..15 | 3×4×2 |
| **下摆内层 body_layer** | u 0..9, v 16..22 | 独占三色 `#2983d1`/`#2e87d6`/`#388cd9`（原版最暗的蓝） |
| 手臂 | u 23..28, v 0..5（右）、v 6..11（左） | 两臂共用一小块 |
| **翼膜** | **u 16..23, v 22..26**（8×5 亮青像素块） | `#4ce9ff`/`#22cfff`/`#28b3e8`/`#429bda`/`#419cda`；其余 (16..31,14..27) 区域为空 |

**悦灵 → 回响灵 改色映射（v0.3，成品 12 色；透明像素 728 px 与悦灵逐像素一致）**

| 部位（悦灵原色） | → 虚晶紫 |
| --- | --- |
| 双目 `#ffffff`（4 px） | → `v10 #fbf2fc` 近白偏粉紫的发光眼 |
| 头/身最亮面（`#80fcff`、`#9cfcff`、`#64fbff`、`#4df3f8`） | → `v8 / v9` 高光 |
| 身体亮面（`#4ce9ff`、`#3de0f7`、`#50d9ff`、`#46d0ff`、`#3ee5ea`） | → `v7` 亮面 |
| 身体主调（`#22cfff`、`#28b3e8`、`#28c7ff`、`#2cc9ff`、`#2cd5ec`、`#36d7ee`） | → `v6` 主色 |
| 中间调（`#1ea7db`、`#1bc4f3`、`#10c1ff`、`#4dabec`） | → `v5` |
| 下摆内层三色（`#2983d1` → `v4`、`#2e87d6` → `v5`、`#388cd9` → `v6`） | 自带渐层 |
| 手臂阴影（`#3487c0`→`v3`；`#429bda`/`#419cda`/`#429cda`→`v4`） | 暗面，保留体积感 |
| **翼膜块单独提亮**（仅 u16..23,v22..26）：`#28b3e8`/`#22cfff`→`v7`；`#4ce9ff`→`v8`；`#429bda`/`#419cda`→`v5` | v0.2→v0.3 的修改点：让翅膀比身体亮一档，像发光翼膜 |
| 手工晶光 8 粒 | 翼膜 3 粒：`(21,22)v10`、`(16,23)v9`、`(22,22)v9`；下摆内层 3 粒：`(9,19)v10`、`(4,20)v9`、`(0,21)v9`；额顶 2 粒：`(7,2)`、`(8,3)` 均 `v10` |

> v0.2 曾把 `#2983d1` 等三色误当「翅膀三色」、把下摆内层像素当「翼尖」；v0.3 按实测 UV 修正。

**Blockbench 5.2.4 预览验证（2026-12-22）**：本地 Windows Blockbench 5.2.4 + MCP 插件 1.10.1，新建 `modded_entity` 工程，按上表重建 7 个盒体 + 7 个骨骼组（root → head / body → 双臂 + 双翼），box_uv 32×32，套 `echo_wisp.png` 后用离屏视口（1024×1024，perspective 38°，fov 38）渲染；再把贴图临时换成官方 `allay.png` 在同一模型同一机位渲染对照。结果：**官方悦灵的青蓝版与回响灵紫色版轮廓、翼形、双目位置完全一致**（对照图 `preview/echo_wisp_blockbench.png`，原图 `preview/blockbench/`）。观感上 v0.2 的翼膜与身体同色偏暗 → v0.3 单独提亮翼膜后翅膀层次明显、更像发光翼；Blockbench 方向光下眼睛略偏灰属光照，游戏内 `AllayRenderer` 全亮时呈现 `#fbf2fc` 近白。

---

## 4. 资源清单（`out/assets/sails/`，共 14 PNG + 43 JSON）

**PNG（14）**
- `textures/block/`：`voidcrystal_block.png`、`voidcrystal_bricks.png`、`chiseled_voidcrystal_bricks.png`、`voidcrystal_lamp.png`、`voidcrystal_cluster.png`
- `textures/item/`：`void_shard.png`、`eye_of_echo.png`、`roasted_chorus_fruit.png`、`chorus_fruit_stew.png`、`chorus_mushroom_stew.png`、`vial_of_still_gaze.png`
- `textures/mob_effect/`：`blink.png`、`still_gaze.png`
- `textures/entity/`：`echo_wisp.png`（32×32，与悦灵 `allay.png` 同 UV）

**JSON（43）**
- `items/*.json` × 14：8 个 BlockItem + 6 个物品，均为 1.21.4+ 格式 `{"model":{"type":"minecraft:model","model":"sails:…"}}`
- `blockstates/*.json` × 8：4 个 `cube_all` 单变体；`voidcrystal_cluster` 复制 `amethyst_cluster` 的 6 向 `facing` 变体；`voidcrystal_brick_stairs` 复制 `purpur_stairs` 的 80 组合；`voidcrystal_brick_slab` 的 bottom/top/double（double 指向 `sails:block/voidcrystal_bricks`）；`voidcrystal_brick_wall` 复制 `tuff_wall` 的 multipart。
- `models/block/*.json` × 14：4 个 `minecraft:block/cube_all`；楼梯 `stairs` / `inner_stairs` / `outer_stairs`；台阶 `slab` / `slab_top`；墙 `template_wall_post` / `template_wall_side` / `template_wall_side_tall` / `wall_inventory`（`wall_inventory` 的 display 参数从原版 `tuff_wall_inventory` 克隆）；`voidcrystal_cluster` → `minecraft:block/cross`。
- `models/item/*.json` × 7：6 个纯物品 + `voidcrystal_cluster`（`item/generated`，`layer0 = sails:block/voidcrystal_cluster`，带 `display.head.translation [0,14,-5]`，与 `amethyst_cluster` 一致）。

**命名与父模型关键点**
- 楼梯/台阶贴图槽：`bottom` / `side` / `top` 全部 `sails:block/voidcrystal_bricks`；墙只有 `wall` 一个槽。
- 物品定义指向：普通方块 `sails:block/<id>`；墙 → `sails:block/voidcrystal_brick_wall_inventory`；簇 → `sails:item/voidcrystal_cluster`；6 物品 → `sails:item/<id>`。
- 已用 `validate_resources.py` 对 26.4.1 jar 解析通过：43 个 JSON 全部可解析，parent / model / texture 引用无缺失；14 张 PNG 尺寸合规（实体贴图 32×32）。

---

## 5. 交给 dev 的接入备忘

1. **注入方式**：`out/assets/sails/**` 里的每个文件对应一行 `resource-copy<TAB>源文件路径<TAB>assets/sails/...`，由 dev 在 `patches/client.patch` 里登记（美术不直接改补丁）。`client.jar` 内命名空间目录是 `assets/sails/...`，与 `assets/minecraft/...` 并列。
2. **图集**：`atlases` 的 directory source 已跨命名空间覆盖 `block/`、`item/`，**无需改图集 JSON**；新增 PNG 放进 `assets/sails/textures/block|item/` 即可。
3. **虚晶灯动画（可选）**：首版是静态 16×16。若想要原版海晶灯式呼吸光，可改成 16×80 五帧竖向条带 + `voidcrystal_lamp.png.mcmeta`（`{"animation":{"frametime":4,"interpolate":false}}`），模型不变；等游戏内看静态效果再决定。
4. **药水 `sails:blink`**：沿用原版 `minecraft:potion` 的 tint 机制（`items/potion.json` 的 `minecraft:potion` tint 或 26.4.1 的 PotionContents 颜色），v0.4 建议颜色 `#795c96`；喷溅/滞留/药箭沿用原版贴图。**待 dev 在 26.4.1 核实颜色注册入口**。
5. **回响灵刷怪蛋**：原版 `minecraft:spawn_egg` 模型 + 双色 tint（底 `#2e233d`、斑 `#bfa1d4`），不新增贴图。
6. **回响灵实体（悦灵改造路线）**：`assets/sails/textures/entity/echo_wisp.png` 已按悦灵 32×32 UV 出图，模型直接复用 `net.minecraft.client.model.animal.allay.AllayModel` / `AllayRenderer`（或继承后换贴图），无需手写盒模型；AI 按设计稿另写（8 血被动飞行、围绕遗迹/虚晶簇盘旋、受惊瞬移）。全亮微光建议在渲染层做（full-bright / 发光层），不要靠拉高贴图亮度。
7. **音效管线**：26.4.1 client.jar 内仍无 `.ogg` 与 `sounds.json` 可供参照的点（见技能 `08-mcse-format-facts.md`），未动。

---

## 6. 验收门

- [x] `validate_resources.py`：43 JSON 引用全部可解析；PNG 14 张尺寸合规（v0.4 重跑通过）。
- [x] 平铺检查（`preview/tiling_check.png`）：虚晶块 / 虚晶砖 / 雕纹 / 虚晶灯 3×3 无缝、明暗节奏成立。
- [x] 总览人工目检（`preview/overview_sheet.png`）：标题、标签无重叠；物品在 NEAREST 放大下轮廓可读。
- [x] 回响灵贴图对照（`preview/echo_wisp_vs_allay.png`）：同 UV、同透明区域（728 px），悦灵的明暗层次与双目保留，整体转为深靛紫；4 处晶光点缀已加。
- [x] **v0.4 的 Blockbench 复验（2026-12-22）**：Blockbench 白屏根因是 MCP 插件端口从 39271 回落到默认 3000（与 New API 冲突导致渲染进程崩溃）；恢复 `mcp_port=39271` 后正常。重建 `modded_entity` 工程（7 盒体 / 7 骨骼组）+ 套 v0.4 `echo_wisp.png`，以同一离屏机位（1024×1024，perspective fov 38°）重拍 hero 并补拍 back/front/top；同一模型临时换官方 `allay.png` 拍对照后恢复回响灵贴图（恢复后与首张 hero 逐字节一致）。观感：中调由亮蓝紫降为灰粉紫/兰紫（星尘夜紫 B 案），翼膜仍比身体亮一档、双目与额顶晶光清晰，与末地原版紫珀/末地天空的色域一致，不再有“紫水晶感”。对照板 `preview/echo_wisp_blockbench.png`、原图 `preview/blockbench/`（v0.3 归档为 `*_v03.png`）。
- [ ] **游戏内实装检查**（待 dev 注入后）：无紫黑缺图、创造标签页图标正常、虚晶簇十字模型与物品栏扁平图标正常、楼梯/台阶/墙朝向与 double 合并正常、方块放置亮度 15、效果图标在物品栏/状态栏 18×18 不糊。
- [x] **Blockbench 5.2.4 + MCP(39271) 实测（2026-12-22，回响灵）**：反编译 26.4.1 `AllayModel` 重建几何 → Blockbench 离屏渲染 → 与官方 `allay.png` 同机位对照 → 按观感提亮翼膜（v0.3）。`preview/echo_wisp_blockbench.png`。
- [ ] Blockbench 实测其余资源（方块/物品贴图在资源包里的 3D 观感）：等 dev 注入或本地资源包就绪后做。

---

## 7. 下一步（按优先级）

1. 回响灵：Blockbench 预览已确认形/色/翼膜层次；等 dev 用 `AllayModel`/继承类实装进游戏后看实机光效（full-bright + 末影粒子）再决定是否加青色眼眸反光。
   Blockbench 预览工程（Modded Entity：7 盒体/7 骨骼组 + echo_wisp.png 内嵌贴图）的复现：反编译几何见 §3.4；工程本身未另存交付文件（会话中曾被重启，恢复提示保留在本地 Blockbench Welcome）。
2. 游戏内首轮验收后按反馈修高光密度（虚晶块的斜向亮条若在实际材质下显得过密，就降到 6 处主高光）。
3. 虚晶灯动画帧（可选）；烤紫颂果糖霜位置若在物品栏缩小时看不清，就加粗到 2px。
4. 26.4.1 音效资源格式由 dev 确认后，再定回响灵/闪现音效名（不属贴图范围）。

---

## 8. 参考包索引（`reference/vanilla/`）

- **方块 40**：紫水晶系 6（block/budding/cluster/大中小芽）+ 紫珀/末地 9（purpur_block、purpur_pillar_side/top、end_stone、end_stone_bricks、end_rod、chorus_plant/flower/flower_dead、dragon_egg）+ 光源与玻璃 6（sea_lantern、glowstone、shroomlight、redstone_lamp_on、glass、tinted_glass）+ 砖/石材 19（quartz_bricks、chiseled_quartz_block、calcite、tuff_bricks、chiseled_tuff_bricks、deepslate_tiles/bricks、obsidian、crying_obsidian、sculk、prismarine 等）。
- **物品 22**：chorus_fruit、popped_chorus_fruit、mushroom_stew、rabbit_stew、beetroot_soup、suspicious_stew、ender_eye、ender_pearl、amethyst_shard、echo_shard、glass_bottle、honey_bottle、potion、potion_overlay、experience_bottle、dragon_breath、glow_ink_sac、glow_berries、nether_star、ghast_tear、phantom_membrane、shulker_shell。
- **效果图标 18**：night_vision、invisibility、glowing、levitation、slow_falling、conduit_power、darkness、luck、wind_charged、infested、oozing、weaving、speed、jump_boost、regeneration、absorption、blindness、water_breathing。
- **实体 8**：allay/allay.png(32×32，回响灵底图：29 色、728 透明像素、4 个白眼像素)、illager/vex.png(32×32)、enderman/enderman.png(64×32)、enderman_eyes、enderdragon/dragon.png(256×256)、dragon_eyes、endermite/endermite.png(64×32)、bat/bat.png(32×32)。
- **反编译参考（Blockbench 验证用）**：26.4.1 `AllayModel.java`（Vineflower 1.12.0 + JDK 21 反编译，见本地 `mcse-art-preview/lib/decomp/`；部分 class 大版本 69 = Java 25，Vineflower 1.11/1.12 可读）给出七盒体与 `setupAnim`；`AllayRenderer` 确认贴图 `textures/entity/allay/allay.png`、`RenderTypes::entityTranslucent`、光照 15。
- **模型/状态/物品定义 52**：见 `reference/vanilla/{models,blockstates,item_defs}/`（含 `cube_all`、`cross`、`stairs`/`inner_stairs`/`outer_stairs`、`slab`/`slab_top`、`template_wall_*`、`wall_inventory`、`item/generated` 等父模板与 `purpur_stairs`/`purpur_slab`/`tuff_wall`/`amethyst_cluster` 样例）。
- 接触表：`reference/contact_blocks.png`、`contact_items.png`、`contact_effects.png`、`contact_entity.png`（NEAREST 放大仅供比对，非游戏资源）。
- 原版动画提示：`sea_lantern.png` 实为 16×80 五帧竖向动画（带 `.mcmeta`），所以 lamp 参考的是它的「晶胞格」构图而不是单帧静态；`amethyst_cluster.png` 也带 `.mcmeta`（非必需，不影响我们静态簇）。