package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 151 (--open-programs jackee): the program hands Spring Security an entry point
 * (authenticationEntryPoint(new Ep())); Spring Security calls commence on that object. The
 * configurer's own default (a LoginUrlAuthenticationEntryPoint its constructor passes to the
 * same method) is not a callback the program registers: its commence is reached only if Spring
 * Security's code calls it, which here it does not.
 */
class TestSecurityCallbacks extends DoopSpec {

    def "Test 151 (Spring Security callbacks the program registers)"() {
        when:
        String dir = 'tests/151-security-callbacks'
        Analysis analysis = analyzeTest('151-security-callbacks', "${dir}/151-security-callbacks.jar",
                    ['-l', "${dir}/151-security-callbacks-lib.jar", '--open-programs', 'jackee', '--main', 'app.Main',
                     '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-151-security-callbacks')
        String commence = '<app.Ep: void commence(jakarta.servlet.http.HttpServletRequest,jakarta.servlet.http.HttpServletResponse,org.springframework.security.core.AuthenticationException)>'
        Set<String> reachable = new File("${analysis.database}/Reachable.csv").readLines() as Set
        Set<String> self = [] as Set
        new File("${analysis.database}/VarPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[3] == "${commence}/@this".toString()) self << t[1]
        }

        then:
        reachable.contains(commence)
        !reachable.any { it.startsWith('<org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint: void commence(') }
        self == ['<app.Main: void main(java.lang.String[])>/new app.Ep/0'] as Set
    }
}
