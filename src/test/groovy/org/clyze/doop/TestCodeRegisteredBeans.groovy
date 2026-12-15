package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 152 (--open-programs jackee): beans registered in code. App imports two registrars. AppRegistrar registers
 * a GenericBeanDefinition whose class it sets (Clock) and a RootBeanDefinition built from a class literal
 * (Reporter); the library's Packages.Registrar calls a static helper that registers a definition whose own
 * constructor sets the class (Holder), as Boot's AutoConfigurationPackages does. Client's fields get those beans;
 * Unused, whose class literal the registrar uses for something else, is no bean: its field is the only unresolved one.
 */
class TestCodeRegisteredBeans extends DoopSpec {

    def "Test 152 (beans registered in code)"() {
        when:
        String dir = 'tests/152-code-registered-beans'
        Analysis analysis = analyzeTest('152-code-registered-beans', "${dir}/152-code-registered-beans.jar",
                                        ['-l', "${dir}/152-code-registered-beans-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-152-code-registered-beans')
        Map<String, Set<String>> field = [:].withDefault { [] as Set }
        new File("${analysis.database}/InstanceFieldPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[2].startsWith('<app.Client: ')) field[t[2]] << t[1]
        }
        List<String> unresolved = new File("${analysis.database}/UnresolvedInjection.csv").readLines()

        then:
        field['<app.Client: app.Clock clock>'] == ['app.Clock::MockObject'] as Set
        field['<app.Client: app.Reporter reporter>'] == ['app.Reporter::MockObject'] as Set
        field['<app.Client: org.example.lib.Packages$Holder packages>'] == ['org.example.lib.Packages$Holder::MockObject'] as Set
        unresolved == ['<app.Client: app.Unused unused>\tfield\tno-candidate']
    }
}
