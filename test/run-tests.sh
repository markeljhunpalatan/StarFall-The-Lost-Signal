#!/bin/sh
# Compiles the game and its tests, then runs the tests (see test/starlightrescue/RunTests.java).
#   test/run-tests.sh                       every test
#   test/run-tests.sh BossTest NebulaTest   just these
#   test/run-tests.sh --jobs 1              one at a time
cd "$(dirname "$0")/.." || exit 1
rm -rf build/classes build/test-classes
mkdir -p build/classes build/test-classes
javac -nowarn -encoding UTF-8 -d build/classes src/starlightrescue/*.java || exit 1
javac -nowarn -encoding UTF-8 -cp build/classes -d build/test-classes test/starlightrescue/*.java || exit 1
java -cp build/classes:build/test-classes starlightrescue.RunTests "$@"
