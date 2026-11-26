#!/bin/sh
# Rebuilds 132-xml-property-setter.jar from src/ (classes and the Spring XML
# configuration; needs JDK 17+). The jar is committed: the test analyzes it as
# is. Entries are sorted and timestamps fixed, so a rebuild gives the same bytes.
set -e
cd "$(dirname "$0")"
rm -rf tmp && mkdir tmp
# jarof <dir> <jar> [manifest]: a jar of <dir>'s files, sorted, fixed dates
jarof() { ( cd "$1" && find . -type f | sed 's|^\./||' | LC_ALL=C sort > ../files.txt && jar --create --date=1980-02-01T00:00:02Z --file "$OLDPWD/$2" ${3:+--manifest "$OLDPWD/$3"} @../files.txt ) && rm -f "$1/../files.txt"; }
javac -g --release 8 -d tmp/classes $(find src/main/java -name '*.java' | LC_ALL=C sort)
cp -r src/main/resources/. tmp/classes/
jarof tmp/classes 132-xml-property-setter.jar
rm -rf tmp
