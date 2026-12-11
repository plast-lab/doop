package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 149 (--open-programs jackee): @EnableAsync imports, through its selector, the configuration
 * whose @Bean is the AsyncAnnotationBeanPostProcessor; its setBeanFactory makes the advisor, which
 * makes the interceptor and keeps it in its advice field. MailService has an @Async method and
 * implements Mailer, so it gets a JDK proxy; Reports (@Async on the class, no interface) gets a
 * class proxy (its own objects). The interceptor runs on the object the advisor made, around
 * both methods, and its code reaches the application's TaskExecutor bean. (Against Spring 6.2's
 * own jars: the same proxy kinds and executor, at run time.)
 */
class TestAsync extends DoopSpec {

    def "Test 149 (Spring @Async)"() {
        when:
        String dir = 'tests/149-async'
        Analysis analysis = analyzeTest('149-async', "${dir}/149-async.jar",
                    ['-l', "${dir}/149-async-lib.jar", '--open-programs', 'jackee', '--main', 'app.Main',
                     '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-149-async')
        String invoke = '<org.springframework.aop.interceptor.AsyncExecutionInterceptor: java.lang.Object invoke(org.aopalliance.intercept.MethodInvocation)>'
        Set<String> intercepts = new File("${analysis.database}/Intercepts.csv").readLines() as Set
        Set<String> reachable = new File("${analysis.database}/Reachable.csv").readLines() as Set
        Set<String> mailer = [] as Set, reports = [] as Set, self = [] as Set
        new File("${analysis.database}/VarPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[3] == '<app.Client: void afterPropertiesSet()>/$stack1') mailer << t[1]
            else if (t[3] == '<app.Client: void afterPropertiesSet()>/$stack2') reports << t[1]
            else if (t[3] == "${invoke}/@this".toString()) self << t[1]
        }

        then:
        intercepts.contains("spring-async\t${invoke}\t<app.MailService: void send(java.lang.String)>".toString())
        intercepts.contains("spring-async\t${invoke}\t<app.Reports: void build()>".toString())
        reachable.contains('<app.AppExecutor: void execute(java.lang.Runnable)>')
        mailer == ['<<jdk-proxy app.MailService::MockObject>>'] as Set
        reports == ['app.Reports::MockObject'] as Set
        self == ['<org.springframework.scheduling.annotation.AsyncAnnotationAdvisor: org.aopalliance.aop.Advice buildAdvice()>/new org.springframework.scheduling.annotation.AnnotationAsyncExecutionInterceptor/0'] as Set
    }
}
