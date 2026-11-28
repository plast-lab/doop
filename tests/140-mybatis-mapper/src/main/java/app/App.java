package app;
import org.mybatis.spring.annotation.MapperScan;
// Scans app.dao and its subpackages for mapper interfaces.
@MapperScan("app.dao")
public class App {}
