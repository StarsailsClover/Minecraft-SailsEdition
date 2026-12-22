# Sails Patch Spec v3

<!-- Git Hub@ Starsai lsClover -->

> **Status: Implemented (`spec-version 3`).** `SailsPatcher` accepts both
> `spec-version 2` and `spec-version 3` and implements the mapping, class
> injection, bytecode transformation and JSON-merge operations defined here.
> The v3 operation set is rejected when declared under `spec-version 2`; see
> [ARCHITECTURE.md](ARCHITECTURE.md) for the patcher design.

v3 extends patch granularity from constant-pool strings and text resources to
**class injection, bytecode transformation and JSON patching**, so original
Sails content modules (blocks, mobs, item behaviour, data-driven content) can
ride on the declarative pipeline. Design principles match v2: declarative,
fail-closed, deterministic, atomic, and no Minecraft binaries in the
repository.

## Relationship to v2

- File layout, TAB separation, comments, escapes, UTF-8 handling and required
  headers are unchanged; a v3 patch sets `spec-version` to `3`.
- Every v2 operation remains valid with unchanged semantics. A v3 patch file
  may mix v2 and v3 operation families.
- A patcher that implements only v2 rejects a `spec-version 3` file during
  header validation (fail-closed). A patcher must also reject any
  `spec-version` it does not implement and must never silently downgrade.
- `mc-version` and `patchset-version` validation follow
  [VERSIONING.md](VERSIONING.md); v3 does not change the version policy.

## Names and mapping resolution

Class-layer operands (`class-add`, `hook-inject`, `call-redirect`) are written
in **Mojang official names** and resolved against the target side and version:

- `<class>` and `<owner>` are JVM internal names (slash-separated, no
  `.class`), for example `net/minecraft/server/Bootstrap`.
- `<name>` is a method or field name. `<desc>` is a standard JVM descriptor
  whose class names are written in official names, for example
  `(Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)V`.
- `<init>` and `<clinit>` are special names and are never remapped.
- Names under `dev/sails/` and classes added by `class-add` in the current
  patch file are Sails-owned and are never remapped; they are used verbatim.

Resolution for each symbol is deterministic and fail-closed:

1. When `--mappings <file>` is supplied and the official name is present in
   the mapping table, map it to its target name. The mapped class or member
   must exist in the input jar or in a class added earlier in the current
   patch file; otherwise fail (never fall back silently when a mapping says
   the symbol should exist elsewhere).
2. Otherwise, if the exact symbol exists directly in the input jar, use it
   verbatim. This covers unobfuscated jars, development jars and Sails-owned
   classes.
3. Otherwise fail and report the unresolved symbol; if no `--mappings` was
   supplied, the diagnostic must mention that mappings may be required.

<!-- Git Hub @ Starsa ilsClover -->

Mapping files are Mojang ProGuard-format text from the version JSON entries
`downloads.client_mappings` (client side) and `downloads.server_mappings`
(server side). `--mappings` is optional for patches that need no remapping; it
is required whenever a class-layer symbol cannot be resolved directly. Mapping
files are read from a local temporary path, verified when fetched, and are
never committed or bundled in release artifacts. Duplicate or malformed
mapping entries are errors. A class file remapped by `class-add` remaps its
symbolic class/member references and descriptors (including inner-class and
array descriptors); literal string constants are not rewritten (use
`class-string-replace` for those).

<!-- G itH ub @ Starsa ilsClo ver -->

## New operations

<!-- G i t H ub@ Starsai lsClover -->

### Class injection

| Syntax | Semantics |
| --- | --- |
| `class-add<TAB><source-path><TAB><jar-path>` | Remap a compiled `.class` file from the patchset (compiled against official names) and add it to the jar. `<source-path>` obeys the v2 patchset-relative path rules and cannot escape the patchset. `<jar-path>` must end in `.class` and equal the remapped `this_class` internal name plus `.class`; otherwise fail. The destination entry must not already exist. |

The added class file must be valid, use a class-file version supported by the
patcher's bytecode library, and pass verification after remapping. Added
entries use the deterministic 1980-01-01 JAR timestamp used by v2 new entries.
Once written, an added entry is frozen: no other class-layer operation in the
same patchset may modify it (see execution model item 2). A class added
earlier in the same patch file may be referenced as a `hook-inject`
`<hook-owner>` (the class containing the hook method) or as a `call-redirect`
`<new-owner>` (the redirected call target).

### Bytecode injection

```text
hook-inject<TAB><owner><TAB><name><TAB><desc><TAB><point><TAB><hook-owner><TAB><hook-name><TAB><hook-desc>
```

Inserts one `invokestatic <hook-owner>.<hook-name><hook-desc>` into the body
of `<owner>.<name><desc>` at `<point>`. The target method must exist and have a
`Code` attribute; abstract and native methods fail.

`<point>` is a single whitespace-free field:

| point | Injection position |
| --- | --- |
| `entry` | Before the first instruction of the method body |
| `before-return` | Before every return instruction, including constructors and void methods |
| `before-invoke:<owner>#<name><desc>[#<n>]` | Before the matched invoke instruction |
| `after-invoke:<owner>#<name><desc>[#<n>]` | After the matched invoke instruction |
| `after-get:<owner>#<name>:<desc>[#<n>]` | After the matched field read (`getstatic` / `getfield`) |
| `after-put:<owner>#<name>:<desc>[#<n>]` | After the matched field write (`putstatic` / `putfield`) |

`#<n>` is 1-based within the method as it exists when that operation runs;
omit it to target every match. An out-of-range index, or zero matches, fails
the whole patch. Invoke matching covers `invokevirtual`, `invokespecial`,
`invokestatic` and `invokeinterface`; field matching compares the exact owner,
name and descriptor in the instruction.

**Hook contract.** `hook-desc` must end with `)V`: hooks return `void` and
their return value is never consumed. Its argument list must match the
automatic context item-for-item, with no implicit conversions; a mismatch
fails. The hook owner must resolve to an existing class in the input jar or a
class added earlier in the patch file.

| point | Arguments passed to the hook, in order |
| --- | --- |
| `entry`, `before-invoke` | `this` for instance targets, then all original target-method parameters; static targets pass only the parameters |
| `before-return` | As `entry`; plus the original return value when the target is non-void |
| `after-invoke` | As `entry`; plus the callee's return value when the callee is non-void |
| `after-get`, `after-put` | As `entry`; plus the field value read/written, typed as the field type |

`entry` is forbidden on constructors (`<init>`) because `this` is uninitialized
before the superclass constructor call. `before-return` on a constructor is
allowed and passes initialized `this` plus the constructor parameters. Every
return instruction in the method is matched; a method with no return
instruction fails. The hook executes synchronously on the calling thread;
exceptions thrown by the hook propagate to the caller and must not be caught
or swallowed by the injected call.

<!-- Git Hub @ Star sailsClover -->

**Stack and behaviour preservation.** Injection must not change the original
operand stack, local-variable values or control flow seen by surrounding
instructions, apart from the hook call itself:

- `entry` and `before-invoke` load the target method's receiver/parameters
  from locals; they must not consume the caller's pending operands or callee
  arguments. For `before-invoke`, the hook receives the **target method's**
  receiver/parameters, not the callee's arguments.
- `before-return` keeps the original return value on the stack for the return
  instruction while passing a copy to the hook.
- `after-invoke` keeps the callee's result (if any) on the stack for the
  original code while passing a copy to the hook.
- `after-get` keeps the loaded field value on the stack; `after-put` preserves
  the post-write stack state while passing the value that was written.
- For category-2 values (`long`/`double`), the patcher uses the corresponding
  two-slot stack/local operations and keeps the hook descriptor exact.

After all class-layer operations, every transformed or added class is
verified structurally (for example `CheckClassAdapter` or equivalent), with
`max_stack`, `max_locals` and `StackMapTable` recomputed using the class
hierarchy of the input jar plus classes added earlier in the patch. Failure to
resolve hierarchy types, recompute frames, or verify a class fails the whole
patch. Multiple class operations on the same class apply in file order; match
indices are always evaluated against the class state produced by earlier
operations.

`call-redirect`:

```text
call-redirect<TAB><owner><TAB><name><TAB><desc><TAB><old-owner><TAB><old-name><TAB><old-desc><TAB><new-owner><TAB><new-name><TAB><new-desc>[<TAB><n>]
```

Replaces calls to `<old>` inside the target method with calls to `<new>`.
`<n>` is 1-based; omit it to replace every match. Zero matches or an
out-of-range index fails. Old and new owners/names/descriptors resolve through
the same mapping rules as other class-layer operands. `invokedynamic` and
method-handle constants are not matched. The replacement target must exist in
the input jar or in a class added earlier in the patch file. Two forms:

- **Same-kind redirect**: `<new-desc>` is identical to `<old-desc>` and the
  invoke opcode (`invokevirtual` / `invokespecial` / `invokestatic` /
  `invokeinterface`) is unchanged; only owner/name (and static/special
  legality) may change.
- **Static forwarding** (only when the original call is `invokevirtual` or
  `invokeinterface`): `<new>` is an `invokestatic` method whose `<new-desc>`
  equals `<old-desc>` with the receiver type (`<old-owner>`) prepended to the
  parameter list and the same return type. The patcher rewrites the call to
  `invokestatic`, passing the original receiver as the first argument
  (category-2 arguments occupy two slots per the JVM rules). For example
  `invokevirtual Foo.bar(I)Z` can be forwarded to
  `invokestatic SailsHooks.bar(L…/Foo;I)Z`; the forwarding method decides
  whether to delegate to the original logic — the patcher performs no
  interception or callback itself.

The result of either form must pass bytecode verification, otherwise the
whole patch fails.

<!-- G i tH ub @ Starsa ils C lover -->

### JSON merge

| Syntax | Semantics |
| --- | --- |
| `json-patch<TAB><jar-path><TAB><patch-file>` | Apply a JSON Patch document from `<patch-file>` (RFC 6902 array supporting only `add`, `remove`, `replace`, `test`) to the existing JSON entry at `<jar-path>`. `<patch-file>` obeys the patchset-relative path rules and cannot escape the patchset. |

- Each patch operation is applied in array order; `<patch-file>` must be valid
  UTF-8 JSON containing only an array of operation objects with the required
  RFC 6902 members. Unknown operations (`move`, `copy`, etc.), missing
  members, or malformed JSON fail the whole patch.
- Paths use RFC 6901 JSON Pointers; array append uses `/-`. A failed `test`,
  a missing target for `remove`/`replace`, an invalid path, a non-JSON target
  entry, or duplicate object keys in the existing JSON or patch document fails
  the operation (fail-closed). Replacing the document root with `add` or
  `replace` is allowed only if the result remains valid JSON; an entry must
  still exist after the patch.
- Output is UTF-8 without BOM, two-space indented, preserves existing object
  key order, appends new object keys at the end, and ends with a newline.
  Serialization must be deterministic for identical inputs.
- `json-patch` cannot share `<jar-path>` with `resource-copy`, text resource
  operations, `class-string-replace*`, or class-layer operations. Multiple
  `json-patch` operations may target the same JSON entry; they apply in file
  order and each sees the result of the previous one.

<!-- Git Hub @ Star sailsClover -->

## Execution model (deltas from v2)

v2's execution model still applies, plus:

1. **Layered execution:** structural layer (`entry-delete*`,
   `resource-copy`) → data/text layer (text resource operations,
   `json-patch`) → class layer (`class-string-replace*`, `class-add`,
   `hook-inject`, `call-redirect`). Order within a layer is file order.
   Cross-layer targets must already exist when their layer starts; a missing
   target fails.
2. **Class ordering and frozen added classes:** multiple class operations on
   the same class entry apply in written order. An entry written by `class-add`
   is frozen once written and cannot be modified by any later class-layer
   operation: `class-string-replace*` cannot target it, neither the `<owner>`
   (target method's class) of `hook-inject` nor the `<owner>` of
   `call-redirect` may be an added class (no injecting into its methods or
   replacing calls inside it), and the same destination cannot be `class-add`ed
   again. An added class may, however, be referenced as the `<hook-owner>` of
   `hook-inject` or the `<new-owner>` of `call-redirect`.
3. **Verification:** any transformed or added class that fails parsing,
   remapping, stack-map recomputation or structural verification fails the
   whole patch; no output file is produced.
4. **Conflict rule extension:** `json-patch` follows the conflict rules above;
   existing v2 rules still forbid a `resource-copy` destination and a deleted
   entry from being targeted by other operations.
5. **Atomicity and signatures:** output is written to a temporary file in the
   destination directory and moved into place atomically. Whenever at least
   one operation exists, `META-INF/*.SF|RSA|DSA|EC` files are stripped; an
   empty operation list copies the vanilla jar byte-for-byte with signatures
   intact.
6. **Determinism:** identical input jar bytes, mapping file bytes, patchset
   tree and patcher version must produce a byte-identical output jar. Original
   entry order is preserved; new entries are appended in operation order with
   the deterministic 1980-01-01 timestamp; no timestamps, temporary paths or
   random identifiers may leak into output.
7. **Safety boundary:** the patcher never loads, executes or initializes
   patched classes or hooks, never fetches network resources during apply, and
   rejects class-layer symbols it cannot resolve. All source and patch paths
   must stay inside the patchset root; symlink or traversal escapes are errors.

<!-- GitH ub @ Star sails Clover -->

## Patcher invocation (v3)

```text
java -jar patcher/SailsPatcher.jar \
  --input <vanilla.jar> --output <patched.jar> \
  --side client --mc-version 26.4.1 \
  --patchset-version 26.4.1-sails.4 \
  --patchset-dir <patchset-root> \
  --mappings <client_mappings.txt>
```

`--mappings` may be omitted when every class-layer symbol resolves directly
against the input jar (for example an unobfuscated jar); it is required for
obfuscated targets whose official names exist only in the mapping table.

Example (`patches/client.patch` excerpt, syntax illustration only):

```text
spec-version	3
mc-version	26.4.1
patchset-version	26.4.1-sails.4
class-add	content/classes/dev/sails/content/SailsBootstrap.class	dev/sails/content/SailsBootstrap.class
hook-inject	net/minecraft/server/Bootstrap	bootStrap	()V	entry	dev/sails/content/SailsBootstrap	onBootstrap	()V
json-patch	data/minecraft/worldgen/biome/the_end.json	patches/json/end_spawns.json
```

<!-- G i t H ub @ Star sailsClover -->

## Conformance checklist

An implementation of spec v3 must at least prove:

- existing v2 patches still apply with unchanged results, and `spec-version 3`
  is rejected by a v2-only patcher;
- direct-name resolution works without mappings on an unobfuscated fixture,
  while an obfuscated fixture requires `--mappings` and remaps `class-add`
  references and descriptors;
- every `hook-inject` point passes verification and preserves original
  behaviour (including constructors, void methods and category-2 values);
  constructor `entry`, zero-match, out-of-range and descriptor-mismatch cases
  fail closed;
- `call-redirect` rejects descriptor/opcode changes for same-kind redirects;
  static forwarding requires the receiver-prepended descriptor rule and a
  verified result, and is rejected for anything other than
  `invokevirtual`/`invokeinterface`;
- a class added by `class-add` may be referenced as a later `hook-inject`
  hook owner or a `call-redirect` new call target, while mutating operations
  aimed at the added entry itself fail closed;
- `json-patch` rejects `test` failures, missing paths, duplicate keys and
  conflicting targets without writing a partial jar;
- two runs over identical inputs produce byte-identical output jars.

## Non-goals (v3)

- No runtime loader, event bus, Mixin, or runtime dependency; a bytecode
  library (e.g. ASM) may be shaded into `SailsPatcher.jar`, so user machines
  need nothing extra.
- No Java source compilation at apply time; `class-add` accepts compiled
  `.class` files only. Compilation belongs to the `content/` module's build
  script.
- No official mappings or Mojang jars are committed or distributed; mapping
  files are temporary verified inputs only.
- The `<mc_version>-sails.<N>` versioning policy and upstream sync pipeline
  are unchanged.

## Implementation notes

- Upstream sync records optional Mojang mapping descriptors
  (`downloads.client_mappings` / `downloads.server_mappings`) under a top-level
  `mappings` object in `upstream.json` when the version metadata provides them.
  Mapping files are downloaded to a temporary cache, checked for SHA-1 and size,
  passed to `SailsPatcher` via `--mappings`, and never committed.
- Additional injection points (for example `after-new` or exception-handler
  entries) are outside v3; adding a point or changing semantics requires a new
  spec version.
- Server bundler transparency: when `--side server` receives Mojang's bundler
  jar (identified by `META-INF/versions.list` plus its listed nested server
  jar), the patcher applies `patches/server.patch` to the nested jar, replaces
  the entry inside the outer jar, and updates the SHA-256 field in
  `META-INF/versions.list`. The bundler then extracts and verifies the patched
  inner server jar normally.

<!-- G itH ub@ Star sa ilsC lover -->