# Architecture

<!-- GitHub@ Starsails Clover -->

## Patch flow

```text
official 26.4.1 client.jar (downloaded by MDL from Mojang's manifest)
        │
        ▼
SailsPatcher  --input {input} --output {output} --side client
              --mc-version 26.4.1 --patchset-version 26.4.1-sails.2
              --patchset-dir {patchset_dir}
        │  reads patches/client.patch (Sails Patch Spec v2)
        │  - validates spec-version/mc-version/patchset-version headers
        │  - class-string-replace[-regex]: rewrites CONSTANT_Utf8 entries,
        │    keeps constant-pool indices valid
        │  - text ops: append/prepend/insert/delete/replace/ensure lines
        │  - resource-copy: adds or overwrites jar entries from the patchset
        │  - entry-delete / entry-delete-prefix: removes jar entries
        │  - rejects conflicts and missing targets (fail-closed)
        │  - strips META-INF/*.SF|RSA|DSA|EC when the jar is modified
        │  - writes through a temp file and moves atomically
        ▼
{output} → MDL copies to the instance's versions/26.4.1/26.4.1.jar
        │  MDL records patched_sha1 in patchset/state.json and verifies on every launch
        ▼
patched jar launched by MDL
```

See [PATCH_SPEC.md](PATCH_SPEC.md) for the full syntax and
[VERSIONING.md](VERSIONING.md) for the release versioning rules.

## Design choices

- **No third-party runtime dependencies**: the patcher is a single Java 17+ jar
  (`SailsPatcher.jar`, source in `patcher/src`) built only on the JDK standard
  library, so it runs on MDL's Java 25 runtime without extra downloads.
- **Declarative patch specs**: `patches/client.patch` and `patches/server.patch`
  describe operations instead of embedding class bytes, keeping the repository
  free of Mojang code and easy to rebase when the baseline moves.
- **Fail-closed and deterministic**: every operation must match; conflicts are
  rejected; new jar entries get a fixed 1980-01-01 timestamp; output is written
  to a temp file in the destination directory and atomically moved into place.
- **Explicit baseline and version guards**: `patchset.json` (`mc_version`,
  `version`), both patch spec headers (`mc-version`, `patchset-version`), and
  the patcher CLI arguments must match; Sails versions must use
  `<mc_version>-sails.<N>`.
- **Signature handling**: the official client jar is signed (`META-INF/MOJANGCS.*`).
  Any byte change invalidates those signatures, so the patcher drops only the
  `META-INF/*.SF`, `*.RSA`, `*.DSA`, `*.EC` files when it modifies a jar. An
  empty operation list copies the vanilla jar byte-for-byte with signatures
  intact.
- **Server parity**: `patches/server.patch` has no operations in `sails.2`; the
  patcher copies the official server jar byte-for-byte, so `mdl patchset apply
  --server` and `mdl server launch` work without special cases.

## Legal boundary

- The repository stores only original code, metadata, documentation and patch
  descriptions.
- No Minecraft jars, decompiled Minecraft source, or patched jars are committed.
- `patchset.json` contains no remote `files` URLs and never ships binaries from
  Mojang; the input jar always comes from the user's own official installation.
- The project is unofficial and non-commercial; do not use Mojang/Microsoft
  names or logos as branding.

## Next step (Step 3)

Add a `tools/sync-mojang` pipeline that polls
`https://piston-meta.mojang.com/mc/game/version_manifest_v2.json`, downloads each
new snapshot/release, decompiles it with Vineflower, rebases the patch specs and
reports conflicts in CI before a Sails Edition release.