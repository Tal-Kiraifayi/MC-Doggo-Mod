#!/usr/bin/env bash
# Shared by play.sh and check.sh (source it). Builds a disposable server folder with the Doggo JAR and the staged play kit.
# The kit is a test tool: it is copied into the world's datapacks folder of that folder and is in no JAR.
kit=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

# stage <paper|neoforge> <datapacks-dir>: the pack, with the one file that differs per platform.
stage() {
  rm -rf "$2/playkit"; mkdir -p "$2"; cp -r "$kit/pack" "$2/playkit"
  cp "$kit/platform/$1.mcfunction" "$2/playkit/data/pk/function/spawn.mcfunction"
}

# lab_make <paper|neoforge> <server-home> <doggo-jar> <lab-dir> <port>
# The home supplies the accepted EULA and the unpacked libraries, as for tests/headless. Prints nothing.
lab_make() {
  local platform=$1 home=$2 jar=$3 lab=$4 port=$5 folder=plugins
  [ "$platform" = neoforge ] && folder=mods
  mkdir -p "$lab/$folder"; cp "$jar" "$lab/$folder/"; cp "$home/eula.txt" "$lab/"
  ln -s "$home/libraries" "$lab/libraries"
  if [ "$platform" = paper ]; then for d in cache versions; do ln -s "$home/$d" "$lab/$d"; done; fi
  stage "$platform" "$lab/world/datapacks"
  printf 'server-ip=127.0.0.1\nserver-port=%s\nonline-mode=false\nlevel-type=minecraft\\:flat\ngenerate-structures=false\nview-distance=6\nspawn-protection=0\npause-when-empty-seconds=-1\ninitial-enabled-packs=vanilla,file/playkit\n' "$port" > "$lab/server.properties"
}

# lab_args <paper|neoforge> <server-home>: the java arguments that start that platform's server.
lab_args() {
  if [ "$1" = paper ]; then printf -- '-jar %s' "$(ls "$2"/paper*.jar | head -n 1)"
  else printf '@libraries/net/neoforged/neoforge/%s/unix_args.txt' "${NEOFORGE_VERSION:-26.3.0.119}"; fi
}
