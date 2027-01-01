#!/usr/bin/env bash
set -euo pipefail

# Usage: check-own-errors.sh <boot.log>
# Passes only when the server's log of a whole run (start, the checks, disable, stop) holds no error of ours: no line of
# level ERROR, SEVERE or FATAL that names the plugin or mod, and no stack frame of our code. A warning is not an error.
# The fixture's result lines are left out, because check-fixture-log.sh judges them; any other line that says FIXTURE counts.
# The assertion proves itself: the same test is run on a copy of the log with planted lines of both platforms' formats,
# and the check fails if the planted lines are not all found.
log=$1
# NeoForge's console shortens logger names to de.do.ne.DoggoMod (%c{2.}); the long form is in stack frames and files.
ours='MCDoggoMod|mc_doggo_mod|dev\.dogbreeds|de\.do\.[a-z]+\.'
level='(ERROR|SEVERE|FATAL)\]'
frame='^[[:space:]]+at .*dev\.dogbreeds\.'
fixture_result='FIXTURE (PASS|FAIL|END) '

errors_of_ours() {
  { grep -nE "$level.*($ours)|$frame" "$1" || true; } | { grep -vE "$fixture_result" || true; }
}

planted_lines() {
  printf '%s\n' '[00:00:00 ERROR]: [MCDoggoMod] planted Paper error'
  printf '%s\n' '[01Jan2027 00:00:00.000] [Server thread/ERROR] [mc_doggo_mod/]: planted NeoForge error'
  printf '%s\n' '[01Jan2027 00:00:00.000] [Server thread/ERROR] [de.do.ne.DoggoMod/]: planted short logger name'
  printf '%s\n' '[00:00:00 ERROR]: [MCDoggoMod] planted error about a dog named FIXTURE dog'
  printf '\tat MCDoggoMod-1.jar//dev.dogbreeds.paper.DoggoPlugin.onDisable(DoggoPlugin.java:1)\n'
}

prove_the_assertion_can_fail() {
  local copy found wanted
  copy=$(mktemp)
  cp "$log" "$copy"
  planted_lines >> "$copy"
  found=$(errors_of_ours "$copy" | grep -c 'planted\|onDisable(DoggoPlugin.java:1)' || true)
  wanted=$(planted_lines | grep -c .)
  rm -f "$copy"
  if [ "$found" != "$wanted" ]; then
    printf 'CHECK FAIL %s: the assertion found %s of %s planted lines\n' "$log" "$found" "$wanted"
    return 1
  fi
  printf 'CHECK PASS %s: the assertion finds all %s planted lines\n' "$log" "$wanted"
}

errors=$(errors_of_ours "$log")
if [ -n "$errors" ]; then
  printf 'CHECK FAIL %s: the log holds an error of ours\n%s\n' "$log" "$errors"
  exit 1
fi
printf 'CHECK PASS %s: no error or stack trace of ours\n' "$log"
prove_the_assertion_can_fail
