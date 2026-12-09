package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 143 (--open-programs jackee): data binding. OrderController's request bodies are read and
 * its responses written by Jackson, its form parameter bound by WebDataBinder: no application
 * code calls those accessors. Order is created by its @JsonCreator constructor and its
 * List<Line> elements by Line's no-arg constructor and setters; Receipt's getters, its
 * @JsonProperty method and its nested Customer's getter are written; the Summary inside a
 * ResponseEntity<List<Summary>> is written; SearchForm and its nested Page are created and
 * filled; the JAXBContext created for Catalog binds it and its Entry elements both ways.
 * Nothing binds Unbound, and reading a Line calls no getter.
 */
class TestDataBinding extends DoopSpec {

    def "Test 143 (data binding)"() {
        when:
        String dir = 'tests/143-data-binding'
        Analysis analysis = analyzeTest('143-data-binding', "${dir}/143-data-binding.jar",
                ['-l', "${dir}/143-data-binding-lib.jar", '--open-programs', 'jackee',
                 '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-143-data-binding')
        Set<String> reachable = new File("${analysis.database}/Reachable.csv").readLines() as Set

        then:
        reachable.containsAll([
            '<app.Order: void <init>(java.util.List)>',
            '<app.Line: void <init>()>', '<app.Line: void setSku(java.lang.String)>', '<app.Line: void setQty(int)>',
            '<app.Receipt: int getLines()>', '<app.Receipt: long computeTotal()>', '<app.Receipt: app.Customer getCustomer()>',
            '<app.Customer: java.lang.String getName()>',
            '<app.Summary: java.lang.String getName()>',
            '<app.SearchForm: void <init>()>', '<app.SearchForm: void setQuery(java.lang.String)>',
            '<app.SearchForm: void setPage(app.Page)>', '<app.Page: void <init>()>', '<app.Page: void setNumber(int)>',
            '<app.Catalog: void <init>()>', '<app.Catalog: void setEntries(java.util.List)>', '<app.Catalog: java.util.List getEntries()>',
            '<app.Entry: void <init>()>', '<app.Entry: void setName(java.lang.String)>', '<app.Entry: java.lang.String getName()>'])
        !reachable.contains('<app.Unbound: void setX(java.lang.String)>')
        !reachable.contains('<app.Unbound: java.lang.String getX()>')
        !reachable.contains('<app.Line: java.lang.String getSku()>')
    }
}
