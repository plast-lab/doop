package app;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;
@Aspect @Component
public class Asp {
    Object seen;
    @Before("@annotation(app.Mark) && args(t)") public void before(Tag t) { seen = t; }
}
