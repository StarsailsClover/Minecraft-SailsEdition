# Minecraft Sails Edition

<!-- Git Hub@ Starsa ilsClover -->

Sails Edition is an unofficial, **patch-based fork** of Minecraft: Java Edition,
starting from Mojang's **26.4.1** baseline. The repository only contains original
tooling, configuration, documentation and patch descriptions. It never hosts
Minecraft jars, decompiled Mojang source, or patched binaries: every patch is
applied locally to an official jar that you already own.

> Unofficial project. Not affiliated with, endorsed by, or associated with
> Mojang Studios or Microsoft. Non-commercial use only; you must comply with the
> Minecraft EULA and own a legitimate copy of the game.

## Status: `26.4.1-sails.5`

Drop 1 "Echoes of the Void" first wave, applied through MDL's native
patchset support (`mdl.patchset/v1`, MDL v26.6.0-alpha.4+); the latest layer is
the **art v0.5 Snapshot** (resources migrated to v0.5, 星尘夜紫):

- **Drop 1 v0.5 Snapshot (incl. 2026-12-24 art integration)**: resources migrated to art v0.5 (single `voidcrystal_ore[preset=p0..p5]` block with six top-vein presets + shared side texture, standalone `voidcrystal_cluster[preset=p0..p4]` block/item that only attaches to an ore top with the same preset, inherits the preset when placed, p5 has no cluster; storage block `voidcrystal_block`, `echo_bricks` + stairs/slab/wall for both brick sets, `voidcrystal_froglight` replacing `voidcrystal_lamp`), new items `voidcrystal`, `refined_voidcrystal`, `voidcrystal_spyglass` (2× zoom) and `voidcrystal_spear` (26.4.1 kinetic weapon, between diamond and netherite), 29 recipes / 13 block loot tables (ore drops voidcrystal normally and copies its preset with silk touch; cluster drops itself); **Voidcrystal Frog** (`sails:voidcrystal_frog`, eats endermites and drops a froglight after 60 ticks, 6000-tick cooldown), **new endermite spawning** near chorus trees and when breaking chorus blocks (`SailsEndermiteSpawn`), and the v0.5 **echo wisp 晶铃水母 model** (`EchoWispModel`, 14 boxes / 5 groups) plus **v0.6 animations** (`body` root bone, `EchoWispAnimations` / `EchoWispRenderState` driving `idle` / `fly` / `startle`; startle squashes, stretches and teleports the wisp 8–16 blocks to a safe landing spot at ~0.2 s),
- **Echo Portal Ruin (`sails:echo_portal_ruin`, refined 2026-12-26)**: custom `Structure` (not Jigsaw) generating vanilla-End-noise floating islands in true End void with pools, voidcrystal frogs, chorus trees and echo wisps; the island core holds a 9×9 cut-corner end-stone-brick + purpur platform, a 4-wide × 5-high **visibly broken** portal frame outline (shared corners, 2×3 opening; three missing-block matrices — missing-corner / column-bite / broken-shoulder — mixing `echo_bricks` / `voidcrystal_block` / `voidcrystal_bricks` / `obsidian`, rotated to one of four directions) topped by two adjacent `voidcrystal_froglight` blocks plus stair/slab crown remnants (the missing-corner variant drops the right-hand stairs so nothing floats), two random `end_rod` blocks per island, low walls, iron-bar remnants, one guaranteed `sails:chests/echo_portal_ruin` loot chest, and island-surface ore clusters that prioritise one front spot and both side flanks (5–7 spots for `oreGround=true`, 3–4 otherwise) as an embedded `voidcrystal_ore[preset]` replacing the surface end-stone block with the same-preset `voidcrystal_cluster` directly above; ecology keeps clear of `RUIN_CLEAR_RADIUS = 6.0`;
- **Outer-End natural voidcrystal deposits (`sails:voidcrystal_outcrops`, reworked 2026-12-28)**: new `VoidcrystalOutcropFeature` (`sails:voidcrystal_outcrop`) injected via four biome json-patches into `end_highlands` / `end_midlands` / `end_barrens` / `small_end_islands` (not main-island `the_end`), placed with `rarity_filter chance=32` → `in_square` → `heightmap MOTION_BLOCKING` → `biome`; only on open End-stone tops it replaces the surface end-stone block itself with `voidcrystal_ore[p0..p4]` (flush/embedded in the ground, no longer raised) and places a same-preset `voidcrystal_cluster` in the air cell above, while also growing a connected 1–4 block buried vein of the same preset inside end stone (`origin.y-2` to `origin.y-8`, only truly buried end stone with a non-air/non-replaceable block above, no clusters); still grows up to 1–3 surface ore+cluster spots per trigger and skips chorus plants, water and non-end-stone cover;
- **Drop 1 art drop v0.4** (Stardust Night Purple) foundation: v0.4 textures
  and 43 resource JSON files under `resources/assets/sails/`, injected with
  `resource-copy` (now superseded by the v0.5 set above),
- **original `content/` module** compiled for 26.4.1 (JDK 25): registers the
  voidcrystal ore (single block, multiple presets), standalone cluster, block
  set (storage/bricks/chiseled/echo bricks + stairs/slab/wall/froglight), items
  (voidcrystal, refined voidcrystal, spyglass, spear), entities, `sails:blink` /
  `sails:still_gaze` effects and `sails:blink` potion; new blocks/items are
  merged into the vanilla creative tabs through `SailsCreativeIntegration`
  (building 10, natural 2, functional 1, tools 2, combat 1, food 4, ingredients
  3, spawn eggs 2, and the Search tab), with no standalone `sails:main` tab,
- data pack resources: block loot tables, crafting/stonecutting/smelting
  recipes, custom block tags, `minecraft:mineable/pickaxe` and
  `minecraft:needs_iron_tool` additions via `json-patch`, and `en_us` /
  `zh_cn` language entries,
- first gameplay hooks: **Still Gaze** via `call-redirect` static forwarding on
  `Enderman.isBeingStaredBy` (`LivingEntity.isLookingAtMe` →
  `SailsHooks.isLookingAtMe`), and **Blink** via a `ServerPlayer.tick()` entry
  hook (`SailsBlink.tick`) implementing the 4-block sneak+jump dash,
- consumables and brewing: roasted chorus fruit, two effect stews, vial of
  Still Gaze, `sails:blink` / `sails:long_blink` potions and six data-driven
  brewing recipes (26.4.1 uses `minecraft:brewing` recipe JSON),
- **Echo Wisp** entity (`sails:echo_wisp`) with spawn egg, loot table,
  full-bright renderer (original v0.5 `EchoWispModel` 晶铃水母, 14 boxes /
  5 groups, 64×64, plus v0.6 `body` root bone and `idle` / `fly` / `startle`
  animations), orbit/startle AI and 8-health attributes,
- **Eye of Echo** locator item and non-shattering projectile entity with
  End-only structure lookup, void shard focus cost, 2 s cooldown, one active
  eye per player, `sails:eye_of_echo_locatable` structure tag (currently
  `minecraft:end_city`; `sails:starfall_ruins` will be added with the
  structure slice) and 6% End City treasure loot addition,
- `SailsClient` registers client renderers during `BuiltInClientRegistries`
  bootstrap; a `DefaultAttributes.getSupplier` hook installs the Echo Wisp
  attribute supplier after vanilla attribute holders are bound,
- complete **Sails Patch Spec v3** engine in `SailsPatcher`: optional
  `--mappings` ProGuard mapping resolution, `class-add`, `hook-inject`,
  `call-redirect` (same-kind redirects and static forwarding) and RFC 6902
  `json-patch` with deterministic serialization,
- ASM 9.10.1 is vendored and shaded into the self-contained `SailsPatcher.jar`
  (no extra runtime dependencies for users),
- window title shows `Minecraft Sails Edition 26.4.1` and the main menu includes
  the original `Sails Edition!` splash line,
- upstream sync polling, bootstrap tooling and CI verification are retained;
  when Mojang metadata publishes `client_mappings`/`server_mappings`, the
  upstream helper pins, verifies in a temporary cache and passes them to the
  patcher,
- **dedicated server bundle patch**: `patches/server.patch` mirrors the
  server-applicable content/data/hook operations; the patcher extracts,
  patches and re-inserts the nested `server-26.4.1.jar` inside Mojang's server
  bundler and updates `META-INF/versions.list` SHA-256 metadata,
- remaining Drop 1 slice: starfall ruins structure/worldgen/assets (waiting for
  the in-game structure file).

Versioning keeps Mojang's manifest version verbatim as `mc_version` and uses
`<mc_version>-sails.<N>` for Sails releases; see
[docs/VERSIONING.md](docs/VERSIONING.md). Upstream polling and bootstrap
details are in [docs/UPSTREAM.md](docs/UPSTREAM.md). The creative-tab
de-modularization change keeps the same version; see
[docs/DEMODULARIZATION.md](docs/DEMODULARIZATION.md) for the research and
Phase 2 namespace-migration plan.

## Requirements

- Minecraft: Java Edition **26.4.1** installed through MDL
- MDL **v26.6.0-alpha.4** or newer
- Java 17+ on `PATH` to run the patcher (MDL's Java 25 runtime is sufficient)

## Use with MDL

```bash
git clone https://github.com/StarsailsClover/Minecraft-SailsEdition.git
cd Minecraft-SailsEdition

# Create an instance from the official 26.4.1 jar and apply this patchset
mdl create sails-26.4 --mc-version 26.4.1 --no-despotes --patchset .

# Inspect binding / package / patched jar integrity
mdl patchset status sails-26.4

# Launch (the window title shows "Minecraft Sails Edition 26.4.1")
mdl launch sails-26.4
```

`mdl launch` verifies the patched SHA-1 recorded in `patchset/state.json` and
re-applies the patchset automatically if the jar is missing or damaged.

## Upstream sync

`upstream.json` pins the current Mojang baseline and official jar descriptors.
The stdlib-only helper checks Mojang's manifest, validates version consistency
and bootstraps a new baseline (downloads are temporary and never committed):

```bash
python3 tools/sails_upstream.py status
python3 tools/sails_upstream.py check
python3 tools/sails_upstream.py bootstrap 26.4.2 --report .devlogs/upstream/26.4.2.md
```

The `Upstream sync` GitHub Actions workflow runs hourly (and on manual
dispatch). When Mojang publishes a new version it creates a
`baseline/<version>` branch, updates the patchset metadata/patch headers/docs,
applies the patchset to the official jars for a compatibility report, and opens
a pull request. If a patch fails, the PR stays draft until the conflict is
fixed. Only the patchset and patcher are distributed; official jars are never
uploaded. See [docs/UPSTREAM.md](docs/UPSTREAM.md) for details.

## Repository layout

| Path | Purpose |
| --- | --- |
| `patchset.json` | MDL patchset manifest (`mdl.patchset/v1`) |
| `upstream.json` | Pinned Mojang baseline manifest and official jar descriptors |
| `patches/client.patch` | Declarative client patch operations (spec v3) |
| `patches/server.patch` | Declarative server patch operations (spec v3) |
| `patcher/` | Offline patcher source, tests, build scripts and built `SailsPatcher.jar` |
| `tools/sails_upstream.py` | Mojang status/check/bootstrap helper |
| `tools/tests/` | Fixture-based unit tests for the upstream helper |
| `.github/workflows/` | CI verification and scheduled upstream sync |
| `docs/PATCH_SPEC.md` | Sails Patch Spec v2 reference (EN) |
| `docs/PATCH_SPEC_CN.md` | Sails 补丁规范 v2 参考（中文） |
| `docs/PATCH_SPEC_V3.md` | Sails Patch Spec v3 reference — mappings, class injection, bytecode hooks, JSON patch (EN) |
| `docs/PATCH_SPEC_V3_CN.md` | Sails 补丁规范 v3 参考（中文） |
| `docs/VERSIONING.md` | Two-layer versioning policy (EN) |
| `docs/VERSIONING_CN.md` | 版本号规范（中文） |
| `docs/UPSTREAM.md` | Upstream sync and baseline bootstrap (EN) |
| `docs/UPSTREAM_CN.md` | 上游同步与基线引导（中文） |
| `docs/DEMODULARIZATION.md` / `docs/DEMODULARIZATION_CN.md` | De-modularization research: creative tab merge shipped, namespace migration roadmap (EN / 中文) |
| `docs/ARCHITECTURE.md` | Patch flow, patcher design and legal boundary |
| `CHANGELOG.md` | Version history |
<!-- G itHub @ StarsailsC lover -->

## Patch operations

`patches/<side>.patch` is a tab-separated text spec using Sails Patch Spec v3:
required `spec-version`, `mc-version`, and `patchset-version` headers first,
then operations. Every v2 operation remains valid:

- `class-string-replace<TAB><class><TAB><from><TAB><to>` and
  `class-string-replace-regex<TAB><class><TAB><regex><TAB><replacement>` for
  constant-pool UTF-8 string edits,
- `resource-append-line`, `resource-prepend-line`,
  `resource-insert-line-after`, `resource-delete-line`, `resource-replace`, and
  `resource-ensure-line` for UTF-8 text resources,
- `resource-copy` to add or replace jar entries from the patchset directory,
- `entry-delete` and `entry-delete-prefix` to remove jar entries.

V3 adds class-layer and JSON operations, with official Mojang names resolved
through an optional local `--mappings` ProGuard file:

- `class-add` to remap and inject compiled classes from the patchset,
- `hook-inject` for entry, before-return, before/after-invoke and
  after-get/after-put hook calls with exact context descriptors,
- `call-redirect` for same-kind redirects and static forwarding,
- `json-patch` for deterministic RFC 6902 JSON edits.

The patcher executes structure → data/text → class layers, strips
`META-INF/*.SF|RSA|DSA|EC` files when it modifies a jar so the patched classes
load without the now-invalid Mojang signature, recomputes frames and verifies
transformed classes, fails closed on missing targets/conflicts/malformed
mappings, and writes output atomically and deterministically. Full v3 syntax and
guarantees are in [docs/PATCH_SPEC_V3.md](docs/PATCH_SPEC_V3.md); the v2 base
grammar reference remains in [docs/PATCH_SPEC.md](docs/PATCH_SPEC.md).

## Build the patcher

The prebuilt `patcher/SailsPatcher.jar` is committed for zero-setup use. Rebuild
it after editing the source:

```powershell
pwsh patcher/build.ps1
pwsh patcher/test.ps1
```

```bash
bash patcher/build.sh
bash patcher/test.sh
```

## Roadmap

1. **Step 1** — repository bootstrap, offline patcher, first visible patch
   verified end-to-end with MDL.
2. **Step 2** — Sails Patch Spec v2, versioning policy, patcher self-tests.
3. **Step 3** — automated Mojang sync: poll
   `version_manifest_v2.json`, bootstrap a new baseline, verify patches against
   official jars, and report conflicts in CI.
4. **Step 4 (this release)** — complete Sails Patch Spec v3 infrastructure:
   mapping resolution, class injection, bytecode hooks, call redirects, JSON
   patches, ASM-backed verification and deterministic output.
5. **Step 5** — real Sails Edition gameplay/experience changes on top of the
   synced baseline (starting with the Drop 1 Echoes design).

See [README_CN.md](README_CN.md) for the Chinese version.