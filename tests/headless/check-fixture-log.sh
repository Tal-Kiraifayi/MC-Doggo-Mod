#!/usr/bin/env bash
set -euo pipefail

# Usage: check-fixture-log.sh <boot.log> <number of checks>
# Prints the fixture's lines. Passes only when exactly that many different checks passed, none failed, none reported twice,
# and the fixture reached its end, so that a crash, an early end or a check that never ran can't look like a pass.
log=$1
expected=$2
lines=$(grep -oE 'FIXTURE (PASS|FAIL|END)[^[:cntrl:]]*' "$log" || true)
printf '%s\n' "$lines"
passed=$(grep '^FIXTURE PASS' <<< "$lines" | sort -u | grep -c . || true)
twice=$(sed -n 's/^FIXTURE PASS //p' <<< "$lines" | sort | uniq -d)
failed=$(grep -c '^FIXTURE FAIL' <<< "$lines" || true)
if [ "$passed" != "$expected" ] || [ "$failed" != 0 ] || [ -n "$twice" ] || ! grep -qx 'FIXTURE END 0' <<< "$lines"; then
  printf 'CHECK FAIL %s: %s of %s checks passed, %s failed, reported twice: %s, end line: %s\n' \
    "$log" "$passed" "$expected" "$failed" "${twice:-none}" "$(grep '^FIXTURE END' <<< "$lines" || echo none)"
  exit 1
fi
printf 'CHECK PASS %s: %s checks\n' "$log" "$passed"
