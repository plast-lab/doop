package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 146 (--open-programs jackee): Spring Boot turns Spring AOP on through AopAutoConfiguration's
 * member configuration classes, which carry @EnableAspectJAutoProxy under their conditions
 * (AspectJ's weaver present, spring.aop.auto, spring.aop.proxy-target-class). With it on, Asp's
 * @AfterReturning advice gets what the advised Svc.make returns; with spring.aop.auto=false
 * (146-boot-aop-off.jar) no advice runs.
 */
class TestBootAop extends DoopSpec {

    Analysis analyze(String id, String app) {
        String dir = 'tests/146-boot-aop'
        analyzeTest(id, "${dir}/${app}", ['-l', "${dir}/146-boot-aop-lib.jar", '--open-programs', 'jackee',
                     '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', "test-" + id)
    }

    static Set<String> pointsTo(Analysis analysis, String var) {
        Set<String> values = [] as Set
        new File("${analysis.database}/VarPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[3] == var) values << t[1]
        }
        values
    }

    static final String R = '<app.Asp: void ar(java.lang.Object)>/r#_0'

    def "Test 146 (Boot AOP on)"() {
        when:
        Set<String> on = pointsTo(analyze('146-boot-aop', '146-boot-aop.jar'), R)

        then:
        on == ['<app.Svc: app.Item make()>/new app.Item/0'] as Set
    }

    def "Test 146 (Boot AOP off: spring.aop.auto=false)"() {
        when:
        Set<String> off = pointsTo(analyze('146-boot-aop-off', '146-boot-aop-off.jar'), R)

        then:
        off.isEmpty()
    }
}
