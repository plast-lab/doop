# JackEE

`../rules-jackee.dl` (`--open-programs jackee`) includes the modules below.

## Layout

- `core/`: the shared vocabulary every module writes to.
  - `registry.dl`: the container's directory of beans (`RegistryEntry`, `RegistryEntryName`, `BeanSource`).
  - `ioc.dl`: inversion of control in two phases. Phase 1, discovery: `InjectionPoint`, `LifecycleCallback`,
    `DelegatedClass`. Phase 2, resolution: `EnvironmentCreatedType`, `EntryPoint`, `InjectedWith`,
    `HolderInjectedWith`, `Intercepts*`, `GeneratedMethodResult` (a generated method's result: the minted
    class, wrapped as value/Optional/List/Page), `DelegatedCall` (an interface method forwarded to a bean), `DelegatedCallToObject` (forwarded to the
    container's own object of a class, not a bean: Spring Data JPA's SimpleJpaRepository).
  - `lookup.dl` (Antonis' lookup pattern): `LookupMethod`, `LookupKey`, `LookupQuery`, plus `LookupName` (a name fixed by the
    declaration, Spring `@Lookup("x")`); `registry.dl` adds `RegistryEntryAnnotation` (the annotations a lookup matches an entry
    by: CDI qualifiers, Spring class/`@Bean` annotations). The engine (section 4b) runs every lookup as start (the registry's
    entries, or what a query object holds) -> keys (names, types, annotations, earlier query objects, varargs elements; any
    other value narrows nothing) -> result by return type (query object, JDK container, objects). Spring's context hierarchy
    is the view of the "spring" registry. Rows: Spring `getBean`/`getBeanProvider`/`getBeansOfType`/`getBeansWithAnnotation`,
    `ObjectFactory`, `@Lookup`; CDI `CDI.current()`, `createInstance`, SE `initialize`, `getReference`, `Instance.select`;
    JSR-330 `Provider`; JPA `find`/`getReference`/queries over the entity registry; Quarkus ArC (module not included).
    `LookupEnter`/`LookupEnterCascade` put program objects into a registry's view (JPA `persist` and cascade PERSIST: the
    persistence context, one view per unit); JPA `merge` is a lookup keyed by its argument's class.
  - `databinding.dl`: `BoundDeclaredType`, `BoundRootType`, `SerializedResult` (see Data binding).
  - `vocabulary.dl`: `Api`, `Implements`, `ContainerPresent`, `EnvironmentWarning`.
  - `annotations.dl`, `constructors.dl`, `members.dl`, `generics.dl`, `names.dl`: helpers over the facts.
- One folder per API: `jakarta-*` for the Jakarta standards (also javax), `spring-*` for Spring.
  Column 1 of every shared relation is the module that produced the tuple. Modules never read each
  other; they communicate through `core/` and `EnvironmentAnnotation` tables. A standard reaches only
  the present containers that implement it (`ActiveImplements`).
- `engine/`: turns the vocabulary into points-to (objects, receivers, injected values, interception).

## Modules

| folder | status |
|---|---|
| `jakarta-inject`, `jakarta-annotation`, `jakarta-interceptors`, `jakarta-cdi` | included |
| `jakarta-servlet`, `jakarta-rest`, `jakarta-persistence`, `jakarta-validation`, `jakarta-websocket` | included |
| `jakarta-ejb` (session beans as CDI beans, `@EJB`, message-driven beans, timers, remote views), `jakarta-pages` (JSP pages, tag handlers) | included; no runtime-captured apps yet |
| `jakarta-faces` (EL over named CDI beans from Facelets pages: public methods as entry points, results walked like serialized bodies; converters, validators, phase listeners) | included |
| `jakarta-batch` (batch artifacts: chunk reader/processor/writer, batchlets, listeners, deciders, partition artifacts; readItem -> processItem, checkpointInfo -> open) | included |
| `struts` (Struts 2 actions), `jdk` (Java serialization callbacks) | included; no runtime-captured apps yet |
| `spring`, `spring-xml`, `spring-data`, `spring-boot`, `spring-aop`, `spring-web`, `spring-security`, `spring-messaging` | included |
| `jackson`, `jakarta-xml-binding` | included (data binding) |
| `mybatis` (`@MapperScan`/Boot `@Mapper` mappers, statement results, mapper-XML parameter paths) | included |
| `quarkus` | not included yet (gated on Quarkus classes; no test apps yet) |
| `junit` | not included (test classes as entry points: opt-in) |

Data binding (`core/databinding.dl`): APIs declare the types their binders read or write (Spring web bodies and forms,
JAX-RS entities, Boot `@ConfigurationProperties`); the core follows nested and generic property types and runs the
accessors. `jackson` adds Jackson's annotations (`@JsonCreator`, `@JsonProperty`, ...) for message bodies;
`jakarta-xml-binding` binds the classes the program creates a `JAXBContext` for.
Written results (`SerializedResult`: response bodies, returned entities) are also followed by value: the engine
runs the getters of the objects that actually reach the result, and of what those getters return, walking library
containers through their contents. A declared `Object` binds no class by type.

Spring Boot auto-configuration (`spring-boot`): the `AutoConfiguration.imports` / `spring.factories` lists, minus
exclusions, processed like any `@Import`, member configuration classes included. Conditions on classes and `@Bean`
methods (`Spring_ConditionFails`) are decided from the classes present and the packaged configuration
(`application.properties` / `application.yml`): `@ConditionalOnClass`/`OnMissingClass`, `OnProperty`/`OnBooleanProperty`,
`OnWebApplication`/`OnNotWebApplication`, `OnThreading`, and, inside auto-configuration, `OnMissingBean` against the
application's own unconditional beans. Other conditions hold (they can only add beans).

Proxies (`core/proxies.dl`): a module says the container hands out a proxy of a bean (`ProxiedBean`, kind `jdk` or
`cglib`). For a JDK proxy the engine makes a proxy object per bean object, of a proxy class implementing the bean
class's interfaces only: injection and lookups get the proxy, a call on it runs the bean's method on the bean's
object, and only calls through it are intercepted (a bean's call on itself is not). Spring AOP proxies advised beans
(JDK unless class proxying is forced or the class has no reasonable interface). CGLIB proxies are not modelled yet:
the bean's own object stands in for them.

Taint specifications (`--information-flow`): each framework's sources, sinks and transfers are in a companion
`<framework>-taint.dl` next to its model, included by `rules-jackee.dl` under `INFORMATION_FLOW` (Antonis'
layout); `jdbc/` adds JDBC driver discovery and its taint.

Spring transactions (`spring-tx`): `@Transactional` beans are proxied and Spring's own `TransactionInterceptor` runs
around their methods. Spring `@Async` (`spring-async`): `@EnableAsync`'s post-processor proxies beans with
asynchronous methods (its own `proxyTargetClass`, or the auto-proxy creator's proxy when there is one), and Spring's
`AsyncExecutionInterceptor` runs around them on the object Spring's code makes (`CallbackReceiverFromField`: the
advisor's `advice` field), reaching the application's executor. Spring caching (`spring-cache`): `@Cacheable`/`@CachePut`/`@CacheEvict`/
`@Caching` beans are proxied and Spring's `CacheInterceptor` runs around them; JSR-107 annotations get
`JCacheInterceptor` only when `CachingConfigurationSelector` would import the JCache configuration. Spring Security (`spring-security`): an object the application's own code passes to a Spring Security method as one of its callback types (`authenticationEntryPoint(new Ep())`) gets that type's callbacks, on that object (`CallbackReceiverFromProgramCall`); what Spring Security's own code passes there, the analysis follows through that code. Beans registered in code (`spring`, `Spring_CodeRegisteredBean`): in the code an import registrar or a registry post-processor runs (and its static, private and constructor calls), a method that calls `registerBeanDefinition`/`registerBean` registers the class literal it passes to a bean definition's constructor, `setBeanClass`, `BeanDefinitionBuilder` or `registerBean`, and the one a definition class it allocates names in its own constructor (Boot's `AutoConfigurationPackages`); facts only, so definitions built far from the registering method are missed. Superseded from the previous JackEE (in git history): AspectJ (Spring AOP), SPI callbacks
(the framework callback models), field precision (the mocking core fills only environment-supplied fields). The previous JackEE's name/shape heuristics
(`heuristics/`) were dropped: no guessing, only framework mechanisms.
