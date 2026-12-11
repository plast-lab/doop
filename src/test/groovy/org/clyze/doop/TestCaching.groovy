package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 150 (--open-programs jackee): @EnableCaching imports, through CachingConfigurationSelector,
 * the configuration whose @Bean is the CacheInterceptor; CatalogService has a @Cacheable method,
 * so it is proxied (a JDK proxy: it implements Catalog) and the interceptor runs around find().
 * The selector imports the JCache configuration only when JSR-107 is on the class path; here it
 * is not, so Prices' @CacheResult method is not intercepted and Prices is not proxied.
 */
class TestCaching extends DoopSpec {

    def "Test 150 (Spring caching)"() {
        when:
        String dir = 'tests/150-caching'
        Analysis analysis = analyzeTest('150-caching', "${dir}/150-caching.jar",
                    ['-l', "${dir}/150-caching-lib.jar", '--open-programs', 'jackee',
                     '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-150-caching')
        String invoke = '<org.springframework.cache.interceptor.CacheInterceptor: java.lang.Object invoke(org.aopalliance.intercept.MethodInvocation)>'
        Set<String> intercepts = new File("${analysis.database}/Intercepts.csv").readLines() as Set
        Set<String> reachable = new File("${analysis.database}/Reachable.csv").readLines() as Set
        Set<String> catalog = [] as Set, prices = [] as Set
        new File("${analysis.database}/VarPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[3] == '<app.Client: void afterPropertiesSet()>/$stack1') catalog << t[1]
            else if (t[3] == '<app.Client: void afterPropertiesSet()>/$stack3') prices << t[1]
        }

        then:
        intercepts == ["spring-cache\t${invoke}\t<app.CatalogService: java.lang.String find(java.lang.String)>".toString()] as Set
        reachable.contains('<org.springframework.cache.interceptor.CacheInterceptor: void lookup()>')
        !reachable.any { it.startsWith('<org.springframework.cache.jcache.') }
        catalog == ['<<jdk-proxy app.CatalogService::MockObject>>'] as Set
        prices == ['app.Prices::MockObject'] as Set
    }
}
