package app.other;
import org.springframework.boot.context.properties.ConfigurationProperties;
// Outside the scanned package and not enabled anywhere: no bean.
@ConfigurationProperties("other")
public class OtherProperties { }
