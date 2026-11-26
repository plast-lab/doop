package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 132 (--open-programs jackee): the container sets a Spring XML bean's
 * <property name="p"> through its setter setP, so the setters of the configured
 * properties run (and what they call); a setter no property names does not.
 */
class TestXmlPropertySetter extends DoopSpec {

    def "Test 132 (XML bean properties are set through their setters)"() {
        when:
        String dir = 'tests/132-xml-property-setter'
        Analysis analysis = analyzeTest('132-xml-property-setter', "${dir}/132-xml-property-setter.jar",
                                        ['--open-programs', 'jackee', '--platform', 'java_8'] + souffleInterpreter,
                                        'context-insensitive', 'test-132-xml-property-setter')
        List<String> reachable = new File("${analysis.database}/Reachable.csv").readLines()

        then:
        reachable.contains('<app.Encryption: void setSecretKey(java.lang.String)>')
        reachable.contains('<app.Keys: byte[] derive(java.lang.String)>')
        reachable.contains('<app.Encryption: void setAlgorithm(java.lang.String)>')
        !reachable.contains('<app.Encryption: void setUnused(java.lang.String)>')
    }
}
