package app;
import org.springframework.stereotype.Service;
@Service
public class CMapper extends AbstractMapper<C, RC> { public RC convert(C c) { return new RC(); } }
