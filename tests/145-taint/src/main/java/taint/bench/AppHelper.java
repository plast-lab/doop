package taint.bench;

/** Application-scope helper (inside --regex taint.bench.**): string handling whose only shared object is the merged StringBuilder.
 *  Contrast taint.lib.Lib, which is library scope. */
public class AppHelper {
    public static String wrap(String s) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        sb.append(s);
        sb.append("]");
        return sb.toString();
    }
}
