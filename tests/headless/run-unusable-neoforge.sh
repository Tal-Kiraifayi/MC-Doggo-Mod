#!/usr/bin/env bash
set -euo pipefail

# Starts a disposable NeoForge server (NEOFORGE_VERSION) twice, with no player, and checks the unusable-profile warning.
# Usage: run-unusable-neoforge.sh <neoforge-home> <doggo-neoforge-jar>
# The NeoForge home supplies the accepted EULA and the server installation, as for run-neoforge.sh.
neo_home=$(realpath "$1")
doggo_jar=$(realpath "$2")
here=$(cd "$(dirname "$0")" && pwd)
lab=$(mktemp -d)
java_bin="${JAVA_HOME:?Set JAVA_HOME to Java 25}/bin"
fixture="$here/neoforge-unusable"
mkdir -p "$lab/classes" "$lab/mods"
classpath=$(find "$neo_home/libraries" -type f -name '*.jar' -printf '%p:' | sed 's/:$//')
"$java_bin/javac" -nowarn -classpath "$doggo_jar:$classpath" -d "$lab/classes" "$fixture/UnusableProfileNeoForgeFixture.java"
"$java_bin/jar" cf "$lab/mods/fixture.jar" -C "$lab/classes" . -C "$fixture" META-INF
cp "$doggo_jar" "$lab/mods/"
cp "$neo_home/eula.txt" "$lab/"
ln -s "$neo_home/libraries" "$lab/libraries"
cat > "$lab/server.properties" <<'PROPS'
server-ip=127.0.0.1
server-port=0
online-mode=false
view-distance=3
simulation-distance=3
PROPS
args_file="$neo_home/libraries/net/neoforged/neoforge/${NEOFORGE_VERSION:?Set NEOFORGE_VERSION to the installed version}/unix_args.txt"
test -s "$args_file" || { echo "No NeoForge $NEOFORGE_VERSION installation in $neo_home"; exit 1; }
cd "$lab"
printf 'Fixture logs: %s\n' "$lab"
status=0
for boot in 1 2; do
  timeout 120 "$java_bin/java" -Xms256m -Xmx1g @"$args_file" nogui \
    < /dev/null > "boot-$boot.log" 2>&1 || status=1
  grep -oE 'FIXTURE (PASS|FAIL|END)[^[:cntrl:]]*' "boot-$boot.log" || status=1
done
bash "$here/check-unusable-log.sh" unusable-ids.txt boot-1.log boot-2.log || status=1
exit "$status"
