#!/usr/bin/env bash
set -euo pipefail
# Makes a real old save: NeoForge 1.21.1 with the published Doggo v0.2.0 JAR. Console commands summon two pairs of
# tamed wolves in love; v0.2.0's own birth handler writes the profile of each puppy. One puppy is then named Good and
# kept; the other is named Bad and gets an unusable profile with the command from docs/playtest.md.
# Usage: old-save-make.sh <neoforge-1.21.1-home> <v0.2.0-jar> <out-dir>   (JAVA_21 = a Java 21 binary)
home=$(realpath "$1"); jar=$(realpath "$2"); out=$(realpath "$3")
here=$(cd "$(dirname "$0")" && pwd); . "$here/old-save-lib.sh"
lab=$(mktemp -d); mkdir -p "$lab/mods" "$out/expected"
cp "$jar" "$lab/mods/"; cp "$home/eula.txt" "$lab/"; ln -s "$home/libraries" "$lab/libraries"
printf 'server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nlevel-type=minecraft\\:flat\ngenerate-structures=false\nspawn-animals=false\nspawn-monsters=false\nmax-tick-time=-1\n' > "$lab/server.properties"
server_start "${JAVA_21:?Set JAVA_21}" "$lab" @libraries/net/neoforged/neoforge/21.1.268/unix_args.txt
trap 'rc=$?; [ "$rc" -eq 0 ] || fail_log' EXIT
wait_log 'Done (' 240
keep_loaded
tame='{Owner:[I;1,2,3,4],PersistenceRequired:1b,InLove:600}'
for pos in '8 -60 8' '8 -60 8' '20 -60 20' '20 -60 20'; do cmd "summon minecraft:wolf $pos $tame"; done
for i in $(seq 1 60); do   # until v0.2.0 has written a profile on two puppies
  ask "poll$i" 'execute as @e[type=minecraft:wolf] if data entity @s "neoforge:attachments"."mc_doggo_mod:profile" run tag @s add profiled'
  cmd 'execute as @e[type=minecraft:wolf,tag=profiled] run data get entity @s UUID'; sleep 3
  [ "$(sed -n "/SECT:poll$i\$/,\$p" "$LOG" | grep -c 'entity data: \[I;')" -ge 2 ] && break
done
cmd "data merge entity @e[type=minecraft:wolf,tag=profiled,limit=1] {CustomName:'\"DoggoLegacyGood\"'}"
cmd "data merge entity @e[type=minecraft:wolf,tag=profiled,name=!DoggoLegacyGood,limit=1] {CustomName:'\"DoggoLegacyBad\"'}"
sleep 2
for who in Good Bad; do cmd "data merge entity $(wolf $who) {NoAI:1b}"; done   # they cannot walk out of the area before the save
sleep 2
cmd "data modify entity $(wolf Bad) \"neoforge:attachments\".\"mc_doggo_mod:profile\" set value \"9|husky|COMPANION|husky|husky\""
sleep 2
for who in Good Bad; do
  ask "$who-profile" "data get entity $(wolf $who) \"neoforge:attachments\".\"mc_doggo_mod:profile\""
  ask "$who-uuid" "data get entity $(wolf $who) UUID"
  ask "$who-owner" "data get entity $(wolf $who) Owner"
  ask "$who-variant" "data get entity $(wolf $who) variant"
  for f in profile uuid owner variant; do
    grab "$who-$f" > "$out/expected/$who.$f"
    [ -s "$out/expected/$who.$f" ] || { echo "MAKE FAIL: no $who $f"; exit 1; }
  done
done
cmd 'save-all flush'; sleep 5; server_stop
rm -rf "$out/world"; cp -r "$lab/world" "$out/world"
echo "MAKE OK"; head -v "$out"/expected/*
