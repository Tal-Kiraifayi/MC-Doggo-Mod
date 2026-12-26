#!/usr/bin/env bash
set -euo pipefail

# Run against a disposable Paper 26.3 server with Java 25 already set up.
# The Paper home supplies the accepted EULA and unpacked libraries/versions.
paper_jar=$(realpath "$1")
paper_home=$(realpath "$2")
doggo_jar=$(realpath "$3")
lab=$(mktemp -d)
java_bin="${JAVA_HOME:?Set JAVA_HOME to Java 25}/bin"
fixture=$(cd "$(dirname "$0")/paper-import" && pwd)
mkdir -p "$lab/classes" "$lab/plugins"
classpath=$(find "$paper_home/versions" "$paper_home/libraries" -type f -name '*.jar' -printf '%p:' | sed 's/:$//')
"$java_bin/javac" -nowarn -classpath "$classpath" -d "$lab/classes" "$fixture/ImportRecoveryPaperFixture.java"
"$java_bin/jar" cf "$lab/plugins/import-fixture.jar" -C "$lab/classes" . -C "$fixture" plugin.yml
cp "$doggo_jar" "$lab/plugins/"
cp "$paper_home/eula.txt" "$lab/"
mkdir -p "$lab/config"
sed 's/delay-chunk-unloads-by: .*/delay-chunk-unloads-by: 0s/'   "$paper_home/config/paper-world-defaults.yml" > "$lab/config/paper-world-defaults.yml"

for dir in cache libraries versions; do ln -s "$paper_home/$dir" "$lab/$dir"; done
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
  IMPORT_FIXTURE_PHASE=$phase timeout 100 "$java_bin/java" -Xms256m -Xmx768m -jar "$paper_jar" nogui < /dev/null > "boot-$boot.log" 2>&1 || status=1
  rg -o 'FIXTURE (PASS|FAIL|END)[^\r\x1b]*' "boot-$boot.log" || status=1
  rg -q 'FIXTURE END 0' "boot-$boot.log" || status=1
  if rg -q 'FIXTURE FAIL' "boot-$boot.log"; then status=1; fi
  id=$(rg -o "FIXTURE PASS $phase [0-9a-f-]{36}" "boot-$boot.log" | rg -o '[0-9a-f-]{36}' | head -n 1 || true)
  if [ -z "$id" ]; then status=1; fi
  if [ "$boot" = 1 ]; then seed_id=$id; elif [ "$id" != "$seed_id" ]; then status=1; fi
  rg -q "Wolf $id: Doggo transfer: .*Recovery data" "boot-$boot.log" || status=1
done
exit "$status"
