#!/usr/bin/env bash
set -euo pipefail

# The NeoForge home supplies the accepted EULA and the server installation of NEOFORGE_VERSION.
version="${NEOFORGE_VERSION:-26.4.1.9-beta}"
neo_home=$(realpath "$1")
doggo_jar=$(realpath "$2")
lab=$(mktemp -d)
java_bin="${JAVA_HOME:?Set JAVA_HOME to Java 25}/bin"
fixture=$(cd "$(dirname "$0")/neoforge" && pwd)
screen=$(cd "$(dirname "$0")/bring-it-screen" && pwd)
dog_tag=$(cd "$(dirname "$0")/dog-tag" && pwd)
perks=$(cd "$(dirname "$0")/perks" && pwd)
lifecycle=$(cd "$(dirname "$0")/lifecycle" && pwd)
check_log=$(cd "$(dirname "$0")" && pwd)/check-fixture-log.sh
own_errors=$(cd "$(dirname "$0")" && pwd)/check-own-errors.sh
# The names of the checks the fixture reports in each boot are in expected-checks/. A new check is added there.
expected=$(cd "$(dirname "$0")/expected-checks" && pwd)
mkdir -p "$lab/classes" "$lab/mods"
classpath=$(find "$neo_home/libraries" -type f -name '*.jar' -printf '%p:' | sed 's/:$//')
"$java_bin/javac" -nowarn -classpath "$doggo_jar:$classpath" -d "$lab/classes" "$fixture/BringItNeoForgeFixture.java" \
  "$screen"/*.java "$dog_tag"/*.java "$perks"/*.java "$lifecycle"/*.java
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
cd "$lab"
printf 'Fixture logs: %s\n' "$lab"
status=0
for boot in 1 2; do
  timeout 240 "$java_bin/java" -Xms256m -Xmx1g @libraries/net/neoforged/neoforge/$version/unix_args.txt nogui \
    < /dev/null > "boot-$boot.log" 2>&1 || status=1
  bash "$check_log" "boot-$boot.log" "$expected/neoforge-boot$boot.txt" || status=1
  bash "$own_errors" "boot-$boot.log" || status=1
done
exit "$status"
