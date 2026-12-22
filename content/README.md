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
- `sails:main` creative mode tab
- **Still Gaze** hook: `call-redirect` static forwarding of
  `Enderman.isBeingStaredBy`'s `LivingEntity.isLookingAtMe` call to
  `SailsHooks.isLookingAtMe`, which suppresses stare detection for players with
  `sails:still_gaze` and delegates to vanilla otherwise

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