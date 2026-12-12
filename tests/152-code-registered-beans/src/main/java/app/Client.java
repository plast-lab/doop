package app;
import org.springframework.beans.factory.annotation.Autowired;
@org.springframework.stereotype.Component
public class Client {
    @Autowired Clock clock;
    @Autowired Reporter reporter;
    @Autowired Unused unused;
    @Autowired org.example.lib.Packages.Holder packages;
}
