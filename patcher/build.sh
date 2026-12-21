#!/usr/bin/env bash
# Builds patcher/SailsPatcher.jar from source plus the vendored ASM jars.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
out="$root/SailsPatcher.jar"
libs="$root/libs"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
classes="$work/classes"
mkdir -p "$classes"

mapfile -t files < <(find "$root/src" -name '*.java' -print)
if [ "${#files[@]}" -eq 0 ]; then
  echo "No Java sources found under $root/src" >&2
  exit 1
fi
shopt -s nullglob
lib_jars=("$libs"/*.jar)
shopt -u nullglob
if [ "${#lib_jars[@]}" -eq 0 ]; then
  echo "No dependency jars found under $libs" >&2
  exit 1
fi

javac --release 17 -encoding UTF-8 -cp "$libs/*" -d "$classes" "${files[@]}"

# Shade ASM into the patcher jar so java -jar SailsPatcher.jar stays self-contained.
for lib in "${lib_jars[@]}"; do
  (cd "$classes" && unzip -q -o "$lib" -x 'META-INF/*' 'module-info.class' '*/module-info.class')
done

mkdir -p "$classes/META-INF"
cp "$libs/ASM-LICENSE.txt" "$classes/META-INF/ASM-LICENSE.txt"
jar --create --file "$work/SailsPatcher.jar" --main-class dev.sails.patcher.SailsPatcher -C "$classes" .
# Truncate in place so the build also works on filesystems that restrict unlink.
cat "$work/SailsPatcher.jar" > "$out"
echo "Built $out"