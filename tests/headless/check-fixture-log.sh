#!/usr/bin/env bash
set -euo pipefail

# Usage: check-fixture-log.sh <boot.log> <expected-checks.txt>
# <expected-checks.txt> (tests/headless/expected-checks/) holds one check name per line: the one place that lists the checks.
# Prints the fixture's lines. Passes only when exactly the expected checks passed (a missing, a renamed and an extra check
# each fail and are named), none failed, none reported twice, and the fixture reached its end, so that a crash, an early
# end or a check that never ran can't look like a pass.
# It fails as well when Paper logged an exception of a plugin. Paper swallows it there and goes on with the game's own result,
# which a check of the "as in the game" kind would take for a pass. NeoForge passes an exception on, and the fixture ends.
log=$1
expected_file=$2
lines=$(grep -oE 'FIXTURE (PASS|FAIL|END)[^[:cntrl:]]*' "$log" || true)
printf '%s\n' "$lines"
[ -s "$expected_file" ] || { printf 'CHECK FAIL the list of expected checks is missing or empty: %s\n' "$expected_file"; exit 1; }
expected=$(tr -d '\r' < "$expected_file" | grep . | LC_ALL=C sort || true)
[ -n "$expected" ] || { printf 'CHECK FAIL the list of expected checks has no names: %s\n' "$expected_file"; exit 1; }
passed=$(sed -n 's/^FIXTURE PASS //p' <<< "$lines" | LC_ALL=C sort -u)
missing=$(LC_ALL=C comm -23 <(printf '%s\n' "$expected") <(printf '%s\n' "$passed") | grep . || true)
extra=$(LC_ALL=C comm -13 <(printf '%s\n' "$expected") <(printf '%s\n' "$passed") | grep . || true)
twice=$(sed -n 's/^FIXTURE PASS //p' <<< "$lines" | LC_ALL=C sort | uniq -d)
failed=$(grep -c '^FIXTURE FAIL' <<< "$lines" || true)
if [ -n "$missing" ] || [ -n "$extra" ] || [ "$failed" != 0 ] || [ -n "$twice" ] || ! grep -qx 'FIXTURE END 0' <<< "$lines"; then
  printf 'CHECK FAIL %s: %s failed\n' "$log" "$failed"
  printf '  missing (expected, did not pass): %s\n' "${missing:-none}" | sed '2,$s/^/    /'
  printf '  unexpected (passed, not in %s): %s\n' "$(basename "$expected_file")" "${extra:-none}" | sed '2,$s/^/    /'
  printf '  reported twice: %s\n' "${twice:-none}"
  printf '  end line: %s\n' "$(grep '^FIXTURE END' <<< "$lines" || echo none)"
  exit 1
fi
if swallowed=$(grep -nE 'Could not pass event .* to |Task #[0-9]+ for .* generated an exception' "$log"); then
  printf 'CHECK FAIL %s: a plugin threw an exception\n%s\n' "$log" "$swallowed"
  exit 1
fi
printf 'CHECK PASS %s: %s checks\n' "$log" "$(grep -c . <<< "$passed")"
