package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 129 (--open-programs jackee): a call of a fragment method on a Spring
 * Data repository goes to the fragment's implementation bean (<repository>Impl),
 * not to another implementation of the fragment, and its result flows back. The
 * bean is a mock of an application class, so its class is initialized.
 */
class TestSpringDataFragment extends DoopSpec {

    def "Test 129 (Spring Data repository fragments delegate to their Impl)"() {
        when:
        String dir = 'tests/129-spring-data-fragment'
        Analysis analysis = analyzeTest('129-spring-data-fragment', "${dir}/129-spring-data-fragment.jar",
                                        ['-l', "${dir}/129-spring-data-fragment-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8'] + souffleInterpreter, 'context-insensitive', 'test-129-spring-data-fragment')
        String call = '<app.ItemController: java.lang.String item(java.lang.String)>/app.ItemRepository.findSpecial/0'
        Set<String> targets = new File("${analysis.database}/CallGraphEdge.csv").readLines()
            .collect { it.split('\t') }.findAll { it[1] == call }.collect { it[3] } as Set
        Set<String> nameCallers = new File("${analysis.database}/CallGraphEdge.csv").readLines()
            .collect { it.split('\t') }.findAll { it[3] == '<app.Item: java.lang.String name()>' }.collect { it[1] } as Set

        then:
        targets == ['<app.ItemRepositoryImpl: app.Item findSpecial(java.lang.String)>'] as Set
        nameCallers.contains('<app.ItemController: java.lang.String item(java.lang.String)>/app.Item.name/0')
        new File("${analysis.database}/Reachable.csv").readLines().contains('<app.ItemRepositoryImpl: void <clinit>()>')
    }
}
