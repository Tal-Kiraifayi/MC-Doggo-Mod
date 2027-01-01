#!/usr/bin/env bash
set -euo pipefail

# Usage: check-unusable-log.sh <unusable-ids.txt> <boot-1.log> <boot-2.log>
# Passes only when, in the second server run, the warning for the bad wolf's id appears exactly once, none
# appears for the good wolf or for any other wolf, and the fixture reports both stored values unchanged.
ids=$1
boot1=$2
boot2=$3
status=0
fail() { printf 'CHECK FAIL %s\n' "$1"; status=1; }
pass() { printf 'CHECK PASS %s\n' "$1"; }

bad=$(sed -n 's/^bad //p' "$ids")
good=$(sed -n 's/^good //p' "$ids")
nontext=$(sed -n 's/^nontext //p' "$ids")   # Paper only; empty on NeoForge
if [ -z "$bad" ] || [ -z "$good" ]; then
  fail "the fixture wrote no wolf ids"
  exit 1
fi
phrase='Unusable Doggo profile \(stored value retained\)'
count() { grep -cE "$1" "$2" || true; }

for boot in 1 2; do
  if [ "$boot" = 1 ]; then log=$boot1; else log=$boot2; fi
  grep -q 'FIXTURE END 0' "$log" && pass "boot $boot: fixture ended with 0 failures" || fail "boot $boot: no 'FIXTURE END 0'"
  [ "$(count "Wolf $good: $phrase" "$log")" = 0 ] && pass "boot $boot: no warning for the good wolf" \
    || fail "boot $boot: warning for the good wolf"
done
grep -q 'FIXTURE PASS seeded one unusable and one usable profile' "$boot1" \
  && pass "boot 1: both wolves seeded" || fail "boot 1: wolves not seeded"
[ "$(count "Wolf $bad: $phrase" "$boot1")" -le 1 ] && pass "boot 1: at most one warning for the bad wolf" \
  || fail "boot 1: more than one warning for the bad wolf"

# The non-text wolf is judged in boot 2 only, and cannot be judged in boot 1: the fixture spawns it after the plugin
# has been enabled and the game's entity-load event does not fire for a spawn, so the adapter never reads it in boot 1.
# The only boot-1 claim that holds is the upper bound below.
if [ -n "$nontext" ]; then
  [ "$(count "Wolf $nontext: $phrase" "$boot1")" -le 1 ] && pass "boot 1: at most one warning for the non-text wolf" \
    || fail "boot 1: more than one warning for the non-text wolf"
fi

[ "$(count "Wolf $bad: $phrase" "$boot2")" = 1 ] && pass "boot 2: exactly one warning for the bad wolf" \
  || fail "boot 2: the bad wolf's warning did not appear exactly once"
expected=1
if [ -n "$nontext" ]; then
  expected=2
  [ "$(count "Wolf $nontext: $phrase" "$boot2")" = 1 ] && pass "boot 2: exactly one warning for the non-text wolf" \
    || fail "boot 2: the non-text wolf's warning did not appear exactly once"
  grep -q "FIXTURE PASS nontext wolf found with its stored value unchanged" "$boot2" && pass "boot 2: non-text value unchanged" \
    || fail "boot 2: non-text value check missing"
fi
[ "$(count "$phrase" "$boot2")" = "$expected" ] && pass "boot 2: no warning for any other wolf" \
  || fail "boot 2: the number of unusable-profile warnings is not $expected"
for line in 'bad wolf still tame' 'good wolf still tame' 'bad wolf found with its stored value unchanged' 'good wolf found with its stored value unchanged'; do
  grep -q "FIXTURE PASS $line" "$boot2" && pass "boot 2: $line" || fail "boot 2: $line missing"
done
exit "$status"
