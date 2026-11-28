package app;
import org.springframework.stereotype.Service;
@Service("special")
public class SecondRepo implements Repo { public String find() { return "second"; } }
