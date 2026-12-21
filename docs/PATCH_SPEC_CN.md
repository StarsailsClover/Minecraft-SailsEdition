# Sails 补丁规范 v2

<!-- GitHu b@ StarsailsClo ver -->

> 基础语法的历史参考。新的补丁文件使用 [Sails 补丁规范 v3](PATCH_SPEC_V3_CN.md)（`spec-version 3`）；这里记录的全部操作在 v3 中仍然合法且语义不变。`SailsPatcher` 仍接受只使用这些操作的 `spec-version 2` 文件。

`patches/<side>.patch` 用声明式文本描述对官方 Minecraft jar 的本地确定性修改，`side` 为 `client` 或 `server`。仓库只保存原创工具与补丁描述，不包含 Minecraft 二进制文件。

## 文件语法

- UTF-8 文本，建议 LF 换行；接受可选的 UTF-8 BOM。
- 每行一条指令，字段之间使用单个 TAB 分隔。
- 空行、纯空白行以及第 0 列以 `#` 开头的注释行忽略；不支持行内注释。
- 以下必需头部必须出现在第一条操作之前（顺序不限、各出现一次）：
  ```text
  spec-version	2
  mc-version	26.4.1
  patchset-version	26.4.1-sails.2
  ```
  `spec-version` 必须为 `2`；`mc-version` 必须与 Mojang 基线和 `--mc-version` 完全一致；`patchset-version` 必须与 `--patchset-version` 一致，并符合 `<mc-version>-sails.<N>` 格式（见 [VERSIONING_CN.md](VERSIONING_CN.md)）。

### 转义

字符串字段支持 `\\`、`\t`、`\n`、`\r`、`\uXXXX`，其他转义会报错；正则中的反斜杠请写 `\\`（例如 `\\d+`）。路径字段为原始值：禁止反斜杠、控制字符、前导 `/`、空段、`.` 或 `..` 段。行操作数必须解析为非空且不含 `\n`/`\r` 的单行。

## 操作

### class 文件操作

class 编辑会按顺序重建 `CONSTANT_Utf8` 常量池，所有常量池索引保持有效。

| 语法 | 语义 |
| --- | --- |
| `class-string-replace<TAB><class><TAB><from><TAB><to>` | 将所有与 `<from>` 完全相等的 UTF-8 常量替换为 `<to>`；没有匹配则失败。`<from>` 非空，`<to>` 可为空。 |
| `class-string-replace-regex<TAB><class><TAB><regex><TAB><replacement>` | 对每个 UTF-8 常量执行 Java 正则匹配，命中的常量用 `Matcher.replaceAll(replacement)` 替换；没有匹配则失败。支持 `$1` 分组引用。 |

### 文本资源操作

文本操作要求目标 jar 条目是合法 UTF-8；会检测并尽量保留原换行风格（LF/CRLF）。

| 语法 | 语义 |
| --- | --- |
| `resource-append-line<TAB><path><TAB><line>` | 在末尾追加 `<line>` 并补换行；原文件无结尾换行时先补分隔换行。 |
| `resource-prepend-line<TAB><path><TAB><line>` | 在文件开头插入 `<line>` 与检测到的换行符。 |
| `resource-insert-line-after<TAB><path><TAB><anchor><TAB><line>` | 在第一个与 `<anchor>` 完全相等的行之后插入 `<line>`；找不到锚点则失败。 |
| `resource-delete-line<TAB><path><TAB><line>` | 删除所有与 `<line>` 完全相等的行；一行都没删则失败。 |
| `resource-replace<TAB><path><TAB><from><TAB><to>` | 字面量替换文本中的所有 `<from>` 为 `<to>`（可含转义换行/TAB）；`<from>` 不存在则失败。 |
| `resource-ensure-line<TAB><path><TAB><line>` | 仅当不存在完全相同的行时追加 `<line>`，已存在则保持原字节不变；始终视为匹配成功。 |

### Jar 条目操作

| 语法 | 语义 |
| --- | --- |
| `resource-copy<TAB><source-path><TAB><jar-path>` | 将 `<patchset_dir>/<source-path>` 的文件复制进 jar 的 `<jar-path>`，可新增或覆盖。源路径必须位于 patchset 目录内，不能越界。 |
| `entry-delete<TAB><path>` | 删除精确匹配的 jar 条目；条目不存在则失败。 |
| `entry-delete-prefix<TAB><prefix>` | 删除所有名称以 `<prefix>` 开头的条目（如 `legacy/`）；一个都没删则失败。 |

## 执行模型

1. 输入 jar 只读；输出先写入目标目录临时文件，再原子替换，失败不会留下半成品。
2. 只要存在至少一条操作，就剥离 `META-INF/*.SF|RSA|DSA|EC` 签名文件；操作列表为空时逐字节复制原版 jar，保留原签名。
3. 原 jar 条目按规范顺序应用非结构操作；`resource-copy` 覆盖条目字节，新增条目使用固定 1980-01-01 时间戳以保证确定性。
4. 冲突规则：`resource-copy` 的目标不能被任何其他操作（包括另一个复制、删除或文本/class 修改）指向；被删除的条目也不能再被修改或复制。
5. 每条操作都必须命中并生效，否则失败关闭（fail-closed）；`resource-ensure-line` 是唯一允许幂等无修改的情况（但目标文件必须存在）。
6. 未知操作名、重复或缺失头部、非法参数都会报错。

## Patcher 调用

```text
java -jar patcher/SailsPatcher.jar \
  --input <vanilla.jar> --output <patched.jar> \
  --side client --mc-version 26.4.1 \
  --patchset-version 26.4.1-sails.2 \
  --patchset-dir <patchset-root>
```

示例（`patches/client.patch` 节选）：

```text
spec-version	2
mc-version	26.4.1
patchset-version	26.4.1-sails.2
class-string-replace	net/minecraft/client/Minecraft.class	Minecraft	Minecraft Sails Edition
resource-ensure-line	assets/minecraft/texts/splashes.txt	Sails Edition!
```

未列出的操作会被拒绝；新增操作或改变既有语义时必须递增 `spec-version`。