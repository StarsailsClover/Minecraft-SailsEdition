# Versioning Policy

<!-- Git Hub@ Starsai lsClover -->

Sails Edition uses **two separate version layers**. Mojang's versioning is
authoritative for the upstream baseline, but it is **not** reused as the Sails
Edition release version.

## 1. Upstream baseline (`mc_version`)

`mc_version` is the exact version identifier from Mojang's
`version_manifest_v2.json`, for example `26.4.1`, `26.4-pre-1`, or `26w45a`.

- Copy it verbatim; never rename, shorten, normalize, or invent it.
- MDL uses it to select and download the official jar, so any mismatch breaks
  installation.
- It appears in `patchset.json` (`mc_version`), the `mc-version` header of every
  patch spec, and the `--mc-version` argument passed by MDL.

## 2. Sails Edition release (`version`)

The fork release version is:

```text
<mc_version>-sails.<N>
```

`N` is a positive integer without leading zeros (`[1-9][0-9]*`). Git tags use
the same identifier with a leading `v`: `v26.4.1-sails.1`.

| Situation | `mc_version` | Sails `version` |
| --- | --- | --- |
| First release on a baseline | `26.4.1` | `26.4.1-sails.1` |
| Patch content/patcher update on the same baseline | `26.4.1` | `26.4.1-sails.2` |
| New Mojang release | `26.4.2` | `26.4.2-sails.1` |
| Mojang pre-release | `26.4-pre-1` | `26.4-pre-1-sails.1` |
| Mojang snapshot | `26w45a` | `26w45a-sails.1` |

### Rules

1. **Any content change bumps `N`.** Patches, overlay files, patcher behavior,
   or patchset metadata changes require the next revision on the same baseline.
   Never edit an already released version in place.
2. **A new baseline resets `N` to 1.** Do not continue the old revision number
   across a new Mojang version.
3. **One version, one identity.** The following must match exactly:
   - `patchset.json` → `version` (canonical)
   - `patchset.json` → `apply.args` → `--patchset-version`
   - `patches/client.patch` and `patches/server.patch` → `patchset-version`
   - `CHANGELOG.md` → release heading
   - Git tag → `v<version>`
4. **Git tags are immutable.** Never delete, move, or reuse a release tag.
5. **MDL state notices the bump.** MDL records `name`, `version`, and
   `mc_version` in `patchset/state.json`; changing `version` makes the package
   identity differ from the applied state and triggers a fresh application.
6. **Window title vs. release version.** The in-game window title shows the
   upstream baseline only: `Minecraft Sails Edition 26.4.1`. The Sails revision
   is visible in `patchset.json`, MDL state, changelog, and Git tag.
7. **Not SemVer.** `-sails.<N>` is a fork revision identifier, not a SemVer
   pre-release. Do not use SemVer precedence to compare Sails releases.
8. **Spec version is separate.** `spec-version` in patch files
   (currently `spec-version 3`) identifies the patch grammar; it is independent
   of the patchset release version.

## 3. Relationship to Mojang versioning

- **Yes, for the upstream baseline:** `mc_version` follows Mojang's manifest
  version IDs exactly and tracks releases, pre-releases, and snapshots.
- **No, for Sails Edition releases:** a bare Mojang version would collide with
  multiple fork revisions and falsely claim an official Mojang release. The
  `-sails.<N>` suffix keeps provenance and revision ordering unambiguous.

When Mojang publishes a new version, Sails Edition targets that new
`mc_version` with `<new_mc_version>-sails.1`; updates to older baselines remain
addressed by their own `<old_mc_version>-sails.<N>` history.

## 4. Branch policy

Every Sails version gets its own branch, named after the release version:
`<mc_version>-sails.<N>` (for example `26.4.1-sails.4`).

- `main` is the stable release line and only carries released state; version
  branches are merged into it at release time.
- A version branch is cut from `main`. All patches, patcher changes, content
  modules, design and docs for that version are committed on the branch; do not
  push that version's content changes directly to `main` before the merge.
- Release: once `upstream check` and CI pass on the version branch, merge it into
  `main` with `--no-ff` and tag the merge commit `v<version>`. The branch is
  then frozen read-only; follow-up fixes go to the next revision (`N+1`, a new
  branch).
- Version identity: work on the branch may iterate, but before merging,
  `patchset.json`, patch headers, `CHANGELOG.md` and `README*` must all match
  the branch's `<version>`.
- Upstream sync: `baseline/<mc_version>` produced by `upstream-sync.yml` is the
  baseline PR branch for a new Mojang version; once merged into `main`, cut the
  new baseline's `<mc_version>-sails.1` version branch from `main`.
- Released version branches are never deleted; keep them as history.