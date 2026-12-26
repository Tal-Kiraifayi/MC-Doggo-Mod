#!/usr/bin/env bash
set -euo pipefail

# The NeoForge home supplies the accepted EULA and the 26.3.0.119 server installation.
neo_home=$(realpath "$1")
doggo_jar=$(realpath "$2")
lab=$(mktemp -d)
java_bin="${JAVA_HOME:?Set JAVA_HOME to Java 25}/bin"
fixture=$(cd "$(dirname "$0")/neoforge-import" && pwd)
mkdir -p "$lab/classes" "$lab/mods"
classpath=$(find "$neo_home/libraries" -type f -name '*.jar' -printf '%p:' | sed 's/:$//')
"$java_bin/javac" -nowarn -classpath "$doggo_jar:$classpath" -d "$lab/classes" "$fixture/ImportRecoveryNeoForgeFixture.java"
"$java_bin/jar" cf "$lab/mods/import-fixture.jar" -C "$lab/classes" . -C "$fixture" META-INF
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
cd "$lab"
printf 'Fixture logs: %s\n' "$lab"
status=0
seed_id=""
for boot in 1 2; do
  phase=seed
  [ "$boot" = 2 ] && phase=reload
  IMPORT_FIXTURE_PHASE=$phase timeout 120 "$java_bin/java" -Xms256m -Xmx1g @libraries/net/neoforged/neoforge/26.3.0.119/unix_args.txt nogui \
    < /dev/null > "boot-$boot.log" 2>&1 || status=1
  rg -o 'FIXTURE (PASS|FAIL|END)[^\r\x1b]*' "boot-$boot.log" || status=1
  rg -q 'FIXTURE END 0' "boot-$boot.log" || status=1
  if rg -q 'FIXTURE FAIL' "boot-$boot.log"; then status=1; fi
  id=$(rg -o "FIXTURE PASS $phase [0-9a-f-]{36}" "boot-$boot.log" | rg -o '[0-9a-f-]{36}' | head -n 1 || true)
  if [ -z "$id" ]; then status=1; fi
  if [ "$boot" = 1 ]; then seed_id=$id; elif [ "$id" != "$seed_id" ]; then status=1; fi
  rg -q "Wolf $id: Doggo transfer: .*Recovery data" "boot-$boot.log" || status=1
done
exit "$status"
