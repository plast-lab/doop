package example_foreach;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

// A lambda Callable submitted to an executor: the executor wraps it in a
// FutureTask, whose run() calls it, which calls doComputation().
public class FutureExample {
    static Integer doComputation() {
        return 42;
    }

    static void useFuture() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<Integer> future = executor.submit(() -> doComputation());
        System.out.println(future.get());
        executor.shutdown();
    }

    public static void main(String[] args) throws Exception {
        useFuture();
    }
}
