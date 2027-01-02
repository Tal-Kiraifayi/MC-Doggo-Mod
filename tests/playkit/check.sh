#!/usr/bin/env bash
set -uo pipefail
# Checks the play kit. With no argument: static checks only (no server). With a platform: those, then a real server start.
# Usage: check.sh [<paper|neoforge> <server-home> <doggo-jar>]      (JAVA_25 = a Java 25 binary)
# Server part: the pack loads without an error; each scene's profile is read back from its dog in the platform's own key
# and equals scenes.txt; its props (mobs, bed, water, snow) are there; two perks act without a player (Ankle Biter's
# bite, Sonic Bark); one planted wrong profile and one planted missing prop must be told apart (so the comparisons can fail); clean-up leaves no dog. Written like tests/headless/old-save-check.sh.
here=$(cd "$(dirname "$0")" && pwd); . "$here/lab.sh"; . "$here/../headless/old-save-lib.sh"
breeds="$here/../../core/src/main/resources/dev/dogbreeds/core/breeds.tsv"; scenes="$here/scenes.txt"
status=0
ok() { echo "CHECK PASS $1"; }
bad() { echo "CHECK FAIL $1"; status=1; }
same() { [ "$2" = "$3" ] && [ -n "$3" ] && ok "$1" || bad "$1 (got '$2', want '$3')"; }
rows() { grep -v '^#' "$scenes" | tr -d '\r'; }

# A breed's trait in breeds.tsv: column 4 is the quirk, column 5 the Companion perk.
trait_of() { awk -F'\t' -v b="$1" -v c="$2" '$1 == b { print $c }' "$breeds" | tr -d '\r'; }

static_checks() {
  local scene kind trait profile file col
  while IFS=$'\t' read -r scene kind trait profile props; do
    file="$here/pack/data/pk/function/scene/$scene.mcfunction"; col=4; [ "$kind" = perk ] && col=5
    [ -f "$file" ] && grep -qF "\"$profile\"" "$file" && ok "$scene: the scene file writes its profile" || bad "$scene: scene file missing or other profile"
    same "$scene: the source breed has the $kind $trait" "$(trait_of "$(cut -d'|' -f$col <<< "$profile")" "$col")" "$trait"
  done < <(rows)
  same "scene files are exactly the scenes.txt rows" "$(ls "$here/pack/data/pk/function/scene" | sed 's/\.mcfunction$//' | sort | tr '\n' ' ')" "$(rows | cut -f1 | sort | tr '\n' ' ')"
  jq -e . "$here/pack/pack.mcmeta" >/dev/null && ok "pack.mcmeta is JSON" || bad "pack.mcmeta is not JSON"
  for p in paper neoforge; do grep -q '^\$summon' "$here/platform/$p.mcfunction" && ok "$p: one summon line" || bad "$p: no summon line"; done
}

# The read-back path of the profile on each platform (same keys as platform/*.mcfunction).
key_of() { [ "$1" = paper ] && echo 'BukkitValues."mcdoggomod:profile"' || echo '"neoforge:attachments"."mc_doggo_mod:profile".value'; }

# Where each platform saves the time of the last Sonic Bark (DoggoPlugin.java:36, DoggoMod.java SONIC_BARK_LAST).
bark_key_of() { [ "$1" = paper ] && echo 'BukkitValues."mcdoggomod:sonic_bark_last"' || echo '"neoforge:attachments"."mc_doggo_mod:sonic_bark_last"'; }

# Two faulty copies of the ankle_biter scene: zz_planted writes a wrong profile, zz_noprop leaves out its spider.
stage_planted() {
  local from="$here/pack/data/pk/function/scene/ankle_biter.mcfunction" to="$lab/world/datapacks/playkit/data/pk/function/scene"
  sed 's/"2|terrier|COMPANION|terrier|terrier|TAMED"/"2|poodle|COMPANION|poodle|poodle|TAMED"/' "$from" > "$to/zz_planted.mcfunction"
  grep -v '^summon ' "$from" > "$to/zz_noprop.mcfunction"
}

# Whether every prop condition of a scenes.txt row is true now (- is none). Each is an `execute if` of the console.
props_hold() {
  local condition
  [ "$1" = - ] && return 0
  while IFS= read -r condition; do answer "execute if $condition" | grep -q 'Test passed' || return 1; done < <(sed 's/ ; /\n/g' <<< "$1")
}

# One command and the log lines written after it was sent. Not `ask`: Paper writes a `say` marker late, after the answer.
answer() { local from; from=$(wc -l < "$LOG"); cmd "$1"; sleep 2; tail -n "+$((from + 1))" "$LOG"; }

# The last column of a scenes.txt row, "command => condition": the condition fails before the command and holds after it.
sets_off() {
  local after=${1#* => }; after=${after/KEY_OF_BARK/$(bark_key_of "$platform")}
  ! props_hold "$after" && cmd "${1%% => *}" && sleep 2 && props_hold "$after"
}

read_back() { # <scene> <key>: the profile of the dog that scene made
  cmd "function pk:scene/$1"; sleep 1
  answer "data get entity @e[tag=pk_dog,limit=1] $2" | grep -m1 -o 'entity data: .*' | sed 's/^entity data: //' | bare
}

server_checks() {
  platform=$1; local home key scene kind trait profile props trigger
  home=$(realpath "$2"); key=$(key_of "$platform")
  lab=$(mktemp -d); lab_make "$platform" "$home" "$(realpath "$3")" "$lab" 0; stage_planted
  trap 'server_cleanup; keep_log "playkit-$platform" "${PLAYKIT_LOGS:-$PWD/playkit-logs}"' EXIT
  # shellcheck disable=SC2046
  server_start "${JAVA_25:?Set JAVA_25}" "$lab" $(lab_args "$platform" "$home")
  wait_log 'Done (' "${DONE_TIMEOUT:-240}" || { bad "the server did not come up"; fail_log; return; }
  answer 'datapack list enabled' | grep -q 'file/playkit' && ok "the pack is enabled" || bad "the pack is not enabled"
  grep -qE 'Failed to load function|Couldn.t load|Unknown function' "$LOG" && bad "the pack has a load error" || ok "the pack loads without an error"
  cmd 'data modify storage pk:tmp owner set value [I;1,2,3,4]'
  while IFS=$'\t' read -r scene kind trait profile props trigger; do
    same "$platform $scene: the dog's profile is read back" "$(read_back "$scene" "$key")" "$profile"
    props_hold "$props" && ok "$platform $scene: its props are there" || bad "$platform $scene: a prop is missing ($props)"
    [ -z "$trigger" ] || { sets_off "$trigger" && ok "$platform $scene: its perk acts" || bad "$platform $scene: its perk does not act ($trigger)"; }
  done < <(rows)
  planted=$(read_back zz_planted "$key")
  [ -n "$planted" ] && [ "$planted" != "$(rows | grep '^ankle_biter' | cut -f4)" ] && ok "a planted wrong profile is read back and differs" || bad "the planted wrong profile was not told apart ('$planted')"
  cmd 'function pk:scene/zz_noprop'; sleep 1
  props_hold "$(rows | grep '^ankle_biter' | cut -f5)" && bad "a planted missing prop was not told apart" || ok "a planted missing prop is told apart"
  cmd 'function pk:cleanup'; sleep 2
  answer 'execute if entity @e[tag=pk_dog]' | grep -q 'Test failed' && ok "clean-up leaves no dog" || bad "clean-up left a dog, or the server did not answer"
  server_stop || bad "the server did not stop cleanly"
  bash "$here/../headless/check-own-errors.sh" "$LOG" || status=1
}

static_checks
[ $# -eq 0 ] || server_checks "$@"
exit "$status"
