package app;
import java.util.List;
import com.fasterxml.jackson.annotation.*;
public class Order {
    private final List<Line> lines;
    @JsonCreator public Order(@JsonProperty("lines") List<Line> lines) { this.lines = lines; }
    public List<Line> getLines() { return lines; }
    public int size() { return lines.size(); }
}
