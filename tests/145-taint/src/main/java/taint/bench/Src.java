package taint.bench;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

/** Taint sources. Every method here is registered in taint-spec.tsv. */
public class Src {
    public static String str() { return "42"; }   // numeric so that parse_int_miss runs
    public static int num() { return 42; }
    public static Object obj() { return "o"; }
    public static Secret secret() { return new Secret("secret"); }
    public static String[] strs() { return new String[] { "a", "b" }; }
    public String istr() { return "i"; }
    /** Flagged TaintSourceAppOnly in the spec: a source only at application call sites. */
    public static String libStr() { return "l"; }
    /** Registered as TaintSourceActualParam index 0: the call fills the buffer. */
    public static void fill(byte[] buf) { buf[0] = 1; }

    /** Registered as TaintSourceBase on the constructor: the constructed object is tainted. */
    public static class Conn { public String host = "h"; public Conn() { } }
    /** Registered as TaintSourceBase on load(): the receiver is tainted after the call. */
    public static class Loader { public String data = "d"; public void load() { data = "loaded"; } }
    /** Registered as TaintSourceThis on self(): `this` is tainted inside self(). */
    public static class Req { public String id = "id"; public Req self() { return this; } }
    /** secret and name are registered as TaintSourceField; other is not. */
    public static class Config { public static String secret = "s"; public String name = "n"; public String other = "o"; }
    /** Registered as TaintSourceType: every Token (and subtype) is tainted. */
    public static class Token { public String v = "t"; }
    public static class SubToken extends Token { }

    /** Returns a stream positioned on a serialized {@link Box}. */
    public static ObjectInputStream ois() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ObjectOutputStream out = new ObjectOutputStream(bytes);
        out.writeObject(new Box("payload"));
        out.close();
        return new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()));
    }
}
