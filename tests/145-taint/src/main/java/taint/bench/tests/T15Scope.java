package taint.bench.tests;

import taint.bench.*;
import taint.lib.Lib;

/**
 * Application vs library scope. taint.lib.Lib is outside the application regex, so a call inside it is a
 * "library call site" and an allocation inside it a "library allocation", exactly like JDK code.
 */
public class T15Scope {

    /** An unflagged source fires at a library call site too. */
    public static void lib_source_site_leak() {
        Sink.sink(Lib.callSource());
    }

    /** Src.libStr is flagged TaintSourceAppOnly: the call site inside Lib does not fire. */
    public static void lib_source_site_apponly_safe() {
        Sink.sink(Lib.callFlaggedSource());
    }

    /** The same flagged source at an application call site fires. */
    public static void app_source_apponly_leak() {
        Sink.sink(Src.libStr());
    }

    /** An unflagged sink fires at a library call site; the finding's site is inside Lib.sink. */
    public static void lib_sink_site_leak() {
        Lib.sink(Src.str());
    }

    /** Sink.libSink is flagged TaintSinkAppOnly: the call site inside Lib does not fire. */
    public static void lib_sink_site_apponly_safe() {
        Lib.flaggedSink(Src.str());
    }

    public static void app_sink_apponly_leak() {
        Sink.libSink(Src.str());
    }

    /** Arithmetic in library code is never marked, even under --enable-model-primitives. */
    public static void lib_arith_miss() {
        Sink.sinkInt(Lib.add(Src.num(), 1));
    }

    /** A field holding a taint value, loaded in library code: the ordinary load rule moves the value. */
    public static void lib_field_load_leak() {
        Box b = new Box();
        b.v = Src.str();
        Sink.sink(Lib.load(b));
    }

    /** A library allocation holding the taint in a field, loaded in application code. */
    public static void lib_alloc_holder_leak() {
        Sink.sink(Lib.wrap(Src.str()).v);
    }

    /** Deep taint, application load: the field of a tainted object (a marked Secret) is tainted. */
    public static void app_deep_load_leak() {
        Sink.sink(Src.secret().v);
    }

    /** Deep taint, library load: the mock half is application-only, and "secret" is a string constant that cannot be marked. */
    public static void lib_deep_load_miss() {
        Sink.sink(Lib.secretValue(Src.secret()));
    }

    /** String concatenation inside library code (StringBuilder or invokedynamic). */
    public static void lib_concat_leak() {
        Sink.sink(Lib.concat(Src.str(), "x"));
    }

    /** new String(char[]) inside library code: the constructor transfer is TaintTransferAppOnly. */
    public static void lib_ctor_transfer_miss() {
        Sink.sink(Lib.roundtrip(Src.str()));
    }

    /** String methods on a tainted receiver inside library code: the generic String-factory re-mint rule fires
     *  there: Lib is not a PLATFORM artifact (TaintRemintMethod). An application-only gate would lose this;
     *  the platform gate keeps it. */
    public static void lib_string_ops_leak() {
        Sink.sink(Lib.upper(Src.str()));
    }

    public static void run() {
        lib_source_site_leak(); lib_source_site_apponly_safe(); app_source_apponly_leak();
        lib_sink_site_leak(); lib_sink_site_apponly_safe(); app_sink_apponly_leak();
        lib_arith_miss(); lib_field_load_leak(); lib_alloc_holder_leak();
        app_deep_load_leak(); lib_deep_load_miss(); lib_concat_leak(); lib_ctor_transfer_miss(); lib_string_ops_leak();
    }
}
