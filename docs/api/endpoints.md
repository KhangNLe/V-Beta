# API Endpoints

This document is the API contract reference for the backend service in `server/`.

Base URL (local):

- `http://localhost:8080`

All application routes are under `/api`. CORS is configured for `/api/**`.

## Authentication Model

- **Public:** no bearer token required.
- **Authenticated:** requires `Authorization: Bearer <firebase_id_token>`.
- **Action-gated:** authenticated + role permission check via backend `ActionDefinition`.

### Error responses

Every error uses the same JSON envelope. For example, an invalid or expired bearer token returns `401` with:

```json
{
  "code": "UNAUTHORIZED",
  "message": "Invalid or expired Firebase token",
  "status": 401,
  "path": "/api/account",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

| Status | `code` | Meaning |
|---|---|---|
| 400 | `VALIDATION_ERROR` | Invalid payload, parameter, or business-rule input |
| 401 | `UNAUTHORIZED` | Missing/invalid token, or no account matches the Firebase UID |
| 403 | `FORBIDDEN` | Signed in, but not allowed by role or ownership |
| 404 | `NOT_FOUND` | Resource missing or hidden from the caller, or the URL matches no endpoint |
| 405 | `METHOD_NOT_ALLOWED` | The endpoint does not accept this HTTP method. The response includes an `Allow` header |
| 409 | `CONFLICT` | Duplicate, or already deleted |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | The request `Content-Type` is not supported |
| 500 | `INTERNAL_ERROR` | Unexpected failure, with a generic message |

Controllers do not map errors themselves. `GlobalExceptionHandler` handles controller and service failures, and the security filter chain writes the same envelope. See [`error-handling.md`](./error-handling.md) for the full mapping.

Unless an endpoint says otherwise, authenticated endpoints return `401` when the token is missing or invalid, and action-gated endpoints return `403` when the role lacks the required action.

## Public Endpoints

### Health and Metadata

- `GET /api/health`
  - Purpose: liveness check.
  - Response: `{ "status": "ok" }`.

- `GET /api/v1/meta`
  - Purpose: app metadata.
  - Response: `{ "name": "<spring.application.name>" }`.

### Wall and Problem Read Endpoints

Guest-readable. Wall and problem summaries include optional thumbnail metadata so clients can render images without extra round-trips.

- `WallSectionResponse` fields: `wallSectionID`, `wallSectionName`, `wallSectionInfo`, `imageURL` (`string | null`).
- `ClimbingProblemResponse` fields: `problemId`, `holdColor`, `info`, `createdDate`, `assignedGrade`, `imageURL` (`string | null`).
- `imageURL` is the public GCS display URL when an image is attached; `null` when none is set. JSON property name is `imageURL` (not `imageUrl`).

- `GET /api/home/wall-sections`
  - Purpose: list wall sections (main page wall list / section header source).
  - Response: array of `WallSectionResponse`.

- `GET /api/home/wall-sections/{wallSectionId}/problems`
  - Purpose: list active problems for a wall section.
  - Response: array of `ClimbingProblemResponse`.

- `GET /api/home/wall-sections/{wallSectionId}/problems/{problemId}`
  - Purpose: problem detail with discussion and perceived grade.
  - Response:
    - `climbingProblem` (`ClimbingProblemResponse`, including `imageURL`),
    - `perceiveGrade` (aggregate/perceived value),
    - `discussion` (ordered `UserDiscussionData` entries).

### Problem Discovery (Grade Range / Sort)

Public guest-readable endpoints. Returns only **active** problems. Grade bounds are inclusive. Keyword/text search is not provided by these endpoints.

- `GET /api/search/{wallSectionId}?min={lowestGrade}&max={highestGrade}`
  - Purpose: list active problems in a wall section within an inclusive grade range (unsorted).
  - Path params:
    - `wallSectionId`
  - Query params:
    - `min` / `max` (`GradeDefinition`, e.g. `V0`, `V5`)
    - `sort` (optional): `asc` or `desc`
  - Response: array of `ClimbingProblemResponse` (`problemId`, `holdColor`, `info`, `createdDate`, `assignedGrade`, `imageURL`).
  - Errors:
    - `400` when `min` is harder than `max`
    - `404` when the wall section does not exist

- `GET /api/search/{wallSectionId}?min={lowest}&max={highest}&sort=asc`
  - Purpose: same filter as above, ordered by assigned grade ascending (easier → harder).

- `GET /api/search/{wallSectionId}?min={lowest}&max={highest}&sort=desc`
  - Purpose: same filter as above, ordered by assigned grade descending (harder → easier).

## Authenticated Endpoints (No Action Gate)

### Account Session and Current Account

Account payloads use `UserAccountDTO`: `userId`, `username`, `email`, `role`. The API does **not** return `firebaseUid` or `roleName`.

- `POST /api/accounts/session`
  - Purpose: bootstrap/sync account record after Firebase auth.
  - Request body:
    - `username`
    - `email` (token claim email may override this value server-side)
  - Response: `201` with `UserAccountDTO`.

- `GET /api/account`
  - Purpose: fetch current authenticated account profile.
  - Response: `200` with `UserAccountDTO`.

- `DELETE /api/account/deletion`
  - Purpose: delete current authenticated account.
  - Response: `200` with empty body.

### Discussion / Beta (Authenticated)

`UserDiscussionData` (timeline / create responses) fields:

- `discussionId`
- `userId`
- `username`
- `parentDiscussionId` (nullable; set for replies to another discussion root)
- `comment` (nullable text payload; deleted rows use a placeholder message)
- `videoURL` (nullable public beta URL; null on deleted placeholders)
- `createdDate` (for deleted placeholders, this is `deleted_at`)
- `isDeleted` (`true` for deleted timeline placeholders, whether author self-delete or admin soft-delete; `false` otherwise)

Kind is inferred from payloads: comment-only, beta-only, or both (`MIXED` on the root). Top-level posts have `parentDiscussionId = null`; replies point at the parent root. Deleted roots (author self-delete or admin soft-delete) stay on the problem timeline as placeholders so reply threads keep their parent anchors; new replies to a deleted parent are still rejected.

Discussion delete behavior (comment, beta, and mixed `DELETE` endpoints):

- **Author deleting their own post:** the `Discussion_Root` is marked deleted (`deleted_at` / `deleted_by` / `deleted_reason`) and the child rows are **permanently removed** (`Discussion_Comment`, `Solution_Beta`, and the GCS video object). Self-deletes cannot be appealed, so nothing is kept for restore.
- **Admin deleting another user's post:** **soft delete** only. The root is marked deleted; child rows and the GCS object are kept so an appeal **Approve** can restore the post.
- Authorship is resolved from the stored `Discussion_Root` author, not from `authorId` / `userId` in the request body. Those fields are still required by validation, but an admin sending their own id cannot trigger the author hard-delete on someone else's post.
- The root row itself is never removed by these endpoints because replies, reports, and appeals reference it.

- `POST /api/discussion/add-comments`
  - Purpose: add a text-only comment to a problem (`DiscussionType.COMMENT`).
  - Request body:
    - `problemId`
    - `commentInfo`
  - Response: `201` with created `UserDiscussionData` (`comment` set, `videoURL` null).

- `GET /api/discussion/solution-beta/upload-url`
  - Purpose: generate signed upload URL for solution beta video (also used before mixed comment+video posts).
  - Request: `CloudFileStorageRequest` bound from query params (`@ModelAttribute`, not `@RequestBody`). Browsers reject GET with a JSON body.
    - `fileName`
    - `contentType`
    - `problemId`
    - `wallSectionId`
  - Response:
    - `signedURL`
    - `method` (usually `PUT`)
    - `uploadObjectName`
    - `publicURL`
  - Errors:
    - `404` when the problem is inactive or unknown (`Cannot upload solution video for inactive or unknown climbing problem.`)

- `POST /api/discussion/solution-beta/save`
  - Purpose: persist uploaded beta metadata for a video-only post (`DiscussionType.BETA`).
  - Request body:
    - `problemId`
    - `objectFileName`
    - `videoURL`
  - Response: `201` with `UserDiscussionData` (`comment` null, `videoURL` set).

- `POST /api/discussion/discussion-content`
  - Purpose: persist a mixed post with both text and video (`DiscussionType.MIXED`). Call after the signed-URL upload completes (same flow as beta save).
  - Request body (`DiscussionContentRequest`):
    - `problemId`
    - `commentInfo` (required, max 250)
    - `objectFileName` (required, max 250)
    - `videoURL` (required, max 250)
  - Response: `201` with `UserDiscussionData` (`comment` and `videoURL` both set).
  - Creates one `Discussion_Root` plus both `Discussion_Comment` and `Solution_Beta` child rows.

- `POST /api/discussion/discussion/reply`
  - Purpose: reply to an existing discussion (top-level or another reply) with comment-only, beta-only, or mixed content.
  - Auth: authenticated (not action-gated). Guests cannot call successfully.
  - Request body (`DiscussionContentReplyRequest`):
    - `parentDiscussionId` (required)
    - `problemId` (required; must match the parent discussion's problem)
    - `replyToId` (required; must match the parent discussion's author user id)
    - `commentInfo` (optional, max 250)
    - `objectFileName` (optional, max 250; required together with `videoURL` for beta/mixed)
    - `videoURL` (optional, max 250; required together with `objectFileName` for beta/mixed)
  - Content rules: at least one kind required; video fields must be supplied as a pair; duplicate identical replies by the same user under the same parent are rejected.
  - Side effect: writes a `DISCUSSION_REPLY` inbox notification to the parent author unless the replier is that author.
  - Response: `201` with `UserDiscussionData` (`parentDiscussionId` set).
  - Errors:
    - `400` for validation, incomplete, or mismatched payloads
    - `401` when no account matches the UID
    - `404` when the problem is inactive/missing or the parent does not exist
    - `409` when the parent is already deleted or the reply is a duplicate

- `DELETE /api/discussion/discussion-content`
  - Purpose: delete a mixed discussion. Author: root marked deleted and the comment row, beta row, and GCS object are permanently removed. Admin on another user's post: soft delete (child rows and GCS object kept). Problem timelines keep a placeholder (`isDeleted = true`) in both cases.
  - Request body (`DiscussionContentDeletionRequest`):
    - `authorId`
    - `discussionId`
    - `problemId`
    - `commentContent`
    - `videoURL`
    - `deleteReason` (required, max 100)
  - Additional service rule: requester must be the stored author or an admin; both payloads must match the stored rows. `authorId` is not used to decide authorship. A second delete of an already-deleted discussion fails.
  - Response: `200` (empty body).

- `DELETE /api/discussion/solution-beta`
  - Purpose: delete a video-only solution beta discussion. Author: root marked deleted and the `Solution_Beta` row and GCS object are permanently removed. Admin on another user's beta: soft delete (`Solution_Beta` metadata and GCS object kept). Problem timelines keep a placeholder (`isDeleted = true`) in both cases.
  - Request body:
    - `userId` (discussion author)
    - `problemId`
    - `discussionId`
    - `publicUrl`
    - `deleteReason` (required, max 100 characters)
  - Additional service rule: requester must be the stored beta author or an admin. `userId` is not used to decide authorship. A second delete of an already-deleted discussion fails.
  - Frontend currently sends:
    - `"User deleted their own discussion"` for owner deletes
    - `"Admin forced delete the discussion"` when an admin deletes another user's beta
  - Response: `200` (empty body).

### Image Upload (Authenticated + Action-Gated)

Wall-section and problem images use the signed-PUT pattern documented for solution betas. Requests bind DTOs from **query parameters** (`@ModelAttribute`), not JSON bodies.

- `GET /api/social/image/signed-url`
  - Purpose: generate signed upload URL for a wall section, climbing problem, or user profile image.
  - Request (`ImageStorageRequest` query params):
    - `fileName` (required)
    - `contentType` (required; `image/jpeg`, `image/png`, or `image/webp`)
    - `imageTargetType` (`WALL_SECTION`, `CLIMBING_PROBLEM`, `USER_ACCOUNT`)
    - `wallSectionId` when `imageTargetType=WALL_SECTION`
    - `problemId` when `imageTargetType=CLIMBING_PROBLEM`
    - `userid` when `imageTargetType=USER_ACCOUNT`
  - Authorization:
    - `WALL_SECTION` → `UPLOAD_WALL_IMAGE` (admin)
    - `CLIMBING_PROBLEM` → `UPLOAD_PROBLEM_IMAGE` (setter)
    - `USER_ACCOUNT` → caller must match `userid`
  - Response (`CloudFileStorageResponse`):
    - `signedURL`
    - `method` (`PUT`)
    - `uploadObjectName`
    - `publicURL`
  - Errors:
    - `400` unsupported extension/content type
    - `401` no account matches the UID
    - `403` role not permitted, or `userid` does not match the caller

- `PATCH /api/social/image/upload`
  - Purpose: persist image metadata after the client uploads to GCS. The UI calls this when the user saves or submits add, not when they pick a file. A previous GCS object is deleted when its key differs from `objectFileName`. The stored object must be at most 8 MB. `USER_ACCOUNT` is accepted by the API; profile persistence and UI are not part of Sprint 6.
  - Request (`ProfileImageCreationRequest` query params):
    - `targetType` (required)
    - `objectFileName` (required, max 250)
    - `imageUrl` (required, max 250)
    - `wallSectionId` when `targetType=WALL_SECTION`
    - `climbingProblemId` when `targetType=CLIMBING_PROBLEM`
    - `userId` when `targetType=USER_ACCOUNT`
  - Response: `200` (empty body)
  - Errors:
    - `400` validation failure, uploaded object missing or empty, or image over 8 MB
    - `401` no account matches the UID
    - `403` role not permitted, or `userId` does not match the caller
    - `404` target wall or problem not found

- `DELETE /api/social/image/problem?climbingProblemId={id}`
  - Purpose: delete the GCS object and clear problem image metadata.
  - Required action: `UPLOAD_PROBLEM_IMAGE`
  - Response: `200` (empty body)
  - Errors: `401` when no account matches the UID; `403` when the role is not permitted; `404` when the problem or stored object is missing

- `DELETE /api/social/image/wall?wallSectionId={id}`
  - Purpose: delete the GCS object and clear wall section image metadata.
  - Required action: `UPLOAD_WALL_IMAGE`
  - Response: `200` (empty body)
  - Errors: `401` when no account matches the UID; `403` when the role is not permitted; `404` when the wall or stored object is missing

Feature overview: `docs/features/wall-problem-images.md`.

### Content Reports (Authenticated)

Create-report is **authenticated, not action-gated**. There is no `CREATE_REPORT` value in `ActionDefinition`. Guest callers are rejected by Spring Security (`401`). Reporter identity is taken from the Firebase UID, not the request body.

- `POST /api/report/create`
  - Purpose: create an `OPEN` content report and notify admins.
  - Request body (`ReportRequest`):
    - `reportTargetType` (`DISCUSSION`, `WALL_SECTION`, `CLIMBING_PROBLEM`, `USER_ACCOUNT`)
    - `reportReason` (required, max 250 characters)
    - `reportCategoryName` (`INAPPROPRIATE_CONTENT`, `HARASSMENT_BULLYING`, `SPAM`, `OFF_TOPIC`)
    - `targetId` (id of the typed target row)
  - Server-owned fields: reporter, `OPEN` status, timestamps.
  - Response: `200` with empty body.
  - Side effect: writes a `REPORT_CREATED` event (`target_type = REPORT`, actor = reporter) and unread inbox rows for **admins only**. The reporter is skipped if they are an admin. The content owner is not notified on create.
  - Duplicate rules (either one returns **409**):
    1. Same reporter + same target with status `OPEN` (category ignored).
    2. Same reporter + same target + same category, any status (same category cannot be reused after dismiss).
  - Errors:
    - `400` when required fields are missing/invalid (blank reason, missing enums/`targetId`)
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID
    - `404` when the target is missing/deleted, or the reporter owns the discussion / is the reported user
    - `409` when a duplicate report already exists (`Report already exists`)
  - Product note: Sprint 5 UI on the problem page submits discussion comments/betas (`DISCUSSION`) via `v-beta/src/api/reports.js`. Category and reason are required; reason max is 250. Own discussions are not reportable. The API also accepts wall, problem, and user targets.

Admin queue and detail are action-gated (`VIEW_REPORTS`). Resolve is action-gated (`MODERATE_REPORT`). Logbook is action-gated (`VIEW_MODERATION_LOGS`). Appeal create is authenticated only. Appeal queue/detail are action-gated (`VIEW_APPEALS`). Appeal resolve is action-gated (`MODERATE_APPEAL`). See Action-Gated Endpoints below.

### Notifications (Authenticated)

Inbox APIs are **authenticated, not action-gated**. Any signed-in role may call them. Recipients only see their own rows. `REPORT_CREATED` and `APPEAL_SUBMITTED` are fanned out to admins only. Queue-resolve writes `REPORT_DISMISSED` / `REPORT_APPROVED` to reporters and `CONTENT_REMOVED` to the owner. Appeal resolve writes `CONTENT_RESTORED` or `APPEAL_DENIED` to the owner.

- `GET /api/notification/short`
  - Purpose: poll unread inbox items for the authenticated user (`readAt IS NULL`).
  - Response: `200` array of `QuickNotificationDTO`:
    - `notificationId`
    - `summary.eventTypeName` (`REPORT_CREATED`, `REPORT_DISMISSED`, `REPORT_APPROVED`, `CONTENT_REMOVED`, `APPEAL_SUBMITTED`, `CONTENT_RESTORED`, `APPEAL_DENIED`)
    - `summary.description` (seeded catalog text; does **not** include the report reason or admin notes)
    - `click` (`NotificationClickDTO`): `kind` plus nullable `reportId` / `wallSectionId` / `problemId` / `discussionId` / `userId`
    - `createdAt`
  - Click mapping: derived at read time from the event's `target_type` (not a stored href). Moderation events use `target_type = REPORT`, so `kind` is `REPORT_QUEUE` and `reportId` is set. Discussion reply events use `target_type = DISCUSSION`, so `kind` is `PROBLEM_DISCUSSION` with `wallSectionId`, `problemId`, and `discussionId` (the reply root). Other kinds (`PROBLEM`, `WALL_SECTION`, `ACCOUNT`) remain available for later event targets.
  - Delivery: client polling is sufficient for Sprint 5 (no WebSocket/SSE/FCM). The client builds the frontend path from `click.kind` and the filled ids.
  - Errors:
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID

- `GET /api/notification/all`
  - Purpose: page of the caller's inbox including **read and unread** rows, newest first.
  - Query params:
    - `offset` (optional, 1-based page number, default `1`)
  - Page size is 10 (`offset=1` is rows 1–10, `offset=2` is 11–20).
  - Response: `200` array of `QuickNotificationDTO` (same shape as `/short`: `notificationId`, `summary`, `click`, `createdAt`). Empty array is a valid `200` when the page has no rows.
  - `readAt` is **not** included in the DTO; the page mixes read and unread rows without a read flag.
  - Frontend: `/notifications` requests this with `offset` (Previous/Next, page size 10) and overlays unread ids from `GET /short` so the UI can still mark read vs unread.
  - Errors:
    - `400` when `offset` is not an integer
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID

- `PATCH /api/notification/short?notificationId={id}`
  - Purpose: mark one of the caller's notifications as read (`readAt` set). Already-read rows succeed as a no-op.
  - Query params:
    - `notificationId` (required)
  - Response: `200` with empty body.
  - Errors:
    - `400` when `notificationId` is missing
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID
    - `404` when the id does not exist or the row belongs to another user

There is no mark-all-read endpoint in this slice.

## Action-Gated Endpoints

### Account Admin

- `GET /api/accounts`
  - Required action: `VIEW_ACCOUNTS`
  - Purpose: list all accounts.
  - Response: array of `UserAccountDTO` records (`userId`, `username`, `email`, `role`).

- `PATCH /api/accounts/{userId}/role`
  - Required action: `CHANGE_ROLE`
  - Purpose: promote/demote account role.
  - Request body:
    - `roleType` (`CLIMBER`, `SETTER`, `ADMIN`)
  - Response: updated `UserAccountDTO`.

### Wall and Problem Management

- `POST /api/home/wall-section/creation`
  - Required action: `CREATE_WALL`
  - Purpose: create wall section.
  - Request body:
    - `wallSectionName`
    - `wallSectionInfo`
    - `objectFileName` (optional GCS object key)
    - `imageURL` (optional public display URL)
  - Response: created `WallSectionResponse` (includes `imageURL`).

- `PATCH /api/home/wall-section/{wallSectionId}/update`
  - Required action: `CREATE_WALL`
  - Purpose: update wall section name, description, and optional image metadata.
  - Request body: `WallSectionCreationRequest` (`wallSectionName`, `wallSectionInfo`, `objectFileName`, `imageURL`).
  - Photo rules:
    - `objectFileName` null and current `imageURL` keeps the stored photo.
    - `objectFileName` null and `imageURL` null deletes the GCS object and clears both image columns.
    - A new `objectFileName` that differs from the stored key replaces the previous object.
  - Response: updated `WallSectionResponse` (includes `imageURL`).

- `DELETE /api/home/wall-section/{wallSectionId}/delete`
  - Required action: `DELETE_WALL`
  - Purpose: delete wall section.
  - Response: `200` (empty body).

- `PATCH /api/home/wall-section/{wallSectionId}/reset`
  - Required action: `RESET_WALL`
  - Purpose: reset/archive active problems for a wall section.
  - Response: `200` (empty body).

- `POST /api/home/wall-sections/{wallSectionId}/problems/create`
  - Required action: `CREATE_PROBLEM`
  - Purpose: create climbing problem.
  - Request body:
    - `holdColor`
    - `info`
    - `assignedGrade`
    - `objectFileName` (optional GCS object key)
    - `imageURL` (optional public display URL)
  - Response: created `ClimbingProblemResponse` (includes `imageURL`).

- `PATCH /api/home/wall-sections/{wallSectionId}/problems/{problemId}/update`
  - Required action: `CREATE_PROBLEM`
  - Purpose: update hold color, notes, assigned grade, and optional image metadata.
  - Request body: `ClimbingProblemCreationRequest` (`holdColor`, `info`, `assignedGrade`, `objectFileName`, `imageURL`).
  - Photo rules:
    - `objectFileName` null and current `imageURL` keeps the stored photo.
    - `objectFileName` null and `imageURL` null deletes the GCS object and clears both image columns.
    - A new `objectFileName` that differs from the stored key replaces the previous object.
  - Response: updated `ClimbingProblemResponse` (includes `imageURL`).

- `PATCH /api/home/wall-sections/{wallSectionId}/problems/{problemId}/delete`
  - Required action: `DELETE_PROBLEM`
  - Purpose: delete problem and return updated section problems.
  - Response: array of remaining `ClimbingProblemResponse` records.

### Discussion Authorization

- `POST /api/discussion/problems/{problemId}/suggest-grade`
  - Required action: `GRADE_PROBLEM`
  - Purpose: submit/replace user perceived grade.
  - Request body:
    - `perceiveGrade`
  - Response: `201` with updated problem detail payload.

- `DELETE /api/discussion/comment/delete`
  - Required action: `DELETE_COMMENT`
  - Purpose: delete a discussion comment. Author: root marked deleted and the `Discussion_Comment` row is permanently removed. Admin on another user's comment: soft delete (`Discussion_Comment` row kept). Problem timelines keep a placeholder (`isDeleted = true`) in both cases.
  - Request body:
    - `authorId`
    - `problemId`
    - `discussionId`
    - `commentContent`
    - `deletedReason` (required, max 100 characters)
  - Additional service rule: requester must be the stored comment author or an admin. `authorId` is not used to decide authorship. A second delete of an already-deleted discussion fails.
  - Frontend currently sends:
    - `"User deleted their own discussion"` for owner deletes
    - `"Admin forced delete the discussion"` when an admin deletes another user's comment
  - Response: `200` (empty body).

### Content Reports (Admin Queue)

- `GET /api/report/reports`
  - Required action: `VIEW_REPORTS` (admin)
  - Purpose: list ranked OPEN report **cases** (grouped by target, not one row per reporter).
  - Query params:
    - none — full queue
    - `reportId` (optional) — one case: all OPEN reports on the same target as that id
  - Ranking: `queueScore = Σ (category weight × OPEN count)` on that target, highest first. Weights: `INAPPROPRIATE_CONTENT` 4, `HARASSMENT_BULLYING` 3, `SPAM` 2, `OFF_TOPIC` 1.
  - Visibility: omits discussion cases owned by the viewer and user-account cases targeting the viewer. Dismissed rows are excluded.
  - Response: `200` `ReportsPayload`:
    - `reports[]` (`ReportPriorityDTO`)
      - `report` (`ReportDTO`): `targetType`; `discussion` / `climbingProblem` / `wallSection` / `user` as applicable; `reporters[]` (`reportId`, `reporter`, `categoryName`, `reportReason`, `createdAt`)
      - Discussion cases also include `climbingProblem` and `wallSection` from the discussion's problem (admin wall/problem context). Problem cases also include `wallSection`.
      - `categories[]`: `categoryName`, `reportCount`, `categoryScore` (`weight × reportCount`)
      - `queueScore` (sum of `categoryScore`)
  - Empty `reports` is a valid `200` (nothing visible, or get-by-id hidden / no remaining OPEN siblings).
  - Errors:
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID
    - `403` when the caller lacks `VIEW_REPORTS`
    - `404` when `reportId` does not exist (`Report not found`)
  - Product note: Sprint 5 queue/detail UI is `/reports` (admin-only). It lists ranked OPEN cases and resolves discussion comments/betas with required notes (`REPORT_DISMISSED` or `CONTENT_REMOVED`). The mapper also serializes problem/wall/user targets if those rows exist.

- `POST /api/moderate/report`
  - Required action: `MODERATE_REPORT` (admin)
  - Purpose: close one or more OPEN discussion reports with a dismiss or remove decision. Each `reportIds` value is one reporter row; omitted siblings stay `OPEN`.
  - Request body (`ModerationRequest`):
    - `reportIds` (required list of report ids)
    - `decision` (`REPORT_DISMISSED` or `CONTENT_REMOVED`; appeal types are rejected)
    - `reason` (required admin notes, stored on `Moderation_Action.admin_notes`)
  - Per eligible report: write a logbook row, set status (`DISMISSED` or `CONTENT_REMOVED`), notify that reporter.
  - `CONTENT_REMOVED` shared side effects (once per discussion in the request): soft-delete `Discussion_Root` and notify the owner with `CONTENT_REMOVED`. If the discussion is already deleted, reports still close and the owner is not notified again.
  - Skipped ids (request still `200`): unknown, already-closed, filed by the acting admin, on a discussion the admin owns, or non-`DISCUSSION` targets.
  - Response: `200` with empty body (including when every id was skipped).
  - Side effects (events `target_type = REPORT`, actor = admin):
    - dismiss → reporter `REPORT_DISMISSED`; owner is not notified
    - remove → reporter `REPORT_APPROVED`; owner `CONTENT_REMOVED` once
  - Errors:
    - `400` when `reportIds` / `decision` / `reason` fail bean validation (missing list, missing decision, blank reason), or `decision` is `APPEAL_APPROVED` / `APPEAL_DENIED` (`Appeal decisions are not supported on this endpoint.`)
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID
    - `403` when the caller lacks `MODERATE_REPORT`
  - Product note: Sprint 5 resolve is discussion comments and betas only. Appeals are out of this endpoint.

- `GET /api/moderate/logbook`
  - Required action: `VIEW_MODERATION_LOGS` (admin)
  - Purpose: read append-only `Moderation_Action` rows written by report-queue resolve (dismiss/remove) and appeal resolve (approve/deny). Newest first.
  - Query params:
    - none — page 1 (25 newest rows)
    - `offSetPlace` (optional, default `1`) — 1-based page; page `n` skips `25 × (n - 1)` rows
    - `moderationId` (optional) — one logbook row; when set, `offSetPlace` is ignored
  - Response: `200` `ModerationPayload`:
    - `moderationLogs[]` (`ModerationDTO`)
      - `moderationId`
      - `report` (`ReportDTO`): `targetType`, discussion/problem/wall/user snapshot, `reporters[]` for **that decided report only**
      - `resolvedBy` (`UserAccountDTO`)
      - `decision` (`REPORT_DISMISSED`, `CONTENT_REMOVED`, `APPEAL_APPROVED`, or `APPEAL_DENIED`)
      - `adminNote`
      - `createdAt`
  - Empty `moderationLogs` is a valid `200` (no decisions yet, or the page is past the last row).
  - Errors:
    - `400` when `offSetPlace` is `<= 0` or not an integer
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID
    - `403` when the caller lacks `VIEW_MODERATION_LOGS`
    - `404` when `moderationId` does not exist (`Moderation not found`)
  - Product note: no report-id or date filter in this slice. Appeal resolve writes `APPEAL_APPROVED` / `APPEAL_DENIED` rows here. Sprint 5 UI is admin-only `/logbook` (paged list, read-only detail, `.txt` download).

- `POST /api/moderate/appeal`
  - Authenticated only (not action-gated)
  - Purpose: content owner submits a one-time appeal after their discussion was removed (`CONTENT_REMOVED`).
  - Request body (`AppealRequest`):
    - `reportId` (required)
    - `appealReason` (required, max 250 chars)
  - Eligibility: caller owns the reported discussion; report status is `CONTENT_REMOVED`; no appeal exists for that report yet.
  - Side effects: write an `OPEN` appeal, set report status to `APPEAL_PENDING`, notify admins with `APPEAL_SUBMITTED` (skipping the appellant if they are an admin).
  - Response: `201` with empty body.
  - Errors:
    - `400` when `reportId` / `appealReason` fail bean validation
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID
    - `403` when the report is ineligible or the caller is not the owner (`Appeal is not allowed`)
    - `404` when the report does not exist (`Report not found`)
    - `409` when an appeal already exists (`Appeal already exists`)
  - Product note: Sprint 5 owner UI is `/appeals?reportId=` (notification deep-link).

- `GET /api/moderate/appeal/notice`
  - Authenticated (owner of the removed discussion)
  - Purpose: deletion notice / user-appeal context for one report (admin removal notes, content snapshot, nested `AppealDTO` when submitted, whether a first appeal is still allowed).
  - Query params:
    - `reportId` (required)
  - Eligibility: caller owns the reported discussion; status is `CONTENT_REMOVED`, `APPEAL_PENDING`, `CONTENT_RESTORED`, or `APPEAL_DENIED`.
  - Response: `200` `OwnerDeletionNoticeDTO`:
    - `reportId`
    - `reportStatus`
    - `adminReason` (from the `CONTENT_REMOVED` logbook row)
    - `report` (`ReportDTO` snapshot: content, category, and reason; `reporters[].reporter` omitted)
    - `appealStatus` (`OPEN` / `APPROVED` / `DENIED`, or omitted/`null` when none)
    - `canAppeal` (`true` only for `CONTENT_REMOVED` with no appeal row)
    - `appeal` (`AppealDTO`, or omitted/`null` when none)
  - Errors:
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID
    - `403` when the report is ineligible or the caller is not the owner (`Appeal is not allowed`)
    - `404` when the report does not exist (`Report not found`)

- `GET /api/moderate/appeal`
  - Required action: `VIEW_APPEALS` (admin)
  - Purpose: read OPEN appeals newest-first, one appeal by id, or one appeal by report.
  - Query params:
    - none — OPEN appeal queue
    - `appealId` (optional) — one appeal (any status); when set, `reportId` is ignored
    - `reportId` (optional) — the appeal for that report (powers `/appeal-queue?reportId=`)
  - Product note: admin list/detail UI is `/appeal-queue`.
  - Response: `200` `AppealPayload`:
    - `appeals[]` (`AppealDTO`)
      - `appealId`
      - `report` (`ReportDTO`): `targetType`, discussion/problem/wall/user snapshot, `reporters[]` for **that appealed report only**
      - `appealUser` (`UserAccountDTO`)
      - `appealReason`
  - Empty `appeals` is a valid `200` (no OPEN appeals, or every OPEN appeal was filed by the viewing admin).
  - Errors:
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID
    - `403` when the caller lacks `VIEW_APPEALS`
    - `404` when `appealId` / `reportId` does not exist or the appeal was filed by the viewing admin (`Appeal not found` / `Report not found`)

- `PATCH /api/moderate/appeal`
  - Required action: `MODERATE_APPEAL` (admin)
  - Purpose: approve restore or deny one `OPEN` appeal.
  - Request body (`ModerateAppealRequest`):
    - `appealId` (required)
    - `appealStatus` (`APPROVED` or `DENIED`; `OPEN` is rejected)
    - `adminReason` (required admin notes, max 255 chars, stored on `Appeal.admin_note` and `Moderation_Action.admin_notes`)
  - Eligibility: appeal exists, is `OPEN`, and was not filed by the acting admin.
  - `APPROVED` side effects: restore the soft-deleted discussion (clear `deleted_at` / `deleted_by` / `deleted_reason`), set report status to `CONTENT_RESTORED`, write logbook `APPEAL_APPROVED`, notify the owner with `CONTENT_RESTORED`.
  - `DENIED` side effects: discussion stays deleted, set report status to `APPEAL_DENIED`, write logbook `APPEAL_DENIED`, notify the owner with `APPEAL_DENIED`.
  - Response: `200` with empty body.
  - Product note: `/appeal-queue` detail sends this body (required comments + Approve/Deny).
  - Errors:
    - `400` when `appealId` / `appealStatus` / `adminReason` fail bean validation, or `appealStatus` is `OPEN` (`Invalid update appeal status: OPEN`)
    - `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID
    - `403` when the caller lacks `MODERATE_APPEAL`
    - `404` when the appeal is missing / already decided / filed by the acting admin (`Appeal not found`)

## Related Docs

- `docs/api/request-response-examples.md`
- `docs/api/permissions-matrix.md`
- `docs/api/error-handling.md`
- `docs/features/authentication-and-roles.md`
- `docs/features/wall-and-problems.md`
