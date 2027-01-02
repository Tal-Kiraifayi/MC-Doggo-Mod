#!/usr/bin/env bash
set -euo pipefail

# Usage: run-load.sh <paper|neoforge> <with|without> <result file> <server home> [Doggo JAR]
# One start with 1,000 owned wolves: "with" loads the Doggo JAR and gives each wolf a profile, "without" has neither.
# The home is what server-checks.yml's install steps make (NeoForge: NEOFORGE_VERSION). The result file holds only the
# game's own `/tick query` (Minecraft 1.20.3+: average, P50, P95, P99 of the last 100 ticks) and the wolf count.
platform=$1 variant=$2 result=$(realpath -m "$3") home=$(realpath "$4")
java_bin="${JAVA_HOME:?Set JAVA_HOME to Java 25}/bin"
here=$(cd "$(dirname "$0")" && pwd)
breeds="$here/../../../core/src/main/resources/dev/dogbreeds/core/breeds.tsv"
settle=${SETTLE_SECONDS:-45} queries=${QUERIES:-4} gap=${GAP_SECONDS:-6}   # the sample is 100 ticks = 5 s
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

start_command() {
  if [ "$platform" = paper ]; then
    mkdir plugins
    for dir in cache libraries versions; do ln -s "$home/$dir" "$dir"; done
    [ "$variant" = with ] && cp "$(realpath "$5")" plugins/
    echo "$java_bin/java -Xms1g -Xmx2g -jar $home/paper.jar nogui"
  else
    mkdir mods
    ln -s "$home/libraries" libraries
    [ "$variant" = with ] && cp "$(realpath "$5")" mods/
    echo "$java_bin/java -Xms1g -Xmx2g @libraries/net/neoforged/neoforge/${NEOFORGE_VERSION:?}/unix_args.txt nogui"
  fi
}

wait_for_log() {  # <text> <seconds>
  for _ in $(seq "$2"); do grep -qF "$1" server.log && return 0; sleep 1; done
  echo "Timed out waiting for: $1"; return 1
}

command=$(start_command "$@")
mkfifo console
$command < console > server.log 2>&1 &
exec 3> console
wait_for_log 'Done (' 240
profile_kind=plain; [ "$variant" = with ] && profile_kind=$platform
python3 "$here/make_dogs.py" "$breeds" "$profile_kind" 1000 >&3
sleep "$settle"
echo 'execute in minecraft:overworld if entity @e[type=minecraft:wolf]' >&3
for _ in $(seq "$queries"); do echo 'tick query' >&3; sleep "$gap"; done
echo stop >&3
wait
grep -E 'Test passed[.,] [Cc]ount:|Percentiles:|Average time per tick' server.log > "$result" || true
echo "$platform $variant: $(grep -c Percentiles: "$result") samples in $result"
