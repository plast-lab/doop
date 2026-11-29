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
		"antlr-insensitive-tamiflex.properties"   | 2854291  | 239540  | 57625  | 2008   | 1156   | 302     | 98022    | 98022     | 8427        | 8427         | 18675   | 16104 | 868
		"antlr-1call-tamiflex.properties"         | 12062639 | 174854  | 56198  | 1941   | 932    | 302     | 97411    | 405427    | 8354        | 56570        | 18675   | 16104 | 868
		"antlr-1objH-tamiflex.properties"         | 9355196  | 101836  | 54904  | 1872   | 882    | 302     | 96661    | 389832    | 8269        | 57551        | 18675   | 16104 | 868
		"antlr-insensitive-reflection.properties" | 15192797 | 1407584 | 79264  | 2489   | 1756   | 329     | 135732   | 135732    | 12283       | 12283        | 18675   | 17162 | 783
	}
}
