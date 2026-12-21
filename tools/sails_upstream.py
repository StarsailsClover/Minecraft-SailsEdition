#!/usr/bin/env python3
"""Sails Edition upstream sync tooling (stdlib only).

Subcommands:
  status   compare the current baseline with Mojang's version manifest
  check    verify version consistency and patch compatibility
  bootstrap  rebase the patchset metadata onto a new Mojang version
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Any

# GitHub@StarsailsClover

DEFAULT_MANIFEST_URL = (
    "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
)
UPSTREAM_SCHEMA = "sails.upstream/v1"
PATCHSET_SCHEMA = "mdl.patchset/v1"
STATUS_SCHEMA = "sails.upstream.status/v1"
USER_AGENT = "Minecraft-SailsEdition-Upstream/1.0"
REQUIRED_HEADERS = ("spec-version", "mc-version", "patchset-version")
SUPPORTED_SPEC = "3"
VERSION_ID_RE = re.compile(r"^[0-9A-Za-z._+-]+$")


class UpstreamError(RuntimeError):
    """A fatal upstream-tooling error."""


def default_repo_root() -> Path:
    return Path(__file__).resolve().parents[1]


def load_json(path: Path) -> Any:
    try:
        return json.loads(path.read_text(encoding="utf-8-sig"))
    except FileNotFoundError as exc:
        raise UpstreamError(f"missing file: {path}") from exc
    except json.JSONDecodeError as exc:
        raise UpstreamError(f"invalid JSON in {path}: {exc}") from exc


def write_json(path: Path, value: Any) -> None:
    path.write_text(
        json.dumps(value, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
        newline="\n",
    )
# G it Hu b@ Star s a ilsC lover


def fetch_bytes(url_or_path: str, timeout: int = 60) -> bytes:
    parsed = urllib.parse.urlparse(url_or_path)
    if parsed.scheme in ("http", "https", "file"):
        req = urllib.request.Request(
            url_or_path, headers={"User-Agent": USER_AGENT}
        )
        try:
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                return resp.read()
        except Exception as exc:  # urllib raises several subclasses
            raise UpstreamError(f"failed to fetch {url_or_path}: {exc}") from exc
    is_windows_path = len(parsed.scheme) == 1 and len(url_or_path) > 2 and url_or_path[1] == ":"
    if parsed.scheme == "" or is_windows_path:
        try:
            return Path(url_or_path).read_bytes()
        except OSError as exc:
            raise UpstreamError(f"failed to read {url_or_path}: {exc}") from exc
    raise UpstreamError(f"unsupported URL scheme in {url_or_path}")


def fetch_json(url: str, timeout: int = 60) -> Any:
    raw = fetch_bytes(url, timeout=timeout)
    try:
        return json.loads(raw.decode("utf-8-sig"))
    except (UnicodeDecodeError, json.JSONDecodeError) as exc:
        raise UpstreamError(f"invalid JSON from {url}: {exc}") from exc


def sha1_bytes(data: bytes) -> str:
    return hashlib.sha1(data).hexdigest()


def sha1_file(path: Path) -> str:
    digest = hashlib.sha1()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def validate_version_id(value: str, label: str = "version") -> str:
    if not isinstance(value, str) or not VERSION_ID_RE.fullmatch(value):
        raise UpstreamError(f"invalid {label}: {value!r}")
    return value


def validate_sails_version(version: str, mc_version: str) -> None:
    pattern = re.escape(mc_version) + r"-sails\.[1-9][0-9]*"
    if not isinstance(version, str) or not re.fullmatch(pattern, version):
        raise UpstreamError(
            f"version {version!r} must match <mc_version>-sails.<N> "
            f"for mc_version {mc_version!r}"
        )


def load_manifest(manifest_ref: str | None) -> tuple[dict[str, Any], bytes]:
    ref = manifest_ref or os.environ.get(
        "SAILS_MANIFEST_URL", DEFAULT_MANIFEST_URL
    )
    raw = fetch_bytes(ref)
    try:
        manifest = json.loads(raw.decode("utf-8-sig"))
    except (UnicodeDecodeError, json.JSONDecodeError) as exc:
        raise UpstreamError(f"invalid Mojang manifest JSON: {exc}") from exc
    if not isinstance(manifest, dict):
        raise UpstreamError("Mojang manifest is not a JSON object")
    latest = manifest.get("latest")
    versions = manifest.get("versions")
    if not isinstance(latest, dict) or not isinstance(versions, list):
        raise UpstreamError("Mojang manifest is missing latest/versions")
    return manifest, raw


def find_version_entry(
    manifest: dict[str, Any], version_id: str
) -> dict[str, Any]:
    for entry in manifest["versions"]:
        if isinstance(entry, dict) and entry.get("id") == version_id:
            return entry
    raise UpstreamError(f"version {version_id!r} not found in Mojang manifest")
# G i tHub @Star sails Cl over


def fetch_version_metadata(
    entry: dict[str, Any],
) -> tuple[dict[str, Any], bytes]:
    version_id = validate_version_id(str(entry.get("id", "")), "manifest id")
    url = entry.get("url")
    if not isinstance(url, str) or not url:
        raise UpstreamError(f"manifest entry for {version_id} has no URL")
    raw = fetch_bytes(url)
    expected = entry.get("sha1")
    if isinstance(expected, str) and expected:
        actual = sha1_bytes(raw)
        if actual != expected:
            raise UpstreamError(
                f"version metadata SHA-1 mismatch for {version_id}: "
                f"expected {expected}, got {actual}"
            )
    try:
        meta = json.loads(raw.decode("utf-8-sig"))
    except (UnicodeDecodeError, json.JSONDecodeError) as exc:
        raise UpstreamError(f"invalid version metadata JSON: {exc}") from exc
    if meta.get("id") != version_id:
        raise UpstreamError(
            f"version metadata id mismatch: expected {version_id}, "
            f"got {meta.get('id')!r}"
        )
    return meta, raw


def describe_download(raw_downloads: dict[str, Any], field: str) -> dict[str, Any]:
    item = raw_downloads.get(field)
    if not isinstance(item, dict):
        raise UpstreamError(f"downloads.{field} is missing")
    url = item.get("url")
    sha1 = item.get("sha1")
    size = item.get("size")
    if not isinstance(url, str) or not url:
        raise UpstreamError(f"downloads.{field}.url is missing")
    if not isinstance(sha1, str) or not re.fullmatch(r"[0-9a-f]{40}", sha1):
        raise UpstreamError(f"downloads.{field}.sha1 is invalid")
    if not isinstance(size, int) or size <= 0:
        raise UpstreamError(f"downloads.{field}.size is invalid")
    return {"url": url, "sha1": sha1, "size": size}


def downloads_from_meta(meta: dict[str, Any]) -> dict[str, dict[str, Any]]:
    raw_downloads = meta.get("downloads")
    if not isinstance(raw_downloads, dict):
        return {}
    result: dict[str, dict[str, Any]] = {}
    for side in ("client", "server"):
        if isinstance(raw_downloads.get(side), dict):
            result[side] = describe_download(raw_downloads, side)
    return result


def mappings_from_meta(meta: dict[str, Any]) -> dict[str, dict[str, Any]]:
    raw_downloads = meta.get("downloads")
    if not isinstance(raw_downloads, dict):
        return {}
    result: dict[str, dict[str, Any]] = {}
    for side in ("client", "server"):
        field = f"{side}_mappings"
        if isinstance(raw_downloads.get(field), dict):
            result[side] = describe_download(raw_downloads, field)
    return result


def build_upstream_record(
    entry: dict[str, Any], meta: dict[str, Any], channel: str
) -> dict[str, Any]:
    version_id = validate_version_id(str(entry["id"]), "mc_version")
    record: dict[str, Any] = {
        "schema": UPSTREAM_SCHEMA,
        "channel": channel,
        "mc_version": version_id,
        "version_type": meta.get("type", entry.get("type", "")),
        "release_time": meta.get("releaseTime", entry.get("releaseTime", "")),
        "metadata": {
            "url": entry.get("url", ""),
            "sha1": entry.get("sha1", ""),
        },
        "downloads": downloads_from_meta(meta),
    }
    mappings = mappings_from_meta(meta)
    if mappings:
        record["mappings"] = mappings
    return record
# G itHub@ Starsai ls Clover


def load_upstream(root: Path) -> dict[str, Any]:
    path = root / "upstream.json"
    if path.exists():
        upstream = load_json(path)
        if not isinstance(upstream, dict):
            raise UpstreamError("upstream.json is not a JSON object")
        return upstream
    patchset = load_json(root / "patchset.json")
    return {
        "schema": UPSTREAM_SCHEMA,
        "channel": "release",
        "mc_version": patchset.get("mc_version", ""),
    }


def parse_patch_headers(path: Path) -> dict[str, str]:
    try:
        text = path.read_bytes().decode("utf-8-sig")
    except FileNotFoundError as exc:
        raise UpstreamError(f"missing patch file: {path}") from exc
    except UnicodeDecodeError as exc:
        raise UpstreamError(f"{path} is not valid UTF-8: {exc}") from exc
    headers: dict[str, str] = {}
    seen_operation = False
    for line_no, raw_line in enumerate(text.splitlines(), start=1):
        line = raw_line.rstrip("\r")
        if not line.strip() or line.startswith("#"):
            continue
        parts = line.split("\t")
        name = parts[0]
        if name in REQUIRED_HEADERS:
            if seen_operation:
                raise UpstreamError(
                    f"{path}:{line_no}: header {name!r} appears after operations"
                )
            if len(parts) != 2 or not parts[1]:
                raise UpstreamError(
                    f"{path}:{line_no}: malformed {name!r} header"
                )
            if name in headers:
                raise UpstreamError(
                    f"{path}:{line_no}: duplicate {name!r} header"
                )
            headers[name] = parts[1]
        else:
            seen_operation = True
    missing = [name for name in REQUIRED_HEADERS if name not in headers]
    if missing:
        raise UpstreamError(
            f"{path}: missing required header(s): {', '.join(missing)}"
        )
    return headers


def check_consistency(root: Path) -> list[str]:
    errors: list[str] = []
    try:
        patchset = load_json(root / "patchset.json")
        upstream = load_json(root / "upstream.json")
    except UpstreamError as exc:
        return [str(exc)]
    if not isinstance(patchset, dict) or patchset.get("schema") != PATCHSET_SCHEMA:
        errors.append(f"patchset.json schema must be {PATCHSET_SCHEMA}")
    if not isinstance(upstream, dict) or upstream.get("schema") != UPSTREAM_SCHEMA:
        errors.append(f"upstream.json schema must be {UPSTREAM_SCHEMA}")
    mc_version = str(patchset.get("mc_version", ""))
    version = str(patchset.get("version", ""))
    try:
        validate_version_id(mc_version, "patchset mc_version")
        validate_sails_version(version, mc_version)
    except UpstreamError as exc:
        errors.append(str(exc))
    if isinstance(upstream, dict):
        if upstream.get("mc_version") != mc_version:
            errors.append(
                "upstream.json mc_version does not match patchset.json"
            )
        if upstream.get("channel") not in ("release", "snapshot"):
            errors.append("upstream.json channel must be release or snapshot")
        if upstream.get("schema") == UPSTREAM_SCHEMA:
            downloads = upstream.get("downloads")
            if not isinstance(downloads, dict) or "client" not in downloads:
                errors.append("upstream.json is missing downloads.client")
            mappings = upstream.get("mappings")
            if mappings is not None and not isinstance(mappings, dict):
                errors.append("upstream.json mappings must be an object")
    args = patchset.get("apply", {}).get("args", [])
    if isinstance(args, list) and "--patchset-version" in args:
        idx = args.index("--patchset-version")
        if idx + 1 >= len(args) or args[idx + 1] != version:
            errors.append(
                "patchset.json apply.args --patchset-version does not match version"
            )
    else:
        errors.append("patchset.json apply.args is missing --patchset-version")
    for side in ("client", "server"):
        patch_path = root / "patches" / f"{side}.patch"
        try:
            headers = parse_patch_headers(patch_path)
        except UpstreamError as exc:
            errors.append(str(exc))
            continue
        if headers.get("spec-version") != SUPPORTED_SPEC:
            errors.append(f"patches/{side}.patch spec-version must be {SUPPORTED_SPEC}")
        if headers.get("mc-version") != mc_version:
            errors.append(f"patches/{side}.patch mc-version mismatch")
        if headers.get("patchset-version") != version:
            errors.append(f"patches/{side}.patch patchset-version mismatch")
    readme_expectations = {
        "README.md": f"## Status: `{version}`",
        "README_CN.md": f"## 当前状态：`{version}`",
    }
    for name, marker in readme_expectations.items():
        path = root / name
        if not path.exists() or marker not in path.read_text(encoding="utf-8"):
            errors.append(f"{name} does not declare {marker!r}")
    changelog = root / "CHANGELOG.md"
    if not changelog.exists() or f"## [{version}]" not in changelog.read_text(
        encoding="utf-8"
    ):
        errors.append(f"CHANGELOG.md has no section for {version}")
    return errors
# Git hub@ Star sails Clover


def compare_upstream_descriptor(
    upstream: dict[str, Any], entry: dict[str, Any], meta: dict[str, Any]
) -> list[str]:
    errors: list[str] = []
    expected = build_upstream_record(entry, meta, str(upstream.get("channel", "release")))
    if upstream.get("mc_version") != expected["mc_version"]:
        errors.append("upstream.json mc_version differs from manifest")
    if upstream.get("version_type") != expected["version_type"]:
        errors.append("upstream.json version_type differs from Mojang metadata")
    if upstream.get("release_time") != expected["release_time"]:
        errors.append("upstream.json release_time differs from Mojang metadata")
    if upstream.get("metadata") != expected["metadata"]:
        errors.append("upstream.json metadata differs from manifest entry")
    if upstream.get("downloads") != expected["downloads"]:
        errors.append("upstream.json downloads differ from Mojang metadata")
    if upstream.get("mappings") != expected.get("mappings"):
        errors.append("upstream.json mappings differ from Mojang metadata")
    return errors


def download_file(
    url: str, dest: Path, expected_sha1: str, expected_size: int
) -> Path:
    if dest.exists() and dest.stat().st_size == expected_size:
        if sha1_file(dest) == expected_sha1:
            return dest
    dest.parent.mkdir(parents=True, exist_ok=True)
    tmp = dest.with_name(dest.name + ".part")
    digest = hashlib.sha1()
    size = 0
    parsed = urllib.parse.urlparse(url)
    is_windows_path = len(parsed.scheme) == 1 and len(url) > 2 and url[1] == ":"
    try:
        if parsed.scheme in ("http", "https", "file"):
            req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            stream = urllib.request.urlopen(req, timeout=120)
        elif parsed.scheme == "" or is_windows_path:
            stream = Path(url).open("rb")
        else:
            raise UpstreamError(f"unsupported download URL: {url}")
        with stream, tmp.open("wb") as out:
            while True:
                chunk = stream.read(1024 * 1024)
                if not chunk:
                    break
                out.write(chunk)
                digest.update(chunk)
                size += len(chunk)
        if size != expected_size:
            raise UpstreamError(
                f"size mismatch for {url}: expected {expected_size}, got {size}"
            )
        if digest.hexdigest() != expected_sha1:
            raise UpstreamError(
                f"SHA-1 mismatch for {url}: expected {expected_sha1}, "
                f"got {digest.hexdigest()}"
            )
        tmp.replace(dest)
        return dest
    except Exception:
        tmp.unlink(missing_ok=True)
        raise


def run_patcher(
    root: Path, side: str, input_jar: Path, output_jar: Path,
    mc_version: str, version: str, mappings: Path | None = None
) -> tuple[int, str]:
    patcher_jar = root / "patcher" / "SailsPatcher.jar"
    java = shutil.which("java")
    if not java:
        return 127, "java was not found on PATH"
    if not patcher_jar.exists():
        return 127, f"missing patcher jar: {patcher_jar}"
    cmd = [
        java, "-jar", str(patcher_jar),
        "--input", str(input_jar), "--output", str(output_jar),
        "--side", side, "--mc-version", mc_version,
        "--patchset-version", version, "--patchset-dir", str(root),
    ]
    if mappings is not None:
        cmd += ["--mappings", str(mappings)]
    try:
        proc = subprocess.run(
            cmd, capture_output=True, text=True, encoding="utf-8",
            errors="replace", timeout=300, check=False,
        )
    except subprocess.TimeoutExpired:
        return 124, "patcher timed out after 300 seconds"
    output = (proc.stdout or "") + (proc.stderr or "")
    return proc.returncode, output.strip()
# Gi tHub@ Starsai lsC lover


def verify_jars_and_patches(
    root: Path, upstream: dict[str, Any], meta: dict[str, Any],
    download_dir: Path
) -> list[dict[str, Any]]:
    version = str(upstream["mc_version"])
    patchset = load_json(root / "patchset.json")
    patchset_version = str(patchset["version"])
    downloads = downloads_from_meta(meta)
    mappings = mappings_from_meta(meta)
    if "client" not in downloads:
        raise UpstreamError("Mojang metadata has no client download")
    results: list[dict[str, Any]] = []
    for side in ("client", "server"):
        desc = downloads.get(side)
        if not desc:
            results.append({
                "side": side, "status": "SKIPPED",
                "detail": "no official download descriptor for this side",
            })
            continue
        input_jar = download_dir / f"{version}-{side}.jar"
        try:
            download_file(desc["url"], input_jar, desc["sha1"], desc["size"])
        except Exception as exc:
            results.append({
                "side": side, "status": "DOWNLOAD_FAILED", "detail": str(exc),
            })
            continue
        mapping_path: Path | None = None
        mapping_desc = mappings.get(side)
        if mapping_desc:
            mapping_path = download_dir / f"{version}-{side}-mappings.txt"
            try:
                download_file(
                    mapping_desc["url"], mapping_path,
                    mapping_desc["sha1"], mapping_desc["size"],
                )
            except Exception as exc:
                results.append({
                    "side": side, "status": "DOWNLOAD_FAILED",
                    "detail": f"mappings: {exc}",
                    "input_sha1": desc["sha1"],
                })
                continue
        output_jar = download_dir / f"{version}-{side}-patched.jar"
        output_jar.unlink(missing_ok=True)
        code, output = run_patcher(
            root, side, input_jar, output_jar, version, patchset_version,
            mappings=mapping_path,
        )
        if code == 0:
            results.append({
                "side": side, "status": "PASS",
                "detail": output,
                "input_sha1": desc["sha1"],
                "patched_sha1": sha1_file(output_jar),
                "patched_size": output_jar.stat().st_size,
            })
        else:
            results.append({
                "side": side, "status": "FAIL", "detail": output,
                "input_sha1": desc["sha1"], "exit_code": code,
            })
    return results


def render_report(title: str, upstream: dict[str, Any],
                  results: list[dict[str, Any]] | None,
                  errors: list[str]) -> str:
    lines = [f"# {title}", ""]
    lines.append(f"- Channel: `{upstream.get('channel', 'release')}`")
    lines.append(f"- Baseline: `{upstream.get('mc_version', 'unknown')}`")
    lines.append(f"- Version type: `{upstream.get('version_type', '')}`")
    lines.append(f"- Release time: `{upstream.get('release_time', '')}`")
    lines.append("")
    if errors:
        lines += ["## Consistency errors", ""]
        lines += [f"- {error}" for error in errors]
        lines.append("")
    if results is not None:
        lines += ["## Patch application", ""]
        lines += ["| Side | Status | Input SHA-1 | Patched SHA-1 |",
                  "| --- | --- | --- | --- |"]
        for item in results:
            lines.append(
                f"| {item['side']} | {item['status']} | "
                f"`{item.get('input_sha1', '-')}` | "
                f"`{item.get('patched_sha1', '-')}` |"
            )
        lines.append("")
        for item in results:
            lines.append(f"### {item['side']} — {item['status']}")
            lines.append("")
            lines.append("```text")
            lines.append(str(item.get("detail", "")).strip() or "(no output)")
            lines.append("```")
            lines.append("")
    return "\n".join(lines).rstrip() + "\n"


def write_report(report: str | None, content: str) -> None:
    if not report:
        return
    path = Path(report)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(content, encoding="utf-8", newline="\n")


def cmd_status(args: argparse.Namespace) -> int:
    root = Path(args.repo_root).resolve()
    upstream = load_upstream(root)
    current = str(upstream.get("mc_version", ""))
    channel = str(upstream.get("channel", "release"))
    manifest, _ = load_manifest(args.manifest_url)
    ids = [str(entry.get("id", "")) for entry in manifest["versions"]]
    if args.target:
        entry = find_version_entry(manifest, args.target)
    else:
        latest_id = manifest["latest"].get(channel)
        if not isinstance(latest_id, str) or not latest_id:
            raise UpstreamError(f"manifest latest.{channel} is missing")
        entry = find_version_entry(manifest, latest_id)
    candidate = {
        key: entry.get(key)
        for key in ("id", "type", "url", "time", "releaseTime", "sha1")
    }
    if args.target:
        update_available = entry["id"] != current
    elif entry["id"] == current:
        update_available = False
    elif current in ids:
        update_available = ids.index(entry["id"]) < ids.index(current)
    else:
        update_available = True
    payload = {
        "schema": STATUS_SCHEMA,
        "channel": channel,
        "current": current,
        "candidate": candidate,
        "update_available": update_available,
    }
    if args.format == "json":
        print(json.dumps(payload, indent=2, ensure_ascii=False))
    else:
        state = "update available" if update_available else "up to date"
        print(
            f"channel={channel} current={current} "
            f"candidate={entry['id']} ({state})"
        )
    return 10 if update_available else 0
# G i t h ub @StarsailsClover


def cmd_check(args: argparse.Namespace) -> int:
    root = Path(args.repo_root).resolve()
    errors = check_consistency(root)
    upstream = load_upstream(root)
    results: list[dict[str, Any]] | None = None
    if not errors and not args.offline:
        manifest, _ = load_manifest(args.manifest_url)
        entry = find_version_entry(manifest, str(upstream["mc_version"]))
        meta, _ = fetch_version_metadata(entry)
        errors.extend(compare_upstream_descriptor(upstream, entry, meta))
        if not errors and not args.no_download:
            download_dir = Path(
                args.download_dir
                or (root / ".devlogs" / "cache" / "upstream")
            ).resolve()
            try:
                results = verify_jars_and_patches(
                    root, upstream, meta, download_dir
                )
            except UpstreamError as exc:
                errors.append(str(exc))
    report = render_report(
        f"Upstream compatibility report: {upstream.get('mc_version', '')}",
        upstream, results, errors,
    )
    write_report(args.report, report)
    print(report, end="")
    if errors:
        return 1
    if results and any(item["status"] not in ("PASS", "SKIPPED") for item in results):
        return 2
    return 0


def replace_header_line(line: str, name: str, value: str) -> str:
    stripped = line.rstrip("\r\n")
    ending = line[len(stripped):]
    parts = stripped.split("\t")
    if len(parts) == 2 and parts[0] == name:
        return f"{name}\t{value}{ending}"
    return line


def update_patch_file(path: Path, mc_version: str, version: str) -> None:
    parse_patch_headers(path)
    text = path.read_bytes().decode("utf-8-sig")
    out: list[str] = []
    for line in text.splitlines(keepends=True):
        line = replace_header_line(line, "mc-version", mc_version)
        line = replace_header_line(line, "patchset-version", version)
        out.append(line)
    path.write_text("".join(out), encoding="utf-8", newline="")


def update_repo_docs(root: Path, old_mc: str, new_mc: str,
                     old_version: str, new_version: str) -> None:
    for rel in ("README.md", "README_CN.md", "docs/ARCHITECTURE.md"):
        path = root / rel
        if not path.exists():
            continue
        text = path.read_text(encoding="utf-8")
        text = text.replace(old_version, new_version)
        text = text.replace(old_mc, new_mc)
        path.write_text(text, encoding="utf-8", newline="\n")


def prepend_changelog(root: Path, new_version: str, mc_version: str,
                      version_type: str, release_time: str, today: str) -> None:
    path = root / "CHANGELOG.md"
    if not path.exists():
        return
    text = path.read_text(encoding="utf-8")
    if f"## [{new_version}]" in text:
        return
    section = (
        f"## [{new_version}] - {today}\n\n"
        "### Changed\n\n"
        f"- Rebased Sails Edition onto Mojang baseline `{mc_version}` "
        f"({version_type}, released {release_time}).\n"
        "- Updated patchset metadata, patch headers and current-baseline docs.\n\n"
    )
    marker = re.search(r"^## \[", text, re.MULTILINE)
    if marker:
        head = text[:marker.start()].rstrip() + "\n\n"
        path.write_text(head + section + text[marker.start():],
                        encoding="utf-8", newline="\n")
    else:
        path.write_text(text.rstrip() + "\n\n" + section,
                        encoding="utf-8", newline="\n")
# Git hub @Starsails Clover


def cmd_bootstrap(args: argparse.Namespace) -> int:
    root = Path(args.repo_root).resolve()
    target = validate_version_id(args.version, "target version")
    upstream = load_upstream(root)
    channel = args.channel or str(upstream.get("channel", "release"))
    if channel not in ("release", "snapshot"):
        raise UpstreamError("channel must be release or snapshot")
    manifest, _ = load_manifest(args.manifest_url)
    entry = find_version_entry(manifest, target)
    meta, _ = fetch_version_metadata(entry)
    patchset = load_json(root / "patchset.json")
    old_mc = str(patchset.get("mc_version", ""))
    old_version = str(patchset.get("version", ""))
    if old_mc == target and not args.force:
        raise UpstreamError(
            f"already on baseline {target}; use --force to rebaseline"
        )
    new_version = f"{target}-sails.1"
    new_upstream = build_upstream_record(entry, meta, channel)
    if "client" not in new_upstream["downloads"]:
        raise UpstreamError("Mojang metadata has no client download")

    patchset["mc_version"] = target
    patchset["version"] = new_version
    description = str(patchset.get("description", ""))
    if old_mc and old_mc in description:
        patchset["description"] = description.replace(old_mc, target)
    args_list = patchset.setdefault("apply", {}).setdefault("args", [])
    if "--patchset-version" not in args_list:
        raise UpstreamError("patchset.json apply.args is missing --patchset-version")
    args_list[args_list.index("--patchset-version") + 1] = new_version
    write_json(root / "patchset.json", patchset)
    update_patch_file(root / "patches" / "client.patch", target, new_version)
    update_patch_file(root / "patches" / "server.patch", target, new_version)
    update_repo_docs(root, old_mc, target, old_version, new_version)
    today = args.today or dt.date.today().isoformat()
    prepend_changelog(
        root, new_version, target, str(new_upstream["version_type"]),
        str(new_upstream["release_time"]), today,
    )
    write_json(root / "upstream.json", new_upstream)

    results: list[dict[str, Any]] | None = None
    errors: list[str] = []
    if not args.no_download:
        download_dir = Path(
            args.download_dir or tempfile.mkdtemp(prefix="sails-upstream-")
        ).resolve()
        try:
            results = verify_jars_and_patches(
                root, new_upstream, meta, download_dir
            )
        except UpstreamError as exc:
            errors.append(str(exc))
    errors.extend(check_consistency(root))
    report = render_report(
        f"Upstream bootstrap report: {new_version}",
        new_upstream, results, errors,
    )
    write_report(args.report, report)
    print(report, end="")
    if errors:
        return 1
    if results and any(item["status"] not in ("PASS", "SKIPPED") for item in results):
        return 2
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--repo-root", default=str(default_repo_root()),
        help="repository root (default: parent of tools/)",
    )
    sub = parser.add_subparsers(dest="command", required=True)

    status = sub.add_parser("status", help="compare baseline with Mojang manifest")
    status.add_argument("--manifest-url")
    status.add_argument("--target", help="check a specific Mojang version id")
    status.add_argument("--format", choices=("text", "json"), default="text")
    status.set_defaults(func=cmd_status)

    check = sub.add_parser("check", help="verify consistency and patch compatibility")
    check.add_argument("--manifest-url")
    check.add_argument("--download-dir")
    check.add_argument("--report")
    check.add_argument("--offline", action="store_true",
                       help="only run local consistency checks")
    check.add_argument("--no-download", action="store_true",
                       help="verify Mojang metadata but skip jar downloads/apply")
    check.set_defaults(func=cmd_check)

    boot = sub.add_parser("bootstrap", help="rebaseline patchset onto a Mojang version")
    boot.add_argument("version")
    boot.add_argument("--manifest-url")
    boot.add_argument("--download-dir")
    boot.add_argument("--report")
    boot.add_argument("--channel", choices=("release", "snapshot"))
    boot.add_argument("--no-download", action="store_true")
    boot.add_argument("--force", action="store_true")
    boot.add_argument("--today", help="override CHANGELOG date (YYYY-MM-DD)")
    boot.set_defaults(func=cmd_bootstrap)
    return parser


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    try:
        return int(args.func(args))
    except UpstreamError as exc:
        print(f"[sails-upstream] error: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
# Git hub@ Star sails Clo ver