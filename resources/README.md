# Drop 1 art resources (`resources/`)

Original Sails Edition art resources for **Drop 1 "Echoes of the Void"**, art drop **v0.5**
(palette B — 星尘夜紫 / Stardust Night Purple). Nothing here comes from Mojang; the echo wisp
model/texture and the voidcrystal frog texture are Sails originals built on the vanilla box-UV
conventions (the frog reuses the vanilla `frog_temperate` box layout and `FrogModel` geometry).

`assets/sails/` is copied verbatim into the client jar by the `resource-copy` entries at the end of
`patches/client.patch`, so the on-disk path and the jar path are identical.

| Path | Content |
| --- | --- |
| `assets/sails/textures/block/` | 13 textures: `voidcrystal_ore_p0..p5` (six vein presets, 64×64 box-UV atlases), `voidcrystal_block`, `voidcrystal_bricks`, `chiseled_voidcrystal_bricks`, `echo_bricks`, `voidcrystal_froglight_side` / `_top`, `voidcrystal_cluster` |
| `assets/sails/textures/item/` | 15 textures: `void_shard`, `voidcrystal`, `refined_voidcrystal`, `eye_of_echo`, `echo_wisp_spawn_egg`, `voidcrystal_frog_spawn_egg`, `roasted_chorus_fruit`, `chorus_fruit_stew`, `chorus_mushroom_stew`, `vial_of_still_gaze`, `voidcrystal_spyglass` (+ `_model`), `voidcrystal_spear` (+ `_in_hand`) |
| `assets/sails/textures/mob_effect/` | `blink.png`, `still_gaze.png` (18×18) |
| `assets/sails/textures/entity/` | `echo_wisp.png` (64×64, v0.5 晶铃水母: 14 boxes / 5 groups built in `EchoWispModel`), `voidcrystal_frog.png` (48×48, recoloured from vanilla `frog_temperate`) |
| `assets/sails/items/` | 30 item definitions (`minecraft:model`, incl. two spawn eggs) |
| `assets/sails/blockstates/` | 18 blockstates |
| `assets/sails/models/block/` | 30 block models (six ore presets, storage/decorative blocks, froglight, cluster, stairs/slab/wall variants) |
| `assets/sails/models/item/` | 15 item models (generated, spawn eggs, spear + spyglass models) |

The resource files alone do not register any block, item, effect or entity — they are consumed by the
Drop 1 content module (`class-add` / `hook-inject` in `patches/client.patch` and `patches/server.patch`).

Additional Drop 1 data/resources:

- `assets/sails/lang/en_us.json`, `zh_cn.json` — block/item/entity/effect/potion/tab translations
- `data/sails/tags/block/voidcrystal_blocks.json` — all voidcrystal blocks
- `data/sails/tags/block/blink_blacklist.json` — blink blacklist blocks
- `data/sails/tags/item/voidcrystal_tool_materials.json` — repair material tag for the voidcrystal spear
- `data/sails/loot_table/blocks/*.json` — 18 block loot tables (ores drop voidcrystal shards, cluster drops 2–4 shards or silk-touches itself, froglight drops itself)
- `data/sails/recipe/*.json` — 29 crafting, stonecutting, smelting and stew recipes (incl. refined voidcrystal smelting, voidcrystal spyglass/spear/bricks/echo bricks, stonecutting stairs/slab/wall for both brick sets)
- `data/sails/recipe/brewing/*.json` — six data-driven `minecraft:brewing` recipes for `sails:blink` / `sails:long_blink` potions (splash, lingering and long variants)
- `data/sails/loot_table/entities/echo_wisp.json` — Echo Wisp drops (1–2 void shards + looting bonus)
- `data/sails/tags/worldgen/structure/eye_of_echo_locatable.json` — `minecraft:end_city` structure locator tag (`sails:starfall_ruins` will be appended when the starfall ruins structure slice is added)
- `patches/json/drop1_*_add.json` — `json-patch` additions to vanilla pickaxe/iron-tool block tags and End City treasure loot (`drop1_end_city_loot_add.json`)

## References

- `docs/drops/drop-1-echoes/art/v0.5/README.md` — v0.5 art drop index and decision record (`DECISIONS_v0.5h_CN.md`)
- `docs/drops/drop-1-echoes/art/ART_SPEC_v0.4_CN.md` — v0.4 art spec (palette, per-asset design, UV notes)
- `docs/drops/drop-1-echoes/art/palette.json` — palette B definition
- `docs/drops/drop-1-echoes/art/END_PALETTE_RESEARCH_CN.md` + `end_palette_stats.json` — End colour study
  behind the switch from v0.3 bright violet to v0.4 Stardust Night Purple

## Validation status (art drop v0.5)

- JSON reference validation: 0 broken references (items, blockstates, models, recipes, loot tables checked by `content` build and patcher run).
- Texture sizes: 16×16 blocks/items, 64×64 ore preset atlases, 18×18 mob effect icons, 64×64 echo wisp, 48×48 voidcrystal frog.
- Echo wisp geometry: v0.5 晶铃水母 built as `EchoWispModel` (14 boxes / 5 groups, 64×64 box-UV); rendered in-game through `EchoWispRenderer`.
- In-game verification (`26.4.1-sails.5`): creative tab, six ore presets, block showcase, voidcrystal frog eating endermites → froglight drop with 6000-tick cooldown, endermite ambient spawn near chorus trees, 25% endermite spawn when breaking chorus, voidcrystal spyglass 2× zoom, voidcrystal spear damage (attack_damage attribute 5.0 while held; one hit on a 100-HP test pig), echo wisp model rendering — all observed live.