# API Reliability

## Feature Overview

Sprint 8 standardizes API failure handling. The backend will produce one JSON error envelope from a centralized `@RestControllerAdvice`, and the frontend API clients will parse that envelope through one shared helper.

This document is the **source of truth** for the Sprint 8 error contract and implementation plan. Rules marked **MUST** are normative.

**Status:** Done. The backend envelope, frontend parser, automated tests, docs, and manual cases API-02 through API-08 are complete. Backend and frontend must ship together.  
**Roadmap:** [`docs/implementation-roadmap.md`](../implementation-roadmap.md)  
**Current error behavior:** [`docs/api/error-handling.md`](../api/error-handling.md)  
**Known limitation:** [`docs/known-issues-and-limitations.md`](../known-issues-and-limitations.md) (item 3)

Success payloads stay unchanged. This sprint changes error responses only.

## Sprint 8 Implementation Plan

Estimated duration: 2 weeks

### Phase 0 — Contract lock

| Task | Owner | Status |
|------|-------|--------|
| Document error contract and status mapping (this file) | Docs | Done |
| Agree JSON fields: `code`, `message`, `status`, `path`, `timestamp` | Backend + Frontend | Done |
| Agree typed exception taxonomy and HTTP status corrections | Backend | Done |
| Agree shared frontend parser behavior | Frontend | Done |

### Phase 1 — Server foundation

| Task | Owner | Status |
|------|-------|--------|
| Add `ApiErrorResponse` DTO and `ApiErrorCode` constants | Backend | Done |
| Add typed API exceptions | Backend | Done |
| Add `@RestControllerAdvice` global handler | Backend | Done |
| Map Spring validation, type-mismatch, missing-param, unreadable-body, and `ResponseStatusException` failures | Backend | Done |
| Add handler tests for envelope fields, content type, and generic 500 message | Backend | Done (`GlobalExceptionHandlerTest`) |

### Phase 2 — Throw-site migration

| Task | Owner | Status |
|------|-------|--------|
| Migrate `AuthorizationService` to unauthorized / forbidden exceptions | Backend | Done |
| Migrate conflict cases (duplicate report, appeal, reply, beta, already-deleted discussion) | Backend | Done |
| Migrate validation cases (grade range, image MIME/size, reply rules, appeal status) | Backend | Done |
| Migrate not-found cases (wall, problem, discussion, report, appeal, moderation, notification, account) | Backend | Done |
| Keep infrastructure failures on 500 unless the failure is a client mistake | Backend | Done |

### Phase 3 — Controllers and security paths

| Task | Owner | Status |
|------|-------|--------|
| Remove per-controller try/catch after throw sites are typed | Backend | Done |
| Convert logbook `offSetPlace <= 0` empty 400 into a validation envelope | Backend | Done |
| Align `FirebaseAuthFilter` invalid-token responses to the shared envelope | Backend | Done |
| Align Spring Security unauthenticated responses through an `AuthenticationEntryPoint` | Backend | Done |
| Keep CORS headers on error responses | Backend | Done |

### Phase 4 — Frontend parser alignment

| Task | Owner | Status |
|------|-------|--------|
| Add shared API error parser | Frontend | Done (`src/api/apiError.js`) |
| Replace local `readErrorDetail` / `response.text()` parsing in every `src/api/*` module | Frontend | Done |
| Keep thrown `Error.message` as the human-readable backend `message` | Frontend | Done |
| Leave GCS direct PUT failures as upload-status errors | Frontend | Done |

### Phase 5 — Quality and release

| Task | Owner | Status |
|------|-------|--------|
| Update MVC and integration tests for JSON errors and corrected statuses | Backend | Done |
| Add parser unit tests and update API module tests | Frontend | Done (`apiError.test.js`, reports/appeals/moderation/notifications tests) |
| Update API, architecture, testing, and known-issues docs for the backend changes | Docs | Done |
| Update frontend architecture and known-issues docs after Phase 4 | Docs | Done |
| Add/adjust manual cases API-02 through API-08 | QA/Docs | Done |
| Run manual cases API-02 through API-08 | QA | Done (local API, 2026-12-29) |

### Sprint 8 acceptance criteria

- [x] All API error responses use JSON with `code`, `message`, `status`, `path`, `timestamp`
- [x] Controllers no longer catch and remap exceptions locally
- [x] `@RestControllerAdvice` is the single mapping point for MVC errors
- [x] Invalid/expired Firebase tokens and missing Spring Security auth use the same envelope
- [x] `@Valid` and type-mismatch failures use the same envelope with status 400
- [x] Unauthenticated calls return 401; authenticated but unauthorized calls return 403
- [x] Missing resources return 404; duplicate report/appeal/reply return 409
- [x] 500 responses use a generic client message and do not leak internals
- [x] Frontend API modules parse the envelope through one shared helper
- [x] Success payloads and happy-path status codes are unchanged
- [x] Backend and frontend automated tests cover the new error contract
- [x] API, architecture, testing, and known-issues docs match the shipped behavior

### Explicitly out of scope

- Success-payload changes, including adding `readAt` to `GET /api/notification/all`
- Cursor pagination (Sprint 9)
- New UI error pages or a global toast framework
- Retry / circuit-breaker infrastructure
- Changing role or permission rules themselves
- GCS after-commit delete, profile images, and text search

## Current State

**Backend:** services throw typed exceptions, `GlobalExceptionHandler` maps them, and the security chain writes the same envelope through `ApiErrorResponseWriter`. See [`docs/api/error-handling.md`](../api/error-handling.md).

**Frontend:** `v-beta/src/api/apiError.js` parses the envelope. Backend `src/api/*` modules and `src/lib/accountSession.js` use that helper. GCS direct `PUT` failures stay upload-status errors.

**Open backend follow-ups:**

- `GET /api/account` and `DELETE /api/account/deletion` return 404 when the signed-in caller has no account row, while other endpoints return 401

## Before Sprint 8

This section records the behavior the sprint replaced. The backend had no global handler and no typed API exceptions. Almost every service threw `RuntimeException`, and controllers caught those failures and returned the exception message as plain text.

| Situation | Previous status |
|---|---|
| Most `RuntimeException`s, including missing auth and permission failures | 404 |
| Wall/problem writes, image metadata save | 400 |
| `GET /api/notification/short` lookup failure | 401 |
| `GET /api/notification/all` and `PATCH /api/notification/short` | 404 |
| Reply / image validation `IllegalArgumentException` | 400 |
| Unhandled `Exception` | 500 |
| Invalid Firebase token in `FirebaseAuthFilter` | 401 with `{"error":"..."}` |
| `POST /api/accounts/session` missing auth | `ResponseStatusException` 401 |
| `@Valid` failures | Spring default JSON |
| `GET /api/moderate/logbook?offSetPlace<=0` | 400 with empty body |
| Invalid grade range on `/api/search` | 404 |

Frontend parsing is split across modules. Some throw only the status, some read `response.text()`, and `reports`, `appeals`, `moderation`, and `notifications` each keep a local `readErrorDetail`.

Gaps this sprint set out to close:

- No shared JSON error envelope
- Permission failures looked like 404/400
- Duplicate report/appeal looked like 404
- Invalid grade range was documented as 400 in some places and returned as 404 by the controller
- Clients could not rely on one error shape

## Error Payload Contract

Every error response, including filter and security 401s, **MUST** use:

```json
{
  "code": "NOT_FOUND",
  "message": "Report not found",
  "status": 404,
  "path": "/api/report/reports",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

### Field rules

| Field | Rule |
|---|---|
| `code` | **MUST** be a stable machine string from the code list below |
| `message` | **MUST** be client-safe text. Keep current user-facing messages where they still make sense |
| `status` | **MUST** equal the numeric HTTP status of the response |
| `path` | **MUST** be the request URI without the query string |
| `timestamp` | **MUST** be UTC ISO-8601 |

Additional rules:

- Error responses **MUST** use `Content-Type: application/json`
- 500 responses **MUST** use a generic message such as `An unexpected error occurred`
- The server **MUST** log the real exception for 500s
- `message` **MUST NOT** include stack traces, SQL, or token details
- Success responses **MUST** keep their current payloads and happy-path status codes

This sprint uses the custom envelope above. RFC 7807 `ProblemDetail` is available in Spring Boot 3.4, but the planned contract is the five-field shape listed in the roadmap.

### Error codes

| `code` | HTTP status | When to use |
|---|---|---|
| `VALIDATION_ERROR` | 400 | Bean validation, type mismatch, missing param, unreadable body, illegal argument, business-rule validation |
| `UNAUTHORIZED` | 401 | Missing/invalid auth, invalid/expired Firebase token, authenticated account missing |
| `FORBIDDEN` | 403 | Authenticated caller lacks the required action or ownership |
| `NOT_FOUND` | 404 | Referenced domain resource does not exist, or the URL matches no endpoint |
| `METHOD_NOT_ALLOWED` | 405 | The endpoint does not accept this HTTP method |
| `CONFLICT` | 409 | Duplicate report, duplicate appeal, duplicate reply, duplicate beta, already-deleted discussion |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | The request `Content-Type` is not supported by the endpoint |
| `INTERNAL_ERROR` | 500 | Unhandled exceptions and infrastructure failures |

`METHOD_NOT_ALLOWED` and `UNSUPPORTED_MEDIA_TYPE` were added after Phase 3, when unsupported methods and content types were found to return 500.

### Example payloads

**400 Validation**

```json
{
  "code": "VALIDATION_ERROR",
  "message": "The lower grade range cannot be higher than the upper grade.",
  "status": 400,
  "path": "/api/search/1",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

**401 Unauthorized**

```json
{
  "code": "UNAUTHORIZED",
  "message": "Invalid or expired Firebase token",
  "status": 401,
  "path": "/api/account",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

**403 Forbidden**

```json
{
  "code": "FORBIDDEN",
  "message": "Role CLIMBER is not allowed to perform action VIEW_ACCOUNTS",
  "status": 403,
  "path": "/api/accounts",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

**404 Not Found**

```json
{
  "code": "NOT_FOUND",
  "message": "Report not found",
  "status": 404,
  "path": "/api/report/reports",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

**409 Conflict**

```json
{
  "code": "CONFLICT",
  "message": "Report already exists",
  "status": 409,
  "path": "/api/report/create",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

**500 Internal Error**

```json
{
  "code": "INTERNAL_ERROR",
  "message": "An unexpected error occurred",
  "status": 500,
  "path": "/api/home/wall-sections",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

## Exception Mapping Strategy

Services **MUST** throw typed exceptions. The handler **MUST NOT** classify errors by exception message text.

Suggested types under `app.VBeta.api.error`:

| Exception | HTTP | `code` |
|---|---|---|
| `BadRequestException` | 400 | `VALIDATION_ERROR` |
| `UnauthorizedException` | 401 | `UNAUTHORIZED` |
| `ForbiddenException` | 403 | `FORBIDDEN` |
| `NotFoundException` | 404 | `NOT_FOUND` |
| `ConflictException` | 409 | `CONFLICT` |

The global handler **MUST** also map:

- `IllegalArgumentException` → 400 `VALIDATION_ERROR`
- `MethodArgumentNotValidException` → 400 `VALIDATION_ERROR`
- `ConstraintViolationException` → 400 `VALIDATION_ERROR`
- `MethodArgumentTypeMismatchException` → 400 `VALIDATION_ERROR`
- `MissingServletRequestParameterException` → 400 `VALIDATION_ERROR`
- `HttpMessageNotReadableException` → 400 `VALIDATION_ERROR`
- `ResponseStatusException` → envelope using that exception's status and reason
- `NoHandlerFoundException`, `NoResourceFoundException` → 404 `NOT_FOUND`
- `HttpRequestMethodNotSupportedException` → 405 `METHOD_NOT_ALLOWED`
- `HttpMediaTypeNotSupportedException` → 415 `UNSUPPORTED_MEDIA_TYPE`
- Any remaining `Exception` → 500 `INTERNAL_ERROR`

Suggested files:

- `server/src/main/java/app/VBeta/api/dto/error/ApiErrorResponse.java`
- `server/src/main/java/app/VBeta/api/error/ApiErrorCode.java`
- `server/src/main/java/app/VBeta/api/error/*Exception.java`
- `server/src/main/java/app/VBeta/config/GlobalExceptionHandler.java`

## HTTP Status Corrections

Status correction is in scope because typed exceptions are required for a useful `code`, and permission failures currently collapse into 404/400.

| Situation | Target status |
|---|---|
| Missing/invalid auth context | 401 |
| Authenticated but not allowed | 403 |
| Missing domain resource | 404 |
| Duplicate report/appeal, duplicate reply, already-deleted discussion | 409 |
| Invalid grade range, image MIME/size, blank business fields | 400 |
| Notification account lookup failure on `/short`, `/all`, and mark-read | 401 |
| Wall/problem write for a missing resource | 404 |
| Unhandled / infrastructure failure | 500 |

Keep current messages unless they are empty or leak internals.

## Controller and Security Work

Controllers **MUST** become thin: request mapping, validation, and delegation. After throw sites are typed, these controllers **MUST** stop catching and remapping exceptions:

- `WallSectionController`
- `ProblemDiscussionController`
- `ProblemDiscoveryController`
- `SocialMediaController`
- `AccountController`
- `CurrentAccountController`
- `ContentReportController`
- `ModerationController`
- `EvenNotificationController`

`HealthController` and `MetaController` currently have no local catch blocks. They still **MUST** produce the shared envelope if they fail through the global handler.

Non-MVC paths **MUST** write the same envelope:

- `FirebaseAuthFilter` for invalid/expired tokens
- Spring Security `AuthenticationEntryPoint` for missing authentication

`POST /api/accounts/session` missing-auth handling **MUST** emit the shared envelope. Replacing `ResponseStatusException` with `UnauthorizedException` is acceptable if that keeps one mapping path.

`GET /api/moderate/logbook` with `offSetPlace <= 0` **MUST** return a 400 envelope rather than an empty body.

Implementation order **MUST** migrate throw sites before removing controller catches. Removing catches first would turn current 404s into 500s.

## Frontend Parsing Alignment

Add one shared parser, for example `v-beta/src/api/apiError.js`.

The parser **MUST**:

1. Read the new envelope and return `message`
2. Fall back to legacy `{"error":"..."}` or plain text
3. Fall back to a caller-supplied default if the body is empty
4. Cap displayed text consistently with current helpers (200 characters)

Every backend `fetch` error path in these modules **MUST** use the shared parser:

- `account.js`
- `accounts.js`
- `promoteOrDemote.js`
- `wallSections.js`
- `socialImage.js`
- `comments.js`
- `discussionContent.js`
- `solutionBeta.js`
- `reports.js`
- `moderation.js`
- `appeals.js`
- `notifications.js`

Thrown `Error.message` **MUST** remain the human-readable backend `message` so page toasts and existing page tests keep working. Modules that currently throw only `Failed to fetch: 500` **SHOULD** include the parsed message when present.

GCS direct `PUT` failures may stay as upload-status errors. Those responses do not come from this API envelope.

Backend and frontend **MUST** ship in the same release. The API may switch from plain text to JSON in one cut because the client parser ships with it. The parser still reads legacy shapes so older mocks or non-API hops remain readable.

## Test Plan

### Backend

- Handler tests for the five envelope fields, `application/json`, and generic 500 text
- MVC tests updated from `content().string("...")` and old 404-for-permission assertions
- Integration tests updated for invalid grade range, duplicates, and authorization statuses
- Representative coverage: validation 400, auth 401, forbidden 403, missing 404, duplicate 409, generic 500

`@WebMvcTest` should load `@RestControllerAdvice`. If a slice does not, import the handler in that test.

### Frontend

- Parser unit tests for envelope, legacy `{error}`, plain text, empty body, and invalid JSON
- Update `reports.test.js`, `appeals.test.js`, `moderation.test.js`, and `notifications.test.js` to mock the JSON envelope

### Manual cases

| ID | Check |
|---|---|
| API-02 | Invalid token returns the shared envelope |
| API-03 | Missing resource returns JSON 404 envelope |
| API-04 | Climber hitting an admin route returns JSON 403 |
| API-05 | Duplicate report/appeal returns JSON 409 |
| API-06 | Invalid payload returns JSON 400 with the five fields |
| API-07 | Unknown URL returns 404, wrong method returns 405, wrong content type returns 415 |
| API-08 | A user who deleted their own post can still reply on that problem |

## Docs to Update

Update these in the same sprint as implementation:

- `docs/api/error-handling.md` (new source of truth after ship)
- `docs/api/endpoints.md`
- `docs/api/request-response-examples.md` (add error examples)
- `docs/architecture/backend-architecture.md`
- `docs/architecture/frontend-architecture.md`
- `docs/known-issues-and-limitations.md` (close limitation 3)
- `docs/implementation-roadmap.md`
- `docs/features/future-features.md`
- `docs/testing/regression-matrix.md`
- `docs/testing/manual-test-cases.md`
- `docs/testing/test-strategy.md`
- `docs/testing/release-readiness-checklist.md`
- `docs/README.md`

## Suggested PR Slices

1. Contract docs + DTO/exceptions/handler + handler tests
2. Throw-site migration + controller catch removal + backend tests
3. Filter/security envelope alignment
4. Frontend parser + API module updates + frontend tests
5. Remaining docs and manual-case updates

A smaller set is also acceptable: backend first, then frontend, then docs. The backend contract change **MUST NOT** merge without the frontend parser in the same release.

## Risks and Mitigations

| Risk | Mitigation |
|---|---|
| Removing controller catches before throw sites are typed turns current 404s into 500s | Migrate throw sites first; remove catches only after typed exceptions are in place |
| `@WebMvcTest` slices miss the advice | Add a handler-only test first; import the advice in any slice that does not load it |
| Frontend toasts start showing raw JSON | Parser extracts `message` before any module throws |
| Status changes break tests that expect 404 for permission failures | Update MVC/integration assertions in the same PR as the status correction |
| Partial migration leaves mixed shapes | Treat mixed error bodies as a release blocker; smoke API-02 through API-06 before merge |
| 500 handler accidentally returns exception text | Handler test asserts the generic message |

## Definition of Done

In addition to the repo-wide sprint DoD in [`docs/implementation-roadmap.md`](../implementation-roadmap.md):

- Error contract documented and implemented
- No remaining controller `catch (RuntimeException)` API mappings
- Frontend `readErrorDetail` duplicates removed
- Known limitation “No unified global API error envelope” closed, or reduced to any explicitly deferred leftover
- Manual API reliability cases executed
