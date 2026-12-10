package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 129 (--open-programs jackee): a call of a fragment method on a Spring
 * Data repository goes to the fragment's implementation bean (<repository>Impl),
 * not to another implementation of the fragment, and its result flows back. The
 * bean is a mock of an application class, so its class is initialized. Spring
 * Data creates an implementation as a bean even without a stereotype
 * annotation: StampFragmentImpl (<fragment>Impl), the single implementation of
 * a second fragment, has its constructor run and receives the call; so does
 * LooseRepositoryImpl, found by name though its repository extends none of its
 * interfaces. The
 * repository's query methods return its domain type's entities (Item, the type
 * argument of Repository<Item, Long>): the entity itself, or a list holding it.
 */
class TestSpringDataFragment extends DoopSpec {

    def "Test 129 (Spring Data repository fragments delegate to their Impl)"() {
        when:
        String dir = 'tests/129-spring-data-fragment'
        Analysis analysis = analyzeTest('129-spring-data-fragment', "${dir}/129-spring-data-fragment.jar",
                                        ['-l', "${dir}/129-spring-data-fragment-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-129-spring-data-fragment')
        String call = '<app.ItemController: java.lang.String item(java.lang.String)>/app.ItemRepository.findSpecial/0'
        Set<String> targets = new File("${analysis.database}/CallGraphEdge.csv").readLines()
            .collect { it.split('\t') }.findAll { it[1] == call }.collect { it[3] } as Set
        String stampCall = '<app.ItemController: java.lang.String stamp(java.lang.String)>/app.ItemRepository.stamp/0'
        Set<String> stampTargets = new File("${analysis.database}/CallGraphEdge.csv").readLines()
            .collect { it.split('\t') }.findAll { it[1] == stampCall }.collect { it[3] } as Set
        List<String> reachable = new File("${analysis.database}/Reachable.csv").readLines()
        Map<String, Set<String>> pointsTo = [:].withDefault { [] as Set }
        new File("${analysis.database}/VarPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[3].startsWith('<app.ItemController: ')) pointsTo[t[3]] << t[1]
        }
        Set<String> nameCallers = new File("${analysis.database}/CallGraphEdge.csv").readLines()
            .collect { it.split('\t') }.findAll { it[3] == '<app.Item: java.lang.String name()>' }.collect { it[1] } as Set

        then:
        targets == ['<app.ItemRepositoryImpl: app.Item findSpecial(java.lang.String)>'] as Set
        nameCallers.contains('<app.ItemController: java.lang.String item(java.lang.String)>/app.Item.name/0')
        reachable.contains('<app.ItemRepositoryImpl: void <clinit>()>')
        reachable.contains('<app.StampFragmentImpl: void <init>()>')
        reachable.contains('<app.Audit: void record()>')
        reachable.contains('<app.Audit: void loose()>')
        stampTargets == ['<app.StampFragmentImpl: java.lang.String stamp(app.Item)>'] as Set
        // items.findByName(name) and items.findByKind(kind)
        pointsTo['<app.ItemController: java.lang.String label(java.lang.String)>/$stack3'].contains('app.Item::MockObject')
        pointsTo['<app.ItemController: int weight(java.lang.String)>/$stack3'].contains('<<spring-data list app.Item>>')
    }
}
