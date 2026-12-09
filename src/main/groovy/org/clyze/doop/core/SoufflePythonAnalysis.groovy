package org.clyze.doop.core

import groovy.transform.CompileStatic
import groovy.transform.InheritConstructors
import groovy.util.logging.Log4j

/**
 * The Souffle engine over the Python facts and logic: the same pipeline with
 * the Python schema, analyses and statistics assembled instead of the Java ones.
 */
@CompileStatic
@InheritConstructors
@Log4j
class SoufflePythonAnalysis extends SouffleAnalysis {

	@Override
	protected void initDatabase(File analysis) {
		cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/python/facts/schema.dl")
		cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/python/facts/import-entities.dl")
		cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/python/facts/import-facts.dl")
		cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/python/facts/post-process.dl")
	}

	@Override
	protected void assembleMainAnalysis(File analysis) {
		cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/python/analyses/${name}/analysis.dl")
	}

	@Override
	protected void assembleAnalysisStats(File analysis) {
		if (options.X_STATS_NONE.value) return
		cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/python/addons/statistics/statistics-simple.dl")
	}

	// The server CHA query is Java logic (method lookup over the Java facts).
	@Override
	protected void afterFactGeneration() { }

	@Override
	void processRelation(String query, Closure outputLineProcessor) {
		query = query.replaceAll(":", "_")
		def file = new File(this.outDir, "database/${query}.csv")
		if (!file.exists()) throw new FileNotFoundException(file.canonicalPath)
		file.eachLine { outputLineProcessor.call(it.replaceAll("\t", ", ")) }
	}
}
