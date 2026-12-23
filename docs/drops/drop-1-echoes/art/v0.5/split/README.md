# v0.5g-split — 虚晶矿石（标准满方块）＋ 虚晶簇（独立方块）

> **给 dev 的直接接入版**。v0.5g 的 `blocks/voidcrystal_ore_p0..p5.png` 六张 atlas 是 Blockbench `modded_entity` 里
> 「矿基座 16×9×16 + 晶簇立板」的**合体预览图**，游戏里不要按合体块做。实装拆成下面两个方块，素材都在本目录。

## 1. 虚晶矿石 `sails:voidcrystal_ore` —— 标准满方块

- 形状：**16×16×16 标准立方体**（`elements` 单 cube，与 cube_all 等价）。
- 6 套变体：blockstate `preset=p0..p5` → `sails:block/voidcrystal_ore_p0..p5`（**只换顶面晶脉贴图**，形状不变）。
  - `ore/textures/block/voidcrystal_ore_pX_top.png`（16×16，世界方向顶面：上北下南左西右东；直接给 `up` 面默认 UV `[0,0,16,16]`）。
  - `ore/textures/block/voidcrystal_ore_side.png`（16×16，原版矿石纹理；`north/south/east/west/down` 都用它，默认 UV）。
  - `ore/models/block/voidcrystal_ore_pX.json`、`ore/blockstates/voidcrystal_ore.json` 已按 `sails:block/...` 命名空间写好。
- 权重（放置 / 自然生成时随机取 preset）：p0 30 · p1 25 · p2 25 · p3 12 · p4 15 · p5 18。
- 战利品：挖掘掉落 **虚晶石 `sails:voidcrystal`**；精准采集掉矿石本体（保留 preset，BlockState 值随掉落保留 / 用 `copy_state`）。

## 2. 虚晶簇 `sails:voidcrystal_cluster` —— 独立方块（只含立板）

- **模型不含矿基座**：`cluster/models/block/voidcrystal_cluster_p0..p4.json` 每个只有 1–2 个细盒体（立板），靠 `rotation.angle = ±45`（Y 轴）摆出斜向，与 Blockbench 预览里同一套数值（Blockbench 导出 Java 模型时 angle 不做取反）。
- 贴图：`cluster/textures/block/voidcrystal_cluster_{full,half,mini}.png`（各 16×16，sprite 贴在左上角：full 16×7、half 8×7、mini 5×5；立板只给 `north` / `south` 两面，UV `[0,0,w,h]`，其余面省略）。
- blockstate：`preset=p0..p4` → `sails:block/voidcrystal_cluster_p0..p4`（**没有 p5**：素面隐脉不长簇；也**不再有 facing**：只长在矿石顶面）。
- 几何 / 落点表：`geometry.json`（每个 preset 的 plates：`kind,w,h,len,y0,cx,cz,rot`，以及附着规则）。
- **附着规则（重要）**：
  - 只能存在于 `voidcrystal_ore` 的**顶面**（`canSurvive`：下方方块是 `voidcrystal_ore` 且其 `preset` 与本方块的 `preset` 相同；`p5` 无簇）。
  - 玩家对矿石顶面使用「虚晶簇」物品放置时：**自动把方块 `preset` 设为下方矿石的 preset**（若下方是 p5 则不允许放置）。自然生成同理。
  - 下方矿石被破坏 / 被活塞推动 / 命令改成别的 preset 时：晶簇掉落为物品（`sails:voidcrystal_cluster`）。
  - 碰撞 / 渲染：无碰撞箱（或随立板给很薄的 selection）、`noOcclusion`、cutout、非实心。
- 物品形态：仍用已有的扁平物品贴图 `assets/sails/textures/item/voidcrystal_cluster.png`（v0.5 版），item model 用 `item/generated`，不要直接套方块模型当图标。

## 3. 几何落点（已与 v0.5g 合体预览逐块对位一致）

| preset | 同名 | 权重 | 晶簇 plates（`kind` · 中心 x,z · Y 旋转 · 长 · 底部 y） |
| --- | --- | --- | --- |
| p0 | 原脉 · 双枝 | 30 | full (6.938, 8.063) −45° L16 y9 ＋ half (4.5, 12.0) +45° L8 y9 |
| p1 | 单斜 · 通贯 | 25 | full (6.938, 8.063) −45° L16 y9 |
| p2 | 反斜 · 通贯 | 25 | full (6.8, 6.8) +45° L16 y9 |
| p3 | 双斜 · 十字 | 12 | full (6.938, 8.063) −45° L16 y9 ＋ full (6.8, 6.8) +45° L16 y9 |
| p4 | 偏角 · 小簇 | 15 | mini (12.167, 4.833) −45° L5 y11（高 5，只占顶部 5px） |
| p5 | 素面 · 隐脉 | 18 | 无（`cluster_model: null`） |

盒体公式：`from [cx−len/2, y0, cz−0.5]` → `to [cx+len/2, 16, cz+0.5]`，`rotation {origin:[cx,y0,cz], axis:"y", angle:rot}`，北/南面贴对应 sprite。

**自检**：把导出的 cluster JSON 立板矩形按公式投影回 16×16 矿石顶面（`voidcrystal_ore_pX_top.png`），与 v0.5g 经 Blockbench 验证过的 `schematic_p0..p5.png` 叠合一致（不同点仅线框/填充叠加，mean diff ≤ 5.7/255）；见 `preview_split_board.png`。

## 4. 文件树

```
split/
  ore/
    textures/block/voidcrystal_ore_p{0..5}_top.png   # 世界方向顶面（上北）
    textures/block/voidcrystal_ore_side.png          # 原矿纹理（侧面 + 底面）
    models/block/voidcrystal_ore_p{0..5}.json        # 满方块 16³
    blockstates/voidcrystal_ore.json                 # preset=p0..p5
  cluster/
    textures/block/voidcrystal_cluster_{full,half,mini}.png
    models/block/voidcrystal_cluster_p{0..4}.json    # 仅立板；p5 无
    blockstates/voidcrystal_cluster.json             # preset=p0..p4
  geometry.json                                       # 几何 + 附着规则
  scripts/split_v05g.py · compose_v05g_split_board.py # 生成器（来自 MCSE-Art 工作区）
  preview_split_board.png
```

> 旧的 `blocks/voidcrystal_ore_p0..p5.png`、`presets_atlas.png`、`presets.json` 保留作 v0.5g 合体预览的留档（`presets.json` 里的 plates 仍是同一份几何数据源），**不用于游戏内接线**。
