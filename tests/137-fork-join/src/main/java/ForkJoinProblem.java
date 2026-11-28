import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveAction;

// A task run by a ForkJoinPool: Something.compute() is called by the pool's
// worker machinery (ForkJoinTask.exec()), not by the program.
public class ForkJoinProblem {
    static class Something extends RecursiveAction {
        private final int n;
        Something(int n) { this.n = n; }

        @Override
        protected void compute() {
            if (n > 1)
                invokeAll(new Something(n / 2), new Something(n / 2));
            else
                System.out.println("leaf");
        }
    }

    public static void main(String[] args) {
        new ForkJoinPool().invoke(new Something(4));
    }
}
