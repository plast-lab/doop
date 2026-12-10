package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 142 (--open-programs jackee): @ConfigurationProperties beans. AppConfig's
 * @EnableConfigurationProperties registers ShopProperties (bean name
 * "shop-app.ShopProperties") and PlainProperties ("app.PlainProperties", no
 * prefix); App's @ConfigurationPropertiesScan("app.props") registers
 * MailProperties, and the library LibAutoConfiguration enables the library class
 * org.example.autoconfig.LibProperties, which only LibAutoConfiguration injects (a
 * library injection site, like DruidDataSourceWrapper's DataSourceProperties).
 * ProdConfig is @Profile("prod"), not active, so ProdProperties is
 * no bean, and nothing registers app.other.OtherProperties: both stay unresolved.
 * The binder fills each bean through its setters, and the elements of its
 * List<Item> property through theirs: no application code calls them.
 */
class TestConfigurationProperties extends DoopSpec {

    Analysis analyze() {
        String dir = 'tests/142-configuration-properties'
        analyzeTest('142-configuration-properties', "${dir}/142-configuration-properties.jar",
                    ['-l', "${dir}/142-configuration-properties-lib.jar", '--open-programs', 'jackee',
                     '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-142-configuration-properties')
    }

    static Map<String, Set<String>> injected(Analysis analysis) {
        Map<String, Set<String>> slot = [:].withDefault { [] as Set }
        new File("${analysis.database}/InjectedWith.csv").eachLine {
            String[] t = it.split('\t')
            slot[t[2]] << t[3]
        }
        slot
    }

    def "Test 142 (configuration properties beans)"() {
        when:
        Analysis analysis = analyze()
        Map<String, Set<String>> slot = injected(analysis)
        Set<String> reachable = new File("${analysis.database}/Reachable.csv").readLines() as Set

        then:
        slot['<app.Holder: app.ShopProperties shop>'] == ['app.ShopProperties'] as Set
        slot['<app.Holder: app.PlainProperties plain>'] == ['app.PlainProperties'] as Set
        slot['<app.Holder: app.props.MailProperties mail>'] == ['app.props.MailProperties'] as Set
        // No bean: ProdConfig's profile is not active, and nothing registers OtherProperties.
        !slot.containsKey('<app.Holder: app.ProdProperties prod>')
        !slot.containsKey('<app.Holder: app.other.OtherProperties other>')
        reachable.contains('<app.ShopProperties: void setName(java.lang.String)>')
        // Nested binding: the binder creates the Items of the List<Item> property and reads and
        // fills them through their accessors.
        reachable.containsAll(['<app.Item: void <init>()>', '<app.Item: void setSku(java.lang.String)>', '<app.Item: java.lang.String getSku()>'])
    }

    // Library auto-configurations (META-INF/spring/...AutoConfiguration.imports) filtered by their
    // class conditions, and @Resource by explicit name (App is named "app", so it does not match).
    def "Test 142 (auto-configuration, @Resource by name)"() {
        when:
        Analysis analysis = analyze()
        Map<String, Set<String>> slot = injected(analysis)

        then:
        slot['<org.example.autoconfig.LibAutoConfiguration: org.example.autoconfig.LibProperties properties>'] == ['org.example.autoconfig.LibProperties'] as Set
        // AbsentAutoConfiguration is listed too, but its @ConditionalOnClass class is missing.
        !slot.containsKey('<org.example.autoconfig.AbsentAutoConfiguration: org.example.autoconfig.AbsentProperties properties>')
        slot['<app.Holder: java.lang.Object byName>'] == ['app.ShopProperties'] as Set
    }
}
