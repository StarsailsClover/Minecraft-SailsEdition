# Drop 1 art resources (`resources/`)

Original Sails Edition art resources for **Drop 1 "Echoes of the Void"**, art drop **v0.4**
(palette B — 星尘夜紫 / Stardust Night Purple). Nothing here comes from Mojang; the echo wisp
texture is an original recolour of the vanilla allay layout (same UVs and alpha mask).

`assets/sails/` is copied verbatim into the client jar by the `resource-copy` entries at the end of
`patches/client.patch`, so the on-disk path and the jar path are identical.

| Path | Content |
| --- | --- |
| `assets/sails/textures/block/` | 5 textures: `voidcrystal_block`, `voidcrystal_bricks`, `chiseled_voidcrystal_bricks`, `voidcrystal_lamp`, `voidcrystal_cluster` |
| `assets/sails/textures/item/` | 7 textures: `void_shard`, `eye_of_echo`, `echo_wisp_spawn_egg`, `roasted_chorus_fruit`, `chorus_fruit_stew`, `chorus_mushroom_stew`, `vial_of_still_gaze` |
| `assets/sails/textures/mob_effect/` | `blink.png`, `still_gaze.png` (18×18) |
| `assets/sails/textures/entity/` | `echo_wisp.png` (32×32, recoloured from vanilla `allay.png`) |
| `assets/sails/items/` | 15 item definitions (`minecraft:model`, including `echo_wisp_spawn_egg`) |
| `assets/sails/blockstates/` | 8 blockstates |
| `assets/sails/models/block/` | 14 block models (incl. stairs/slab/wall variants) |
| `assets/sails/models/item/` | 8 item models (generated / `sails:block/voidcrystal_cluster` as parent, including `echo_wisp_spawn_egg`) |

The resource files alone do not register any block, item, effect or entity — they are consumed by the
Drop 1 content module (`class-add` / `hook-inject` in `patches/client.patch` and `patches/server.patch`).

Additional Drop 1 data/resources added with the first-wave content module:

- `assets/sails/lang/en_us.json`, `zh_cn.json` — block/item/effect/potion/tab translations
- `data/sails/tags/block/voidcrystal_blocks.json` — all 8 voidcrystal blocks
- `data/sails/tags/block/blink_blacklist.json` — blink blacklist blocks
- `data/sails/loot_table/blocks/*.json` — block loot tables (cluster drops 2–4 shards or silk-touches itself)
- `data/sails/recipe/*.json` — crafting, stonecutting, smelting/smoking and stew recipes
- `data/sails/recipe/brewing/*.json` — six data-driven `minecraft:brewing` recipes for `sails:blink` / `sails:long_blink` potions (splash, lingering and long variants)
- `data/sails/loot_table/entities/echo_wisp.json` — Echo Wisp drops (1–2 void shards + looting bonus)
- `data/sails/tags/worldgen/structure/eye_of_echo_locatable.json` — `minecraft:end_city` structure locator tag (`sails:starfall_ruins` will be appended when the starfall ruins structure slice is added)
- `patches/json/drop1_*_add.json` — `json-patch` additions to vanilla pickaxe/iron-tool block tags and End City treasure loot (`drop1_end_city_loot_add.json`)

## References

- `docs/drops/drop-1-echoes/art/ART_SPEC_v0.4_CN.md` — full art spec (palette, per-asset design, UV notes)
- `docs/drops/drop-1-echoes/art/palette.json` — palette B definition
- `docs/drops/drop-1-echoes/art/END_PALETTE_RESEARCH_CN.md` + `end_palette_stats.json` — End colour study
  behind the switch from v0.3 bright violet to v0.4 Stardust Night Purple

## Validation status (art drop v0.4)

- JSON reference validation: 43 files, 0 broken references.
- Texture sizes: 16×16 blocks/items, 18×18 mob effect icons, 32×32 echo wisp texture.
- Echo wisp geometry: verified in Blockbench 5.2.4 against the decompiled 26.4.1 `AllayModel`
  (7 boxes / 7 groups) at the same camera and idle pose as vanilla `allay.png`.
- In-game registration / resource reload has not been tested yet (content module not written at the time
  of this commit).