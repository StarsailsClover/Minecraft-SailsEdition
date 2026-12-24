# Sails Edition content module

Original Java content for **Drop 1 "Echoes of the Void"**, compiled against Minecraft
JE **26.4.1** and injected into the official client jar via Patch Spec v3
`class-add` + `hook-inject`.

## Current slice (first-wave foundation)

- 8 `voidcrystal_*` blocks (solid, stairs, slab, wall, lamp, cluster) with
  block states registered in `Block.BLOCK_STATE_REGISTRY`
- matching `BlockItem`s plus 6 standalone items (`void_shard`, `eye_of_echo`,
  `roasted_chorus_fruit`, `chorus_fruit_stew`, `chorus_mushroom_stew`,
  `vial_of_still_gaze`)
- marker effects `sails:blink` / `sails:still_gaze` and potion `sails:blink`
- no standalone creative tab: `SailsCreativeIntegration` injects all 25 Sails
  blocks/items into the matching vanilla creative tabs and the Search tab via a
  `CreativeModeTab.buildContents` before-return hook
- **Still Gaze** hook: `call-redirect` static forwarding of
  `Enderman.isBeingStaredBy`'s `LivingEntity.isLookingAtMe` call to
  `SailsHooks.isLookingAtMe`, which suppresses stare detection for players with
  `sails:still_gaze` and delegates to vanilla otherwise
- **Blink** hook: `hook-inject` entry on `ServerPlayer.tick()` calls
  `SailsBlink.tick(ServerPlayer)`, implementing the 4-block horizontal
  sneak+jump dash with blacklist path checks, loaded-chunk/landing checks,
  10-tick cooldown, enderman teleport particles/sound and fall-distance reset
- **Consumables**: roasted chorus fruit (safe random teleport), chorus fruit
  stew (Blink 0:45), chorus mushroom stew (Still Gaze 0:30), vial of Still Gaze
  (Still Gaze 1:00, returns glass bottle), all with bowl/bottle conversion
- **Blink potion**: `sails:blink` (3:00) and `sails:long_blink` (8:00) plus
  six data-driven 26.4.1 brewing recipes (awkward + popped chorus fruit,
  redstone, gunpowder, dragon's breath).
- **Echo Wisp** (`EchoWisp`, `EchoWispRenderer`): 8-health passive flying mob
  with spawn egg, orbit/startle AI, Allay-model full-bright renderer, and a
  `DefaultAttributes.getSupplier` hook that installs its attribute supplier
  after vanilla attribute holders are bound.
- **Eye of Echo** (`EyeOfEcho`, `EyeOfEchoItem`): End-only structure locator
  with void-shard focus cost, 2 s cooldown, one active eye per player, and
  non-shattering flight that returns the item to the ground; client renderer
  is registered by `SailsClient` during `BuiltInClientRegistries.bootStrap`.
- **Voidcrystal lamp** (`SailsLampBlock`): `animateTick` end-rod shimmer.

The bootstrap runs from a `hook-inject` before
`BuiltinRegistryBuilder.freeze()` so all entries are registered before the
built-in registries are frozen.

## Build

Requires **JDK 25** (Minecraft 26.4.1 class-file major 69) and the cached
official 26.4.1 client/server jars (server bundler supplies compile-time
libraries). The build script extracts the bundled libraries to a temporary
directory and writes compiled `.class` files to `content/classes/`.

```powershell
pwsh content/build.ps1
```

```bash
bash content/build.sh
```

Override jar locations with `-ClientJar` / `-ServerJar` or `SAILS_CLIENT_JAR` /
`SAILS_SERVER_JAR`. Override the compiler with `SAILS_JAVAC`.

Compiled classes under `content/classes/` are tracked by git so that the MDL
patchset remains usable without running the content build. Rebuild and commit
them whenever `content/src/` changes.