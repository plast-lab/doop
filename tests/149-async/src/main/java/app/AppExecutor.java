package app;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;
@Component
public class AppExecutor implements TaskExecutor {
    public void execute(Runnable task) { task.run(); }
}
