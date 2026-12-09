# JackEE

`../rules-jackee.dl` (`--open-programs jackee`) includes the modules below.

## Layout

- `core/`: the shared vocabulary every module writes to.
  - `registry.dl`: the container's directory of beans (`RegistryEntry`, `RegistryEntryName`, `BeanSource`).
  - `ioc.dl`: inversion of control in two phases. Phase 1, discovery: `InjectionPoint`, `LifecycleCallback`,
    `DelegatedClass`. Phase 2, resolution: `EnvironmentCreatedType`, `EntryPoint`, `InjectedWith`,
    `HolderInjectedWith`, `Intercepts*`.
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
| `struts` (Struts 2 actions), `jdk` (Java serialization callbacks) | included; no runtime-captured apps yet |
| `spring`, `spring-xml`, `spring-data`, `spring-boot`, `spring-aop`, `spring-web`, `spring-security`, `spring-messaging` | included |
| `quarkus` | not included yet (gated on Quarkus classes; no test apps yet) |
| `junit` | not included (test classes as entry points: opt-in) |

Data binding (`core/databinding.dl`): APIs declare the types their binders read or write (Spring web bodies and forms,
JAX-RS entities, Boot `@ConfigurationProperties`); the core follows nested and generic property types and runs the
accessors. `jackson` adds Jackson's annotations (`@JsonCreator`, `@JsonProperty`, ...) for message bodies;
`jakarta-xml-binding` binds the classes the program creates a `JAXBContext` for.

Not yet ported from the previous JackEE (in git history): AspectJ, Spring transactions, MyBatis (on the
data-binding module), service-provider callbacks, field precision. The previous JackEE's name/shape heuristics
(`heuristics/`) were dropped: no guessing, only framework mechanisms.
