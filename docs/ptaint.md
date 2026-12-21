# Taint Analysis using P/Taint

P/Taint is activated using the `--information-flow` flag, is fully
integrated into Doop, and is available for both Souffle and Logicblox
backends. P/Taint can track taint flow out of the box through Android
and Servlet applications. Custom platform architectures can be easily
integrated into P/Taint by creating new lists of taint sources/sinks
and taint transform methods.

In the case of Android, additional sensitive layout controls can be
defined using the `--information-flow-extra-controls` flag.

## Re-minting and the platform

P/Taint represents a tainted value by a stand-in object that records the
value's source and one type. When a tainted value is converted -- the
result of a String method on a tainted receiver, an element loaded from a
tainted array, a cast, a string concatenation -- the rules *re-mint* a
fresh stand-in in the result's type, with the same source. By default
this happens only at sites outside the platform (the JDK or android.jar,
the artifacts in `Platform-Artifact.facts`): in the application and in
the libraries shipped with it. Inside the platform, taint travels as an
ordinary points-to value (through parameters, returns, fields and
collections) and the JDK's own builders (`String.valueOf`,
`String.format`, `Integer.parseInt`, boxing, ...) are summarized at the
call site by the transfer lists in
`souffle-logic/addons/information-flow/common-transfer-methods.dl`.

The reason is precision. A variable inside a JDK method is shared by every
caller of that method, so a stand-in re-minted there (in the return
variable of `String.replace`, inside `Pattern` or `Formatter`) comes back
out to all callers, and the taint of one is reported at the sinks of every
other. The gate is the relation `TaintRemintMethod`; an `--extra-logic`
file can widen it (`TaintRemintMethod(?m) :- isMethod(?m).`) to re-mint
inside the platform as well, for comparison.

## Taint hops

Two output relations record the route of every tainted value.
`TaintObjTransfer(fromCtx, from, toCtx, to)` is one hop: the value moved
from variable `from` to variable `to` in one step (assignment, cast,
argument to formal, return to result, receiver to `this`, field or array
store to the load that reads it, static field, transfer summary, re-mint,
deep-taint load). `TaintObjTransferOfSource(source, fromCtx, from, toCtx,
to)` is the same hop restricted to the sources whose values sit at both
ends, so a finding's path can be followed from its sink back to its own
source without mixing in other sources that pass through the same
variables. It is derived but not written out by default (under a
context-insensitive analysis a shared variable holds many sources, so it
is tens of times larger than `TaintObjTransfer`); an `--extra-logic`
file with `.output TaintObjTransferOfSource` enables it.

## TODO