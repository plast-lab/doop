package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 154 (--open-programs jackee): Spring Data JPA forwards a repository's JpaSpecificationExecutor
 * methods to its base implementation, SimpleJpaRepository, an object Spring Data makes that is no
 * bean. Its code calls back the Specification the program passes: a lambda capturing a criteria
 * object, and an instance of a Specification class. A Specification no repository gets stays
 * unreached, and the base implementation is injected nowhere.
 */
class TestSpringDataSpecification extends DoopSpec {

    static List<List<String>> rows(Analysis analysis, String file) {
        new File("${analysis.database}/${file}").readLines().collect { it.split('\t') as List<String> }
    }

    def "Test 154 (Spring Data JPA calls back the Specifications the program passes)"() {
        when:
        String dir = 'tests/154-spring-data-specification'
        Analysis analysis = analyzeTest('154-spring-data-specification', "${dir}/154-spring-data-specification.jar",
                                        ['-l', "${dir}/154-spring-data-specification-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-154-spring-data-specification')
        String base = 'org.springframework.data.jpa.repository.support.SimpleJpaRepository'
        String apply = "<${base}: javax.persistence.criteria.Root applySpecificationToCriteria(org.springframework.data.jpa.domain.Specification,javax.persistence.criteria.CriteriaQuery)>"
        Set<String> reachable = rows(analysis, 'Reachable.csv').collect { it[0] } as Set
        List<List<String>> edges = rows(analysis, 'CallGraphEdge.csv')
        Set<String> fieldValues = rows(analysis, 'InstanceFieldPointsTo.csv')
            .findAll { it[2] == '<app.ZoneController: app.ZoneRepository zones>' }.collect { it[1] } as Set

        then:
        edges.any { it[1].startsWith('<app.ZoneController: int list()>') && it[3] == "<${base}: java.util.List findAll(org.springframework.data.jpa.domain.Specification)>" }
        edges.any { it[1].startsWith('<app.ZoneController: long count()>') && it[3] == "<${base}: long count(org.springframework.data.jpa.domain.Specification)>" }
        edges.any { it[1].startsWith(apply) && it[3] == '<app.CodeSpec: javax.persistence.criteria.Predicate toPredicate(javax.persistence.criteria.Root,javax.persistence.criteria.CriteriaQuery,javax.persistence.criteria.CriteriaBuilder)>' }
        reachable.any { it.startsWith('<app.ZoneController: javax.persistence.criteria.Predicate lambda$list$') }
        '<app.QueryHelp: javax.persistence.criteria.Predicate getPredicate(javax.persistence.criteria.Root,app.ZoneCriteria,javax.persistence.criteria.CriteriaBuilder)>' in reachable
        '<app.ZoneCriteria: java.lang.String getName()>' in reachable
        '<app.ZoneCriteria: java.lang.String getCode()>' in reachable
        !reachable.any { it.startsWith('<app.UnusedSpec: javax.persistence.criteria.Predicate toPredicate(') }
        fieldValues == ['app.ZoneRepository::MockObject'] as Set
    }
}
