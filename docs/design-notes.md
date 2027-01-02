# Design Notes

## 1. SOLID

**Single Responsibility:** A class should have one reason to change. `Generator` only holds data; business rules live in a service class.

**Open/Closed:** Code should be open for extension but closed for modification. New schedule-validation rules are added as new classes implementing `ScheduleValidator`, without editing existing validators.

**Liskov Substitution:** A subclass must work anywhere its parent is expected without breaking behavior. A `HydroGenerator extends Generator` must not throw on methods like `getCapacityMw()`, or code written for `Generator` would fail.

**Interface Segregation:** No class should be forced to implement methods it doesn't use, so prefer several small interfaces over one large one. Small interfaces are also easier to mock in tests.

**Dependency Inversion:** High-level code depends on abstractions, not concrete classes. `ScheduleService` depends on the `ScheduleValidator` interface, and Spring injects the implementations at runtime, so they can be swapped or mocked. (Dependency _injection_ is the technique, dependency _inversion_ is the principle.)

## 2. Design Patterns

### Strategy

Each validation rule is its own class behind the `ScheduleValidator` interface, and `ScheduleService` loops over all of them. Adding a rule means adding one `@Component`, with no edit to the service. This is Open/Closed in code: Spring injects new validator beans into the list automatically.

### Factory

`Generator.of(name, fuelType, capacityMw)` is a static factory method. The constructor is private (JPA uses a protected no-args constructor), so `of` is the only way to create a `Generator` from outside the `model` package.

**How it works**

1. General checks run first: name not blank, fuel type not null, capacity positive.
2. Fuel-specific checks run next, in a `switch` on `FuelType`, and only after the general checks pass. The null check must come first, because switching on a null enum throws `NullPointerException`.
3. If every check passes, the private constructor runs and the new object is returned. Otherwise an `IllegalArgumentException` with a clear message is thrown, and no object is created.

**Fuel-type validations (example limits, not real engineering rules)**

| Fuel type          | Rule                                    |
| ------------------ | --------------------------------------- |
| HYDRO              | capacity must not exceed 300 MW         |
| SOLAR              | capacity must not exceed 1000 MW        |
| COAL, WIND, BIOGAS | no extra rule beyond the general checks |

**Why `static` and `Generator.of(...)`**

A static method belongs to the class, so it can be called before any object exists. An instance method such as `g.getName()` needs an existing object. `of` is written inside `Generator`, so it can call the private constructor.

**When is a factory better than `new`?**

- Several creation paths with the same parameter types, since constructors cannot be told apart but factories can be named (`of`, `hydro`, `fromCsvRow`).
- Creation that may return a cached instance or a subclass, which a constructor cannot do.
- A private constructor forces every object through one door.

A validated public constructor gives the same safety with less ceremony. Choose the factory when there are multiple creation paths or different return types, and the constructor when creation is simple.

**Enum as the fuel type**

- An enum makes invalid fuel types unrepresentable, so no string comparison is needed.
- Store it with `@Enumerated(EnumType.STRING)`, never `ORDINAL`. Ordinal stores positions, so reordering or inserting a constant silently corrupts existing data.

### Factory vs Strategy

- **Factory** decides how an object is created.
- **Strategy** decides how behavior is chosen and run.
- When fuel-specific rules multiply, move them out of the `switch` into Strategy classes (one rule per class), so adding a rule means adding a class, not editing the factory.
- Static methods cannot receive Spring beans, so the Strategy version lives in a service.

### Builder

A builder creates an object step by step through named setter-like calls, then produces the finished object with `build()`.

**Example (not yet in the project)**

```java
Generator g = Generator.builder()
        .name("Unit-1")
        .fuelType(FuelType.COAL)
        .capacityMw(200)
        .commissionedOn(LocalDate.of(2020, 1, 1))   // optional
        .region("East")                              // optional
        .build();
```

**When is a builder better than `Generator.of`?**

- **Many optional parameters.** `of(name, fuelType, capacityMw)` works because all three are required. With 8 parameters, half optional, a factory needs many overloads, or callers pass `null` in a long positional list.
- **Readability.** Named calls show what each value means. `of("Unit-1", COAL, 200, null, null, "East")` does not.
- **Same-type parameters.** Two adjacent `double` or `String` arguments are easy to swap by mistake. A builder names each one.
- **Validation still happens once**, inside `build()`, so the object is never created in an invalid state.

**When the factory is enough**

`Generator.of` has three required fields and no optional ones, so a builder would add ceremony for no gain. Switch when optional fields appear.

**Builder vs Factory**

- **Factory:** one call, fixed parameters, decides _how the object is created_ (validation, naming, subtype).
- **Builder:** many calls, flexible parameters, decides _which parts are set_ before creation.
- They combine well: `build()` can call the same validation that `of` uses.

**Lombok note:** `@Builder` generates one automatically, but it exposes the constructor path and can bypass a private constructor's checks. Validate inside the builder's `build()` or keep the factory as the only entry point.

## 3. Application Design

### Layered architecture

| Layer      | Single responsibility                                                                   | Project class                               |
| ---------- | --------------------------------------------------------------------------------------- | ------------------------------------------- |
| Controller | Handles HTTP: routes, status codes, request and response conversion. No business rules. | `GeneratorController`                       |
| Service    | Holds business rules and transaction boundaries. Knows nothing about HTTP.              | `GeneratorService`, `ScheduleService`       |
| Repository | Persistence only: reads and writes the database. No business rules.                     | `GeneratorRepository`, `ScheduleRepository` |

**Rules**

- Dependencies point one way: controller to service to repository. A repository never calls a service, and a service never uses `HttpServletRequest`.
- Each layer can be tested alone: `@WebMvcTest` for the controller (service mocked), Mockito for the service (repository mocked), `@DataJpaTest` for the repository.
- This is Single Responsibility and Dependency Inversion applied across the whole application.

### DTO pattern

A DTO (data transfer object) is a plain object that carries data across a boundary, here between the API and the service. The controller accepts and returns DTOs (`GeneratorRequest`, `GeneratorResponse`) and never exposes the entity.

**Why not expose entities**

- **Lazy loading:** serializing `Generator` makes Jackson call `getSchedules()`, which triggers a query, or throws `LazyInitializationException` outside a session.
- **Cycles:** `Generator` holds schedules and each `Schedule` holds its generator, so JSON serialization can recurse forever.
- **Coupling:** a column rename or a new internal field would change the public API. A DTO lets the table and the API evolve separately.
- **Over-exposure:** entities may hold fields the client should not see or set (ids, internal flags).
- **Validation fits the request:** `@NotBlank`, `@Positive` and similar annotations belong on the request DTO, which describes what a client may send.

**Records suit DTOs:** immutable, no boilerplate, and `equals`, `hashCode` and `toString` come built in.

**Mapping:** `GeneratorResponse.from(Generator g)` is a static method that copies the needed fields. For many DTOs, a mapper library is an option, but manual mapping is clearer at this size.

## 4. JPA and Hibernate

### Default fetch types

| Association                 | Default |
| --------------------------- | ------- |
| `@OneToMany`, `@ManyToMany` | LAZY    |
| `@ManyToOne`, `@OneToOne`   | EAGER   |

`@ManyToOne` is set to LAZY explicitly in `Schedule` to avoid hidden queries.

### Lazy loading

- Collections are loaded on first access, which needs an open session.
- Accessing a lazy association after the session closes throws `LazyInitializationException`.
- Fixes: `@Transactional` / `TransactionTemplate`, `JOIN FETCH` or `@EntityGraph`, or a DTO projection.
- Avoid `FetchType.EAGER` as a blanket fix.

### Lazy vs eager (observed in the SQL log)

- EAGER `@ManyToOne`: `findById` on `Schedule` ran one query with a `join generator`, even when the generator was unused.
- LAZY: the generator query is deferred until a field is accessed, and accessing it outside a session threw `LazyInitializationException`.

### `mappedBy`

`mappedBy = "generator"` on `Generator.schedules` says the `generator` field in `Schedule` owns the relationship (the foreign key `generator_id` lives in the `schedule` table). Without it, Hibernate creates an extra join table.

### N+1 problem

- **Cause:** `findAll()` plus lazy access inside a loop. 1 query for generators + 1 per generator for schedules.
- **Observed:** 3 generators gave 1 + 3 = 4 queries.
- **Fix 1, `JOIN FETCH`:** 1 query. It is an inner join, so parents with no children disappear. Use `left join fetch` to keep them.
- **Fix 2, `@EntityGraph`:** 1 query. It uses a left join, so parents are kept (Unit-4 showed `0 schedules`).
- **Difference:** `JOIN FETCH` is written inside the query. `@EntityGraph` keeps the query clean and can be added to derived methods like `findByFuelType`.
- **Pagination caveat:** fetching a collection with a join plus `Pageable` makes Hibernate paginate in memory (warning `HHH90003004`). For paged queries use `@BatchSize` or a two-step query.
- **Hibernate 6** de-duplicates parent entities from a join fetch automatically. Older versions needed `select distinct`.

## 5. Testing

### Unit tests vs integration tests vs slice tests

- **Unit tests** use no Spring and no database: the validator tests, `ScheduleServiceTest` and `GeneratorTest`. They run in milliseconds.
- **Slice tests** start only one layer of Spring: `@DataJpaTest` for persistence, `@WebMvcTest` for the web layer.
- **Integration tests** run real SQL: `GeneratorRepositoryTest` uses `@DataJpaTest` with in-memory H2. Each test is rolled back afterwards.

### JUnit 5 and AssertJ

- Test files live under `src/test/java`, mirroring the main package. A test file placed in `src/main` fails with "package org.junit.jupiter.api does not exist".
- Structure every test as Arrange, Act, Assert.
- Name tests like sentences: `isValid_returnsFalse_whenScheduledExceedsCapacity`.
- `@ParameterizedTest` with `@CsvSource` runs one test over many cases. Adding a case is one line.
- Exceptions: `assertThatThrownBy(() -> ...)`. The call must be inside the lambda, or the exception escapes the assertion.
- An `assertThat(...)` with no `.isTrue()` or `.isEqualTo(...)` at the end asserts nothing, and the test always passes.

### Boundary tests

- Test the value exactly at the limit and just over it (100 and 100.1, or each fuel type's limit and limit + 0.01).
- They catch `<` vs `<=` mistakes, the exact bug made in both validators.
- Prove a test can fail: break the code on purpose, confirm the test goes red, then restore it.

### Mockito

- `@Mock` creates a fake. It needs `@ExtendWith(MockitoExtension.class)`, and every mock field needs its own `@Mock`.
- Build the object under test in `@BeforeEach`, after the mocks exist.
- `when(...)` stubs behavior. `verify(...)` checks interactions **after** the call, and the two are never combined.
- `verify(second, never())` proves the service stops at the first failing validator (short-circuit).
- Strict stubs fail with `UnnecessaryStubbingException` if a stub is never used, so don't stub what the test won't call.
- `assertThat` checks **what came out**. `verify` checks **what happened along the way**.

### `@DataJpaTest`

- Boot 4 imports: `org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest` and `org.springframework.boot.jpa.test.autoconfigure.TestEntityManager`.
- After saving test data, call `em.flush()` then `em.clear()`. Without `clear()`, the first-level cache returns the same objects from memory and the real query never runs.
- Helpers prepare data, tests assert. A method with assertions but no `@Test` never runs.
- Use fixed test data, never random. Random fuel types made `Generator.of` fail intermittently.
- Tests that guard behavior: `JOIN FETCH` drops parents with no children, `@EntityGraph` keeps them.
- No `@Bean` runner in the main class, because runners also execute inside test slices and break counts. Demo data belongs in a separate loader under a `dev` profile.

### `@WebMvcTest`

- Loads only the web layer: the controller, `@RestControllerAdvice`, JSON conversion, validation and `MockMvc`. No `@Service`, `@Repository` or database.
- The controller needs a `GeneratorService`, which is not loaded, so replace it with `@MockitoBean` and stub it with `when(...)`. `@MockitoBean` replaces the older `@MockBean`.
- The test checks only the controller's job: routes, status codes (200, 201, 400, 404), the `Location` header, JSON fields and error mapping.
- `@MockitoBean` puts the fake into the Spring context. A plain `@Mock` lives outside Spring and cannot be injected into it.
- Boot 4 moved the test annotations into modular packages and moved Jackson to version 3. Use the imports your IDE suggests, and write request bodies as plain JSON strings.

## 6. Caching with Redis

### What Redis is

Redis is an in-memory data store that other programs reach over the network. Data is kept as key-value pairs (key `generator:1`, value `"Unit-1"`), so reads are served from RAM in well under a millisecond instead of querying MySQL or H2.

### Redis vs an in-process map

Redis is a separate server.

| Situation                     | In-process map                                         | Redis                                                |
| ----------------------------- | ------------------------------------------------------ | ---------------------------------------------------- |
| App runs on several instances | Each instance has its own copy, so copies can disagree | One shared cache for all instances                   |
| App restarts                  | Cache starts empty                                     | Cache survives, since the Redis server keeps running |
| Stale data                    | Removed only by code (for example overwrite on write)  | Can expire automatically with a TTL                  |
| Memory fills up               | Grows until the JVM struggles                          | Evicts keys by a policy                              |

**What the in-process map does better**

- No network hop, so reads take nanoseconds.
- Nothing to install, run or monitor.
- No extra failure point: if Redis goes down, the app must handle it.
- Stores real Java objects directly, while Redis needs serialization.

**Rule of thumb:** one instance and small data, use the map. Several instances, or a need for expiry and a cache that survives restarts, use Redis.

### TTL and eviction

- **TTL (time to live):** per key and time-based. `SET temp "hi" EX 20` stores `hi` under `temp` and deletes it after 20 seconds. It limits how long cached data can be stale.
- **`allkeys-lru`:** global and space-based. When memory reaches the `maxmemory` limit (100 MB here), Redis deletes the least recently used keys to make room. It is the same idea as the `LinkedHashMap` LRU cache.
- **Difference:** TTL answers "how old may this entry be?" and LRU answers "what do we drop when we run out of space?".

`TTL key` returns the seconds left, `-1` when the key has no expiry, and `-2` when the key does not exist.

### Commands tried in `redis-cli`

| Command                     | Purpose                                                                        |
| --------------------------- | ------------------------------------------------------------------------------ |
| `SET key value` / `GET key` | store and read a value                                                         |
| `SET key value EX 60`       | store with a 60 second expiry                                                  |
| `EXPIRE key 30` / `TTL key` | set and inspect expiry                                                         |
| `EXISTS key` / `DEL key`    | check and remove a key                                                         |
| `INCR counter`              | atomic increment, safe under concurrent clients                                |
| `KEYS *`                    | lists all keys, but blocks the server, so never use in production (use `SCAN`) |

### Local setup

- Redis runs in Docker: `docker run -d --name redis -p 6379:6379 redis:alpine redis-server --maxmemory 100mb --maxmemory-policy allkeys-lru`.
- Docker Desktop uses the WSL 2 backend, with memory capped in `.wslconfig` to protect an 8 GB machine.

### Spring caching with Redis

**Setup**

- `@EnableCaching` on `CacheConfig` switches the cache annotations on. Without it they are silently ignored.
- `spring.cache.type=redis` stores entries in Redis. `spring.cache.redis.time-to-live=5m` gives every entry a 5 minute TTL, which is the maximum staleness accepted.
- Each entry has a **cache name** (a namespace) and a **key**. `findById(5)` is stored in Redis as `generators::5`.

**The three annotations**

| Annotation    | Behavior                                                                                                              | Used on                                                     |
| ------------- | --------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------- |
| `@Cacheable`  | Look in the cache first. Hit: return the cached value and skip the method. Miss: run the method and store the result. | `findById` (key `#id`), `findAll` (cache `generatorList`)   |
| `@CachePut`   | Always run the method, then overwrite the cached value.                                                               | `create` (key `#result.id()`), `updateById` (key `#id`)     |
| `@CacheEvict` | Remove one entry or all entries.                                                                                      | `deleteById` (key `#id`), and the list cache on every write |

`@CachePut` on `create` means a new generator is cached immediately, so the first read after creating it does not hit the database. This is the Spring version of the old design that overwrote the map entry on write.

**Rules learned**

- Caching works through a **proxy**. Spring wraps the bean in a stand-in object that runs the cache logic and then calls the real method. A call from one method to another inside the same class goes to `this`, not the proxy, so it bypasses the cache. A service built with `new` has no proxy, so it has no caching either.
- `@Cacheable` and `@CachePut` must use the **same cache name and the same key shape**, or they read and write different entries. `#id` and `#result.id()` both resolve to a `Long`.
- Cache the **DTO** (`GeneratorResponse`), never the entity. An entity has lazy collections, bidirectional references and session state that don't survive serialization.
- A write method must always run, so it uses `@CachePut` or `@CacheEvict`, never `@Cacheable`.

**Serialization**

- Redis stores bytes, so Spring must serialize `GeneratorResponse` before caching it and deserialize it on a hit. A `ConcurrentHashMap` never needed this because it held the object reference inside one JVM.
- The default is JDK serialization, so `GeneratorResponse` implements `Serializable`. Without it the first cache write fails with `SerializationException`. `FuelType` is an enum, so it is already serializable.
- Trade-offs: the data is binary and unreadable in `redis-cli`, only Java can read it, and class changes between deployments can break old entries. JSON avoids these problems but needs extra configuration, and Jackson moved to new packages in Boot 4.

### Testing the cache

- The tests use `spring.cache.type=simple` (an in-memory map inside Spring), so they don't need Redis or Docker running.
- A `@BeforeEach` clears every cache, so one test's entries don't leak into the next.
- **`findById` called twice:** stub the repository, call the service twice, and `verify(repo, times(1)).findById(1L)`. This proves the second call is a cache hit.
- **`create` then `findById`:** stub `save`, call `create`, then `findById` with the returned id, and `verify(repo, never()).findById(any())`. This proves `@CachePut` populated the cache.
- The repository is a mock, so nothing assigns an id. The test sets one with `ReflectionTestUtils.setField(saved, "id", 21L)` to simulate the database. The value is arbitrary, but it must not be `null`, because a null cache key throws.
- Use `any()` with `never()` to prove nothing was called at all. Use an exact argument with `times(n)` to prove a specific call happened.
- Read the id from the service response (`created.id()`) instead of repeating a literal, so the test follows the same path a client would.
- Prove a cache test can fail by removing `@EnableCaching` or the annotation, then confirming the test goes red.

### Debugging tips

- `logging.level.org.springframework.cache=TRACE` prints every cache put, hit and miss.
- In Redis: `docker exec -it redis redis-cli`, then `KEYS *` and `TTL generators::1`. The TTL counts down from about 300 seconds. Without entering the CLI: `docker exec -it redis redis-cli KEYS "*"`.
- Print `cacheManager.getClass().getName()` to confirm which cache a test is using (`ConcurrentMapCacheManager` for `simple`, a Redis manager for `redis`).
- `cacheManager.getCache("generators").get(21L)` returns `null` when nothing is cached under that key.
- If `KEYS *` is empty after a GET, check in this order: the request succeeded, `spring.cache.type=redis` is set for the running app, `@EnableCaching` is present, the method has `@Cacheable`, and the app and the CLI use the same Redis instance.
- In PowerShell, use `curl.exe`, not `curl`. The plain `curl` is an alias for `Invoke-WebRequest` and rejects `-i` and `-X`.

### Keeping the cache correct on writes

The table shows the cache effect each write needs. The annotation form is the simple way to get it. In this project the write methods use `CacheAfterCommit` for the same effect **after the transaction commits** (see "Cache and database consistency"), and reads keep `@Cacheable`.

| Operation | Cache effect                                                    | Annotation form                  | Used here                               | Why                                                      |
| --------- | --------------------------------------------------------------- | -------------------------------- | --------------------------------------- | -------------------------------------------------------- |
| create    | put the new DTO under `generators::<id>`, clear `generatorList` | `@CachePut` (key `#result.id()`) | `CacheAfterCommit.put` and `evictAll`   | the new value goes in, and the first read is a hit       |
| update    | overwrite `generators::<id>`, clear `generatorList`             | `@CachePut` (key `#id`)          | `CacheAfterCommit.put` and `evictAll`   | the method returns the new DTO, so the entry is replaced |
| delete    | remove `generators::<id>`, clear `generatorList`                | `@CacheEvict` (key `#id`)        | `CacheAfterCommit.evict` and `evictAll` | nothing to put, so the entry is removed                  |

**Why each one**

- Every write also clears the list cache with `CacheAfterCommit.evictAll("generatorList")`.
- With the annotations, Spring updates the cache when the method returns, which is **before** the commit. `CacheAfterCommit` registers the same put or evict with `TransactionSynchronizationManager`, so it runs in `afterCommit()` and a failed commit never touches the cache.
- If a write method throws (not found, validation failure, save error), the registration either never happens or is discarded on rollback, so the old cached value stays.
- A write method must always run, so it is never `@Cacheable`. A hit would skip the save.
- Keys must match what the reads use: `#id` in `@Cacheable` on `findById` and the `Long` id passed to `CacheAfterCommit` are the same key.
- `@Caching` is the container that lets one method declare several cache operations (for example a put on `generators` and an evict on `generatorList`). It is still worth knowing, but the write methods no longer use it.
- `@CacheEvict` runs **after** the method succeeds. If `deleteById` throws (not found), the cache is untouched. `beforeInvocation = true` would wipe the entry even when the delete fails, so avoid it without a reason.
- `@CachePut` is skipped when the method throws, so an invalid update leaves the old cached value in place.
- A write method must always run, so it uses `@CachePut`, never `@Cacheable` (a hit would skip the save).
- Key expressions on `@Cacheable`, `@CachePut` and `@CacheEvict` must resolve to the same type and value (`#id` and `#result.id()` are both `Long`).

### Caching the list

- `findAll()` uses `@Cacheable(cacheNames = "generatorList")`, a **separate cache** from `generators`, so clearing the list never wipes single entries.
- Every write evicts the list with `@CacheEvict(cacheNames = "generatorList", allEntries = true)`. The list has one entry, and any write can change it.
- `@Caching` combines several cache annotations on one method, for example `create` does `put` on `generators` and `evict` on `generatorList`.
- Without list eviction, `findAll()` would return stale data for up to the 5 minute TTL after any write.

### Update through the factory rules

- `Generator.update(...)` and `Generator.of(...)` share one private `validate(...)`, so create and update follow the same rules.
- Raw setters were removed. They allowed an update to a state `of` would reject, such as HYDRO at 900 MW, and the invalid value would then be cached.
- `validate` runs before any field changes, so a failed update never leaves the entity half-changed.

### Cache and database consistency

**Problem found:** with `@CachePut` and `@CacheEvict` on the write methods, Spring updates the cache when the method returns, but the transaction commits afterward. If the commit fails, the cache holds a value the database never received.

**Fix:** the write methods no longer carry cache annotations. `create`, `updateById` and `deleteById` call `CacheAfterCommit`, which registers the cache put or evict with `TransactionSynchronizationManager` so it runs in `afterCommit()`. A failed commit, or an exception before it, never touches the cache. Reads keep `@Cacheable`.

**What remains:**

- A reader can see the old value for a few milliseconds between the commit and the cache update.
- If the app crashes in that gap, the stale entry stays until the TTL expires.
- Changes made **outside** the app (direct database edits) are covered only by the TTL, because the app never runs any cache code for them.
- A failed cache write after a successful commit (for example Redis is down) does not roll back the database.

**Alternatives considered:** evict instead of put on writes (simpler, one extra read), or a transaction-aware cache manager (`transactionAware()`), which keeps the annotations but depends on Boot's builder classes.

### More test lessons

- Every cache test proves it can fail: remove the annotation and confirm the test goes red.
- A delete test must **fill the cache first**. Otherwise there is nothing to evict and the test passes without `@CacheEvict`.
- Count repository calls before writing `times(n)`: each read miss, and each write's own lookup.
- Use `doNothing()` and `doThrow()` for `void` methods. `when(...).thenThrow(...)` doesn't compile for them.
- Don't mix raw values and matchers in one call: use `eq(15L)` with `any(...)`.
- `thenReturn(x)` gives a fixed result. `thenAnswer` returns a result that depends on the argument.
- A `@WebMvcTest` request with `@Valid @RequestBody` needs a content type and a valid JSON body, or Spring returns 400 before the service is called.

### Manual verification with Redis

Tests use `spring.cache.type=simple`, so they don't prove Redis serialization. The manual check confirms it:

1. `GET /api/generators` creates `generatorList::SimpleKey []`.
2. A `POST`, `PUT` or `DELETE` removes that key.
3. `PUT` then `GET` by id shows the new values with no SQL in the log.
4. `DELETE` then `GET` by id returns 404, and `generators::<id>` is gone.

Tools: `docker exec -it redis redis-cli KEYS "*"`, and `curl.exe` (not the PowerShell `curl` alias) or Postman.
