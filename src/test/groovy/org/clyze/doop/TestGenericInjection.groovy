package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 137 (--open-programs jackee): an @Autowired field of a parameterized type
 * gets the bean whose type arguments match, resolved through the bean's hierarchy,
 * as Spring's GenericTypeAwareAutowireCandidateResolver does: Mapper<A, RA> among
 * three Mapper beans, Mapper<C, RC> through a generic base class, Mapper<B, ? extends
 * Object> with a wildcard, and CrudRepository<Zone, Long> among two repositories.
 * No field is named after its bean, so the by-name tie-break cannot decide.
 */
class TestGenericInjection extends DoopSpec {

    def "Test 137 (injection by generic type arguments)"() {
        when:
        String dir = 'tests/137-generic-injection'
        Analysis analysis = analyzeTest('137-generic-injection', "${dir}/137-generic-injection.jar",
                                        ['-l', "${dir}/137-generic-injection-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-137-generic-injection')
        Map<String, Set<String>> field = [:].withDefault { [] as Set }
        new File("${analysis.database}/InstanceFieldPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[2].startsWith('<app.Converters: ')) field[t[2]] << t[1]
        }
        List<String> unresolved = new File("${analysis.database}/UnresolvedInjection.csv").readLines()

        then:
        field['<app.Converters: app.Mapper first>'] == ['app.AMapper::MockObject'] as Set
        field['<app.Converters: app.Mapper second>'] == ['app.CMapper::MockObject'] as Set
        field['<app.Converters: app.Mapper third>'] == ['app.BMapper::MockObject'] as Set
        field['<app.Converters: org.springframework.data.repository.CrudRepository fourth>'] == ['app.ZoneRepository::MockObject'] as Set
        !unresolved.any { it.startsWith('<app.Converters: ') }
    }
}
