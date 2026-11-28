package app;
import org.springframework.stereotype.Service;
@Service
public class BMapper implements Mapper<B, RB> { public RB convert(B b) { return new RB(); } }
