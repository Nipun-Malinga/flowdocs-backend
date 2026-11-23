# Logging

The application uses **SLF4J with Log4j2**.

## Rules

- Use `org.slf4j.Logger` and `LoggerFactory`.
- Declare:
  `private static final Logger log = LoggerFactory.getLogger(ClassName.class);`
- Do not use Lombok `@Slf4j`.
- Use parameterized logging: `log.info("Shipment created: shipmentId={}", shipmentId)`.
- Never concatenate strings in log statements.
- Never use `printStackTrace()`.
- Do not log secrets, tokens, passwords, credentials, or sensitive/PII payloads.
- Prefer stable identifiers such as `tenantId`, `userId`, `shipmentId`, `eventId`, or
  `sessionId`.
- Log an event at the layer that owns it. Do not repeat the same event across controller,
  service, repository, and event-handler layers.
- Do not log every method call, branch, CRUD operation, or loop item.
- Do not add logging solely to make a class appear "fully logged."

## Log Levels

- `TRACE` — very detailed diagnostic information; rarely use.
- `DEBUG` — developer diagnostics, internal state, decisions, and execution details.
- `INFO` — significant successful business or application events.
- `WARN` — abnormal but recoverable conditions requiring operator awareness.
- `ERROR` — unexpected failures requiring investigation.

Routine validation failures and expected client errors are not `ERROR`.

## Layer Conventions

### Controllers

Controllers represent the HTTP boundary.

Log only significant API-level information when it is not already covered by centralized
request/access logging.

Prefer:

`DEBUG` for request-specific diagnostic information.

Example:

```java
log.debug("Shipment request received: tenantId={}, shipmentId={}",
          tenantId, shipmentId);
```

Do not log request/response bodies unless explicitly required and verified safe.

Do not log business success again if the service already logs the corresponding business
event.

### Services

Services own business operations and business outcomes.

Use `INFO` for meaningful state changes:

```java
log.info("Shipment created: tenantId={}, shipmentId={}",
         tenantId, shipmentId);

log.

info("User password changed: userId={}",userId);
```

Use `DEBUG` for internal decisions or diagnostic state:

```java
log.debug("Skipping shipment refresh: shipmentId={}, reason={}",
          shipmentId, reason);
```

Avoid logging ordinary reads unless operationally useful.

### Event Publishers and Handlers

Use consistent event terminology.

Publishing:

```java
log.debug("Publishing event: eventType={}, shipmentId={}",
          event.getClass().

getSimpleName(),shipmentId);
```

Successful processing of an operationally significant event:

```java
log.info("Event processed: eventType={}, shipmentId={}",
         event.getClass().

getSimpleName(),shipmentId);
```

Recoverable event-processing problem:

```java
log.warn("Event processing deferred: eventType={}, shipmentId={}, reason={}",
         eventType, shipmentId, reason);
```

Unexpected processing failure:

```java
log.error("Event processing failed: eventType={}, shipmentId={}",
          eventType, shipmentId, exception);
```

Do not log both publication and successful consumption at `INFO` unless both are
independently operationally important.

## Exceptions

Log exceptions where they are **handled**, not at every layer they pass through.

For unexpected failures, preserve the stack trace:

```java
log.error("Failed to process shipment: shipmentId={}",shipmentId, exception);
```

Do not log an exception and immediately rethrow it if a higher-level global exception
handler logs the same failure.

Do not modify the business logic for the sake of logging.

Expected business exceptions should normally be logged at `DEBUG` or `WARN`, depending on
operational significance.

## Message Style

Use short, consistent messages:

```text
Shipment created: tenantId={}, shipmentId={}
Shipment archived: tenantId={}, shipmentId={}
Event processed: eventType={}, shipmentId={}
Authentication failed: userId={}, reason={}
External API request failed: provider={}, status={}
```

Use:

`<subject> <action/result>: key={}, key={}`

Do not use inconsistent decorative prefixes such as:

```text
[SERVICE]
[CONTROLLER]
*** ERROR ***
>>> Shipment
```

The logger/class name in the Log4j2 output identifies the source layer.

## Configuration

Application Log4j2 configuration belongs in:

`src/main/resources/log4j2-spring.xml`

Inspect the existing dependencies and configuration before modifying the logging stack.