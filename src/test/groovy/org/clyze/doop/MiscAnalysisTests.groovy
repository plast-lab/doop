package org.clyze.doop

import org.clyze.analysis.Analysis
import org.clyze.doop.core.Doop
import spock.lang.Specification
import spock.lang.Unroll
import static org.clyze.doop.TestUtils.*

/**
 * Test programs from the server-analysis-tests repo (SERVER_ANALYSIS_TESTS_DIR).
 * The doop-bug-report-* programs that were here are in TestMiscPrograms.
 */
class MiscAnalysisTests extends ServerAnalysisTests {

	// @spock.lang.Ignore
	@Unroll
	def "Server analysis test 018-threads"(def mode) {
		when:
		Analysis analysis = analyzeTest("018-threads", ["--generate-jimple"] + mode)

		then:
		methodIsReachable(analysis, '<Main$1: void run()>')
		methodIsReachable(analysis, '<Main$2: void run()>')
		methodIsReachable(analysis, '<Main: void lambda$main$0()>')

        where:
        mode << [[], ["--Xisolate-fact-generation"]]
	}
}
