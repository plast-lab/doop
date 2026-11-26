package app;
// Called only from the implementation beans' constructors.
public class Audit {
    static void record() { System.out.println("created"); }
    static void loose() { System.out.println("loose"); }
}
