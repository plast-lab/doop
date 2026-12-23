package org.clyze.doop

import org.clyze.analysis.Analysis
import org.clyze.doop.core.Doop
import spock.lang.Unroll
import static org.clyze.doop.TestUtils.*

/**
 * The taint test suite, tests/145-taint: 198 test methods in the classes
 * taint.bench.tests.T01Basic ... T17Builders, one taint-tracking feature each
 * (sources and sinks of every spec kind, transfers, sanitizers, heap and
 * collections, dispatch, lambdas, exceptions, serialization, application
 * versus library scope, JDK builders, precision probes). The method name ends
 * in the expected outcome: _leak must be reported, _safe must not, _miss and
 * _fp are known imprecisions. The checks in addons/testing/TestTaint.dl score
 * the LeakingTaintedInformation findings against the names and check that
 * every finding's route (TaintBreadcrumb) starts at its source; the FAIL
 * relations must be empty, and TaintBench_Changed must hold exactly the known
 * imprecisions that the configuration does not have.
 *
 * Driven with --information-flow minimal, the suite's spec (label "bench")
 * and the application regex taint.bench.** (taint.lib.Lib is library code),
 * on the java_25 platform the suite's outcomes were established on. Souffle
 * runs interpreted and without statistics: the compile of the logic would
 * cost more than the whole run (5.5 minutes per configuration against 1.5
 * and 5.5 minutes of execution).
 */
class TestTaint extends DoopSpec {

    private static final String TESTS = "<taint.bench.tests."

    private List<String> suiteOptions() {
        ["--platform", "java_25",
         "--information-flow", "minimal",
         "--taint-spec", "tests/145-taint/taint-spec.tsv",
         "--regex", "taint.bench.**",
         "--extra-logic", "${Doop.souffleLogicPath}/addons/testing/TestTaint.dl",
         "--stats", "none"] + souffleInterpreter
    }

    @Unroll
    def "Test 145 (taint suite), context-insensitive"() {
        when:
        Analysis analysis = analyzeBuiltinTest("145-taint", suiteOptions(),
                                               "context-insensitive", "test-145-taint-ci")

        then:
        suiteChecks(analysis)
        // Under a context-insensitive heap: toArray(new String[0]) is "detected"
        // because the merged return variable of toArray(T[]) brings in other
        // callers' arrays, and the constant-only concat probe has no dynamic
        // argument, so its site matches no method handle and nothing pollutes it.
        changed(analysis, [[TESTS + "T05Collections: void to_array_empty_miss()>", "TP"],
                           [TESTS + "T16Precision: void concat_constants_pollution_fp()>", "TN"]])
    }

    @Unroll
    def "Test 145 (taint suite), 2-object-sensitive+heap"() {
        when:
        Analysis analysis = analyzeBuiltinTest("145-taint", suiteOptions(),
                                               "2-object-sensitive+heap", "test-145-taint-2obj")

        then:
        suiteChecks(analysis)
        // The imprecisions that object sensitivity removes: separate backing
        // arrays and HashMap nodes per collection, an inner allocation per
        // container, separate concat CallSite objects, String.replace's result
        // per receiver.
        changed(analysis, [[TESTS + "T05Collections: void list_separate_fp()>", "TN"],
                           [TESTS + "T05Collections: void map_key_fp()>", "TN"],
                           [TESTS + "T06Interproc: void inner_allocation_fp()>", "TN"],
                           [TESTS + "T08Sanitizers: void sanitized_concat_fp()>", "TN"],
                           [TESTS + "T16Precision: void concat_constants_pollution_fp()>", "TN"],
                           [TESTS + "T16Precision: void replace_constant_pollution_fp()>", "TN"],
                           [TESTS + "T16Precision: void map_constants_pollution_fp()>", "TN"]])
    }

    // The checks shared by every configuration (each call asserts).
    private static void suiteChecks(Analysis analysis) {
        // Every test was found and classified.
        findPair(analysis, "TaintBench_Count", "tests", 0, "198", 1)
        relationIsEmpty(analysis, "TaintBench_FAIL_NoSuffix")
        // The spec matches the program.
        relationIsEmpty(analysis, "TaintBench_FAIL_Spec")
        // Every _leak is reported, no _safe is.
        relationIsEmpty(analysis, "TaintBench_FAIL_LeakMissed")
        relationIsEmpty(analysis, "TaintBench_FAIL_SafeReported")
        // Every finding's breadcrumb (TaintBreadcrumb) starts where its source
        // introduces its value: no flow is missing from the hop rules.
        relationIsEmpty(analysis, "TaintBench_FAIL_RouteOrigin")
    }

    // The known imprecisions this configuration does not have: exactly these.
    private static void changed(Analysis analysis, List<List<String>> expected) {
        relationHasExactSize(analysis, "TaintBench_Changed", expected.size())
        expected.each { findPair(analysis, "TaintBench_Changed", it[0], 0, it[1], 1) }
    }
}
