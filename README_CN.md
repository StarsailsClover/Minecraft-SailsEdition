# Minecraft Sails Edition（中文说明）

<!-- G itHub @StarsailsClo ver -->

Sails Edition 是一个**补丁式分叉**的非官方 Minecraft: Java Edition 项目，基线从 Mojang 的 **26.4.1** 开始。本仓库只包含原创工具、配置、文档与补丁描述，不托管 Minecraft jar、Mojang 反编译源码或打好补丁的二进制文件；所有补丁都由本地 patcher 应用到你合法拥有的官方 jar 上。

> 非官方项目，与 Mojang Studios 或 Microsoft 无关联、未获其背书。仅限非商业用途，使用需遵守 Minecraft EULA 并拥有正版游戏。

## 当前状态：`26.4.1-sails.5`

Drop 1「末地回响」第一波基建，通过 MDL 原生 patchset 支持（`mdl.patchset/v1`，需 MDL v26.6.0-alpha.4+）落地；最新一层为 **美术 v0.5 Snapshot**（资源迁移至 v0.5，星尘夜紫）：

- **Drop 1 v0.5 Snapshot（含 2026-12-24 美术接入）**：资源迁移至 v0.5（`voidcrystal_ore[preset=p0..p5]` 单方块 6 套顶面晶脉预设 + 共用侧贴图、独立虚晶簇 `voidcrystal_cluster[preset=p0..p4]` 仅可附着于同 preset 矿石顶面并继承预设、p5 无簇、储存块 `voidcrystal_block`、`echo_bricks` 及两套砖的楼梯/台阶/墙、`voidcrystal_froglight` 更名替代 `voidcrystal_lamp`），新物品 `voidcrystal`、`refined_voidcrystal`、`voidcrystal_spyglass`（2× 望远镜）、`voidcrystal_spear`（26.4.1 kinetic weapon，强于钻石矛、弱于下界合金矛），29 个配方 / 13 张方块战利品表（矿石常规掉虚晶石、silk touch 复制 preset，晶簇掉自身）；**虚晶蛙**（`sails:voidcrystal_frog`，吃末影螨 60 tick 后掉蛙明灯，6000 tick 冷却）、**末影螨新生成**（紫颂树旁自然刷新 + 破坏紫颂方块 25% 触发，`SailsEndermiteSpawn`）与回响灵 v0.5 **晶铃水母模型**（`EchoWispModel`，14 盒体 / 5 组）+ **v0.6 动画**（`body` 主骨，`EchoWispAnimations` / `EchoWispRenderState` 驱动 `idle` / `fly` / `startle`，受惊压缩→弹射并在约 0.2s 瞬移到 8–16 格外安全落点）；
- **回响传送门遗迹（`sails:echo_portal_ruin`，2026-12-26 细化落地）**：自定义 `Structure`（非 Jigsaw），在末地真实虚空生成原版末地噪声浮岛、水坑、虚晶蛙、紫颂树与回响灵；岛心 9×9 切角平台由末地石砖与紫珀类方块构成，上置 4 格宽×5 格高**残破**门框（四角共享、内部 2×3 门洞；3 套缺块矩阵：断角 / 咬口 / 断肩，回响砖 / 虚晶块 / 虚晶砖 / 黑曜石砌法，随机四向旋转），门顶并排 2 个虚晶蛙明灯配台阶/半砖残冠（断角变体去掉右侧台阶避免悬空），每岛另随机生成 2 根末地烛，并保留低墙与铁栏杆残件、固定 1 个 `sails:chests/echo_portal_ruin` 战利品箱子和岛面矿簇地面；岛面矿簇优先保证正面 1 处 + 左右两侧各 1 处，矿石替换表层末地石为 `voidcrystal_ore[preset]`（与岛面齐平嵌入）+ 正上方同 preset 晶簇（`oreGround=true` 5–7 处、否则 3–4 处）；生态自动避让 `RUIN_CLEAR_RADIUS = 6.0` 格遗迹范围；
- **末地外岛虚晶矿（`sails:voidcrystal_outcrops`，2026-12-28 调整）**：新 `VoidcrystalOutcropFeature`（`sails:voidcrystal_outcrop`），经 4 条 biome json-patch 注入 `end_highlands` / `end_midlands` / `end_barrens` / `small_end_islands`（主岛 `the_end` 不含），placement 为 `rarity_filter chance=32` → `in_square` → `heightmap MOTION_BLOCKING` → `biome`；只在露天末地石顶面触发：把表层末地石格本身替换为**嵌入地面**的 `voidcrystal_ore[p0..p4]`，其上方空气格放同 preset `voidcrystal_cluster`（矿块与岛面齐平、不再向上凸出），同时在表层下方末地石内部生成 1–4 格连通埋藏矿脉（同 preset、不带晶簇，仅替换上方有实心覆盖的末地石，深度 `origin.y-2..origin.y-8`）；每次最多 1–3 处表层矿簇，避让紫颂树、水与非末地石覆盖；
- **Drop 1 美术 v0.4**（星尘夜紫）基础层：v0.4 贴图与 43 个资源 JSON（现已由上方 v0.5 资源替代），
- **原创 `content/` 模块**：按 26.4.1（JDK 25）编译，注册虚晶矿石（单体多预设）、独立虚晶簇、虚晶块/砖/雕纹砖/回响砖及其楼梯台阶墙、虚晶蛙明灯、虚晶石/精虚晶/虚晶望远镜/虚晶矛、虚晶蛙与回响之眼等实体，以及 `sails:blink` / `sails:still_gaze` 状态效果与 `sails:blink` 药水；新增方块与物品通过 `SailsCreativeIntegration` 并入原版创造标签页（建筑 10、自然 2、功能 1、工具 2、战斗 1、食物 4、材料 3、刷怪蛋 2，并同步进入搜索），不再单独注册 `sails:main` 标签页；
- 数据包资源：方块战利品表、合成/切石/熔炼配方、自定义方块标签、通过 `json-patch` 追加的 `minecraft:mineable/pickaxe` / `minecraft:needs_iron_tool`，以及 `en_us` / `zh_cn` 语言条目；
- 首个玩法 hook：**静视** 通过 `call-redirect` 静态转发挂接 `Enderman.isBeingStaredBy`（`LivingEntity.isLookingAtMe` → `SailsHooks.isLookingAtMe`），拥有 `sails:still_gaze` 的玩家不会触发末影人注视激怒；
- 食物、效果与酿造：烤紫颂果（安全随机传送）、紫颂果煲（闪现 0:45）、紫颂蘑菇炖（静视 0:30）、静视之瓶（静视 1:00，返还玻璃瓶），以及 `sails:blink` / `sails:long_blink` 药水与 6 个 26.4.1 数据驱动 `minecraft:brewing` 配方；
- **闪现** hook：`ServerPlayer.tick()` entry 注入 `SailsBlink.tick(ServerPlayer)`，实现 4 格水平潜行+跳跃位移、黑名单路径检测、落点/区块加载检查、10 刻冷却、末影粒子音效与坠落距离清零；
- **回响灵**实体（`sails:echo_wisp`）：刷怪蛋、实体战利品表、全亮渲染器（v0.5 起为原创 `EchoWispModel` 晶铃水母，14 盒体 / 5 组 / 64×64，v0.6 起带 `body` 主骨与 `idle` / `fly` / `startle` 动画）、围绕家园/虚晶簇盘旋 AI、受惊 8–16 格传送（最多 8 次尝试、1.5s 冷却、2s 逃逸）与 8 点生命属性；
- **回响之眼**定位物品与不碎裂投掷实体：仅末地可用、消耗虚晶碎片（创造不耗）、查询 `sails:eye_of_echo_locatable` 结构标签、2s 冷却、同一玩家单枚飞行，飞行结束落回地面可拾取；
- `SailsClient` 在 `BuiltInClientRegistries` 启动时注册客户端渲染器；`DefaultAttributes.getSupplier` hook 在属性 Holder 绑定后为回响灵安装自定义属性；虚晶灯增加 `animateTick` 末地烛粒子；End City 宝箱通过 `json-patch` 追加约 6% 的静视之瓶；
- `SailsPatcher` 完整实现 **Sails 补丁规范 v3**：可选 `--mappings` ProGuard 映射解析、`class-add`、`hook-inject`、`call-redirect`（同族重定向与静态转发）以及确定性的 RFC 6902 `json-patch`；
- ASM 9.10.1 已内置并以 shade 方式打进自包含的 `SailsPatcher.jar`，用户机器不需要额外运行时依赖；
- 既有可见行为保持不变：窗口标题显示 `Minecraft Sails Edition 26.4.1`，主菜单保留原创标语 `Sails Edition!`；
- 保留上游同步轮询、基线引导与 CI 校验；当 Mojang 元数据提供 `client_mappings` / `server_mappings` 时，上游工具会固定描述、在临时缓存中校验并传给 patcher；
- **dedicated server bundle patch**：`patches/server.patch` 同步服务端适用的内容/数据/hook 操作；patcher 会从官方服务端 bundler 中提取嵌套的 `server-26.4.1.jar`，在内存中打补丁后写回并更新 `META-INF/versions.list` 的 SHA-256；
- 剩余 Drop 1 工作：星陨遗迹结构与世界生成（等待实机结构文件）。

版本号策略：Mojang 的 manifest 版本号逐字保留为 `mc_version`，Sails 自身发行版本使用 `<mc_version>-sails.<N>`；详见 [docs/VERSIONING_CN.md](docs/VERSIONING_CN.md)。上游轮询与基线引导说明见 [docs/UPSTREAM_CN.md](docs/UPSTREAM_CN.md)。本次创造物品栏去模组化不升版本号，调查与阶段二路线见 [docs/DEMODULARIZATION_CN.md](docs/DEMODULARIZATION_CN.md)。

## 环境要求

- 通过 MDL 安装的 Minecraft: Java Edition **26.4.1**
- MDL **v26.6.0-alpha.4** 及以上
- `PATH` 中有 Java 17+ 用于运行 patcher（MDL 自动准备的 Java 25 运行时即可）

## 与 MDL 配合使用

```bash
git clone https://github.com/StarsailsClover/Minecraft-SailsEdition.git
cd Minecraft-SailsEdition

# 基于官方 26.4.1 创建实例并应用本补丁集
mdl create sails-26.4 --mc-version 26.4.1 --no-despotes --patchset .

# 查看绑定、补丁包与 patched jar 完整性
mdl patchset status sails-26.4

# 启动（窗口标题显示 "Minecraft Sails Edition 26.4.1"）
mdl launch sails-26.4
```

`mdl launch` 每次启动前都会校验 `patchset/state.json` 中记录的 patched SHA-1，jar 缺失或损坏时自动重新打补丁。

## 上游同步

`upstream.json` 固定当前 Mojang 基线和官方 jar 描述；仅依赖标准库的脚本负责检查 manifest、校验版本一致性并引导新基线（下载文件只放临时目录，绝不提交）：

```bash
python3 tools/sails_upstream.py status
python3 tools/sails_upstream.py check
python3 tools/sails_upstream.py bootstrap 26.4.2 --report .devlogs/upstream/26.4.2.md
```

`Upstream sync` GitHub Actions 工作流每小时轮询一次，也支持手动触发。Mojang 发布新版本后，它会创建 `baseline/<version>` 分支，更新 patchset 元数据/补丁头部/当前基线文档，用官方 jar 实际应用补丁生成兼容性报告并开 PR；若补丁失效，PR 保持 draft 等待修复。仓库和 Actions 产物中绝不上传官方 jar。详见 [docs/UPSTREAM_CN.md](docs/UPSTREAM_CN.md)。

## 目录结构

| 路径 | 说明 |
| --- | --- |
| `patchset.json` | MDL patchset 清单（`mdl.patchset/v1`） |
| `upstream.json` | 固定的 Mojang 基线清单与官方 jar 描述 |
| `patches/client.patch` | 客户端声明式补丁操作（v3 规范） |
| `patches/server.patch` | 服务端声明式补丁操作（v3 规范） |
| `patcher/` | 离线 patcher 源码、自测、构建脚本与已构建的 `SailsPatcher.jar` |
| `tools/sails_upstream.py` | Mojang 状态检查 / 校验 / 基线引导工具 |
| `tools/tests/` | 上游工具夹具单元测试 |
| `.github/workflows/` | CI 校验与定时上游同步 |
| `docs/PATCH_SPEC.md` / `docs/PATCH_SPEC_CN.md` | Sails 补丁规范 v2（英 / 中） |
| `docs/PATCH_SPEC_V3.md` / `docs/PATCH_SPEC_V3_CN.md` | Sails 补丁规范 v3（映射、类注入、字节码注入、JSON 合并；英 / 中） |
| `docs/VERSIONING.md` / `docs/VERSIONING_CN.md` | 版本号规范（英 / 中） |
| `docs/UPSTREAM.md` / `docs/UPSTREAM_CN.md` | 上游同步与基线引导（英 / 中） |
| `docs/DEMODULARIZATION.md` / `docs/DEMODULARIZATION_CN.md` | 去模组化调研与路线：创造标签页已并入原版，下一步迁入 `minecraft:` 命名空间（英 / 中） |
| `docs/ARCHITECTURE.md` | 补丁流程、patcher 设计与法律边界 |
| `CHANGELOG.md` | 版本记录 |
<!-- Git hub@ Starsails Clover -->

## 补丁操作格式

`patches/<side>.patch` 为 Sails Patch Spec v3 制表符分隔文本：先声明必需的 `spec-version`、`mc-version`、`patchset-version` 头部，然后书写操作；v2 的全部操作仍合法：

- `class-string-replace<TAB><class><TAB><from><TAB><to>` 与 `class-string-replace-regex<TAB><class><TAB><regex><TAB><replacement>`：编辑 class 常量池 UTF-8 字符串；
- `resource-append-line`、`resource-prepend-line`、`resource-insert-line-after`、`resource-delete-line`、`resource-replace`、`resource-ensure-line`：编辑 UTF-8 文本资源；
- `resource-copy`：从 patchset 目录向 jar 新增/覆盖条目；
- `entry-delete`、`entry-delete-prefix`：删除 jar 条目。

v3 新增类层与 JSON 操作，类层符号使用 Mojang 官方名，并通过可选的本地 `--mappings` ProGuard 文件解析：

- `class-add`：重映射并注入 patchset 中已编译的类；
- `hook-inject`：在 entry、before-return、before/after-invoke、after-get/after-put 注入 hook 调用，自动上下文描述符必须精确匹配；
- `call-redirect`：同族重定向与静态转发；
- `json-patch`：确定性的 RFC 6902 JSON 编辑。

patcher 按结构 → 数据/文本 → 类层执行，在修改 jar 时移除 `META-INF/*.SF|RSA|DSA|EC` 签名文件，重算栈帧并校验变换后的类，对缺失目标、冲突和畸形映射采用失败关闭（fail-closed），并原子、确定性地写出结果。完整 v3 语法与保证见 [docs/PATCH_SPEC_V3_CN.md](docs/PATCH_SPEC_V3_CN.md)；v2 基础语法参考仍保留在 [docs/PATCH_SPEC_CN.md](docs/PATCH_SPEC_CN.md)。

## 构建与测试 patcher

仓库已提交可直接运行的 `patcher/SailsPatcher.jar`；修改源码后重新构建并运行自测：

```powershell
pwsh patcher/build.ps1
pwsh patcher/test.ps1
```

```bash
bash patcher/build.sh
bash patcher/test.sh
```

## 路线图

1. **第 1 步** — 仓库骨架、离线 patcher、第一条可见补丁，并通过 MDL 完整验证；
2. **第 2 步** — 补丁规范 v2、版本号规范、patcher 自测；
3. **第 3 步** — Mojang 自动同步：轮询 `version_manifest_v2.json`、引导新基线、用官方 jar 校验补丁并在 CI 中报告冲突；
4. **第 4 步（本次）** — 完整实现 Sails 补丁规范 v3 基建：映射解析、类注入、字节码 hook、调用重定向、JSON 合并、ASM 校验与确定性输出；
5. **第 5 步** — 在同步后的基线上开发真正的 Sails Edition 玩法/体验改动（从 Drop 1 末地回响设计开始）。

English version: [README.md](README.md)