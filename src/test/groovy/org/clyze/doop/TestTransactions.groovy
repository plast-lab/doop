package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 148 (--open-programs jackee): @EnableTransactionManagement imports, through its selector,
 * the configuration whose @Bean is the TransactionInterceptor; OrderService has a @Transactional
 * method, so it is proxied (a JDK proxy: it implements Orders) and the interceptor runs around
 * place(). Client's Orders field gets the proxy. (Against Spring 6.2's own jars, the interceptor's
 * code reaches the application's transaction manager: getTransaction, commit, rollback.)
 */
class TestTransactions extends DoopSpec {

    def "Test 148 (Spring transactions)"() {
        when:
        String dir = 'tests/148-transactions'
        Analysis analysis = analyzeTest('148-transactions', "${dir}/148-transactions.jar",
                    ['-l', "${dir}/148-transactions-lib.jar", '--open-programs', 'jackee',
                     '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-148-transactions')
        String invoke = '<org.springframework.transaction.interceptor.TransactionInterceptor: java.lang.Object invoke(org.aopalliance.intercept.MethodInvocation)>'
        Set<String> intercepts = new File("${analysis.database}/Intercepts.csv").readLines() as Set
        Set<String> reachable = new File("${analysis.database}/Reachable.csv").readLines() as Set
        Set<String> orders = [] as Set
        new File("${analysis.database}/VarPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[3] == '<app.Client: void afterPropertiesSet()>/$stack1') orders << t[1]
        }

        then:
        intercepts.contains("spring-tx\t${invoke}\t<app.OrderService: void place()>".toString())
        reachable.contains('<org.springframework.transaction.interceptor.TransactionInterceptor: void begin()>')
        orders == ['<<jdk-proxy app.OrderService::MockObject>>'] as Set
    }
}
