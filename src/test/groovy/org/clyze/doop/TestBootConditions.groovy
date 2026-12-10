package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 144 (--open-programs jackee): Spring Boot's conditions on a library auto-configuration
 * (ToolsAutoConfiguration, WebOnlyAutoConfiguration) and its member configuration class.
 * The application defines its own Mapper, so the auto-configuration's @ConditionalOnMissingBean
 * Mapper backs off while its Clock does not; feature.enabled=false (application.properties) and
 * the unset other.key switch Feature and Other off; the unset greeter.enabled matches
 * (matchIfMissing); yaml.flag, set only in application.yml, switches YamlThing on; the program
 * has no servlet API, so the @ConditionalOnWebApplication auto-configuration is skipped. An
 * ImportSelector imports the configuration classes its code names (@EnableSelected).
 */
class TestBootConditions extends DoopSpec {

    def "Test 144 (Boot conditions and member configuration classes)"() {
        when:
        String dir = 'tests/144-boot-conditions'
        Analysis analysis = analyzeTest('144-boot-conditions', "${dir}/144-boot-conditions.jar",
                    ['-l', "${dir}/144-boot-conditions-lib.jar", '--open-programs', 'jackee',
                     '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-144-boot-conditions')
        Map<String, Set<String>> slot = [:].withDefault { [] as Set }
        new File("${analysis.database}/InjectedWith.csv").eachLine {
            String[] t = it.split('\t')
            slot[t[2]] << t[3]
        }

        then:
        slot['<app.Consumer: org.example.auto.Mapper mapper>'] == ['<app.AppConfig: org.example.auto.Mapper appMapper()>'] as Set
        slot['<app.Consumer: org.example.auto.Clock clock>'] == ['<org.example.auto.ToolsAutoConfiguration: org.example.auto.Clock libClock()>'] as Set
        slot['<app.Consumer: org.example.auto.Greeter greeter>'] == ['<org.example.auto.ToolsAutoConfiguration: org.example.auto.Greeter greeter()>'] as Set
        slot['<app.Consumer: org.example.auto.YamlThing yamlThing>'] == ['<org.example.auto.ToolsAutoConfiguration: org.example.auto.YamlThing yamlThing()>'] as Set
        slot['<app.Consumer: org.example.auto.Nested nested>'] == ['<org.example.auto.ToolsAutoConfiguration$NestedConfiguration: org.example.auto.Nested nested()>'] as Set
        // AppConfig's @EnableSelected imports what SelectedImportSelector names.
        slot['<app.Consumer: org.example.auto.Selected selected>'] == ['<org.example.auto.SelectedConfiguration: org.example.auto.Selected selected()>'] as Set
        !slot.containsKey('<app.Consumer: org.example.auto.Feature feature>')
        !slot.containsKey('<app.Consumer: org.example.auto.Other other>')
        !slot.containsKey('<app.Consumer: org.example.auto.WebThing webThing>')
    }
}
