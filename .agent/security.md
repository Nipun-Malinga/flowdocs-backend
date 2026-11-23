# Security Conventions

## Scope

The application uses Spring Boot 4.x, Spring Security 7, JWT access tokens, and
rotating refresh tokens.

Shared security logic is located under:

`src/main/java/com/example/saaslogisticssystem/shared/security`

Before modifying authentication, authorization, tokens, sessions, filters, or
security configuration:

- Read the relevant security flow completely.
- Inspect related services, repositories, controllers, persistence, and tests.
- Preserve the existing security model unless the task explicitly requires
  changing it.
- Prefer existing Spring Security mechanisms and project conventions over
  custom security infrastructure.

Do not infer authorization requirements from endpoint names or URL structure.

## Security Invariants

- Never weaken authentication or authorization to make a request or test pass.
- Apply the least privilege when changing roles, authorities, or access rules.
- Derive identity, roles, and authorization decisions from a server-trusted
  state.
- Do not trust client-provided user, role, tenant, or authorization information
  without server-side validation.
- Do not expose credentials, tokens, token hashes, signing keys, or sensitive
  authentication details through logs, responses, or exceptions.
- Keep secrets and signing keys outside source code.
- Do not introduce custom cryptography when an established framework mechanism
  already provides the required behavior.

## Spring Security Configuration

- Inspect the existing `SecurityFilterChain` before changing authentication,
  authorization, CSRF, CORS, exception handling, or session behavior.
- Preserve filter ordering unless the task explicitly requires changing it and
  the consequences are understood.
- Do not add duplicate or overlapping authentication mechanisms.
- Do not disable security protections merely to resolve an access problem.
- Preserve the existing stateless authentication model unless the requested
  change explicitly requires otherwise.
- Do not change `SecurityContext` persistence or propagation behavior without
  inspecting how the existing authentication flow depends on it.

## JWT Access Tokens

- Keep access and refresh tokens logically distinct.
- Never accept a refresh token where an access token is required, or vice versa.
- Validate token integrity and all security-relevant claims required by the
  existing token contract before trusting token contents.
- Do not weaken signature or expiration validation.
- Preserve existing issuer, audience, subject, token-type, or other claim
  validation when configured.
- Never log or persist raw access tokens unless the existing design explicitly
  requires persistence.

Revoking a user session or refresh token does not by itself invalidate an
already-issued stateless access token.

Do not introduce access-token persistence, blacklists, or per-request database
lookups unless the task explicitly requires different revocation semantics.

## User Sessions

Authentication sessions are persisted in `user_sessions`.

A session contains:

- a stable session ID;
- the owning user;
- client IP address and user agent;
- the hash of the currently valid refresh token;
- creation, expiration, and optional revocation timestamps.

Treat the persisted session as the server-side authority for refresh-token
validity.

### Session Rules

- A session belongs to exactly one user.
- Revoked or expired sessions must not be refreshed.
- Refresh tokens must not remain valid beyond their session expiration.
- Store only refresh-token hashes; never persist raw refresh tokens.
- Do not expose refresh-token hashes through logs or API responses.
- Refreshing an existing session must not create a new login session unless the
  requested behavior explicitly requires it.
- Login/session creation and refresh-token rotation are separate operations.

## Refresh Token Rotation

A session stores only its currently valid refresh-token hash.

During a successful refresh:

1. Validate the presented refresh token.
2. Resolve the corresponding session.
3. Reject missing, revoked, or expired sessions.
4. Verify that the presented token matches the session's current refresh-token
   hash.
5. Generate the replacement refresh token.
6. Replace the stored refresh-token hash for the same session.
7. Return replacement credentials only after the rotation state has been
   successfully persisted.

Rotation must ensure that the same refresh token cannot be successfully consumed
more than once.

- Do not leave both the previous and replacement refresh tokens valid.
- Perform validation and rotation within an appropriate transaction boundary.
- Account for concurrent refresh attempts.
- Preserve any existing locking, compare-and-update, or other concurrency
  mechanism.
- A failed rotation must not leave a partially updated session state.

## Refresh Token Reuse

Do not assume refresh-token rotation automatically provides complete reuse
detection.

Because only the current refresh-token hash is stored, inspect how the
application resolves a session from a refresh token before modifying reuse
handling.

If an old rotated token can still be associated with its session, a mismatch
against the current stored hash may indicate reuse.

If the existing design cannot associate an old token with its original session,
report that limitation rather than claiming reuse detection is provided.

Preserve any existing reuse-detection or compromised-session handling.

Do not introduce refresh-token history, token-family persistence, or additional
state unless required by the requested behavior.

## Session Revocation

- Revocation must prevent all future refresh operations for the session.
- Preserve revoked session records when that is the existing persistence model.
- Do not treat deletion and revocation as equivalent unless the task explicitly
  changes that behavior.
- Logout or session revocation must invalidate the server-side state used for
  future refreshes.
- Do not claim that session revocation immediately invalidates previously issued
  stateless access tokens.

## Authorization and Tenant Isolation

- Follow the existing `@PreAuthorize`, request authorization, and role
  conventions.
- Do not broaden authorization rules unless explicitly required.
- Preserve platform-admin and tenant-level authorization boundaries.
- Treat authentication and authorization as separate concerns.

When tenant context participates in authorization:

- Do not treat possession of a tenant identifier as proof of tenant access.
- Validate access using an authenticated, server-trusted state.
- Do not allow client-provided tenant identifiers to override authorization
  boundaries.

## Passwords and Credentials

- Use the configured Spring Security `PasswordEncoder`.
- Never store or compare plaintext passwords.
- Do not manually implement password hashing or verification when the configured
  encoder provides the required behavior.
- Do not expose password hashes, credentials, secrets, or token contents.

## Authentication Failures

Preserve the existing authentication and access-denied handling conventions.

- Missing or invalid authentication should remain distinct from insufficient
  authorization.
- Do not expose unnecessary validation or authentication internals in error
  responses.
- Preserve existing externally visible security error contracts unless the task
  explicitly changes them.

## Security Change Workflow

Before implementing a security change:

1. Trace the existing request, authentication, or token flow end to end.
2. Identify the security behavior the change affects.
3. Inspect relevant session, token, authorization, transaction, and concurrency
   boundaries.
4. Consider expiration, revocation, replay, and failure paths when applicable.
5. Make the smallest change that satisfies the requirement.
6. Add or update relevant tests.

Do not perform unrelated security refactoring as part of a feature or bug fix.

## Validation

Validate only the security scenarios relevant to the change, including where
applicable:

- valid authentication;
- missing or malformed credentials;
- expired or invalid tokens;
- insufficient authority;
- revoked or expired sessions;
- refresh-token rotation;
- concurrent or repeated refresh attempts;
- tenant-boundary enforcement;
- logout and session revocation.

Follow `.agent/testing.md` for test structure and conventions.

Before completion, verify that:

- no endpoint became unintentionally public;
- authorization was not unintentionally broadened;
- token validation was not weakened;
- refresh-token rotation remains single-use and concurrency-safe;
- secrets, tokens, and hashes are not exposed;
- security filter ordering remains intentional;
- relevant security tests pass.