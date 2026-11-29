package org.clyze.doop

import org.clyze.analysis.Analysis
import org.clyze.doop.common.DoopErrorCodeException
import spock.lang.Unroll

/**
 * DaCapo benchmarks of doop-benchmarks, one per suite, analyzed with the
 * arguments its suite's doop-args.sh gives: the harness as the main class, every
 * main() of the program, the driver's entry points, the TamiFlex log, the
 * application regex and the platform the benchmark was recorded on. The
 * analysis reaches the harness and the driver and most of the application
 * methods JaCoCo saw run (all of them, with the TamiFlex log of the same run).
 */
class TestDaCapo extends DoopSpec {

    static final String BENCHMARKS = 'https://github.com/plast-lab/doop-benchmarks/raw/refs/heads/main/'

    @Unroll
    def "DaCapo #suite #bench (#platform, TamiFlex: #tamiflex)"(String suite, String bench, String driver,
                                                                String regex, String platform, boolean tamiflex,
                                                                double minRecall) {
        when:
        String base = "${BENCHMARKS}${suite}/${bench}"
        File entryPoints = download("${base}-entry-points.txt")
        List<String> args = ['-l', "${base}-deps.jar", '--main', 'Harness', '--discover-main-methods',
                             '--entry-points', entryPoints.path, '--regex', regex, '--platform', platform]
        if (tamiflex)
            args += ['--tamiflex', "${base}-tamiflex.log"]
        String id = "test-dacapo-${suite}-${bench}-${tamiflex ? 'tf' : 'notf'}"
        Analysis analysis = analyzeTest(id, "${base}.jar", args, 'context-insensitive', id)
        Set<String> reachable = new File(analysis.database, 'Reachable.csv').readLines() as Set<String>
        List<String> dynamic = download("${base}-jacoco-dynamic-reachable-app.txt").readLines().findAll { it.startsWith('<') }
        double recall = dynamic.count { reachable.contains(it) } / (double) dynamic.size()
        println "${id}: ${reachable.size()} reachable, recall of JaCoCo's ${dynamic.size()} application methods: ${String.format('%.4f', recall)}"

        then:
        reachable.contains('<Harness: void main(java.lang.String[])>')
        reachable.any { it.startsWith("<${driver}: void <init>(") }
        dynamic.size() > 500
        recall >= minRecall
        // With the TamiFlex log, JaCoCo and TamiFlex recorded the same run: every
        // application method that ran is reachable.
        !tamiflex || dynamic.findAll { !reachable.contains(it) } == []

        where:
        suite           | bench   | driver                        | regex                   | platform        | tamiflex | minRecall
        'dacapo-2006'   | 'pmd'   | 'dacapo.pmd.PmdHarness'       | 'net.sourceforge.pmd.*' | 'java_8'        | true     | 1.0
        'dacapo-2006'   | 'pmd'   | 'dacapo.pmd.PmdHarness'       | 'net.sourceforge.pmd.*' | 'java_8'        | false    | 0.9
        'dacapo-bach'   | 'batik' | 'org.dacapo.harness.Batik'    | 'org.apache.batik.*'    | 'java_8_oracle' | true     | 1.0
        'dacapo-chopin' | 'zxing' | 'org.dacapo.harness.Zxing'    | 'com.google.zxing.*'    | 'java_21'       | true     | 1.0
    }

    @Unroll
    def "--#option fails with instructions for doop-args.sh"(String option) {
        when:
        Main.main2((String[])(['-i', TestEntryPoints.JAR, '-a', 'context-insensitive',
                               '--id', "test-dacapo-removed-${option}", "--${option}"]))

        then:
        DoopErrorCodeException e = thrown()
        e.message.contains("Option --${option} has been removed")
        e.message.contains('dacapo-2006/doop-args.sh antlr')
        e.message.contains('--no-tamiflex')

        where:
        option << ['dacapo', 'dacapo-bach']
    }

    /** A temporary copy of the file at the URL. */
    static File download(String url) {
        File f = File.createTempFile('dacapo-', '-' + url.substring(url.lastIndexOf('/') + 1))
        f.deleteOnExit()
        new URL(url).withInputStream { InputStream is -> f.withOutputStream { it << is } }
        f
    }
}
