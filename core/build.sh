#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")"

compile() {
    if command -v javac >/dev/null; then
        javac --release 21 "$@"
    else
        java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 "$@"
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
mkdir -p "$staging/main" "$staging/test"

mapfile -d '' -t main_sources < <(find src/main/java -name '*.java' -print0)
mapfile -d '' -t test_sources < <(find src/test/java -name '*.java' -print0)
compile -Xlint:all -Werror -d "$staging/main" "${main_sources[@]}"
package_jar --create --file "$staging/dog-core.jar" -C "$staging/main" . -C src/main/resources .
compile -Xlint:all -Werror -cp "$staging/dog-core.jar" -d "$staging/test" "${test_sources[@]}"
java -cp "$staging/dog-core.jar:$staging/test" dev.dogbreeds.core.DogInitializerTest
mv -- "$staging/dog-core.jar" build/dog-core.jar
echo "Built core/build/dog-core.jar"
