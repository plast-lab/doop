import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

// A method taking a java.time type: printTime(LocalTime) is reachable once the
// java.time classes resolve on the platform.
public class TimeProblem {
    static void printTime(LocalTime t) {
        System.out.println(t.format(DateTimeFormatter.ISO_LOCAL_TIME));
    }

    public static void main(String[] args) {
        printTime(LocalTime.now());
    }
}
