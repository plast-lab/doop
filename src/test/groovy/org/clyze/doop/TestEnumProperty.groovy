package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.PendingFeature
import spock.lang.Specification

/**
 * Test 133 (--open-programs jackee): Hibernate and Jackson build the converter
 * of an enum-typed property from the enum's constants, which calls its values()
 * reflectively. values() is reachable for the enum of an entity's field
 * (Status) and of a field a response type inherits (Color), not for the enum
 * of a static field (Level) or of no field (Unused).
 */
class TestEnumProperty extends DoopSpec {

    // Pending: JackEE has no data-binding model yet (Jackson / Hibernate property binding).
    @PendingFeature
    def "Test 133 (enum-typed properties of serialized types call values())"() {
        when:
        String dir = 'tests/133-enum-property'
        Analysis analysis = analyzeTest('133-enum-property', "${dir}/133-enum-property.jar",
                                        ['-l', "${dir}/133-enum-property-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8'] + souffleInterpreter, 'context-insensitive', 'test-133-enum-property')
        List<String> reachable = new File("${analysis.database}/Reachable.csv").readLines()

        then:
        reachable.contains('<app.Status: app.Status[] values()>')
        reachable.contains('<app.Color: app.Color[] values()>')
        !reachable.contains('<app.Level: app.Level[] values()>')
        !reachable.contains('<app.Unused: app.Unused[] values()>')
    }
}
