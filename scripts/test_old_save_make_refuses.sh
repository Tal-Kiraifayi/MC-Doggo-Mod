#!/usr/bin/env bash
set -uo pipefail

# Tests old-save-make.sh and old-save-check.sh without a server: a folder that already exists must be refused before
# any server starts, with a non-zero exit, and what is in it must stay untouched.
here=$(cd "$(dirname "$0")" && pwd); headless="$here/../tests/headless"
dir=$(mktemp -d) || { echo "no temp folder"; exit 1; }
trap '[ -z "${stub_pid:-}" ] || ! kill -0 "$stub_pid" 2>/dev/null || kill "$stub_pid"; rm -rf "$dir"' EXIT
mkdir -p "$dir/home/libraries" "$dir/work"; : > "$dir/home/eula.txt"; printf 'jar' > "$dir/doggo.jar"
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
# Stand-in servers (given as "java"): never print "Done", write their own process id, and either answer /stop or ignore it.
printf '#!/usr/bin/env bash\necho $$ > "$STUB_PIDFILE"\nwhile read -r l; do [ "$l" = stop ] && exit 0; done\n' > "$dir/stub-answers"
printf '#!/usr/bin/env bash\necho $$ > "$STUB_PIDFILE"\nwhile read -r l; do :; done\n' > "$dir/stub-ignores"
chmod +x "$dir/stub-answers" "$dir/stub-ignores"
# gone <name>: after a failed script the stub's process id must not be alive.
gone() { stub_pid=$(cat "$dir/pid.$1" 2>/dev/null); [ -n "$stub_pid" ] || return 1; if kill -0 "$stub_pid" 2>/dev/null; then kill "$stub_pid" 2>/dev/null; return 1; fi; return 0; }   # a leftover is ended by its own id
verdict() { # <description> <ok: 0 = pass> <detail>
  if [ "$2" -eq 0 ]; then echo "PASS $1"; else echo "FAIL $1 ($3)"; failures=$((failures + 1)); fi
}
mkdir -p "$dir/made/world" "$dir/made/expected"; for w in Good Bad; do echo '[I; 1, 2, 3, 4]' > "$dir/made/expected/$w.uuid"; done
for kind in answers ignores; do
  out=$(STUB_PIDFILE="$dir/pid.make-$kind" JAVA_21="$dir/stub-$kind" DONE_TIMEOUT=2 STOP_WAIT=2 timeout 40 bash "$headless/old-save-make.sh" "$dir/home" "$dir/doggo.jar" "$dir/new-$kind" 2>&1); rc=$?
  gone "make-$kind"; g=$?
  verdict "make, server that $kind /stop: time-out exits 1, no process left" $(( (rc == 1 && g == 0) ? 0 : 1 )) "exit $rc, gone=$g, $out"
done
for kind in answers ignores; do
  out=$(cd "$dir/work" && STUB_PIDFILE="$dir/pid.check-$kind" JAVA_25="$dir/stub-$kind" NEOFORGE_VERSION=1 DONE_TIMEOUT=2 STOP_WAIT=2 timeout 40 bash "$headless/old-save-check.sh" "$dir/home" "$dir/doggo.jar" "$dir/made" "k-$kind" 2>&1); rc=$?
  gone "check-$kind"; g=$?
  verdict "check, server that $kind /stop: failed check exits 1, no process left" $(( (rc == 1 && g == 0) ? 0 : 1 )) "exit $rc, gone=$g, $out"
done
# An interrupted run (SIGTERM while the server is up) must stop that server and keep the interrupt status.
for s in make check; do
  if [ "$s" = make ]; then set -- "$dir/home" "$dir/doggo.jar" "$dir/new-term"; else set -- "$dir/home" "$dir/doggo.jar" "$dir/made" term; fi
  ( cd "$dir/work" && exec env STUB_PIDFILE="$dir/pid.term-$s" JAVA_21="$dir/stub-answers" JAVA_25="$dir/stub-answers" NEOFORGE_VERSION=1 STOP_WAIT=5 DONE_TIMEOUT=60 bash "$headless/old-save-$s.sh" "$@" > "$dir/term-$s.out" 2>&1 ) &
  runner=$!
  for _ in $(seq 1 20); do [ -s "$dir/pid.term-$s" ] && break; sleep 0.5; done
  sleep 1; kill "$runner"; wait "$runner"; rc=$?
  gone "term-$s"; g=$?
  verdict "$s: SIGTERM stops its server and exits 143" $(( (rc == 143 && g == 0) ? 0 : 1 )) "exit $rc, gone=$g"
done
# mktemp failing must stop the script at once.
for s in make check; do
  out=$(cd "$dir/work" && TMPDIR="$dir/no-such-folder" JAVA_21="$dir/stub-answers" JAVA_25="$dir/stub-answers" NEOFORGE_VERSION=1 bash "$headless/old-save-$s.sh" "$dir/home" "$dir/doggo.jar" "$dir/made-$s" "m-$s" 2>&1); rc=$?
  verdict "$s: mktemp failing exits 1 with a clear line" $([[ $rc -eq 1 && $out == *"mktemp could not make"* ]] && echo 0 || echo 1) "exit $rc, $out"
done
[ "$failures" -eq 0 ] || { echo "$failures failure(s)"; exit 1; }
echo "all passed"
