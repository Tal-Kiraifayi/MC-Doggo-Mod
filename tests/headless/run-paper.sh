#!/usr/bin/env bash
set -euo pipefail

# Run against a disposable Paper 26.4.1 server with Java 25 already set up.
# The Paper home supplies the accepted EULA and unpacked libraries/versions.
paper_jar=$(realpath "$1")
paper_home=$(realpath "$2")
doggo_jar=$(realpath "$3")
lab=$(mktemp -d)
java_bin="${JAVA_HOME:?Set JAVA_HOME to Java 25}/bin"
fixture=$(cd "$(dirname "$0")/paper" && pwd)
screen=$(cd "$(dirname "$0")/bring-it-screen" && pwd)
dog_tag=$(cd "$(dirname "$0")/dog-tag" && pwd)
perks=$(cd "$(dirname "$0")/perks" && pwd)
lifecycle=$(cd "$(dirname "$0")/lifecycle" && pwd)
check_log=$(cd "$(dirname "$0")" && pwd)/check-fixture-log.sh
own_errors=$(cd "$(dirname "$0")" && pwd)/check-own-errors.sh
# The names of the checks the fixture reports in each boot are in expected-checks/. A new check is added there.
expected=$(cd "$(dirname "$0")/expected-checks" && pwd)
mkdir -p "$lab/classes" "$lab/plugins"
classpath=$(find "$paper_home/versions" "$paper_home/libraries" -type f -name '*.jar' -printf '%p:' | sed 's/:$//')
"$java_bin/javac" -nowarn -classpath "$classpath" -d "$lab/classes" "$fixture"/*.java \
  "$screen"/*.java "$dog_tag"/*.java "$perks"/*.java "$lifecycle"/*.java
"$java_bin/jar" cf "$lab/plugins/fixture.jar" -C "$lab/classes" . -C "$fixture" plugin.yml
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
for boot in 1 2; do
  timeout 240 "$java_bin/java" -Xms256m -Xmx768m -jar "$paper_jar" nogui < /dev/null > "boot-$boot.log" 2>&1 || status=1
  bash "$check_log" "boot-$boot.log" "$expected/paper-boot$boot.txt" || status=1
  bash "$own_errors" "boot-$boot.log" || status=1
done
exit "$status"
