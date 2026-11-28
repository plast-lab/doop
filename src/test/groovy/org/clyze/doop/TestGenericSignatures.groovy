package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 135 (--open-programs jackee): the declared generic types from the class
 * files' Signature attributes.
 */
class TestGenericSignatures extends DoopSpec {

    static List<List<String>> rows(Analysis analysis, String file) {
        new File("${analysis.database}/${file}").readLines().collect { it.split('\t') as List<String> }
    }

    def "Test 135 (generic signature facts)"() {
        when:
        String dir = 'tests/135-generic-signatures'
        Analysis analysis = analyzeTest('135-generic-signatures', "${dir}/135-generic-signatures.jar",
                                        ['-l', "${dir}/135-generic-signatures-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8'] + souffleInterpreter, 'context-insensitive', 'test-135-generic-signatures')
        String max = '<app.Shapes: java.lang.Comparable max(java.util.List,java.lang.Comparable)>'
        String u = "U@${max}"
        Map<String, String> fieldType = rows(analysis, 'Field-SignatureType.facts').collectEntries { [(it[0]): it[1]] }

        then:
        fieldType['<app.Shapes: java.util.Map index>'] == 'java.util.Map<K@app.Shapes,java.util.List<? extends java.lang.Number>>'
        fieldType['<app.Shapes: java.lang.Comparable[] keys>'] == 'K@app.Shapes[]'
        fieldType['<app.Shapes: app.Shapes$Inner inner>'] == 'app.Shapes<K@app.Shapes>$Inner<java.lang.String>'
        fieldType['<app.Shapes$Inner: java.lang.Object value>'] == 'V@app.Shapes$Inner'
        ['app.Shapes<K@app.Shapes>$Inner<java.lang.String>', 'app.Shapes$Inner'] in rows(analysis, 'ParameterizedType.facts')
        ['app.Shapes<K@app.Shapes>$Inner<java.lang.String>', '0', 'java.lang.String'] in rows(analysis, 'ParameterizedType-Argument.facts')
        ['K@app.Shapes[]', 'K@app.Shapes'] in rows(analysis, 'GenericArrayType.facts')
        ['? extends java.lang.Number', 'extends', 'java.lang.Number'] in rows(analysis, 'WildcardType.facts')
        ['K@app.Shapes', 'app.Shapes', '0', 'K'] in rows(analysis, 'TypeParameter.facts')
        ['K@app.Shapes', '0', 'java.lang.Comparable<K@app.Shapes>'] in rows(analysis, 'TypeParameter-Bound.facts')
        [u, max, '0', 'U'] in rows(analysis, 'TypeParameter.facts')
        [max, u] in rows(analysis, 'Method-SignatureReturn.facts')
        [max, '0', "java.util.List<? super ${u}>".toString()] in rows(analysis, 'Method-SignatureParam.facts')
        [max, '1', u] in rows(analysis, 'Method-SignatureParam.facts')
        ['app.ZoneRepository', 'app.BaseRepository', 'app.BaseRepository<app.Zone>'] in rows(analysis, 'Class-SignatureSupertype.facts')
    }
}
