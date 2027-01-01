#!/usr/bin/env bash
set -euo pipefail

# Run against a disposable Paper 26.4.1 server with Java 25 already set up.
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
if [ -f "$paper_home/config/paper-world-defaults.yml" ]; then
  sed 's/delay-chunk-unloads-by: .*/delay-chunk-unloads-by: 0s/' "$paper_home/config/paper-world-defaults.yml" > "$lab/config/paper-world-defaults.yml"
else
  # A home that was only unpacked (never started) has no default config yet.
  printf 'chunks:\n  delay-chunk-unloads-by: 0s\n' > "$lab/config/paper-world-defaults.yml"
fi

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
  grep -oE 'FIXTURE (PASS|FAIL|END)[^[:cntrl:]]*' "boot-$boot.log" || status=1
  grep -q 'FIXTURE END 0' "boot-$boot.log" || status=1
  if grep -q 'FIXTURE FAIL' "boot-$boot.log"; then status=1; fi
  # The precondition: the wolf is tame in this boot. Without that line a wild wolf could pass every check.
  grep -q 'FIXTURE PASS Paper fixture wolf is tame' "boot-$boot.log" || { echo "NO PRECONDITION LINE in boot $boot"; status=1; }
  id=$(grep -oE "FIXTURE PASS $phase [0-9a-f-]{36}" "boot-$boot.log" | grep -oE '[0-9a-f-]{36}' | head -n 1 || true)
  if [ -z "$id" ]; then status=1; fi
  if [ "$boot" = 1 ]; then seed_id=$id; elif [ "$id" != "$seed_id" ]; then status=1; fi
  grep -qE "Wolf $id: Doggo transfer: .*Recovery data" "boot-$boot.log" || status=1
done
exit "$status"
