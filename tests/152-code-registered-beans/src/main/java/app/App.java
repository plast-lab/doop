package app;
@org.springframework.context.annotation.Configuration
@org.springframework.context.annotation.Import({AppRegistrar.class, org.example.lib.Packages.Registrar.class})
public class App { }
