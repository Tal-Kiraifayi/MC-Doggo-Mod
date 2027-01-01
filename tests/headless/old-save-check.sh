#!/usr/bin/env bash
set -uo pipefail
# Opens the old save (from old-save-make.sh) on NeoForge 26.4.1 with today's JAR, twice, and checks it.
# Usage: old-save-check.sh <neoforge-26.4.1-home> <doggo-jar> <made-dir> <label>   (JAVA_25 = a Java 25 binary)
home=$(realpath "$1"); jar=$(realpath "$2"); made=$(realpath "$3"); label=$4
here=$(cd "$(dirname "$0")" && pwd); . "$here/old-save-lib.sh"
ver=${NEOFORGE_VERSION:?Set NEOFORGE_VERSION}
logdir="$PWD/old-save-logs-$label"
if [ -e "$logdir" ] || [ -L "$logdir" ]; then echo "CHECK REFUSED: $logdir already exists; nothing was changed."; exit 2; fi
mkdir "$logdir" || exit 2
lab=$(mktemp -d) || { echo "CHECK FAIL: mktemp could not make a work folder."; exit 1; }
mkdir -p "$lab/mods"; cp "$jar" "$lab/mods/"; cp "$home/eula.txt" "$lab/"
ln -s "$home/libraries" "$lab/libraries"; cp -r "$made/world" "$lab/world"
printf 'server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nmax-tick-time=-1\npause-when-empty-seconds=-1\n' > "$lab/server.properties"
status=0
trap 'rc=$?; server_cleanup; exit "$rc"' EXIT; trap 'exit 143' TERM INT
ok() { echo "CHECK PASS $1"; }
bad() { echo "CHECK FAIL $1"; status=1; }
same() { [ "$2" = "$3" ] && [ -n "$3" ] && ok "$1" || bad "$1 (got '$2', want '$3')"; }
exp() { cat "$made/expected/$1"; }
uuid=$(exp Bad.uuid | tr -d '[I; ]' | tr ',' ' ' | { read -r a b c d; printf '%08x-%04x-%04x-%04x-%04x%08x' $((a&0xffffffff)) $(((b>>16)&0xffff)) $((b&0xffff)) $(((c>>16)&0xffff)) $((c&0xffff)) $((d&0xffffffff)); })
gone=$(exp Good.uuid | tr -d '[I; ]' | tr ',' ' ' | { read -r a b c d; printf '%08x-%04x-%04x-%04x-%04x%08x' $((a&0xffffffff)) $(((b>>16)&0xffff)) $((b&0xffff)) $(((c>>16)&0xffff)) $((c&0xffff)) $((d&0xffffffff)); })
for start in 1 2; do
  server_start "${JAVA_25:?Set JAVA_25}" "$lab" @libraries/net/neoforged/neoforge/$ver/unix_args.txt
  before=$status
  wait_log 'Done (' "${DONE_TIMEOUT:-240}" || { bad "start $start: the server did not come up"; fail_log; keep_log "start-$start" "$logdir"; server_stop || true; continue; }   # already failed above
  keep_loaded
  wait_wolves 40 || bad "start $start: the wolves were not found"
  for who in Good Bad; do
    ask "$who-exists" "data get entity $(wolf $who) UUID"
    ask "$who-profile" "data get entity $(wolf $who) \"neoforge:attachments\".\"mc_doggo_mod:profile\".value"
    ask "$who-owner" "data get entity $(wolf $who) Owner"
    ask "$who-variant" "data get entity $(wolf $who) variant"
    ask "$who-collar" "data get entity $(wolf $who) CollarColor"
    ask "$who-name" "data get entity $(wolf $who) CustomName"
  done
  server_stop || bad "start $start: the server did not stop cleanly"
  cp "$LOG" "$lab/start-$start.log"; keep_log "start-$start" "$logdir"
  same "start $start: good wolf keeps its exact profile" "$(grab Good-profile)" "$(exp Good.profile)"
  same "start $start: good wolf keeps its owner" "$(grab Good-owner)" "$(exp Good.owner)"
  same "start $start: good wolf keeps its coat" "$(grab Good-variant)" "$(exp Good.variant)"
  same "start $start: good wolf keeps its collar colour" "$(grab Good-collar)" "$(exp Good.collar)"
  # CustomName is JSON text ('"X"') on 1.21.1 and plain text ("X") on 26.3: Minecraft's own conversion, so the bare text is compared.
  same "start $start: good wolf keeps its name" "$(grab Good-name | bare)" "$(exp Good.name | bare)"
  [ "$(grab Good-exists)" = "$(exp Good.uuid)" ] && ok "start $start: good wolf exists" || bad "start $start: good wolf missing"
  same "start $start: bad wolf keeps its owner" "$(grab Bad-owner)" "$(exp Bad.owner)"
  same "start $start: bad wolf keeps its coat" "$(grab Bad-variant)" "$(exp Bad.variant)"
  same "start $start: bad wolf keeps its collar colour" "$(grab Bad-collar)" "$(exp Bad.collar)"
  same "start $start: bad wolf keeps its name" "$(grab Bad-name | bare)" "$(exp Bad.name | bare)"
  [ "$(grab Bad-exists)" = "$(exp Bad.uuid)" ] && ok "start $start: bad wolf exists" || bad "start $start: bad wolf missing"
  same "start $start: bad wolf keeps its original string in the new shape" "$(grab Bad-profile)" "$(exp Bad.profile)"
  n=$(grep -c "Wolf $uuid: Unusable Doggo profile (stored value retained): Unknown dog profile format" "$lab/start-$start.log")
  [ "$n" = 1 ] && ok "start $start: exactly one reporter warning for the bad wolf" || bad "start $start: reporter warning count $n, want 1"
  m=$(grep -c "$uuid.*mc_doggo_mod:profile.*Unknown dog profile format" "$lab/start-$start.log")
  want=0; [ "$start" = 1 ] && want=1
  [ "$m" = "$want" ] && ok "start $start: migration warning count $m" || bad "start $start: migration warning count $m, want $want"
  [ "$(grep -c "$gone.*Unusable Doggo profile" "$lab/start-$start.log")" = 0 ] && ok "start $start: no warning for the good wolf" || bad "start $start: warning for the good wolf"
  if d=$(death_line "$lab/start-$start.log"); then bad "start $start: a death in the server log: $d"; fi
  [ "$status" = "$before" ] || { LOG="$lab/start-$start.log"; fail_log; }
done
exit "$status"
