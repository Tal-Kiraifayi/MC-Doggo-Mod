#!/usr/bin/env bash
# Helpers for the old-save migration check: a server whose console is a pipe, so commands can be sent to it.
# Never stops a process by name: the server is stopped with its own /stop command and waited for by PID.
server_start() { # <java> <dir> <java args...>
  local java=$1 dir=$2; shift 2
  [ ! -p "$dir/console" ] || rm -f "$dir/console"; mkfifo "$dir/console"
  (cd "$dir" && exec "$java" -Xms256m -Xmx1g "$@" nogui < console > server.log 2>&1) &
  SERVER_PID=$!; LOG="$dir/server.log"; exec 9<>"$dir/console"
}
cmd() { printf '%s\n' "$1" >&9; }
wait_log() { # <pattern> <seconds>
  local n=0
  until grep -q -- "$1" "$LOG"; do
    sleep 1; n=$((n + 1))
    [ "$n" -lt "${2:-120}" ] || { echo "TIMEOUT waiting for: $1"; return 1; }
    kill -0 "$SERVER_PID" 2>/dev/null || { echo "The server exited early."; return 1; }
  done
}
# Ask the server to stop with /stop, wait up to STOP_WAIT seconds (default 60), then end that one process id and fail.
# Returns the server's exit code; a stop that is not clean is a failure the caller must see. Disarms server_cleanup.
server_stop() {
  local rc=0 n=0; cmd stop
  while kill -0 "$SERVER_PID" 2>/dev/null; do
    if [ "$n" -ge "${STOP_WAIT:-60}" ]; then echo "The server ignored /stop for ${n}s; ending process $SERVER_PID."; kill "$SERVER_PID" 2>/dev/null; rc=1; break; fi
    sleep 1; n=$((n + 1))
  done
  if [ "$rc" -eq 0 ]; then wait "$SERVER_PID" || rc=$?; else wait "$SERVER_PID" 2>/dev/null || true; fi
  exec 9>&-; SERVER_PID=
  [ "$rc" -eq 0 ] || echo "The server did not stop cleanly (exit $rc)."
  return "$rc"
}
# For an EXIT trap: a server that is still running (an early exit) is stopped the same way, by its process id only.
server_cleanup() {
  [ -n "${SERVER_PID:-}" ] || return 0
  kill -0 "$SERVER_PID" 2>/dev/null || { SERVER_PID=; return 0; }
  echo "Early exit: stopping the server (process $SERVER_PID)."; server_stop > /dev/null 2>&1 || true
}
ask() { cmd "say SECT:$1"; cmd "$2"; sleep 2; }   # a marker, then a command whose answer follows it in the log
# The log lines after a marker, up to the next marker, so that an answer of "No entity was found" cannot borrow the next answer.
sect() { awk -v m="SECT:$1" 'on && index($0, "SECT:") { exit } on { print } { l = length($0); if (l >= length(m) && substr($0, l - length(m) + 1) == m) on = 1 }' "$LOG"; }
grab() { sect "$1" | grep -m1 -o 'entity data: .*' | sed 's/^entity data: //' || true; }
bare() { tr -d "\"'"; }   # text without its quotes
# A death line in a server log ("died", "drowned"...), printed; returns 0 when there is one.
death_line() { grep -i -m1 -E 'died|drowned|suffocated|starved|was (killed|slain)|burned to death' "$1"; }
wolf() { echo "@e[type=minecraft:wolf,name=DoggoLegacy$1,limit=1]"; }
fail_log() { echo "--- last 40 lines of $LOG"; tail -n 40 "$LOG" 2>/dev/null || true; }
# Keep the wolves' area loaded without a player (spawn chunks are not kept loaded on 26.3, and a margin helps 1.21.1).
keep_loaded() { cmd 'forceload add -48 -48 80 80'; sleep 3; }
# Wait until both named wolves answer, with a limit, so a missing wolf fails here and not on a later question.
wait_wolves() { # <tries>
  local i
  for i in $(seq 1 "${1:-40}"); do
    ask "alive$i" "data get entity $(wolf Good) UUID"; ask "alive$i-b" "data get entity $(wolf Bad) UUID"
    [ -n "$(grab "alive$i")" ] && [ -n "$(grab "alive$i-b")" ] && return 0
    sleep 2
  done
  echo "TIMEOUT: the wolves did not answer"; return 1
}
# Count of a console "execute if entity" answer ("Test passed, count: N"); 0 when it failed or did not answer.
gcount() { sect "$1" | grep -m1 -o 'count: [0-9]*' | cut -d' ' -f2 || true; }
count_of() { ask "$1" "execute if entity $2"; local n; n=$(gcount "$1"); echo "${n:-0}"; }
# Copy a server's whole log into a folder that is uploaded, whatever happened.
keep_log() { # <label> <dir>
  mkdir -p "$2"; cp "$LOG" "$2/$1.log" 2>/dev/null || true
}
