# Testing Conventions

Project stack: **JUnit 6, Mockito, Spring Boot 4, Spring Security 7, Spring
Modulith**.

Tests must protect meaningful behavior, not mirror implementations or increase
coverage percentages.

## Core Principles

Test observable contracts:

- successful behavior;
- business rules and domain invariants;
- invalid/conflicting state;
- missing resources;
- authorization and tenant isolation;
- relevant boundaries and empty results;
- required persistence changes, events, and side effects;
- regressions for fixed bugs.

Do not test:

- private methods;
- trivial DTO/entity getters and setters;
- implementation details or internal call order unless contractual;
- framework behavior already guaranteed by Spring/JUnit/Hibernate/Mockito;
- generated code solely for coverage.

Tests should survive internal refactoring when behavior remains unchanged.

## AI-Generated Tests

Do not assume the current implementation behavior is intended.

Determine expected behavior from:

1. explicit requirements;
2. established tests;
3. public API contracts;
4. validation/security rules;
5. domain invariants;
6. documented behavior.

If expected behavior is unclear:

- do not invent it;
- do not preserve questionable implementation behavior;
- report the ambiguity and required decision.

Do not change production code solely to satisfy an AI-generated test unless the
test represents an established requirement.

## Choose the Smallest Test Scope

Use the smallest scope that proves the behavior:

```text
Business/domain logic        -> JUnit + Mockito
Controller / HTTP contract   -> @WebMvcTest
Repository / JPA / Spec      -> @DataJpaTest
Spring Modulith module       -> @ApplicationModuleTest
Whole application            -> @SpringBootTest
```

Pure unit tests must not start Spring unnecessarily.

Use:

```java
@ExtendWith(MockitoExtension.class)
```

with `@Mock` / `@InjectMocks` where appropriate.

Use Spring tests only for behavior depending on Spring MVC, Security,
persistence, transactions, configuration, events, serialization, or module
wiring.

Do not default to `@SpringBootTest`.

## Structure and Naming

- Name tests `{ClassName}Test`.
- Mirror production packages under `src/test/java`.
- Keep unit/integration tests separated according to the project structure.
- Use one level of `@Nested`, preferably by public operation.
- Name tests after the condition and expected result.
- Use `@DisplayName` only when it adds clarity.

Prefer:

```java
throwsNotFoundExceptionWhenUserDoesNotExist()
```

over:

```java
testGetUser()
```

## Fixtures

Use `@BeforeEach` only for stable data shared by several tests.

Keep a scenario-specific setup inside the test.

For setup shared only within one operation, place `@BeforeEach` inside its
`@Nested` class.

Rules:

- prefer deterministic IDs/data;
- avoid random values unless randomness is under test;
- use small fixture helpers/builders for repeated variants;
- do not hide important conditions inside large setup methods;
- do not build complex test-fixture frameworks unnecessarily.

## Assertions

Assert:

- returned values;
- exceptions;
- resulting state;
- persisted state;
- HTTP responses;
- emitted events/messages;
- required side effects.

Use `assertAll(...)` for several properties of one result.

Do not duplicate production calculations inside assertions. Prefer explicit
expected values derived from requirements.

## Mockito

Mock collaborators, not the object under test.

Do not mock DTOs, entities, collections, or simple value objects when they can
be constructed directly.

Rules:

- stub only what the current scenario needs;
- keep stubbing local unless shared by every test in scope;
- prefer strict stubbing;
- do not use `lenient()` to hide unnecessary stubs;
- prefer result/state assertions over interaction verification.

Use `verify(...)` only when the interaction itself is contractual, e.g.:

```java
verify(repository).

save(user);

verify(eventPublisher).

publish(event);

verify(emailSender).

send(message);

verify(repository, never()).

delete(any());
```

Avoid routine `verifyNoMoreInteractions(...)`, `InOrder`, static mocking, or
constructor mocking unless behavior genuinely requires them.

Use `ArgumentCaptor` only when passed data is part of the observable behavior.

## Spring Bean Mocks

Use Mockito `@Mock` for unit tests.

When replacing beans inside a Spring test context, use:

```java
@MockitoBean
@MockitoSpyBean
```

Do not replace real components unnecessarily in integration tests.

## Parameterized Tests

Use `@ParameterizedTest` when several inputs represent the same behavioral rule.

Good candidates:

- validation boundaries;
- equivalent invalid inputs;
- enum variants;
- parsers;
- numerical boundaries.

Do not combine unrelated scenarios merely to reduce the test count.

## HTTP and Security Tests

Do not unit-test thin controllers just to verify delegation.

Use `@WebMvcTest` for:

- status codes;
- validation;
- JSON binding;
- headers;
- authentication/authorization;
- exception mapping;
- API-version behavior.

Security-sensitive behavior must have automated tests.

Cover relevant cases such as:

```text
unauthenticated
authenticated
insufficient authority
correct authority
tenant owns resource
cross-tenant access denied
```

Use Spring Security test support and realistic principals where needed.

Do not disable security filters in tests intended to verify security.

Test custom JWT parsing, filters, token lifecycle, session revocation, and
security rules separately.

## Persistence Tests

Do not mock repositories when testing:

- Specifications;
- JPQL/native SQL;
- entity relationships;
- constraints;
- transactions;
- locking;
- database-specific behavior.

Use `@DataJpaTest`.

Flush explicitly when a constraint is enforced only on flush/commit.

Tenant-aware queries must verify both:

```text
expected tenant data is returned
other tenant data is excluded
```

Treat tenant isolation as a security concern.

## Testcontainers

Use the production database engine when behavior depends on database-specific
semantics such as:

- MySQL SQL;
- constraints/indexes;
- locking/isolation;
- JSON behavior;
- native queries;
- Flyway migrations.

Prefer Spring Boot Testcontainers service connections when available.

Do not use Testcontainers when a simpler test is enough.

## Spring Modulith

Maintain a module-verification test:

```java
ApplicationModules.of(SaasLogisticsSystemApplication .class)
        .

verify();
```

Use `@ApplicationModuleTest` for module-specific Spring behavior.

Prefer module tests over `@SpringBootTest` when only one module is relevant.

Do not include unrelated modules merely to make a test boot; investigate
excessive coupling instead.

Cross-module collaborators may use `@MockitoBean` when intentionally isolating a
module.

## Events and Async Behavior

For Modulith event flows, prefer `Scenario` or published-event testing where
appropriate.

Test:

```text
stimulus
-> expected event/state change
-> verification
```

Use deterministic synchronization or Awaitility for async behavior.

Do not use arbitrary:

```java
Thread.sleep(...)
```

Use bounded timeouts.

## Time-Dependent Behavior

For business-critical time logic, prefer an injectable `Clock` or equivalent.

Examples:

- JWT/session expiration;
- retry windows;
- shipment scheduling;
- billing/subscription periods.

Use fixed time in tests.

Do not overengineer trivial presentation-only time values.

## External Services

Unit tests must not call real external services.

Mock application-owned clients for:

- email;
- shipment providers;
- AWS;
- HTTP APIs;
- webhook integrations.

Test meaningful success/failure behavior, malformed payloads, retries owned by
the application, and idempotency where relevant.

Use integration/contract tests when mocking becomes too complex or the external
contract itself matters.

## Regression Tests

For meaningful bugs:

1. reproduce with a failing automated test when practical;
2. confirm the failure is for the expected reason;
3. fix production code;
4. confirm the test passes;
5. keep it as a regression test.

Do not rely only on manual verification for fixed bugs.

## Test Independence

Every test must run independently.

Do not depend on:

- execution order;
- state from another test;
- existing database contents;
- external network availability;
- uncontrolled timing.

Do not use test ordering to compensate for shared mutable state.

## Manual vs. Automated Testing

Postman is useful for exploratory and development-time testing.

When Postman discovers an important:

- bug;
- security issue;
- business rule;
- edge case;

add an automated test at the lowest appropriate level.

Do not automate every exploratory request.

## Coverage

- Treat JaCoCo as a diagnostic tool, not a target.
- Read the coverage report of the module to identify missing scenarios, not to
  justify tests that do not protect meaningful behavior.
- Location: target/site/jacoco

For uncovered code:

1. identify the behavior represented;
2. decide whether it matters;
3. add the smallest meaningful test if a scenario is missing;
4. exercise branches through public behavior.

Do not expose private methods, duplicate production logic, or invent assertions
solely for coverage.

Prioritize:

- security;
- tenant isolation;
- domain invariants;
- data modification;
- important branches;
- failure handling;
- authentication/session logic;
- shipment state transitions;
- webhook processing;
- idempotency;
- event-driven workflows.

## Review Checklist

Before accepting an AI-generated test, confirm:

- expected behavior is established;
- the test can fail for a meaningful regression;
- behavior, not implementation structure, is tested;
- mocks represent real collaborators;
- unnecessary stubbing is absent;
- interaction verification is justified;
- security/tenant boundaries are considered;
- questionable behavior is not accidentally preserved;
- the test remains understandable without reading production code line by line.

Prefer fewer strong behavioral tests over many brittle coverage-oriented tests.