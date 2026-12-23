# Drop 2「龙之再临」任务拆解

> 对应设计稿：`DESIGN_CN.md` v1.0 · 基线 `26.4.1` · 分支 `26.4.1-sails.6`（Wave 1）→ `26.4.1-sails.7`（Wave 2）

## 前置核对（实现前，0.5 天）

- [ ] T0.1 核对 26.4.1 映射与类签名：`EnderDragon`（tick / 属性注册 / 死亡）、`EnderDragonFight`、返回传送门方块 use 路径、`AreaEffectCloud` 伤害入口、`DefaultAttributes`、`BuiltInClientRegistries`、`ServerPlayer.tick`
- [ ] T0.2 验证 3 个原型假设：① 返回传送门可被 `call-redirect` 静态转发拦截；② 可独立创建带 `sails:dragon_reborn` 标记的 `minecraft:ender_dragon` 并自定义最大生命 300；③ `ServerBossEvent` 自定义 Boss 条可广播
- [ ] T0.3 若假设 ② 不成立，记录并启用备选：200 HP + 阶段减伤（减伤值写进实现日志）

## Wave 1 · 龙骨与龙裔（`26.4.1-sails.6`）

### 1. 材料与方块组

- [ ] T1.1 注册材料：`dragon_scale`、`dragonbone_shard`、`dragon_heart`、`dragonkin_spawn_egg`
- [ ] T1.2 注册龙骨方块组 7 件：`dragonbone_block`、`dragonbone_bricks`、`chiseled_dragonbone_bricks`、`dragonbone_brick_stairs/slab/wall`、`dragonbone_lamp`（15 级光 + 粒子）
- [ ] T1.3 资源：贴图（骨白 + 暗金，16×16）、blockstate、block/item model、物品定义、掉落表、配方（含切石机）、语言键（en_us / zh_cn）
- [ ] T1.4 标签：`minecraft:mineable/pickaxe`、按需 `needs_stone_tool`（`json-patch`）

### 2. 龙冢结构

- [ ] T2.1 新建 `sails:dragon_rest`：structure / structure_set / template_pool / start_pool / biome tag（仅外岛三群系）
- [ ] T2.2 龙冢 NBT 模板：龙骨架 + 龙骨方块 + 2–4 虚晶簇 + 1 战利品箱 + 2–3 龙裔生成点（生成点 × 实体数需验证）
- [ ] T2.3 战利品表 `sails:chests/dragon_rest`（必出龙心 1；龙骨碎片 4–8；龙鳞 2–4；虚晶碎片 3–6；低概率静视之瓶 / 回响之眼）
- [ ] T2.4 `json-patch`：把 `sails:dragon_rest` 加入 `sails:eye_of_echo_locatable`

### 3. 龙裔

- [ ] T3.1 `Dragonkin` 实体类（`class-add`）：飞行 AI、盘旋、16 格锁敌、32 格脱战
- [ ] T3.2 攻击：龙息弹（3 s CD，4 伤害 + 1–2 s 龙息云）与俯冲（5 s CD，<6 格，4 伤害）
- [ ] T3.3 属性注册（`DefaultAttributes.getSupplier` hook，24 HP、移速/跟随范围按手感调）与客户端渲染注册（复用原版骨架 + 自绘贴图）
- [ ] T3.4 掉落表 `sails:entities/dragonkin`：龙鳞 1–2、龙骨碎片 1–2（抢夺每级 +0–1）
- [ ] T3.5 刷怪蛋进 `sails:main` 创造标签页

### 4. 龙鳞套与套装效果

- [ ] T4.1 注册 4 件套 + 装备属性（护甲 3/8/6/3、韧性 1/1/1/0.5、击退抗性各 +0.05、耐久 407/592/555/481）
- [ ] T4.2 配方（5/8/7/4 龙鳞）+ 物品图标 + 穿戴装备资源（humanoid equipment assets）
- [ ] T4.3 `hook-inject` `ServerPlayer.tick` entry → `SailsDragonArmor.tick(ServerPlayer)V`：全套缓降 + 免疫末影龙息云，脱件即失效
- [ ] T4.4 与 `SailsBlink.tick` 并存、互不干扰

### 5. 进度与验收（Wave 1）

- [ ] T5.1 进度 3 个：`find_dragon_rest`、`slay_dragonkin`、`full_dragon_scale`
- [ ] T5.2 游戏内验收：设计稿 §10 中龙骨方块、龙冢、龙裔、龙鳞套、原版回归对应条目
- [ ] T5.3 版本收尾：`26.4.1-sails.6` 版本号一致、CHANGELOG、`upstream check`、CI、tag

## Wave 2 · 龙之再临（`26.4.1-sails.7`）

- [ ] T6.1 龙心物品与掉落逻辑
- [ ] T6.2 返回传送门召唤交互：消耗 1 龙心、已有存活再临之龙/原版龙战活跃时拒绝且不消耗
- [ ] T6.3 `SailsDragonReborn`：标记创建、300 HP、Boss 条；`EnderDragon.tick` 与 `EnderDragonFight.tick` hook
- [ ] T6.4 三阶段技能：一阶段龙息弹；二阶段龙吼 + 周期龙息云；三阶段龙裔助战 + 龙息雨（预警 + 伤害）
- [ ] T6.5 死亡处理：掉落龙心 1 + 龙鳞 8–16 + 龙骨碎片 4–8 + 经验；清理 Boss 条与状态；不触发首杀成就/龙蛋/折跃门
- [ ] T6.6 进度 `slay_dragon_reborn`
- [ ] T6.7 游戏内验收：设计稿 §10 再临之龙与原版回归全部条目；平衡实测（300 HP 时长/难度）
- [ ] T6.8 版本收尾：`26.4.1-sails.7`（或跟随 27.1 新基线，届时定）

## 交付纪律

- 所有新内容仍放 `content/`（源码 + 编译产物 `content/classes/`）与 `resources/`，patch 改动写入 `patches/client.patch` / `patches/server.patch`；不新增 spec-version。
- 新版本分支 `26.4.1-sails.6`（从 `26.4.1-sails.5` 切出）；发布时 `--no-ff` 合并与 `v<version>` tag。
- 不引入运行时依赖；不提交 Mojang jar / 映射文件 / 反编译源码。