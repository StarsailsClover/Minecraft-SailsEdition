# 版本号规范

<!-- G itHub@ StarsailsC lover -->

Sails Edition 使用**两层独立版本号**：Mojang 的版本号只作为上游基线，**不**直接作为 Sails Edition 的发行版本号。

## 1. 上游基线（`mc_version`）

`mc_version` 必须逐字采用 Mojang `version_manifest_v2.json` 中的版本标识，例如 `26.4.1`、`26.4-pre-1`、`26w45a`。

- 不重命名、不缩写、不规范化、不自行编造；
- MDL 依赖它选择并下载官方 jar，不匹配会直接安装失败；
- 出现位置：`patchset.json` 的 `mc_version`、所有补丁规范的 `mc-version` 头、MDL 传入的 `--mc-version` 参数。

## 2. Sails Edition 发行版本（`version`）

分叉发行版本格式固定为：

```text
<mc_version>-sails.<N>
```

`N` 为不带前导零的正整数（`[1-9][0-9]*`）。Git tag 加 `v` 前缀：`v26.4.1-sails.1`。

| 场景 | `mc_version` | Sails `version` |
| --- | --- | --- |
| 基线首次发布 | `26.4.1` | `26.4.1-sails.1` |
| 同基线更新补丁内容或 patcher | `26.4.1` | `26.4.1-sails.2` |
| Mojang 发布新正式版 | `26.4.2` | `26.4.2-sails.1` |
| Mojang 预发布版 | `26.4-pre-1` | `26.4-pre-1-sails.1` |
| Mojang 快照 | `26w45a` | `26w45a-sails.1` |

### 规则

1. **内容变化必须递增 `N`**：补丁、overlay 文件、patcher 行为或 patchset 元数据有变化，就在同一基线上递增修订号；已发布版本不得原地修改。
2. **新基线重置为 1**：不把旧基线的修订号延续到新 Mojang 版本。
3. **一处版本，全仓一致**：以下位置必须完全一致：
   - `patchset.json` 的 `version`（权威值）
   - `patchset.json` 中 `apply.args` 的 `--patchset-version`
   - `patches/client.patch` 与 `patches/server.patch` 的 `patchset-version` 头
   - `CHANGELOG.md` 的版本标题
   - Git tag（`v<version>`）
4. **Git tag 不可变**：不删除、不移动、不复用已发布 tag。
5. **MDL 状态可识别**：MDL 在 `patchset/state.json` 记录 `name`、`version`、`mc_version`；`version` 改变会使包身份失配，从而重新应用补丁。
6. **窗口标题与发行版本**：游戏窗口标题只显示上游基线 `Minecraft Sails Edition 26.4.1`；Sails 修订号体现在 `patchset.json`、MDL 状态、CHANGELOG 和 Git tag。
7. **不是 SemVer**：`-sails.<N>` 是分叉修订标识，不按 SemVer 预发布规则比较优先级。
8. **规范版本独立**：补丁文件里的 `spec-version`（当前为 `spec-version 2`）标识补丁语法版本，与 patchset 发行版本无关。

## 3. 是否沿用 Mojang 版本号体系？

- **上游基线：是。** `mc_version` 严格沿用 Mojang manifest 的版本标识，自动兼容正式版、预发布版与快照。
- **分叉发行版本：否。** 直接使用裸 Mojang 版本号会与多个 Sails 修订冲突，也会被误认为官方 Mojang 发布；统一追加 `-sails.<N>` 以明确来源与修订顺序。

Mojang 发布新版本时，Sails Edition 以 `<new_mc_version>-sails.1` 开新基线；旧基线的历史仍由其自身的 `<old_mc_version>-sails.<N>` 标识。

## 4. 分支策略

每个 Sails 版本使用一个独立分支，分支名与发行版本一致：`<mc_version>-sails.<N>`（例如 `26.4.1-sails.4`）。

- `main`：稳定发布线，只保留已发布版本的状态；发布时由版本分支合并进来。
- 版本分支：从 `main` 切出，该版本的全部补丁、patcher、内容模块、设计与文档改动都提交在这条分支上；在它合并进 `main` 之前，不向 `main` 直接提交该版本的内容改动。
- 发版：在版本分支上通过 `upstream check` 与 CI 后合并回 `main`（`--no-ff`，保留版本脉络），在合并提交上打 `v<version>` tag。发布后该分支冻结为只读，不再接收修改；需要修问题就开下一个修订（新分支 `N+1`）。
- 版本号统一：分支内开发期间可以按步骤迭代，但合并前 `patchset.json`、补丁头、`CHANGELOG.md`、`README*` 必须全部对齐为该分支对应的 `<version>`。
- 上游同步：`upstream-sync.yml` 产出的 `baseline/<mc_version>` 是 Mojang 新版本的基线 PR 分支；它合并进 `main` 后，再从 `main` 切出新基线的 `<mc_version>-sails.1` 版本分支。
- 已发布的版本分支不删除，留作历史记录。