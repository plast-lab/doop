# Running Doop on FlowLog

Doop's analysis logic is written for [Soufflé](http://souffle-lang.org/).
The same logic can be compiled and run with
[FlowLog](https://github.com/flowlog-rs/flowlog), a Datalog engine that
compiles a program to a native executable through Rust. This document
describes what the FlowLog support consists of, which analyses it can
run, what FlowLog does not support, and how to write logic that runs on
both engines. The
support is experimental.

## Requirements

- A `flowlog-compiler` release. Doop is tested with **version 0.9.1**; the
  logic tracks the dialect of specific releases, so other versions may
  need changes. Download the release archive for your platform from the
  FlowLog repository and unpack it; the directory holding the
  `flowlog-compiler` binary is what Doop needs.
- A Rust toolchain. `flowlog-compiler` generates a Rust program and builds
  it with `cargo`. Doop looks for `cargo` under `$CARGO_HOME/bin`, or
  `~/.cargo/bin` when `CARGO_HOME` is not set, and adds that directory to
  the path of the processes it runs. The run fails early with a message
  naming `CARGO_HOME` if `cargo` is not found there.

## Running an analysis

Add `--Xvia-flowlog DIR` to a normal Doop invocation, where `DIR` holds the
`flowlog-compiler` binary:

```bash
./doop -i program.jar -a context-insensitive --id ci-flowlog --Xvia-flowlog ~/apps/flowlog-compiler-0.9.1
```

Everything else is as with Soufflé: the fact generation, the analysis
options, the output directory layout and the relations written to
`out/<id>/database`. The differences in the command line:

- `--Xflowlog-workers N` sets the number of workers the analysis runs with.
  Its default is the same as the default of `--souffle-jobs`.
- The Soufflé-specific options have no effect: `--souffle-jobs`,
  `--souffle-profile`, interpreted mode (`--souffle-mode interpreted`),
  `--use-analysis-binary`, provenance and live profiling.

### What a run does

1. The logic is assembled and preprocessed as usual, with the macro
   `FLOWLOG_ENGINE` defined (see
   [Writing logic for both engines](#writing-logic-for-both-engines)).
2. The assembled file is rewritten for the FlowLog dialect by
   `FlowLogTransformer` (`src/main/groovy/org/clyze/doop/utils/`): Soufflé
   `.plan` directives are dropped, `inline` qualifiers are dropped, nullary
   statistics metrics are rewritten, the wildcards of single-atom
   `count`/`sum` bodies are named, and Soufflé records are rewritten as
   FlowLog tuples.
3. `flowlog-compiler` compiles the result to a native executable with
   `--str-intern`. The compilation runs concurrently with fact generation,
   as the Soufflé compilation does. Its output is in
   `out/<id>/flowlog-compile.log`, the generated Rust project under
   `out/<id>/flowlog_build`.
4. The executable runs on the facts with `-w <workers>`; its output is in
   `out/<id>/flowlog-run.log`.

The executables are cached under `$DOOP_CACHE/flowlog-analyses/bin`, named
by the analysis and a checksum of the assembled logic, so a later run of
the same logic skips the compilation (the metrics file then reports a
compilation time of 0). The cargo target directory,
`$DOOP_CACHE/flowlog-analyses/cargo`, is shared by all compilations, which
keeps the Rust dependencies built. The first compilation of an analysis
takes several minutes.

## FlowLog-compatible analyses

The analyses that cannot run on FlowLog are the ones whose logic uses a
feature FlowLog does not currently have (see
[What FlowLog does not support](#what-flowlog-does-not-support)):

- `sound-may-point-to` and `xtractor`, which use recursive record types.
- The Python analyses, which have their own facts and logic.
- Of the addons, `symbolic-reasoning` (recursive records) and
  `souffle-incremental-output` (Soufflé functors).

All other analyses are expected to be supported, but they have not been
individually verified: a run on both engines with the databases compared
relation by relation has been done for various analyses, but not all.

## Current FlowLog vs Soufflé limitations

- **Recursive record types** (`.type AccessPath = [rest: AccessPath,
  last: symbol]`) and `nil`. Used by `sound-may-point-to`, `xtractor` and
  the `symbolic-reasoning` addon, which therefore cannot run on FlowLog.
  The contexts of the pointer analyses are flat records and are handled by
  the transformer.
- **Union types** (`.type Context = MethodInvocation | UniqueContext`).
  `context-insensitive-plus` and `context-insensitive-plusplus` declare
  one; both carry a `FLOWLOG_ENGINE` guard that aliases the union to
  `symbol`, but they have not been run on FlowLog.
- **Soufflé functors** (`.functor`), used only by the
  `souffle-incremental-output` addon.
- **A record literal as the argument of a body atom**, such as
  `isContext([?v, ?any])`; two sites in `2-object-sensitive+heap` and
  `2-type-sensitive+heap` under `HEAPDLS`.
- **A computed value as the argument of an atom**, such as
  `R(substr(?s, 0, 1))`; FlowLog accepts only constants and variables
  there.
- The Python analyses, which have their own facts and logic, run on
  Soufflé only.

## Writing logic for both engines

The two dialects are close, and most of Doop's logic needs no change.
Where a change is needed:

- Guard FlowLog-specific text with `#ifdef FLOWLOG_ENGINE` and keep the
  Soufflé text in the `#else` branch. `FLOWLOG_ENGINE` is the preprocessor
  macro set for a FlowLog run (not `FLOWLOG_COMPILER`, which holds a path).
  The guarded files at the time of writing are
  `addons/statistics/macros.dl`, `addons/statistics/statistics-simple.dl`,
  `addons/open-programs/jackee-components/di-resolver.dl`,
  `analyses/context-insensitive-plus/analysis.dl` and
  `analyses/context-insensitive-plusplus/analysis.dl`.
- Prefer a transformer pass over a guard when a difference is mechanical
  and applies everywhere; the five existing passes are listed above.
- Aggregates have Soufflé's body form (`c = count : { R(?x) }`) on both
  engines, with one semantic difference: in a FlowLog aggregate body, `_`
  projects the column away, so `count : { R(_, _) }` counts the distinct
  bindings of the named variables, 1 for a non-empty relation. Naming the
  wildcards recovers Soufflé's row count; the transformer does this for
  single-atom `count`/`sum` bodies. FlowLog's scoping is also stricter: a
  name is one variable across a rule, so two aggregates in one rule may not
  reuse a local variable name.
- `ord()` is a global string key on both engines (equal strings have equal
  keys), so it is safe in equality tests; its value is not comparable
  across engines or across runs.

## Comparing the two engines

`bin/bench-engines.sh` runs the same analysis on both engines over a DaCapo
corpus, for a set of job counts and repetitions, and records the times Doop
reports and the peak memory of each run; `--help` lists its options and
the environment variables it reads (`FLOWLOG_HOME` for the compiler
directory, `CARGO_HOME`, `DOOP_BENCH_ARTIFACT` for the corpus). Pass
`--database keep` to keep the databases, which is needed to diff relations
between the engines afterwards.
