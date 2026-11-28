// Worker.run() is never called by main(): it is reachable only when it is given
// as an entry point (--entry-points entry-points.txt). Its argument then comes
// from the environment (a mock String), and it calls helper().
public class Main {
    public static void main(String[] args) {
        System.out.println("main");
    }
}

class Worker {
    void run(String job) {
        helper(job);
    }

    void helper(String job) {
        System.out.println("working on " + job);
    }
}
