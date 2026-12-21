# Changelog

All notable changes to Minecraft Sails Edition are documented in this file.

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