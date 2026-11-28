package app;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.mybatis.spring.annotation.MapperScans;
// Scans the package of app.extra.Marker, keeping only the interfaces annotated @Mapper.
@MapperScans({@MapperScan(basePackageClasses = app.extra.Marker.class, annotationClass = Mapper.class)})
public class App2 {}
