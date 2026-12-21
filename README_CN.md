# Minecraft Sails Edition（中文说明）

<!-- G itHub @StarsailsClo ver -->

Sails Edition 是一个**补丁式分叉**的非官方 Minecraft: Java Edition 项目，基线从 Mojang 的 **26.4.1** 开始。本仓库只包含原创工具、配置与补丁描述，不托管 Minecraft jar、Mojang 反编译源码或打好补丁的二进制文件；所有补丁都由本地 patcher 应用到你合法拥有的官方 jar 上。

> 非官方项目，与 Mojang Studios 或 Microsoft 无关联、未获其背书。仅限非商业用途，使用需遵守 Minecraft EULA 并拥有正版游戏。

## 当前状态：`26.4.1-sails.1`

通过 MDL 原生 patchset 支持（`mdl.patchset/v1`，需 MDL v26.6.0-alpha.4+）落地的第一条完整链路：

- 窗口标题显示为 `Minecraft Sails Edition 26.4.1`（替换 `net.minecraft.client.Minecraft.createTitle()` 中的标题字面量）；
- 主菜单随机标语新增原创一条 `Sails Edition!`；
- 服务端侧暂无改动，原样复制官方 server jar。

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

## 目录结构

| 路径 | 说明 |
| --- | --- |
| `patchset.json` | MDL patchset 清单（`mdl.patchset/v1`） |
| `patches/client.patch` | 客户端声明式补丁操作 |
| `patches/server.patch` | 服务端声明式补丁操作 |
| `patcher/` | 离线 patcher 源码、构建脚本与已构建的 `SailsPatcher.jar` |
| `docs/ARCHITECTURE.md` | 补丁格式、patcher 设计与法律边界 |
| `CHANGELOG.md` | 版本记录 |

## 补丁操作格式

`patches/<side>.patch` 为制表符分隔的文本规范，首行为 `mc-version`：

- `class-string-replace<TAB><class><TAB><from><TAB><to>`：替换 class 文件中匹配的 `CONSTANT_Utf8` 常量（常量池索引保持有效）；
- `resource-append-line<TAB><path><TAB><line>`：向 UTF-8 文本资源末尾追加一行。

patcher 在修改 jar 时会移除 `META-INF/*.SF|RSA|DSA|EC` 签名文件，避免失效的 Mojang 签名导致加载失败。

## 构建 patcher

仓库已提交可直接运行的 `patcher/SailsPatcher.jar`；修改源码后重新构建：

```powershell
pwsh patcher/build.ps1
```

```bash
bash patcher/build.sh
```

## 路线图

1. **第 1 步（本次）** — 仓库骨架、离线 patcher、第一条可见补丁，并通过 MDL 完整验证；
2. **第 2 步** — Mojang 自动同步：轮询 `version_manifest_v2.json`、反编译新基线、rebase 补丁、CI 构建并在冲突时报错；
3. **第 3 步** — 在同步后的基线上开发真正的 Sails Edition 玩法/体验改动。

English version: [README.md](README.md)