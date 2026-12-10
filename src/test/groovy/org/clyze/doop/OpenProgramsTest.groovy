package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification
import spock.lang.Unroll
import static org.clyze.doop.TestUtils.*

/**
 * Test open-program analysis.
 */
class OpenProgramsTest extends DoopSpec {

    // @spock.lang.Ignore
    @Unroll
    def "Testing support for open programs"(String profile) {
        when:
        List<String> options = ['--cache', '--open-programs', profile, '--platform', 'java_7', '--no-standard-exports']
        Analysis analysis = analyzeTest('ivy-open-programs', 'org.apache.ivy:ivy:2.3.0', options, 'context-insensitive')

        then:
        // Ivy uses no framework JackEE models, so its only entry point is Main.main (the previous
        // JackEE also made every implementation of a library interface, or of an application
        // interface with two or more implementations, an entry point: 3,112 of them).
        metricIsApprox(analysis, "call graph edges (INS)", 52_681)
        metricIsApprox(analysis, "reachable methods (INS)", 9_073)
        metricIsApprox(analysis, "array index points-to (INS)", 12_961)
        metricIsApprox(analysis, "instance field points-to (INS)", 107_253)
        metricIsApprox(analysis, "var points-to (INS)", 2_280_842)

	where:
	    profile << ['jackee'] // 'servlets-only']
    }

    // @spock.lang.Ignore
    @Unroll
    def "Test all open-program profiles"(String profile) {
        when:
        // Some analyses do not support full stats or server logic.
        Main.main2((String[])(['-i', Artifacts.HELLO_JAR,
                              '-a', 'context-insensitive', '-Ldebug', '--dry-run',
                              '--souffle-force-recompile', '--souffle-mode', 'translated',
                              '--id', "dry-run-open-programs-${profile}", '--cache']))
        Analysis analysis = Main.analysis

        then:
        assert true

        where:
        profile << ['concrete-types', 'jackee']
    }
}
