# Changelog

All notable changes to Minecraft Sails Edition are documented in this file.

<!-- GitHub@ Starsai lsClover -->

## [26.4.1-sails.3] - 2026-12-21

### Added

- `upstream.json` (`sails.upstream/v1`) pinning the Mojang baseline metadata
  and official client/server jar descriptors (`url`, `sha1`, `size`).
- Stdlib-only upstream tooling `tools/sails_upstream.py` with:
  - `status` — manifest polling against the configured `release`/`snapshot`
    channel (exit `0` current, `10` update available);
  - `check` — version-surface consistency, Mojang metadata drift detection,
    official jar SHA-1/size verification and patcher compatibility report;
  - `bootstrap <version>` — deterministic baseline rebase to
    `<version>-sails.1` (metadata, patch headers, README/CHANGELOG updates)
    plus compatibility report and fail-closed exit codes.
- Fixture-based unit tests in `tools/tests/test_upstream.py`.
- GitHub Actions:
  - `.github/workflows/ci.yml` — patcher build/self-test, upstream unit tests,
    and official-jar compatibility check;
  - `.github/workflows/upstream-sync.yml` — hourly Mojang manifest polling,
    `baseline/<version>` branch creation, compatibility report and PR (draft
    when a patch side fails); optional SSH-signed bot commits through
    `UPSTREAM_SYNC_SSH_KEY`.
- Documentation: `docs/UPSTREAM.md` and `docs/UPSTREAM_CN.md`.

### Changed

- Bumped patchset version from `26.4.1-sails.2` to `26.4.1-sails.3`; patch
  operations themselves are unchanged (title and splash behavior stay the same).
- Updated README, architecture flow and version references for the upstream
  sync pipeline.

## [26.4.1-sails.2] - 2026-12-21

### Added

- **Sails Patch Spec v2** (`spec-version 2`), with required `spec-version`,
  `mc-version`, and `patchset-version` headers validated against the patcher
  arguments and `<mc-version>-sails.<N>` format.
- New declarative operations:
  - `class-string-replace-regex` for regex edits of constant-pool UTF-8 strings,
  - `resource-prepend-line`, `resource-insert-line-after`,
    `resource-delete-line`, `resource-replace`, and `resource-ensure-line`,
  - `resource-copy` for overlaying files from the patchset directory,
  - `entry-delete` and `entry-delete-prefix`.
- Escape support (`\\`, `\t`, `\n`, `\r`, `\uXXXX`), strict path validation,
  conflict detection, deterministic new-entry timestamps, and atomic output
  writes so failed patches never leave a partial jar.
- Versioning policy: Mojang's manifest version is kept verbatim as
  `mc_version`, while Sails releases use `<mc_version>-sails.<N>` with
  immutable Git tags (`docs/VERSIONING.md`, `docs/VERSIONING_CN.md`).
- Documentation: `docs/PATCH_SPEC.md`, `docs/PATCH_SPEC_CN.md`.
- Patcher self-test suite (`patcher/test.ps1`, `patcher/test.sh`,
  `patcher/test/dev/sails/patcher/SailsPatcherSelfTest.java`).

### Changed

- Bumped patchset version from `26.4.1-sails.1` to `26.4.1-sails.2`; window
  title and splash behavior remain unchanged (splash now uses idempotent
  `resource-ensure-line`).

## [26.4.1-sails.1] - 2026-12-21

### Added

- Initial repository bootstrap for the patch-based fork of Minecraft: Java Edition
  26.4.1, compatible with MDL native patchsets (`mdl.patchset/v1`).
- Zero-dependency offline patcher (`patcher/SailsPatcher.java`, Java 17+, built as
  `patcher/SailsPatcher.jar`) supporting declarative patch specs:
  - `class-string-replace` for constant-pool UTF-8 string constants,
  - `resource-append-line` for UTF-8 text resources,
  - signature-file stripping when a jar is modified.
- First visible patch: game window title becomes `Minecraft Sails Edition 26.4.1`.
- New main-menu splash line: `Sails Edition!`.
- Empty dedicated-server patch spec; the official server jar is copied unchanged.
- Documentation: English and Chinese READMEs, architecture notes, gitignore, and
  cross-platform patcher build scripts.