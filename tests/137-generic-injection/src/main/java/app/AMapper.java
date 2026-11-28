package app;
import org.springframework.stereotype.Service;
@Service
public class AMapper implements Mapper<A, RA> { public RA convert(A a) { return new RA(); } }
