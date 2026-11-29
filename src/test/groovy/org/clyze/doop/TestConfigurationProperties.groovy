package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 142 (--open-programs jackee): @ConfigurationProperties beans. AppConfig's
 * @EnableConfigurationProperties registers ShopProperties (bean name
 * "shop-app.ShopProperties") and PlainProperties ("app.PlainProperties", no
 * prefix); App's @ConfigurationPropertiesScan("app.props") registers
 * MailProperties. ProdConfig is @Profile("prod"), not active, so ProdProperties is
 * no bean, and nothing registers app.other.OtherProperties: both stay unresolved.
 */
class TestConfigurationProperties extends DoopSpec {

    def "Test 142 (configuration properties beans)"() {
        when:
        String dir = 'tests/142-configuration-properties'
        Analysis analysis = analyzeTest('142-configuration-properties', "${dir}/142-configuration-properties.jar",
                                        ['-l', "${dir}/142-configuration-properties-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8'] + souffleInterpreter, 'context-insensitive', 'test-142-configuration-properties')
        Map<String, Set<String>> field = [:].withDefault { [] as Set }
        new File("${analysis.database}/InstanceFieldPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[2].startsWith('<app.Holder: ')) field[t[2]] << t[1]
        }
        List<String> unresolved = new File("${analysis.database}/UnresolvedInjection.csv").readLines()
                                      .findAll { it.startsWith('<app.Holder: ') }.sort()

        then:
        field['<app.Holder: app.ShopProperties shop>'] == ['app.ShopProperties::MockObject'] as Set
        field['<app.Holder: app.PlainProperties plain>'] == ['app.PlainProperties::MockObject'] as Set
        field['<app.Holder: app.props.MailProperties mail>'] == ['app.props.MailProperties::MockObject'] as Set
        field['<app.Holder: java.lang.Object byName>'] == ['app.ShopProperties::MockObject'] as Set
        unresolved == ['<app.Holder: app.ProdProperties prod>\tfield\tno-candidate',
                       '<app.Holder: app.other.OtherProperties other>\tfield\tno-candidate']
    }
}
