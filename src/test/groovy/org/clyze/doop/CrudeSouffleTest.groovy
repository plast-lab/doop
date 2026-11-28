package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification
import spock.lang.Unroll
import static org.clyze.doop.TestUtils.*

/**
 * Test Souffle analysis mode.
 */
class CrudeSouffleTest extends Specification {

	// @spock.lang.Ignore
	@Unroll
	def "Crude testing Souffle mode (based on sample metrics similarity) using [#scenario]"() {
		when:
		def propertyFile = this.class.getResource("/scenarios/$scenario").file
		Main.main2((String[])["--stats", "full", "--platform", "java_7", "-p", propertyFile])
		Analysis analysis = Main.analysis

		then:
		metricIsApprox(analysis, "var points-to (SENS)", vpt)
		metricIsApprox(analysis, "instance field points-to (INS)", fpt)
		metricIsApprox(analysis, "call graph edges (INS)", cge)
		metricIsApprox(analysis, "polymorphic virtual call sites", pCalls)
		metricIsApprox(analysis, "reachable casts that may fail", fCasts)
		metricIsApprox(analysis, "app reachable casts", aRCasts)
		metricIsApprox(analysis, "reachable variables (INS)", rVarsINS)
		metricIsApprox(analysis, "reachable variables (SENS)", rVarsSENS)
		metricIsApprox(analysis, "reachable methods (INS)", rMethodsINS)
		metricIsApprox(analysis, "reachable methods (SENS)", rMethodsSENS)
		metricIsApprox(analysis, "app virtual call sites (statically)", aVCS)
		metricIsApprox(analysis, "app reachable virtual call sites", aRVCS)
		metricIsApprox(analysis, "non-reachable app concrete methods", nRACM)

		where:
		scenario                                  | vpt      | fpt     | cge    | pCalls | fCasts | aRCasts | rVarsINS | rVarsSENS | rMethodsINS | rMethodsSENS | aVCS    | aRVCS | nRACM
		"antlr-insensitive-tamiflex.properties"   | 2860106  | 239868  | 57628  | 2010   | 1153   | 322     | 98038    | 98038     | 8431        | 8431         | 19594   | 16826 | 964
		"antlr-1call-tamiflex.properties"         | 12079349 | 175023  | 56204  | 1943   | 931    | 322     | 97443    | 405464    | 8360        | 56581        | 19594   | 16826 | 964
		"antlr-1objH-tamiflex.properties"         | 9417419  | 101964  | 54910  | 1874   | 881    | 322     | 96693    | 390520    | 8275        | 57701        | 19594   | 16826 | 965
		"antlr-insensitive-reflection.properties" | 15263717 | 1412184 | 79611  | 2504   | 1759   | 350     | 136330   | 136330    | 12334       | 12334        | 19594   | 17915 | 863
	}
}
