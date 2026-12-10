#!/usr/bin/env bash
# Runs Doop's full Gradle test suite (the root :test task, which `./gradlew build` skips)
# on a self-hosted runner. Called by .github/workflows/ursa-tests.yml from the repository root.
#
# Needs: DOOP_BENCHMARKS (a clone of plast-lab/doop-benchmarks, with
# merge-split-files.sh and Android/fetch-android-platforms.sh run), souffle on PATH,
# and CI_WORK, a directory on disk (not tmpfs: ~200 GB of outputs and caches).
set -euo pipefail
B=${DOOP_BENCHMARKS:?set DOOP_BENCHMARKS to a doop-benchmarks clone}
W=${CI_WORK:?set CI_WORK to a work directory on disk}
TREE=$(pwd)

rm -rf "${W:?}"/out "${W:?}"/cache "${W:?}"/tmp "${W:?}"/platforms "${W:?}"/all-tests
mkdir -p "$W/out" "$W/cache" "$W/tmp" "$W/platforms/Android" "$W/all-tests"

# Platforms library: the JREs and Android platforms of doop-benchmarks.
ln -s "$B/JREs" "$W/platforms/JREs"
ln -s "$B/Android/fulljars" "$W/platforms/Android/fulljars"
ln -s "$B/Android/extra-libs" "$W/platforms/Android/extra-libs"

# Test programs: the server-analysis tests read one directory, but the programs are
# in doop-benchmarks/doop-tests and in this repository's tests/ (which take priority).
for d in "$B"/doop-tests/*/ "$TREE"/tests/*/; do
    ln -sfn "${d%/}" "$W/all-tests/$(basename "$d")"
done

export DOOP_PLATFORMS_LIB=$W/platforms SERVER_ANALYSIS_TESTS_DIR=$W/all-tests DOOP_BENCHMARKS=$B \
       DOOP_OUT=$W/out DOOP_CACHE=$W/cache DOOP_TMP=$W/tmp GRADLE_OPTS=-Dorg.gradle.daemon=false

# The repository's test programs (subprojects tests:*).
./gradlew -q jar $(sed -n "s/^include '\(tests:[^']*\)'.*/:\1:jar/p" settings.gradle)

# Test failures are judged by check-test-results.py against src/test/known-failures.txt.
./gradlew --continue :test || echo "gradle exit status $?"
