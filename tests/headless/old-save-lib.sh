#!/usr/bin/env bash
# Helpers for the old-save migration check: a server whose console is a pipe, so commands can be sent to it.
# Never stops a process by name: the server is stopped with its own /stop command and waited for by PID.
server_start() { # <java> <dir> <java args...>
  local java=$1 dir=$2; shift 2
  rm -f "$dir/console"; mkfifo "$dir/console"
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
server_stop() { cmd stop; wait "$SERVER_PID" || true; exec 9>&-; }
ask() { cmd "say SECT:$1"; cmd "$2"; sleep 2; }   # a marker, then a command whose answer follows it in the log
grab() { sed -n "/SECT:$1\$/,\$p" "$LOG" | grep -m1 -o 'entity data: .*' | sed 's/^entity data: //'; }
wolf() { echo "@e[type=minecraft:wolf,name=DoggoLegacy$1,limit=1]"; }
