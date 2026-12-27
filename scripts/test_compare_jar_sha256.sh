#!/usr/bin/env bash
set -uo pipefail

# Tests compare_jar_sha256.sh: it must pass only for an equal hash and stop for every other case.
here=$(cd "$(dirname "$0")" && pwd)
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
printf 'jar bytes' > "$dir/a.jar"
printf 'other bytes' > "$dir/b.jar"
: > "$dir/empty.jar"
good=$(sha256sum "$dir/a.jar" | cut -d' ' -f1)
failures=0
expect() { # expect <0|1> <description> <jar> <hash>
  bash "$here/compare_jar_sha256.sh" "$3" "$4" > /dev/null 2>&1
  rc=$?
  if { [ "$1" = 0 ] && [ "$rc" -eq 0 ]; } || { [ "$1" = 1 ] && [ "$rc" -ne 0 ]; }; then
    echo "PASS $2"
  else
    echo "FAIL $2 (exit $rc)"
    failures=$((failures + 1))
  fi
}
expect 0 "equal hash passes" "$dir/a.jar" "$good"
expect 1 "unequal hash stops" "$dir/b.jar" "$good"
expect 1 "empty expected hash stops" "$dir/a.jar" ""
expect 1 "missing expected argument stops" "$dir/a.jar" ""
expect 1 "missing jar stops" "$dir/none.jar" "$good"
expect 1 "empty jar stops" "$dir/empty.jar" "$good"
exit "$failures"
