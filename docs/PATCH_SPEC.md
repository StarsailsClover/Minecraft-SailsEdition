# Sails Patch Spec v2

<!-- G i tH ub@ Starsa ilsClover -->

> Historical base grammar reference. New patch files use
> [Sails Patch Spec v3](PATCH_SPEC_V3.md) (`spec-version 3`); every operation
> documented here remains valid there with unchanged semantics. `SailsPatcher`
> still accepts `spec-version 2` files that use only these operations.

`patches/<side>.patch` files describe local, deterministic modifications to an
official Minecraft jar. `side` is `client` or `server`. The patcher only stores
original tooling and patch descriptions; it never ships Minecraft binaries.

## File syntax

- UTF-8 text, LF line endings recommended; an optional UTF-8 BOM is accepted.
- One directive per line, fields separated by a single TAB.
- Empty/whitespace-only lines and lines starting with `#` at column 0 are
  ignored. Inline comments are not supported.
- Required headers must appear before the first operation, in any order, once:
  ```text
  spec-version	2
  mc-version	26.4.1
  patchset-version	26.4.1-sails.2
  ```
  `spec-version` must be `2`; `mc-version` must equal the exact Mojang baseline
  and `--mc-version`; `patchset-version` must match `--patchset-version` and
  follow `<mc-version>-sails.<N>` (see [VERSIONING.md](VERSIONING.md)).

### Escapes

String operands support `\\`, `\t`, `\n`, `\r`, and `\uXXXX`. Any other escape
is an error. Use `\\` for a literal backslash (for example a regex `\\d+`).
Path operands are raw: they cannot contain backslashes, control characters,
leading `/`, empty segments, `.` or `..` segments. Line operands must resolve
to a non-empty single line without `\n` or `\r`.

## Operations

### Class file operations

Class edits rebuild `CONSTANT_Utf8` entries sequentially; all constant-pool
indices stay valid. Class paths and replacements must keep the class valid.

| Syntax | Semantics |
| --- | --- |
| `class-string-replace<TAB><class><TAB><from><TAB><to>` | Replace **every** UTF-8 constant exactly equal to `<from>` with `<to>`. Fails if no constant matches. `<from>` non-empty; `<to>` may be empty. |
| `class-string-replace-regex<TAB><class><TAB><regex><TAB><replacement>` | Apply a Java regex to each UTF-8 constant; any constant matching is replaced with `Matcher.replaceAll(replacement)`. Fails if no constant matches. Use `$1` group references; escape backslashes as `\\`. |

### Text resource operations

All text operations require the target jar entry to be valid UTF-8. Existing
line endings (LF or CRLF) are detected and preserved where practical.

| Syntax | Semantics |
| --- | --- |
| `resource-append-line<TAB><path><TAB><line>` | Append `<line>` with a trailing EOL; adds a separating EOL when the file lacks one. |
| `resource-prepend-line<TAB><path><TAB><line>` | Insert `<line>` at the beginning, followed by the detected EOL. |
| `resource-insert-line-after<TAB><path><TAB><anchor><TAB><line>` | Insert `<line>` after the first line exactly equal to `<anchor>`. Fails if the anchor is absent. |
| `resource-delete-line<TAB><path><TAB><line>` | Remove every line exactly equal to `<line>`. Fails if none was removed. |
| `resource-replace<TAB><path><TAB><from><TAB><to>` | Literal replace of every occurrence of `<from>` with `<to>` (including escaped newlines/tabs). Fails if `<from>` is absent. |
| `resource-ensure-line<TAB><path><TAB><line>` | Append `<line>` only if no exact line already exists; otherwise leave bytes untouched. Always counts as matched. |

### Jar entry operations

| Syntax | Semantics |
| --- | --- |
| `resource-copy<TAB><source-path><TAB><jar-path>` | Copy a file from `<patchset_dir>/<source-path>` into the jar as `<jar-path>`, adding or overwriting the entry. Source paths are relative to the patchset directory and cannot escape it. |
| `entry-delete<TAB><path>` | Remove the exact jar entry. Fails if absent. |
| `entry-delete-prefix<TAB><prefix>` | Remove every entry whose name starts with `<prefix>` (for example `legacy/`). Fails if nothing matched. |

## Execution model

1. Input jar is read-only; output is written to a temp file in the destination
   directory and moved into place atomically so failures never leave a partial
   output.
2. `META-INF/*.SF|RSA|DSA|EC` files are stripped whenever at least one operation
   exists. An empty operation list copies the vanilla jar byte-for-byte,
   keeping its original signatures.
3. For each original jar entry, non-structural operations are applied in spec
   order. `resource-copy` overwrites the entry bytes; new entries are appended
   with a deterministic 1980-01-01 timestamp.
4. Conflict rules: a `resource-copy` destination cannot be targeted by any
   other operation (including another copy, delete, or text/class edit). A
   deleted entry cannot also be targeted by a mutating/copy operation.
5. Every operation must match at least one entry and take effect; otherwise the
   patcher fails closed. `resource-ensure-line` is the only idempotent no-op
   case (its file must still exist and match the line).
6. Unknown operation names and malformed or duplicate headers are errors.

## Patcher invocation

```text
java -jar patcher/SailsPatcher.jar \
  --input <vanilla.jar> --output <patched.jar> \
  --side client --mc-version 26.4.1 \
  --patchset-version 26.4.1-sails.2 \
  --patchset-dir <patchset-root>
```

Example (from `patches/client.patch`):

```text
spec-version	2
mc-version	26.4.1
patchset-version	26.4.1-sails.2
class-string-replace	net/minecraft/client/Minecraft.class	Minecraft	Minecraft Sails Edition
resource-ensure-line	assets/minecraft/texts/splashes.txt	Sails Edition!
```

Operations not listed here are rejected. Adding an operation or changing an
existing operation's semantics requires a new `spec-version`.