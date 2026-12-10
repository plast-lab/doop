package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 136 (--open-programs jackee): a Spring Data repository is a bean, a proxy
 * implementing the repository interface. It is injected into an @Autowired field
 * of the interface's type, and a default method of the interface runs on it (here
 * calling a query method, whose result is the domain type's entity).
 */
class TestSpringDataRepositoryBean extends DoopSpec {

    static List<List<String>> rows(Analysis analysis, String file) {
        new File("${analysis.database}/${file}").readLines().collect { it.split('\t') as List<String> }
    }

    def "Test 136 (a Spring Data repository is a proxy bean)"() {
        when:
        String dir = 'tests/136-spring-data-repository-bean'
        Analysis analysis = analyzeTest('136-spring-data-repository-bean', "${dir}/136-spring-data-repository-bean.jar",
                                        ['-l', "${dir}/136-spring-data-repository-bean-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-136-spring-data-repository-bean')
        String proxy = 'app.ZoneRepository::MockObject'
        Set<String> fieldValues = rows(analysis, 'InstanceFieldPointsTo.csv')
            .findAll { it[2] == '<app.ZoneController: app.ZoneRepository zones>' }.collect { it[1] } as Set
        List<List<String>> edges = rows(analysis, 'CallGraphEdge.csv')

        then:
        fieldValues == [proxy] as Set
        edges.any { it[1].startsWith('<app.ZoneController: java.lang.String first()>') && it[3] == '<app.ZoneRepository: java.lang.String firstCode()>' }
        edges.any { it[1].startsWith('<app.ZoneRepository: java.lang.String firstCode()>') && it[3] == '<app.Zone: java.lang.String code()>' }
        !rows(analysis, 'UnresolvedInjection.csv').any { it[0].contains('zones') }
    }
}
