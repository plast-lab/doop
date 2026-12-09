package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 141 (--open-programs jackee): Spring's resolvable dependencies. In a Spring
 * Boot servlet web application (Servlet and ConfigurableWebApplicationContext on the
 * classpath), an injection point of ApplicationContext or ResourceLoader gets the
 * context, an AnnotationConfigServletWebServerApplicationContext; BeanFactory and
 * ListableBeanFactory get the bean factory only; HttpServletRequest and
 * ServletRequest each get a request-scoped proxy implementing exactly that type (the
 * engine's object for an interface bean is the mock of that interface).
 * An ApplicationEventPublisher field named after a bean that is also an
 * ApplicationEventPublisher gets the context in Spring <=6.1 (the resolvable
 * dependency comes first) and the bean in 6.2+ (name match first): both.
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
        String context = '<<spring context org.springframework.boot.web.servlet.context.AnnotationConfigServletWebServerApplicationContext>>'
        String factory = '<<spring bean factory>>'

        then:
        field['<app.Holder: org.springframework.context.ApplicationContext context>'] == [context] as Set
        field['<app.Holder: org.springframework.core.io.ResourceLoader loader>'] == [context] as Set
        field['<app.Holder: org.springframework.beans.factory.BeanFactory factory>'] == [factory] as Set
        field['<app.Holder: org.springframework.beans.factory.ListableBeanFactory listable>'] == [factory] as Set
        field['<app.Holder: javax.servlet.http.HttpServletRequest request>'] == ['javax.servlet.http.HttpServletRequest::MockObject'] as Set
        field['<app.Holder: javax.servlet.ServletRequest plain>'] == ['javax.servlet.ServletRequest::MockObject'] as Set
        // Spring <=6.1 returns the resolvable dependency (it comes first among the candidates); 6.2+
        // checks the bean name first and returns the Publisher bean: JackEE keeps both versions' picks.
        field['<app.Holder: org.springframework.context.ApplicationEventPublisher publisher>'] == [context, 'app.Publisher::MockObject'] as Set
    }
}
