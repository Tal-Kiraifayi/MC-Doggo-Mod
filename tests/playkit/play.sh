#!/usr/bin/env bash
set -euo pipefail
# Starts a disposable server for a play test, with the play kit staged. The console stays in this terminal.
# Usage: play.sh <paper|neoforge> <server-home> <doggo-jar> [port]      (JAVA_HOME = Java 25)
# In the console: `op <your name>`, join 127.0.0.1:<port>, then run scenes as in docs/playtest.md (the play kit).
. "$(dirname "$0")/lab.sh"
platform=$1; home=$(realpath "$2"); jar=$(realpath "$3"); port=${4:-25565}
lab=$(mktemp -d)
lab_make "$platform" "$home" "$jar" "$lab" "$port"
printf 'Play server folder: %s (delete it when done)\n' "$lab"
cd "$lab"
# shellcheck disable=SC2046
exec "${JAVA_HOME:?Set JAVA_HOME to Java 25}/bin/java" -Xms256m -Xmx1g $(lab_args "$platform" "$home") nogui
