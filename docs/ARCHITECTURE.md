# Architecture

<!-- GitHub@ Starsails Clover -->

## Patch flow

```text
official 26.4.1 client.jar (downloaded by MDL from Mojang's manifest)
        │
        ▼
SailsPatcher  --input {input} --output {output} --side client --patchset-dir {patchset_dir}
        │  reads patches/client.patch
        │  - class-string-replace: rewrites CONSTANT_Utf8 entries, keeps CP indices
        │  - resource-append-line: appends UTF-8 lines to text resources
        │  - strips META-INF/*.SF|RSA|DSA|EC when the jar is modified
        ▼
{output} → MDL copies to the instance's versions/26.4.1/26.4.1.jar
        │  MDL records patched_sha1 in patchset/state.json and verifies on every launch
        ▼
patched jar launched by MDL
```

## Design choices

- **No third-party runtime dependencies**: the patcher is a single Java 17+ jar
  (`SailsPatcher.jar`, source in `patcher/src`) built only on the JDK standard
  library, so it runs on MDL's Java 25 runtime without extra downloads.
- **Declarative patch specs**: `patches/client.patch` and `patches/server.patch`
  describe operations instead of embedding class bytes, keeping the repository
  free of Mojang code and easy to rebase when the baseline moves.
- **Explicit baseline guard**: both `patchset.json` (`mc_version`) and the
  `mc-version` header in each spec must match the version passed by MDL;
  applying a 26.4.1 patchset to another version fails before writing output.
- **Signature handling**: the official client jar is signed (`META-INF/MOJANGCS.*`).
  Any byte change invalidates those signatures, so the patcher drops only the
  `META-INF/*.SF`, `*.RSA`, `*.DSA`, `*.EC` files when it modifies a jar.
- **Server parity**: `patches/server.patch` has no operations in `sails.1`; the
  patcher copies the official server jar byte-for-byte, so `mdl patchset apply
  --server` and `mdl server launch` work without special cases.

## Legal boundary

- The repository stores only original code, metadata and patch descriptions.
- No Minecraft jars, decompiled Minecraft source, or patched jars are committed.
- `patchset.json` contains no remote `files` URLs and never ships binaries from
  Mojang; the input jar always comes from the user's own official installation.
- The project is unofficial and non-commercial; do not use Mojang/Microsoft
  names or logos as branding.

## Next step (Step 2)

Add a `tools/sync-mojang` pipeline that polls
`https://piston-meta.mojang.com/mc/game/version_manifest_v2.json`, downloads each
new snapshot/release, decompiles it with Vineflower, rebases the patch specs and
reports conflicts in CI before a Sails Edition release.