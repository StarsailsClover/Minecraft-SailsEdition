#!/usr/bin/env bash
# Builds the Sails Edition Drop 1 content module against Minecraft 26.4.1 (JDK 25).
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$root/.." && pwd)"
client_jar="${SAILS_CLIENT_JAR:-$repo/.devlogs/cache/upstream/26.4.1-client.jar}"
server_jar="${SAILS_SERVER_JAR:-$repo/.devlogs/cache/upstream/26.4.1-server.jar}"
javac_bin="${SAILS_JAVAC:-$(command -v javac || true)}"
[ -f "$client_jar" ] || { echo "Missing Minecraft client jar: $client_jar" >&2; exit 1; }
[ -f "$server_jar" ] || { echo "Missing Minecraft server jar: $server_jar" >&2; exit 1; }
[ -n "$javac_bin" ] || { echo "javac not found; set SAILS_JAVAC" >&2; exit 1; }

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
deps="$work/deps"
mkdir -p "$deps"
(cd "$deps" && jar xf "$server_jar" META-INF/libraries)
mapfile -t lib_jars < <(find "$deps/META-INF/libraries" -name '*.jar' -print)
classpath="$client_jar"
for lib in "${lib_jars[@]}"; do classpath="$classpath:$lib"; done

mkdir -p "$work/classes"
mapfile -t files < <(find "$root/src" -name '*.java' -print)
"$javac_bin" -encoding UTF-8 -cp "$classpath" -d "$work/classes" "${files[@]}"
rm -rf "$root/classes"
cp -R "$work/classes" "$root/classes"
echo "Built $root/classes"