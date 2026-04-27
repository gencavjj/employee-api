# Spring Boot API Study Guide

A structured deep-dive into how this project actually works, from JVM startup to JSON response. Use this as a checklist while studying the codebase. Update it as you learn so it stays your reference, not mine.

The goal is to be able to narrate this app end-to-end in an interview without hand-waving. Five minutes, no slides, no memorization. Just understanding.

---

## How to use this guide

Each phase has three parts:

- **Concepts** — what to learn
- **Read in this project** — exact files where the concept appears
- **Prove you understand** — a small exercise to verify

Don't move to the next phase until you can explain the current one out loud to a rubber duck. Skipping ahead means you'll hit gaps later that are hard to backfill.

---

## Phase 1 — Boot lifecycle

What happens between `mvn spring-boot:run` and the first log line that says `Started Main in X seconds`.

### Concepts

- `@SpringBootApplication` is shorthand for three annotations: `@SpringBootConfiguration`, `@EnableAutoConfiguration`, `@ComponentScan`. Know what each one does individually.
- Auto-configuration: Spring Boot inspects the classpath and conditionally creates beans (datasource, web server, JPA, etc.) based on what dependencies it finds. The `@ConditionalOn*` annotations are the engine.
- Component scanning: starts at the package containing the `@SpringBootApplication` class and walks down. Finds `@Component`, `@Service`, `@Repository`, `@RestController`, JPA `@Entity`, Spring Data interfaces.
- Bean dependency graph: Spring builds an instantiation order based on what each bean depends on. Circular dependencies fail at startup.
- SQL init: Spring Boot runs `schema.sql` (or `schema-{platform}.sql`) and `data.sql` if found.
- Embedded Tomcat: starts last, binds the configured port, begins accepting requests.

### Read in this project

- `src/main/java/com/business/platform/Main.java` — the entry point and `@SpringBootApplication` location
- `src/main/resources/application.properties` — every property that influences boot behavior
- `src/main/resources/schema-h2.sql` — the SQL Spring runs after the datasource comes up
- The boot logs themselves — start the app, read every line top to bottom and ask "what is this saying?"

### Prove you understand

Run the app with the auto-config debug report:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--debug
```

Spring will print "Positive matches" (auto-configs that fired) and "Negative matches" (ones that didn't, with reasons). Read the report. Identify three positive matches and explain why they fired.

---

## Phase 2 — Bean wiring (dependency injection)

How `EmployeeController` ended up with a working `EmployeeService` injected even though it never asks for one explicitly.

### Concepts

- Constructor injection: Spring picks the bean's constructor, looks at each parameter type, finds a matching bean in the application context, passes it in.
- Lombok `@RequiredArgsConstructor` generates a constructor for all `final` fields. Spring sees that constructor and uses it.
- Why no `@Autowired` is needed: Spring 4.3+ auto-detects single-constructor classes and treats the constructor as injection-eligible.
- Bean resolution by type: when a field is typed as an interface, Spring finds the unique bean that implements that interface. If multiple implementations exist, you need `@Primary` or `@Qualifier` to disambiguate.
- The dependency inversion in this project: `EmployeeController` depends on `FindEmployeeById` (interface, in `api/behavior/`). `EmployeeService` (in `internal/`) implements that interface. Spring wires them together. The controller never imports `EmployeeService`. The compiler refuses, because `EmployeeService` is package-private.

### Read in this project

- `src/main/java/com/business/platform/employee/api/controller/EmployeeController.java` — see the `final` fields and `@RequiredArgsConstructor`
- `src/main/java/com/business/platform/employee/internal/EmployeeService.java` — see `implements FindAllEmployees, FindEmployeeById, ...`
- `src/main/java/com/business/platform/employee/api/behavior/*.java` — the interfaces that decouple the two

### Prove you understand

In IntelliJ, right-click `EmployeeController` → Refactor → Delombok. You'll see the constructor Lombok generated. Read it. Now you can explain what `@RequiredArgsConstructor` actually did.

Then ask: if I made `EmployeeService` `public` and tried to inject it directly into the controller, would it work? Why or why not? (Answer: yes Spring would happily wire it, but you'd lose the boundary that protects you from cross-module misuse. The compiler-enforced package-private boundary is what makes the pattern stick.)

---

## Phase 3 — Request lifecycle

Trace one HTTP request from `curl` to JSON response. Every layer it visits, in order.

### Concepts

- Tomcat HTTP/1.1 connector accepts the TCP connection, parses the request line and headers.
- Spring's filter chain runs (`CharacterEncodingFilter`, `FormContentFilter`, `RequestContextFilter`, etc.). Order matters; each filter can modify the request or short-circuit.
- `DispatcherServlet` is the entry into Spring MVC. Looks up the handler using `RequestMappingHandlerMapping` (URL → controller method).
- Argument resolution: `@PathVariable`, `@RequestBody`, `@RequestParam` each have a resolver that pulls the value from the request and converts it.
- Method invocation: the controller method runs.
- AOP proxies: `@Transactional` on the service method causes Spring to wrap the call in a CGLIB proxy that opens a transaction before the method, commits or rolls back after.
- Spring Data JPA: the repository interface has no implementation file. Spring generates a runtime proxy that translates `findById(1)` into `entityManager.find(Employee.class, 1)`, which Hibernate converts to SQL.
- Hibernate generates SQL, sends it to H2 via the `DataSource` connection pool (Hikari).
- Result is hydrated into an `Employee` entity in the persistence context.
- Service maps `Employee` → `EmployeeDetails` (this is the boundary moment).
- Transaction commits, Hibernate flushes, session closes.
- Controller wraps in `ResponseEntity.ok(...)`.
- `DispatcherServlet` invokes `HttpMessageConverter` (Jackson) to serialize the DTO to JSON.
- Response goes back through the filter chain (in reverse order) to the client.

### Read in this project

Trace this request manually:

```bash
curl http://localhost:8080/api/employees/1
```

Open these files in this order and explain what each one contributes:

1. `EmployeeController.findById()` — the entry method
2. `FindEmployeeById` interface — what the controller depends on
3. `EmployeeService.findEmployeeById()` — the implementation Spring routed to
4. `EmployeeRepository.findById()` — comes from `JpaRepository`, generated by Spring Data
5. `EmployeeService.toDetails()` — the entity-to-DTO mapping

Turn on full request logging:

```properties
logging.level.org.springframework.web=DEBUG
```

Re-run the request, watch the dispatcher's decisions in the log.

### Prove you understand

Set a breakpoint in `EmployeeController.findById()`. Send the curl. Step into (F7) the call into `findEmployeeById.findEmployeeById(employeeId)`. You'll land in the proxy first, then in `EmployeeService.findEmployeeById()`. Step into the repository call. Watch Hibernate generate the SQL. Step out and watch the entity get mapped to a DTO. Then the response wrap, then the JSON serialization.

If you can do this without getting lost, you understand the request lifecycle.

---

## Phase 4 — Component deep dives

Now go layer by layer with full focus. These are the topics interviewers will dig on.

### Entity (`internal/Employee.java`)

- `@Entity`, `@Table(name = "EMPLOYEE")` — what each annotation produces at the SQL level
- `@Id`, `@GeneratedValue(strategy = GenerationType.IDENTITY)` — primary key strategies (IDENTITY vs SEQUENCE vs TABLE vs AUTO)
- `@Column(name = ...)` — Java field name vs DB column name decoupling
- Why `class Employee` (no `public`) — Java package-private visibility, why it matters for boundary enforcement
- Why Lombok `@Getter`/`@Setter` with `AccessLevel.PACKAGE` — accessors that respect the boundary

When relationships return (when you re-add notes or build the next module):
- `@OneToMany`, `@ManyToOne`, `@ManyToMany`
- `mappedBy`, `cascade`, `orphanRemoval`
- `FetchType.LAZY` vs `EAGER` and the `LazyInitializationException` trap
- Bidirectional relationship helper methods (the `addNote` / `removeNote` pattern)

### Repository (`internal/EmployeeRepository.java`)

- `JpaRepository<T, ID>` hierarchy: `Repository` → `CrudRepository` → `PagingAndSortingRepository` → `JpaRepository`. Know which methods come from each.
- Derived query methods: `findByEmailAddress`, `findByLastNameAndFirstName`, `findByCreatedDateAfter`. Naming convention.
- `@Query` for JPQL or native SQL when derived names get unwieldy.
- Spring Data interface projections (Dennis-style `CertificationRow`).
- Why repositories are interfaces and not classes — Spring generates the impl at runtime.

### Service (`internal/EmployeeService.java`)

- `@Service` is just `@Component` with semantic meaning, no behavior difference.
- `@Transactional` mechanics: AOP proxy, propagation modes (REQUIRED, REQUIRES_NEW, SUPPORTS, etc.), what triggers rollback (RuntimeException by default, not checked exceptions).
- Why writes need `@Transactional` and reads can use `@Transactional(readOnly = true)`.
- The "implements multiple behavior interfaces" pattern — same singleton wired into many slots.
- Inline mapping vs separate Mapper class — when each makes sense.

### Controller (`api/controller/EmployeeController.java`)

- `@RestController` = `@Controller` + `@ResponseBody` (every method's return value is serialized to the response body).
- `@RequestMapping` at class level, HTTP-verb annotations at method level.
- `@PathVariable`, `@RequestBody`, `@RequestParam` argument resolution.
- `ResponseEntity<T>` vs returning a bean directly — when to use which.
- Status code conventions: 200, 201, 204, 400, 404, 409, 500. Match the right one.
- `@CrossOrigin` for browser CORS preflight requests.

### Lombok

- `@Getter` / `@Setter`: generates accessors per field
- `@RequiredArgsConstructor`: constructor for all `final` fields
- `@NoArgsConstructor` / `@AllArgsConstructor`: as named
- `@Data`: shorthand for `@Getter @Setter @RequiredArgsConstructor @ToString @EqualsAndHashCode` (use carefully on entities)
- `@Slf4j`: injects a `private static final Logger log` field
- `@Builder`: builder pattern for the class

In IntelliJ: Refactor → Delombok shows you the generated code. Use it any time you're not sure what an annotation produces.

### Jackson (JSON serialization)

- Jackson is the default JSON library Spring Boot uses (via `spring-boot-starter-web`)
- Field discovery: by default, every getter becomes a JSON field
- `@JsonIgnore` to suppress a field
- `@JsonProperty("custom_name")` to rename
- `@JsonFormat` for date/time format control
- Custom `@JsonSerializer` and `@JsonDeserializer` for special types

### Spring Data JPA gotchas

- Hibernate's lazy flush: writes don't hit the DB until commit or explicit `flush()`. This is the bug that DeleteEmployeeIT hit.
- `LazyInitializationException`: accessing a lazy relationship outside a transaction throws.
- `spring.jpa.open-in-view=true` (default) hides this in web requests but not elsewhere. Consider setting to `false` in production.
- N+1 queries: lazy loading inside a stream/loop. Solution: `JOIN FETCH`, `@EntityGraph`, or projections.

### Testing

- `@SpringBootTest`: full context, slow, real wiring
- `@WebMvcTest`: only Spring MVC + the named controller, mock the services
- `@DataJpaTest`: only JPA + an embedded H2, isolated DB tests
- `@MockBean`: replace a real bean with a Mockito mock in the context
- `MockMvc`: fake HTTP requests without starting a server
- `AssertJ` (`assertThat(...)` chained API) is what Spring Boot pulls in by default
- `@Transactional` on tests rolls back after each test (be aware of the lazy-flush gotcha when verifying with `JdbcTemplate`)

---

## Suggested exercises

Once you can explain everything above, prove it by extending the project:

1. **Add a custom query.** Add `findByLastName(String lastName)` to `EmployeeRepository` and an endpoint to call it. No `@Query` annotation needed.
2. **Add request validation.** Annotate `CreateEmployeeRequest` fields with `@NotBlank` and `@Email`. Add `@Valid` on the controller method. Send invalid JSON and watch the 400 response.
3. **Add a unit test for the service.** Use Mockito to mock `EmployeeRepository`. Test `findEmployeeById` returns the mapped DTO and throws 404 when missing.
4. **Add a `@WebMvcTest` for the controller.** Mock all five behavior interfaces with `@MockBean`. Use `MockMvc` to send fake requests and assert status codes and JSON shape.
5. **Build a second module.** Add `department/` as a sibling of `employee/`. Give it `Department`, `DepartmentRepository`, `DepartmentService`, full CRUD. Then make `Employee` reference a department by ID. Demonstrate that the `department` module is wired in without restructuring anything.
6. **Add audit columns.** `createdAt`, `updatedAt` on `Employee`. Use `@PrePersist` and `@PreUpdate` lifecycle hooks, or Spring Data's `@CreatedDate` and `@LastModifiedDate`.
7. **Replace `schema.sql` with Flyway migrations.** Add `flyway-core` and `flyway-database-h2`. Move the schema into `db/migration/V1__initial.sql`. Drop the `spring.sql.init.*` properties.

Each exercise teaches a specific Spring concept. Do them in order, the difficulty rises.

---

## Glossary (build out as you go)

| Term | What it means here |
|---|---|
| Bean | An object whose lifecycle is managed by Spring's IoC container |
| IoC container | The Spring application context; holds and wires beans |
| Dependency injection | Giving a bean its dependencies through its constructor (or setters), instead of having it create them |
| AOP proxy | A wrapper class Spring generates that adds behavior (transactions, logging, security) around a real bean's method calls |
| Persistence context | Hibernate's in-memory tracking of which entities have changed and need flushing |
| Aggregate root | A domain entity that owns related entities (here, `Employee` is the aggregate root for the future `Note`) |
| Port | An interface that describes what the system can do (your `behavior/` interfaces) |
| Adapter | A concrete implementation of a port (your service) or a translator from one protocol to another (your controller) |

Add your own terms as you encounter them.

---

## When in doubt

- The Spring Boot reference docs are searchable and excellent: https://docs.spring.io/spring-boot/docs/current/reference/html/
- The Spring Framework docs cover the IoC and AOP details: https://docs.spring.io/spring-framework/reference/
- For JPA: the Hibernate User Guide is dry but definitive: https://docs.jboss.org/hibernate/orm/current/userguide/html_single/
- Stack Overflow + the Baeldung tutorials cover most "how do I..." questions

Keep this guide alive. When you learn something new, add it. When something becomes obvious, condense it. The point isn't to memorize this doc, it's to use it as scaffolding while the underlying mental model takes shape.
