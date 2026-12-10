package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 147 (--open-programs jackee): Spring AOP hands out a JDK proxy of an advised bean with
 * interfaces (@EnableAspectJAutoProxy, no class proxying). Client's Service field gets the proxy;
 * its ServiceImpl field gets nothing (the proxy implements Service only); a call through the proxy
 * runs ServiceImpl.make and is advised, while ServiceImpl.viaSelf's call on itself is not, so the
 * advice sees only the Tag that Client passes.
 */
class TestJdkProxy extends DoopSpec {

    def "Test 147 (JDK proxies of advised beans)"() {
        when:
        String dir = 'tests/147-jdk-proxy'
        Analysis analysis = analyzeTest('147-jdk-proxy', "${dir}/147-jdk-proxy.jar",
                    ['-l', "${dir}/147-jdk-proxy-lib.jar", '--open-programs', 'jackee',
                     '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-147-jdk-proxy')
        Map<String, Set<String>> pointsTo = [:].withDefault { [] as Set }
        new File("${analysis.database}/VarPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[3].startsWith('<app.')) pointsTo[t[3]] << t[1]
        }
        Set<String> slots = new File("${analysis.database}/InjectedWith.csv").readLines()
            .collect { it.split('\t')[2] } as Set
        Set<String> edges = new File("${analysis.database}/CallGraphEdge.csv").readLines()
            .collect { it.split('\t') }.collect { "${it[1]} -> ${it[3]}".toString() } as Set

        then:
        pointsTo['<app.Client: void afterPropertiesSet()>/$stack2'] == ['<<jdk-proxy app.ServiceImpl::MockObject>>'] as Set
        slots.contains('<app.Client: app.Service service>')
        !slots.contains('<app.Client: app.ServiceImpl impl>')
        edges.contains('<app.Client: void afterPropertiesSet()>/app.Service.make/0 -> <app.ServiceImpl: app.Tag make(app.Tag)>')
        pointsTo['<app.Asp: void before(app.Tag)>/t#_0'] == ['<app.Client: void afterPropertiesSet()>/new app.Tag/0'] as Set
    }
}
