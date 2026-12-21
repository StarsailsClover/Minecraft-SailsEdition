#!/usr/bin/env bash
# Builds patcher/SailsPatcher.jar from source (requires JDK 17+).
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
out="$root/SailsPatcher.jar"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
classes="$work/classes"
mkdir -p "$classes"

mapfile -t files < <(find "$root/src" -name '*.java' -print)
if [ "${#files[@]}" -eq 0 ]; then
  echo "No Java sources found under $root/src" >&2
  exit 1
fi

javac --release 17 -encoding UTF-8 -d "$classes" "${files[@]}"
jar --create --file "$work/SailsPatcher.jar" --main-class dev.sails.patcher.SailsPatcher -C "$classes" .
# Truncate in place so the build also works on filesystems that restrict unlink.
cat "$work/SailsPatcher.jar" > "$out"
echo "Built $out"