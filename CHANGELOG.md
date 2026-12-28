# Changelog

All notable changes to Minecraft Sails Edition are documented in this file.

<!-- GitHub@ Starsai lsClover -->

## [26.4.1-sails.5] - 2026-12-23

### Added

- **Drop 1 "Echoes of the Void" v0.5 Snapshot** (art v0.5 "晶铃水母" integration):
  - Resource migration to art v0.5 (palette B, 星尘夜紫): 13 block textures (six
    voidcrystal ore vein presets `voidcrystal_ore_p0..p5` 64×64 box-UV, true
    `voidcrystal_block`, `voidcrystal_bricks`, `chiseled_voidcrystal_bricks`,
    `echo_bricks`, `voidcrystal_froglight_side/_top`, `voidcrystal_cluster`),
    15 item textures (adds `voidcrystal`, `refined_voidcrystal`,
    `voidcrystal_spyglass` + model, `voidcrystal_spear` + in-hand,
    `voidcrystal_frog_spawn_egg`; v0.5 rework of `eye_of_echo`, `void_shard`,
    `voidcrystal_cluster`, `roasted_chorus_fruit`), entity textures
    `echo_wisp.png` (64×64) and `voidcrystal_frog.png` (48×48). 30 item
    definitions, 18 blockstates, 30 block models, 15 item models.
  - Blocks/items: ore renamed to `voidcrystal_ore_p0..p5` (six weighted vein
    presets), true storage block `voidcrystal_block`, `echo_bricks` plus brick
    stairs/slab/wall variants for both `voidcrystal_bricks` and `echo_bricks`,
    `voidcrystal_froglight` replaces `voidcrystal_lamp` (orientable, light 15);
    new items `voidcrystal`, `refined_voidcrystal`, `voidcrystal_spyglass`
    (2× zoom via `Player.isScoping` + camera FOV clamp patch),
    `voidcrystal_spear` (26.4.1 `Item.Properties.spear` kinetic weapon, tier
    between diamond and netherite: durability 1950, attack bonus 4.0,
    enchantment value 16, repair tag `sails:voidcrystal_tool_materials`).
  - 29 recipes (crafting / stonecutting / smelting, including refined
    voidcrystal smelting, spyglass, spear, voidcrystal bricks, echo bricks),
    18 block loot tables, updated `en_us` / `zh_cn` language entries and
    `sails:voidcrystal_tool_materials` item tag.
  - **Voidcrystal Frog** (`sails:voidcrystal_frog`): 10-health Frog subclass
    with `VoidcrystalFrogRenderer` (vanilla `FrogModel` + `voidcrystal_frog`
    texture), spawn egg; frogs accept endermites as food
    (`SailsHooks.canEat`, `FrogAttackablesSensor` / `ShootTongue` redirects),
    `doHurtTarget` + `tick` drop one `voidcrystal_froglight` 60 ticks after
    eating an endermite, with a 6000-tick cooldown persisted in NBT
    (`FroglightDropTick` / `NextFroglightTick`).
  - **Endermite spawning** (`SailsEndermiteSpawn`): ambient spawn near chorus
    trees (`ServerPlayer.tick` hook: every 100 ticks, 8% chance, radius 10,
    cap 3 within 24 blocks) and 25% chance on breaking `chorus_plant` /
    `chorus_flower` (`Block.playerDestroy` entry hook, cap 4 within 24 blocks).
  - **Echo Wisp v0.5 model**: original `EchoWispModel` 晶铃水母 (bell, skirt
    lobes, crystal core, tendrils; 14 boxes / 5 groups, 64×64 box-UV) wired
    through `EchoWispRenderer`; wisp no longer moves when `NoAI` is set.
  - `patches/client.patch` regenerated for the new resources, classes and four
    new gameplay hooks; `patches/server.patch` regenerated to match (client
    218 operations / 215 patched entries; server 78 operations / 76 patched
    entries).
  - Live verification on `sails-26.4` (26.4.1): creative tab entries, six ore
    presets, block showcase, froglight drop after frog eats endermite (plus
    cooldown check), endermite ambient spawn in the End near chorus trees and
    chorus-block break spawn, voidcrystal spyglass 2× zoom, echo wisp
    rendering; voidcrystal spear in-hand `attack_damage` 5.0 (test pig with
    100 max health reduced to 5.0 by a single hit). Starfall ruins structure
    and worldgen are still pending the in-game structure files.

### Added — 2026-12-25（回响传送门遗迹：随机末地浮岛与小生态）

- **Echo Portal Ruin floating-island ecosystem** (`sails:echo_portal_ruin`,
  still on `26.4.1-sails.5`): a custom `Structure` (not Jigsaw) generating a
  random End floating island with a small ecosystem. On 2026-12-25 the island
  generator was reworked to reuse vanilla End noise-generation semantics
  instead of a hand-built circular lens.
  - Biomes: `end_highlands` / `end_midlands` / `end_barrens` (removed
    `small_end_islands` so vanilla `end_island` feature discs cannot overlap
    the ruin). Structure set `sails:echo_portal_ruins` uses `random_spread`
    spacing 32 / separation 12 / salt 20832401 / triangular.
  - Placement: chunk-centre anchor, `couldValidBiomeExistInTerrainColumn`, then
    vanilla `getBaseColumn(...).findTopSolidBlockY()` sampled on a radius-21
    grid at step 7 (25 samples) must all be void — the island only generates in
    true gaps between natural outer islands. `topY = 58 + random(0..9)`, level
    with natural outer islands rather than floating 30+ blocks above them. The
    centre radius 4.5 (`RUIN_CLEAR_RADIUS`) stays reserved as empty ground for
    the future ruin body.
  - Island body: vanilla `EndIslandFunction` height field (`LegacyRandomSource`
    seed, 8-block lattice bilinear sampling) + `BlendedNoise(0.25, 0.25, 80,
    160, 4)` 3D noise + vanilla `slideEnd` vertical envelope (`MASK_BIAS=0.30`,
    `BASE_NOISE_WEIGHT=0.60`, `VERTICAL_SCALE=2.5`, `BASE_NOISE_SPREAD=4`,
    `MASK_RADIUS=22`); 8-neighbour BFS keeps the main connected body with a
    ≥280-column area target (up to 6 adaptive fits). Piece bbox: horizontal
    radius 24, vertical `topY-26..topY+20`; NBT stores
    `LayoutSeed/CenterX/TopY/CenterZ`.
  - Pools: `clamp(round(area / 50), 1, 5)` pools, each 4–7 blocks and one block
    deep (end stone directly below the water), grown by randomized 4-neighbour
    expansion with only a slight adjacency preference (`neighbours*0.55 +
    random*1.55`) for irregular puddles rather than forced rectangles; one
    `voidcrystal_frog` spawns on a dry, unoccupied shore cell per pool. Pools
    are now forced fully inside the island: every water cell needs all 8
    horizontal neighbours at water level to be either same-pool water or solid
    island surface at/above water level, plus every column within Chebyshev
    distance 2 must exist in the island body; fewer pools are acceptable on
    small islands rather than placing water near the rim where block
    disturbance would let it flow off.
  - Chorus trees: `clamp(round(area / 50), 1, 5)` complete trees produced by
    calling vanilla `ChorusPlantFeature.place` through a capture proxy, then
    validated by `treeFits` and written back to the real chunk (no hand-written
    chorus growth).
  - Echo wisps: `clamp(round(area / 30), 2, 10)` wisps around 1–2 random
    cluster anchors 3.2–5.6 blocks from the centre, each offset by
    `random^1.5 * 3.0`; positions closer than 2.8 blocks to the centre or off
    the island are rejected. No uniform polar-angle ring.
  - Entity reload replenishment: new `ServerLevel.startTickingChunk(LevelChunk)`
    entry hook → `EchoPortalRuinPiece.onChunkStartTicking` (in both
    `patches/client.patch` and `patches/server.patch`). End-only; probes
    `(cx, 64, cz)` through `StructureManager.getStructureWithPieceAt` for the
    ruin piece; defers one server tick via `level.getServer().execute` (so
    persisted entities are visible and are not duplicated), then counts alive
    `VoidcrystalFrog` / `EchoWisp` in that chunk and fills deficits at layout
    slots belonging to that chunk. Only entities are replenished; pools/trees
    are never re-laid; unloaded chunks run no scan or spawn.
  - New resources: `data/sails/worldgen/structure/echo_portal_ruin.json`,
    `data/sails/worldgen/structure_set/echo_portal_ruins.json`,
    `data/sails/tags/worldgen/biome/has_structure/echo_portal_ruin.json`;
    `SailsContent` registers the structure and piece types.
  - Live verification on `sails-26.4` (Despotes, New World centre
    `(197336, 198328)`): island generated in a natural gap with `TopY=60` and
    surface y44–63 (same altitude band as natural outer islands); 5 pools of
    6/5/5/5/5 blocks (26 water blocks, all one deep, water y60/61); 5 chorus
    tree clusters with 12 flowers; killing 5 frogs + 10 wisps, leaving until
    the chunk unloaded and returning restored 5 frogs + 10 wisps, and a second
    unload/reload did not stack extra entities.

### Added — 2026-12-25（回响传送门遗迹本体）

- **Echo Portal Ruin body** (still on `26.4.1-sails.5`, no version bump):
  the floating-island structure now builds its central ruin on the 9×9
  cut-corner platform at the island core, with the island clearance raised
  from `RUIN_CLEAR_RADIUS = 4.5` to `6.0` so pools (min radius 7.0), chorus
  trees (base 7.2, `treeFits` clearance 7.0) and echo wisp clusters (anchors
  7.2–8.6, min radius 6.6) stay outside the ruin.
  - **Broken portal frame**: three deterministic 7×10 local matrices
    (`残拱` / `缺角方门` / `高瘦破门`) rotated to one of four directions.
    Frame palette uses `sails:echo_bricks`, `sails:voidcrystal_bricks`,
    `sails:voidcrystal_block` and `minecraft:obsidian`, with
    `sails:chiseled_voidcrystal_bricks` and `echo_brick_slab` /
    `voidcrystal_brick_slab` broken edges. No portal block is placed.
  - **Platform**: 77 top cells of `end_stone_bricks` (44), purpur border and
    inlay (`purpur_block` 12, `purpur_pillar` 5, `purpur_slab` 1,
    `purpur_stairs` 1), a 3-wide `end_stone_brick_stairs` front entry,
    chipped border slabs, and `chiseled_voidcrystal_bricks` /
    `voidcrystal_bricks` / `voidcrystal_block` inlays. Platform top sits at
    `floorY` (highest local island surface under the platform; lower columns
    are foundation-filled with end stone bricks), walkable `baseY = floorY + 1`.
  - **Platform fittings**: back `end_stone_brick_wall` / `echo_brick_wall` /
    `voidcrystal_brick_wall` low wall with a central gap, three connected
    `iron_bars` along one edge, low wall posts behind the frame pillars, and
    scattered `echo_brick_slab` / `voidcrystal_brick_slab` /
    `echo_brick_stairs` / `voidcrystal_brick_stairs` rubble. Block states
    for stairs/walls/bars are constructed with rotation-aware properties
    before placement.
  - **Guaranteed chest**: one `minecraft:chest` at local `(2, baseY, 2)`,
    facing north before rotation; `postProcess` retrieves the worldgen chest
    block entity and writes `LootTable = sails:chests/echo_portal_ruin` plus
    a deterministic seed. New loot table
    `resources/data/sails/loot_table/chests/echo_portal_ruin.json`
    (2–3 rolls from void shard / voidcrystal / obsidian / chorus fruit /
    ender pearl / roasted chorus fruit; rare pool: refined voidcrystal,
    vial of still gaze, eye of echo, or empty).
  - **Ground apron**: outer ring outside the 9×9 footprint within radius
    6.8; 50% ore-ground variant (4–6 `voidcrystal_ore[preset=p0..p4]` capped
    by a same-preset `voidcrystal_cluster`) or end-stone variant (1–2 such
    outcrops), plus 3–6 scattered brick/purpur/echo/voidcrystal slabs;
    water cells, island gaps and chorus-tree columns are skipped.
  - **Patch set**: `patches/client.patch` / `patches/server.patch` add the
    chest loot table `resource-copy` (client 176 resource-copy ops; 38
    class-add entries unchanged); no new Java classes.
  - **Live verification (Despotes, New World site centre `(498776, 499272)`,
    `floorY=65`, `baseY=66`)**: parsed the flushed region chunk — 77/77
    platform cells present, `残拱` variant rotated 180° (`obsidian` 5,
    `echo_bricks` 10, `voidcrystal_bricks` 9, `voidcrystal_block` 2,
    `chiseled_voidcrystal_bricks` 4), exactly one chest block entity at
    `(498774, 66, 499270)` with `LootTable = sails:chests/echo_portal_ruin`,
    4 ore + 4 same-preset clusters (0 mismatches), water stays ≥7.0 from the
    centre, and 5 frogs + 10 echo wisps persisted. `/loot give @s loot
    sails:chests/echo_portal_ruin` gave 3 items in-game, confirming the loot
    table loads. A second natural site verified the `缺角方门` variant, the
    end-stone `oreGround=false` apron (1 ore+cluster) and one chest.

### Fixed — 2026-12-25（浮岛生态实体重载重复累积）

- **Echo Portal Ruin ecology no longer duplicates on chunk reload.** In
  26.4.1, End entities live in the separate `entities/` region storage and are
  deserialized asynchronously after a chunk starts ticking, so the old
  `startTickingChunk` + one-tick-delay + per-chunk count could see zero alive
  entities before loading finished and spawn a full extra layout; counting a
  single chunk also drifted whenever frogs/wisps wandered into neighbours. The
  New World test island accumulated 12 frogs + 30 wisps (three complete copies;
  the 30 wisps shared 10 `HomePos` slots, three per slot) instead of the layout
  target of 4 + 10.
  - `EchoPortalRuinPiece` now queues pending ruins from
    `ServerLevel.startTickingChunk` (deduped by island seed/centre/top) and a
    new `ServerLevel.tick(BooleanSupplier)` before-return hook →
    `EchoPortalRuinPiece.onLevelTick` polls each server tick.
  - A pending ruin waits until every chunk in its bounding box is loaded and
    `level.areEntitiesLoaded(chunkPos.pack())` is true for each (polling up to
    200 ticks), then scans the whole island AABB, claims current frogs/wisps by
    nearest layout slot, and spawns only unclaimed missing slots. Only entities
    are replenished; pools and trees are untouched and unloaded islands do no
    work. Added `EchoPortalRuinPiece$PendingEcology` to both patch class-add
    lists (38 classes total) and the `ServerLevel.tick` hook to both patches.
  - Live verification on `sails-26.4` (New World island `(299768, 301272)`):
    killed all frogs/wisps, unloaded and returned → 4 frogs + 10 wisps; two
    further unload/reload cycles stayed at 4 + 10; killing one frog left 3 + 10
    and the next reload replenished exactly 1 frog (4 + 10); persisted entity
    NBT in `entities/r.585.588.mca` confirmed 4 frogs + 10 wisps.
  - Restored the main `World` save afterwards and kept the game running.

### Fixed — 2026-12-25（回响灵不再因坠地伤害死亡）

- `EchoWisp` now overrides `causeFallDamage(...)` to return `false` and calls
  `resetFallDistance()` at the end of `aiStep()`. Even with `setNoGravity(true)`,
  downward drift still accumulated `fallDistance`; touching a block (including
  after a startle teleport to ground) could deal the whole accumulated fall
  damage at once and kill an 8-health wisp outright. This was a bug, not an
  intentional self-death mechanic.

### Changed — 2026-12-28（外岛虚晶矿：嵌入末地石表层 + 内部埋藏矿脉 + 降低概率）

- **Outer-End voidcrystal generation reworked — still on `26.4.1-sails.5` (no version bump)**:
  - **Ore embedded in end stone**: `VoidcrystalOutcropFeature` now replaces
    the surface `end_stone` block itself (`origin.below()`) with
    `sails:voidcrystal_ore[preset=p0..p4]` and places the same-preset
    `sails:voidcrystal_cluster` in the air cell above (`origin`), so the ore
    block is flush with the island surface instead of protruding one block
    above it.
  - **Buried end-stone veins**: every trigger also calls
    `placeBuriedVein(...)`, growing a connected 1–4 block vein of the same
    preset inside end stone below the surface (`origin.y - 2` down to
    `origin.y - 8`). Only end stone with a non-air, non-replaceable block
    above (truly buried, never exposed on slopes/air) is replaced; buried
    blocks carry no cluster, and a short random search (`±3` horizontally,
    depth 2–4) falls back when the column directly below the surface ore is
    too thin.
  - **Lower surface density**: `sails:voidcrystal_outcrops` `rarity_filter`
    `chance` raised from `16` to `32` (halving trigger frequency); each
    trigger still grows 1–3 embedded surface ore+cluster spots in nearby
    columns, skipping chorus plants, water and non-end-stone cover.
  - **Verification status**: `content/build.sh` compiles 39 classes with
    JDK 25; live MDL/Despotes verification was not run in this cloud-host
    session (Windows Minecraft instance offline) and is left for the next
    Windows session.
  - Synchronized `docs/drops/drop-1-echoes/DESIGN_CN.md`, `README_CN.md`
    and `README.md`.

### Changed — 2026-12-26（回响传送门遗迹：门框真正残破、岛面矿簇与外岛虚晶露头）

- **Echo Portal Ruin frame made genuinely broken, island ore clusters made
  visible, and outer-End voidcrystal outcrops added — still on
  `26.4.1-sails.5` (no version bump)**:
  - **Broken 4×5 frame matrices**: `.` in `RUIN_FRAME_VARIANTS` now means
    either the door opening or a missing frame block. The three variants are
    V0 「断角残门」 `OEB. / V... / O..E / B..B / OEVO` (12 blocks; missing
    upper-right corner and upper right-column joint), V1 「咬口残门」
    `BVEO / V... / E... / B..O / OBEV` (12 blocks; two-block bite in the upper
    right column), and V2 「断肩残门」 `EOBV / ...E / O..E / B..O / BVOE`
    (13 blocks; one missing cell in the upper left column with the top-left
    cornerstone still hanging from the top beam). Variant 0's crown drops the
    right-hand stairs so nothing floats where the corner is missing.
  - **Island voidcrystal ore placement** (`appendRuinGround` +
    `tryAppendOreSpot`): targets are now 5–7 ore spots for `oreGround=true`
    and 3–4 for `oreGround=false`. Placement first guarantees one ore in the
    front sector (local `+z`, `ldz>=3 && |ldx|<=3`) and one on each side
    flank (`ldx<=-4` / `ldx>=4` with `ldz<=3`), then fills the remaining ring
    slots. Every spot places `sails:voidcrystal_ore[preset=p0..p4]` one block
    above the island surface (`surfaceY`) with the same-preset
    `sails:voidcrystal_cluster` directly above it, so the ore block (X veins)
    protrudes visibly.
  - **Outer-End natural voidcrystal outcrops**: new
    `VoidcrystalOutcropFeature` (`sails:voidcrystal_outcrop`,
    `MapCodec.unit`) registered as a `Feature` type in
    `SailsContent.bootstrap`. New placed feature
    `sails:voidcrystal_outcrops` (`rarity_filter chance=16`, `in_square`,
    `heightmap MOTION_BLOCKING`, `biome`) injected via four biome json-patches
    into `end_highlands`, `end_midlands`, `end_barrens` and
    `small_end_islands` (`small_end_islands` keeps its vanilla
    `end_island_decorated` feature at index 0); main island `the_end` is
    excluded. On an open End-stone top (two air/replaceable cells above
    `end_stone`) the feature places a raised `voidcrystal_ore` in the air cell
    and a same-preset `voidcrystal_cluster` above it — **not** replacing the
    surface end stone, so the ore block is visibly protruding — and grows a
    1–3 block vein in nearby columns while skipping chorus plants, water and
    non-end-stone cover.
  - **Patches/resources**: `patches/client.patch` and `patches/server.patch`
    add `VoidcrystalOutcropFeature.class`, the four biome json-patches and the
    two `worldgen` resources (`feature/voidcrystal_outcrop.json`,
    `placed_feature/voidcrystal_outcrops.json`); 39 content classes, 177
    resource files (+ `README.md`).
  - **Live verification (MDL/Despotes, New World)**:
    - New ruin site `(1200888, 1197208)` (floor `y=68`, base `y=69`, rotation
      270°, front `+x`) in `r.2345.2338.mca`: V2 frame plane `x=1200888`,
      `z=1197207..1197210`, `y=69..73` has 13 solid cells (echo bricks 4,
      obsidian 4, voidcrystal bricks 3, voidcrystal blocks 2) and the missing
      cell at `(1200888,72,1197210)` with the echo-brick corner still hanging
      at `(1200888,73,1197210)`; five raised ore+cluster pairs around the
      island at `(1200884,68,1197213)`, `(1200887,67,1197213)`,
      `(1200889,67,1197202)`, `(1200893,68,1197212)`,
      `(1200894,68,1197207)` (front ore 6 blocks east of the door).
    - First outer-End trial in `r.2345.2338.mca` (21×21 chunks) confirmed 39
      natural ore+cluster pairs but exposed that a flush ore replacing surface
      end stone looks like a cluster on bare end stone; after switching to the
      raised outcrop, fresh region `r.4882.4882.mca` around
      `(2500000, 2500000)` (17×17 chunks scanned) has 14 ores + 14 clusters,
      all clusters one block above their ore (sample vein
      `(2499623,59,2499608)`, `(2499623,59,2499609)`,
      `(2499625,60,2499609)`). `/place feature sails:voidcrystal_outcrop`
      also exercised the same placement path.
    - Screenshots: `.devlogs/v05-probe/broken-front-clean.png`,
      `broken-ore-front-clean.png`, `broken-island-clean.png`,
      `outer-outcrop-natural-clean.png`; main save `World` restored and left
      running.
  - Updated `docs/drops/drop-1-echoes/DESIGN_CN.md` (§4.4, §6, §8),
    `README_CN.md` and `README.md`.

### Changed — 2026-12-26（回响传送门遗迹：4×5 门框、虚晶蛙明灯冠饰与末地烛）

- **Echo Portal Ruin frame refined to 4×5, still on `26.4.1-sails.5`**:
  - The old 7×10 broken portal matrices were replaced by a 4-wide × 5-high
    rectangular frame outline (shared corners; local `x=-2..1`, `y=0..4`,
    `z=0`, 14 frame cells around an interior 2×3 opening). Three deterministic
    4×5 masonry variants mix `sails:echo_bricks`, `sails:voidcrystal_block`,
    `sails:voidcrystal_bricks` and `minecraft:obsidian`, rotated to one of four
    directions. No portal block is placed.
  - **Top crown** (`appendRuinCrown`): directly above the top frame row
    (`baseY+5`), two adjacent `sails:voidcrystal_froglight` blocks sit at
    `x=-1,0` in place of vanilla ruined-portal gold blocks; each variant adds
    stairs or slabs at `x=-2` / `x=1` (stairs face the frame centre: EAST on
    the left, WEST on the right) and one cap slab on top of a lamp (`y+1`).
  - **End rods** (`appendEndRods`, `END_RODS_PER_ISLAND = 2`): every island now
    places exactly two vertical `minecraft:end_rod` blocks on the island
    surface (`surfaceY+1`). Rods prefer a ring 7.0–16.0 blocks from the island
    centre with ≥6-block separation across up to three relaxing passes
    (minimum radius 6.2, separation 4/2 blocks), skipping the platform, pools,
    chorus-tree columns (`wy..wy+2`), ore/slab ground cells and columns with
    thickness <2, with an exhaustive island-column fallback so two rods are
    always placed.
  - **Live verification (Despotes, New World site centre `(560280, 561304)`,
    `floorY=64`, `baseY=65`, rotation 180°)**: parsed flushed chunk
    `r.1094.1096.mca` — frame plane `z=561304`, `x=560279..560282`,
    `y=65..69`: 14 frame cells + 6 air cells, materials `obsidian` 4,
    `echo_bricks` 4, `voidcrystal_bricks` 3, `voidcrystal_block` 3; crown at
    `y=70` has `voidcrystal_froglight` at `(560280,70,561304)` and
    `(560281,70,561304)`, `echo_brick_stairs` and a cap `echo_brick_slab` at
    `(560281,71,561304)`; exactly two `end_rod` blocks at
    `(560269,62,561310)` and `(560288,64,561303)`, each on `end_stone` with
    air above; one chest at `(560278,65,561302)` with
    `LootTable = sails:chests/echo_portal_ruin`; the island's 5-block pool
    pairs with 1 `voidcrystal_frog` and 9 `echo_wisp`. In-game MDL screenshots
    confirm the smaller frame, glowing crown and both end rods.
  - Updated `docs/drops/drop-1-echoes/DESIGN_CN.md` (§4.4), `README_CN.md`
    and `README.md`; no new Java classes or patch operations required beyond
    the regenerated `EchoPortalRuinPiece` classes.

### Added — 2026-12-24 (v0.5g-split + Echo Wisp animation v0.6)

- **Split voidcrystal ore / cluster (art v0.5g-split)**:
  - `sails:voidcrystal_ore[preset=p0..p5]` is now one full-cube block with six
    weighted top-vein presets and a shared side texture (replaces the six
    `voidcrystal_ore_p0..p5` blocks/items/models); `VoidcrystalPreset` defines
    weights p0 30 / p1 25 / p2 25 / p3 12 / p4 15 / p5 18.
  - `sails:voidcrystal_cluster[preset=p0..p4]` is a standalone block + item whose
    models contain only the crystal plates (`full` / `half` / `mini`); it can only
    survive on top of an ore with the same preset, inherits the ore preset when
    placed from the item, is rejected on p5 ore and non-ore ground (item not
    consumed), and disappears when its supporting ore changes or breaks.
  - Independent cluster models exported from the combined preview were shifted
    down into block space (`y -= 9` for p0–p3, `y -= 11` for p4) in `resources/`;
    `SailsClusterBlock` hit shapes match the 7/16-high plates for p0–p3 and the
    5/16-high p4 mini plate.
  - Loot: ore drops `sails:voidcrystal` (fortune + explosion decay) and silk touch
    copies its `preset` via `copy_state`; cluster drops itself. 13 block loot
    tables, 13 blockstates, 34 block models, 16 block textures; pickaxe/iron-tool
    tag patches and `zh_cn` / `en_us` entries updated.
- **Echo Wisp animation v0.6**:
  - `EchoWispModel` adds a `body` root bone above bell / skirt / core / chime /
    tendrils; `EchoWispAnimations` samples the art v0.6 keyframes (`idle` 48 t
    loop, `fly` 24 t loop, `startle` 14 t one-shot) and `EchoWispRenderState`
    carries the current clip + ticks to the renderer.
  - `EchoWisp` state machine: `NoAI` stays in `idle`; moving plays `fly`; a player
    within 4 blocks or `hurtServer` triggers `startle`. During startle velocity is
    frozen, the body squashes then stretches, and on tick 4 (~0.2 s) it attempts a
    teleport 8–16 blocks to a safe landing spot (up to 8 attempts; failure retries
    10 ticks later; 30-tick teleport cooldown, 40-tick panic flight).
  - `patches/client.patch` / `patches/server.patch` regenerated for the new classes
    and resources (patched jar SHA-1 `5c20dcd966a84384201462b850e3b689d8cb5b8a`).
  - Live verification on `sails-26.4` (26.4.1) via Despotes native-26.4.1 HTTP:
    six-preset ore + cluster showcase aligned on ore tops, ore/cluster break
    drops, cluster placement preset inheritance, p5/ground placement rejection,
    random ore preset placement, `/loot` normal ore mining dropping `voidcrystal`;
    `/tick freeze` + `/tick step 1` captured Echo Wisp idle → startle squash →
    launch stretch frames and teleport at step 6 (3,7 → -1.22,6.31). Silk touch
    copy_state was validated offline only, not with an enchanted tool in-game.

### Changed — 2026-12-24 (creative tab de-modularization, Phase 1)

- **No version bump** (still `26.4.1-sails.5`): merged Sails Edition blocks and
  items into the vanilla creative tabs instead of exposing a separate
  `sails:main` tab.
  - Removed `sails:main` registration, deleted
    `net/minecraft/world/item/SailsCreativeTabGenerator`, and removed the
    `itemGroup.sails.main` language entry from `en_us` / `zh_cn`.
  - Added `dev.sails.content.SailsCreativeIntegration.onBuildContents`, injected
    at `CreativeModeTab.buildContents(ItemDisplayParameters)` `before-return`.
    It appends items to the mutable `getDisplayItems()` and
    `getSearchTabDisplayItems()` collections of vanilla (`minecraft:`) tabs only:
    `building_blocks` 10, `natural_blocks` 2, `functional_blocks` 1,
    `tools_and_utilities` 2, `combat` 1, `food_and_drinks` 4, `ingredients` 3,
    `spawn_eggs` 2 — 25 items in total.
  - Patched client/server rebuilt: `patches/client.patch` / `patches/server.patch`
    replace the old tab generator class with `SailsCreativeIntegration` and add
    the `CreativeModeTab.buildContents` hook. Patched client jar SHA-1
    `e83f08b435d621ec3eea68d0c884350966b48acd`.
  - Live verification on `sails-26.4` via Despotes HTTP: standalone Sails tab
    gone, all eight vanilla tabs show the expected Sails entries at the bottom,
    Search returns Sails items for "虚晶", and the End platform world/inventory
    survives a restart.
- Added de-modularization research and Phase 2 roadmap in
  `docs/DEMODULARIZATION.md` / `docs/DEMODULARIZATION_CN.md`: migration of
  registry IDs and resources into the `minecraft:` namespace, collision guards,
  and save-compatibility options.
- Maintained the Despotes ecosystem: added a native-26.4.1 GUI `scroll` action
  (`{"type":"scroll","x":..,"y":..,"dy":..}`) used to verify tab contents
  (Despotes commit `5271aa0`).

### Added (v0.4 foundation)

- **Drop 1 "Echoes of the Void" art drop v0.4** (palette B "星尘夜紫" / Stardust Night Purple):
  - 14 original textures: 5 block (`voidcrystal_block`, `voidcrystal_bricks`,
    `chiseled_voidcrystal_bricks`, `voidcrystal_lamp`, `voidcrystal_cluster`),
    6 item (`void_shard`, `eye_of_echo`, `roasted_chorus_fruit`,
    `chorus_fruit_stew`, `chorus_mushroom_stew`, `vial_of_still_gaze`),
    2 mob effect icons (`blink`, `still_gaze`) and the echo wisp entity texture
    (`echo_wisp.png`, recolored from vanilla `allay.png` with identical UV and
    alpha mask; Blockbench 5.2.4 preview verified on the de-compiled `AllayModel` rig).
  - 43 resource JSON files: 14 item definitions, 8 blockstates,
    14 block models and 7 item models.
  - Resources live under `resources/assets/sails/` and are injected into the
    client jar through `resource-copy` entries in `patches/client.patch`.
  - Art specification, palette and End palette research under
    `docs/drops/drop-1-echoes/art/`.
- **Drop 1 first-wave content module** (`content/`):
  - JDK 25 content source and build scripts compiled against 26.4.1; compiled
    classes committed under `content/classes/` for `class-add` injection.
  - Registers 8 `voidcrystal_*` blocks, their `BlockItem`s, 6 standalone items,
    `sails:blink` / `sails:still_gaze` effects, the `sails:blink` potion and a
    `sails:main` creative tab before built-in registries freeze.
  - Data pack resources: block loot tables, crafting/stonecutting/smelting
    recipes, `sails:voidcrystal_blocks` and `sails:blink_blacklist` tags,
    `en_us` / `zh_cn` language files, and `json-patch` additions to
    `minecraft:mineable/pickaxe` and `minecraft:needs_iron_tool`.
  - Still Gaze gameplay hook: `call-redirect` static forwarding from
    `Enderman.isBeingStaredBy` (`LivingEntity.isLookingAtMe`) to
    `dev.sails.content.SailsHooks.isLookingAtMe`, returning `false` for
    players with `sails:still_gaze` and delegating otherwise.
  - Blink gameplay hook: `ServerPlayer.tick()` entry hook invokes
    `dev.sails.content.SailsBlink.tick`, implementing the 4-block sneak+jump
    dash with blacklist path checks, loaded-chunk/landing validation, 10-tick
    cooldown, particle/sound feedback and fall-distance reset.
  - Food and potion support: roasted chorus fruit (random teleport), chorus
    fruit stew (Blink 0:45), chorus mushroom stew (Still Gaze 0:30), vial of
    Still Gaze (1:00, glass-bottle conversion), `sails:blink` (3:00) /
    `sails:long_blink` (8:00) potions and six data-driven 26.4.1 brewing
    recipes.
  - **Echo Wisp** (`sails:echo_wisp`): passive 8-health flying mob registered
    in `BuiltInRegistries.ENTITY_TYPE`, with spawn egg, `sails:echo_wisp`
    entity loot table (1–2 void shards + looting bonus), Allay-model renderer
    registered through `BuiltInClientRegistries.ENTITY_RENDERER`, full-bright
    lighting, home/cluster orbit AI, startled 8–16 block teleport with 8
    attempts and 1.5 s cooldown, and 2 s panic flight.
  - **Eye of Echo** (`sails:eye_of_echo` entity + `EyeOfEchoItem`): End-only
    locator that consumes one `sails:void_shard` (not in creative), locates
    structures in `sails:eye_of_echo_locatable` (`minecraft:end_city` for now;
    add `sails:starfall_ruins` once that structure/worldgen slice lands),
    enforces a 2 s cooldown and one active eye per player, and drops itself as
    a non-shattering item after flight.
  - **Voidcrystal lamp** `animateTick` end-rod shimmer particles.
  - `json-patch` adds a 6% `sails:vial_of_still_gaze` pool to the vanilla
    End City treasure loot table.
  - **Built-in runtime integration fixes**: `SailsHooks.exposeSailsNamespaces`
    (redirected from `ClientPackSource` and `ServerPacksSource`
    `VanillaPackResourcesBuilder.exposeNamespace`) exposes the `sails`
    namespace in the built-in vanilla pack so block/item models and data
    resources inside the patched jar are no longer filtered out;
    `SailsHooks.hasSupplierSails` (redirected from the `DefaultAttributes`
    `validate()` lambda) accepts the lazily installed Echo Wisp attribute
    supplier; the structure locator tag keeps only `minecraft:end_city`
    until the `sails:starfall_ruins` structure slice is added.
  - **Dedicated server bundle support**: `SailsPatcher` now detects Mojang's
    server bundler, patches the nested `META-INF/versions/<mc>/server-<mc>.jar`
    through `patches/server.patch`, replaces it in the outer jar and rewrites
    the SHA-256 in `META-INF/versions.list`. The 26.4.1 server patch applies
    51 operations (content classes, bootstrap/Blink/attribute/namespace hooks,
    Still Gaze redirect, data resources and JSON patches; 42 added entries).

## [26.4.1-sails.4] - 2026-12-21

### Added

- **Sails Patch Spec v3** (`spec-version 3`) implemented in `SailsPatcher`
  while keeping `spec-version 2` accepted:
  - optional `--mappings <file>` ProGuard mapping resolution for official class,
    field and method names (mapped symbols must exist; no silent fallback);
  - `class-add` with remapping of symbolic references and descriptors;
  - `hook-inject` at `entry`, `before-return`, before/after invoke and
    after-get/after-put points, including constructor returns and category-2
    values;
  - `call-redirect` supporting same-kind redirects and static forwarding
    (`invokevirtual`/`invokeinterface` → `invokestatic` with receiver
    prepended);
  - RFC 6902 `json-patch` (`add`, `remove`, `replace`, `test`) with
    deterministic two-space UTF-8 serialization, preserved key order and
    fail-closed validation;
  - layered execution (structure → data/text → class), conflict checks,
    stack-map recomputation, structural verification, frozen added classes and
    byte-identical deterministic output.
- Vendored ASM 9.10.1 dependencies (BSD-3-Clause, license included in
  `patcher/libs/ASM-LICENSE.txt` and shaded into `SailsPatcher.jar`).
- `SailsPatcherV3SelfTest` covering mappings, class injection, every hook point,
  call redirects, JSON patches, failure modes and deterministic output.
- Upstream tooling support for spec v3 and optional Mojang mapping descriptors:
  `upstream.json` records `mappings` when metadata publishes
  `client_mappings`/`server_mappings`, downloads and verifies them in temporary
  cache, and passes `--mappings` to the patcher.

### Changed

- Bumped patchset version from `26.4.1-sails.3` to `26.4.1-sails.4`; both
  built-in patch files now declare `spec-version 3` (title and splash behavior
  remain unchanged; the server patch stays empty).
- Updated README, architecture, versioning, upstream and patch Spec v3 docs to
  reflect the implemented v3 pipeline.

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