# 上游同步流水线

<!-- Git hub@ StarsailsClover -->

Sails Edition 将 Mojang manifest 的版本标识逐字保留为 `mc_version`。本文说明仓库如何跟踪 Mojang 新版本、准备新基线并验证补丁集仍可应用。

## 基线记录：`upstream.json`

`upstream.json`（schema `sails.upstream/v1`）固定上游状态：

| 字段 | 含义 |
| --- | --- |
| `channel` | 默认 `release` 跟踪 `latest.release`；设为 `snapshot` 时跟踪 `latest.snapshot` |
| `mc_version` | Mojang 原始版本标识，不做改写 |
| `version_type` | 来自 Mojang 元数据的 `release`、`snapshot`、`old_beta` 等 |
| `release_time` | Mojang `releaseTime` 字符串 |
| `metadata` | 版本元数据 JSON 的 URL 与 manifest 中的 SHA-1 |
| `downloads` | 官方 `client`/`server` 下载描述（`url`、`sha1`、`size`） |
| `mappings` | 当 Mojang 元数据提供 `client_mappings` / `server_mappings` 时记录可选映射描述（`url`、`sha1`、`size`） |

记录中只有 Mojang 元数据与校验值，不包含 jar 字节。请通过 `bootstrap` 更新，不要手改校验值。若要改为跟踪快照，先在经过审查的提交中把 `channel` 改为 `snapshot`，再等待下一次定时任务。

## 本地工具

`tools/sails_upstream.py` 仅依赖 Python 3.10+ 标准库，并通过 Java 17+ 调用仓库中的 `patcher/SailsPatcher.jar`。

### `status`

```bash
python3 tools/sails_upstream.py status
python3 tools/sails_upstream.py status --format json
python3 tools/sails_upstream.py status --target 26.4.2
```

拉取 Mojang `version_manifest_v2.json` 并与 `upstream.json` 比较，退出码：

- `0` — 基线已是最新；
- `10` — 存在更新的候选版本（触发工作流）；
- `1` — 网络、manifest 或参数错误。

可用 `--manifest-url` 或环境变量 `SAILS_MANIFEST_URL` 覆盖 manifest 地址，用于测试或镜像。

### `check`

```bash
python3 tools/sails_upstream.py check
python3 tools/sails_upstream.py check --offline
python3 tools/sails_upstream.py check --no-download --report .devlogs/upstream/check.md
```

检查内容：

1. `patchset.json`、`upstream.json`、两个补丁头部、`README.md`、`README_CN.md` 和 `CHANGELOG.md` 的版本与基线一致。
2. Mojang 版本元数据仍与固定的 `upstream.json` 描述一致（`--offline` 时跳过）。
3. 将官方 client/server jar 下载到临时缓存，校验 Mojang SHA-1/size，并用 `SailsPatcher.jar` 实际应用补丁（`--offline` 或 `--no-download` 时跳过）。若版本元数据提供 `client_mappings` / `server_mappings`，映射文件同样下载到临时缓存、校验后通过 `--mappings` 传给 patcher（绝不提交）。

退出码：`0` 通过，`1` 一致性/元数据错误，`2` jar 下载或补丁兼容性失败。
<!-- G itHub @Starsails C lover -->

### `bootstrap <version>`

```bash
python3 tools/sails_upstream.py bootstrap 26.4.2 \
  --report .devlogs/upstream/26.4.2.md
```

基于当前仓库状态创建 `<version>-sails.1` 基线：

- 用新版本元数据写入 `upstream.json`；
- 更新 `patchset.json`（`mc_version`、`version`、`apply.args`）；
- 重写两个补丁文件中的 `mc-version` / `patchset-version` 头部；
- 更新 `README.md`、`README_CN.md`、`docs/ARCHITECTURE.md` 中描述当前基线的引用；
- 在 `CHANGELOG.md` 顶部添加新版本条目；
- 下载官方 jar，校验 SHA-1/size，对 client 与 server 运行 patcher，并输出/写入兼容性报告。

命令本身不创建分支、提交或 tag。退出 `0` 表示所有补丁侧均通过；退出 `2` 表示元数据已更新但打补丁失败（报告会指出失败侧与操作）；退出 `1` 是严重的一致性/网络错误。同一基线重复运行会被拒绝，除非传入 `--force`。

## GitHub Actions

### `ci.yml`

在推到 `main`、Pull Request 和手动触发时运行：

- 构建 `patcher/SailsPatcher.jar` 并运行 patcher 自测；
- 运行 `python3 -m unittest discover -s tools/tests -p 'test_*.py' -v`；
- 用临时 jar 对 Mojang 当前基线运行 `tools/sails_upstream.py check`；
- 把兼容性报告写入 job summary。

### `upstream-sync.yml`

每小时（`37 * * * *`）及 `workflow_dispatch`（可选 `version` 输入）运行。发现新的 Mojang 版本时：

1. 通过 `status` 计算目标版本；
2. 检查 `baseline/<version>` 是否已存在（存在则跳过，避免重复 PR）；
3. 创建分支并用临时下载目录运行 `bootstrap`；
4. 提交生成的元数据/文档并创建标题为 `Upstream sync: Minecraft <version>` 的 PR；
5. 若补丁失败，则把 PR 标记为 **draft**，并将兼容性报告写入 PR 正文与 step summary。

如果仓库 secret 中配置了 `UPSTREAM_SYNC_SSH_KEY`（私钥对应的公钥已注册为 GitHub SSH 签名密钥），工作流会用 SSH 签名提交（`gpg.format=ssh`）；未配置时，bot 提交不带签名，应视为机器生成的提案，需人工审查。

## 补丁失效时怎么办

兼容性失败遵循 fail-closed：`bootstrap` 仍会更新基线文件以便形成有用的 draft PR，但工作流不会发布它。修复流程：

```bash
git fetch origin
git switch baseline/<version>
python3 tools/sails_upstream.py check --report .devlogs/upstream/<version>.md
# 针对新 Mojang 类/资源锚点调整 patches/*.patch 或 patcher
python3 tools/sails_upstream.py check
```

当前实现只报告并阻断失败操作，尚不会自动反编译变更类或改写失效操作；这部分需要人工或 Agent 协助，直到加入专门的字节码 diff 助手。

## 发布边界

自动 PR 只负责准备基线。发行仍需维护者显式操作：审查 PR 与 CI 报告、合并，然后在本地创建 SSH 签名的 `v<version>` tag。GitHub Release 只允许包含补丁集、patcher 与文档，绝不可提交、上传或分发 Mojang jar 或打好补丁的 Minecraft 二进制。
# Git hub@ Star sails Clover