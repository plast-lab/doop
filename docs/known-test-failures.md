# Known test failures

Tests that fail for a reason the test suite cannot fix by itself: a gap in the
analysis or in fact generation. Each entry says what fails, what was found and
what is still open. Remove an entry when its test passes again.

All of these fail the same way on master (c633415a6) and before #26
(771e1b91a), so none comes from the changes that updated this list. They were
measured on ursa with `SERVER_ANALYSIS_TESTS_DIR` set (without it the
server-analysis tests are skipped).

## Fact generation: locals named after another variable in the same slot

- **Tests:** `TestLightReflection` (016, light reflection glue),
  `TestClassicReflection` (016) `test1.1`, `test1.8`, `test1.9`.
- **Fails:** `<ReflectionTest: void main(java.lang.String[])>/cA#_31` does not
  exist. The `#_31` suffix is the source line: `Class<A> cA = A.class;` is line
  31 of `tests/016-reflection/src/main/java/ReflectionTest.java`.
- **Found:** the variable holding `<class A>` at line 31 is named
  `definedClass1#2#_31`, a local declared on line 74. Likewise
  `bFieldVal` (declared on line 52) appears as `bFieldVal#_33`. The analysis
  results are right; the names are wrong. Local names seem to be taken from the
  wrong entry of the LocalVariableTable when javac reuses a slot for locals of
  different scopes.
- **Open:** fix the naming in the Soot front end (or the Soot fork), then the
  tests pass unchanged. Updating the tests to the current names would freeze
  the bug.

## Method references: arguments do not reach the referenced method

- **Test:** `TestLambdasMethodReferences` 104 (context-insensitive and
  1-object-sensitive+heap).
- **Fails:** `<A: void meth1234(java.lang.Integer)>/x#_0` should point to
  `<Main: void main(java.lang.String[])>/new java.lang.Integer/0`.
- **Found:** `x#_0` exists and is reachable but points only to the null pseudo
  heap: the argument passed to the functional interface is not passed on to
  the method the reference names.
- **Open:** the method-reference rules in `main/method-handles.dl` /
  invokedynamic handling.

## Lambdas with the WALA front end

- **Test:** `TestLambdasMethodReferences` 107 (context-insensitive, `wala: true`).
- **Fails:** `<Main: void main(java.lang.String[])>/v14` should point to the
  `invokedynamic_metafactory::apply` lambda object.
- **Open:** not diagnosed. The Soot variant of the same test passes.

## Method handles

- **Test:** `TestInvokedynamic` 115 (with and without full reflection).
- **Fails:** `test2.2`: `<Main: void test2()>/ret#_47` should point to
  `<A: java.lang.Integer staticMeth()>/new java.lang.Integer/0` (a return
  value through a method handle); `test3.2`: `<A: void methI(java.lang.Integer)>/i#_0`
  should point to `<Main: void test3()>/new java.lang.Integer/0` (an argument
  through a method handle).
- **Open:** not diagnosed beyond the assertions. Check first that `ret#_47`
  and `i#_0` exist under these names (see the naming entry above).

## Reflection: parameter annotations

- **Test:** `TestClassicReflection` (016) `test2.7`.
- **Fails:** `<AnnotationsTest: void testMethodAndParameterAnnotations(java.lang.Class)>/pAnnotations#6#_53`
  should point to the method-parameter-annotations array of
  `AnnotationsTest.annotation(String)`.
- **Open:** not diagnosed; may be the naming issue above.

## Python front end produces no points-to

- **Test:** `PythonTest` (both modes).
- **Fails:** `mainAnalysis.VarPointsTo` has 0 rows, expected exactly 4.
- **Open:** not diagnosed. The Python facts or the Python logic produce
  nothing; the test fails the same way before #26.
