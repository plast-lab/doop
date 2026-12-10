package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 139 (--open-programs jackee): @Resource is resolved as Spring's
 * CommonAnnotationBeanPostProcessor does: by name (the annotation's name, by default
 * the field name or the setter's property name), falling back to a type match only
 * for a default name that names no bean. Two Repo beans make a type match ambiguous,
 * so only the name can pick them; the single Greeter bean is found by type; an
 * explicit name that names no bean is reported as unresolved (Greeter beans exist, but Spring
 * resolves an explicit name by name only; the core fills it with its mock).
 */
class TestResourceInjection extends DoopSpec {

    def "Test 139 (@Resource injection by name, then by type)"() {
        when:
        String dir = 'tests/139-resource-injection'
        Analysis analysis = analyzeTest('139-resource-injection', "${dir}/139-resource-injection.jar",
                                        ['-l', "${dir}/139-resource-injection-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-139-resource-injection')
        Map<String, Set<String>> field = [:].withDefault { [] as Set }
        new File("${analysis.database}/InstanceFieldPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[2].startsWith('<app.Holder: ')) field[t[2]] << t[1]
        }
        Map<String, Set<String>> param = [:].withDefault { [] as Set }
        new File("${analysis.database}/VarPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[3].startsWith('<app.Holder: void set') && t[3].endsWith('>/@parameter0')) param[t[3]] << t[1]
        }
        List<String> unresolved = new File("${analysis.database}/UnresolvedInjection.csv").readLines()

        then:
        field['<app.Holder: app.Repo firstRepo>'] == ['app.FirstRepo::MockObject'] as Set
        field['<app.Holder: app.Repo special>'] == ['app.SecondRepo::MockObject'] as Set
        field['<app.Holder: app.Repo any>'] == ['app.FirstRepo::MockObject'] as Set
        field['<app.Holder: app.Greeter greeter>'] == ['app.GreeterImpl::MockObject'] as Set
        param['<app.Holder: void setSpecial(app.Repo)>/@parameter0'] == ['app.SecondRepo::MockObject'] as Set
        param['<app.Holder: void setGreeting(app.Greeter)>/@parameter0'] == ['app.GreeterImpl::MockObject'] as Set
        unresolved.findAll { it.startsWith('<app.Holder: ') } == ['<app.Holder: app.Greeter g>\tfield\tunresolved']
    }
}
