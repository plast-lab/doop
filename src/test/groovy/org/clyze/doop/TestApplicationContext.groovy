package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 141 (--open-programs jackee): Spring's resolvable dependencies. In a Spring
 * Boot servlet web application (Servlet and ConfigurableWebApplicationContext on the
 * classpath), an injection point of ApplicationContext or ResourceLoader gets the
 * context, an AnnotationConfigServletWebServerApplicationContext; BeanFactory and
 * ListableBeanFactory get the bean factory only; HttpServletRequest and
 * ServletRequest each get a request-scoped proxy implementing exactly that type.
 * An ApplicationEventPublisher field named after a bean that is also an
 * ApplicationEventPublisher gets the context: Spring prefers the resolvable
 * dependency over a by-name match.
 * With --full-facts, as for web applications: the context class is a library class
 * the application does not reference.
 */
class TestApplicationContext extends DoopSpec {

    def "Test 141 (application context and resolvable dependencies)"() {
        when:
        String dir = 'tests/141-application-context'
        Analysis analysis = analyzeTest('141-application-context', "${dir}/141-application-context.jar",
                                        ['-l', "${dir}/141-application-context-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-141-application-context')
        Map<String, Set<String>> field = [:].withDefault { [] as Set }
        new File("${analysis.database}/InstanceFieldPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[2].startsWith('<app.Holder: ')) field[t[2]] << t[1]
        }
        List<String> unresolved = new File("${analysis.database}/UnresolvedInjection.csv").readLines()
        String context = '<spring application context org.springframework.boot.web.servlet.context.AnnotationConfigServletWebServerApplicationContext>'
        String factory = '<spring bean factory org.springframework.beans.factory.support.DefaultListableBeanFactory>'

        then:
        field['<app.Holder: org.springframework.context.ApplicationContext context>'] == [context] as Set
        field['<app.Holder: org.springframework.core.io.ResourceLoader loader>'] == [context] as Set
        field['<app.Holder: org.springframework.beans.factory.BeanFactory factory>'] == [factory] as Set
        field['<app.Holder: org.springframework.beans.factory.ListableBeanFactory listable>'] == [factory] as Set
        field['<app.Holder: javax.servlet.http.HttpServletRequest request>'] == ['<spring request-scoped proxy javax.servlet.http.HttpServletRequest>'] as Set
        field['<app.Holder: javax.servlet.ServletRequest plain>'] == ['<spring request-scoped proxy javax.servlet.ServletRequest>'] as Set
        field['<app.Holder: org.springframework.context.ApplicationEventPublisher publisher>'] == [context] as Set
        !unresolved.any { it.startsWith('<app.Holder: ') }
    }
}
