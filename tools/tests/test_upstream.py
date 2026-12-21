#!/usr/bin/env python3
"""Fixture-based unit tests for tools/sails_upstream.py."""

from __future__ import annotations

import contextlib
import hashlib
import io
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import sails_upstream as su  # noqa: E402

# GitHub@StarsailsClover

OLD_MC = "26.4.1"
OLD_VERSION = "26.4.1-sails.2"
NEW_MC = "26.4.2"


def sha1_bytes(data: bytes) -> str:
    return hashlib.sha1(data).hexdigest()


def write_json(path: Path, value: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def make_fixture(root: Path, version_id: str = OLD_MC) -> dict[str, object]:
    root.mkdir(parents=True, exist_ok=True)
    (root / "patches").mkdir()
    (root / "docs").mkdir()
    patchset = {
        "schema": "mdl.patchset/v1",
        "name": "sails-edition",
        "version": OLD_VERSION,
        "mc_version": OLD_MC,
        "description": "Sails Edition - an unofficial patch-based fork of Minecraft: Java Edition 26.4.1",
        "files": [],
        "apply": {
            "command": "java",
            "args": [
                "-jar", "{patchset_dir}/patcher/SailsPatcher.jar",
                "--input", "{input}", "--output", "{output}",
                "--mc-version", "{mc_version}",
                "--patchset-version", OLD_VERSION,
                "--side", "{side}", "--patchset-dir", "{patchset_dir}",
            ],
        },
    }
    write_json(root / "patchset.json", patchset)
    patch_body = (
        "# test fixture\n"
        "spec-version\t3\n"
        f"mc-version\t{OLD_MC}\n"
        f"patchset-version\t{OLD_VERSION}\n"
        "resource-ensure-line\tassets/minecraft/texts/splashes.txt\tSails!\n"
    )
    (root / "patches" / "client.patch").write_text(patch_body, encoding="utf-8")
    (root / "patches" / "server.patch").write_text(patch_body, encoding="utf-8")
    (root / "README.md").write_text(
        f"# Sails\n\n## Status: `{OLD_VERSION}`\n\nMinecraft **{OLD_MC}**\n",
        encoding="utf-8",
    )
    (root / "README_CN.md").write_text(
        f"# Sails\n\n## 当前状态：`{OLD_VERSION}`\n\nMinecraft **{OLD_MC}**\n",
        encoding="utf-8",
    )
    (root / "docs" / "ARCHITECTURE.md").write_text(
        f"# Arch\n\nmc {OLD_MC} version {OLD_VERSION}\n", encoding="utf-8"
    )
    (root / "CHANGELOG.md").write_text(
        "# Changelog\n\n"
        f"## [{OLD_VERSION}] - 2026-12-21\n\n"
        "- Initial fixture.\n",
        encoding="utf-8",
    )
    client_bytes = b"fixture-client-jar"
    server_bytes = b"fixture-server-jar"
    client_path = root / "client.jar"
    server_path = root / "server.jar"
    client_path.write_bytes(client_bytes)
    server_path.write_bytes(server_bytes)
    meta_path = root / f"{version_id}.json"
    meta = {
        "id": version_id,
        "type": "release",
        "releaseTime": "2026-12-20T12:00:00+00:00",
        "downloads": {
            "client": {
                "url": client_path.as_uri(),
                "sha1": sha1_bytes(client_bytes),
                "size": len(client_bytes),
            },
            "server": {
                "url": server_path.as_uri(),
                "sha1": sha1_bytes(server_bytes),
                "size": len(server_bytes),
            },
        },
    }
    write_json(meta_path, meta)
    meta_sha1 = sha1_bytes(meta_path.read_bytes())
    entry = {
        "id": version_id,
        "type": "release",
        "url": meta_path.as_uri(),
        "time": "2026-12-20T12:00:00+00:00",
        "releaseTime": "2026-12-20T12:00:00+00:00",
        "sha1": meta_sha1,
    }
    upstream = su.build_upstream_record(entry, meta, "release")
    write_json(root / "upstream.json", upstream)
    manifest = {
        "latest": {"release": version_id, "snapshot": version_id},
        "versions": [entry],
    }
    manifest_path = root / "version_manifest_v2.json"
    write_json(manifest_path, manifest)
    return {
        "manifest_path": manifest_path,
        "meta_path": meta_path,
        "entry": entry,
        "meta": meta,
        "client_bytes": client_bytes,
    }
# G itHub @StarsailsClo ver


def run_cli(*argv: str) -> tuple[int, str, str]:
    out, err = io.StringIO(), io.StringIO()
    with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
        code = su.main(list(argv))
    return code, out.getvalue(), err.getvalue()


class UpstreamToolTests(unittest.TestCase):
    def test_version_validation(self) -> None:
        su.validate_sails_version("26.4.1-sails.2", "26.4.1")
        su.validate_sails_version("26w45a-sails.1", "26w45a")
        with self.assertRaises(su.UpstreamError):
            su.validate_sails_version("26.4.1-sails.0", "26.4.1")
        with self.assertRaises(su.UpstreamError):
            su.validate_sails_version("26.4.1-sails.02", "26.4.1")
        with self.assertRaises(su.UpstreamError):
            su.validate_sails_version("26.4.2-sails.1", "26.4.1")

    def test_status_up_to_date_then_update(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "repo"
            fx = make_fixture(root)
            code, out, _ = run_cli(
                "--repo-root", str(root), "status", "--format", "json",
                "--manifest-url", str(fx["manifest_path"]),
            )
            self.assertEqual(code, 0)
            payload = json.loads(out)
            self.assertFalse(payload["update_available"])
            self.assertEqual(payload["candidate"]["id"], OLD_MC)

            new_fx = make_fixture(Path(tmp) / "next", version_id=NEW_MC)
            manifest = json.loads(Path(fx["manifest_path"]).read_text())
            new_entry = json.loads(Path(new_fx["manifest_path"]).read_text())["versions"][0]
            manifest["latest"]["release"] = NEW_MC
            manifest["versions"] = [new_entry, manifest["versions"][0]]
            Path(fx["manifest_path"]).write_text(json.dumps(manifest))
            code, out, _ = run_cli(
                "--repo-root", str(root), "status", "--format", "json",
                "--manifest-url", str(fx["manifest_path"]),
            )
            self.assertEqual(code, 10)
            self.assertTrue(json.loads(out)["update_available"])
            code, out, _ = run_cli(
                "--repo-root", str(root), "status", "--format", "json",
                "--manifest-url", str(fx["manifest_path"]), "--target", NEW_MC,
            )
            self.assertEqual(code, 10)
            self.assertEqual(json.loads(out)["candidate"]["id"], NEW_MC)

    def test_check_offline_and_header_mismatch(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "repo"
            make_fixture(root)
            code, out, _ = run_cli(
                "--repo-root", str(root), "check", "--offline"
            )
            self.assertEqual(code, 0, out)
            patch = root / "patches" / "server.patch"
            patch.write_text(
                patch.read_text(encoding="utf-8").replace(
                    f"patchset-version\t{OLD_VERSION}",
                    "patchset-version\t26.4.1-sails.99",
                ),
                encoding="utf-8",
            )
            code, out, _ = run_cli(
                "--repo-root", str(root), "check", "--offline"
            )
            self.assertEqual(code, 1)
            self.assertIn("patchset-version mismatch", out)

    def test_bootstrap_updates_all_version_surfaces(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "repo"
            fixt = make_fixture(root)
            new_root = Path(tmp) / "next"
            new_fx = make_fixture(new_root, version_id=NEW_MC)
            manifest = json.loads(Path(fixt["manifest_path"]).read_text())
            new_entry = json.loads(
                Path(new_fx["manifest_path"]).read_text()
            )["versions"][0]
            manifest["latest"]["release"] = NEW_MC
            manifest["versions"] = [new_entry, manifest["versions"][0]]
            Path(fixt["manifest_path"]).write_text(json.dumps(manifest))

            report = Path(tmp) / "report.md"
            code, out, err = run_cli(
                "--repo-root", str(root), "bootstrap", NEW_MC,
                "--manifest-url", str(fixt["manifest_path"]),
                "--no-download", "--report", str(report),
                "--today", "2026-12-21",
            )
            self.assertEqual(code, 0, out + err)
            patchset = json.loads((root / "patchset.json").read_text())
            self.assertEqual(patchset["version"], f"{NEW_MC}-sails.1")
            self.assertEqual(patchset["mc_version"], NEW_MC)
            self.assertIn(f"{NEW_MC}-sails.1", patchset["apply"]["args"])
            self.assertIn(NEW_MC, patchset["description"])
            for side in ("client", "server"):
                headers = su.parse_patch_headers(
                    root / "patches" / f"{side}.patch"
                )
                self.assertEqual(headers["mc-version"], NEW_MC)
                self.assertEqual(
                    headers["patchset-version"], f"{NEW_MC}-sails.1"
                )
            self.assertIn(
                f"## Status: `{NEW_MC}-sails.1`",
                (root / "README.md").read_text(encoding="utf-8"),
            )
            self.assertIn(
                "当前状态：`26.4.2-sails.1`",
                (root / "README_CN.md").read_text(encoding="utf-8"),
            )
            self.assertIn(
                NEW_MC,
                (root / "docs" / "ARCHITECTURE.md").read_text(encoding="utf-8"),
            )
            changelog = (root / "CHANGELOG.md").read_text(encoding="utf-8")
            self.assertIn(f"## [{NEW_MC}-sails.1] - 2026-12-21", changelog)
            self.assertIn(f"## [{OLD_VERSION}]", changelog)
            upstream = json.loads((root / "upstream.json").read_text())
            self.assertEqual(upstream["mc_version"], NEW_MC)
            self.assertEqual(
                upstream["downloads"]["client"]["sha1"],
                sha1_bytes(new_fx["client_bytes"]),
            )
            self.assertTrue(report.exists())
            code, out, _ = run_cli(
                "--repo-root", str(root), "check", "--offline"
            )
            self.assertEqual(code, 0, out)
            code, out, err = run_cli(
                "--repo-root", str(root), "bootstrap", NEW_MC,
                "--manifest-url", str(fixt["manifest_path"]),
                "--no-download",
            )
            self.assertEqual(code, 1)
            self.assertIn("already on baseline", err)
# G itHu b@ StarsailsClo ver

    def test_check_download_integrity_failure(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "repo"
            fx = make_fixture(root)
            meta = dict(fx["meta"])
            meta["downloads"] = json.loads(json.dumps(meta["downloads"]))
            meta["downloads"]["client"]["sha1"] = "0" * 40
            meta_path = Path(fx["meta_path"])
            write_json(meta_path, meta)
            entry = dict(fx["entry"])
            entry["sha1"] = sha1_bytes(meta_path.read_bytes())
            manifest = {
                "latest": {"release": OLD_MC, "snapshot": OLD_MC},
                "versions": [entry],
            }
            manifest_path = Path(fx["manifest_path"])
            write_json(manifest_path, manifest)
            upstream = su.build_upstream_record(entry, meta, "release")
            write_json(root / "upstream.json", upstream)
            report = Path(tmp) / "check-report.md"
            code, out, _ = run_cli(
                "--repo-root", str(root), "check",
                "--manifest-url", str(manifest_path),
                "--download-dir", str(Path(tmp) / "jars"),
                "--report", str(report),
            )
            self.assertEqual(code, 2, out)
            self.assertIn("DOWNLOAD_FAILED", out)
            self.assertIn("DOWNLOAD_FAILED", report.read_text(encoding="utf-8"))

    def test_header_after_operation_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            patch = Path(tmp) / "bad.patch"
            patch.write_text(
                "spec-version\t3\n"
                "resource-ensure-line\ta\tb\n"
                "mc-version\t26.4.1\n"
                "patchset-version\t26.4.1-sails.2\n",
                encoding="utf-8",
            )
            with self.assertRaises(su.UpstreamError):
                su.parse_patch_headers(patch)

    def test_mapping_descriptors_are_recorded_and_passed_to_patcher(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "repo"
            fx = make_fixture(root)
            meta = json.loads(json.dumps(fx["meta"]))
            mapping_files = {}
            for side in ("client", "server"):
                mapping_bytes = f"{side} mapping fixture\n".encode("utf-8")
                mapping_path = root / f"{side}-mappings.txt"
                mapping_path.write_bytes(mapping_bytes)
                mapping_files[side] = mapping_bytes
                meta["downloads"][f"{side}_mappings"] = {
                    "url": mapping_path.as_uri(),
                    "sha1": sha1_bytes(mapping_bytes),
                    "size": len(mapping_bytes),
                }
            meta_path = Path(fx["meta_path"])
            write_json(meta_path, meta)
            entry = dict(fx["entry"])
            entry["sha1"] = sha1_bytes(meta_path.read_bytes())
            manifest = json.loads(Path(fx["manifest_path"]).read_text())
            manifest["versions"] = [entry]
            write_json(Path(fx["manifest_path"]), manifest)
            upstream = su.build_upstream_record(entry, meta, "release")
            write_json(root / "upstream.json", upstream)
            self.assertIn("mappings", upstream)
            self.assertEqual(upstream["mappings"]["client"]["size"],
                             len(mapping_files["client"]))
            code, out, _ = run_cli(
                "--repo-root", str(root), "check", "--offline"
            )
            self.assertEqual(code, 0, out)

            seen: dict[str, str] = {}
            original = su.run_patcher

            def fake_run_patcher(root_arg, side, input_jar, output_jar,
                                 mc_version, version, mappings=None):
                self.assertIsNotNone(mappings)
                seen[side] = Path(mappings).read_text(encoding="utf-8")
                self.assertEqual(Path(mappings).name,
                                 f"{OLD_MC}-{side}-mappings.txt")
                output_jar.write_bytes(b"patched-" + side.encode())
                return 0, "ok"

            su.run_patcher = fake_run_patcher
            try:
                results = su.verify_jars_and_patches(
                    root, upstream, meta, Path(tmp) / "downloads"
                )
            finally:
                su.run_patcher = original
            self.assertEqual([item["status"] for item in results],
                             ["PASS", "PASS"])
            for side in ("client", "server"):
                self.assertEqual(seen[side],
                                 mapping_files[side].decode("utf-8"))

            bad_meta = json.loads(json.dumps(meta))
            bad_meta["downloads"]["client_mappings"]["sha1"] = "not-a-sha1"
            with self.assertRaises(su.UpstreamError):
                su.build_upstream_record(entry, bad_meta, "release")


if __name__ == "__main__":
    unittest.main()
# Git hub@ Star sails Clo ver