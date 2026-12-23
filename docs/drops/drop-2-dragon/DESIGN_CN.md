# Drop 2 设计稿（草案）：龙之再临 (Dragon's Return)

> 状态：定稿 v1.0（2026-12-23 拍板）· 基线 `26.4.1` · 归属：Minecraft Sails Edition · 任务见 `TASKS_CN.md`
> 前置：Drop 1「末地回响」`26.4.1-sails.5`
> 规范：Patch Spec v3（`class-add` / `hook-inject` / `call-redirect` / `json-patch`），**不递增 spec-version**

## 0. 定稿决策

| 议题 | 定稿取值 |
| --- | --- |
| 龙裔敌对性 | **主动敌对**：龙息弹 + 俯冲近战；生命 24 |
| 再临之龙生命 | **300**；实现时若 26.4.1 无法突破 200 上限，按备选改 200 HP + 阶段减伤并记录于实现日志 |
| 龙鳞套定位 | **仅护甲四件 + 套装效果**；不做盾 / 武器 / 工具；防护略强于下界合金 |
| 召唤与重复挑战 | 每次消耗 **1 个龙心**，可无限重复；不消耗龙蛋，不影响原版首杀、成就、龙蛋、折跃门 |
| 美术方向 | 龙骨 = **骨白 + 暗金**；龙鳞 = **深紫黑 + 紫高光**；虚晶 = 星尘夜紫（沿用 Drop 1） |

不变式：
- 不改原版首杀末影龙的流程、掉落（龙蛋）、成就「解放末地」与返回传送门生成逻辑。
- 不新增群系，不改世界生成器（不复刻 Drop 3 的 `TheEndBiomeSource` 风险）。
- 不新增 Boss 实体类型：再临之龙复用 `minecraft:ender_dragon` + Sails 状态标记。

---

## 1. 内容清单

| 命名空间 | 内容 |
| --- | --- |
| 方块 | `sails:dragonbone_block`、`sails:dragonbone_bricks`、`sails:chiseled_dragonbone_bricks`、`sails:dragonbone_brick_stairs`、`sails:dragonbone_brick_slab`、`sails:dragonbone_brick_wall`、`sails:dragonbone_lamp` |
| 物品 | `sails:dragon_scale`（龙鳞）、`sails:dragonbone_shard`（龙骨碎片）、`sails:dragon_heart`（龙心）、龙鳞套 ×4、`sails:dragonkin_spawn_egg` |
| 生物 | `sails:dragonkin`（龙裔） |
| 结构 | `sails:dragon_rest`（龙冢） |
| 战利品表 | `sails:chests/dragon_rest`、`sails:entities/dragonkin`、`sails:entities/dragon_reborn`（可用实体标签/战利品表绑定） |
| 进度 | `sails:adventure/find_dragon_rest`、`sails:adventure/slay_dragonkin`、`sails:adventure/full_dragon_scale`、`sails:adventure/slay_dragon_reborn` |

---

## 2. 世界生成：龙冢 Dragon's Rest

- **群系**：末地外岛（`end_highlands`、`end_midlands`、`end_barrens`），不生成在主岛与 `small_end_islands`。
- **稀有度**：与末地城同量级或略常见（structure_set spacing 20 / separation 8 / 自定义 salt，实现时按实际体量调）。
- **结构构成**：一具体量较大的龙骨架（头骨 + 脊椎拱门 + 肋骨 + 翼骨），停在或半埋在末地石岛上；龙骨部分由龙骨方块、龙骨砖、雕纹龙骨砖替代对应骨骼位置，局部点缀 2–4 处虚晶簇（复用 Drop 1 方块，做联动）；胸腔中央 1 只战利品箱；至少 1 个 NBT 模板，允许后续追加变体与朝向镜像。
- **随附生物**：生成时自带 2–3 只龙裔（不写入群系刷怪表；龙裔是否另有外岛自然生成见 §4）。
- **战利品表** `sails:chests/dragon_rest`：

| 物品 | 数量 | 概率/权重 |
| --- | --- | --- |
| 龙心 `dragon_heart` | 1 | 必出（1 份，首召钥匙） |
| 龙骨碎片 | 4–8 | 常见 |
| 龙鳞 | 2–4 | 中等 |
| 虚晶碎片 | 3–6 | 中等（联动 Drop 1） |
| 静视之瓶 / 回响之眼 | 1 | 低概率（复用 Drop 1 藏品） |
| 空 | — | 补足权重 |

- **定位**：龙冢是 Drop 2 的「资源节点 + 叙事据点」，`/locate structure sails:dragon_rest` 可达，可被同标签结构定位（若把 `sails:dragon_rest` 加入 `sails:eye_of_echo_locatable`，回响之眼也能指过去——建议加入，写入 `json-patch` 或标签资源）。

---

## 3. 方块组：龙骨石 Dragonbone Blocks

| 方块 | 属性 | 说明 |
| --- | --- | --- |
| 龙骨块 `dragonbone_block` | 硬度 2.0、抗爆 6、需镐（可与 Drop 1 虚晶石同档） | 骨白色带暗金纹理的基础块 |
| 龙骨砖 `dragonbone_bricks` | 同龙骨块 | 砖块，暗金砖缝 |
| 雕纹龙骨砖 `chiseled_dragonbone_bricks` | 同龙骨块 | 正面雕有龙首/龙头骨纹章 |
| 龙骨台阶 / 楼梯 / 墙 | 同龙骨块 | 由龙骨砖派生，切石机同源 |
| 龙骨灯 `dragonbone_lamp` | 硬度 0.3、光照 15 | 骨白灯壳 + 暗金/暖紫灯火，`animateTick` 播放末地烛类微粒（可复用 `SailsLampBlock` 的模式） |

**合成与熔炼**

- 龙骨碎片 ×4 → 龙骨块 ×1
- 龙骨块 ×4 → 龙骨砖 ×4
- 龙骨砖 ×2（竖排）→ 雕纹龙骨砖 ×1
- 龙骨砖：标准台阶（3→6）、楼梯（6→4）、墙（6→6）；切石机同源
- 龙骨碎片 ×4 + 玻璃 ×1 → 龙骨灯 ×1（与虚晶灯配方结构对称）

**获取与标签**

- 龙冢自然生成；龙裔掉落龙骨碎片。
- 龙骨石系列进 `minecraft:mineable/pickaxe`；龙骨碎片/砖/灯可按需加入 `needs_stone_tool`（草案：不加铁级门槛，鼓励早期利用；实现时统一写进 patch）。

---

## 4. 新生物：龙裔 Dragonkin `sails:dragonkin`

| 项目 | 设定 |
| --- | --- |
| 类型 | 中型飞行**主动敌对**龙类；生命 24（12 颗心） |
| 外观 | 骨白鳞甲 + 深紫黑翼膜 + 幽紫眼睛；复用原版模型骨架 + 自绘贴图（参考 Drop 1 回响灵复用 Allay 骨架的做法，首选原版 `Phantom` 或 `Vex` 骨架；自定义模型为可选升级） |
| 攻击 | ① **龙息弹**：远程发射一枚小型龙息火球（直线/轻微追踪，命中造成 4 点伤害并留下一小团 1–2 秒的龙息云）；② **俯冲**：距离 < 6 格时俯冲撕咬，造成 4 点伤害（普通难度） |
| 冷却 | 龙息弹 3 秒一次；俯冲 5 秒一次 |
| 受击/巡逻 | 盘旋于所绑定岛屿上方 12–20 格；锁敌半径 16 格；追击不远离绑定点 32 格 |
| 掉落 | 龙鳞 1–2（抢夺每级 +0–1）、龙骨碎片 1–2（抢夺每级 +0–1） |
| 生成 | 仅龙冢自带 2–3 只；是否外岛自然生成（低权重 `monster` 刷怪表 `json-patch`）待定，默认**不在外岛自然生成**，避免与 Drop 1 回响灵/末影人刷怪冲突 |
| 刷怪蛋 | `sails:dragonkin_spawn_egg`（创造物品栏 `sails:main`） |

- 行为实现：`Dragonkin` 实体类（`PathfinderMob` / `FlyingMob` 子类，参照 Drop 1 `EchoWisp` 与 `EnderDragon` 的飞行控制）；属性通过 `DefaultAttributes.getSupplier` hook 注册。
- 视觉粒子：受击时冒紫色龙息粒子；死亡时播放龙裔消散粒子。

---

## 5. 材料与龙鳞套 Dragon Scale Armor

### 5.1 材料

| 物品 | 来源 | 用途 |
| --- | --- | --- |
| 龙鳞 `sails:dragon_scale` | 龙裔 1–2；龙冢箱子 2–4；再临之龙 8–16 | 龙鳞套、龙心（见 §7 可选） |
| 龙骨碎片 `sails:dragonbone_shard` | 龙裔 1–2；龙冢箱子 4–8；再临之龙 4–8 | 龙骨方块组 |
| 龙心 `sails:dragon_heart` | 龙冢箱子必出 1 个；再临之龙必掉 1 个 | 在返回传送门召唤再临之龙（消耗 1，可重复） |

### 5.2 龙鳞套（四件）

| 部件 | 护甲 | 韧性 | 击退抗性 | 耐久 | 配方（龙鳞） |
| --- | --- | --- | --- | --- | --- |
| 龙鳞头盔 `dragon_scale_helmet` | 3 | 1.0 | +0.05 | 407 | 5 |
| 龙鳞胸甲 `dragon_scale_chestplate` | 8 | 1.0 | +0.05 | 592 | 8 |
| 龙鳞护腿 `dragon_scale_leggings` | 6 | 1.0 | +0.05 | 555 | 7 |
| 龙鳞靴子 `dragon_scale_boots` | 3 | 0.5 | +0.05 | 481 | 4 |

- 合计：护甲 20（与下界合金持平）、韧性 3.5（下界合金 3.0）、击退抗性 +0.2。全套需 24 龙鳞。
- 附魔能力与下界合金同档，不可被熔岩销毁（可选属性，实现时确认 26.4.1 物品组件支持）。
- 装备贴图：`assets/sails/equipment/` 下的 humanoid 装备资源 + 物品图标。

### 5.3 套装效果：龙鳞共鸣 Scale Resonance

- 判定：四件全部穿戴（`ServerPlayer.tick` entry hook → `SailsDragonArmor.tick(ServerPlayer)`，与现有 Blink hook 同一模式，互不影响）。
- 效果：
  1. 持续缓降（等同缓降效果，不显示状态图标/粒子，避免占药水栏）；
  2. 免疫末影龙息云伤害（`AreaEffectCloud` 的龙息伤害；需要时用 `call-redirect` 静态转发在 `AreaEffectCloud` 对实体造成伤害处判定，或直接通过 `isInvulnerableTo` 检查——实现时按 26.4.1 映射选择）；
  3. 脱下任一件后当 tick 立即失效。
- 不与 `sails:blink`、`sails:still_gaze` 冲突。

---

## 6. 再临之龙 Dragon Reborn（Boss）

### 6.1 召唤

- **交互**：玩家手持龙心对返回传送门（exit portal，`END_PORTAL` 方块）使用 → 消耗 1 个龙心；若世界内已有存活的再临之龙则提示并拒绝（不消耗）。
- **位置**：与末影龙原版重生（4 颗末影水晶）同一中心点；不破坏、不替换原版重生通道。若当前正处原版龙战（`EnderDragonFight` 活跃）则提示「先结束当前战斗」并拒绝。
- **标记**：对生成的 `minecraft:ender_dragon` 实体写入 Sails 状态（自定义实体数据/持久化 tag，如 `sails:dragon_reborn`）并在 `SailsDragonFight` 内记录当前实例。
- **原型验证**：实现前先在 26.4.1 上确认 ① 返回传送门的 `useItemOn`/`useWithoutItem` 可被 `call-redirect` 静态转发拦截；② `EnderDragon` 能脱离 `EnderDragonFight` 独立创建并有血量；③ 自定义 Boss 条可用 `ServerBossEvent` 创建并广播。

### 6.2 战斗

- **基础生命**：300（定稿；若 26.4.1 无法突破 200 上限，按备选改为 200 HP + 阶段减伤，具体减伤值实现时调并记录于实现日志）。
- **基础行为**：继承原版末影龙（飞行、冲撞、龙息、末影水晶回血不参与）。
- **阶段划分**（按剩余生命百分比，在 `EnderDragon.tick` entry hook 中检查）：

| 阶段 | 阈值 | 新增技能 |
| --- | --- | --- |
| 一阶段 | 100%–66% | 原版行为为主；每 12 秒朝最近玩家喷吐一枚「龙息弹」（同龙裔的投射物，伤害 5、留下 3×3 龙息云 4 秒） |
| 二阶段 | 66%–33% | 进入阶段时释放一次「龙吼」：对 12 格内玩家造成 4 伤害并击退；每 15 秒在玩家周围 3–6 格生成 4 团龙息云（半径 3.5、持续 6 秒）；保留龙息弹 |
| 三阶段 | 33%–0% | 进入阶段时召唤 2 只龙裔助战（一次）；每 12 秒释放「龙息雨」：在玩家周围 3–5 处生成预警（1 秒紫色粒子 + 龙息音效），随后落下龙焰造成 6 伤害并留下火焰/龙息云 2 秒；保留龙吼周期外的龙息云 |

- **免疫**：同原版末影龙，免疫岩浆/火焰/窒息等（不改）。
- **Boss 条**：`ServerBossEvent`（紫红色标题「再临之龙」），`SailsDragonFight` 在 tick hook 中更新血量与进度，死亡/玩家退出/实体卸载时清理。
- **死亡**：不播放原版末影龙死亡爆炸对地形的破坏（或沿用原版但确认不影响主岛）；掉落：龙心 ×1（必掉）、龙鳞 8–16、龙骨碎片 4–8；经验 12,000（可按原版 dragon 经验）。
- **不参与**：不触发原版「解放末地」成就、不生成龙蛋、不生成末地折跃门、不重置世界出生点。

---

## 7. 进度（Advancements）

| 进度 ID | 触发 | 标题（暂定） |
| --- | --- | --- |
| `sails:adventure/find_dragon_rest` | 进入龙冢 | 「长眠之骨」 |
| `sails:adventure/slay_dragonkin` | 击杀龙裔 | 「龙的子嗣」 |
| `sails:adventure/full_dragon_scale` | 穿戴全套龙鳞套 | 「龙鳞共鸣」 |
| `sails:adventure/slay_dragon_reborn` | 击杀再临之龙 | 「再临者终焉」 |

- 新进度树挂在 `minecraft:adventure/root` 下，使用 `resource-copy` 新建 JSON，不 `json-patch` 原版进度。

---

## 8. 技术落点（Patch Spec v3 对照）

| 内容 | 机制 |
| --- | --- |
| 龙骨方块组 / 龙鳞套 / 材料 / 龙心 / 刷怪蛋 | 内容模块 `class-add` + 在注册入口 Hook（沿用 `SailsContent` 的 `BuiltinRegistryBuilder.freeze` 前 bootstrap 模式） |
| 龙裔实体 + 属性 + 渲染 | `Dragonkin` 新实体类（`class-add`）；`DefaultAttributes.getSupplier` hook 注册属性；`BuiltInClientRegistries.bootStrap` hook 注册渲染器（复用 Drop 1 `EchoWisp`/`SailsClient` 的做法） |
| 龙冢结构 | `resource-copy` 新建 structure / structure_set / template_pool / biome tag / NBT 模板；`json-patch` 将 `sails:dragon_rest` 加入 `sails:eye_of_echo_locatable` 标签 |
| 龙裔战利品 / 龙冢箱子 / 配方 / 标签 / 语言 / 进度 | `resource-copy` 新建 + `json-patch` 语言与 `mineable/pickaxe` 等原版标签 |
| 龙鳞共鸣 | `hook-inject` `ServerPlayer.tick` entry → `SailsDragonArmor.tick(ServerPlayer)V`（与 Blink 并列的第二个 hook） |
| 再临之龙阶段与技能 | `hook-inject` `EnderDragon.tick` entry → `SailsDragonReborn.tick(EnderDragon)V`；`EnderDragonFight.tick` entry → `SailsDragonFight.tick(...)`（仅用于状态同步/判定，不改原版逻辑） |
| 返回传送门交互 | 优先 `call-redirect` 静态转发返回传送门方块的 use 调用到 `SailsDragonAltar.onUse(...)`；若签名不匹配再评估 hook 方案（不新增 spec 版本） |
| 龙息弹 / 龙息雨 | 复用原版投射物（`AreaEffectCloud` + 自定义实体/火球），行为在 `SailsDragonReborn` 的服务端 tick 中驱动 |
| 战利品掉落 | 在 `SailsDragonReborn` 死亡检测点用 `level.addFreshEntity(ItemEntity)` 或临时战利品表 `LootTable` 发放 |

**已知风险**

1. 再临之龙若直接 `addFreshEntity` 新 `EnderDragon`，可能与 `EnderDragonFight` 的 `dragon` 字段/`EnderDragon.battle` 判空冲突 → 需在 26.4.1 映射与源码阅读后确认是否要先设置 `dragon.battle = null` 或在 `EndDragonFight` 之外独立驱动。
2. 改最大生命受 `max_health` 属性类型限制（原版 1024 上限）→ 300 可行，但需确认末影龙属性注册表可被修改。
3. 龙息云伤害免疫需要用 `call-redirect` 静态转发（参考 Drop 1 静视）或在实体受伤入口判断；实现前核对 26.4.1 `AreaEffectCloud` 方法签名。
4. 新结构 NBT 模板需要外部工具（Blockbench/结构方块/自写脚本）生成；可先做一个手工最小模板跑通。

---

## 9. 分期（建议）

**Wave 1 · 龙骨与龙裔（`26.4.1-sails.6`）**

1. 龙鳞、龙骨碎片材料 + 龙骨方块组 7 件套（含合成/切石机/掉落/标签/语言/贴图）
2. 龙冢结构、模板、龙冢战利品表、`eye_of_echo_locatable` 标签追加
3. 龙裔实体（AI、龙息弹、掉落、刷怪蛋、渲染）
4. 龙鳞套四件 + 装备资源 + 龙鳞共鸣 `ServerPlayer.tick` hook
5. 进度（find_rest / slay_dragonkin / full_dragon_scale）

**Wave 2 · 龙之再临（`26.4.1-sails.7`）**

1. 龙心物品 + 返回传送门召唤交互
2. 再临之龙状态机：血量/阶段、龙息弹、龙息云、龙吼、龙息雨、龙裔助战
3. 自定义 Boss 条、掉落、清理逻辑
4. 进度 `slay_dragon_reborn`
5. 游戏内验收与平衡调整

---

## 10. 验收清单（G3 游戏内检查）

- [ ] 龙骨方块：放置/破坏/掉落、挖掘等级、切石机与配方、龙骨灯 15 级光与粒子、创造标签页、语言与贴图完整。
- [ ] 龙冢：外岛三群系可生成，`/locate structure sails:dragon_rest` 可达，回响之眼可指向，箱子必出 1 龙心，模板不悬空、不卡存档。
- [ ] 龙裔：龙冢自带 2–3 只；盘旋/锁敌/龙息弹/俯冲正常；死亡掉落龙鳞与龙骨碎片受抢夺影响；刷怪蛋可用。
- [ ] 龙鳞套：四件可合成、耐久/护甲/韧性/击退抗性符合 §5.2；全套缓降 + 龙息云免疫生效；脱一件即失效；与 Blink/Still Gaze 不冲突。
- [ ] 再临之龙：龙心在返回传送门使用→消耗并召唤；重复使用拦截；三阶段技能按 §6.2 触发；Boss 条正确；死亡掉落正确且不触发首杀成就/龙蛋/折跃门；卸载或玩家离开后状态清理。
- [ ] 原版回归：原版末影龙首杀与 4 水晶重生流程、返回传送门、末地城/末地船、Drop 1 全部功能均不受影响。
- [ ] 工程：目录/文档/CHANGELOG/版本号一致；`upstream check` 与 CI 通过；确定性输出。

---

## 11. 开放问题

1. 龙冢是否允许 `/locate` 以外的定位（回响之眼已建议加入标签）？
2. 龙裔是否外岛自然生成（低权重），还是只刷在龙冢？默认只刷在龙冢。
3. 再临之龙是否要独占掉落专属物品（例如额外装饰性「龙首」或唱片），本草案默认不新增。
4. 27.1 新基线若在 Wave 2 之前发布，Wave 2 跟随新基线还是留在 `26.4.1`？