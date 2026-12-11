package app;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
@Component
public class MailService implements Mailer {
    @Async public void send(String text) { }
}
