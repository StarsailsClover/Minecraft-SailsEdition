# Architecture

<!-- GitHub@ Starsails Clover -->

## Patch flow

```text
official 26.4.1 client.jar (downloaded by MDL from Mojang's manifest)
        │
        ▼
SailsPatcher  --input {input} --output {output} --side client
              --mc-version 26.4.1 --patchset-version 26.4.1-sails.5
              --patchset-dir {patchset_dir} [--mappings <local-mappings>]
        │  reads patches/client.patch (Sails Patch Spec v3)
        │  - validates spec-version/mc-version/patchset-version headers
        │  - resolves official class-layer names directly or via --mappings
        │  - structure layer: entry-delete*, resource-copy
        │  - data/text layer: text ops, resource-ensure-line, json-patch
        │  - class layer: class-string-replace[-regex], class-add,
        │    hook-inject, call-redirect
        │  - recomputes frames and verifies transformed/added classes (ASM)
        │  - rejects conflicts and missing targets (fail-closed)
        │  - strips META-INF/*.SF|RSA|DSA|EC when the jar is modified
        │  - writes deterministically through a temp file and moves atomically
        ▼
{output} → MDL copies to the instance's versions/26.4.1/26.4.1.jar
        │  MDL records patched_sha1 in patchset/state.json and verifies on every launch
        ▼
patched jar launched by MDL
```

See [PATCH_SPEC_V3.md](PATCH_SPEC_V3.md) for the current syntax and
[VERSIONING.md](VERSIONING.md) for the release versioning rules.

## Design choices

- **Self-contained patcher**: the patcher is a single Java 17+ jar
  (`SailsPatcher.jar`, source in `patcher/src`) built on the JDK standard
  library plus vendored ASM 9.10.1 (BSD-3-Clause), which is shaded into the
  jar for class-file remapping, transformation, frame recomputation and
  verification. Users need only Java; no network access or extra downloads are
  required at apply time.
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
- **Server parity**: `patches/server.patch` mirrors the server-applicable
  content/data/hook operations from the client patch (excluding client-only
  assets and renderer classes). When the official server jar is a bundler with
  a nested `META-INF/versions/<mc>/server-<mc>.jar`, the patcher extracts and
  patches the nested jar in memory, replaces it inside the outer jar, and
  updates the nested jar's SHA-256 in `META-INF/versions.list` so the bundler
  extracts the patched server. Non-bundled server jars are patched directly as
  before.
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

## Step 4 delivered (Patch Spec v3)

Sails Patch Spec v3 is implemented in `SailsPatcher`: ProGuard mapping
resolution via optional `--mappings`, `class-add`, `hook-inject`,
`call-redirect` (same-kind and static forwarding) and RFC 6902 `json-patch`,
backed by vendored ASM 9.10.1 for class remapping, frame recomputation and
verification. The spec lives in [PATCH_SPEC_V3.md](PATCH_SPEC_V3.md) /
[PATCH_SPEC_V3_CN.md](PATCH_SPEC_V3_CN.md). Upstream sync passes verified
mapping files from temporary storage when Mojang metadata publishes them.

## Next step (Step 5)

Add real Sails Edition gameplay/experience changes on top of the synced
baseline using the v3 pipeline, starting with the Drop 1 Echoes design
([docs/drops/drop-1-echoes/DESIGN_CN.md](drops/drop-1-echoes/DESIGN_CN.md)).