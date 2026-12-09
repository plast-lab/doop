package app;
import com.fasterxml.jackson.annotation.JsonProperty;
public class Receipt {
    private final int lines;
    public Receipt(int lines) { this.lines = lines; }
    public int getLines() { return lines; }
    // Not a getter name: Jackson writes it as "total" because of @JsonProperty.
    @JsonProperty("total") public long computeTotal() { return lines * 10L; }
    public Customer getCustomer() { return new Customer(); }
}
