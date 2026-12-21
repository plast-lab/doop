package taint.bench;

/** Dispatch fixtures. See taint-spec.tsv for which read() methods are sources. */
public class Readers {

    /** Source registered on the concrete NetReader.read() only. */
    public interface Reader { String read(); }
    public static class NetReader implements Reader { public String read() { return "net"; } }
    public static class SafeReader implements Reader { public String read() { return "safe"; } }

    /** Source registered on the interface method Reader2.read(); override expansion reaches NetReader2.read(). */
    public interface Reader2 { String read(); }
    public static class NetReader2 implements Reader2 { public String read() { return "net2"; } }

    /** Source registered by a REGEX entry matching Reader3.read(). */
    public interface Reader3 { String read(); }
    public static class NetReader3 implements Reader3 { public String read() { return "net3"; } }

    /** Source registered on Base.read(); Sub.read() calls it through super. */
    public static class Base { public String read() { return "base"; } }
    public static class Sub extends Base { @Override public String read() { return super.read(); } }

    /** Sink registered on ConsoleOut.write(String) only (and, separately, on AbstractOut.write for the abstract-decl test). */
    public static abstract class Out { public abstract void write(String s); }
    public static class ConsoleOut extends Out { public void write(String s) { } }

    public static abstract class AbstractOut { public abstract void write(String s); }
    public static class FileOut extends AbstractOut { public void write(String s) { } }

    public interface Callback { void call(String s); }
}
