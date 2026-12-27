#!/usr/bin/env bash
set -uo pipefail

# Tests old-save-make.sh and old-save-check.sh without a server: a folder that already exists must be refused before
# any server starts, with a non-zero exit, and what is in it must stay untouched.
here=$(cd "$(dirname "$0")" && pwd); headless="$here/../tests/headless"
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
mkdir -p "$dir/home" "$dir/work"; : > "$dir/home/eula.txt"; printf 'jar' > "$dir/doggo.jar"
failures=0
# sentinel <folder>: a stand-in for somebody's own server folder with a world in it.
sentinel() { mkdir -p "$1/world" "$1/expected"; printf 'precious' > "$1/world/level.dat"; printf 'mine' > "$1/expected/Good.uuid"; }
intact() { [ "$(cat "$1/world/level.dat" 2>/dev/null)" = precious ] && [ "$(cat "$1/expected/Good.uuid" 2>/dev/null)" = mine ]; }
# expect_refused <description> <folder that must be untouched> <message> <command...>
expect_refused() {
  description=$1; folder=$2; message=$3; shift 3
  output=$("$@" 2>&1); rc=$?
  if [ "$rc" -ne 0 ] && [[ "$output" == *"$message"* ]] && intact "$folder"; then
    echo "PASS $description"
  else
    echo "FAIL $description (exit $rc, sentinel intact: $(intact "$folder" && echo yes || echo no), output: $output)"
    failures=$((failures + 1))
  fi
}
sentinel "$dir/server"
# JAVA_21 is a program that would fail loudly if it were ever started: the refusal must come first.
JAVA_21="$dir/must-not-start"
expect_refused "make: a folder with a world is refused, world untouched" "$dir/server" "MAKE REFUSED" \
  env JAVA_21="$JAVA_21" bash "$headless/old-save-make.sh" "$dir/home" "$dir/doggo.jar" "$dir/server"
mkdir "$dir/empty"; printf 'x' > "$dir/empty/keep"
expect_refused "make: an existing empty-looking folder is refused too" "$dir/server" "MAKE REFUSED" \
  env JAVA_21="$JAVA_21" bash "$headless/old-save-make.sh" "$dir/home" "$dir/doggo.jar" "$dir/empty"
[ "$(cat "$dir/empty/keep")" = x ] && echo "PASS make: the other folder is untouched" || { echo "FAIL make: the other folder changed"; failures=$((failures + 1)); }
mkdir "$dir/work/old-save-logs-x"; printf 'old' > "$dir/work/old-save-logs-x/keep.log"
output=$(cd "$dir/work" && NEOFORGE_VERSION=1 JAVA_25="$JAVA_21" bash "$headless/old-save-check.sh" "$dir/home" "$dir/doggo.jar" "$dir/server" x 2>&1); rc=$?
if [ "$rc" -ne 0 ] && [[ "$output" == *"CHECK REFUSED"* ]] && [ "$(cat "$dir/work/old-save-logs-x/keep.log")" = old ] && intact "$dir/server"; then
  echo "PASS check: an existing log folder is refused, contents untouched"
else
  echo "FAIL check: existing log folder (exit $rc, output: $output)"; failures=$((failures + 1))
fi
# A stop that is not clean must reach the caller.
. "$headless/old-save-lib.sh"
mkfifo "$dir/c"; exec 9<>"$dir/c"; (exit 3) & SERVER_PID=$!
server_stop > "$dir/stop.out" 2>&1; rc=$?; out=$(cat "$dir/stop.out")
if [ "$rc" -eq 3 ] && [[ "$out" == *"did not stop cleanly (exit 3)"* ]]; then echo "PASS server_stop reports a non-zero exit"; else echo "FAIL server_stop (rc $rc, $out)"; failures=$((failures + 1)); fi
[ "$failures" -eq 0 ] || { echo "$failures failure(s)"; exit 1; }
echo "all passed"
