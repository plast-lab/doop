#!/bin/sh
# Rebuilds 146-boot-aop.jar and 146-boot-aop-off.jar (the same application, the latter with
# spring.aop.auto=false in its application.properties) and 146-boot-aop-lib.jar (Spring, Spring
# Boot and AspectJ stubs, with Boot's AopAutoConfiguration as it is, listed in
# META-INF/spring/...AutoConfiguration.imports) from src/, off/ and lib/src/ (needs JDK 17+). The
# jars are committed: the test analyzes them as is. Entries are sorted and timestamps fixed, so a
# rebuild gives the same bytes.
set -e
cd "$(dirname "$0")"
rm -rf tmp && mkdir tmp
# jarof <dir> <jar>: a jar of <dir>'s files, sorted, fixed dates
jarof() { ( cd "$1" && find . -type f | sed 's|^\./||' | LC_ALL=C sort > ../files.txt && jar --create --date=1980-02-01T00:00:02Z --file "$OLDPWD/$2" @../files.txt ) && rm -f "$1/../files.txt"; }
javac -g --release 8 -d tmp/lib $(find lib/src -name '*.java' | LC_ALL=C sort)
cp -R lib/src/META-INF tmp/lib/   # Boot's auto-configuration list
javac -g --release 8 -cp tmp/lib -d tmp/classes $(find src/main/java -name '*.java' | LC_ALL=C sort)
jarof tmp/lib 146-boot-aop-lib.jar
jarof tmp/classes 146-boot-aop.jar
cp off/application.properties tmp/classes/
jarof tmp/classes 146-boot-aop-off.jar
rm -rf tmp
