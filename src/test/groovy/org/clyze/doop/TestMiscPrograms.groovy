package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Unroll
import static org.clyze.doop.TestUtils.*

/**
 * Small programs for library and invokedynamic modelling: default methods,
 * reflection, fork/join, comparators, java.time, forEach and futures.
 *
 * They replace programs of the same names (doop-bug-report-2018-07-20-* and
 * invokedynamic-*) that were in no available repository; these were written
 * anew from the tests' assertions and live in tests/135-* ... tests/143-*,
 * with their sources and a committed, reproducible jar (see each build.sh).
 */
class TestMiscPrograms extends DoopSpec {

	static String jar(String test) { "tests/${test}/${test}.jar" }

	// @spock.lang.Ignore
	@Unroll
	def "Server analysis test DefaultImplementation"() {
		when:
		Analysis analysis = analyzeTest("135-default-implementation", jar("135-default-implementation"), [])

		then:
		methodIsReachable(analysis, '<Foo: void meh()>')
	}

	// @spock.lang.Ignore
	@Unroll
	def "Server analysis test Flatten"() {
		when:
		Analysis analysis = analyzeTest("136-flatten", jar("136-flatten"), ["--reflection-classic"] + souffleInterpreter)

		then:
		methodIsReachable(analysis, '<Flatten: void flatten()>')
	}

	// @spock.lang.Ignore
	@Unroll
	def "Server analysis test ForkJoinProblem"() {
		when:
		Analysis analysis = analyzeTest("137-fork-join", jar("137-fork-join"), ["--platform", "java_8"])

		then:
		methodIsReachable(analysis, '<ForkJoinProblem$Something: void compute()>')
	}

	// @spock.lang.Ignore
	@Unroll
	def "Server analysis test ListCompare"() {
		when:
		Analysis analysis = analyzeTest("138-list-compare", jar("138-list-compare"), ["--platform", "java_8"])

		then:
		methodIsReachable(analysis, '<ListCompare$1: int compare(java.lang.Integer,java.lang.Integer)>')
	}

	// @spock.lang.Ignore
	@Unroll
	def "Server analysis test PQueueCompare"() {
		when:
		Analysis analysis = analyzeTest("139-pqueue-compare", jar("139-pqueue-compare"), ["--platform", "java_8"])

		then:
		methodIsReachable(analysis, '<Compare: int compare(java.lang.Object,java.lang.Object)>')
		// Also check that an "unresolved compilation error" did not
		// affect the generation of the PriorityQueue constructor.
		assert false == find(analysis, "StringRaw", 'Unresolved compilation error: Method <java.util.PriorityQueue: void <init>(java.util.Comparator)> does not exist', false)
	}

	// @spock.lang.Ignore
	@Unroll
	def "Server analysis test TimeProblem"() {
		when:
		Analysis analysis = analyzeTest("140-time-problem", jar("140-time-problem"), [])

		then:
		methodIsReachable(analysis, '<TimeProblem: void printTime(java.time.LocalTime)>')
	}

	// @spock.lang.Ignore
	@Unroll
	def "Server analysis test ForEach"(boolean wala) {
		when:
		Analysis analysis = analyzeTest("141-foreach", jar("141-foreach"),
										['--platform', 'java_8'] + (wala ? ["--wala-fact-gen"] : []) + souffleInterpreter,
										"context-insensitive",
										"test-141-foreach" + (wala ? "-wala" : ""))

		then:
		methodIsReachable(analysis, '<example_foreach.ForEach: void printTheList()>')

		where:
		wala << [true, false]
	}

	// @spock.lang.Ignore
	@Unroll
	def "Server analysis test FutureExample"(String analysisName) {
		when:
		List<String> opts = ['--platform', 'java_8', '--cache'] + testExports + souffleInterpreter
		Analysis analysis = analyzeTest("142-future-example", jar("142-future-example"), opts, analysisName)

		then:
		// FutureTask.run()'s 'Callable<V> c = callable;' holds the lambda the
		// program submitted (the fact generator names that local l1#_261, with
		// Java 8u121 and 8u514 alike).
		varPointsToQ(analysis, '<java.util.concurrent.FutureTask: void run()>/l1#_261', '<example_foreach.FutureExample: void useFuture()>/invokedynamic_metafactory::call/0::: java.util.concurrent.Callable::: (Mock)::: reference example_foreach.FutureExample::lambda$useFuture$0 from <example_foreach.FutureExample: java.lang.Integer lambda$useFuture$0()> wrapped as java.util.concurrent.Callable.call')
		methodIsReachable(analysis, '<example_foreach.FutureExample: java.lang.Integer doComputation()>')

		where:
		analysisName << [ "context-insensitive", "1-object-sensitive+heap" ]
	}

	// @spock.lang.Ignore
	@Unroll
	def "Server analysis test FutureExample2"() {
		when:
		Analysis analysis = analyzeTest("143-future-example2", jar("143-future-example2"), ["--platform", "java_8"] + souffleInterpreter, "2-object-sensitive+heap")

		then:
		methodIsReachable(analysis, '<example.Computation: java.lang.Integer computation()>')
	}
}
