# Generator Schedule Service

A Spring Boot service for managing power generators and their daily schedules. I built it to practise JPA, testing and layered design. All data is made up. The domain is inspired by the power sector but is not based on any client system.

## Tech Stack

- Java 21, Spring Boot 4.1.2, Maven
- Spring Web MVC, Spring Data JPA (Hibernate), Bean Validation
- H2 (in-memory database)
- JUnit 5, Mockito, AssertJ, MockMvc
- Lombok

## Features

- `Generator` and `Schedule` entities with a one-to-many relationship (lazy `@ManyToOne`)
- `Generator.of(...)`, a static factory with a private constructor and fuel-type rules
- Strategy-based schedule validation: one `@Component` per rule behind `ScheduleValidator`
- REST API with request and response DTOs (records)
- Global error handling with `@RestControllerAdvice` and `ProblemDetail`
- N+1 query problem reproduced and fixed with `JOIN FETCH` and `@EntityGraph`

## Getting Started

**Prerequisite:** JDK 21

```
.\mvnw.cmd spring-boot:run        # Windows
./mvnw spring-boot:run            # macOS / Linux
```

- The app runs on `http://localhost:8080`.
- H2 console: `http://localhost:8080/h2-console`, JDBC URL `jdbc:h2:mem:schedule`, user `sa`, empty password.
- The `dev` profile (`spring.profiles.active=dev`) loads demo data on startup. Remove it to start with an empty database.

## API

| Method | Path                       | Description         | Status codes                      |
| ------ | -------------------------- | ------------------- | --------------------------------- |
| GET    | `/api/generators/get/all`  | List all generators | 200                               |
| GET    | `/api/generators/get/{id}` | Get one generator   | 200, 404                          |
| POST   | `/api/generators/create`   | Create a generator  | 201 (with `Location` header), 400 |

```
curl -X POST localhost:8080/api/generators/get/all -H "Content-Type: application/json" \
  -d "{\"name\":\"Unit-1\",\"fuelType\":\"COAL\",\"capacityMw\":200}"

curl localhost:8080/api/generators/get/1
```

Errors use RFC 9457 `ProblemDetail` responses (`title`, `status`, `detail`, `instance`).

## Architecture

```
Controller  ->  Service  ->  Repository  ->  H2
```

| Layer      | Responsibility                                  |
| ---------- | ----------------------------------------------- |
| Controller | HTTP only: routes, status codes, DTO conversion |
| Service    | Business rules and transaction boundaries       |
| Repository | Persistence only (Spring Data JPA)              |

Dependencies point one way. Each layer can be tested on its own.

## Testing

```
.\mvnw.cmd test
```

| Type             | Examples                                                                               |
| ---------------- | -------------------------------------------------------------------------------------- |
| Unit (no Spring) | validator tests, `ScheduleServiceTest` (Mockito), `GeneratorTest` (factory boundaries) |
| Slice            | `GeneratorRepositoryTest` (`@DataJpaTest`), `GeneratorControllerTest` (`@WebMvcTest`)  |
| Integration      | `GeneratorApiIntegrationTest` (`@SpringBootTest`, real service, repository and H2)     |

The repository tests prove that `JOIN FETCH` drops generators without schedules while `@EntityGraph` keeps them.

## Design Decisions

- **`@ManyToOne(fetch = LAZY)`:** the default is EAGER, which causes hidden joins and N+1 queries.
- **Enum stored as `STRING`:** `ORDINAL` breaks existing data if constants are reordered.
- **DTOs instead of entities:** avoids lazy-loading errors, serialization cycles and coupling the API to the tables.
- **Factory with a private constructor:** every `Generator` passes the same validation.
- **Strategy for validation:** a new rule is a new class, with no change to the service.

More detail in [`docs/design-notes.md`](docs/design-notes.md).

## Roadmap (planned, not built yet)

- [ ] Redis caching
- [ ] Kafka events for schedule updates
- [ ] Docker and Docker Compose
- [ ] GitHub Actions CI pipeline
- [ ] Spring Security with JWT
- [ ] React frontend

## How This Would Scale

- Cache hot reads in Redis with a TTL, and evict or update on write.
- Add pagination to list endpoints, and use read replicas for read-heavy traffic.
- Publish "schedule updated" events to Kafka so consumers react asynchronously.
- Replace H2 with MySQL or PostgreSQL and manage schema changes with Flyway.
- Run several stateless instances behind a load balancer.

## License

Released under the MIT License. See [LICENSE](LICENSE) for details.
