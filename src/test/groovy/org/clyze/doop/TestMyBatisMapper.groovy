package org.clyze.doop

import org.clyze.analysis.Analysis
import spock.lang.Specification

/**
 * Test 140 (--open-programs jackee): MyBatis mapper interfaces found by @MapperScan
 * are beans whose object is a proxy implementing them, and their statements return
 * result objects of the declared type (in an ArrayList for a List). @MapperScan("app.dao")
 * scans app.dao and app.dao.sub; @MapperScans({@MapperScan(basePackageClasses = Marker.class,
 * annotationClass = Mapper.class)}) scans app.extra for @Mapper interfaces only, so
 * UntaggedMapper is not a mapper. Helper, outside every scanned package, keeps its
 * ordinary bean.
 */
class TestMyBatisMapper extends DoopSpec {

    def "Test 140 (MyBatis mapper beans and statement results)"() {
        when:
        String dir = 'tests/140-mybatis-mapper'
        Analysis analysis = analyzeTest('140-mybatis-mapper', "${dir}/140-mybatis-mapper.jar",
                                        ['-l', "${dir}/140-mybatis-mapper-lib.jar", '--open-programs', 'jackee',
                                         '--platform', 'java_8', '--full-facts'] + souffleInterpreter, 'context-insensitive', 'test-140-mybatis-mapper')
        Map<String, Set<String>> field = [:].withDefault { [] as Set }
        new File("${analysis.database}/InstanceFieldPointsTo.csv").eachLine {
            String[] t = it.split('\t')
            if (t[2].startsWith('<app.Shop: ')) field[t[2]] << t[1]
        }
        List<String> unresolved = new File("${analysis.database}/UnresolvedInjection.csv").readLines()
        Set<String> reachable = new File("${analysis.database}/Reachable.csv").readLines() as Set

        then:
        field['<app.Shop: app.dao.GoodsMapper goods>'] == ['app.dao.GoodsMapper::MockObject'] as Set
        field['<app.Shop: app.dao.sub.CategoryMapper categories>'] == ['app.dao.sub.CategoryMapper::MockObject'] as Set
        field['<app.Shop: app.extra.TaggedMapper tagged>'] == ['app.extra.TaggedMapper::MockObject'] as Set
        !field['<app.Shop: app.extra.UntaggedMapper untagged>'].contains('app.extra.UntaggedMapper::MockObject')
        field['<app.Shop: app.other.Helper helper>'] == ['app.other.HelperImpl::MockObject'] as Set
        field['<app.Shop: app.Goods one>'] == ['app.Goods::MockObject'] as Set
        field['<app.Shop: java.util.List all>'] == ['<<mybatis list app.Goods>>'] as Set
        field['<app.Shop: java.util.List children>'] == ['<<mybatis list app.Category>>'] as Set
        // GoodsMapper.xml reads the @Param("example") criteria (foreach over its
        // List, then each Criteria's List of Criterion), each element of the
        // @Param("selective") Column... array, and the record's name; selectKey sets
        // the record's id. The getters it doesn't read stay unreached.
        reachable.containsAll(['<app.GoodsExample: java.util.List getOredCriteria()>',
                               '<app.GoodsExample$Criteria: boolean isValid()>',
                               '<app.GoodsExample$Criteria: java.util.List getCriteria()>',
                               '<app.GoodsExample$GeneratedCriteria: boolean isValid()>',
                               '<app.GoodsExample$GeneratedCriteria: java.util.List getCriteria()>',
                               '<app.GoodsExample$Criterion: boolean isNoValue()>',
                               '<app.GoodsExample$Criterion: boolean isSingleValue()>',
                               '<app.GoodsExample$Criterion: java.lang.String getCondition()>',
                               '<app.GoodsExample$Criterion: java.lang.Object getValue()>',
                               '<app.Goods$Column: java.lang.String getEscapedColumnName()>',
                               '<app.Goods: void setId(long)>'])
        !reachable.contains('<app.GoodsExample$Criteria: java.lang.String getUnused()>')
        !reachable.contains('<app.GoodsExample$GeneratedCriteria: java.lang.String getUnused()>')
        !reachable.contains('<app.GoodsExample$Criterion: java.lang.String getTypeHandler()>')
        !reachable.contains('<app.Goods$Column: java.lang.String getJavaProperty()>')
        // insertBatch's foreach over its List<Goods> reads each Goods's price. The
        // foreach items are the elements of the collection's declared element type
        // (Criterion, Goods): the Note in another list, which the context-insensitive
        // list model mixes in, is no item. Criteria's getCriteria() is a bridge
        // without a generic signature; its type is that of the method it forwards to.
        reachable.contains('<app.Goods: int getPrice()>')
        reachable.findAll { it.startsWith('<app.Note: ') } == ['<app.Note: void <init>()>'] as Set
        unresolved.findAll { it.startsWith('<app.Shop: ') } == ['<app.Shop: app.extra.UntaggedMapper untagged>\tfield\tno-candidate']
    }
}
