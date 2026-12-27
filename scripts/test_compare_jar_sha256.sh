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
# expect <0|1> <description> <message that must appear> <script arguments...>
expect() {
  want=$1; description=$2; message=$3; shift 3
  output=$(bash "$here/compare_jar_sha256.sh" "$@" 2>&1)
  rc=$?
  if [ "$want" = 0 ] && [ "$rc" -eq 0 ] && [[ "$output" == *"$message"* ]]; then
    echo "PASS $description"
  elif [ "$want" = 1 ] && [ "$rc" -ne 0 ] && [[ "$output" == *"$message"* ]]; then
    echo "PASS $description"
  else
    echo "FAIL $description (exit $rc, output: $output)"
    failures=$((failures + 1))
  fi
}
expect 0 "equal hash passes" "equals the JAR the server checks tested" "$dir/a.jar" "$good"
expect 1 "unequal hash stops" "the server checks tested $good" "$dir/b.jar" "$good"
expect 1 "empty expected hash stops" "the server checks gave no SHA-256" "$dir/a.jar" ""
expect 1 "no second argument stops" "the server checks gave no SHA-256" "$dir/a.jar"
expect 1 "missing jar stops" "is missing or empty" "$dir/none.jar" "$good"
expect 1 "empty jar stops" "is missing or empty" "$dir/empty.jar" "$good"
exit "$failures"
