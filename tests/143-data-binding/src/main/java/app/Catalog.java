package app;
import java.util.List;
// Bound by the JAXBContext created for it in OrderController.catalog(): JAXB reads and writes
// its properties and those of its Entry elements.
public class Catalog {
    private List<Entry> entries;
    public List<Entry> getEntries() { return entries; }
    public void setEntries(List<Entry> e) { entries = e; }
}
