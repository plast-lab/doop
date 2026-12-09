package org.clyze.doop.core

import groovy.transform.CompileStatic
import groovy.transform.InheritConstructors
import groovy.util.logging.Log4j
import org.clyze.doop.common.DoopErrorCodeException
import org.clyze.doop.jimple.JimpleProcessor
import org.clyze.doop.soot.DoopConventions
import org.clyze.doop.utils.CPreprocessor
import org.clyze.doop.utils.ConfigurationGenerator
import org.clyze.doop.utils.TACGenerator
import org.clyze.utils.Helper
import org.clyze.utils.JHelper

import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Callable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Future

import static org.apache.commons.io.FileUtils.deleteQuietly
import static org.apache.commons.io.FileUtils.sizeOfDirectory
import static org.apache.commons.io.FilenameUtils.getBaseName

@CompileStatic
@InheritConstructors
@Log4j
abstract class SouffleCompatibleAnalysis extends DoopAnalysis {

	// Analyses that do NOT instantiate the `mainAnalysis` Souffle component: they
	// include neither main/single-phase-analysis.dl nor main/two-phase-analysis.dl,
	// providing their own self-contained points-to instead. The central mocking
	// layer #includes mocking-core.dl, which references mainAnalysis.*, so it must
	// NOT be appended for these -- doing so fails Souffle compilation with an
	// unknown-relation error on mainAnalysis.* (e.g. the 'micro' analysis).
	static final Set<String> ANALYSES_WITHOUT_MAIN =
		['basic-only', 'data-flow', 'micro',
		 'sound-may-point-to', 'xtractor'] as Set

	/**
	 * Seconds spent in {@link #compile}, measured by the template (so that the
	 * engines do not touch the metrics file); written from the pool thread,
	 * read after the future has been collected.
	 */
	private volatile long compilationTime

	/**
	 * The analysis pipeline: assemble the logic, compile it alongside fact
	 * generation, run it, post-process. The engines fill in the hooks
	 * {@link #needsCompilation}, {@link #compile}, {@link #afterFactGeneration}
	 * and {@link #execute}; the option switches (facts-only, dry-run, serialized
	 * compilation) and the runtime metrics are handled here.
	 */
	@Override
	void run() {
		log.info "[Task ASSEMBLE...]"
		File analysis = prepareAnalysisFile()
		initDatabase(analysis)
		File analysisFile = assembleAnalysis(analysis)
		File runtimeMetricsFile = prepareRuntimeMetricsFile()
		log.info "[Task ASSEMBLE Done]"

		// Null when there is nothing to compile (facts only, interpreted mode,
		// a user-supplied binary): the engine then runs on analysisFile alone.
		Future<File> compilation = null
		if (!options.FACTS_ONLY.value && needsCompilation()) {
			if (options.X_SERIALIZE_FACTGEN_COMPILATION.value) {
				// Compile here, before fact generation, instead of alongside it.
				compilation = CompletableFuture.completedFuture(timedCompile(analysisFile))
			} else {
				compilation = BACKGROUND_TASKS.submit(new Callable<File>() {
					@Override
					File call() { return timedCompile(analysisFile) }
				})  
			}
		}

		try {
			log.info "[Task FACTS...]"
			generateFacts()
			afterFactGeneration()
			log.info "[Task FACTS Done]"
			runtimeMetricsFile.append("fact generation time (sec)\t${factGenTime}\n")
			if (options.FACTS_ONLY.value) return

			File binary = null
			if (compilation) {
				// Blocks only in the parallel case; a compilation failure surfaces here.
				if (!compilation.done)
					log.info "Waiting for the compilation to finish..."
				binary = compilation.get()
				log.info "Analysis compilation time (sec): ${compilationTime}"
				runtimeMetricsFile.append("analysis compilation time (sec)\t${compilationTime}\n")
			}
			if (options.DRY_RUN.value) return

			log.info "[Task RUN...]"
			long executionTime = Helper.timing { execute(analysisFile, binary) }
			log.info "[Task RUN Done]"
			log.info "Analysis execution time (sec): ${executionTime}"
			runtimeMetricsFile.append("analysis execution time (sec)\t${executionTime}\n")
			int dbSize = (sizeOfDirectory(database) / 1024).intValue()
			runtimeMetricsFile.append("disk footprint (KB)\t${dbSize}\n")
			postprocess()
		} finally {
			Files.move(runtimeMetricsFile.toPath(), new File(database, "Stats_Runtime.csv").toPath(), StandardCopyOption.REPLACE_EXISTING)
		}
	}

	protected File timedCompile(File analysisFile) {
		log.info "[Task COMPILE...]"
		File binary = null
		compilationTime = Helper.timing { binary = compile(analysisFile) }
		log.info "[Task COMPILE Done]"
		return binary
	}

	/**
	 * Whether {@link #compile} must run for this analysis. Engines return false
	 * when the logic is interpreted or a compiled binary is supplied by the user.
	 */
	protected boolean needsCompilation() {
		return true
	}

	/**
	 * Compiles the preprocessed analysis logic; runs on {@link #BACKGROUND_TASKS},
	 * concurrently with fact generation, and must not touch the facts directory.
	 *
	 * @param analysisFile  the preprocessed analysis logic
	 * @return the executable to pass to {@link #execute}
	 */
	abstract protected File compile(File analysisFile)

	/**
	 * Runs after fact generation, before the facts-only exit: facts
	 * post-processing and any logic that runs on the facts alone.
	 */
	protected void afterFactGeneration() { }

	/**
	 * Runs the analysis.
	 *
	 * @param analysisFile  the preprocessed analysis logic
	 * @param binary        the result of {@link #compile}, null when
	 *                      {@link #needsCompilation} was false
	 */
	abstract protected void execute(File analysisFile, File binary)

	protected File prepareAnalysisFile() {
		File analysis = new File(outDir, "${name}.dl")
		deleteQuietly(analysis)
		analysis.createNewFile()
		return analysis
	}

	protected File prepareRuntimeMetricsFile() {
		File runtimeMetricsFile = File.createTempFile('Stats_Runtime', '.csv')
		log.debug "Using intermediate runtime metrics file: ${runtimeMetricsFile.canonicalPath}"
		runtimeMetricsFile.deleteOnExit()
		runtimeMetricsFile.createNewFile()
		return runtimeMetricsFile
	}

	protected void initDatabase(File analysis) {
		cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/facts/facts.dl")
		handleImportDynamicFacts()
	}

	protected File assembleAnalysis(File analysis) {
		assembleMainAnalysis(analysis)
		assembleAnalysisStats(analysis)

		File generatedFile = File.createTempFile("gen_", ".dl", outDir)
		cpp.disableLineMarkers().enableLogOutput()
		cpp.preprocessIfExists(generatedFile.canonicalPath, analysis.canonicalPath)
		return generatedFile
	}

	protected void assembleMainAnalysis(File analysis) {

		// Check the open programs argument before calling the preprocessor.
		String openProgramsProfile = null
		String openProgramsRules = options.OPEN_PROGRAMS.value
		if (openProgramsRules) {
			openProgramsProfile = "${Doop.souffleLogicPath}/addons/open-programs/rules-${openProgramsRules}.dl"
			if (!(new File(openProgramsProfile)).exists())
				throw DoopErrorCodeException.error35("Open program rules profile does not exist: " + openProgramsProfile)
		}

		cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/basic/basic.dl")
		cpp.includeAtEnd("$analysis", "${Doop.souffleAnalysesPath}/${getBaseName(analysis.name)}/analysis.dl")

		// Central open-world mock-object layer, included for every analysis that
		// instantiates the mainAnalysis component (i.e. NOT the self-contained ones in
		// ANALYSES_WITHOUT_MAIN -- the layer references mainAnalysis.* and would fail to
		// compile for them): it mocks receivers/arguments/fields/arrays for every
		// EntryPointMethod -- the main method's args, JUnit/keep roots, and any
		// open-programs entry points.
		if (!(getBaseName(analysis.name) in ANALYSES_WITHOUT_MAIN)) {
			cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/main/mocking/mocking-representative-subtypes.dl")

			// Deep dispatch through Java service-provider registries (ServiceLoader /
			// META-INF/services). Consumes the ServiceProvider facts emitted by fact
			// generation and binds loaded services to their registered providers.
			// After the mocking layer: it uses the mock-minting macros and mainAnalysis.*.
			// Off by default (baseline); --deepspatch enables it for the generic layer.
			if (options.DEEPSPATCH.value)
				cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/addons/deepspatch.dl")
		}

		if (options.INFORMATION_FLOW.value) {
			String infoflowDir = "${Doop.souffleLogicPath}/addons/information-flow"
			if (options.ANALYSIS.value == 'data-flow')
				cpp.includeAtEnd("$analysis", "${infoflowDir}/rules-data-flow.dl")
			else
				cpp.includeAtEnd("$analysis", "${infoflowDir}/rules.dl")
			cpp.includeAtEnd("$analysis", "${infoflowDir}/${options.INFORMATION_FLOW.value}${INFORMATION_FLOW_SUFFIX}.dl")
		}

		if (openProgramsProfile) {
			log.debug "Using open-programs rules: ${openProgramsRules}"
			cpp.includeAtEnd("$analysis", openProgramsProfile)
		}

		if (options.SANITY.value) {
			cpp.includeAtEnd("$analysis", "${Doop.souffleLogicPath}/addons/sanity.dl")
			if (options.DISTINGUISH_REFLECTION_ONLY_STRING_CONSTANTS.value) {
				log.warn("WARNING: The sanity check is not fully compatible with --" + options.DISTINGUISH_REFLECTION_ONLY_STRING_CONSTANTS.name)
			}
			if (options.DISTINGUISH_ALL_STRING_CONSTANTS.value) {
				log.warn("WARNING: The sanity check is not fully compatible with --" + options.DISTINGUISH_ALL_STRING_CONSTANTS.name)
			}
			if (options.NO_MERGES.value) {
				log.warn("WARNING: The sanity check is not fully compatible with --" + options.NO_MERGES.name)
			}
		}

		if (options.EXTRA_LOGIC.value) {
			Collection<String> extras = options.EXTRA_LOGIC.value as List<String>
			for (String extraFile : extras) {
				File extraLogic = new File(extraFile)
				if (!extraLogic.exists())
					throw new RuntimeException("Extra logic file does not exist: ${extraLogic}")
				String extraLogicPath = extraLogic.canonicalPath
				// Safety: check file extension to avoid using this mechanism
				// to read files from anywhere in the system.
				if (extraLogicPath.endsWith('.dl')) {
					log.info "Adding extra logic file ${extraLogicPath}"
					cpp.includeAtEnd("${analysis}", extraLogicPath)
				} else
					log.warn "WARNING: Ignoring file not ending in .dl: ${extraLogicPath}"
			}
		}
	}

	protected void assembleAnalysisStats(File analysis) {
		def statsPath = "${Doop.souffleLogicPath}/addons/statistics"
		if (options.X_EXTRA_METRICS.value) {
			cpp.includeAtEnd("$analysis", "${statsPath}/metrics.dl")
		}

		if (options.X_STATS_NONE.value) return

		def specialStats = new File("${Doop.souffleAnalysesPath}/${name}/statistics.dl")
		if (specialStats.exists()) {
			cpp.includeAtEnd("$analysis", specialStats.toString())
			return
		}

		cpp.includeAtEnd("$analysis", "${statsPath}/statistics-simple.dl")

		if (options.X_STATS_FULL.value || options.X_STATS_DEFAULT.value) {
			cpp.includeAtEnd("$analysis", "${statsPath}/statistics.dl")
		}
	}

	@Override
	void processRelation(String query, Closure outputLineProcessor) {
		query = query.replaceAll(":", "_")
		def file = new File(this.outDir, "database/${query}.csv")
		if (!file.exists()) throw new FileNotFoundException(file.canonicalPath)
		file.eachLine { outputLineProcessor.call(it) }
	}

	protected void postprocess() {
		try {
			if (options.GENERATE_OPTIMIZATION_DIRECTIVES.value) {
				File configurationsDir = new File(database, 'configurations')
				configurationsDir.mkdirs()
				new ConfigurationGenerator(outDir.canonicalPath, configurationsDir.canonicalPath).generateConfigurations()
			}
		} catch (Throwable t) {
			log.error "ERROR: Configuration generation failed: ${t.message}"
		}

		try {
			if (options.SARIF.value && options.GENERATE_JIMPLE.value) {
				String version = JHelper.getVersionInfo(Doop.class)
				new JimpleProcessor(DoopConventions.jimpleDir(factsDir.canonicalPath), database, database, version, false).process()
			}
		} catch (Throwable t) {
			log.error "ERROR: SARIF generation failed: ${t.message}"
		}

		try {
			if (options.GENERATE_TAC.value) {
				TACGenerator.run(factsDir, new File(factsDir, "Methods.tac"))
			}
		} catch (Throwable t) {
			log.error "ERROR: TAC generation failed: ${t.message}"
		}
	}
}
