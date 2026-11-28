import java.util.Comparator;
import java.util.PriorityQueue;

// A raw Comparator given to PriorityQueue(Comparator) (a Java 8 constructor):
// Compare.compare(Object, Object) is called by the queue's sift operations.
@SuppressWarnings({"rawtypes", "unchecked"})
class Compare implements Comparator {
    public int compare(Object a, Object b) {
        return ((Integer) a) - ((Integer) b);
    }
}

public class PQueueCompare {
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void main(String[] args) {
        PriorityQueue q = new PriorityQueue(new Compare());
        q.add(3);
        q.add(1);
        q.add(2);
        while (!q.isEmpty())
            System.out.println(q.poll());
    }
}
