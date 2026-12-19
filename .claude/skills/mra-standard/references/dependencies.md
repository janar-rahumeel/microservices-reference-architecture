# Dependencies (Java and Spring Boot)

Examples are illustrative, not a list of what the code base uses.

## Order of preference

1. **What Spring already provides:** a feature of Spring Framework, Spring Boot or another Spring project (Spring Data, Security, Integration, AMQP, Kafka, Batch, Cloud, Modulith)
2. **A dependency whose version Spring Boot manages:** listed in the `spring-boot-dependencies` BOM (e.g. Jackson, Micrometer, Hibernate, Flyway, Testcontainers, AssertJ, Awaitility, Lombok)
3. **Anything else**, only after a team assessment (below) agrees to it

## Prefer Spring's tools

Before adding a library, check whether Spring covers the need. Typical cases:

| Need | Use | Instead of |
| --- | --- | --- |
| HTTP clients | `RestClient`, HTTP service interfaces (`@HttpExchange`, HTTP service groups) | Feign, OkHttp, Retrofit, raw Apache HttpClient |
| Retry and concurrency limits | Spring Framework resilience (`@Retryable`, `@ConcurrencyLimit`) or Spring Retry | Hand-written retry loops, extra resilience libraries |
| Security, OAuth2, JWT | Spring Security (resource server, OAuth2 client, `JwtDecoder`) | Standalone JWT or OAuth libraries |
| Persistence and queries | Spring Data (repositories, specifications, projections) | Hand-rolled DAOs, extra query libraries |
| Messaging | Spring AMQP, Spring Kafka, Spring Integration | Raw client libraries |
| Caching and locking | Spring Cache abstraction, Spring Integration locks (e.g. `RedisLockRegistry`) | Custom cache or lock code |
| Scheduling and async | `@Scheduled`, `TaskScheduler`, virtual-thread executors from Spring Boot | Quartz or custom thread pools, unless clustering needs them |
| Observability | Micrometer observation, metrics and tracing through Spring Boot Actuator | Vendor agents or custom metrics code |
| Validation | Bean Validation through `spring-boot-starter-validation` | Custom validation frameworks |
| Configuration | `@ConfigurationProperties` records | Manual property parsing |
| Testing | Spring Boot test slices, `MockRestServiceServer`, Testcontainers service connections | WireMock or custom HTTP stubs when Spring's tools suffice |
| Utilities | `org.springframework.util` (`StringUtils`, `Assert`, `CollectionUtils`) | Adding a utility library just for a few helpers |

## Versions

- Never write a `<version>` for a dependency the Spring Boot BOM manages; Spring Boot keeps it aligned with the rest of the stack
- To move a managed dependency to another version (e.g. a security patch before the next Spring Boot release), override its version property (e.g. `<jackson-bom.version>`) in the parent `pom.xml` and remove the override when Spring Boot catches up
- Versions of non-managed dependencies live once in the parent `pom.xml` `dependencyManagement`, never in module poms
- Upgrading Spring Boot is the main way managed dependencies get security fixes; keep it on the latest patch release

## Assessing a dependency outside Spring

Before proposing a dependency that is neither a Spring project nor managed by Spring Boot, check and report:

- **Need:** what Spring or a managed dependency already offers for it, and why that isn't enough
- **Maintenance:** recent releases, active maintainers, open issue and pull request activity, a supported release line for the current Java and Spring Boot versions
- **Security:** known CVEs in the proposed version and its transitive dependencies (e.g. GitHub Security Advisories, OSV, OWASP Dependency-Check), and how quickly past CVEs were fixed
- **Compatibility:** works with the current Spring Boot, Spring Framework and Java versions, including Jakarta namespaces and native/AOT if relevant
- **Footprint:** transitive dependencies it brings in, and whether they clash with managed versions
- **License:** compatible with the project (e.g. Apache 2.0, MIT; flag GPL and other copyleft licenses)
- **Exit cost:** how hard it would be to replace, and whether it can stay behind an adapter or port

Propose the dependency with this assessment for team review; add it only once the team agrees.

## Existing dependencies outside Spring

- Re-check them on every Spring Boot upgrade: a newer Spring release may now cover the need, or the Spring Boot BOM may now manage the dependency (then drop its explicit version)
- Remove a dependency that is no longer maintained or has unfixed CVEs, or propose a replacement
