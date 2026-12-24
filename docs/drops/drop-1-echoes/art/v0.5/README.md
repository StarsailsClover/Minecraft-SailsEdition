# Drop 1 "末地回响 Echoes of the Void" — 美术 v0.5 资源包（整理入库版）

> 状态：**美术定稿 v0.5（staging）**。本目录是给 dev / 打包用的完整 v0.5 美术素材与预览；
> **v0.5 基线版、v0.5g-split 与回响灵动画 v0.6 均已接入** `26.4.1-sails.5` 的 `resources/`、`patches/` 与 `content/`（见文末「接入待办」已勾选项，2026-12-24 完成实机验证）。
> 色系：**星尘夜紫（v0.4 既定 B 案，`palette.json` 未改）**。
>
> **v0.5g-split（最新）**：虚晶矿石与虚晶簇已拆成两个方块 —— 矿石 = 标准 16³ 满方块（6 套顶面晶脉贴图），虚晶簇 = 独立方块（模型只含立板，仅可附于矿石顶面，p5 无簇）。**给 dev 直接接入的模型 / 贴图 / blockstate 在 `split/`，先读 `split/README.md`。** 下文 `blocks/voidcrystal_ore_p0..p5.png` 合体 atlas 仅作 Blockbench 预览留档。

## 内容一览

| 目录 | 内容 |
| --- | --- |
| `split/` | **拆分布局（dev 接入用）**：`split/ore/`（标准 16³ 满方块 ×6 preset 的贴图 / 模型 / blockstate）、`split/cluster/`（独立方块虚晶簇 p0–p4 仅立板模型 / sprite 贴图 / blockstate）、`split/geometry.json`（立板几何 + 附着规则）、`split/README.md`（接入说明） |
| `blocks/voidcrystal_ore_p0..p5.png` | 【留档·合体预览】虚晶矿石 + 晶簇的 modded_entity 预览 atlas（矿基座 16×9×16 + 立板），不作为游戏内方块模型用 |
| `blocks/presets_atlas.png` · `presets.json` | 【留档】六预设合并预览 atlas（256×128）+ 元数据（权重、stroke 脉像素、plates 几何数据源） |
| `blocks/voidcrystal_ore_top_p0..p5.png` | 各预设 16×16 世界顶视（用于图鉴 / 示意） |
| `blocks/voidcrystal_block.png` | **真·虚晶块**（虚晶石合成的储存块），16×16；紫水晶块织体重映射星尘夜紫 |
| `blocks/voidcrystal_bricks.png` | 虚晶砖，8px 大砖（方案 b），星尘夜紫 |
| `blocks/chiseled_voidcrystal_bricks.png` | 雕纹虚晶砖，方框浮雕 + 四芒星 |
| `blocks/echo_bricks.png` | 回响砖，十六进制**沿用 v0.5 首版定稿的 A·砖**（紫珀系灰粉紫 4px 细砖，`work/v05/final/v05_echo_bricks.png` 原文件） |
| `blocks/voidcrystal_froglight_side.png` · `_top.png` | 虚晶蛙明灯（原「虚晶灯」更名，id 建议 `voidcrystal_froglight`），B 蛙明灯式 side / top，orientable |
| `items/eye_of_echo.png` · `void_shard.png` · `voidcrystal_cluster.png` · `roasted_chorus_fruit.png` | v0.5 物品重做（声波晶珠 / 棱刃碎片 / 三棱晶柱簇 / 焦裂果） |
| `items/voidcrystal.png` | 虚晶石（挖掘虚晶矿石掉落；切面宝石形） |
| `items/refined_voidcrystal.png` | 精虚晶（虚晶石烧制提纯；细长棱柱 + 冷光芯） |
| `items/voidcrystal_spyglass.png` · `_spyglass_model.png` | 虚晶望远镜 + 使用时的镜筒叠层（视距原版 2×） |
| `items/voidcrystal_spear.png` · `voidcrystal_spear_in_hand.png` | 虚晶矛 16×16 + 持握 32×32 |
| `entity/echo_wisp.png` | 回响灵 v0.5「晶铃水母」64×64 贴图（不再沿用悦灵骨架换色：钟罩 + 裙瓣 + 晶核 + 垂丝，64×64 box-UV 14 盒体 / 5 组；几何见 `preview/v05_echo_wisp.png` 说明） |
| `entity/voidcrystal_frog.png` | 虚晶蛙 48×48 贴图（原版 `frog_temperate` 盒式 UV 重染星尘夜紫；FrogModel 几何全复用） |
| `anim/` | **回响灵动画 v0.6**：`echo_wisp_anim_v0.6.bbmodel`（晶铃水母 rig + 新增 `body` 主骨，含贴图与三套动画 `animation.idle` 2.4s 循环 / `animation.fly` 1.2s 循环 / `animation.startle` 0.7s 单次）、`echo_wisp_animation_v0.6.json`（关键帧数据表 + 骨骼/cube 全量）、`README.md`（状态机与接入说明）、GIF 预览 ×3（v0.7，30fps 自研渲染）、分镜板 `wisp_anim_storyboard.png`（v0.7）；渲染器见 `scripts/wisp_anim_v07/` |
| `compendium/Drop1_末地回响图鉴_v0.5.png` | 白底图鉴 v0.5（1920 px 宽，含独立虚晶簇方块条目） |
| `compendium/Drop1_末地回响图鉴_v0.6.mp4` | **图鉴视频 v0.6**：1920×1080 / 30fps / 99.4s，深色星尘夜紫主题；含回响灵与虚晶蛙的预览与动画（无配音、无配乐）；2026-12-24 更新：回响灵动画升级为 v0.7 30fps 自研渲染（样条平滑关键帧 + 花瓣/垂丝/晶铃次级摆动，替换旧 Blockbench 截图 GIF），虚晶蛙段未变 |
| `preview/` | 预览板：v05g 六预设、**v05g_split_ore_cluster（拆分后的矿石本体 / 独立晶簇 / 合成俯视）**、v05h 新美术、v05i 虚晶蛙、回响灵、v0.5 物品重做、六张对齐示意 |
| `scripts/` | 生成器留档（`blocks_v05g.py`、`gen_v05h.py`、`frog_rec.py`、`compose_compendium.py` 等；原路径为 MCSE-Art 工作区结构，移入仓后需按 README 调整 REF 路径再运行） |
| `DECISIONS_v0.5h_CN.md` | 命名 / 配方 / 色板 / 机制决策记录（v0.5 定稿依据） |

未在本目录重复收录的（继续沿用 v0.4，见 `resources/assets/sails/`）：静视之瓶、紫颂果煲、紫颂蘑菇炖、静视 / 闪现图标。

## v0.6 贴图更新（物品 8 张 + 刷怪蛋 2 枚，2026-12-24 入库）

- `items/` 与 `resources/assets/sails/textures/item/` 同步替换（同名同内容）：`eye_of_echo`（新概念「回声晶框＋回响晶核」，不再借末影之眼造型）、`void_shard`、`voidcrystal_cluster`、`voidcrystal`、`refined_voidcrystal`、`voidcrystal_spyglass`、`voidcrystal_spyglass_model`、`roasted_chorus_fruit` —— 统一向原版物品的明度/描边/质感习惯靠拢，同时保持原创造型。
- 刷怪蛋重画：`items/echo_wisp_spawn_egg.png`（回响灵：晶铃水母肖像，11 色 / 169 px 有效绘制）与 `items/voidcrystal_frog_spawn_egg.png`（虚晶蛙：星尘夜紫小蛙团块，6 色 / 118 px）新增入档；`resources/` 内两枚旧蛋贴图已替换为 v0.6。
- 图鉴视频：`compendium/Drop1_末地回响图鉴_v0.6.mp4`（1920×1080 / 30fps / 99.4s）：片头 → 虚晶矿石六预设 → 建筑与光源 → 物品 11 项 → 回响灵（idle / fly / startle 动画）→ 虚晶蛙（croak / jump / tongue，原版 26.4.1 FrogAnimation 关键帧自渲染）→ 状态效果 → 机制速览 → 尾板。

## 与 v0.4 `resources/` 的 id 映射（dev 接入要点）

| v0.4 资源 | v0.5 迁移 |
| --- | --- |
| v0.4 `voidcrystal_block`（矿基座＋晶簇） | → 拆成两个方块：**`voidcrystal_ore`**（矿石本体，标准满方块，blockstate `preset=p0..p5`，仅顶面贴图不同）+ **`voidcrystal_cluster`**（独立方块 + 独立物品，模型只含立板，blockstate `preset=p0..p4`，仅可附于矿石顶面；p5 无簇）。资源见 `split/`。权重：p0 30 / p1 25 / p2 25 / p3 12 / p4 15 / p5 18 |
| `voidcrystal_block`（新） | 真·储存块（虚晶石合成），纹理见 `blocks/voidcrystal_block.png` |
| `voidcrystal_bricks` / `chiseled_voidcrystal_bricks` | 贴图替换为 v0.5（8px 大砖 / 新雕纹）；楼梯 / 台阶 / 墙仍复用 `voidcrystal_bricks` |
| 新增 `echo_bricks` | 回响砖；楼梯 / 台阶 / 墙（切石机）同样复用 `echo_bricks` 贴图 |
| `voidcrystal_lamp` | 更名 **`voidcrystal_froglight`**（虚晶蛙明灯），orientable（side/top），亮度 15，**不再工作台合成，由虚晶蛙吃末影螨产出** |
| 新物品 | `voidcrystal`（虚晶石）、`refined_voidcrystal`（精虚晶）、`voidcrystal_spyglass`（+model）、`voidcrystal_spear`（+in_hand） |
| 新生物 | `voidcrystal_frog`（虚晶蛙，48×48，原版 FrogModel）；回响灵 v0.5 为 64×64 自建骨架（若 dev 暂用原版 AllayModel，请先与美术确认回退 v0.4 贴图） |
| 替换贴图 | `eye_of_echo`、`void_shard`、`voidcrystal_cluster`、`roasted_chorus_fruit` 替换为 v0.5 版 |

### 配方 / 机制（详见 `DECISIONS_v0.5h_CN.md`）

- 挖掘虚晶矿石 → 掉落**虚晶石**；**虚晶石 →（烧制）→ 精虚晶**；**精虚晶 + 原版望远镜配方 → 虚晶望远镜（原版 2×）**
- **虚晶簇 + 原版「矛」通用配方 → 虚晶矛**
- **虚晶石 → 虚晶块**；**虚晶块 ×4（2×2）→ 虚晶砖 ×1**；**虚晶块 ×2 + 下界砖 ×2 → 回响砖 ×1**
- 虚晶砖 / 回响砖：切石机只做 **楼梯 / 台阶 / 墙**
- **虚晶蛙吃下末影螨 → 片刻后掉落 1 个虚晶蛙明灯**；末影螨新生成：紫颂树旁玩家活动 → 低权重生成；挖掘紫颂树 → 中权重刷新

## 接入待办（dev）— 已于 `26.4.1-sails.5` 全部完成

- [x] `resources/` 贴图、items、blockstates、models 更新到 v0.5（新增 id 注册 / 名字改绑 / 回响砖与两种砖的楼梯、台阶、墙；v0.5 基线版，未含下述 v0.5g-split）
- [x] **虚晶矿石 / 虚晶簇拆分接入**（v0.5g-split）：`sails:voidcrystal_ore[preset=p0..p5]` 为单个满方块（6 顶面晶脉预设 + 共用侧贴图），`sails:voidcrystal_cluster[preset=p0..p4]` 为独立方块/物品，仅可贴合同 preset 矿石顶面、放置继承预设、p5 不允许放置；`split/` 源模型坐标仍为合体预览坐标，迁入 `resources/` 时独立簇模型整体下移至方块空间 y=0（p0–p3 减 9，p4 减 11）
- [x] `patches/client.patch` `resource-copy` 增补新文件、移除旧 `voidcrystal_lamp` 等改名项
- [x] 配方 / 战利品 / 语言文件（zh_cn / en_us）
- [x] 内容模块注册：`voidcrystal_frog`（FrogModel / 吃末影螨掉落蛙明灯 AI）、末影螨新生成、虚晶望远镜 2× 倍率、虚晶矛属性
- [x] 回响灵 v0.5 晶铃水母为新骨盒模型（14 盒体 / 5 组），需 dev 在客户端建模型并挂到 `echo_wisp` 渲染器
- [x] 回响灵动画 v0.6：`EchoWispModel` 新增 `body` 主骨（bell/skirt/core/chime/tendrils 挂其下），`EchoWispAnimations` / `EchoWispRenderState` 接入 `idle` / `fly` / `startle` 三套动画与状态机；玩家 4 格内或受击触发 14 tick 受惊，压缩→弹射，第 4 tick（0.2s）尝试向 8–16 格外安全落点瞬移，失败 +10 tick 重试

> 实机状态（`26.4.1-sails.5`，2026-12-24 更新）：创造标签页、矿石六预设、方块陈列、虚晶蛙吃末影螨掉蛙明灯（含 6000 tick 冷却）、末影螨自然生成与破坏紫颂生成、虚晶望远镜 2× 变焦、回响灵晶铃水母渲染、虚晶矛攻击均已实测通过；**v0.5g-split** 六预设矿石展示排、矿顶晶簇对齐、破坏矿石/变更预设时上方晶簇消失并掉落自身、虚晶簇物品放置继承预设、p5 矿石与普通地面拒绝放置（不耗物品）、矿石物品随机 preset 放置、`/loot` 常规挖掘掉虚晶石均已实测；**回响灵 v0.6** 的 idle 浮沉、受惊压缩（squash）→弹射伸展（stretch）逐 tick 姿态与第 5 次 step 后瞬移（3,7 → -1.22,6.31）已通过 `/tick freeze` + `/tick step 1` 实机确认；silk touch 保留 preset 的战利品表为离线 JSON/补丁校验，未做手持附魔工具实机复核。星陨遗迹结构与世界生成仍待结构方块实机文件。
