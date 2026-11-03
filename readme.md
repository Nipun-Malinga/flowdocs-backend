# Document Management System (DMS)

Backend service for managing documents, branches, versions, permissions, and real‑time collaboration.

Built with Spring Boot, secured by Spring Security (JWT), backed by MySQL, cached with Redis, containerized with Docker,
and supporting real‑time updates over WebSockets.

---

## Overview

- Documents with branching and version history
- Permission model with read/write access checks
- Real‑time user presence and updates over STOMP/WebSockets
- Flyway database migrations
- OpenAPI/Swagger UI
- Caching and basic rate limiting

---

## Tech Stack

- Language/runtime: Java 24
- Frameworks: Spring Boot 3.5.x (Web, Data JPA, Security, WebSocket, Actuator)
- Database: MySQL 8
- Cache: Redis
- Migrations: Flyway
- Auth: JWT (jjwt)
- Mapping: MapStruct
- API Docs: springdoc-openapi
- Resilience: resilience4j (rate limiter)
- Build/PM: Maven (mvnw wrapper)
- Containers: Docker & Docker Compose
- Tests: JUnit 5, Spring Boot Test, Mockito

---

## ER Diagram

![ER Diagram](/resources/er.png)

## Project Structure

```
src/main/java/com/nipun/system
├── document/
│   ├── base/        # Core document model, CRUD, repository
│   ├── branch/      # Branching workflow and diffs
│   ├── version/     # Version history
│   ├── diff/        # Text diff utilities
│   ├── permission/  # Access control and permission rules
│   └── ...
├── shared/
│   ├── config/      # Security, Redis, WebSockets, OpenAPI
│   ├── exceptions/  # Global exception handlers
│   └── utils/       # Common utilities
└── user/websocket   # Presence, listeners, services

src/main/resources
├── application.yml       # Shared Spring configuration
├── application-dev.yml   # Development datasource, JPA, and Compose settings
├── application-prod.yml  # Production datasource, JPA, and Compose settings
└── db/migration          # Flyway migrations

docker
├── compose.yml       # Shared services, networks, and volumes
├── compose.dev.yml   # Development overrides and optional server container
├── compose.prod.yml  # Production overrides and isolated project
├── Dockerfile.dev    # Maven wrapper, source mount, and remote debugging
└── Dockerfile.prod   # Cached Maven build and layered, non-root JRE image

taskfile.yml          # Docker Compose tasks
```

---

## Requirements

- Docker with BuildKit & Docker Compose 2.32+ (for source watch/restart)
- Task (go-task) for the commands below
- JDK 24+
- Maven 3.9+ (or use `./mvnw`)

Containers use Eclipse Temurin 25; Maven still compiles for Java 24 as configured in `pom.xml`.
Container startup and image packaging skip test compilation and execution. Run tests separately
with `./mvnw test` before releasing.

---

## Setup and Run

There are two common workflows: all-in-Docker, or local app with Dockerized services.

Copy `.env.example` to `.env` and fill in the required values before starting development services.

### A. Run everything via Docker Compose

1) Start services and app

```bash
task dev:up
```

This will:

- Build and run the server container (port 8080 → host 8080)
- Start MySQL 8 (exposed as host 3307 → container 3306)
- Start Redis 8.2.1 (6379)

Spring profile: `dev` (see `SPRING_PROFILES_ACTIVE` in `docker/compose.dev.yml`).
All published development ports bind to `127.0.0.1`. Attach a Java debugger to `localhost:5005`.
The source tree is mounted at `/workspace`; named volumes cache Maven downloads and container
build output separately from the host's `target` directory. The first startup downloads dependencies.

For automatic restart and recompilation when files under `src/main` change:

```bash
task dev:up:watch
```

Use `task dev:watch` to watch an already running server. After changing `pom.xml` or `.mvn`,
restart with `task dev:restart` so Maven picks up the changes.

2) Stop

```bash
task dev:down
```

Use `task dev:delete` to stop development services and delete data, Maven cache, and build volumes.

### B. Run app locally with Dockerized MySQL/Redis

1) Start infra only

```bash
docker compose --env-file .env -f docker/compose.yml -f docker/compose.dev.yml up -d
```

2) Export environment for local run

```bash
export MYSQL_HOST=localhost
export MYSQL_PORT=3307
export REDIS_HOST=localhost
export REDIS_PORT=6379
# Also export: MYSQL_DATABASE, MYSQL_USER, MYSQL_PASSWORD, JWT_SECRET_KEY, ... (see Env Vars below)
```

3) Run the app

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

The `dev` profile can also start MySQL and Redis through Spring Boot's Docker Compose integration.
The server belongs to the optional `container` Compose profile, which Task enables for the
all-in-Docker workflow. Without that profile, Compose starts only infrastructure.

### Build a jar and run

```bash
./mvnw clean package
java -jar target/document-management-system-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

Set the required production environment variables before running the jar directly.

### Production (example)

- Dockerfile: `docker/Dockerfile.prod` (cached Maven build, Spring Boot layers, and non-root runtime)
- Compose: `docker/compose.yml` with `docker/compose.prod.yml`
- Environment: copy `.env.prod.example` to `.env.prod` and fill in the production values
- Set a nonempty `REDIS_PASSWORD`; Compose requires it and configures both Redis and Spring Boot
- MySQL and Redis stay on the Docker network without published production ports
- The API binds to `127.0.0.1:8080`; place a reverse proxy with HTTPS in front of it

Example (adjust to your registry and env):

```bash
task prod:build
task prod:up
```

Stop production services with `task prod:down`. Use `task --list` to see all tasks.

Development uses the existing `document-management-system` Compose project and data volumes.
Production uses `document-management-system-prod` with its own networks and volumes. Existing
production data stored under the old shared project must be backed up and migrated before switching.
Both server containers publish host port 8080, so run one server environment at a time on the same host.

Task explicitly loads `.env` or `.env.prod` for Compose interpolation. When running production Compose
directly, use `docker compose --env-file .env.prod -f docker/compose.yml -f docker/compose.prod.yml`.
Validate with `task dev:config` or `task prod:config`, inspect status with `task dev:ps` or
`task prod:ps`, and follow server output with `task dev:logs` or `task prod:logs`.

Development memory limits total 4352 MiB including the server. Production limits total 2816 MiB.
The development Maven JVM is capped at 512 MiB and the application heap at 1536 MiB; the production
JVM heap uses at most 60% of its 1024 MiB container limit.

### Spring Profiles

Shared settings stay in `application.yml`; Spring loads `application-dev.yml` or `application-prod.yml`
when the corresponding profile is active.

- `dev`: local MySQL defaults to `localhost:3307`, SQL logging is enabled, and Spring Boot manages development infrastructure.
- `prod`: MySQL uses `MYSQL_HOST` and `MYSQL_PORT`, SQL logging is disabled, and infrastructure is managed through Task.

Select a profile with `SPRING_PROFILES_ACTIVE=dev` or `SPRING_PROFILES_ACTIVE=prod`,
`-Dspring-boot.run.profiles=dev` when using Maven, or `--spring.profiles.active=prod` when running a jar.
The Docker Compose overrides already select the appropriate profile and container hostnames.

---

## Environment Variables

Defined/used in `src/main/resources/application*.yml` and compose files:

| Variable                       | Required | Notes                                                    |
|--------------------------------|----------|----------------------------------------------------------|
| `MYSQL_HOST`                   | yes      | e.g., `mysql` (inside Docker) or `localhost` (local run) |
| `MYSQL_PORT`                   | yes      | 3306 in container; 3307 on host via compose mapping      |
| `MYSQL_DATABASE`               | yes      | Database name                                            |
| `MYSQL_USER`                   | yes      | Application DB user                                      |
| `MYSQL_PASSWORD`               | yes      | Application DB password                                  |
| `MYSQL_ROOT_PASSWORD`          | optional | Used by MySQL container initialization                   |
| `REDIS_HOST`                   | optional | Defaults to `localhost`; set to `redis` inside Docker    |
| `REDIS_PORT`                   | optional | Defaults to `6379`                                       |
| `REDIS_PASSWORD`               | prod     | Required in production for Redis authentication          |
| `JWT_SECRET_KEY`               | yes      | Secret for signing JWTs                                  |
| `JWT_ACCESS_TOKEN_EXPIRATION`  | yes      | Seconds, e.g., `900` for 15 minutes                       |
| `JWT_REFRESH_TOKEN_EXPIRATION` | yes      | Seconds, e.g., `604800` for 7 days                        |
| `JWT_REFRESH_COOKIE_SECURE`    | optional | Defaults to `false` in dev, `true` otherwise; use `true` for HTTPS |
| `CLIENT_URL`                   | optional | Frontend origin for CORS                                 |
| `AZURE_BLOB_SERVICE_ENDPOINT`  | optional | Azure Blob endpoint                                      |
| `AZURE_BLOB_SERVICE_SAS_TOKEN` | optional | Azure Blob SAS token                                     |
| `AZURE_BLOB_SERVICE_CONTAINER` | optional | Azure container name                                     |

---

Refresh access tokens with `POST /api/auth/refresh` using the `refreshToken` cookie issued by a fresh
login. An access token in the Authorization header does not replace this cookie. Browser clients
calling the API from another origin must use `credentials: "include"` (fetch) or
`withCredentials: true` (Axios) for both login and refresh. The `dev` profile supports cookies over
local HTTP; production uses secure cookies and requires HTTPS. Tokens issued before the signed
`token_type` claim was introduced require logging in again. Refresh returns a JSON `error` with
status 401 when its cookie is missing or its token is invalid or expired.

---

## WebSockets

- STOMP over WebSocket
- Handshake endpoint (from `WebSocketConfig`):

```
/gs-guide-websocket
```

- Broker destinations enabled: `/document`, `/queue/`, `/user/`
- Application destination prefix: `/app`

Examples:

- Subscribe: `/document/{some-topic}` or `/user/{userId}/status`
- Send: `/app/{mapping}` (depends on controller mappings)

TODO: Document specific application destinations and message payloads.

---

## API and Docs

- [Postman collections and setup](postman/README.md): all 51 REST endpoints, grouped into three collections with a shared local environment.
- Swagger UI (springdoc):
    - `http://localhost:8080/swagger-ui/index.html`
    - OpenAPI JSON: `/v3/api-docs`
- Actuator (if enabled by profile/config): `/actuator`

---

## Database & Migrations

- Flyway runs on startup; place migrations under `src/main/resources/db/migration`
- DataSource configured via `MYSQL_*` variables

---

## Caching & Rate Limiting

- Redis connection is configured in `application.yml`
- Basic rate limiter configured via `resilience4j` (`resilience4j.ratelimiter.*`)

---

## Scripts and Useful Commands

- Start everything (dev): `task dev:up`
- Stop development: `task dev:down`
- Start only DB/Cache: `docker compose --env-file .env -f docker/compose.yml -f docker/compose.dev.yml up -d`
- Watch and restart the development server: `task dev:up:watch`
- Build and start production: `task prod:build`, then `task prod:up`
- Run app locally: `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`
- Run tests: `./mvnw test`
- Format package and run: `./mvnw clean package && java -jar target/document-management-system-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod`

---

## Testing

Run all tests:

```bash
./mvnw test
```

Run a single test:

```bash
./mvnw -Dtest=com.nipun.system.document.version.VersionServiceTest test
```

The project uses JUnit 5, Spring Boot Test, Mockito. No Testcontainers dependency is declared by default.

---

## License

This project is licensed under the Apache License, Version 2.0.  
See the [LICENSE](LICENSE) file for details.

---

## Notes

- Default server port: `8080`
- Default profile in Docker: `dev` (via `SPRING_PROFILES_ACTIVE`)
- MySQL host/port when running locally: `localhost:3307` (mapped from the container)
