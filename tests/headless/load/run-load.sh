#!/usr/bin/env bash
set -euo pipefail

# Usage: run-load.sh <paper|neoforge> <without|natural|looks> <result file> <server home> [Doggo JAR]
# One start with 1,000 owned wolves and a stand-in owner online (fixture/). "without" has no Doggo and no profiles;
# "natural" and "looks" load the JAR and give profiles (see make_dogs.py). The home is what tests/headless/install-server.sh
# makes. The result file holds the game's own `/tick query` (Minecraft 1.20.3+: average, P50, P95, P99 of the last 100
# ticks) and the counts. The run FAILS unless the log proves what was measured: Doggo loaded exactly when it should, the
# owner online, 1,000 wolves before and after, an unowned wolf walking (the world ticks), and the owner regenerating
# (a Cuddle Buddy looked) when Doggo is there.
platform=$1 variant=$2 result=$(realpath -m "$3") home=$(realpath "$4")
jar=""; [ "$variant" = without ] || jar=$(realpath "${5:?A variant with Doggo needs its JAR}")
[ -z "$jar" ] || [ -s "$jar" ] || { echo "Doggo JAR missing: $jar"; exit 1; }
java_bin="${JAVA_HOME:?Set JAVA_HOME to Java 25}/bin"
here=$(cd "$(dirname "$0")" && pwd)
breeds="$here/../../../core/src/main/resources/dev/dogbreeds/core/breeds.tsv"
nf=${NEOFORGE_VERSION:-$(jq -er '.targets[.activeTarget].neoforge.version' "$here/../../../verified-versions.json")}
settle=${SETTLE_SECONDS:-45} queries=${QUERIES:-4} gap=${GAP_SECONDS:-6}   # a sample is 100 ticks = 5 s
lab=$(mktemp -d)
cd "$lab"
cp "$home/eula.txt" .
cat > server.properties <<'PROPS'
server-ip=127.0.0.1
server-port=0
online-mode=false
level-type=minecraft\:flat
level-seed=20270101
generate-structures=false
spawn-monsters=false
view-distance=3
simulation-distance=3
pause-when-empty-seconds=-1
PROPS

prepare_paper() {
  mkdir plugins
  for dir in cache libraries versions; do ln -s "$home/$dir" "$dir"; done
  # Paper ticks animals only near a player. The same wide range for every variant puts all dogs in range.
  printf 'config-version: 12\nworld-settings:\n  default:\n    entity-activation-range:\n      animals: 128\n' > spigot.yml
  classpath=$(find "$home/versions" "$home/libraries" -type f -name '*.jar' -printf '%p:' | sed 's/:$//')
  fixture_dir=plugins
  server_command=("$java_bin/java" -Xms1g -Xmx2g -jar "$home/paper.jar" nogui)
}

prepare_neoforge() {
  mkdir mods
  ln -s "$home/libraries" libraries
  classpath=$(find "$home/libraries" -type f -name '*.jar' -printf '%p:' | sed 's/:$//')
  fixture_dir=mods
  server_command=("$java_bin/java" -Xms1g -Xmx2g "@libraries/net/neoforged/neoforge/$nf/unix_args.txt" nogui)
}

build_fixture() {
  mkdir classes
  local entry=LoadPaperFixture; [ "$platform" = paper ] || entry=LoadNeoForgeFixture
  "$java_bin/javac" -nowarn -classpath "$classpath" -d classes "$here/fixture/LoadOwner.java" "$here/fixture/$entry.java"
  "$java_bin/jar" cf "$fixture_dir/fixture.jar" -C classes . -C "$here/fixture" "$1"
  [ -z "$jar" ] || cp "$jar" "$fixture_dir/"
}

wait_for_log() {  # <text> <seconds>
  for _ in $(seq "$2"); do grep -qF "$1" server.log && return 0; sleep 1; done
  echo "Timed out waiting for: $1"; return 1
}

fail() { echo "NOT MEASURED, $platform $variant: $1"; exit 1; }

prove() {
  local doggo='MCDoggoMod|mc_doggo_mod'
  [ "$variant" = without ] && { ! grep -qE "$doggo" server.log || fail "Doggo loaded in the run without it"; }
  [ "$variant" = without ] || grep -qE "$doggo" server.log || fail "Doggo did not load"
  grep -qF 'LOADFIXTURE owner online' server.log || fail "the owner did not come online"
  [ "$(grep -oE 'Test passed[.,] [Cc]ount: [0-9]+' server.log | grep -oE '[0-9]+$' | paste -sd' ')" = "1000 1 1000" ] \
    || fail "the counts of wolves, owner and wolves are not 1000 1 1000"
  [ "$(grep -E 'entity data: \[-?[0-9.]+d,' server.log | sort -u | wc -l)" -ge 2 ] || fail "the walking wolf did not move, so the world did not tick"
  [ "$platform" = paper ] || [ "$(grep -c 'LOADFIXTURE whole-tick Percentiles:' server.log)" -ge "$queries" ] \
    || fail "the fixture timed fewer than $queries whole ticks"
  local healed; healed=$(grep -c 'minecraft:regeneration' server.log || true)
  if [ "$variant" = without ]; then [ "$healed" = 0 ] || fail "the owner regenerates without Doggo"
  else [ "$healed" -gt 0 ] || fail "no Cuddle Buddy looked: the owner never regenerated"; fi
}

"prepare_$platform"
build_fixture "$([ "$platform" = paper ] && echo plugin.yml || echo META-INF)"
mkfifo console
"${server_command[@]}" < console > server.log 2>&1 &
exec 3> console
wait_for_log 'Done (' 240
wait_for_log 'LOADFIXTURE owner online' 60
python3 "$here/make_dogs.py" "$breeds" "$variant" "$platform" 1000 >&3
sleep "$settle"
echo 'execute in minecraft:overworld if entity @e[type=minecraft:wolf,tag=!walker]' >&3
echo 'execute in minecraft:overworld if entity @a' >&3
echo 'data get entity @e[type=minecraft:wolf,tag=walker,limit=1] Pos' >&3
for _ in $(seq "$queries"); do echo 'tick query' >&3; sleep "$gap"; done
echo 'data get entity @e[type=minecraft:wolf,tag=walker,limit=1] Pos' >&3
echo 'data get entity @p active_effects' >&3
echo 'execute in minecraft:overworld if entity @e[type=minecraft:wolf,tag=!walker]' >&3
sleep 2
echo stop >&3
wait
prove
if [ "$platform" = paper ]; then
  grep -E 'Test passed[.,] [Cc]ount:|Percentiles:|Average time per tick' server.log > "$result"
else
  # NeoForge stores the time of `/tick query` before its Post event, where Doggo works: take the fixture's whole-tick samples.
  { grep -E 'Test passed[.,] [Cc]ount:' server.log; grep 'LOADFIXTURE whole-tick Percentiles:' server.log | tail -n "$queries" \
      | sed 's/^.*whole-tick //'; } > "$result"
fi
echo "$platform $variant: $(grep -c Percentiles: "$result") samples in $result"
