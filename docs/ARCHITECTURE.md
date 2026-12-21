# Architecture

<!-- GitHub@ Starsails Clover -->

## Patch flow

```text
official 26.4.1 client.jar (downloaded by MDL from Mojang's manifest)
        │
        ▼
SailsPatcher  --input {input} --output {output} --side client
              --mc-version 26.4.1 --patchset-version 26.4.1-sails.3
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
- **Server parity**: `patches/server.patch` has no operations in `sails.3`; the
  patcher copies the official server jar byte-for-byte, so `mdl patchset apply
  --server` and `mdl server launch` work without special cases.
- **Upstream tracking**: `upstream.json` pins Mojang's manifest metadata and
  official jar descriptors. `tools/sails_upstream.py` checks the manifest,
  validates all version surfaces, bootstraps new baselines, and verifies official
  jars in temporary storage. GitHub Actions runs the same verification and opens
  a baseline PR when a new Mojang version appears (see `docs/UPSTREAM.md`).

## Legal boundary

- The repository stores only original code, metadata, documentation and patch
  descriptions.
- No Minecraft jars, decompiled Minecraft source, or patched jars are committed.
- `patchset.json` contains no remote `files` URLs and never ships binaries from
  Mojang; the input jar always comes from the user's own official installation.
- The project is unofficial and non-commercial; do not use Mojang/Microsoft
  names or logos as branding.

## Upstream sync pipeline (Step 3)

```text
Mojang version_manifest_v2.json
        │  scheduled hourly / workflow_dispatch (upstream-sync.yml)
        ▼
tools/sails_upstream.py status
        │  current baseline == latest? ──yes──► done
        ▼ no
baseline/<version> branch
        │  tools/sails_upstream.py bootstrap <version>
        │  - pin upstream.json (metadata + jar sha1/size)
        │  - bump patchset.json, patch headers, README/CHANGELOG
        │  - download official jars to temp dir, SHA-1/size verify
        │  - apply SailsPatcher.jar for client and server
        ▼
compatibility report + PR (draft if any patch side fails)
        │  ci.yml re-runs self-tests + unit tests + official-jar check
        ▼
review, merge, manual SSH-signed tag v<version>
```

## Next step (Step 4)

Add real Sails Edition gameplay/experience changes on top of the synced
baseline. The current declarative patcher edits constant-pool strings, text
resources and jar entries; method-level bytecode transformations will be added
in Patch Spec v3 when the first gameplay patch needs them.

The v3 draft (class injection, bytecode hooks, JSON patch, and the mapping
layer backed by `--mappings`) lives in [PATCH_SPEC_V3.md](PATCH_SPEC_V3.md) /
[PATCH_SPEC_V3_CN.md](PATCH_SPEC_V3_CN.md); it is a specification only and is
not implemented by `SailsPatcher` yet.