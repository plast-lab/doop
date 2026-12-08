package org.clyze.doop.core

import groovy.transform.CompileStatic
import groovy.transform.InheritConstructors
import groovy.util.logging.Log4j
import org.clyze.doop.utils.FlowLogTransformer
import org.clyze.utils.CheckSum

@CompileStatic
@InheritConstructors
@Log4j
class FlowLogAnalysis extends SouffleCompatibleAnalysis {

	@Override
	protected File compile(File analysisFile) {
		String checksum = calcAnalysisFileChecksum(analysisFile)
		String flowLogBinaryName = getName() + "_" + checksum
		File flowLogBinaryDir = determineGeneratedBinaryTargetDir()
		File flowLogBinary = new File(flowLogBinaryDir, flowLogBinaryName)

		if (flowLogBinary.exists()) {
			log.debug "Using cached flowlog binary: ${flowLogBinary.canonicalPath}"
			return flowLogBinary
		}

		File cargoTargetDir = determineCargoTargetDir()

		File flowLogBuildDir = new File(outDir, "flowlog_build")
		flowLogBuildDir.mkdirs()

		// Rewrites the analysis file in place: nothing reads it until execute().
		new FlowLogTransformer(analysisFile)
				.dropPlanDirectives()
				.dropInlineQualifiers()
				.rewriteNullaryMetrics()
				.nameAggregateWildcards()
				.recordsToTuples()
				.writeTo(analysisFile)

		File db = new File(outDir, 'database')
		List<String> compilationCommandParts = List.of(
				options.FLOWLOG_COMPILER.value as String,
				"-F", factsDir.canonicalPath,
				"-D", db.canonicalPath,
				"-o", flowLogBinary.canonicalPath,
				"-B", flowLogBuildDir.canonicalPath,
				"-T", cargoTargetDir.canonicalPath,
				"--str-intern",
				//"--check"
				analysisFile.canonicalPath
		)
		log.debug "Compilation command ${compilationCommandParts.join(' ')}"

		File outFile = new File(outDir, "flowlog-compile.log")
		outFile.createNewFile()
		executor.executeWithRedirectedOutput(compilationCommandParts, outFile) {
			log.debug it
		}
		log.debug "Compiled flowlog binary: ${flowLogBinary.canonicalPath}"
		return flowLogBinary
	}

	@Override
	protected void execute(File analysisFile, File binary) {
		long monitorInterval = (options.X_MONITORING_INTERVAL.value as long) * 1000
		int workers = options.FLOWLOG_WORKERS.value as Integer ?: 4
		File db = new File(outDir, 'database')

		List<String> executionCommandParts = List.of(
				binary.canonicalPath,
				"-F", factsDir.canonicalPath,
				"-D", db.canonicalPath,
				"-w", workers.toString()
		)
		log.debug "Execution command ${executionCommandParts.join(' ')}"

		File outFile = new File(outDir, "flowlog-run.log")
		outFile.createNewFile()
		executor.enableMonitor(monitorInterval, monitorClosure)
				.executeWithRedirectedOutput(executionCommandParts, outFile) {
					log.debug it
				}
				.disableMonitor()
	}

	protected String calcAnalysisFileChecksum(File analysisFile) {
		return CheckSum.checksum(analysisFile, DoopAnalysisFactory.HASH_ALGO)
	}

	protected File determineCargoTargetDir() {
		File cargoTargetDir = new File("${Doop.doopCache}/flowlog-analyses/cargo")
		cargoTargetDir.mkdirs()
		return cargoTargetDir
	}

	protected File determineGeneratedBinaryTargetDir() {
		File dir = new File("${Doop.doopCache}/flowlog-analyses/bin")
		dir.mkdirs()
		return dir
	}
}
