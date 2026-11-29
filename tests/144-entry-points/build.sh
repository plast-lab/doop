#!/bin/sh
# Rebuilds 144-entry-points.jar from src/main and 144-entry-points-app.jar from src/app
# (needs JDK 17+). The jars are committed: the test analyzes them as they are. Entries are sorted and timestamps fixed, so a rebuild
# gives the same bytes.
set -e
cd "$(dirname "$0")"
rm -rf tmp && mkdir tmp
# jarof <dir> <jar> [manifest]: a jar of <dir>'s files, sorted, fixed dates
jarof() { ( cd "$1" && find . -type f | sed 's|^\./||' | LC_ALL=C sort > ../files.txt && jar --create --date=1980-02-01T00:00:02Z --file "$OLDPWD/$2" ${3:+--manifest "$OLDPWD/$3"} @../files.txt ) && rm -f "$1/../files.txt"; }
javac -g --release 8 -d tmp/classes $(find src/main/java -name '*.java' | LC_ALL=C sort)
printf 'Manifest-Version: 1.0\nMain-Class: Main\n' > tmp/main.mf
jarof tmp/classes 144-entry-points.jar tmp/main.mf
javac -g --release 8 -d tmp/app src/app/java/App.java
jarof tmp/app 144-entry-points-app.jar
rm -rf tmp
