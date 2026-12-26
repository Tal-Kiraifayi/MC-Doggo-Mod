#!/usr/bin/env bash
# Builds the core main classes and jar with plain javac, with no dependency download.
# It does not run the tests: they are JUnit 5 and run under Gradle (`./gradlew :core:test`).
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")"

compile() {
    if command -v javac >/dev/null; then
        javac --release 25 "$@"
    else
        java -m jdk.compiler/com.sun.tools.javac.Main -source 25 -target 25 "$@"
    fi
}

package_jar() {
    if command -v jar >/dev/null; then
        jar "$@"
    else
        java -m jdk.jartool/sun.tools.jar.Main "$@"
    fi
}

mkdir -p build
staging=$(mktemp -d build/core.XXXXXXXX)
trap 'rm -rf -- "$staging"' EXIT
mkdir -p "$staging/main"

mapfile -d '' -t main_sources < <(find src/main/java -name '*.java' -print0)
compile -Xlint:all -Werror -d "$staging/main" "${main_sources[@]}"
package_jar --create --file "$staging/dog-core.jar" -C "$staging/main" . -C src/main/resources .
mv -- "$staging/dog-core.jar" build/dog-core.jar
echo "Built core/build/dog-core.jar"
