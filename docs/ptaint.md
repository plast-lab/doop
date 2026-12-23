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

`TaintBreadcrumb(source, fromCtx, from, toCtx, to)` records the route of
every finding: the hops of `source`'s taint that lie on a path to one of
its sinks. A hop is one step between two context-qualified variables,
and a finding's path is read from its sink variable backwards within its
source's rows. The relation is derived from `TaintHop`, one row per hop
of one source: either the same tainted value sits at both ends (a mirror
hop, which repeats a flow of the points-to analysis: assignment, cast,
argument to formal, return to result, receiver to `this`, store to the
load of the same object, static field) or the target holds a stand-in
minted from the value at the origin (a mint hop: a transfer summary, a
re-mint, the cast bridge, a deep-taint load, serialization). Two detail
relations explain a hop: `TaintHopObject` names the heap object a field,
array or serialization hop went through, and `TaintHopRemint` names the
value a mint hop consumed and the stand-in it produced. None of these
relations is written out by default, and Souffle computes a relation
only when something uses it, so a run that does not ask for the routes
does not pay for them. An `--extra-logic` file with
`.output TaintBreadcrumb` (or `.output TaintHop`, `TaintHopObject`,
`TaintHopRemint`) writes them; the Test 145 suite derives its route check
from `TaintBreadcrumb` without writing it.

## TODO