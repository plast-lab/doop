#!/bin/sh
# Rebuilds 145-websocket-callers.jar (application) and 145-websocket-callers-lib.jar (Jakarta
# WebSocket API stubs) from src/ and lib/src/ (needs JDK 17+). The jars are committed: the test analyzes them as is. Entries are
# sorted and timestamps fixed, so a rebuild gives the same bytes.
set -e
cd "$(dirname "$0")"
rm -rf tmp && mkdir tmp
# jarof <dir> <jar>: a jar of <dir>'s files, sorted, fixed dates
jarof() { ( cd "$1" && find . -type f | sed 's|^\./||' | LC_ALL=C sort > ../files.txt && jar --create --date=1980-02-01T00:00:02Z --file "$OLDPWD/$2" @../files.txt ) && rm -f "$1/../files.txt"; }
javac -g --release 8 -d tmp/lib $(find lib/src -name '*.java' | LC_ALL=C sort)
javac -g --release 8 -cp tmp/lib -d tmp/classes $(find src/main/java -name '*.java' | LC_ALL=C sort)
jarof tmp/lib 145-websocket-callers-lib.jar
jarof tmp/classes 145-websocket-callers.jar
rm -rf tmp
