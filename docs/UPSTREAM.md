# Upstream Sync Pipeline

<!-- GitHub@ StarsailsClover -->

Sails Edition keeps Mojang's manifest version verbatim as `mc_version`. This
document describes how the repository tracks new Mojang versions, prepares a
new baseline, and verifies that the patchset still applies.

## Baseline record: `upstream.json`

`upstream.json` (schema `sails.upstream/v1`) is the pinned upstream state:

| Field | Meaning |
| --- | --- |
| `channel` | `release` (default) polls `latest.release`; `snapshot` polls `latest.snapshot` |
| `mc_version` | Exact Mojang version id, unchanged |
| `version_type` | `release`, `snapshot`, `old_beta`, etc. from Mojang metadata |
| `release_time` | Mojang `releaseTime` string |
| `metadata` | Version metadata JSON URL and its manifest SHA-1 |
| `downloads` | Official `client`/`server` descriptors (`url`, `sha1`, `size`) |
| `mappings` | Optional `client`/`server` mapping descriptors (`url`, `sha1`, `size`) when Mojang metadata provides `client_mappings`/`server_mappings` |

The record contains only Mojang metadata/checksums, never jar bytes. Update it
through `bootstrap`; do not edit checksums by hand. To switch from release-only
tracking to snapshot tracking, change `channel` to `snapshot` in a reviewed
commit before the next scheduled run.

## Local tooling

`tools/sails_upstream.py` uses only the Python 3.10+ standard library and calls
the committed `patcher/SailsPatcher.jar` with Java 17+.

### `status`

```bash
python3 tools/sails_upstream.py status
python3 tools/sails_upstream.py status --format json
python3 tools/sails_upstream.py status --target 26.4.2
```

Fetches Mojang's `version_manifest_v2.json`, compares the candidate with
`upstream.json`, and exits:

- `0` — baseline is current;
- `10` — a newer candidate is available (workflow trigger);
- `1` — network/manifest/argument error.

Override the manifest URL with `--manifest-url` or `SAILS_MANIFEST_URL` for
testing or a mirror.

### `check`

```bash
python3 tools/sails_upstream.py check
python3 tools/sails_upstream.py check --offline
python3 tools/sails_upstream.py check --no-download --report .devlogs/upstream/check.md
```

Verifies:

1. `patchset.json`, `upstream.json`, both patch headers, `README.md`,
   `README_CN.md` and `CHANGELOG.md` agree on version and baseline.
2. The Mojang version metadata still matches the pinned `upstream.json`
   descriptors (unless `--offline`).
3. Official client and server jars download to a temporary cache, match
   Mojang SHA-1/size, and pass `SailsPatcher.jar` (unless `--offline` or
   `--no-download`). When the version metadata publishes
   `client_mappings`/`server_mappings`, those mapping files are downloaded,
   verified and passed to the patcher with `--mappings` from the same temporary
   cache (never committed).

Exit codes: `0` pass, `1` consistency/metadata error, `2` jar download or
patch compatibility failure.
<!-- G itHub@ Starsails Clover -->

### `bootstrap <version>`

```bash
python3 tools/sails_upstream.py bootstrap 26.4.2 \
  --report .devlogs/upstream/26.4.2.md
```

Creates a `<version>-sails.1` baseline from the current repository state:

- pins `upstream.json` to the new Mojang version metadata;
- updates `patchset.json` (`mc_version`, `version`, `apply.args`);
- rewrites `mc-version` / `patchset-version` headers in both patch files;
- updates current-baseline references in `README.md`, `README_CN.md` and
  `docs/ARCHITECTURE.md`;
- prepends a `CHANGELOG.md` entry;
- downloads the official jars, verifies SHA-1/size, runs the patcher for
  client and server, and prints/writes a compatibility report.

The command does not create branches, commits or tags. Exit `0` means all
patch sides passed, exit `2` means metadata was updated but patching failed
(the report identifies the failing side/operation), exit `1` is a fatal
consistency/network error. Running it again on the same baseline is refused
unless `--force` is passed.

## GitHub Actions

### `ci.yml`

Runs on pushes to `main`, pull requests, and manual dispatch:

- builds `patcher/SailsPatcher.jar` and runs patcher self-tests;
- runs `python3 -m unittest discover -s tools/tests -p 'test_*.py' -v`;
- runs `tools/sails_upstream.py check` against Mojang with temporary jars;
- publishes the compatibility report to the job summary.

### `upstream-sync.yml`

Runs hourly (`37 * * * *`) and on `workflow_dispatch` (optional `version`
input). On a new Mojang version it:

1. computes the target with `status`;
2. checks whether `baseline/<version>` already exists (skips duplicates);
3. creates the branch and runs `bootstrap` with temporary download storage;
4. commits the generated metadata/docs and opens a PR titled
   `Upstream sync: Minecraft <version>`;
5. if patching failed, opens the PR as **draft** and includes the compatibility
   report in the PR body and step summary.

If the repository secret `UPSTREAM_SYNC_SSH_KEY` is configured (an SSH private
key whose public key is registered as a GitHub signing key), the workflow signs
its commit with SSH (`gpg.format=ssh`). Without that secret, the bot commit is
unsigned and should be treated as a machine-generated proposal until reviewed.

## When a patch fails

A compatibility failure is fail-closed: `bootstrap` still updates the baseline
files so the draft PR is useful, but the workflow never releases it. To repair:

```bash
git fetch origin
git switch baseline/<version>
python3 tools/sails_upstream.py check --report .devlogs/upstream/<version>.md
# adapt patches/*.patch or the patcher for the new Mojang classes/anchors
python3 tools/sails_upstream.py check
```

The current implementation reports and blocks on failed operations; it does
not yet decompile changed classes or rewrite broken operations automatically.
That remains a manual/agent-assisted step until a dedicated bytecode-diff
assistant is added.

## Release boundary

Automated PRs only prepare a baseline. Releases remain explicit maintainer
actions: review the PR and CI report, merge, then create an SSH-signed
`v<version>` tag locally. GitHub releases must contain only the patchset,
patcher and documentation; never commit, upload or distribute Mojang jars or
patched Minecraft binaries.
# GitHub@ Starsails Clo ver