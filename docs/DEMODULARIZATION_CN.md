# 去模组化（De-modularization）调研与路线

> 状态：**阶段一已落地**（2026-12-24，`26.4.1-sails.5` 工作快照，不升版本号）；**阶段二已评估，待作为独立版本任务实施**。
>
> 目标不是把 Sails Edition 伪装成 Mojang 官方内容，而是消除“像模组”的玩家可见痕迹，并逐步减少为绕过原版命名空间限制而保留的补丁面。

## 1. “模组感”从哪里来

Sails Edition 是补丁式分叉而非 Forge/Fabric 模组，但当前仍有四层可感知的模组特征：

| 层面 | 表现 | 影响 |
| --- | --- | --- |
| 创造模式 UI | 独立 `sails:main` 标签页把 Sails 物品与原版物品分开 | **玩家最直接感知**，像独立模组物品栏 |
| 注册 ID 命名空间 | 方块、物品、实体、效果、药水均以 `sails:` 注册（如 `/give @s sails:voidcrystal_block`） | 指令、F3、调试、配方书里可见 |
| 资源目录命名空间 | `assets/sails/**`、`data/sails/**`，合计 171 个资源文件（124 个 assets + 47 个 data），172 条 `resource-copy`（含随包的 `README.md`） | 原版资源包/数据包没有这些路径 |
| 运行时命名空间暴露 hack | 为让内置 vanilla pack 读取 `assets/sails` / `data/sails`，保留 `SailsHooks.exposeSailsNamespaces`，并在 client / server 各重定向一处 `VanillaPackResourcesBuilder.exposeNamespace` | 多 2 条 `call-redirect` 补丁面，Mojang 改打包逻辑时可能失效 |

内部 Java 包名 `dev.sails.content`、类名 `SailsContent` 等属于工程命名，不进入创造物品栏，也不显示在普通玩家面前。**不建议**把包名迁进 `net.minecraft.*`：会模糊原创归属、增加与 Mojang 类名冲突的风险，也不符合法律边界；去模组化只针对**注册 ID、资源路径和玩家可见的 UI**。

## 2. 阶段一：创造物品栏并入原版标签页（已落地）

### 2.1 方案

- 删除独立 `sails:main` 创造标签页注册与 `SailsCreativeTabGenerator`，移除 `itemGroup.sails.main` 语言键；
- 新增 `dev.sails.content.SailsCreativeIntegration`，在 `CreativeModeTab.buildContents(CreativeModeTab.ItemDisplayParameters)` 的 `before-return` 注入 `onBuildContents`；
- 原版 `buildContents` 会把可变 `ItemDisplayBuilder.tabContents` / `searchTabContents` 快照进 `displayItems` / `displayItemsSearchTab` 字段；hook 只对 `BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab)` 返回 `minecraft:` 命名空间的原版标签页生效，向 `getDisplayItems()` 与 `getSearchTabDisplayItems()` 追加并去重，**不注册任何新的 `CreativeModeTab`**。

按原版分类注入共 25 个物品：

| 原版标签页 | 数量 | Sails 物品 |
| --- | ---: | --- |
| `building_blocks` | 10 | 虚晶块、虚晶砖、雕纹虚晶砖、回响砖及两套砖的楼梯 / 台阶 / 墙 |
| `natural_blocks` | 2 | 虚晶矿石、虚晶簇 |
| `functional_blocks` | 1 | 虚晶蛙明灯 |
| `tools_and_utilities` | 2 | 虚晶望远镜、回响之眼 |
| `combat` | 1 | 虚晶矛 |
| `food_and_drinks` | 4 | 烤紫颂果、紫颂果煲、紫颂蘑菇炖、静视之瓶 |
| `ingredients` | 3 | 虚晶碎片、虚晶石、精虚晶 |
| `spawn_eggs` | 2 | 回响灵刷怪蛋、虚晶蛙刷怪蛋 |

### 2.2 兼容性与边界

- **不升版本号**：仍为 `26.4.1-sails.5`；`patchset.json`、两个补丁文件的版本头均未改；
- **不改 ID / 资源路径 / 存档格式**：旧存档里的 `sails:*` 物品、方块、实体全部继续有效；
- `patches/client.patch` / `patches/server.patch` 仅把 `SailsCreativeTabGenerator` 的 `class-add` 替换为 `SailsCreativeIntegration`，并新增 1 条 `CreativeModeTab.buildContents` hook；
- 当前仍保留 `sails:` 注册命名空间与 `exposeSailsNamespaces`，因此阶段一只是**呈现层去模组化**。

### 2.3 实机验证（Despotes HTTP，26.4.1）

在 `sails-26.4` 实例上通过 Despotes（未使用 computer use）验证：

- 创造模式物品栏不再出现独立的 Sails 标签页（对照旧截图中的 `voidcrystal_block` 紫色标签已消失）；
- 8 个原版标签页滚动到底部均能看到对应 Sails 物品，数量与上表一致：建筑 10、自然 2、功能 1、工具 2、战斗 1、食物 4、材料 3、刷怪蛋 2；
- 搜索标签输入「虚晶」可检索到 Sails 物品，说明 `getSearchTabDisplayItems()` 同步注入生效；
- 重启前后世界仍在末地平台 `(147.5, 61, 0.5)`，存档与背包保留。

验证过程中发现 Despotes native-26.4.1 缺少 GUI 滚轮动作，已同步维护 Despotes 生态：在 `common` 的 `Actions` / `IGamePlatform` 与 native 平台增加 `scroll` 动作（`{"type":"scroll","x":..,"y":..,"dy":-1}`），重建 jar 后实机生效（Despotes 提交 `5271aa0`）。

## 3. 阶段二：内容身份迁入 `minecraft:` 命名空间（待实施）

### 3.1 范围盘点（当前规模，2026-12-24）

- 注册项：13 个方块、25 个物品（含 13 个 BlockItem 与 2 个刷怪蛋）、3 个实体类型、2 个状态效果、2 个药水（`blink` / `long_blink`）；另有酿造配方、数据驱动配方与战利品表；
- 资源：`assets/sails` 124 个文件（blockstates 13、items 25、lang 2、models 49、textures 35），`data/sails` 47 个文件（loot_table 14、recipe 29、tags 4）；172 条 `resource-copy`；
- Java 侧：`SailsContent.NAMESPACE = "sails"` 是绝大多数 `Identifier` 的单一入口，但仍有零散硬编码（实体模型/贴图、结构标签、配方引用、模型 JSON 里的 `sails:block/...` 等），需要全量扫描；
- 补丁：25 个 `class-add`、7 条客户端 `hook-inject`、6 条服务端 `hook-inject`、若干 `call-redirect`、`json-patch` 与 172 条 `resource-copy`。

规模还小（25 个物品、13 个方块），**现在是迁移成本最低的窗口**；内容继续增长后，存档迁移与引用改写成本会成倍上升。

### 3.2 迁移后应该是什么样

- `/give`、`/setblock`、F3、配方书、创造搜索、命令补全都显示 `minecraft:voidcrystal_block`、`minecraft:void_shard` 等，与原版物品无法从命名空间上区分；
- 资源全部位于 `assets/minecraft/**` 与 `data/minecraft/**`，原版资源包/数据包路径里不再有 `sails` 命名空间；
- 不再需要 `SailsHooks.exposeSailsNamespaces` 与两处 `exposeNamespace` 重定向（或至少在自定义标签迁完后删除）；
- 内部 Java 包名、窗口标题 `Minecraft Sails Edition 26.4.1`、主菜单 `Sails Edition!` 标语与非官方声明保持不变。

> 注意：所谓“迁入 `minecraft:`”只是在补丁后的游戏注册表和资源包里使用该命名空间，并不是把项目声称为 Mojang 官方内容，也不改变仓库不托管官方源码/二进制的法律边界。

### 3.3 具体工作项与风险

#### A. 注册 ID 与 Java 代码

- 将 `SailsContent.NAMESPACE` 拆成内容命名空间 `minecraft` 与自定义标签命名空间（若标签也迁移则统一为 `minecraft`）；所有 `blockKey` / `itemKey` / `effectKey` / `potionKey` / 实体 key 使用内容命名空间；
- 全仓搜索硬编码 `sails:` / `"sails"`：`SailsClient`、`EchoWispRenderer`、`VoidcrystalFrogRenderer`、`EyeOfEchoItem`（结构标签）、`SailsBlink`（黑名单标签）、`SailsContent`（工具材料标签）、模型/贴图 JSON 引用、配方/战利品表 JSON；
- 建议保留自定义标签 ID 在 `sails:`（`voidcrystal_blocks`、`blink_blacklist`、`voidcrystal_tool_materials`、`eye_of_echo_locatable`）**或**一并迁移。保留则命名空间暴露 hook 仍需保留；一并迁移才能真正删掉 `exposeSailsNamespaces` 与 2 条 `call-redirect`。
- **冲突守卫**：`Registry.register` 前检查 `BuiltInRegistries.*.containsKey(key)`，与 Mojang 已有 ID 冲突时抛出明确错误而不是覆盖；这是防上游新增同名 ID 的关键 fail-closed 机制。

#### B. 资源路径与补丁

- 移动 `resources/assets/sails/**` → `resources/assets/minecraft/**`、`resources/data/sails/**` → `resources/data/minecraft/**`；同步更新 `resource-copy` 目标路径；
- **同名文件冲突**：
  - `assets/minecraft/lang/en_us.json`、`zh_cn.json` 必然已存在于官方 jar，不能用 `resource-copy` 覆盖，必须改用现有 `json-patch` 向原版语言文件追加键；
  - 自定义方块/物品模型、blockstate、texture、recipe、loot_table 路径目前与 Mojang 不重名，但仍需在 patcher 里给 `resource-copy` 增加**上游冲突检查**：目标条目若已存在于输入官方 jar（且不在允许覆盖白名单），直接失败，避免未来 Mojang 新增同名路径时被静默覆盖；
  - 原版标签文件（`mineable/pickaxe`、`needs_iron_tool`、`brewing` 等）继续走 `json-patch`，迁移后仍要保持确定性输出；
- 171 个资源文件 + 补丁行需要脚本化迁移并用 `git diff` 全量审查；`patcher/test.ps1`、`tools/tests`、官方 jar 兼容性检查全部重跑。

#### C. 存档与兼容性（最大风险）

把注册 ID 从 `sails:` 改为 `minecraft:` 后，旧存档中已存在的方块、物品、掉落物、实体、状态效果、药水内容、配方书记录都记录旧 ID，加载时无法解析：

- 区块里的 Sails 方块会变成空气/未知方块，物品栏/箱子里的 Sails 物品丢失；
- 已生成的回响灵、虚晶蛙、飞行中的回响之眼等实体会消失；`sails:blink` / `sails:still_gaze` 效果与药水失效；
- 配方书中的旧配方条目会被忽略（影响较小）。

处理方案三选一：

1. **开发期重置（推荐给当前快照）**：阶段二作为独立版本发布并明确声明 `sails.5 → sails.6` 存档不兼容；当前 `sails-26.4` 测试世界里真正重要的只有末地平台 `(147.5, 61, 0.5)` 与发放的物品，平台是原版末地石/结构方块，不受影响，Sails 物品重新 `/give` 即可；星陨遗迹尚未落地，现在重置代价最低。
2. **迁移工具/启动时重写**：扫描存档 NBT 并把 `sails:` ID 映射为 `minecraft:`（区块调色板、物品栏、实体、效果/药水组件）。工作量和风险都不小，尤其区块调色板（paletted container）与物品组件格式随版本变化；如果外部测试存档需要保留，建议做离线迁移脚本并在副本上验证，而不是硬塞进运行时 patch。
3. **双 ID 过渡**：保留旧 `sails:` 注册作为别名。Minecraft 的 `Registry` 以 `ResourceKey` 为主键，同一对象无法干净挂两个 key，需要成对注册重复方块/物品并做同步逻辑，语义复杂且会留下永久的“双份内容”技术债，**不推荐**。

#### D. 上游同步与未来冲突

- 迁入 `minecraft:` 后，Mojang 未来可能新增与我们同名的注册 ID、资源路径或语言键。现有上游轮询/CI 只验证补丁是否能应用，**需要增加冲突检查**：
  - patcher `resource-copy` 对 `assets/minecraft/**`、`data/minecraft/**` 的目标存在性检查；
  - `SailsContent` 注册前 `containsKey` 守卫；
  - 上游 `bootstrap` / `check` 在应用补丁前对官方 jar 做路径冲突预检，冲突时给出改名清单并 fail-closed；
- `CreativeModeTab.buildContents` hook 依赖 26.4.1 的方法描述符；Mojang 改签名时 CI 兼容性报告会暴露，按 v3 绑定规则更新 hook 即可；
- 语言 `json-patch` 依赖原版 `en_us.json` / `zh_cn.json` 结构，若上游改格式由 patcher fail-closed 拦截。

### 3.4 建议的实施顺序

1. 在 `26.4.1-sails.6`（或下一个正式版本）独立开分支，**不要**与 `sails.5` 的呈现层改动混在同一版本；
2. 先做 patcher 上游路径冲突检查 + `SailsContent` 重复 ID 守卫（可先于迁移合并，独立有价值）；
3. 脚本迁移资源目录、JSON 引用与 Java 硬编码；用 `grep -R "sails:"` 清零玩家可见路径（保留内部包名、注释与必要的自定义标签）；
4. 更新 `patchset.json` / 两个补丁文件的版本头，重新应用补丁生成新的 patched jar，跑 patcher 自测、tools 测试、官方 jar 兼容性检查；
5. 实机验证：新建测试世界 + 旧世界迁移结果检查；`/give`/`/setblock`/F3 显示 `minecraft:`；25 项创造标签页与搜索仍正常；配方、战利品、实体、药水、效果回归；
6. 文档同步并在 `CHANGELOG.md` 明确写出存档兼容性变化。

### 3.5 工作量估计

约 0.5–1 个工作日：资源迁移与引用替换是机械工作（脚本 + diff 审查），主要时间花在存档兼容决策、补丁冲突守卫、实机回归。若决定做运行时旧存档迁移工具，额外增加 0.5–1 天并需要单独测试矩阵。

## 4. 结论

- **阶段一已完成且风险极低**：只需一个 `CreativeModeTab.buildContents` hook 与映射表，就消除了创造物品栏中“原版 / Sails Edition”的分裂；不升版本、不动存档。
- **阶段二可行且建议做，但应作为下一个版本的身份迁移**：把注册 ID、资源路径与语言合并迁入 `minecraft:` 命名空间，让 Sails 内容在指令、F3 与资源包里真正“像原版一样”；同时删除命名空间暴露 hack，并补上上游路径/ID 冲突守卫。
- 现在内容规模小（25 物品 / 13 方块），是执行阶段二的最佳时机；当前开发存档的 Sails 物品可以重新发放，星陨遗迹也尚未开始建造，重置成本最低。