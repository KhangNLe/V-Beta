# API Error Handling

This document describes how the backend in `server/` produces errors and how clients should handle them. The contract and rollout plan are in [`docs/sprints/api-reliability.md`](../sprints/api-reliability.md).

## Error Envelope

Every error response from the API uses the same JSON body with `Content-Type: application/json`:

```json
{
  "code": "CONFLICT",
  "message": "Report already exists",
  "status": 409,
  "path": "/api/report/create",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

| Field | Meaning |
|---|---|
| `code` | Stable machine-readable code. Use this for client logic |
| `message` | Client-safe text that can be shown to the user |
| `status` | Same number as the HTTP status |
| `path` | Request URI without the query string |
| `timestamp` | UTC ISO-8601 time of the error |

Success payloads do not use this envelope.

## Error Codes

| `code` | Status | Meaning |
|---|---|---|
| `VALIDATION_ERROR` | 400 | Invalid payload, parameter, or business-rule input |
| `UNAUTHORIZED` | 401 | Missing or invalid authentication, or no account matches the Firebase UID |
| `FORBIDDEN` | 403 | Signed in, but the role or ownership rule does not allow the action |
| `NOT_FOUND` | 404 | The referenced resource does not exist, is hidden from the caller, or the URL matches no endpoint |
| `METHOD_NOT_ALLOWED` | 405 | The endpoint exists but does not accept this HTTP method. The response includes an `Allow` header |
| `CONFLICT` | 409 | Duplicate content, or the resource is already deleted |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | The request `Content-Type` is not supported by the endpoint |
| `INTERNAL_ERROR` | 500 | Unhandled exception or infrastructure failure |

A protected URL still returns **401** before routing. So an unknown URL or wrong method called without a valid token returns 401, not 404 or 405.

`GET /api/account` and `DELETE /api/account/deletion` are exceptions to the 401 rule: a signed-in caller with no account row gets **404**.

## How an Error Becomes a Response

### Errors from controllers and services

1. A service, manager, or controller throws an exception. Controllers do not catch it.
2. The exception reaches Spring's `DispatcherServlet`.
3. Spring selects the closest matching `@ExceptionHandler` method in `GlobalExceptionHandler` (`@RestControllerAdvice`).
4. The handler builds an `ApiErrorResponse` and sets the HTTP status from its `ApiErrorCode`.

| Exception | Status | `message` |
|---|---|---|
| `BadRequestException` | 400 | Exception message |
| `UnauthorizedException` | 401 | Exception message |
| `ForbiddenException` | 403 | Exception message |
| `NotFoundException` | 404 | Exception message |
| `ConflictException` | 409 | Exception message |
| `IllegalArgumentException` | 400 | Exception message |
| `MethodArgumentNotValidException` (`@Valid`) | 400 | `field: reason`, joined with `; ` |
| `ConstraintViolationException` | 400 | `field: reason`, joined with `; ` |
| `HandlerMethodValidationException` | 400 | Validation messages, joined with `; ` |
| `MethodArgumentTypeMismatchException` | 400 | `Invalid value for parameter <name>` |
| `MissingServletRequestParameterException` | 400 | `Missing required parameter <name>` |
| `HttpMessageNotReadableException` | 400 | `Malformed request body` |
| `ResponseStatusException` | Status of the matching `ApiErrorCode` | Exception reason |
| `NoHandlerFoundException`, `NoResourceFoundException` | 404 | `No endpoint found for <METHOD> <path>` |
| `HttpRequestMethodNotSupportedException` | 405 | Spring's message, for example `Request method 'PUT' is not supported` |
| `HttpMediaTypeNotSupportedException` | 415 | `Content type <type> is not supported` |
| Any other `Exception` | 500 | `An unexpected error occurred` |

For 500s the real exception is logged on the server and never sent to the client.

### Errors from the security filter chain

Security filters run before `DispatcherServlet`, so `GlobalExceptionHandler` does not see their failures. These classes write the same envelope through `ApiErrorResponseWriter`:

| Class | When | Response |
|---|---|---|
| `FirebaseAuthFilter` | Bearer token is invalid or expired | 401 `Invalid or expired Firebase token` |
| `ApiAuthenticationEntryPoint` | Protected route called without authentication | 401 `Authentication required` |
| `ApiAccessDeniedHandler` | Spring Security denies an authenticated request | 403 |

CORS headers are kept on these responses so the browser can read the body.

## Adding a New Error

- Throw a typed exception from `app.VBeta.api.error` (`BadRequestException`, `UnauthorizedException`, `ForbiddenException`, `NotFoundException`, `ConflictException`).
- Write the message for the end user. Do not include SQL, stack traces, or token details.
- Do not add `try/catch` in a controller to choose a status.
- Use `IllegalStateException` for server-side faults such as missing seed data. It becomes a generic 500.

## Authorization Errors

`AuthorizationService` throws:

- `UnauthorizedException` (**401**) when the auth context is missing, the account does not exist, or the account has no valid role
- `ForbiddenException` (**403**) when the role is not allowed to perform the action. The message is `Role <ROLE> is not allowed to perform action <ACTION>`

This applies to every action-gated endpoint. See [`permissions-matrix.md`](./permissions-matrix.md).

## Errors by Endpoint

All authenticated endpoints can return **401** for a missing or invalid token. The lists below cover the remaining cases, plus 401 when the account itself is missing.

### Discussion

`POST /api/discussion/discussion/reply`:

- `400` — incomplete payload, or `replyToId` / `problemId` does not match the parent
- `401` — no account matches the Firebase UID
- `404` — inactive or missing problem, or missing parent
- `409` — parent is already deleted, or duplicate identical reply under the same parent

Comment, beta, and mixed `DELETE` endpoints:

- `400` — the discussion kind does not match the endpoint payload
- `403` — caller is neither the author nor an admin
- `404` — problem or discussion not found, or the submitted content does not match the stored content
- `409` — discussion is already deleted and its content rows still exist (admin soft delete)

Saving a beta video URL that was already submitted returns `409`.

`GET /api/discussion/solution-beta/upload-url` returns `404` when the problem is inactive or unknown (`Cannot upload solution video for inactive or unknown climbing problem.`).

### Images

- `400` — unsupported file type, uploaded object missing or empty, or image over 8 MB
- `401` — no account matches the Firebase UID
- `403` — role not permitted for the target, or `USER_ACCOUNT` id does not match the caller
- `404` — wall, problem, or stored object not found

### Search

`GET /api/search/{wallSectionId}`:

- `400` — `min` is harder than `max`, or a grade value is invalid
- `404` — wall section not found

### Content reports

`POST /api/report/create`:

- `400` — blank `reportReason`, or missing/invalid `reportTargetType`, `reportCategoryName`, or `targetId`
- `401` — no account matches the Firebase UID
- `404` — target missing or deleted, reporter owns the discussion, or reporter is the reported user
- `409` — `Report already exists`

`GET /api/report/reports`:

- `401` — no account matches the Firebase UID
- `403` — caller lacks `VIEW_REPORTS`
- `404` — unknown `reportId` (`Report not found`)
- `200` with `"reports": []` — empty queue, viewer owns the reported discussion, or no OPEN siblings remain

### Moderation

`POST /api/moderate/report`:

- `400` — missing `reportIds` / `decision`, blank `reason`, or an appeal `decision` (`Appeal decisions are not supported on this endpoint.`)
- `401` — no account matches the Firebase UID
- `403` — caller lacks `MODERATE_REPORT`
- `200` with empty body — success, including when every id was skipped

`GET /api/moderate/logbook`:

- `400` — `offSetPlace <= 0` (`offSetPlace must be greater than 0`) or not an integer
- `401` — no account matches the Firebase UID
- `403` — caller lacks `VIEW_MODERATION_LOGS`
- `404` — unknown `moderationId` (`Moderation not found`)
- `200` with `"moderationLogs": []` — no decisions yet, or the page is past the last row

### Appeals

`POST /api/moderate/appeal`:

- `400` — missing `reportId`, or blank `appealReason`
- `401` — no account matches the Firebase UID
- `403` — ineligible report or caller is not the owner (`Appeal is not allowed`)
- `404` — `Report not found`
- `409` — `Appeal already exists`

`GET /api/moderate/appeal/notice`:

- `401` — no account matches the Firebase UID
- `403` — caller is not the owner, or the report has no removal/appeal outcome (`Appeal is not allowed`)
- `404` — `Report not found`

`GET /api/moderate/appeal`:

- `401` — no account matches the Firebase UID
- `403` — caller lacks `VIEW_APPEALS`
- `404` — unknown `appealId` / `reportId`, or the appeal was filed by the viewing admin
- `200` with `"appeals": []` — no visible OPEN appeals

`PATCH /api/moderate/appeal`:

- `400` — missing `appealId` / `appealStatus`, blank `adminReason`, or `appealStatus` is `OPEN` (`Invalid update appeal status: OPEN`)
- `401` — no account matches the Firebase UID
- `403` — caller lacks `MODERATE_APPEAL`
- `404` — appeal is unknown, already decided, or filed by the acting admin (`Appeal not found`)

### Notifications

`GET /api/notification/short`, `GET /api/notification/all`, and `PATCH /api/notification/short`:

- `400` — non-integer `offset`, or missing `notificationId`
- `401` — no account matches the Firebase UID
- `404` — mark-read only: unknown id, or the row belongs to another user

An already-read notification and an empty inbox page both return `200`.

## Replies and Deleted Posts

The duplicate-reply check only compares the caller's posts that are still active. A user who deleted their own comment or beta on a problem can keep replying there, and a deleted reply does not block posting the same reply again.

## Client Handling Guidance

`v-beta/src/api/apiError.js` reads a failed backend response and returns the envelope `message`. If that field is missing, it falls back to a legacy `{"error":"..."}` body, then plain text, then the caller default when the body is empty. Displayed text is capped at 200 characters. GCS direct `PUT` failures stay upload-status errors.

Branch on `status` or `code`, and display `message`.

| Status | Suggested handling |
|---|---|
| 400 | Show `message` next to the form or action |
| 401 | Clear the local session and prompt the user to sign in |
| 403 | Show a permission-denied message. Do not sign the user out |
| 404 | Show a not-found message and offer a way back |
| 405, 415 | Treat as a client bug. These come from the wrong method or content type |
| 409 | Tell the user the action was already done, then refresh if needed |
| 500 | Show a generic retry message |

Do not match on `message` text in client logic, because wording can change.

`/notifications` overlays unread ids from `GET /api/notification/short` because `/all` omits `readAt`. If the unread poll fails, those rows render as unread.
