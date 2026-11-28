package app;
import org.springframework.stereotype.Service;
@Service
public class FirstRepo implements Repo { public String find() { return "first"; } }
