package org.clyze.doop.core

import groovy.transform.CompileStatic
import groovy.transform.InheritConstructors
import groovy.util.logging.Log4j
import org.clyze.utils.Helper

import java.nio.file.Files
import java.util.concurrent.Future

import static groovy.io.FileType.FILES

/**
 * The Souffle engine run once per user-defined partition (--user-defined-partitions):
 * the facts are generated once and the compiled logic runs on them in parallel, each
 * run in its own child directory (<outDir>-part-N) with a different primary partition.
 * The results stay in the child databases; the parent database gets a Stats_Metrics.csv
 * with the counts of the merged main relations.
 */
@CompileStatic
@InheritConstructors
@Log4j
class SoufflePartitionedAnalysis extends SouffleAnalysis {

	// Metric id, label and relation of the counts merged across the partitions, in
	// the order they are written.
	private static final List<String[]> MERGED_METRICS = [
		['1.0', 'var points-to (INS)', 'VarPointsTo'],
		['8.0', 'call graph edges (INS)', 'CallGraphEdge'],
		['11.0', 'reachable methods (INS)', 'Reachable'],
		['22.0', 'reachable casts that may fail', 'MayFailCast'],
		['14.0', 'polymorphic call sites', 'PolymorphicCallSite'],
		['5.0', 'app var points-to (INS)', 'VarPointsToApp'],
		['25.5', 'app reachable methods (INS)', 'ReachableApp'],
		['25.0', 'app reachable casts that may fail', 'MayFailCastApp'],
		['18.0', 'app polymorphic call sites', 'PolymorphicCallSiteApp'],
	].collect { it as String[] }

	// The partition names, in the order of their child directories; known after
	// fact generation (TypeToPartition.facts is written then).
	private List<String> partitions

	// The logic always runs compiled, once per partition; interpreted mode is not supported.
	@Override
	protected boolean needsCompilation() {
		return !analysisBinaryPath
	}

	@Override
	protected void afterFactGeneration() {
		super.afterFactGeneration()
		partitions = readPartitions()
		for (int i = 0; i < partitions.size(); i++)
			prepareChildDir(partitions[i], childOutDir(i + 1))
	}

	@Override
	protected void execute(File analysisFile, File binary) {
		File analysisBinary = analysisBinaryPath ? new File(analysisBinaryPath) : binary
		List<Future<?>> runs = []
		for (int i = 0; i < partitions.size(); i++) {
			String partition = partitions[i]
			File childOutDir = childOutDir(i + 1)
			runs << BACKGROUND_TASKS.submit(new Runnable() {
				@Override
				void run() {
					long executionTime = Helper.timing {
						runBinary(analysisBinary, new File(childOutDir, 'facts'), childOutDir)
					}
					log.info "Partition ${partition}: analysis execution time (sec): ${executionTime}"
				}
			})
		}
		// Waits for all; the first failure propagates.
		for (Future<?> run : runs) run.get()
	}

	// The results are in the child databases, so the generic post-processing of the
	// parent database does not apply; only the merged counts are produced.
	@Override
	protected void postprocess() {
		new File(database, "Stats_Metrics.csv").withWriter { Writer w ->
			for (String[] metric : MERGED_METRICS)
				w.writeLine("${metric[0]}\t${metric[1]}\t${countMerged(metric[2])}")
		}
	}

	private List<String> readPartitions() {
		Map<String, Integer> partitionSizes = new LinkedHashMap<>()
		new File(factsDir, "TypeToPartition.facts").eachLine { String line ->
			String partition = line.split('\t')[1]
			partitionSizes.put(partition, (partitionSizes.get(partition) ?: 0) + 1)
		}
		partitionSizes.each { String partition, Integer size ->
			log.info "Partition: ${partition} size: ${size}"
		}
		return partitionSizes.keySet().toList()
	}

	private File childOutDir(int partitionNumber) {
		return new File(outDir.canonicalPath + "-part-" + partitionNumber)
	}

	// A fresh child directory whose facts are links to the shared ones, plus the
	// partition this child analyzes.
	private void prepareChildDir(String partition, File childOutDir) {
		if (childOutDir.exists())
			childOutDir.deleteDir()
		File childFactsDir = new File(childOutDir, "facts")
		childFactsDir.mkdirs()
		factsDir.eachFileMatch(FILES, ~/.*\.facts/) { File factsFile ->
			Files.createSymbolicLink(new File(childFactsDir, factsFile.name).toPath(), factsFile.toPath())
		}
		new File(childFactsDir, "PrimaryPartition.facts").withWriter { Writer w -> w.writeLine(partition) }
	}

	private int countMerged(String relation) {
		Set<String> lines = new HashSet<>()
		for (int i = 0; i < partitions.size(); i++)
			new File(childOutDir(i + 1), "database/${relation}.csv").eachLine { String line -> lines.add(line) }
		return lines.size()
	}
}
