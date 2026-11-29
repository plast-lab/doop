package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Unroll
import static org.clyze.doop.TestUtils.*

/**
 * --entry-points FILE: the listed methods become entry points (reachable, with
 * mock receivers and arguments). Worker.run() of tests/144-entry-points is not
 * called by main().
 */
class TestEntryPoints extends DoopSpec {

	static final String JAR = "tests/144-entry-points/144-entry-points.jar"
	static final String ENTRY_POINTS = "tests/144-entry-points/entry-points.txt"

	// @spock.lang.Ignore
	@Unroll
	def "Entry points from a file"() {
		when:
		Analysis analysis = analyzeTest("144-entry-points", JAR, ["--entry-points", ENTRY_POINTS] + souffleInterpreter)

		then:
		methodIsReachable(analysis, '<Worker: void run(java.lang.String)>')
		methodIsReachable(analysis, '<Worker: void helper(java.lang.String)>')
	}

	// @spock.lang.Ignore
	@Unroll
	def "A main class and entry points in a library"() {
		// The input refers to nothing of the library: Soot loads none of its classes
		// unless they are resolved as the main class and the entry points' classes.
		when:
		Analysis analysis = analyzeTest("144-entry-points", "tests/144-entry-points/144-entry-points-app.jar",
		                                ["-l", JAR, "--main", "Main", "--entry-points", ENTRY_POINTS] + souffleInterpreter,
		                                "context-insensitive", "test-144-entry-points-library")

		then:
		methodIsReachable(analysis, '<Main: void main(java.lang.String[])>')
		methodIsReachable(analysis, '<Worker: void run(java.lang.String)>')
		methodIsReachable(analysis, '<Worker: void helper(java.lang.String)>')
	}

	// @spock.lang.Ignore
	@Unroll
	def "Without the file the method is not an entry point"() {
		when:
		Analysis analysis = analyzeTest("144-entry-points", JAR, souffleInterpreter, "context-insensitive", "test-144-entry-points-none")

		then:
		false == find(analysis, "Reachable", '<Worker: void run(java.lang.String)>', true)
	}

	// @spock.lang.Ignore
	@Unroll
	def "A line that is not a method signature fails the analysis"() {
		when:
		File bad = File.createTempFile("entry-points", ".txt")
		bad.deleteOnExit()
		bad.text = "<Worker: void run(java.lang.String)>\nWorker.run\n"
		Main.main2((String[])(["-i", JAR, "-a", "context-insensitive", "--id", "test-144-entry-points-bad",
		                       "--entry-points", bad.path] + souffleInterpreter))

		then:
		RuntimeException e = thrown()
		e.message.contains("not a method signature: Worker.run")
	}
}
