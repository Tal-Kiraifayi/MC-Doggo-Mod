#!/usr/bin/env bash
set -euo pipefail

# Usage: compare_jar_sha256.sh <jar> <expected-sha256>
# Exit 0 only when the jar exists and its SHA-256 equals the expected one. An empty expected value, a missing
# jar or an unequal hash stops the release: the JAR that is published must be the JAR the server checks tested.
jar=${1:?Usage: compare_jar_sha256.sh <jar> <expected-sha256>}
expected=${2-}
if [ -z "$expected" ]; then
  echo "STOP: the server checks gave no SHA-256 for $jar."
  exit 1
fi
if [ ! -s "$jar" ]; then
  echo "STOP: $jar is missing or empty."
  exit 1
fi
actual=$(sha256sum "$jar" | cut -d' ' -f1)
if [ "$actual" != "$expected" ]; then
  echo "STOP: $jar has SHA-256 $actual, the server checks tested $expected."
  exit 1
fi
echo "$jar: SHA-256 $actual equals the JAR the server checks tested."
