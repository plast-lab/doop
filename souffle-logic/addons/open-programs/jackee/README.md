# JackEE framework models

`../rules-jackee.dl` includes every file here. One folder per framework or
library; `core/` holds the container model they all feed.

## Conventions

- `core/` declares the relations and the mechanisms that use them: beans
  (`ConcreteBean_Id`, `FrameworkInstantiatedType`), entry points
  (`EntryPointClass`, `EntryPointMethod` producers), the annotation tables
  (`EntryPointClassAnnotation`, `MockObjectTypeAnnotation`,
  `FrameworkCallbackAnnotation`, `BeanStereotypeAnnotation`), injection points
  and their resolver, property binding (`SerializedType`), SPI callbacks, field
  precision.
- A framework folder only adds to those relations: its annotations, its bean
  sources, its callbacks, the types it (de)serializes. A rule that names a
  framework's classes or annotations lives in that framework's folder.
- javax and jakarta namespaces go together, in the framework's folder.
- `heuristics/` holds what recognizes code by names or shapes, not by a
  framework mechanism. Each is a candidate for removal once the mechanism it
  stands in for is modelled.

## Frameworks

| folder | models | not modelled yet |
|---|---|---|
| `spring/` | stereotype beans, `@Bean` methods, XML beans and property refs, `@Autowired`/`@Qualifier`/`@Primary` resolution, profiles, component scan, `${}` placeholders, `getBean` lookups, resolvable dependencies, lifecycle callbacks | AOP proxies (beyond `@Aspect` entry points), `@Conditional`, `@Value` |
| `spring-boot/` | application class, web application type, `@ConfigurationProperties` | auto-configuration classes' conditions |
| `spring-mvc/` | controllers, handler mappings, form binding, interceptors, `BindingResult` callbacks | argument resolvers, view rendering (Thymeleaf templates) |
| `spring-messaging/` | listener annotations (Kafka, RabbitMQ, JMS, Stream, STOMP) | message payload types |
| `spring-security/` | authentication providers, entry points, handlers | filter chain configuration |
| `spring-data/` | repository beans as proxies, query methods, fragments | derived-query result types beyond the entity |
| `mybatis/` | `@MapperScan`/auto-configured mappers, mapper XML statements (value-level parameter paths, foreach items), MyBatis-Plus entities | result maps (precise setters on results) |
| `jackson/` | `@RequestBody`/`@ResponseBody` types via Spring MVC's converter | Jackson annotations (`@JsonIgnore`, `@JsonProperty`, creators), response graphs beyond getters |
| `jaxb/` | JAXB-bound types | |
| `jpa/` | entities, mapped superclasses, embeddables | entity lifecycle callbacks, JPQL constructor expressions |
| `servlet/` | servlets, filters, listeners (types and annotations) | `web.xml` mappings |
| `jsp/` | compiled pages, tag handlers | |
| `jaxrs/` | `@Path` classes, HTTP-method resource methods | sub-resource locators, providers (`MessageBodyReader/Writer`, filters, `ExceptionMapper`), `@Context` injection, `Application` subclasses, resource lifecycle |
| `inject/` | `@Inject`, `@Named` | `Provider<T>`, qualifier annotations |
| `cdi/` | producer methods, observer methods | typesafe resolution with qualifiers, alternatives, interceptors and decorators, scopes |
| `ejb/` | session-bean ids, message-driven beans, `@EJB` | timers, business interfaces and views, interceptors |
| `common-annotations/` | `@Resource`, `@PostConstruct`/`@PreDestroy` | |
| `websocket/` | endpoint callbacks | |
| `aspectj/` | `@Aspect` classes and advice | pointcut matching |
| `struts/` | action classes and annotated actions | `struts.xml` |
| `jdk/` | serialization callbacks | |

All evaluation so far is on Spring Boot applications; the Jakarta EE folders
have no application benchmarks yet.
