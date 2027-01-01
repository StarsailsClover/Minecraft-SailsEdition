# Drop 1 实现实况（as-built）：末地回响 Echoes of the Void

> 状态：**实现实况 v2.6**，2027-01-02 按分支 `26.4.1-sails.5` 及工作区核对（含回响传送门遗迹·浮岛小生态、4×5 残破门框 / 明灯残冠 / 末地烛、岛上矿簇与末地外岛虚晶矿自然生成）。
> 初版设计稿 v1.0（2026-12-21）仅作历史存档；与开发 / 美工交流后的实际结果以本文为准。
> 代码依据：`content/src/`、`resources/`、`patches/client.patch`、`patches/server.patch`、`docs/drops/drop-1-echoes/art/v0.5/`、`CHANGELOG.md`。

## 0. 当前状态一览

| 部分 | 状态 |
| --- | --- |
| 已提交（`26.4.1-sails.5`，2026-12-25 前 HEAD `40cc269`） | 内容模块首版（v0.4 美术）与美术 v0.5 素材 staging；去模组化阶段一（并入 8 个原版创造标签页） |
| 已落地（2026-12-28，不升版本号，仍为 `26.4.1-sails.5`） | v0.5 资源接入与回响灵 v0.6 动画；虚晶矿石六预设与独立晶簇、虚晶石/精虚晶、回响砖、虚晶蛙明灯、虚晶蛙、虚晶望远镜、虚晶矛、回响灵「晶铃水母」新模型、`voidcrystal_lamp` 移除与资源改名；**回响传送门遗迹**（随机末地浮岛 + 水坑 + 虚晶蛙 + 紫颂树 + 回响灵 + **岛心 4×5 残破门框（3 缺块变体）/ 虚晶蛙明灯与台阶半砖残冠 / 末地石砖紫珀平台 / 固定战利品箱子 / 岛面虚晶矿石簇（正面与两侧优先）/ 2 根末地烛**）；**末地外岛虚晶矿自然生成**（`sails:voidcrystal_outcrops`，`chance=32`，表层矿块嵌入末地石 + 1–3 格表层矿簇 + 1–4 格内部埋藏矿脉）；回响灵坠落伤害修复；浮岛生态重载重复修复 |
| 尚未实现 | 星陨遗迹（structure / NBT 模板 / 战利品表 / 自然生成）；回响之眼指向新结构 |

## 1. 与初版设计稿 v1.0 的差异

| 项目 | 初版设计稿 v1.0 | 实际实现（as-built） |
| --- | --- | --- |
| 星陨遗迹 | 外岛稀有结构 + 战利品箱 | **未落地**；回响之眼的定位标签 `sails:eye_of_echo_locatable` 目前只有 `minecraft:end_city` |
| 回响传送门遗迹 | 未提及（由用户原创浮岛结构升级为正式世界生成内容） | **已完整落地**（2026-12-26 细化）：`sails:echo_portal_ruin` 是自定义 `Structure`（非 Jigsaw），在末地真正虚空处用原版 `EndIslandFunction` + `BlendedNoise` 生成不规则浮岛、水坑与生态；岛心生成 4×5 残破门框（3 套缺块矩阵，回响砖/虚晶块/虚晶砖/黑曜石，顶置虚晶蛙明灯与台阶半砖残冠）、9×9 切角末地石砖+紫珀平台、1 个固定战利品箱子、正面与两侧优先的虚晶矿石+晶簇、以及每岛随机 2 根末地烛 |
| 回响灵 | 星陨遗迹自带生成、环境指示生物、Allay 骨架重染 | 实体 + 刷怪蛋，并随「回响传送门遗迹」浮岛小生态自然生成（每约 30 格² 一只，2–10 只，围绕中心 1–2 个簇聚集，非均分圆环）；v0.5 改为自建「晶铃水母」模型（64×64、14 盒体 5 组），不再是 Allay 骨架换色 |
| 虚晶矿石 | 只有「虚晶簇」 | 新增 6 个顶面晶脉预设 `voidcrystal_ore_p0..p5`（原 `voidcrystal_block` 复合矿块改名而来），挖掘掉 **虚晶石**；随回响传送门遗迹岛面与末地外岛 `sails:voidcrystal_outcrops` 露头自然生成 |
| 虚晶块 | 虚晶碎片 ×4 合成 | 改名后的「真·储存块」：虚晶石 ×4（2×2）→ 虚晶块 ×1 |
| 虚晶砖 | 虚晶块 ×4 → 虚晶砖 ×4 | 虚晶块 ×4（2×2）→ 虚晶砖 **×1**；雕纹：虚晶砖 ×2（竖排）→ ×1 |
| 虚晶灯 | 15 级光，玻璃 + 虚晶碎片合成 | 更名 **虚晶蛙明灯** `voidcrystal_froglight`（蛙明灯式 side/top，亮度 15）；**不再合成**，由虚晶蛙吃下末影螨后产出 |
| 虚晶蛙 | 无 | 新生物 `voidcrystal_frog`：原版温带蛙 48×48 贴图重染 + `FrogModel` 复用，10 血，可繁殖；吃掉末影螨 60 tick 后掉落 1 个虚晶蛙明灯，冷却 6000 tick |
| 末影螨 | 无 | 新增刷新规则：末地紫颂植物/花旁玩家活动（每 100 tick 检查，8% 概率）与破坏紫颂植物/花（25% 概率）时生成，带附近数量上限 |
| 回响砖 | 无 | 新增方块组 `echo_bricks` + 台阶/楼梯/墙：虚晶块 ×2 + 下界砖 ×2 → 回响砖 ×1 |
| 虚晶石 / 精虚晶 | 无 | 新物品：`voidcrystal`（虚晶石，挖矿掉落，受时运影响）、`refined_voidcrystal`（精虚晶，虚晶石熔炉烧炼，0.7 经验） |
| 虚晶望远镜 | 无 | 新物品 `voidcrystal_spyglass`：精虚晶 + 铜锭 ×2（原版望远镜配方），机制上做原版望远镜的 2× 视野（FOV 0.05 对比原版 0.1） |
| 虚晶矛 | 无 | 新物品 `voidcrystal_spear`：虚晶簇 + 木棍 ×2 对角配方，使用原版矛组件（ToolMaterial：耐久 1950、挖掘速度 8、伤害 4） |
| 回响之眼 | 指向末地城 + 星陨遗迹 | 仍只有 `minecraft:end_city`；其余行为同初版（末地维度、耗 1 虚晶碎片、不碎裂、40 tick 冷却、每玩家 1 枚） |
| 闪现 | 固定 4 格，潜行+跳跃，10 tick | 同初版；实现为沿朝向水平方向同 Y 位移，13 个方块黑名单标签，旁观/骑乘/睡觉/离地拒绝 |
| 静视 | 末影人不被直视激怒 | 同初版：`Enderman.isBeingStaredBy` 内 `isLookingAtMe` 静态转发到 `SailsHooks.isLookingAtMe` |
| 烤紫颂果 | 5–30 格安全传送，饱食 6 / 饱和 4.8 | 同初版数值，使用原版 `TeleportRandomlyConsumeEffect`（半径 30、安全落点） |
| 紫颂果煲 / 蘑菇炖 / 静视之瓶 | 0:45 / 0:30 / 1:00 | 同初版；900 / 600 / 1200 tick，返碗/玻璃瓶 |
| 闪现药水 | 3:00，红石延长 | `sails:blink` 3600 tick、`sails:long_blink` 9600 tick；6 条数据驱动酿造配方（爆裂紫颂果、红石、火药、龙息） |
| 回响之眼战利品 | 星陨遗迹箱子 | 仅 `chests/end_city_treasure` 追加 6% 静视之瓶池（`patches/json/drop1_end_city_loot_add.json`） |
| 运行时修补 | 未列 | 新增 `sails` 命名空间暴露（client/server 两处 `exposeNamespace` 静态转发）、`DefaultAttributes.validate` 属性放行、客户端渲染注册 hook、`Frog.canEat` 转发（2 处）、末影螨刷新 hook（2 处）、望远镜 FOV/`isScoping` 转发（3 处）、`ServerPlayer.tick` 额外 hook；服务端 bundler 嵌套 jar 打补丁支持 |

## 2. 当前内容清单

### 方块（18 个）

| 分组 | IDs | 中文名 |
| --- | --- | --- |
| 虚晶矿石（6 预设） | `sails:voidcrystal_ore_p0..p5` | 虚晶矿石（原脉·双枝 / 单斜·通贯 / 反斜·通贯 / 双斜·十字 / 偏角·小簇 / 素面·隐脉）；权重 30 / 25 / 25 / 12 / 15 / 18 |
| 虚晶建材 | `sails:voidcrystal_block`、`sails:voidcrystal_bricks`、`sails:chiseled_voidcrystal_bricks` | 虚晶块、虚晶砖、雕纹虚晶砖 |
| 虚晶砖变体 | `sails:voidcrystal_brick_stairs` / `_slab` / `_wall` | 虚晶砖楼梯 / 台阶 / 墙 |
| 回响砖系列 | `sails:echo_bricks` + `sails:echo_brick_stairs` / `_slab` / `_wall` | 回响砖、回响砖楼梯 / 台阶 / 墙 |
| 光源与晶簇 | `sails:voidcrystal_froglight`、`sails:voidcrystal_cluster` | 虚晶蛙明灯（15 光）、虚晶簇 |

> `voidcrystal_lamp` 已删除并入 `voidcrystal_froglight`。矿石、虚晶簇、虚晶蛙明灯与所有建材都在 `sails:voidcrystal_blocks` 标签内；`sails:voidcrystal_cluster` 的掉落为 2–4 虚晶碎片（精准采集掉本体）。

### 物品

| 分类 | IDs | 说明 |
| --- | --- | --- |
| 材料 | `sails:void_shard`（虚晶碎片）、`sails:voidcrystal`（虚晶石）、`sails:refined_voidcrystal`（精虚晶） | 虚晶碎片：回响灵 1–2（抢夺 +0–1）、虚晶簇 2–4；虚晶石：挖虚晶矿石（受时运影响）；精虚晶：虚晶石熔炉烧制（0.7 exp） |
| 装备/工具 | `sails:voidcrystal_spyglass`（虚晶望远镜）、`sails:voidcrystal_spear`（虚晶矛） | 望远镜 = 原版 2× 视野；矛使用原版 spear 组件（材料耐久 1950、挖掘速度 8、攻击伤害 4） |
| 探索 | `sails:eye_of_echo`（回响之眼） | 消耗 1 虚晶碎片（创造不耗），定位最近末地结构（当前仅 `minecraft:end_city`），2 秒冷却、单枚飞行、不碎裂可收回 |
| 食物 | `sails:roasted_chorus_fruit`、`sails:chorus_fruit_stew`、`sails:chorus_mushroom_stew` | 见下表 |
| 药水/瓶 | `sails:vial_of_still_gaze`（静视之瓶）、`sails:blink` / `sails:long_blink`（药水注册名） | |
| 刷怪蛋 | `sails:echo_wisp_spawn_egg`、`sails:voidcrystal_frog_spawn_egg` | 均并入原版 `spawn_eggs` 创造标签页（不再有独立 `sails:main` 页） |

### 食物与药水数值

| 物品 | 饱食 / 饱和 | 效果 | 堆叠 / 容器 |
| --- | --- | --- | --- |
| 烤紫颂果 | 6 / 4.8（alwaysEdible） | 原版随机传送（半径 30，安全落点，消摔落伤害） | 64 |
| 紫颂果煲 | 8 / 9.6 | 闪现 900 tick（0:45） | 1 / 返还碗 |
| 紫颂蘑菇炖 | 6 / 7.2 | 静视 600 tick（0:30） | 1 / 返还碗 |
| 静视之瓶 | 0 | 饮用后 静视 1200 tick（1:00） | 1 / 返还玻璃瓶 |
| 闪现药水 | — | `blink` 3600 tick（3:00）、`long_blink` 9600 tick（8:00）；可喷溅/滞留/药箭 | 酿造配方 6 条（爆裂紫颂果 + 红石 + 火药 + 龙息，数据驱动） |

## 3. 配方汇总（按当前资源 JSON）

- 虚晶块：虚晶石 ×4（2×2）→ 1
- 虚晶砖：虚晶块 ×4（2×2）→ 1
- 雕纹虚晶砖：虚晶砖 ×2（竖排）→ 1
- 回响砖：虚晶块 ×2（上排）+ 下界砖 ×2（下排）→ 1
- 虚晶砖 / 回响砖的 楼梯（6 砖→4）、台阶（3 砖→6）、墙（6 砖→6）+ 切石机（仅楼梯/台阶/墙）
- 精虚晶：熔炉 虚晶石 → 1（200 tick，0.7 exp）
- 虚晶望远镜：精虚晶 + 铜锭 ×2（同原版望远镜排布）→ 1
- 虚晶矛：虚晶簇 + 木棍 ×2（对角排布，原版矛通用配方）→ 1
- 虚晶蛙明灯：**无合成配方**，仅由虚晶蛙吃末影螨后掉落
- 紫颂果煲：紫颂果 + 爆裂紫颂果 + 碗（无序）；紫颂蘑菇炖：紫颂果 + 棕色蘑菇 + 碗（无序）；烤紫颂果：熔炉/烟熏炉 爆裂紫颂果 → 1

## 4. 生物

### 4.1 回响灵 `sails:echo_wisp`
- 被动飞行，8 血；`MobCategory.AMBIENT`，体型 0.5×0.5；创造栏有刷怪蛋，同时随「回响传送门遗迹」浮岛小生态自然生成（每约 30 格² 一只，2–10 只，围绕中心 1–2 个随机簇锚点聚集、岛面上方 3–5 格，避让紫颂树）。
- AI：记录家点 `homePos`（16 格半径），每 80 tick 在 8 格内寻找 `sails:voidcrystal_cluster` 作为盘旋中心（找不到就绕家点）；盘旋 2.4–3.6 格半径的环绕飞行 + 每 4 tick 末影粒子。
- 受惊：玩家进入 4 格内或受击时，8 次尝试传送至 8–16 格内的合法落点（需区块加载、双脚空气、脚下实心非液体），冷却 30 tick，随后 40 tick 逃离飞行；传送有末影人音效与粒子。
- 坠落免疫：`noGravity` 飞行仍会在向下漂移时累积 `fallDistance`，此前未覆写坠落伤害且不免疫摔落，落到方块（尤其瞬移到地面时）会一次性受累计坠落伤害而暴毙（8 血可能直接死亡）。2026-12-25 已覆写 `causeFallDamage` 返回 `false`，并在 `aiStep()` 末尾 `resetFallDistance()`；修复后存档内 10 只回响灵均保持 8/8 血。
- 渲染：v0.5 自建模型 `EchoWispModel`（14 盒体 5 组，64×64 贴图「晶铃水母」），全亮渲染（15 级）；不再复用 Allay 模型。
- 掉落：`sails:void_shard` 1–2 + 抢夺每级 0–1；音效用悦灵音效。

### 4.2 虚晶蛙 `sails:voidcrystal_frog`
- 继承原版 `Frog`，复用 `FrogModel` + 星尘夜紫重染 48×48 贴图；10 血，温带蛙体型；可繁殖（后代为虚晶蛙）。
- 随「回响传送门遗迹」每个水坑自然生成 1 只（选水坑岸边非水、未占用岛面格），五个水坑对应五只；实体可像普通生物一样游走或被清理，区块重新加载时由 `ServerLevel.startTickingChunk` hook 按原布局补足缺失的个体（未加载区块不计算）。
- 吃下末影螨后 60 tick 在头顶掉落 1 个 `sails:voidcrystal_froglight`，下次掉落冷却 6000 tick；状态（`FroglightDropTick` / `NextFroglightTick`）持久化保存。
- `Frog.canEat` 被静态转发，使末影螨进入青蛙捕食目标（`FrogAttackablesSensor`、`ShootTongue` 两处）。

### 4.3 末影螨刷新（v0.5 新增）
- 紫颂树旁玩家活动：`ServerPlayer.tick` 每 100 tick 检查一次，仅末地、非旁观，8% 概率触发；玩家 10 格范围内需有紫颂植物/花；24 格内末影螨存活数 < 3 才生成。
- 挖掘紫颂树：`Block.playerDestroy` 在破坏 `chorus_plant` / `chorus_flower` 时 25% 概率生成；24 格内上限 4。
- 刷新时带末影螨音效与粒子。

### 4.4 回响传送门遗迹 `sails:echo_portal_ruin`（2026-12-25，浮岛小生态与遗迹本体）
- 自定义 `Structure`（非 Jigsaw），结构 ID `sails:echo_portal_ruin`，结构组 `sails:echo_portal_ruins`：`random_spread`，spacing 32 区块 / separation 12 区块 / salt 20832401 / triangular / weight 1；生成步骤 `surface_structures`，`terrain_adaptation: none`。
- 生物群系标签 `sails:has_structure/echo_portal_ruin`：`minecraft:end_highlands`、`end_midlands`、`end_barrens`（已移除 `small_end_islands`，避免与原版 `end_island` 小圆盘 feature 岛重叠；不含主岛 `minecraft:the_end`）。
- 选址：锚点取当前区块中心 `(chunkPos.getBlockX(8), getBlockZ(8))`；先用 `couldValidBiomeExistInTerrainColumn` 确认群系，再用原版 `getBaseColumn(...).findTopSolidBlockY()` 以步长 7 扫描半径 21 格内的 25 个采样点，要求全部为虚空（无天然末地地形），因此浮岛只会生成在天然外岛之间的真实空隙中；`topY = 58 + random(0..9)`（与天然外岛同高，不再抬高悬空）。若 `topY > maxY - 24` 则跳过。
- 岛体：复用原版末地地形语言——`EndIslandFunction` 高度场（自建 `CompileContext`，`LegacyRandomSource(seed)`，8 格晶格双线性采样）+ `BlendedNoise(0.25, 0.25, 80, 160, 4)` 3D 噪声 + 原版 `slideEnd` 垂直包络（`MASK_BIAS=0.30`、`BASE_NOISE_WEIGHT=0.60`、`VERTICAL_SCALE=2.5`、`BASE_NOISE_SPREAD=4`、`MASK_RADIUS=22`）；取 8 邻域 BFS 主连通体，面积目标 ≥280 格（自适应最多 6 轮）；按质心平移并记录顶/底偏移。生成片段包围盒为水平半径 24、竖直 `topY-26..topY+20`，NBT 保存 `LayoutSeed/CenterX/TopY/CenterZ`。
- 遗迹净空：`RUIN_CLEAR_RADIUS = 6.0` 格；水坑最小半径 7.0 格、紫颂树基最小半径 7.2 格且 `treeFits` 要求所有树方块离岛心 ≥7.0 格、回响灵簇锚点 7.2–8.6 格且水平半径 ≥6.6 格。
- **遗迹本体（2026-12-25 落地）**：岛心 9×9 切角平台（四角切去，共 77 个平台格）；`floorY` 取平台覆盖列中的最高岛面，四角切去列不参与，低侧从原岛面以上用末地石砖填地基，平台顶面位于 `floorY`、可站立面 `baseY = floorY + 1`，生成片段会覆盖原岛顶面。平台主料 `end_stone_bricks`（44），紫珀边环与嵌条 `purpur_block` / `purpur_pillar` / `purpur_stairs` / `purpur_slab`，正面 +z 三格宽 `end_stone_brick_stairs` 入口，边框残缺处用 `end_stone_brick_slab` / `purpur_slab` / `purpur_stairs`，内嵌 `chiseled_voidcrystal_bricks`、`voidcrystal_bricks`、`voidcrystal_block`。平台上方（`baseY`）有背面 `end_stone_brick_wall`（x=-2,-1）+ `echo_brick_wall`（x=1）+ `voidcrystal_brick_wall`（x=2）低墙、+x 侧 3 格 `iron_bars` 残栏（N/S 连接状态预先写好）、后侧 `echo_brick_wall` / `voidcrystal_brick_wall` 单柱、散落 `echo_brick_slab` / `voidcrystal_brick_slab` 与两段 `echo_brick_stairs` / `voidcrystal_brick_stairs` 残件；所有楼梯/墙/栏杆状态在放置前按旋转写好，不依赖邻接更新。
- **残破门框（2026-12-26，4×5 缺块版）**：外轮廓宽 4 格、高 5 格（四角共享，x=-2..1、z=0、y 相对 `baseY` 为 0..4），内部留出 2×3 门洞；3 套缺块矩阵变体（`.` 同时表示门洞与缺口，O=黑曜石、E=回响砖、B=虚晶砖、V=虚晶块）：
  - V0「断角残门」：`OEB.` / `V...` / `O..E` / `B..B` / `OEVO`（12 格；右上角缺、右柱上段断开）；
  - V1「咬口残门」：`BVEO` / `V...` / `E...` / `B..O` / `OBEV`（12 格；右柱中上段缺两格）；
  - V2「断肩残门」：`EOBV` / `...E` / `O..E` / `B..O` / `BVOE`（13 格；左柱上段缺一格，左上角悬挂于顶梁）。
  整体随机 4 向旋转；不放置传送门方块。
- **门顶残冠**：紧贴门框顶行上方一层（`baseY+5`，z=0），固定并排 2 个 `voidcrystal_froglight` 于 x=-1、0（替代原版下界传送门遗迹顶部的金块）；两侧按变体配置 `echo_brick_stairs` / `voidcrystal_brick_stairs`（高侧朝门中心：左 x=-2 用 EAST、右 x=1 用 WEST）或 `echo_brick_slab`，并在其中一个明灯顶上压一块 `echo_brick_slab` / `voidcrystal_brick_slab` 作为残破压顶；V0 因右上角/右柱已缺，不再在右侧放台阶，避免悬空。
- **末地烛**：每座岛固定随机生成 `END_RODS_PER_ISLAND = 2` 根竖直 `minecraft:end_rod`，立于岛面 `surfaceY+1`；优先在距岛心 7.0–16.0 格内选取两根间距 ≥6 格的岛面列（最多 3 轮逐级放宽到最小半径 6.2、间距 4/2 格），避开平台、水坑、紫颂树 `wy..wy+2`、矿石/碎板占用列与厚度 <2 的列；最后遍历全部岛面列兜底，确保恰好 2 根。
- **固定战利品箱子**：本地坐标 `(2, baseY, 2)` 生成 1 个 `minecraft:chest`，初始朝向 NORTH 并随遗迹旋转；`postProcess` 在箱子所属区块用 `level.getBlockEntity` 取得世界生成期箱子实体，写入 `LootTable = sails:chests/echo_portal_ruin` 与确定性 `LootTableSeed`。战利品表 `data/sails/loot_table/chests/echo_portal_ruin.json`：主池 2–3 抽（虚晶碎片 1–3、虚晶石 2–5、黑曜石 1–3、紫颂果 2–5、末影珍珠 1–2、烤紫颂果 1–2），稀有池 1 抽（精虚晶 1–2 权重 9、静视之瓶 5、回响之眼 4、空 62）。
- **地面铺地**：平台外环（切比雪夫距离 >4 且水平半径 5.0–6.8 格）按 `oreGround` 分支生成嵌入岛面的虚晶矿石+正上方同 preset 虚晶簇：`oreGround=true` 5–7 处、`oreGround=false` 3–4 处；放置顺序先保证正面 1 处（本地 `+z`，`ldz>=3 && |ldx|<=3`），再保证左右两侧各 1 处（`ldx<=-4` / `ldx>=4` 且 `ldz<=3`），剩余由通用环带补足；矿石点间距 <2 格避开，避开水坑、岛体缺口、紫颂树与占用列，矿石替换表层末地石格 `surfaceY`（与岛面齐平嵌入）并在 `surfaceY+1` 放同 preset `voidcrystal_cluster`。碎板：`oreGround=true` 3 块、否则 6 块 `end_stone_brick_slab` / `purpur_slab` / `echo_brick_slab` / `voidcrystal_brick_slab`。
- **末地外岛虚晶矿自然生成（2026-12-28 调整）**：`VoidcrystalOutcropFeature`（`sails:voidcrystal_outcrop`，`MapCodec.unit`）；placed_feature `sails:voidcrystal_outcrops` = `rarity_filter chance=32` → `in_square` → `heightmap MOTION_BLOCKING` → `biome`，通过 4 条 biome json-patch 注入 `end_highlands` / `end_midlands` / `end_barrens` / `small_end_islands` 的 `features` index 9（`small_end_islands` 保留 index 0 的原版 `end_island_decorated`），主岛 `the_end` 不加。仅当目标格与上方格均为空气/可替换、下方为 `end_stone` 时触发：将目标格下方的表层末地石格本身替换为 `sails:voidcrystal_ore[p0..p4]`（矿块嵌入地面、与岛面齐平，不再向上凸出），并在目标空气格放置同 preset `sails:voidcrystal_cluster`；同时每次触发都会在表层下方末地石内部生成 1–4 格同 preset 连通埋藏矿脉（`origin.y-2..origin.y-8`，只替换上方为实心非可替换方块的末地石，不带晶簇，不露出坡面/空气）；每次触发最多 1–3 处表层矿簇，邻格在 origin 水平 ±2、竖直 +1..-2 内寻找露天末地石顶，避让紫颂树/水/非末地石覆盖。`SailsContent.bootstrap` 注册 `FEATURE_TYPE`。
- 水坑：数量 `clamp(round(area / 50), 1, 5)`，单坑 4–7 格；要求同列厚度 ≥2 且同一 `surfaceY`，以随机四邻生长（邻居权重 0.55 + 随机 1.55，仅轻微偏好贴边）得到紧凑但带凹口的不规则小水洼；嵌在岛面内一格深，水下方为末地石，水坑间最小间距 3 格。为保证方块扰动后水不外流，每个候选水格还必须满足：其紧邻 8 格在水面高度必须是同池水或高度不低于水面的实心岛面（形成一圈实心池壁），且切比雪夫距离 2 格内的所有列都必须存在于岛体（离岛缘至少留 2 格余量）；内部空间不足时宁可少生成水坑，也不把水坑放到岛缘。
- 虚晶蛙：每个水坑岸边选 1 个非水、未占用岛面格生成 1 只（每坑 1 只）；实体的区块恰好在其所属区块的 `postProcess` 创建，不跨区块重复/截断。
- 紫颂树：数量 `clamp(round(area / 50), 1, 5)`；调用原版 `ChorusPlantFeature.place`（动态代理 `WorldGenLevel` 捕获其 `setBlock` 写入，等价于 `ChorusFlowerBlock.generatePlant`）生成完整紫颂树，再由 `treeFits` 校验包围盒、岛心净空（`RUIN_CLEAR_RADIUS + 1.0 = 7.0` 格）、不与岛面水坑或邻近树相邻，通过后写回区块；树基落在岛面末地石上。
- 回响灵：数量 `clamp(round(area / 30), 2, 10)`；在距岛心 7.2–8.6 格处取 1–2 个随机簇锚点，每只按 `random^1.5 * 3.0` 偏移，拒绝水平半径 <6.6、水格、离岛/无列的位置；y 取所在列 `surfaceY + 3..5`，遇树向上避让；不再使用均分角度圆环。
- 存档与重载补生成：首次生成按所属区块在 `postProcess` 内创建实体；同时 `patches/client.patch` / `patches/server.patch` 注入 `ServerLevel.startTickingChunk(LevelChunk)` entry hook → `EchoPortalRuinPiece.onChunkStartTicking` 登记待检查片段，以及 `ServerLevel.tick(BooleanSupplier)` before-return hook → `EchoPortalRuinPiece.onLevelTick`。仅在末地触发，以区块中心 `(cx, 64, cz)` 为探针经 `StructureManager.getStructureWithPieceAt` 定位片段并按岛去重；`onLevelTick` 每 tick 等待片段包围盒覆盖的全部区块已加载且 `level.areEntitiesLoaded(chunkPos.pack())` 为真（26.4.1 实体保存在独立 `entities` 区域并异步反序列化，避免刚进入 ticking 时误判为 0），再对整个岛体 AABB 统计存活 `VoidcrystalFrog` / `EchoWisp` 总数并按最近槽位认领，只对未认领且仍缺失的槽位补生成；等待超时 200 tick 后放弃。仅补实体，不重新铺设水坑或树；区块未加载时不会触发任何扫描或生成。
- 实机验证（2026-12-25，MDL 实例 `sails-26.4` + Despotes，`26.4.1-sails.5`，New World 新岛中心 `(197336, 198328)`）：在天然大岛之间的真实空隙生成 `TopY=60` 的浮岛，实际表面高度 y44–63（与天然外岛同层），5 个水坑面积 6/5/5/5/5 格、全部一格深、水面 y60/61，5 棵紫颂树（5 个连通簇，共 12 朵紫颂花）；区块卸载前清理 5 只虚晶蛙 + 10 只回响灵，离开卸载再返回后按原布局补回 5 只虚晶蛙 + 10 只回响灵，再次卸载重载不会叠加；首次加载未见重复实体。
- 水坑内嵌约束验证（2026-12-25，New World 另一座新岛中心 `(299768, 301272)`，`TopY=64`）：4 个连通水坑面积 4/7/5/5 格、共 21 个水格全部位于 y64 一格深；离线逐格校验每个水格紧邻 8 格均为末地石或同池水（异常 0 格），2 格余量内列均属岛体，坑间不连通；实机俯视确认水坑全部完整嵌入岛体内部，池壁一圈末地石，离岛缘有安全间隔。
- 实体重复修复验证（2026-12-25，同岛 `(299768, 301272)`）：旧逻辑曾在该岛累积 12 只虚晶蛙 / 30 只回响灵（3 份完整布局，回响灵按 `HomePos` 为 10 个刷点各 3 只），根因是实体异步加载未完成时按单区块误判为 0 并整套补生成，且跨区块游走会导致单区块统计漂移。改为整岛总数对账并等待实体加载完成后：清空全部两族实体，离岛卸载再返回补回 4 只虚晶蛙 + 10 只回响灵；再次卸载重载仍为 4 + 10；再击杀 1 只虚晶蛙后卸载重载只补回 1 只（4 + 10）；卸载时落盘实体 NBT 复核为 4 只虚晶蛙 + 10 只回响灵。
- **遗迹本体实机验证（2026-12-25，New World 新岛 `(498776, 499272)`，`floorY=65`/`baseY=66`）**：自然生成的遗迹经区块落盘解析核对——平台 77/77 格齐全；门框为 `残拱` 变体（随机旋转 180°），含黑曜石 5、回响砖 10、虚晶砖 9、虚晶块 2、雕纹虚晶砖 4；平台含 `end_stone_bricks` 44、`purpur_block` 12、`purpur_pillar` 5、`purpur_slab` 1、`purpur_stairs` 1、`end_stone_brick_slab` 4、`end_stone_brick_stairs` 3、`end_stone_brick_wall` 2、`iron_bars` 3、虚晶系内嵌/残件；箱子唯一 1 个，`minecraft:chest` 方块实体坐标为 `(498774, 66, 499270)`，`LootTable = sails:chests/echo_portal_ruin`；地面 4 处 `voidcrystal_ore` 与 4 个同 preset `voidcrystal_cluster` 一一配对（0 处错配）；水坑距岛心最近 7.0 格、无侵入平台；生态实体落盘为 5 只虚晶蛙 + 10 只回响灵。`/loot give @s loot sails:chests/echo_portal_ruin` 实测掉出 3 件战利品，战利品表可正常加载。另一自然生成样本验证 `缺角方门` 变体、`oreGround=false` 地面分支（1 处虚晶矿石+晶簇）与固定箱子。
- **4×5 门框、冠饰与末地烛实机验证（2026-12-26，New World 新岛中心 `(560280, 561304)`，`floorY=64`/`baseY=65`，旋转 180°）**：区块落盘解析确认门框平面 `z=561304`、`y=65..69`、`x=560279..560282`，14 个框格齐全、内部 6 格为空气，材质为黑曜石 4 / 回响砖 4 / 虚晶砖 3 / 虚晶块 3；门顶 `y=70` 并排 2 个 `voidcrystal_froglight` 位于 `(560280,70,561304)` 与 `(560281,70,561304)`，配 `echo_brick_stairs` 与半砖压顶（`(560281,71,561304)`）形成残冠；全岛恰好 2 根末地烛，位于 `(560269,62,561310)` 与 `(560288,64,561303)`，下方均为末地石、上方为空气且避开平台/水坑/紫颂树/矿石；固定箱子 1 个位于 `(560278,65,561302)`，`LootTable = sails:chests/echo_portal_ruin`；岛面另一个 5 格水坑对应 1 只虚晶蛙，回响灵 9 只。MDL/Despotes 实机截图确认缩小后的门框、明灯冠饰与两处末地烛可见。
- **残破门框与岛上矿簇实机复核（2026-12-26，New World 新区域 120 万坐标，新岛中心 `(1200888, 1197208)`，`floorY=68`/`baseY=69`，旋转 270°/逆时针 90°，正面 `+x`）**：`r.2345.2338.mca` 解析确认门框落在 `x=1200888`、`z=1197207..1197210`、`y=69..73`，为 V2「断肩残门」变体：13 格实体（回响砖 4 / 黑曜石 4 / 虚晶砖 3 / 虚晶块 2），断口在本地左柱上段即世界 `(1200888, 72, 1197210)`，其上方 `(1200888, 73, 1197210)` 的回响砖仍挂在顶梁上；门顶 `(1200888, 74, 1197208/1197209)` 并排 2 个虚晶蛙明灯 + 残冠半砖/楼梯，箱子 `(1200890, 69, 1197206)`，末地烛 `(1200879, 68, 1197204)` 与 `(1200894, 69, 1197203)`。岛面实测 5 处凸起的 `voidcrystal_ore` + 正上方同 preset 晶簇：`(1200884, 68, 1197213)`、`(1200887, 67, 1197213)`、`(1200889, 67, 1197202)`、`(1200893, 68, 1197212)`、`(1200894, 68, 1197207)`，其中正面 `+x` 方向 6 格处的 `(1200894, 68, 1197207)` 清晰可见。实机截图 `.devlogs/v05-probe/broken-front-clean.png`、`broken-ore-front-clean.png`、`broken-island-clean.png` 确认断柱/悬角、矿块 X 晶脉与晶簇、岛面矿簇分布。
- **末地外岛虚晶露头实机复核（2026-12-26）**：初版在 `r.2345.2338.mca` 同一区域 21×21 区块中确认 39 对矿簇自然触发，但“替换表层末地石”导致矿石方块与地面齐平、外观接近晶簇直接长在末地石上；改为矿石立在末地石顶面之上 1 格后，在全新坐标 `(2500000, 2500000)` 生成的 `r.4882.4882.mca` 扫描 17×17 区块复核：14 个 `sails:voidcrystal_ore` + 14 个 `sails:voidcrystal_cluster`，全部晶簇位于矿石正上方一格，示例矿脉 `(2499623,59,2499608)`、`(2499623,59,2499609)`、`(2499625,60,2499609)`；实机截图 `.devlogs/v05-probe/outer-outcrop-natural-clean.png` 确认矿石方块（X 晶脉）凸出末地石 1 格、晶簇立于矿石顶面。`/place feature sails:voidcrystal_outcrop 1200884 60 1197072` 亦验证了同一 Feature 的手动触发放置。
- **外岛虚晶矿调整实机复核（2027-01-02，MDL 实例 `sails-26.4` + Despotes `v26.13-Alpha.2`，`26.4.1-sails.5`，New World 新区域 320 万坐标 `r.6250.6250` 等）**：构建 39 个 class 并通过 `mdl patchset apply`；进入新区域生成并保存退出后解析区块，确认 `VoidcrystalOutcropFeature` 已按 12-28 方案运行。示例矿脉位于 `(3200060, 60~58, 3200091)`：地表矿 1 格 `(3200060,60,3200091)` 替换表层末地石、顶面与岛面齐平，正上方 `(3200060,61,3200091)` 为同 preset 晶簇；其下埋藏 4 格连通矿脉 `(3200060,59,3200091)`、`(3200059,59,3200091)`、`(3200058,59,3200091)`、`(3200059,58,3200091)`。重载存档后在游戏内用 `execute if block ... [preset=p0]` 确认地表矿与晶簇均为 `p0`（preset 持久化正常）。另在 `r.6250.6250` 新区块保存后的落盘数据复核 14,307 个已生成区块：422 个 `sails:voidcrystal_ore` + 190 个自然 `sails:voidcrystal_cluster`，190 个晶簇正下方全部为同 preset 表层矿（0 错配），其余 232 个矿块位于末地石内部；除验证时人工移除晶簇的 `(3200060,61,3200091)` 外，无暴露在地表却没有晶簇的矿块，拓扑异常列表为空。实机截图 `.devlogs/v05-probe/outer-ore-cutaway-annotated.png`（人工挖开剖面展示 1 格表层矿 + 4 格埋藏矿脉，无 HUD）与 `.devlogs/v05-probe/v-16b-natural-close2.png`（自然状态下的两处地表晶簇，无人工修改）。`chance=32` 下 190 簇 / 14,307 区块约每 75 区块 1 簇，较原 `chance=16` 的凸起露头进一步降低且保持可发现性。
- 说明：`/locate structure sails:echo_portal_ruin` 返回的是结构集放置候选区块（区块原点坐标），仍可能因 `findGenerationPoint` 的虚空/群系拒绝条件而在该处不生成浮岛；这是自定义 `Structure` 的正常表现。

## 5. 状态效果

- **闪现 `sails:blink`**（无等级）：`ServerPlayer.tick` entry hook → `SailsBlink.tick`。地面 + 潜行 + 跳跃键触发，沿朝向的水平方向检查 4→1 格落点：区块已加载、路径碰撞盒不触 `sails:blink_blacklist` 标签（基岩、屏障、命令方块系、结构方块、拼图、传送门系、光源、移动活塞，共 13 项）、落点 2 格空且下方实心非液体。成功则传送（同 Y）、末影人音效、清坠落距离、10 tick 冷却。
- **静视 `sails:still_gaze`**（无等级）：`Enderman.isBeingStaredBy` 中 `LivingEntity.isLookingAtMe` 静态转发至 `SailsHooks.isLookingAtMe`；观察者为拥有静视的玩家时返回 false，其它情况走原版逻辑。不可酿造，仅静视之瓶/紫颂蘑菇炖/指令获取。

## 6. 技术落点现状

`patches/client.patch`（v3，`26.4.1-sails.5`，178 条 `resource-copy`）：
- `class-add`（当前共 39 个类）：`EchoWisp`、`EchoWispAnimations`、`EchoWispModel`、`EchoWispRenderer`、`EchoWispRenderState`、`EchoPortalRuinPiece`（含 `$1` / `$IslandColumn` / `$MaskCell` / `$MaskResult` / `$Shape` / `$Layout` / `$Placement` / `$Pool` / `$TreeInstance` / `$WispSpawn` / `$PendingEcology` 11 个内部类）、`EchoPortalRuinStructure`、`EyeOfEcho`、`EyeOfEchoItem`、`SailsBlink`、`SailsClient`、`SailsClientHooks`、`SailsClusterBlock`、`SailsClusterBlockItem`、`SailsContent`、`SailsCreativeIntegration`、`SailsEndermiteSpawn`、`SailsHooks`、`SailsLampBlock`、`SailsMobEffect`、`SailsOreBlock`、`SailsOreBlockItem`、`SailsStairBlock`、`VoidcrystalFrog`、`VoidcrystalFrogRenderer`、`VoidcrystalOutcropFeature`、`VoidcrystalPreset`、`VoidcrystalSpyglassItem`。
- `hook-inject`：`BuiltinRegistryBuilder.bootStrap`（freeze 前 → `SailsContent.bootstrap`）、`ServerPlayer.tick` ×2（`SailsBlink.tick`、`SailsEndermiteSpawn.tick`）、`BuiltInClientRegistries.bootStrap` → `SailsClient.setup`、`DefaultAttributes.getSupplier` → `SailsContent.onDefaultAttributesLookup`、`Block.playerDestroy` → `SailsEndermiteSpawn.onChorusBroken`、`CreativeModeTab.buildContents` → `SailsCreativeIntegration.onBuildContents`、`ServerLevel.startTickingChunk` → `EchoPortalRuinPiece.onChunkStartTicking`（末地回响遗迹区块进入 ticking 时登记待补生成生态）、`ServerLevel.tick` before-return → `EchoPortalRuinPiece.onLevelTick`（等待区块与实体加载完成后按整岛总数对账补缺）。
- `call-redirect`：静视（`isLookingAtMe`）；`sails` 命名空间（client/server 各一处 `exposeNamespace` 转发）；`DefaultAttributes.validate` 放行（`hasSupplierSails`）；虚晶望远镜（`Camera.tickFov` 的 `getFieldOfViewModifier` 与 `Math.clamp`、`Player.isScoping` 的 `ItemStack.is` 共 3 处）；`Frog.canEat`（2 处）。
- `json-patch`：`mineable/pickaxe`、`needs_iron_tool` 追加 18 个方块；`chests/end_city_treasure` 追加静视之瓶 6% 池（94 权重空 + 6 权重瓶）；4 个末地外岛群系（`end_highlands` / `end_midlands` / `end_barrens` / `small_end_islands`）注入 `sails:voidcrystal_outcrops`。
- 服务端：`patches/server.patch` 同步覆盖内容与 hook；`SailsPatcher` 支持对 Mojang server bundler 的内嵌 `META-INF/versions/<mc>/server-<mc>.jar` 打补丁并改写 `versions.list` 的 SHA-256。
- 数据资源全部在 `resources/`（`assets/sails` + `data/sails`，177 个资源文件 + `README.md`，共 178 个文件），经 `resource-copy` 注入。回响传送门遗迹新增 `data/sails/worldgen/structure/echo_portal_ruin.json`、`data/sails/worldgen/structure_set/echo_portal_ruins.json`、`data/sails/tags/worldgen/biome/has_structure/echo_portal_ruin.json` 与 `data/sails/loot_table/chests/echo_portal_ruin.json`；外岛露头新增 `data/sails/worldgen/feature/voidcrystal_outcrop.json`、`data/sails/worldgen/placed_feature/voidcrystal_outcrops.json`；`SailsContent.bootstrap` 注册 `sails:echo_portal_ruin` 的 `StructureType` / `StructurePieceType` 与 `sails:voidcrystal_outcrop` 的 `FEATURE_TYPE`。
- 创造物品栏去模组化（阶段一）已落地：不再注册 `sails:main` 标签页，改由 `SailsCreativeIntegration` 在 8 个原版标签页的 `buildContents` 末尾追加 25 项，并同步进入搜索；阶段二命名空间迁移调研见 `docs/DEMODULARIZATION_CN.md`。

## 7. 美术现状

- 色板：**星尘夜紫**（`docs/drops/drop-1-echoes/art/palette.json` 未变；v0 `#0c0912` … v10 `#fbf2fc`，强调色粉白 `#f6d9f0`、回响青 `#9fe8ff`）；曾试过偏蓝暗色阶已撤回。
- v0.4（`c736ed7`，已随 `26.4.1-sails.5` 发布并接入 `resources/`）：14 张贴图（5 方块 / 6 物品 / 2 状态图标 / 1 回响灵贴图）+ 43 个资源 JSON；回响灵当时为 Allay 骨架重染。
- v0.5（`fa71768` staging，加上工作区未提交的 `resources/` 接入）：
  - 虚晶矿石六预设（`presets.json`、`presets_atlas.png`、`voidcrystal_ore_p0..p5`）；
  - 虚晶块（紫水晶块织体重映射）、虚晶砖（8px 大砖）、雕纹虚晶砖（方框浮雕 + 四芒星）、回响砖（紫珀系灰粉紫 4px 细砖）；
  - 虚晶蛙明灯（B 蛙明灯式 side/top）、虚晶石 / 精虚晶 / 虚晶望远镜（含使用叠层 `_model`）/ 虚晶矛（+ `spear_in_hand`）；
  - 虚晶蛙贴图（原版 `frog_temperate` 重染）、回响灵「晶铃水母」64×64 模型（14 盒体 5 组，代码 `EchoWispModel`）；
  - 重做 `eye_of_echo`、`void_shard`、`voidcrystal_cluster`、`roasted_chorus_fruit`；未重做的 `vial_of_still_gaze`、`chorus_fruit_stew`、`chorus_mushroom_stew`、状态图标继续沿用 v0.4；
  - 图鉴：`docs/drops/drop-1-echoes/art/v0.5/compendium/Drop1_末地回响图鉴_v0.5.png`；预览板在 `art/v0.5/preview/`；决策依据 `DECISIONS_v0.5h_CN.md`。

## 8. 未落地 / 后续清单

1. **回响传送门遗迹本体**：已落地（2026-12-26，§4.4）；4×5 残破门框（3 缺块变体）、虚晶蛙明灯冠饰、岛面矿簇优先布置与每岛 2 根末地烛均已实机验证，后续若需更多砌法变体 / 战利品平衡，可在此基础扩展。
2. **星陨遗迹**：结构 JSON / template pool / biome tag / NBT 模板 / `sails:chests/starfall_ruins` 战利品表全部未做；回响之眼标签目前只有 `minecraft:end_city`。
3. **自然生成**：回响灵、虚晶蛙与遗迹本体已随 `sails:echo_portal_ruin` 浮岛生成；带同 preset 晶簇的虚晶矿石已随遗迹岛面与外岛 `sails:voidcrystal_outcrops` 自然生成（外岛 `chance=32`，表层矿块嵌入末地石 + 1–3 格表层矿簇 + 1–4 格内部埋藏矿脉）。
4. **设计中的其他未做**：星陨遗迹自带回响灵、遗迹箱子掉落（虚晶碎片 3–8、紫颂果、回响之眼 35%、静视之瓶 15% 均尚未落地）。
5. v0.5 资源、回响传送门遗迹（含遗迹本体）、回响灵修复与自然生态实体重复修复已于 2026-12-25 提交至 `26.4.1-sails.5`，2026-12-26 的 4×5 门框、虚晶蛙明灯冠饰与末地烛调整随后一并提交（不升版本号），`CHANGELOG.md` 已同步条目。
6. 数值细节（末影螨刷新概率、虚晶蛙掉落延迟/冷却、虚晶矛倍率、浮岛生态密度、遗迹箱子战利品权重）已在代码中给出初值，待游戏内实测调平衡。

## 9. 美术参照（原版对应物）

| Drop 1 内容 | 原版参照 | Wiki 页面 |
| --- | --- | --- |
| 虚晶矿石 / 晶脉预设 | 紫水晶母岩与紫水晶簇、紫水晶块 | https://minecraft.wiki/w/Amethyst_Geode 、 https://minecraft.wiki/w/Amethyst_Cluster |
| 虚晶块 / 砖 / 雕纹砖 | 紫水晶块、石砖与雕纹石砖、紫珀块 | https://minecraft.wiki/w/Block_of_Amethyst 、 https://minecraft.wiki/w/Chiseled_Stone_Bricks 、 https://minecraft.wiki/w/Purpur_Block |
| 回响砖 | 紫珀块 / 紫珀柱的灰粉紫细砖 | https://minecraft.wiki/w/Purpur_Block |
| 虚晶蛙明灯 | 蛙明灯（side/top 朝向贴图，15 级光） | https://minecraft.wiki/w/Froglight |
| 虚晶簇 | 紫水晶簇 | https://minecraft.wiki/w/Amethyst_Cluster |
| 回响灵（晶铃水母） | 悦灵（被动小飞行）+ 恼鬼（翼状/受惊散开） | https://minecraft.wiki/w/Allay 、 https://minecraft.wiki/w/Vex |
| 虚晶蛙 | 温带蛙（FrogModel、吃小岩浆怪产蛙明灯的机制） | https://minecraft.wiki/w/Frog |
| 虚晶石 / 精虚晶 / 虚晶碎片 | 回响碎片、紫水晶碎片 | https://minecraft.wiki/w/Echo_Shard 、 https://minecraft.wiki/w/Amethyst_Shard |
| 虚晶望远镜 | 原版望远镜（2× 视距） | https://minecraft.wiki/w/Spyglass |
| 虚晶矛 | 原版矛（spear 物品组件） | https://minecraft.wiki/w/Spear |
| 回响之眼 | 末影之眼 | https://minecraft.wiki/w/Eye_of_Ender |
| 烤紫颂果 / 紫颂果煲 / 紫颂蘑菇炖 | 紫颂果、爆裂紫颂果、蘑菇煲 | https://minecraft.wiki/w/Chorus_Fruit 、 https://minecraft.wiki/w/Mushroom_Stew |
| 静视之瓶 / 闪现药水 | 药水瓶 | https://minecraft.wiki/w/Potion |
| 闪现 / 静视图标 | 原版状态效果图标 | https://minecraft.wiki/w/Status_effect |