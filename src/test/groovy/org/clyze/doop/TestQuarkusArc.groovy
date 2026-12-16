package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 153 (--open-programs jackee): Quarkus ArC, against Jakarta and Quarkus stubs. Main is the QuarkusApplication
 * entry point. Root has a single-parameter constructor without @Inject (Dep), a @Named("fast") field without @Inject
 * (Fast, not Slow) and an @Inject Conn that only the producer method of Conns supplies; Conns has no bean-defining
 * annotation, so the field holds the producer's own object. Starter is a @Startup bean nothing injects; ArC still
 * creates it, so its field is injected. Arc is in the stubs because every Quarkus application ships it, and it is
 * what makes the CDI container present. Each case matches the Quarkus 3.15 runtime heap of the
 * corresponding capture battery app (capture/battery-q).
 */
class TestQuarkusArc extends DoopSpec {

    def "Test 153 (Quarkus ArC)"() {
        when:
        String dir = 'tests/153-quarkus-arc'
        Analysis analysis = analyzeTest('153-quarkus-arc', "${dir}/153-quarkus-arc.jar",
                                        ['-l', "${dir}/153-quarkus-arc-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-153-quarkus-arc')
        Map<String, Set<String>> field = [:].withDefault { [] as Set }
        new File("${analysis.database}/InstanceFieldPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[2].startsWith('<app.')) field[t[2]] << t[1]
        }
        // Injections the container makes (so a field-mock fallback of the same class cannot pass for one)
        Set<String> injected = new File("${analysis.database}/InjectedWith.csv").readLines().collect {
            String[] t = it.split('\t'); "${t[2]} <- ${t[3]}".toString()
        } as Set
        List<String> unresolved = new File("${analysis.database}/UnresolvedInjection.csv").readLines()

        then:
        injected == ['<app.Main: app.Root root> <- app.Root',
                     '<app.Starter: app.Dep dep> <- app.Dep',
                     '<app.Root: void <init>(app.Dep)>/@parameter0 <- app.Dep',
                     '<app.Root: app.Svc svc> <- app.Fast',
                     '<app.Root: app.Conn conn> <- <app.Conns: app.Conn conn()>'] as Set
        field['<app.Main: app.Root root>'] == ['app.Root::MockObject'] as Set
        field['<app.Root: app.Dep dep>'] == ['app.Dep::MockObject'] as Set
        field['<app.Root: app.Svc svc>'] == ['app.Fast::MockObject'] as Set
        field['<app.Root: app.Conn conn>'] == ['<app.Conns: app.Conn conn()>/new app.Conn/0'] as Set
        field['<app.Starter: app.Dep dep>'] == ['app.Dep::MockObject'] as Set
        unresolved == []
    }
}
