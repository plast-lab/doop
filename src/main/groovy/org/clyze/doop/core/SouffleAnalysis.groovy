package org.clyze.doop.core

import groovy.transform.CompileStatic
import groovy.transform.InheritConstructors
import groovy.util.logging.Log4j
import org.clyze.doop.common.DoopErrorCodeException
import org.clyze.doop.util.Resource
import org.clyze.doop.utils.ContextRemover
import org.clyze.doop.utils.SouffleOptions
import org.clyze.doop.utils.XTractor
import org.clyze.utils.CheckSum
import org.clyze.utils.OS

import java.nio.file.FileAlreadyExistsException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * The Souffle engine: compiles the assembled logic to an executable with souffle,
 * caching the executables by the checksum of the logic and the compilation flags,
 * and runs it on the facts; or interprets the logic (--souffle-mode interpreted).
 */
@CompileStatic
@InheritConstructors
@Log4j
class SouffleAnalysis extends SouffleCompatibleAnalysis {

	static final String EXE_NAME = "analysis-binary"
	protected static final String TIME_UTIL = "/usr/bin/time"
	protected static final String CHPST_UTIL = '/usr/bin/chpst'

	// The initializers run after the DoopAnalysis constructor has set up the options.
	protected final SouffleOptions souffleOpts = new SouffleOptions(options)
	protected final long monitorInterval = (options.X_MONITORING_INTERVAL.value as long) * 1000
	protected final String analysisBinaryPath = options.USE_ANALYSIS_BINARY.value as String
	protected final boolean runInterpreted = options.SOUFFLE_MODE.value == DoopAnalysisFamily.SOUFFLE_INTERPRETED
	// The compiled executables of this analysis, named by checksum.
	protected final File binaryCacheDir = new File(Doop.souffleAnalysesCache, name)

	static String getExeName() {
		return OS.win ? EXE_NAME + '.exe' : EXE_NAME
	}

	@Override
	protected boolean needsCompilation() {
		return !analysisBinaryPath && !runInterpreted
	}

	@Override
	protected File compile(File analysisFile) {
		return compileLogic(analysisFile)
	}

	@Override
	protected void afterFactGeneration() {
		if (options.X_SERVER_CHA.value) {
			log.info "[CHA...]"
			File methodLookupFile = new File("${Doop.souffleLogicPath}/addons/server-logic/method-lookup-ext.dl")
			if (runInterpreted)
				interpret(methodLookupFile, factsDir, outDir)
			else
				runBinary(compileLogic(methodLookupFile), factsDir, outDir)
			log.info "[CHA Done]"
		}
	}

	@Override
	protected void execute(File analysisFile, File binary) {
		if (runInterpreted)
			interpret(analysisFile, factsDir, outDir)
		else
			runBinary(analysisBinaryPath ? new File(analysisBinaryPath) : binary, factsDir, outDir)
	}

	@Override
	protected void postprocess() {
		super.postprocess()
		if (this.name == "xtractor") XTractor.run(this)
	}

	/**
	 * Compiles a logic file to an executable, reusing a cached one when the logic
	 * and the compilation flags match.
	 *
	 * @return the executable, or null when stopping at the C++ translation
	 */
	protected File compileLogic(File logicFile) {
		if (souffleOpts.useFunctors)
			detectFunctors()

		String checksum = calcChecksum(logicFile)
		File cacheFile = new File(binaryCacheDir, checksum)
		if (cacheFile.exists() && !souffleOpts.debug && !souffleOpts.forceRecompile && !souffleOpts.translateOnly) {
			log.info "Using cached analysis executable ${cacheFile.absolutePath}"
			return cacheFile
		}

		if (souffleOpts.removeContexts)
			removeContexts(logicFile)

		File executable = new File(outDir, exeName)
		String executablePath = executable.canonicalPath
		String logicFilePath = logicFile.canonicalPath
		String souffleCmd = 'souffle'
		String outputCpp = "${executablePath}.cpp"
		String outputCppOpts = "-g ${outputCpp}"
		String outputOpts = souffleOpts.translateOnly ? outputCppOpts : "-o ${executablePath}"
		// On Windows, compile logic to C++ via WSL/Souffle.
		if (OS.win) {
			log.warn("WARNING: Windows detected, using experimental WSL/Cygwin mode.")
			souffleCmd = 'wsl souffle'
			executablePath = makePathWsl(executablePath)
			logicFilePath = makePathWsl(logicFilePath)
			outputOpts = outputCppOpts
		}

		List<String> command = "${souffleCmd} ${outputOpts} ${logicFilePath}".split().toList()
		command << ("-F${factsDir}" as String)
		if (souffleOpts.profile)
			command << ("-p${outDir}/profile.txt" as String)
		if (souffleOpts.debug)
			command << ("-r${outDir}/report.html" as String)
		if (souffleOpts.provenance)
			// Another possible mode is 'explore' but does not support history.
			command << ("--provenance=explain" as String)
		if (souffleOpts.liveProf)
			command << ("--live-profile" as String)
		command << ("-j${souffleOpts.jobs}" as String)

		log.info "Compiling Datalog..."
		log.debug "Compilation command: $command"
		File consoleOutput = runSouffle(command)
		if (OS.win) {
			prepareSourcesForWindowsCompilation(executable, consoleOutput)
			return null
		}
		Files.delete(consoleOutput.toPath())
		if (souffleOpts.translateOnly) {
			log.info "Stopping at C++ translation: ${outputCpp}"
			return null
		}
		cacheCompiledBinary(executable, cacheFile, checksum)
		return cacheFile
	}

	/**
	 * Runs a compiled executable on the facts of factsDir, writing the database
	 * under outDir.
	 */
	protected void runBinary(File binary, File factsDir, File outDir) {
		if (binary == null) {
			log.info "No binary found, aborting."
			return
		}

		File db = new File(outDir, 'database')
		List<String> command = utilsPrefix()
		command.addAll([binary.canonicalPath, '-j' + souffleOpts.jobs,
						'-F' + factsDir.canonicalPath,
						'-D' + db.canonicalPath] as List<String>)
		if (souffleOpts.profile)
			command << ("-p${outDir}/profile.txt" as String)

		String cmd = command.join(" ")
		if (souffleOpts.provenance || souffleOpts.liveProf) {
			String mode = souffleOpts.provenance ? "provenance" : "live profiling"
			println "This process will now exit, run this command to run the analysis with the requested interactive mode (${mode}): rlwrap ${cmd}"
			throw DoopErrorCodeException.error22()
		}

		log.debug "Execution command: ${cmd}"
		log.info "Running analysis"
		executor.enableMonitor(monitorInterval, monitorClosure).execute(command).disableMonitor()
	}

	/**
	 * Interprets a logic file on the facts of factsDir, writing the database
	 * under outDir.
	 */
	protected void interpret(File logicFile, File factsDir, File outDir) {
		if (souffleOpts.removeContexts)
			removeContexts(logicFile)

		File db = new File(outDir, "database")
		List<String> command = utilsPrefix()
		command.addAll(['souffle', logicFile.canonicalPath,
						'-j' + souffleOpts.jobs, '-F' + factsDir.canonicalPath,
						'-D' + db.canonicalPath] as List<String>)
		if (souffleOpts.profile)
			command << ("-p${outDir}/profile.txt" as String)
		if (souffleOpts.debug)
			command << ("-r${outDir}/report.html" as String)

		log.info "Interpreting analysis script"
		log.debug "Interpretation command: ${command.join(' ')}"
		Files.delete(runSouffle(command).toPath())
	}

	/**
	 * Runs souffle with its console output redirected to a temporary file, logging
	 * the output as it comes except for the repeated parts of known warnings.
	 *
	 * @return the file with the console output
	 */
	private File runSouffle(List<String> command) {
		File consoleOutput = Files.createTempFile("", "").toFile()
		consoleOutput.deleteOnExit()
		int ignoreCounter = 0
		executor.executeWithRedirectedOutput(command, consoleOutput) { String line ->
			if (ignoreCounter != 0) ignoreCounter--
			else if (line.startsWith("Warning: No rules/facts defined for relation") ||
					line.startsWith("Warning: Deprecated output qualifier was used")) {
				log.info line
				ignoreCounter = 2
			} else if (line.startsWith("Warning: Record types in output relations are not printed verbatim")) ignoreCounter = 2
			else log.info line
		}
		return consoleOutput
	}

	// The checksum of the logic and the flags that affect the generated code.
	private String calcChecksum(File logicFile) {
		String c1 = CheckSum.checksum(logicFile, DoopAnalysisFactory.HASH_ALGO)
		String c2 = c1 + souffleOpts.profile.toString() + souffleOpts.provenance.toString() + souffleOpts.liveProf.toString()
		return CheckSum.checksum(c2, DoopAnalysisFactory.HASH_ALGO)
	}

	private void cacheCompiledBinary(File executable, File cacheFile, String checksum) {
		binaryCacheDir.mkdirs()
		try {
			// COPY_ATTRIBUTES: Keep execute permission
			Files.copy(executable.toPath(), cacheFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES)
			log.info "Caching analysis executable $checksum in $binaryCacheDir"
		} catch (FileAlreadyExistsException e) {
			// If a cached file is already there, don't overwrite it
			// (it might be used by another analysis), just reuse it.
			log.info (e.message)
		}
	}

	// The command prefix that limits the memory of the analysis or, failing that,
	// gathers its performance statistics.
	private List<String> utilsPrefix() {
		List<String> ret = new ArrayList<>()
		if (souffleOpts.maxMemory) {
			String timeoutUtil = Resource.getResource(SouffleAnalysis.class, log, Resource.TIMEOUT_UTIL)
			if (new File(timeoutUtil).exists()) {
				println "Using ${timeoutUtil} to limit memory usage..."
				ret.addAll(['perl', timeoutUtil, '--confess', '-m', souffleOpts.maxMemory] as List<String>)
			} else if (new File(CHPST_UTIL).exists()) {
				println "Using ${CHPST_UTIL} to limit memory usage..."
				ret.addAll([CHPST_UTIL, "-d ${souffleOpts.maxMemory}" as String] as List<String>)
			} else
				println "Could not find mechanism to limit analysis memory consumption."
		} else if (new File(TIME_UTIL).exists()) {
			println "Using ${TIME_UTIL} to gather performance statistics..."
			ret.add(TIME_UTIL)
		}
		return ret
	}

	// Detect libfunctors.so and create corresponding symbolic link.
	private void detectFunctors() {
		String envVar = "LD_LIBRARY_PATH"
		String ldLibPath = System.getenv(envVar)
		if (ldLibPath != null) {
			String libfunctors = null
			ldLibPath.split(File.pathSeparator).each {
				File f = new File("${it}/libfunctors.so")
				if (f.exists()) {
					libfunctors = f.canonicalPath
				}
			}
			String libName = "libfunctors.so"
			if (libfunctors != null) {
				try {
					Path target = FileSystems.default.getPath(libfunctors)
					Path link = FileSystems.default.getPath(outDir.absolutePath + File.separator + libName)
					Files.createSymbolicLink(link, target)
					log.debug "Created symbolic link: ${link} -> ${target}"
				} catch (UnsupportedOperationException ignored) {
					log.debug "Filesystem does not support symbolic link for file ${libfunctors}"
				} catch (FileAlreadyExistsException ignored) {
					log.warn "WARNING: Could not create link to ${libName}, file already exists."
				}
			} else {
				log.warn "WARNING: No ${libName} in environment variable ${envVar} = '${ldLibPath}'"
			}
		}
	}

	private static void removeContexts(File logicFile) {
		File backupFile = new File("${logicFile}.backup")
		Files.copy(logicFile.toPath(), backupFile.toPath(), StandardCopyOption.COPY_ATTRIBUTES)
		ContextRemover.removeContexts(backupFile, logicFile)
	}

	/**
	 * Replace "C:\foo\bar" with "/mnt/c/foo/bar" for WSL compatibility.
	 * @param path  the original path
	 * @return      the WSL-compatible path
	 */
	private static String makePathWsl(String path) {
		String ret = path.replace('\\', '/')
		for (char c in 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'.toCharArray()) {
			if (ret.startsWith("${c}:")) {
				ret = '/mnt/' + Character.toLowerCase(c) + ret.substring(2)
				break
			}
		}
		println "${path} -> ${ret}"
		return ret
	}

	private void prepareSourcesForWindowsCompilation(File executable, File consoleOutputFile) {
		Path tmpSouffleInclude = Files.createTempDirectory("")
		for (String includeDir : ['/usr/local/include/souffle', '/usr/include/souffle']) {
			List<String> copy = ['wsl', 'cp', '-R', includeDir, makePathWsl(tmpSouffleInclude.toString())] as List<String>
			println copy
			try {
				executor.executeWithRedirectedOutput(copy, consoleOutputFile, { println it })
			} catch (Throwable t) {
				println "ERROR: ${t.message}"
			}
		}

		// Stop evaluation and show compilation command for user.
		List<String> compile = ['g++',
								'-I', tmpSouffleInclude.toString(),
								'-Wa,-mbig-obj',
								'-O3',
								executable.canonicalPath + '.cpp',
								'-o', executable.canonicalPath] as List<String>
		println("Use this command to compile the analysis logic: " + compile.join(' ') + '\n' +
				"Then, rerun Doop with the binary (option --${DoopAnalysisFamily.USE_ANALYSIS_BINARY_NAME}).")
	}
}
