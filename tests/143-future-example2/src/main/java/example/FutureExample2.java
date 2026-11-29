package example;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

// A method reference (bound to a receiver) submitted to an executor as a
// Callable: Computation.computation() is called from the executor's FutureTask.
public class FutureExample2 {
    public static void main(String[] args) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Computation c = new Computation(21);
        Future<Integer> future = executor.submit(c::computation);
        System.out.println(future.get());
        executor.shutdown();
    }
}
