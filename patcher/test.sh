#!/usr/bin/env bash
# Compiles and runs the SailsPatcher self-tests (requires JDK 17+).
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
classes="$work/classes"
mkdir -p "$classes"

mapfile -t files < <(find "$root/src" "$root/test" -name '*.java' -print)
if [ "${#files[@]}" -eq 0 ]; then
  echo "No Java sources found under $root/src or $root/test" >&2
  exit 1
fi

javac --release 17 -encoding UTF-8 -d "$classes" "${files[@]}"
java -cp "$classes" dev.sails.patcher.SailsPatcherSelfTest