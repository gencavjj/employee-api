# employee-api

A Spring Boot REST API I built to learn modern Spring Boot API development from first principles, with a focus on the **ports and adapters** (hexagonal) pattern and a hard public/private boundary at the package level.

This repo is my reference implementation. The domain (employees) is intentionally simple so the architecture stays in the foreground. I plan to keep extending it as I pick up new patterns.

## Why this project exists

I wanted a clean boilerplate I could come back to whenever I start a new Spring Boot service, and a code-anchored study companion I could use to deepen my understanding of every layer between an HTTP request and a JSON response.

The architecture is loosely modeled on a production codebase I work in, where each feature lives in its own module under a platform root, with strict separation between the module's public contract (`api/`) and its private implementation (`internal/`). The Java compiler enforces the boundary via package-private classes, so the pattern is structural, not just convention.

For a guided walk-through of how the project works under the hood, see [STUDY_GUIDE.md](./STUDY_GUIDE.md).

## Stack

- Java 17
- Spring Boot 3.5.x (Spring MVC, Spring Data JPA, Validation)
- Hibernate 6 (`jakarta.persistence`)
- H2 in-memory database (with H2 console)
- Lombok
- Maven

## Run it

```bash
mvn clean install
mvn spring-boot:run
```

The API binds to `http://localhost:8080`. The H2 console lives at `http://localhost:8080/h2-console` (JDBC URL `jdbc:h2:mem:testdb`, user `sa`, no password).

## Endpoints

| Method | Path                       | Body                     | Returns                        |
|--------|----------------------------|--------------------------|--------------------------------|
| GET    | `/api/employees`           |                          | `200` `List<EmployeeDetails>`  |
| GET    | `/api/employees/{id}`      |                          | `200` `EmployeeDetails` / `404` |
| POST   | `/api/employees`           | `CreateEmployeeRequest`  | `201` `EmployeeDetails`        |
| PUT    | `/api/employees/{id}`      | `UpdateEmployeeRequest`  | `200` `EmployeeDetails` / `404` |
| DELETE | `/api/employees/{id}`      |                          | `204` / `404`                  |

Quick smoke test:

```bash
curl http://localhost:8080/api/employees
curl -X POST http://localhost:8080/api/employees \
     -H "Content-Type: application/json" \
     -d '{"firstName":"Ada","lastName":"Lovelace","emailAddress":"ada@example.com"}'
```

## Architecture

```
com/business/platform/                  <-- platform root
├── employee/                           <-- feature module
│   ├── api/                            <-- PUBLIC contract of the module
│   │   ├── behavior/                   <-- use-case interfaces (ports)
│   │   │   ├── CreateEmployee
│   │   │   ├── DeleteEmployee
│   │   │   ├── FindAllEmployees
│   │   │   ├── FindEmployeeById
│   │   │   └── UpdateEmployee
│   │   ├── controller/
│   │   │   └── EmployeeController      <-- HTTP entry point
│   │   └── model/                      <-- DTOs that cross the boundary
│   │       ├── CreateEmployeeRequest
│   │       ├── EmployeeDetails
│   │       └── UpdateEmployeeRequest
│   └── internal/                       <-- PRIVATE implementation
│       ├── Employee                    <-- @Entity (package-private)
│       ├── EmployeeRepository          <-- Spring Data JPA (package-private)
│       └── EmployeeService             <-- implements every behavior interface
└── Main                                <-- @SpringBootApplication
```

### The two rules

1. **Anything in `internal/` is package-private.** Drop the `public` keyword from the class. The compiler refuses imports from outside the package, so other modules cannot reach the entity, the repository, or the service implementation.

2. **Cross-module communication goes through `behavior/` interfaces.** The controller depends on `FindAllEmployees`, `CreateEmployee`, etc., not on `EmployeeService`. The service implements all of them, and Spring wires the same singleton into each interface slot.

### Why this pattern

- **Dependency inversion at the module level.** Both the controller (high-level: HTTP) and the service (low-level: JPA) depend on abstractions in `behavior/`. Neither owns the other.
- **Interface segregation by use case.** One interface per operation, not a god service. Clients depend only on what they call.
- **DTO decoupling.** The JPA entity never leaves `internal/`. The service maps to `EmployeeDetails` (or a request DTO maps in). The DB schema can evolve without breaking the API contract.
- **Compiler-enforced boundaries.** The pattern is not a convention or a code-review check. The Java compiler stops you from importing `internal/` classes from elsewhere.

### Adding another module

```
com/business/platform/
├── employee/        (existing)
├── department/      (new feature, sibling)
│   ├── api/
│   │   ├── behavior/
│   │   ├── controller/
│   │   └── model/
│   └── internal/
└── Main
```

If `department` ever needs employee data, its service injects `FindAllEmployees` (a behavior interface from `com.business.platform.employee.api.behavior`). It cannot import `EmployeeService` because the compiler refuses.

## Tests

```
src/test/java/com/business/platform/
├── MainTest.java                    (context-loads smoke test)
└── employee/
    ├── CreateEmployeeIT.java
    ├── DeleteEmployeeIT.java
    ├── FindAllEmployeesIT.java
    ├── FindEmployeeByIdIT.java
    └── UpdateEmployeeIT.java
```

Each integration test boots the full Spring context with `@SpringBootTest` and exercises the behavior interfaces directly (the same surface the controller depends on). `@Transactional` on each class auto-rolls back changes between tests so they don't interfere.

Run them:

```bash
mvn test                                                  # all tests
mvn test -Dtest=CreateEmployeeIT                          # one class
mvn test -Dtest=DeleteEmployeeIT#deletesEmployeeById      # one method
```

## Purpose

This repo is intentionally a study artifact, not a product. The goal is twofold:

1. **A scaffolding template** I can clone (or copy structurally) when starting any new Spring Boot service. The decisions — package layout, naming convention, boundary enforcement, transaction handling, integration test pattern — are made here so a new project starts from a known-good baseline.
2. **A study guide** anchored in real, runnable code. The companion [STUDY_GUIDE.md](./STUDY_GUIDE.md) walks through the boot lifecycle, dependency injection, the request lifecycle, and each layer of the stack, with file references back into this codebase. Reading the docs and stepping through the code together is how the underlying mental model takes shape.

Use it as a reference when you're learning Spring Boot from first principles, building a new API service, or preparing to talk through a layered backend in an interview.
