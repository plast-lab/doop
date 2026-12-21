package taint.bench.tests;

import taint.bench.*;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.StringJoiner;

/**
 * JDK builders: a value built INSIDE the platform from a tainted argument (boxing, parsing, Integer.toString,
 * Arrays.toString, MessageFormat, StringJoiner). The platform builds a new object, so the taint reaches the
 * result only through a call-site summary (common-transfer-methods.dl). The _leak tests detect through
 * those summaries; join_iterable_miss stays a miss (its tainted element is inside an Iterable, not an actual).
 */
public class T17Builders {

    public static void integer_to_string_leak() {
        Sink.sink(Integer.toString(Src.num()));
    }

    public static void string_value_of_int_leak() {
        Sink.sink(String.valueOf(Src.num()));
    }

    public static void hex_string_leak() {
        Sink.sink(Integer.toHexString(Src.num()));
    }

    public static void long_value_of_string_leak() {
        Sink.sinkObj(Long.valueOf(Src.str()));
    }

    /** Integer.valueOf(String) then intValue(). Detected through the parse and unboxing summaries at the
     *  call site (before the platform gate, through JDK-internal re-minting: the charAt summary fired inside
     *  parseInt and the primitive casts re-minted to int). */
    public static void boxed_parse_unbox_leak() {
        Sink.sinkInt(Integer.valueOf(Src.str()).intValue());
    }

    /** charAt is a String-factory summary (char stand-in); Character.toString(char) builds the String. */
    public static void character_to_string_leak() {
        Sink.sink(Character.toString(Src.str().charAt(0)));
    }

    /** The tainted element of the (application-allocated) array taints the result. Detected through the
     *  ActualParamElementsToReturn summary at the call site. */
    public static void arrays_to_string_leak() {
        Sink.sink(Arrays.toString(new String[] { Src.str() }));
    }

    /** MessageFormat.format: the argument is formatted through Format subclasses inside the JDK and never
     *  reaches a String-factory site as a receiver or append argument; the MessageFormat
     *  summaries carry it at the call site. */
    public static void message_format_leak() {
        Sink.sink(MessageFormat.format("{0}", Src.str()));
    }

    public static void string_joiner_leak() {
        Sink.sink(new StringJoiner(",").add(Src.str()).toString());
    }

    public static void string_joiner_chain_leak() {
        StringJoiner j = new StringJoiner(",");
        j.add("a");
        j.add(Src.str());
        Sink.sink(j.toString());
    }

    /** A tainted element INSIDE an Iterable is not an element of an actual: no summary reaches it. */
    public static void join_iterable_miss() {
        Sink.sink(String.join(",", Arrays.asList(Src.str())));
    }

    public static void run() {
        integer_to_string_leak(); string_value_of_int_leak(); hex_string_leak(); long_value_of_string_leak();
        boxed_parse_unbox_leak(); character_to_string_leak(); arrays_to_string_leak(); message_format_leak();
        string_joiner_leak(); string_joiner_chain_leak(); join_iterable_miss();
    }
}
