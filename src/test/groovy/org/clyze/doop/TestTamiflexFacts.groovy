package org.clyze.doop

import org.clyze.doop.core.FactGenerator0
import spock.lang.Specification
import spock.lang.Unroll

/**
 * TamiFlex log lines as Tamiflex.facts rows (FactGenerator0.tamiflexFact), including
 * targets that contain the log's separator: array classes in JVM form, as in the logs of
 * DaCapo Chopin's cassandra, pmd and spring.
 */
class TestTamiflexFacts extends Specification {

    @Unroll
    def "TamiFlex line #line"() {
        expect:
        FactGenerator0.tamiflexFact(line) == row?.replace('|', '\t')

        where:
        line                                                                                                   | row
        'Class.forName;org.dacapo.harness.Avrora;org.dacapo.harness.TestHarness.findClass;94;;'                | 'Class|forName|org.dacapo.harness.Avrora|org.dacapo.harness.TestHarness|findClass|94'
        'Array.newInstance;java.lang.String[];java.util.Arrays.copyOf;2245;;'                                  | 'Array|newInstance|java.lang.String[]|java.util.Arrays|copyOf|2245'
        'Method.invoke;<A: void m()>;B.run;;;'                                                                 | 'Method|invoke|<A: void m()>|B|run|0'
        'Class.getDeclaredFields;[Ljava.io.ObjectStreamField;;org.apache.cassandra.config.Replacements.getReplacements;89;;' | 'Class|getDeclaredFields|java.io.ObjectStreamField[]|org.apache.cassandra.config.Replacements|getReplacements|89'
        'Class.getDeclaredFields;[[Ljava.lang.String;;C.m;3;;'                                                 | 'Class|getDeclaredFields|java.lang.String[][]|C|m|3'
        'Class.getDeclaredFields;[B;java.io.ObjectStreamClass.computeDefaultSUID;1718;;'                       | 'Class|getDeclaredFields|byte[]|java.io.ObjectStreamClass|computeDefaultSUID|1718'
        'Class.getDeclaredFields;java.rmi.server.ObjID[];;java.io.ObjectStreamClass.computeDefaultSUID;1718;;' | 'Class|getDeclaredFields|java.rmi.server.ObjID[]|java.io.ObjectStreamClass|computeDefaultSUID|1718'
        ''                                                                                                     | null
    }
}
