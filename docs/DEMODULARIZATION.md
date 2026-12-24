# De-modularization: research and roadmap

> Status: **Phase 1 shipped** (2026-12-24, `26.4.1-sails.5` working snapshot, no version bump); **Phase 2 assessed, to be implemented as a separate version task**.
>
> The goal is not to pass Sails Edition off as official Mojang content, but to remove "mod-like" player-visible artifacts and shrink the patch surface kept only to work around vanilla namespace handling.

## 1. Where the "mod feel" comes from

Sails Edition is a patch-based fork, not a Forge/Fabric mod, yet four layers of mod-like signals remain:

| Layer | Current form | Impact |
| --- | --- | --- |
| Creative UI | A dedicated `sails:main` tab separates Sails items from vanilla items | **Most visible to players** |
| Registry IDs | Blocks, items, entities, effects and potions are registered under `sails:` (e.g. `/give @s sails:voidcrystal_block`) | Visible in commands, F3 and recipe book |
| Resource namespaces | `assets/sails/**`, `data/sails/**`: 171 resource files (124 assets + 47 data), 172 `resource-copy` entries (including the bundled `README.md`) | Paths do not exist in the vanilla resource/data pack layout |
| Namespace exposure hack | `SailsHooks.exposeSailsNamespaces` redirects one `VanillaPackResourcesBuilder.exposeNamespace` call on each of client and server so the built-in vanilla pack loads `sails` resources | 2 extra `call-redirect` patch entries that can break when Mojang changes pack building |

Internal Java package names such as `dev.sails.content` and class names such as `SailsContent` are engineering names; they do not appear in the creative inventory or in front of normal players. **Do not** move packages under `net.minecraft.*`: that blurs original authorship, risks collisions with Mojang classes and violates the legal boundary. De-modularization targets **registry IDs, resource paths and player-visible UI only**.

## 2. Phase 1: merge creative inventory into vanilla tabs (shipped)

### 2.1 Approach

- Removed the dedicated `sails:main` creative tab registration, `SailsCreativeTabGenerator` and the `itemGroup.sails.main` language keys.
- Added `dev.sails.content.SailsCreativeIntegration`, invoked from a `before-return` `hook-inject` on `CreativeModeTab.buildContents(CreativeModeTab.ItemDisplayParameters)`.
- Vanilla `buildContents` snapshots the mutable `ItemDisplayBuilder.tabContents` / `searchTabContents` into `displayItems` / `displayItemsSearchTab`. The hook only handles vanilla tabs whose `BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab)` is in the `minecraft:` namespace, appends to `getDisplayItems()` and `getSearchTabDisplayItems()` with deduplication, and **registers no new `CreativeModeTab`**.

Mapping (25 items total):

| Vanilla tab | Count | Sails items |
| --- | ---: | --- |
| `building_blocks` | 10 | Voidcrystal block, bricks, chiseled bricks, echo bricks and stairs/slabs/walls for both brick sets |
| `natural_blocks` | 2 | Voidcrystal ore, voidcrystal cluster |
| `functional_blocks` | 1 | Voidcrystal froglight |
| `tools_and_utilities` | 2 | Voidcrystal spyglass, Eye of Echo |
| `combat` | 1 | Voidcrystal spear |
| `food_and_drinks` | 4 | Roasted chorus fruit, chorus fruit stew, chorus mushroom stew, vial of Still Gaze |
| `ingredients` | 3 | Void shard, voidcrystal, refined voidcrystal |
| `spawn_eggs` | 2 | Echo Wisp spawn egg, Voidcrystal Frog spawn egg |

### 2.2 Compatibility and boundaries

- **No version bump**: remains `26.4.1-sails.5`; version headers in `patchset.json` and both patch files are untouched.
- **No ID / resource-path / save-format changes**: existing `sails:*` blocks, items and entities in saves keep working.
- `patches/client.patch` / `patches/server.patch` only replace the `SailsCreativeTabGenerator` `class-add` with `SailsCreativeIntegration` and add one `CreativeModeTab.buildContents` hook.
- `sails:` registries and `exposeSailsNamespaces` remain for now: Phase 1 is **presentation-layer de-modularization** only.

### 2.3 Live verification (Despotes HTTP, 26.4.1)

Verified on instance `sails-26.4` through Despotes (no computer use):

- The standalone Sails tab is gone from the creative inventory (the purple `voidcrystal_block` tab visible in the old screenshot no longer appears).
- Scrolling to the bottom of all 8 vanilla tabs shows the expected Sails items, matching the table above: building 10, natural 2, functional 1, tools 2, combat 1, food 4, ingredients 3, spawn eggs 2.
- Searching "虚晶" in the Search tab returns Sails items, proving the `getSearchTabDisplayItems()` injection works.
- The world still loads at the End platform `(147.5, 61, 0.5)` before and after restart; save and inventory are preserved.

Verification uncovered a missing GUI mouse-wheel action in Despotes native-26.4.1, so the Despotes ecosystem was maintained as well: a `scroll` action (`{"type":"scroll","x":..,"y":..,"dy":-1}`) was added to `Actions` / `IGamePlatform` / the native platform, rebuilt and confirmed live (Despotes commit `5271aa0`).

## 3. Phase 2: move content identity into the `minecraft:` namespace (pending)

### 3.1 Inventory at current scale (2026-12-24)

- Registry entries: 13 blocks, 25 items (13 BlockItems and 2 spawn eggs), 3 entity types, 2 mob effects, 2 potions (`blink` / `long_blink`), plus brewing/data-driven recipes and loot tables.
- Resources: 124 files in `assets/sails` (blockstates 13, items 25, lang 2, models 49, textures 35) and 47 files in `data/sails` (loot_table 14, recipe 29, tags 4); 172 `resource-copy` entries.
- Java side: `SailsContent.NAMESPACE = "sails"` is the single entry point for most `Identifier`s, but some hard-coded references exist in entity model/texture paths, structure tags, recipes, loot tables and model JSON (`sails:block/...`).
- Patches: 25 `class-add`, 7 client `hook-inject`, 6 server `hook-inject`, `call-redirect`s, `json-patch`es and 172 `resource-copy` entries.

The content set is still small, making this **the cheapest moment to migrate**; costs grow with every added item and with any world/structure content.

### 3.2 Intended result

- `/give`, `/setblock`, F3, recipe book, creative search and command completion show `minecraft:voidcrystal_block`, `minecraft:void_shard`, etc., indistinguishable from vanilla by namespace.
- Resources live under `assets/minecraft/**` and `data/minecraft/**`; no `sails` namespace in the vanilla resource/data pack layout.
- `SailsHooks.exposeSailsNamespaces` and the two `exposeNamespace` redirects can be removed (at least once custom tags move too).
- Internal Java package names, window title `Minecraft Sails Edition 26.4.1`, `Sails Edition!` splash and the unofficial disclaimer stay unchanged.

> Note: using the `minecraft:` namespace in the patched registries/resource pack does not claim official Mojang status and does not change the repository's legal boundary of not hosting official source or binaries.

### 3.3 Work items and risks

#### A. Registry IDs and Java code

- Split `SailsContent.NAMESPACE` into a content namespace (`minecraft`) and a custom-tag namespace (or use `minecraft` for both after migration); change all block/item/effect/potion/entity keys to the content namespace.
- Search the whole repo for hard-coded `sails:` / `"sails"`: `SailsClient`, `EchoWispRenderer`, `VoidcrystalFrogRenderer`, `EyeOfEchoItem` (structure tag), `SailsBlink` (blacklist tag), `SailsContent` (tool material tag), model/texture JSON references, recipe and loot table JSON.
- Decision: keep custom tag IDs under `sails:` (`voidcrystal_blocks`, `blink_blacklist`, `voidcrystal_tool_materials`, `eye_of_echo_locatable`) or move them too. Keeping them requires keeping the namespace exposure hook; moving everything is what actually removes `exposeSailsNamespaces` and its 2 `call-redirect`s.
- **Collision guard**: before `Registry.register`, check `BuiltInRegistries.*.containsKey(key)` and throw a clear error if Mojang already added that ID, instead of silently overriding it.

#### B. Resource paths and patches

- Move `resources/assets/sails/**` → `resources/assets/minecraft/**` and `resources/data/sails/**` → `resources/data/minecraft/**`; update `resource-copy` targets.
- **Existing-file collisions**:
  - `assets/minecraft/lang/en_us.json` and `zh_cn.json` always exist in the official jar, so they cannot be overwritten with `resource-copy`; use the existing `json-patch` support to add keys to the vanilla language files instead.
  - Custom block/item models, blockstates, textures, recipes and loot tables currently do not collide with Mojang paths, but the patcher should add an **upstream collision check** for `resource-copy`: fail if a target entry already exists in the input official jar (unless explicitly whitelisted), so a future Mojang addition can never be silently overwritten.
  - Vanilla tag files (`mineable/pickaxe`, `needs_iron_tool`, `brewing`, etc.) stay on `json-patch`, with deterministic output preserved.
- The 171 resource files and patch lines need scripted migration plus a full `git diff` review; rerun `patcher/test.ps1`, `tools/tests` and the official-jar compatibility check.

#### C. Saves and compatibility (biggest risk)

After switching registry IDs from `sails:` to `minecraft:`, old saves still contain old IDs in chunk palettes, inventories, item entities, mobs, effects, potion contents and recipe-book entries:

- Sails blocks in chunks become air/unknown blocks; Sails items in inventories/chests vanish;
- Existing Echo Wisps, Voidcrystal Frogs and in-flight Eyes of Echo disappear; `sails:blink` / `sails:still_gaze` effects and potions stop resolving;
- Old recipe-book entries are simply ignored (minor).

Options:

1. **Dev reset (recommended for the current snapshot)**: make Phase 2 a separate version (`sails.5 → sails.6`) with an explicit save-incompatibility note. In the current `sails-26.4` test world, only the End platform `(147.5, 61, 0.5)` and distributed items matter; the platform uses vanilla end stone / structure blocks and survives, and Sails items can be re-given. Starfall ruins have not been built yet, so a reset costs the least now.
2. **Migration tool / startup rewrite**: scan save NBT and remap `sails:` IDs to `minecraft:` (chunk palettes, inventories, entities, effect/potion components). Non-trivial and version-sensitive; if external saves must be preserved, prefer an offline migration script validated on a copy over piling this into runtime patches.
3. **Dual-ID transition**: keep old `sails:` registrations as aliases. Minecraft `Registry` keys are `ResourceKey`-based, so one object cannot cleanly carry two keys; duplicate block/item registrations plus sync logic would leave permanent doubled content. **Not recommended.**

#### D. Upstream sync and future collisions

- Once content uses `minecraft:`, Mojang could later add the same registry IDs, resource paths or language keys. Current upstream polling/CI only verifies whether patches apply, so add:
  - patcher `resource-copy` existence check for `assets/minecraft/**` / `data/minecraft/**` targets;
  - runtime `containsKey` guard in `SailsContent`;
  - upstream `bootstrap` / `check` preflight path-collision scan against the official jar, failing closed with a rename list;
- The `CreativeModeTab.buildContents` hook depends on the 26.4.1 method descriptor; if Mojang changes the signature, the CI compatibility report surfaces it and the hook is updated under v3 binding rules;
- Language `json-patch`es depend on vanilla `en_us.json` / `zh_cn.json` structure; patcher fail-closed behavior catches larger upstream format changes.

### 3.4 Suggested order

1. Open a separate branch for `26.4.1-sails.6` (or the next release); **do not** mix this with Phase 1 in `sails.5`.
2. Add the patcher upstream path-collision check and `SailsContent` duplicate-ID guard first (valuable independently).
3. Script-migrate resource directories, JSON references and Java hard-coded strings; drive `grep -R "sails:"` down to internal package names, comments and consciously kept custom tags.
4. Update `patchset.json` / both patch headers and regenerate patched outputs; run patcher self-tests, tools tests and official-jar compatibility checks.
5. Live verification: fresh test world plus migrated-save check; `/give` `/setblock` F3 show `minecraft:`; all 25 creative entries and search still work; recipes, loot, entities, potions and effects regress cleanly.
6. Update docs and call out the save-compatibility change in `CHANGELOG.md`.

### 3.5 Effort estimate

About 0.5–1 working day: resource moves and reference replacement are mechanical (script + diff review); most time goes to the save-compatibility decision, patcher collision guards and live regression. A runtime save-migration tool would add another 0.5–1 day plus a dedicated test matrix.

## 4. Conclusion

- **Phase 1 is done and low-risk**: a single `CreativeModeTab.buildContents` hook plus a mapping table removes the vanilla-vs-Sails creative tab split, with no version bump and no save impact.
- **Phase 2 is feasible and recommended as the next version's identity migration**: move registry IDs, resource paths and language entries into `minecraft:` so Sails content behaves like vanilla in commands, F3 and resource packs; remove the namespace exposure hack; add upstream path/ID collision guards.
- With only 25 items and 13 blocks, now is the best time for Phase 2; the current dev world's Sails items can be re-issued and starfall ruins have not been built yet, so the reset cost is minimal.