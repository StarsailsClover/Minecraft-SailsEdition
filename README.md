# Minecraft Sails Edition

<!-- Git Hub@ Starsa ilsClover -->

Sails Edition is an unofficial, **patch-based fork** of Minecraft: Java Edition,
starting from Mojang's **26.4.1** baseline. The repository only contains original
tooling, configuration and patch descriptions. It never hosts Minecraft jars,
decompiled Mojang source, or patched binaries: every patch is applied locally to
an official jar that you already own.

> Unofficial project. Not affiliated with, endorsed by, or associated with
> Mojang Studios or Microsoft. Non-commercial use only; you must comply with the
> Minecraft EULA and own a legitimate copy of the game.

## Status: `26.4.1-sails.1`

First vertical slice of the project, applied through MDL's native patchset
support (`mdl.patchset/v1`, MDL v26.6.0-alpha.4+):

- window title becomes `Minecraft Sails Edition 26.4.1` (patches the title
  literal in `net.minecraft.client.Minecraft.createTitle()`),
- adds the original splash line `Sails Edition!` to the main menu rotation,
- the dedicated-server side has no changes yet and copies the official server
  jar unchanged.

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

## Repository layout

| Path | Purpose |
| --- | --- |
| `patchset.json` | MDL patchset manifest (`mdl.patchset/v1`) |
| `patches/client.patch` | Declarative client patch operations |
| `patches/server.patch` | Declarative server patch operations |
| `patcher/` | Offline patcher source, build scripts and built `SailsPatcher.jar` |
| `docs/ARCHITECTURE.md` | Patch format, patcher design and legal boundary |
| `CHANGELOG.md` | Version history |

## Patch operations

`patches/<side>.patch` is a tab-separated text spec headed by `mc-version`:

- `class-string-replace<TAB><class><TAB><from><TAB><to>` — replaces matching
  `CONSTANT_Utf8` entries in a class file (constant-pool indices stay valid),
- `resource-append-line<TAB><path><TAB><line>` — appends a line to a UTF-8 text
  resource.

The patcher strips `META-INF/*.SF|RSA|DSA|EC` files when it modifies a jar so the
patched classes load without the now-invalid Mojang signature.

## Build the patcher

The prebuilt `patcher/SailsPatcher.jar` is committed for zero-setup use. Rebuild
it after editing the source:

```powershell
pwsh patcher/build.ps1
```

```bash
bash patcher/build.sh
```

## Roadmap

1. **Step 1 (this release)** — repository bootstrap, offline patcher, first
   visible patch verified end-to-end with MDL.
2. **Step 2** — automated Mojang sync: poll `version_manifest_v2.json`, decompile
   the new baseline, rebase patches, build and report conflicts in CI.
3. **Step 3** — real Sails Edition gameplay/experience changes on top of the
   synced baseline.

See [README_CN.md](README_CN.md) for the Chinese version.