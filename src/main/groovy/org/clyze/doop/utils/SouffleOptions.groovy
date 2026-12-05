package org.clyze.doop.utils

import groovy.transform.CompileStatic
import org.clyze.analysis.AnalysisOption
import org.clyze.doop.core.DoopAnalysisFamily

@CompileStatic
class SouffleOptions {
    /** Enable Souffle profiler. */
    boolean profile
    /** Enable debugging mode. */
    boolean debug
    /** Enable Souffle provenance. */
    boolean provenance
    /** Enable live profiler. */
    boolean liveProf
    /** Force logic recompilation. */
    boolean forceRecompile
    /** Only translate to C++. Used to test that Datalog inputs are well-formed. */
    boolean translateOnly
    /** Remove contexts from the final logic (experimental). */
    boolean removeContexts
    /** Use custom functors. */
    boolean useFunctors
    /** Maximum memory to use. */
    String maxMemory
    /** Number of jobs to use. */
    int jobs
    /** Read the input facts as Parquet (R.parquet) instead of R.facts. */
    boolean parquetFacts
    /** Write the analysis outputs as Parquet (R.parquet) instead of CSV. */
    boolean parquetOutputs
    /** Compression of Parquet outputs (none, snappy, zstd). */
    String outputCompression
    /** Facts cache (--facts-cache): the number of entry slots every fact relation is also read from. */
    int factsCacheSlots
    /** Facts cache: the facts files (R.facts) read from the slots. */
    Set<String> factsCacheFiles
    /** Facts cache: the facts files the logic reads, but not from the slots (inside components, or not entry relations). */
    Set<String> factsCacheSkipped = java.util.concurrent.ConcurrentHashMap.newKeySet()

    SouffleOptions() {}

    SouffleOptions(Map<String, AnalysisOption> options) {
        this.profile = options.SOUFFLE_PROFILE?.value as boolean
        this.debug = options.SOUFFLE_DEBUG?.value as boolean
        this.provenance = options.SOUFFLE_PROVENANCE?.value as boolean
        this.liveProf = options.SOUFFLE_LIVE_PROFILE?.value as boolean
        this.forceRecompile = options.SOUFFLE_FORCE_RECOMPILE?.value as boolean
        this.translateOnly = options.SOUFFLE_MODE?.value == DoopAnalysisFamily.SOUFFLE_TRANSLATED
        this.removeContexts = options.X_CONTEXT_REMOVER?.value as boolean
        this.useFunctors = options.SOUFFLE_USE_FUNCTORS?.value as boolean
        this.maxMemory = options.MAX_MEMORY?.value as String
        this.jobs = options.SOUFFLE_JOBS?.value as int
        this.parquetFacts = options.FACTS_FORMAT?.value == DoopAnalysisFamily.FACTS_FORMAT_PARQUET
        this.parquetOutputs = options.SOUFFLE_OUTPUT_FORMAT?.value == DoopAnalysisFamily.FACTS_FORMAT_PARQUET
        this.outputCompression = (options.SOUFFLE_OUTPUT_COMPRESSION?.value as String) ?: 'zstd'
    }
}
