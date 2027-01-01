#!/usr/bin/env bash
set -euo pipefail

# Starts a disposable Paper 26.4.1 server twice, with no player, and checks the unusable-profile warning.
# Usage: run-unusable-paper.sh <paper-jar> <paper-home> <doggo-paper-jar>
# The Paper home supplies the accepted EULA and unpacked libraries/versions, as for run-paper.sh.
paper_jar=$(realpath "$1")
paper_home=$(realpath "$2")
doggo_jar=$(realpath "$3")
here=$(cd "$(dirname "$0")" && pwd)
lab=$(mktemp -d)
java_bin="${JAVA_HOME:?Set JAVA_HOME to Java 25}/bin"
fixture="$here/paper-unusable"
mkdir -p "$lab/classes" "$lab/plugins"
classpath=$(find "$paper_home/versions" "$paper_home/libraries" -type f -name '*.jar' -printf '%p:' | sed 's/:$//')
"$java_bin/javac" -nowarn -classpath "$classpath" -d "$lab/classes" "$fixture/UnusableProfilePaperFixture.java"
"$java_bin/jar" cf "$lab/plugins/fixture.jar" -C "$lab/classes" . -C "$fixture" plugin.yml
cp "$doggo_jar" "$lab/plugins/"
cp "$paper_home/eula.txt" "$lab/"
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
for boot in 1 2; do
  timeout 100 "$java_bin/java" -Xms256m -Xmx768m -jar "$paper_jar" nogui < /dev/null > "boot-$boot.log" 2>&1 || status=1
  grep -oE 'FIXTURE (PASS|FAIL|END)[^[:cntrl:]]*' "boot-$boot.log" || status=1
done
bash "$here/check-unusable-log.sh" unusable-ids.txt boot-1.log boot-2.log || status=1
exit "$status"
