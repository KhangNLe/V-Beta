# Backend Architecture

## Stack

- Spring Boot
- Spring Web + Spring Security
- Spring Data JPA (Hibernate)
- PostgreSQL
- Firebase Admin SDK
- Google Cloud Storage client integration

## Layered Design

The backend follows a layered architecture under `server/src/main/java/app/VBeta/`:

1. **Controllers** (`controller/`)
   - Define REST endpoints and request mapping.
2. **Application Services** (`application/`)
   - Coordinate use cases and transaction boundaries.
3. **Support Managers/Adapters** (`application/support/`)
   - Domain-specific orchestration and integration helpers, grouped by concern:
     - `account/`, `discussion/` (`beta/`, `comment/`), `grade/`, `problem/`, `wall/`, `report/`, `events/`, `moderation/`
4. **Repositories** (`repository/`)
   - Data access through Spring Data JPA.
5. **Domain Model** (`domain/model/`)
   - Entities, enums, and role/action concepts, grouped by domain:
     - `actions/` — roles, actions, permissions (`ActionDefinition`, `GymRole`, `RolePermission`, …)
     - `climb/` — walls, problems, grades, lifecycle
     - `discussions/` — discussion roots, comments, solution betas
     - `user/` — accounts and perceived grades
     - `report/`, `notification/`, `appeal/`, `moderation/` — Sprint 5 moderation model
6. **API DTOs** (`api/dto/`)
   - Request/response contracts, grouped by feature area:
     - `account/`, `walls/`, `problems/`, `discussions/` (`comment/`, `video/`), `report/`, `notification/`, `moderation/`

Place new types in the matching domain subpackage rather than the layer root.

## Request Lifecycle

1. Request arrives at Spring Security chain.
2. `FirebaseAuthFilter` validates bearer token when present.
3. Controller endpoint executes and delegates to service layer.
4. `AuthorizationService` enforces role/action permissions where required.
5. Services/managers read/write entities via repositories.
6. Response DTOs are returned to the client.

When a controller or service throws, the exception goes to `GlobalExceptionHandler`, which returns the shared JSON error envelope. Failures in the security chain (steps 1 and 2) never reach a controller, so `ApiErrorResponseWriter` writes the same envelope there.

## Security Architecture

- Token auth: Firebase ID tokens.
- URL-level security: configured in `SecurityConfig`.
- Action-level authorization: `AuthorizationService` + `ActionDefinition` + role-permission mappings from DB.

Access model types:

- public endpoints
- authenticated endpoints
- action-gated endpoints

## Persistence and Domain

- Main entities include user accounts, roles, wall sections, climbing problems, discussion comments, solution betas, perceived grades, reports, events, and notifications.
- Discussion replies attach via `DiscussionRoot.parent` (`parent_discussion_id`) and are orchestrated by `DiscussionReplyService` (`POST /api/discussion/discussion/reply`). Successful replies may emit `DISCUSSION_REPLY` events targeting the reply root.
- Discussion comment/beta/mixed deletes always mark `DiscussionRoot` deleted (`deleted_at`, `deleted_by`, `deleted_reason`). `ProblemDiscussionService` resolves authorship from the stored root (never the request's `authorId` / `userId`):
  - **Author self-delete:** `ClimbingProblemDiscussionManager.removeUserComment` / `removeUserSolutionBeta` / `removeUserMixedDiscussion` mark the root deleted and permanently remove the child rows (and the GCS object for betas). The root row stays because replies, reports, and appeals reference it.
  - **Admin delete of another user's post:** `softDeleteDiscussionRoot` only; child rows and GCS objects are kept for appeal restore.
- `ClimbingProblemDiscussionManager.getCommentsForProblem` checks `deleted_at` first and maps every deleted root to a timeline placeholder (`isDeleted = true`). `getDiscussionData` returns real content for admin soft-deletes (used by report views) and a placeholder for author self-deletes whose content is gone.
- Hard `removeDiscussions` remains for cascading problem/account cleanup. The bulk child-row integrity checks in `DiscussionCommentManager` / `SolutionBetaManager` skip deleted roots (self-deletes have no child rows) but still fail when a live root is missing its child row.
- `DiscussionRootManager.findDiscussionRootById` throws when the root does not exist (it no longer returns `null`).
- JPA schema mode in runtime is `ddl-auto=validate`, so schema must exist and match.
- Role permission evaluation is data-driven from role/action tables.

## External Integrations

- **Firebase Admin**
  - Validates client tokens and provides authenticated principal UID.
- **Google Cloud Storage**
  - Generates signed upload URLs and manages video object operations.
- **PostgreSQL**
  - Stores relational domain data for all core features.
  - Local/dev: host `127.0.0.1`. Hosted staging: Neon `v_beta` (AWS us-east-2 pooler). Tests: isolated `v_beta_test`.

## Configuration and Profiles

- Main runtime configuration: `application.properties` + `application.yml`
- Test profile: `application-test.yml`
- Optional `.env` import for local machine overrides

## Cross-Cutting Concerns

- **Security filter chain**
  - Firebase token verification runs in `FirebaseAuthFilter`.
- **CORS**
  - Configured via `WebConfig` for `/api/**` (GET, POST, PUT, PATCH, DELETE, OPTIONS).
- **Transactions**
  - Service-layer transaction boundaries coordinate multi-step operations.
- **Error handling**
  - All errors use one JSON envelope: `code`, `message`, `status`, `path`, `timestamp` (`ApiErrorResponse`).
  - Services throw typed exceptions from `app.VBeta.api.error`. Each one carries an `ApiErrorCode` that sets its HTTP status (400, 401, 403, 404, or 409).
  - `GlobalExceptionHandler` (`@RestControllerAdvice`) is the single mapping point for controller, service, and Spring MVC errors. Controllers do not catch exceptions to choose a status. Unknown URLs return **404**, unsupported methods **405** with an `Allow` header, and unsupported content types **415**.
  - `FirebaseAuthFilter`, `ApiAuthenticationEntryPoint`, and `ApiAccessDeniedHandler` cover the security chain and write the envelope through `ApiErrorResponseWriter`.
  - Unhandled exceptions are logged and returned as a generic **500**.
  - Full reference: [`docs/api/error-handling.md`](../api/error-handling.md).

## Request/Permission Patterns

- Endpoint access types:
  - public
  - authenticated
  - action-gated (`ActionDefinition` checks)
- Role permissions are loaded from DB mappings (`RolePermission`) through authorization support services.
- Some discussion endpoints are authenticated without full action-gating; enforceable behavior is partly service-rule based.
- Content report **create** and notification inbox (`GET /api/notification/short`, `GET /api/notification/all`, `PATCH /api/notification/short`) are authenticated only (no `CREATE_REPORT` action).
- Admin report **queue/detail** (`GET /api/report/reports`) is action-gated with `VIEW_REPORTS`.
- Admin report **resolve** (`POST /api/moderate/report`) is action-gated with `MODERATE_REPORT`.
- Admin **logbook** (`GET /api/moderate/logbook`) is action-gated with `VIEW_MODERATION_LOGS`.
- Owner **appeal create** (`POST /api/moderate/appeal`) is authenticated only.
- Owner **deletion notice** (`GET /api/moderate/appeal/notice`) is authenticated only. The caller must own the discussion. Snapshots strip reporter identity.
- Admin **appeal queue/detail** (`GET /api/moderate/appeal`) is action-gated with `VIEW_APPEALS`. Optional `appealId` or `reportId`.
- Admin **appeal resolve** (`PATCH /api/moderate/appeal`) is action-gated with `MODERATE_APPEAL`.

## Constraints and Technical Debt Notes

- `GET /api/discussion/solution-beta/upload-url` returns **500** instead of **404** for an inactive or unknown problem.
- Role-permission cache behavior and refresh strategy should be considered when permission models evolve.
