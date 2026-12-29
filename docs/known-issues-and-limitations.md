# Known Issues and Limitations

This document reflects known limitations after Sprint 7 (unified discussion).

## Functional Limitations

### 1) Keyword/text search for problems is deferred to a later sprint
- Grade-range filtering and sort (most recent / easiest / hardest) shipped in completed Sprint 4 discovery.
- Text/keyword search was intentionally not in Sprint 4; tracked for a later sprint (see roadmap Sprint 11).
- Impact: users filter by grade/sort only until that later sprint.

### 2) Account page is read-only for profile fields
- Users can view account info (and delete account) but cannot self-edit profile attributes such as username/email in the app.
- Impact: profile correction/update requires future feature work or admin/back-end support.

## Authorization and API Limitations

### 3) API error envelope is not parsed by the frontend yet
- Resolved gap: the backend returns one JSON error envelope through `GlobalExceptionHandler` and the security handlers. Permission failures return **403** and duplicates return **409** (see `docs/api/error-handling.md`).
- Remaining limitation: `v-beta/src/api/*` modules still read error bodies as text. Until the shared parser ships (Sprint 8 Phase 4), users can see raw JSON in error messages. The backend and frontend changes must be released together.
- Remaining limitation: `GET /api/discussion/solution-beta/upload-url` returns **500** for an inactive or unknown problem, where **404** is expected.
- `GET /api/notification/all` omits `readAt`; the `/notifications` page infers unread from a parallel `/short` poll.

## Testing and Quality Limitations

### 4) Frontend automated test coverage does not cover every page or end-to-end testing
- Current frontend automated testing is limited only to unit testing, and end-to-end testing is not implemented or supported. Unit testing for signup and login pages do not exist yet either.
- Impact: higher regression risk in UI behavior and integration points.

### 5) Backend integration tests still require PostgreSQL runtime availability
- Resolved gap: deterministic bootstrap is now scripted (`server/scripts/reset-test-db.sh`) and used by local/CI flows.
- Remaining limitation: local runs still require Docker or an existing PostgreSQL instance reachable by test env vars.

## Operations and Deployment Limitations

### 6) CI workflow automation is still maturing
- Resolved gap: backend and frontend PR workflows are in-repo via `.github/workflows/backend-ci.yml` and `.github/workflows/frontend-ci.yml`.
- Remaining limitation: full multi-stage quality gates (lint/docs/deploy checks) are not yet fully standardized.

### 7) Generated report artifacts are local by default
- Maven/Jest generated outputs are under build directories and are not automatically retained in Git.
- Impact: evidence can be lost unless copied into `docs/testing/evidence/`.

### 8) Environment and secret configuration is file/env-path dependent
- Firebase/GCP and DB configuration depend on environment variables and credential file paths.
- Hosted staging mounts the same JSON files via Secret Manager on Cloud Run (see `docs/setup/deployment.md`); local still uses `server/.env` paths.
- Impact: deployment reliability and security depend on strict environment management practices.

## Planned Follow-up Areas

- User profile images (left out of Sprint 6; roadmap Sprint 10).
- Delayed GCS purge of admin soft-deleted beta objects after a retention window (appeal restore and timeline placeholders are already shipped; owner self-deletes already remove the object immediately).
- Owner self-delete removes the GCS video object inside the database transaction, before commit. If a later step fails and the transaction rolls back, the `Solution_Beta` row survives but its video is gone. Moving the storage delete to an after-commit hook would close this gap.
- Reporting wall sections or problems (Sprint 5 covers comments and betas only).
- Email/push notification channels (in-app inbox only).
- Add automated explain/plan sampling for high-traffic discussion queries as dataset size grows.
- Standardize authorization checks for all mutating discussion/beta routes.
- Add global server error handling contract and document response schema.
- Expand frontend automated tests for core role-based and wall/problem flows.
