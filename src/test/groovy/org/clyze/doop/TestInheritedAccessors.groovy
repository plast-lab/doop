package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 131 (--open-programs jackee): a controller's response is serialized with
 * the accessors its class inherits (Paged.getTotal), but not with one the class
 * overrides (Paged.getSize).
 */
class TestInheritedAccessors extends DoopSpec {

    def "Test 131 (serialization uses inherited accessors)"() {
        when:
        String dir = 'tests/131-inherited-accessors'
        Analysis analysis = analyzeTest('131-inherited-accessors', "${dir}/131-inherited-accessors.jar",
                                        ['-l', "${dir}/131-inherited-accessors-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-131-inherited-accessors')
        List<String> reachable = new File("${analysis.database}/Reachable.csv").readLines()

        then:
        reachable.contains('<app.Paged: int getTotal()>')
        reachable.contains('<app.ItemPage: int getSize()>')
        !reachable.contains('<app.Paged: int getSize()>')
    }
}
