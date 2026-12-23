# Drop 1 设计稿：末地回响 (Echoes of the Void)

> 状态：策划定稿 v1.0（待拆任务）· 基线 `26.4.1` · 归属：Minecraft Sails Edition
> 上游依据：1.9 战斗更新后末地十年仅有小改（1.13 外岛群系、1.21.9 末地天光），2026 四次季度 drop 未涉及末地。

## 0. 定稿决策

| 议题 | 决策 |
| --- | --- |
| 路线 | A：编译期原创内容模块 + v3 静态注入/字节码补丁，保持补丁式分叉 |
| 闪现 | 降级保留：固定 4 格、无等级、潜行+跳跃主动触发、10 刻冷却、黑名单方块不可穿过 |
| 「末影」 | 改名为「静视 Still Gaze」，避免与末影人/末影之眼撞词 |
| 爆裂紫颂果 | 保持原版用途不变；新食物另起物品，爆裂紫颂果继续作为原料 |
| 回响之眼 | 只指向 `end_city`（含末地船）与 `starfall_ruins`；每次投掷消耗 1 虚晶碎片、不碎裂 |
| 规格扩展 | `call-redirect` 支持同族重定向与静态转发（invokevirtual/invokeinterface → invokestatic），已写入 `docs/PATCH_SPEC_V3_CN.md` |

本 Drop 不新增群系、不改龙战、不做单次多格穿墙。

---

## 1. 内容清单

| 命名空间 | 内容 |
| --- | --- |
| 方块 | `sails:voidcrystal_block`、`sails:voidcrystal_bricks`、`sails:chiseled_voidcrystal_bricks`、`sails:voidcrystal_brick_stairs`、`sails:voidcrystal_brick_slab`、`sails:voidcrystal_brick_wall`、`sails:voidcrystal_lamp`、`sails:voidcrystal_cluster` |
| 物品 | `sails:void_shard`、`sails:eye_of_echo`、`sails:roasted_chorus_fruit`、`sails:chorus_fruit_stew`、`sails:chorus_mushroom_stew`、`sails:vial_of_still_gaze`，以及方块对应的 BlockItem |
| 药水 | `sails:blink`（可酿造） |
| 状态效果 | `sails:blink`（闪现）、`sails:still_gaze`（静视） |
| 生物 | `sails:echo_wisp`（回响灵） |
| 结构 | `sails:starfall_ruins`（星陨遗迹） |
| 战利品表 | `sails:chests/starfall_ruins`；`minecraft:chests/end_city_treasure` 追加条目 |

---

## 2. 世界生成：星陨遗迹 Starfall Ruins

- **群系**：末地外岛（`end_highlands`、`end_midlands`、`end_barrens`），不生成在主岛与 `small_end_islands`。
- **稀有度**：与末地城同一量级（structure_set：spacing 22、separation 12、自定义 salt）。
- **结构构成**：残破紫珀 + 末地石砖台基，2–4 处虚晶簇（`sails:voidcrystal_cluster`），1 只战利品箱；至少 1 个 NBT 模板，允许后续追加变体。
- **随附生物**：遗迹生成时自带 2–4 只回响灵（不写入群系刷怪表，避免与亮度/维度刷怪规则冲突）。
- **战利品表** `sails:chests/starfall_ruins`：

| 物品 | 数量 | 概率/权重 |
| --- | --- | --- |
| 虚晶碎片 | 3–8 | 必出 |
| 紫颂果 | 2–5 | 常见 |
| 回响之眼 | 1 | 约 35% |
| 静视之瓶 | 1 | 约 15% |
| 空（补足权重） | — | 剩余权重 |

- **末地城宝箱**：通过 `json-patch` 在 `chests/end_city_treasure` 追加静视之瓶，低权重（约 6%）。
- 末地船不单独做结构/定位目标：它是末地城的组件，随末地城宝箱自然覆盖。

---

## 3. 方块组：虚晶石 Voidcrystal Blocks

| 方块 | 属性 | 说明 |
| --- | --- | --- |
| 虚晶块 `voidcrystal_block` | 硬度 1.5、抗爆 6、需镐 | 基础建材 |
| 虚晶砖 `voidcrystal_bricks` | 同虚晶块 | 基础建材 |
| 雕纹虚晶砖 `chiseled_voidcrystal_bricks` | 同虚晶块 | 装饰 |
| 虚晶楼梯 / 台阶 / 墙 | 同虚晶块（对应原版砖类方块参数） | 由虚晶砖派生 |
| 虚晶灯 `voidcrystal_lamp` | 硬度 0.3、光照等级 15 | 外观同海晶灯定位，`animateTick` 播放末地烛类粒子 |
| 虚晶簇 `voidcrystal_cluster` | 硬度 0.5、铁镐及以上采集 | 掉落 2–4 虚晶碎片；精准采集掉本体；自然生成于遗迹 |

**合成与熔炼**

- 虚晶碎片 ×4 → 虚晶块 ×1
- 虚晶块 ×4 → 虚晶砖 ×4
- 虚晶砖 ×2（竖排）→ 雕纹虚晶砖 ×1
- 虚晶砖：标准台阶（3→6）、楼梯（6→4）、墙（6→6）；切石机同源配方
- 虚晶碎片 ×4 + 玻璃 ×1 → 虚晶灯 ×1

**掉落与标签**

- 虚晶簇进 `minecraft:mineable/pickaxe` 与 `minecraft:needs_iron_tool`；虚晶石系列进 `mineable/pickaxe`。
- 光源方块进 `sails:voidcrystal_blocks` 等自定标签，便于配方与检测引用。

---

## 4. 生物：回响灵 Echo Wisp

| 项目 | 设定 |
| --- | --- |
| 类型 | 被动飞行小生物，8 点生命，无攻击 |
| 外观 | 发光（full-bright）紫色微光，有漂浮动画与末影粒子 |
| AI | 围绕生成点/虚晶簇 8 格内盘旋游荡，不离开所在结构太远 |
| 受惊 | 玩家进入 4 格或被攻击 → 短距瞬移到 8–16 格内随机合法点（最多 8 次尝试），随后加速飘离约 2 秒；瞬移有 1.5 秒冷却 |
| 掉落 | 虚晶碎片 1–2，抢夺每级 +0–1 |
| 生成 | 仅由星陨遗迹自带生成；创造模式物品栏提供刷怪蛋 |
| 生态意义 | 遗迹的“环境指示生物”；看到回响灵 = 附近有虚晶簇/遗迹 |

---

## 5. 探索道具：回响之眼 Eye of Echo

- 物品 `sails:eye_of_echo`，最大堆叠 1。
- **使用**：主手右键，消耗背包中 1 个 `sails:void_shard`（创造模式不消耗）；若背包没有虚晶碎片则提示（actionbar）且不投掷。
- **效果**：投出实体，如末影之眼一样指向距离玩家最近的可定位结构（结构标签 `sails:eye_of_echo_locatable`：`minecraft:end_city`、`sails:starfall_ruins`）；仅末地维度可用于定位，其他维度给出提示且不消耗碎片。
- **消耗与回收**：不碎裂；指引结束后落回地面，拾取后回到背包，再次使用仍需 1 个虚晶碎片。
- **限制**：物品冷却 2 秒（40 刻）；同一玩家同时只允许存在 1 枚飞行中的回响之眼。
- **获取**：星陨遗迹宝箱概率获取（见 §2）；暂不提供合成配方。

---

## 6. 食物与酿造

> 爆裂紫颂果保持原版用途（合成紫珀块、末地烛、紫颂灯及原版食用传送）。以下全部为新物品。

| 物品 | 获取 | 堆叠 | 饱食 / 饱和 | 效果 |
| --- | --- | --- | --- | --- |
| 烤紫颂果 `roasted_chorus_fruit` | 熔炉/烟熏炉：爆裂紫颂果 → 1 | 64 | 6 / 4.8 | 随机安全传送 5–30 格 |
| 紫颂果煲 `chorus_fruit_stew` | 无序：紫颂果 + 爆裂紫颂果 + 碗 → 1 | 1 | 8 / 9.6 | 闪现 0:45 |
| 紫颂蘑菇炖 `chorus_mushroom_stew` | 无序：紫颂果 + 棕色蘑菇 + 碗 → 1 | 1 | 6 / 7.2 | 静视 0:30 |
| 静视之瓶 `vial_of_still_gaze` | 仅宝箱（遗迹 15% / 末地城 6%） | 1 | — | 饮用后静视 1:00，返还玻璃瓶 |

- **烤紫颂果传送**：沿用紫颂果的安全落点机制（最多 16 次尝试），不落在虚空、液体或黑名单方块上，并清除坠落伤害。进食耗时与紫颂果一致。
- **闪现药水** `sails:blink`：粗制的药水 + 爆裂紫颂果 → 闪现药水 3:00；红石延长至 8:00；可酿造喷溅/滞留与药箭（沿用原版容器转换规则）。不可加入萤石升等级。
- **静视不可酿造**：无酿造配方；只能通过静视之瓶和紫颂蘑菇炖获得；不可用红石延长。
- **待核实**：26.4.1 酿造配方表是硬编码还是数据驱动；若为硬编码，通过 `hook-inject` 在酿造 mix 注册入口注入我们在内容模块注册的配方（第一波实现时验证）。

---

## 7. 状态效果

### 7.1 闪现 Blink `sails:blink`

- 无等级（`amplifier` 忽略）；固定单次穿行 **4 格**。
- **触发**：拥有闪现效果的玩家在地面、按住潜行并按跳跃键 → 沿玩家朝向的水平方向（忽略俯仰角）发起一次闪现；每 10 刻最多一次。失败不进入冷却。
- **落点判定**：从最远 4 格向内到 1 格依次检查；落点需要为双脚可站立的 2 格高空气/非固体空间，且下方有实体碰撞、非液体；起点到落点的碰撞盒路径内不得含黑名单方块。任一条件不满足则尝试下一距离；全部不满足则不传送。
- **黑名单方块**（方块标签 `sails:blink_blacklist`）：`bedrock`、`barrier`、`command_block`、`chain_command_block`、`repeating_command_block`、`structure_block`、`jigsaw`、`end_portal_frame`、`end_portal`、`end_gateway`、`nether_portal`、`light`、`moving_piston`。
- **限制**：仅服务端执行并把结果同步到客户端；旁观者/骑乘/载具/睡觉时不触发；落点所在区块必须已加载；不穿过未加载区块。
- **表现**：传送前后播放末影人传送粒子与音效；传送后清空坠落距离。不消耗物品，不伤害沿途实体。
- **获取**：紫颂果煲 0:45；闪现药水 3:00（红石 8:00）。

### 7.2 静视 Still Gaze `sails:still_gaze`

- 无等级。
- **机制**：效果期间，末影人不会因为玩家“直视眼睛”而被激怒；攻击、碰撞、投掷物等其它激怒途径保持原版。
- **实现**：在末影人注视判定处通过 `call-redirect` 静态转发到 `SailsHooks.isLookingAt(EnderMan, LivingEntity)Z`；转发方法检查观察者是否拥有 `sails:still_gaze`，有则返回 `false`，否则调用原版逻辑。这是 v3 `call-redirect` 静态转发的首个落地用例。
- **获取**：紫颂蘑菇炖 0:30；静视之瓶 1:00。不可酿造、不可延长；饮用奶清除。

---

## 8. 技术落点（Patch Spec v3 对照）

| 内容 | 机制 |
| --- | --- |
| 方块/物品/效果/药水/实体/刷怪蛋注册 | `class-add` 内容模块类 + `hook-inject` 挂 `Bootstrap.bootStrap` 入口（全限定名以 26.4.1 映射核对为准） |
| 创造模式物品标签页 | `hook-inject` 物品分组入口，或资源包式 group 定义（按 26.4.1 实际结构调整） |
| 闪现 | `hook-inject` `ServerPlayer.tick` → `SailsBlink.tick(ServerPlayer)V`（读取潜行+跳跃键状态、坐标、黑名单方块标签、区块加载状态） |
| 静视 | `call-redirect` 静态转发：末影人注视判定 → `SailsHooks.isLookingAt` |
| 战利品与文案 | `json-patch`：`data/minecraft/loot_table/chests/end_city_treasure.json`、`assets/minecraft/lang/zh_cn.json`、`en_us.json` |
| 结构/配方/标签/模型/贴图/音效 | `resource-copy` 或等价资源操作写入 `data/sails/...`、`assets/sails/...`、`data/minecraft/tags/...` 的新增文件 |
| 映射 | 开发期用 Mojang 官方 mappings，构建期重映射到混淆名；`--mappings` 仅作临时输入不入库 |

---

## 9. 分期（同一 Drop，两波交付）

**第一波 · v3 试金石**

1. 虚晶碎片、虚晶石方块组 7 件套 + 虚晶簇
2. 星陨遗迹结构、模板与战利品表
3. 回响灵
4. 回响之眼
5. 静视效果、静视之瓶、末地城战利品 `json-patch`
6. 验证点：类注入、注册 hook、结构 JSON/NBT、实体 AI、`Item.use` 行为、`call-redirect` 静态转发、`json-patch`

**第二波 · 食物与闪现**

1. 烤紫颂果（含安全传送）
2. 紫颂果煲、紫颂蘑菇炖
3. 闪现效果（降级版）与闪现药水

---

## 10. 验收清单（G3 游戏内检查）

- [ ] 方块：放置/破坏、掉落物、挖掘等级、亮度 15、配方与切石机、创造标签页、语言键与贴图完整。
- [ ] 结构：三个外岛群系可生成，`/locate structure sails:starfall_ruins` 可达，箱子权重符合 §2，存档读档正常。
- [ ] 回响灵：遗迹自带生成、盘旋不飞散、受击/靠近瞬移、掉落与抢夺、刷怪蛋可用。
- [ ] 回响之眼：有碎片→消耗 1 并指向最近末地城或遗迹；无碎片→提示且不投掷；非末地维度→提示不消耗；不碎裂可拾回；冷却与单枚飞行限制生效。
- [ ] 静视：直视末影人不再激怒；攻击仍激怒；效果结束后恢复原版；炖菜/药水时长正确；奶清除。
- [ ] 闪现：固定 4 格水平位移；黑名单方块不可穿过；无合法落点不触发；10 刻冷却；旁观/骑乘禁用；落点区块未加载不传送；双端一致。
- [ ] 食物：配方、容器返还、饱食/饱和、效果时长正确；烤紫颂果不落虚空/液体并清除坠落伤害。
- [ ] 工程：v2 旧补丁结果不变、`SailsPatcher` 确定性输出、CI 通过、`27.1` 上游同步检查。

---

## 11. 开放问题

1. 回响之眼是否需要合成配方（例如末影之眼 + 虚晶碎片），或保持宝箱专属？
2. 回响灵是否需要自然生成（若加，用 `json-patch` 写入外岛群系刷怪表）？
3. 食物与效果时长（0:45 / 0:30 / 1:00）需首轮游戏实测后定稿平衡。
4. 26.4.1 `PotionBrewing` 配方注册是否硬编码，第一波实现时确认并决定 hook 点。
5. 新方块是否需要加入原版 `minecraft:mineable/pickaxe` 之外的兼容标签（如 `needs_stone_tool` 的取舍）。

---

## 12. 美术参照（原版对应物）

> 原则：不直接复刻原版贴图，只借用其体量、配色与渲染风格；新内容沿用 Minecraft 像素贴图规范（16×16 方块贴图、手部/掉落物模型风格与末地配色）。最终贴图由内容模块自绘。

| Drop 1 内容 | 原版参照 | Wiki 页面 |
| --- | --- | --- |
| 星陨遗迹（残破紫珀 + 末地石砖 + 紫颂果） | 末地城（含末地船）：整体轮廓、塔楼与桥段 | https://minecraft.wiki/w/End_City |
| 星陨遗迹（台基与建筑） | 末地石砖、紫珀块、紫珀柱 | https://minecraft.wiki/w/End_Stone_Bricks 、 https://minecraft.wiki/w/Purpur_Block |
| 虚晶簇 | 紫水晶簇（晶簇剪影、多面晶体感） | https://minecraft.wiki/w/Amethyst_Cluster |
| 虚晶块 / 砖 / 雕纹砖 | 紫珀块、石砖与雕纹石砖 | https://minecraft.wiki/w/Purpur_Block 、 https://minecraft.wiki/w/Chiseled_Stone_Bricks |
| 虚晶灯 | 海晶灯（15 级光 + 中心亮、边缘暗的发光体） | https://minecraft.wiki/w/Sea_Lantern |
| 虚晶粒子氛围 | 末地烛的白色末地粒子 | https://minecraft.wiki/w/End_Rod |
| 回响灵 | 恼鬼（小型方块飞行体 + 翼状结构）、悦灵（被动发光型小飞行生物） | https://minecraft.wiki/w/Vex 、 https://minecraft.wiki/w/Allay |
| 虚晶碎片 | 回响碎片（深青/紫配色与碎片剪影）、紫水晶碎片 | https://minecraft.wiki/w/Echo_Shard 、 https://minecraft.wiki/w/Amethyst_Shard |
| 回响之眼 | 末影之眼（圆形眼状图标、抛出后飞向结构的实体） | https://minecraft.wiki/w/Eye_of_Ender |
| 末影人受惊/传送粒子 | 末影人传送粒子 | https://minecraft.wiki/w/Enderman |
| 烤紫颂果 | 紫颂果（生紫颂）与爆裂紫颂果（烤制后质感） | https://minecraft.wiki/w/Chorus_Fruit |
| 紫颂果煲 / 紫颂蘑菇炖 | 蘑菇煲/兔肉煲（碗装食物图标与手持模型） | https://minecraft.wiki/w/Mushroom_Stew 、 https://minecraft.wiki/w/Rabbit_Stew |
| 静视之瓶 / 闪现药水 | 药水瓶（玻璃瓶 + 液体色 + 软木塞） | https://minecraft.wiki/w/Potion |
| 闪现 / 静视效果图标 | 原版状态效果图标风格（32×32? 以 26.4.1 资源路径为准） | https://minecraft.wiki/w/Status_effect |

> 备注：末地城结构、方块与物品图标均可从 Minecraft Wiki 对应页面获取（或从本地正版 jar 资源中提取 16×16 贴图作参照，仅用于对照，不入库）。