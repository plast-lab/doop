package app;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
@Aspect @Component
public class Asp {
    Object last;
    @AfterReturning(pointcut = "@annotation(app.Mark)", returning = "r") public void ar(Object r) { last = r; }
}
