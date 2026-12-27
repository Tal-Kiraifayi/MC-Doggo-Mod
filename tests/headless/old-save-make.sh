#!/usr/bin/env bash
set -euo pipefail
# Makes a real old save: NeoForge 1.21.1 with the published Doggo v0.2.0 JAR. Console commands summon two pairs of
# tamed wolves in love; v0.2.0's own birth handler writes the profile of each puppy. One puppy is then named Good and
# kept; the other is named Bad and gets an unusable profile with the command from docs/playtest.md.
# Usage: old-save-make.sh <neoforge-1.21.1-home> <v0.2.0-jar> <out-dir>   (JAVA_21 = a Java 21 binary)
# <out-dir> must not exist: the script makes it (mkdir without -p for the last part) and deletes nothing, so a folder
# that already holds a world is refused before the server starts.
# <out-dir> must not exist: the script makes it (mkdir without -p for the last part) and deletes nothing, so a folder
# that already holds a world is refused before the server starts.
home=$(realpath "$1"); jar=$(realpath "$2"); 
out_parent=$(realpath "$(dirname "$3")"); out="$out_parent/$(basename "$3")"
if [ -e "$out" ] || [ -L "$out" ]; then echo "MAKE REFUSED: $out already exists; give a path that does not exist yet (nothing was changed)."; exit 2; fi
here=$(cd "$(dirname "$0")" && pwd); . "$here/old-save-lib.sh"
mkdir "$out" || { echo "MAKE REFUSED: could not create $out exclusively."; exit 2; }
lab=$(mktemp -d); mkdir -p "$lab/mods"; mkdir "$out/expected" "$out/logs"
cp "$jar" "$lab/mods/"; cp "$home/eula.txt" "$lab/"; ln -s "$home/libraries" "$lab/libraries"
printf 'server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nlevel-type=minecraft\\:flat\ngenerate-structures=false\nmax-tick-time=-1\n' > "$lab/server.properties"
server_start "${JAVA_21:?Set JAVA_21}" "$lab" @libraries/net/neoforged/neoforge/21.1.268/unix_args.txt
trap 'rc=$?; keep_log make-1.21.1 "$out/logs"; [ "$rc" -eq 0 ] || fail_log' EXIT
wait_log 'Done (' 240
# No spawn-animals=false here: on 1.21.1 that makes ServerLevel.shouldDiscardEntity remove every animal each tick, wolves included.
keep_loaded; cmd 'gamerule doMobSpawning false'; cmd 'kill @e[type=!player]'; sleep 2
# Why wolves are put in a pool (Hypothesis, from memory of 1.21.1; this run shows only whether breeding happens, not why):
# SitWhenOrderedToGoal (priority 2, holds MOVE) answers canUse=true while the owner is not online (getOwner() is null),
# so BreedGoal (MOVE+LOOK) never runs; it answers false first when the wolf is in water or off the ground. Pool = water
# one deep in the ground, so it cannot flow away.
# Second try, after 40 s without a puppy: the same pairs with NoGravity one block above the ground (not onGround).
own='Owner:[I;1,2,3,4],PersistenceRequired:1b,Sitting:0b,Age:0,InLove:600'
pools='W1:8:8 W2:30:8'
# Wolves within 6 blocks of a pair's centre (positioned, not x=/y=/z= in the selector); $2 = extra selector options.
near() { local r=${1#*:}; echo "positioned ${r%%:*} -61 ${r#*:} if entity @e[type=minecraft:wolf,distance=..6$2]"; }
count_near() { ask "$1" "execute $2"; local n; n=$(gcount "$1"); echo "${n:-0}"; }
cmd 'fill 6 -61 6 10 -61 10 minecraft:water'; cmd 'fill 28 -61 6 32 -61 10 minecraft:water'; sleep 1
for pool in $pools; do
  r=${pool#*:}; x=${r%%:*}; z=${r#*:}
  cmd "summon minecraft:wolf $x.0 -61 $z.0 {Tags:[\"${pool%%:*}\"],$own}"; cmd "summon minecraft:wolf $x.5 -61 $z.0 {Tags:[\"${pool%%:*}\"],$own}"
done
t0=$SECONDS; sleep 20
snap_id=snap20; cmd "say SECT:$snap_id"; cmd 'data get entity @e[type=minecraft:wolf,tag=W1,limit=1]'; sleep 2
echo "SNAP +20s: $(grab $snap_id)"
# Until v0.2.0 has written a profile on two puppies (any pool). Every tenth poll prints the counts per pool.
# Gives up after two minutes without a puppy, so a run that cannot breed fails fast with its numbers in the log.
parents=4; start=$SECONDS; first_puppy=$SECONDS; refreshed=$SECONDS; fallback=0
for i in $(seq 1 60); do
  ask "poll$i" 'execute as @e[type=minecraft:wolf] if data entity @s "neoforge:attachments"."mc_doggo_mod:profile" run tag @s add profiled'
  cmd 'execute as @e[type=minecraft:wolf,tag=profiled] run data get entity @s UUID'; sleep 3
  wolves=$(count_of "wc$i" '@e[type=minecraft:wolf]')
  [ "$wolves" -gt "$parents" ] && first_puppy=$SECONDS
  if [ $((SECONDS - refreshed)) -ge 10 ]; then
    refreshed=$SECONDS; cmd 'execute as @e[type=minecraft:wolf] run data merge entity @s {InLove:600}'   # love lasts 600 ticks
  fi
  if [ "$fallback" = 0 ] && [ "$wolves" -le "$parents" ] && [ $((SECONDS - t0)) -ge 40 ]; then
    fallback=1; parents=8; echo "FALLBACK at +$((SECONDS - t0))s: no puppy, adding NoGravity pairs one block above the ground"
    for pool in $pools; do
      r=${pool#*:}; x=${r%%:*}; z=${r#*:}
      cmd "summon minecraft:wolf $x.0 -59 $((z + 30)).0 {$own,NoGravity:1b,Tags:[\"G\"]}"; cmd "summon minecraft:wolf $x.5 -59 $((z + 30)).0 {$own,NoGravity:1b,Tags:[\"G\"]}"
    done
  fi
  if [ $((i % 10)) -eq 0 ] || [ "$i" -eq 1 ]; then
    line="POLL $i (+$((SECONDS - t0))s): wolves=$wolves"
    for pool in $pools; do
      w=$(count_near "w$i${pool%%:*}" "$(near "$pool")"); f=$(count_near "f$i${pool%%:*}" "$(near "$pool" ,tag=profiled)")
      line="$line | ${pool%%:*}: wolves=$w profiled=$f"
    done
    echo "$line"
  fi
  [ "$(sect "poll$i" | grep -c 'entity data: \[I;' || true)" -ge 2 ] && break
  [ $((SECONDS - first_puppy)) -lt 120 ] || { echo "MAKE FAIL: no puppy for 120s (wolves=$wolves, poll $i)"; exit 1; }
done
cmd "data merge entity @e[type=minecraft:wolf,tag=profiled,limit=1] {CustomName:'\"DoggoLegacyGood\"'}"
cmd "data merge entity @e[type=minecraft:wolf,tag=profiled,name=!DoggoLegacyGood,limit=1] {CustomName:'\"DoggoLegacyBad\"'}"
sleep 2
cmd "data merge entity $(wolf Good) {CollarColor:3b}"   # not the default red, so that losing it shows
# The pools are filled again and the puppies stood on the ground before NoAI, which would stop them swimming (a first run
# drowned one). Invulnerable, full air and health only keep them alive; nothing that is compared depends on them.
for who in Good Bad; do cmd "data merge entity $(wolf $who) {Invulnerable:1b,Air:300s,Health:40f}"; done
cmd 'fill 6 -61 6 10 -61 10 minecraft:grass_block'; cmd 'fill 28 -61 6 32 -61 10 minecraft:grass_block'; sleep 1
for who in Good Bad; do cmd "execute as $(wolf $who) at @s run tp @s ~ -60 ~"; done; sleep 1
for who in Good Bad; do cmd "data merge entity $(wolf $who) {NoAI:1b}"; done   # they cannot walk out of the area before the save
sleep 2
cmd "data modify entity $(wolf Bad) \"neoforge:attachments\".\"mc_doggo_mod:profile\" set value \"9|husky|COMPANION|husky|husky\""
sleep 2
for who in Good Bad; do
  ask "$who-profile" "data get entity $(wolf $who) \"neoforge:attachments\".\"mc_doggo_mod:profile\""
  ask "$who-uuid" "data get entity $(wolf $who) UUID"
  ask "$who-owner" "data get entity $(wolf $who) Owner"
  ask "$who-variant" "data get entity $(wolf $who) variant"
  ask "$who-collar" "data get entity $(wolf $who) CollarColor"
  ask "$who-name" "data get entity $(wolf $who) CustomName"
  for f in profile uuid owner variant collar name; do
    grab "$who-$f" > "$out/expected/$who.$f"
    [ -s "$out/expected/$who.$f" ] || { echo "MAKE FAIL: no $who $f"; exit 1; }
  done
done
cmd 'save-all flush'; sleep 5
server_stop || { echo "MAKE FAIL: the server did not stop cleanly"; exit 1; }
cp -r "$lab/world" "$out/world"
! death_line "$LOG" || { echo "MAKE FAIL: a death in the server log (line above)"; exit 1; }
echo "MAKE OK"; head -v "$out"/expected/*
