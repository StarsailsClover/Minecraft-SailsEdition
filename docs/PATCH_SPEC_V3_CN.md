# Sails 补丁规范 v3

<!-- GitHub@ StarsailsClover -->

> **状态：已实现（`spec-version 3`）。** `SailsPatcher` 同时接受 `spec-version 2` 与 `spec-version 3`，并实现了本文件定义的映射解析、类注入、字节码变换与 JSON 合并操作。在 `spec-version 2` 文件中声明 v3 专用操作会被拒绝；patcher 设计见 [ARCHITECTURE.md](ARCHITECTURE.md)。

v3 在 v2 之上把补丁粒度从“常量池字符串 + 文本资源”扩展到**类注入、字节码变换与 JSON 合并**，用来承载原创的 Sails 内容模块（新方块、新生物、新物品行为与数据驱动内容）。设计原则与 v2 一致：声明式、fail-closed、确定性输出、原子写出；仓库只保存原创代码与补丁描述，不包含 Minecraft 二进制文件。

## 与 v2 的关系

- 文件布局、TAB 分隔、注释、转义、UTF-8 处理与必需头部保持不变；v3 补丁把 `spec-version` 写为 `3`。
- v2 的全部操作在 v3 中仍然合法且语义不变；v3 补丁文件可以混用 v2 与 v3 两类操作。
- 只实现 v2 的 patcher 会在头部校验阶段拒绝 `spec-version 3` 文件（fail-closed）；patcher 也必须拒绝自己未实现的 `spec-version`，不得静默降级。
- `mc-version` 与 `patchset-version` 校验遵循 [VERSIONING_CN.md](VERSIONING_CN.md)；v3 不改变版本号规范。

## 命名与映射解析

类层操作数（`class-add`、`hook-inject`、`call-redirect`）一律使用 **Mojang 官方可读名**书写，并按目标 side 与版本解析：

- `<class>` 与 `<owner>` 为 JVM 内部名（斜杠分隔、不带 `.class`），例如 `net/minecraft/server/Bootstrap`。
- `<name>` 为方法或字段名；`<desc>` 为标准 JVM 描述符，其中类名同样使用官方可读名，例如 `(Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)V`。
- `<init>` 与 `<clinit>` 是特殊名，不参与重映射。
- `dev/sails/` 下的名称以及当前补丁文件中由 `class-add` 新增的类属于 Sails 自有名称，不参与重映射，原样使用。

每个符号按以下顺序确定解析结果，任一步失败即整体 fail-closed：

1. 提供了 `--mappings <file>` 且官方名命中映射表 → 取其目标名；映射后的类或成员必须在输入 jar 或当前补丁文件此前新增的类中存在，否则失败（绝不静默回退到其他同名符号）。
2. 否则，若输入 jar 中直接存在精确同名符号 → 原样使用。这覆盖未混淆 jar、开发 jar 与 Sails 自有类。
3. 否则失败并报告无法解析的符号；若未提供 `--mappings`，诊断信息必须提示可能需要映射文件。

映射文件采用 Mojang 版本 JSON 中 `downloads.client_mappings`（client 侧）与 `downloads.server_mappings`（server 侧）指向的 ProGuard 文本格式。`--mappings` 对不需要重映射的补丁是可选的；只要某个类层符号无法直接解析，它就是必需的。映射文件只在本地临时路径读取、获取时校验摘要，绝不提交或打进发布产物。重复或畸形映射条目属于错误。`class-add` 对类文件进行重映射时，会重映射符号化的类/成员引用与描述符（包括内部类与数组描述符）；字符串常量不会被改写（需要时使用 `class-string-replace`）。

<!-- G itH ub @ Starsa ilsClo ver -->

## 新增操作

### 类注入

| 语法 | 语义 |
| --- | --- |
| `class-add<TAB><source-path><TAB><jar-path>` | 把 patchset 内按官方名编译的 `.class` 文件重映射后加入 jar。`<source-path>` 遵守 v2 的 patchset 相对路径规则，不能逃逸 patchset。`<jar-path>` 必须以 `.class` 结尾，且等于重映射后 `this_class` 内部名加 `.class`，否则失败。目标条目不得已存在。 |

新增类文件必须有效、类文件版本受 patcher 字节码库支持，并在重映射后通过校验。新增条目使用 v2 的确定性 1980-01-01 JAR 时间戳；它写入后即固定，不得再被同一 patchset 中的其他类层操作修改（见执行模型第 2 条）。同一补丁文件中此前的 `class-add` 新增的类可以被引用：作为 `hook-inject` 的 `<hook-owner>`（hook 方法所在类），或作为 `call-redirect` 的 `<new-owner>`（重定向后的调用目标）。

### 字节码注入

```text
hook-inject<TAB><owner><TAB><name><TAB><desc><TAB><point><TAB><hook-owner><TAB><hook-name><TAB><hook-desc>
```

在 `<owner>.<name><desc>` 方法体的 `<point>` 位置插入一条 `invokestatic <hook-owner>.<hook-name><hook-desc>`。目标方法必须存在且拥有 `Code` 属性；抽象方法与 native 方法失败。

`<point>` 是单个不含空白的字段：

| point | 注入位置 |
| --- | --- |
| `entry` | 方法体第一条指令之前 |
| `before-return` | 每条返回指令之前，含构造器与 void 方法 |
| `before-invoke:<owner>#<name><desc>[#<n>]` | 匹配的调用指令之前 |
| `after-invoke:<owner>#<name><desc>[#<n>]` | 匹配的调用指令之后 |
| `after-get:<owner>#<name>:<desc>[#<n>]` | 匹配的字段读取（`getstatic` / `getfield`）之后 |
| `after-put:<owner>#<name>:<desc>[#<n>]` | 匹配的字段写入（`putstatic` / `putfield`）之后 |

`#<n>` 从 1 开始计数，按该操作执行时目标方法的状态计算；省略表示命中全部。越界或命中 0 处都会使整个补丁失败。调用匹配覆盖 `invokevirtual`、`invokespecial`、`invokestatic` 与 `invokeinterface`；字段匹配按指令中的 owner、name、desc 精确比较。

**Hook 契约。** `hook-desc` 必须以 `)V` 结尾：hook 返回 `void`，返回值永不被消费。其参数列表必须与自动上下文逐项一致，不做任何隐式转换；不一致即失败。hook 所属类必须在输入 jar 中已存在，或由当前补丁文件中此前的 `class-add` 新增。

| point | 自动传入 hook 的参数（按顺序） |
| --- | --- |
| `entry`、`before-invoke` | 目标为实例方法时先传 `this`，再传目标方法的全部原始参数；静态目标只传参数 |
| `before-return` | 同 `entry`；目标为非 void 方法时追加原始返回值 |
| `after-invoke` | 同 `entry`；被调方法为非 void 时追加上被调方法的返回值 |
| `after-get`、`after-put` | 同 `entry`；追加读/写到的字段值，类型为字段类型 |

构造器（`<init>`）禁止使用 `entry`，因为在调用父类构造器之前 `this` 尚未初始化。构造器的 `before-return` 合法，传入已初始化的 `this` 与构造器参数。方法中的每条返回指令都会被匹配；没有任何返回指令的方法失败。hook 在调用线程上同步执行；hook 抛出的异常向上传播，注入调用不得捕获或吞掉异常。

**栈与行为保持。** 注入不得改变周围指令看到的原始操作数栈、局部变量值与控制流（hook 调用本身除外）：

- `entry` 与 `before-invoke` 从局部变量加载目标方法的 receiver/参数，不得消耗调用方待用的操作数或被调方法参数。`before-invoke` 的 hook 收到的是**目标方法自身**的 receiver/参数，而不是被调方法的参数。
- `before-return` 为返回指令保留原始返回值，同时把副本传给 hook。
- `after-invoke` 为原始代码保留被调方法的返回值（若有），同时把副本传给 hook。
- `after-get` 保留已加载的字段值在栈上；`after-put` 在把写入值传给 hook 的同时保持写入后的栈状态。
- 对 category-2 值（`long`/`double`），patcher 使用对应的双槽栈/局部变量操作，并精确保留 hook 描述符。

<!-- Git Hub @ Starsai ls Clover -->

所有类层操作完成后，每个被变换或新增的类都要通过结构校验（例如 `CheckClassAdapter` 或等价实现），并基于输入 jar 与此前新增类的类层次重新计算 `max_stack`、`max_locals` 与 `StackMapTable`。无法解析层次类型、无法重算帧或校验失败都会使整个补丁失败。同一 class 条目上的多个类操作按文件顺序依次应用；匹配序号始终针对此前操作产生的类状态计算。

`call-redirect`：

```text
call-redirect<TAB><owner><TAB><name><TAB><desc><TAB><old-owner><TAB><old-name><TAB><old-desc><TAB><new-owner><TAB><new-name><TAB><new-desc>[<TAB><n>]
```

把目标方法内对 `<old>` 的调用替换为对 `<new>` 的调用。`<n>` 从 1 开始；省略表示全部替换。命中 0 处或序号越界失败。新旧 owner/name/desc 按与其他类层操作数相同的映射规则解析。`invokedynamic` 与方法句柄常量不参与匹配。替换目标必须在输入 jar 或当前补丁文件中此前新增的类中存在。支持两种形式：

- **同族重定向**：`<new-desc>` 与 `<old-desc>` 完全一致，调用指令种类（`invokevirtual` / `invokespecial` / `invokestatic` / `invokeinterface`）保持不变，只允许改变 owner/name（以及 static/special 合法性）。
- **静态转发**（仅当旧调用是 `invokevirtual` 或 `invokeinterface` 时）：`<new>` 为 `invokestatic` 方法，`<new-desc>` 等于在 `<old-desc>` 的参数列表最前面补上 receiver 类型（`<old-owner>`）后的描述符，返回值类型与 `<old-desc>` 相同。patcher 把调用指令改写为 `invokestatic`，原 receiver 成为静态方法的第一个参数（category-2 参数按 JVM 规则占双槽）。例如 `invokevirtual Foo.bar(I)Z` 可转发到 `invokestatic SailsHooks.bar(L…/Foo;I)Z`；是否继续调用原逻辑由转发方法自行决定，patcher 不做拦截或回溯。

两种形式的结果都必须通过字节码校验，否则整个补丁失败。

### JSON 合并

| 语法 | 语义 |
| --- | --- |
| `json-patch<TAB><jar-path><TAB><patch-file>` | 对 `<jar-path>` 处已存在的 JSON 条目应用 `<patch-file>` 中的 JSON Patch 文档（RFC 6902 数组，仅支持 `add`、`remove`、`replace`、`test`）。`<patch-file>` 遵守 patchset 相对路径规则，不能逃逸 patchset。 |

- 补丁操作按数组顺序应用；`<patch-file>` 必须是合法 UTF-8 JSON，且只包含操作对象数组与 RFC 6902 必需成员。未知操作（`move`、`copy` 等）、缺少成员或 JSON 畸形都会使整个补丁失败。
- 路径使用 RFC 6901 JSON Pointer；数组追加写 `/-`。`test` 失败、`remove`/`replace` 目标不存在、路径非法、jar 目标条目不是合法 JSON、或现有 JSON/补丁文档中出现重复对象键，都会导致操作失败（fail-closed）。用 `add` 或 `replace` 替换文档根时，结果必须仍是合法 JSON；补丁结束后条目必须仍存在。
- 输出为 UTF-8 无 BOM、2 空格缩进、保留原有对象键顺序、新增键追加到对象末尾、文件末尾带换行。相同输入必须得到确定性的序列化结果。
- `json-patch` 不得与 `resource-copy`、文本资源操作、`class-string-replace*` 或类层操作指向同一个 `<jar-path>`。多个 `json-patch` 可以指向同一 JSON 条目，按文件顺序依次应用，每个操作都看到前一个操作的结果。

<!-- Git Hub @ Star sailsClover -->

## 执行模型（相对 v2 的增量）

沿用 v2 的执行模型，另加以下规则：

1. **分层执行：** 结构层（`entry-delete*`、`resource-copy`）→ 数据/文本层（文本资源操作、`json-patch`）→ 类层（`class-string-replace*`、`class-add`、`hook-inject`、`call-redirect`）。层内按文件顺序执行。跨层引用的目标在该层开始时必须已存在；目标缺失即失败。
2. **类操作顺序与新增类固定：** 同一 class 条目上的多个类操作按书写顺序依次应用。`class-add` 写入的新条目写入后即固定，不得再被任何类层操作修改：`class-string-replace*` 不能以它为目标，`hook-inject` 的 `<owner>` 与 `call-redirect` 的 `<owner>`（目标方法所在类）不能是新增类（即不能向新增类的方法注入、也不能替换其内部调用），同一目标也不能再次 `class-add`。但同一补丁文件中此前新增的类可以作为 `hook-inject` 的 `<hook-owner>` 或 `call-redirect` 的 `<new-owner>` 被引用。
3. **校验：** 任一被变换或新增的类在解析、重映射、栈帧重算或结构校验中失败，整个补丁失败且不产出输出文件。
4. **冲突规则扩展：** `json-patch` 遵守上述冲突规则；v2 既有规则仍然禁止 `resource-copy` 目标与已删除条目被其他操作指向。
5. **原子性与签名：** 输出先写到目标目录的临时文件，再原子移动到最终位置。只要存在至少一个操作，就移除 `META-INF/*.SF|RSA|DSA|EC`；操作列表为空时逐字节复制原版 jar 并保留签名。
6. **确定性：** 相同输入 jar 字节、映射文件字节、patchset 树与 patcher 版本必须产出逐字节相同的输出 jar。保留原条目顺序；新条目按操作顺序追加并使用确定性 1980-01-01 时间戳；输出中不得泄漏时间戳、临时路径或随机标识。
7. **安全边界：** patcher 绝不加载、执行或初始化被补丁的类或 hook，应用补丁期间不访问网络，并拒绝无法解析的类层符号。所有源码与补丁路径都必须留在 patchset 根目录内；符号链接或路径穿越逃逸均报错。

<!-- G i t H ub @ Star sailsClover -->

## Patcher 调用（v3）

```text
java -jar patcher/SailsPatcher.jar \
  --input <vanilla.jar> --output <patched.jar> \
  --side client --mc-version 26.4.1 \
  --patchset-version 26.4.1-sails.4 \
  --patchset-dir <patchset-root> \
  --mappings <client_mappings.txt>
```

当所有类层符号都能直接对输入 jar 解析（例如未混淆 jar）时，可以省略 `--mappings`；若混淆目标的官方名只存在于映射表中，则必须提供。

<!-- Git Hub@ Star sails Clover -->

示例（`patches/client.patch` 节选，仅示意语法）：

```text
spec-version	3
mc-version	26.4.1
patchset-version	26.4.1-sails.4
class-add	content/classes/dev/sails/content/SailsBootstrap.class	dev/sails/content/SailsBootstrap.class
hook-inject	net/minecraft/server/Bootstrap	bootStrap	()V	entry	dev/sails/content/SailsBootstrap	onBootstrap	()V
json-patch	data/minecraft/worldgen/biome/the_end.json	patches/json/end_spawns.json
```

<!-- G i tH ub @ Starsa ils Clover -->

## 一致性验收清单

v3 实现至少必须证明：

- 既有 v2 补丁仍以相同结果应用，且只支持 v2 的 patcher 会拒绝 `spec-version 3`；
- 未混淆夹具无需映射即可按原名解析；混淆夹具必须要求 `--mappings`，并能重映射 `class-add` 引用与描述符；
- 每个 `hook-inject` 注入点都通过校验并保持原有行为（含构造器、void 方法与 category-2 值）；构造器 `entry`、命中 0 处、越界与描述符不匹配均 fail-closed；
- `call-redirect` 的同族重定向拒绝描述符/指令种类变化；静态转发要求新旧描述符满足 receiver 前置规则且结果通过校验；`invokevirtual`/`invokeinterface` 之外不得静态转发；
- `class-add` 新增的类可作为后续 `hook-inject` 的 hook 属主或 `call-redirect` 的新调用目标被引用，而针对新增条目自身的修改类操作 fail-closed；
- `json-patch` 在 `test` 失败、缺失路径、重复键与冲突目标时失败且不写出残缺 jar；
- 相同输入运行两次产出逐字节相同的 jar。

## 非目标（v3）

- 不引入运行时加载器、事件总线、Mixin 或运行时依赖；字节码库（如 ASM）允许以 shade 方式打进 `SailsPatcher.jar`，用户机器不需要额外依赖。
- 不在应用补丁时编译 Java 源码；`class-add` 只接收已编译 `.class`，编译由 `content/` 模块的构建脚本完成。
- 不提交或分发官方映射文件与 Mojang jar；映射文件只是临时、校验过的输入。
- 不改变 `<mc_version>-sails.<N>` 版本号规范与上游同步流水线。

## 实现说明

- 上游同步在版本元数据提供 `downloads.client_mappings` / `downloads.server_mappings` 时，将其描述记录在 `upstream.json` 顶层的 `mappings` 对象中；映射文件下载到临时缓存，校验 SHA-1 与大小后通过 `--mappings` 传给 `SailsPatcher`，绝不提交。
- 更多注入点（例如 `after-new` 或异常处理器入口）不属于 v3；新增注入点或改变语义必须递增 spec-version。
- 服务端 bundler 透明处理：当 `--side server` 收到 Mojang bundler jar（包含 `META-INF/versions.list` 及其列出的嵌套服务端 jar）时，patcher 会把 `patches/server.patch` 应用到嵌套 jar，写回外层 jar 并更新 `META-INF/versions.list` 中的 SHA-256 字段，bundler 之后会正常解包并校验打好补丁的服务端 jar。

<!-- G itH ub@ Star sa ilsC lover -->