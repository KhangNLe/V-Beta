# Regression Matrix

This matrix maps major feature areas to required regression checks.

Use this together with:

- `docs/testing/manual-test-cases.md`
- `docs/testing/test-strategy.md`

## Coverage Matrix

| Feature Area | Core Flows to Recheck | Related Manual Cases | Priority |
|---|---|---|---|
| Authentication | login, signup, verify-email, reset-password, Google auth | AUTH-01, AUTH-02, AUTH-03, AUTH-04 | High |
| Session and Access Control | guest browse, protected route behavior, role-based UI visibility | NAV-01 + auth/account role checks | High |
| Account Management | profile load, delete account, role promotion/demotion | ACCOUNT-01, ACCOUNT-02, ACCOUNT-03 | High |
| Wall Section Management | list, create/delete section, invalid section navigation, admin wall photo | WALL-01, WALL-03, WALL-04 | High |
| Problem Management | create/delete/reset problem flows as setter/admin-allowed, setter problem photo, problem-page expand | WALL-02, WALL-05 | High |
| Discussion Comments | post comment, owner hard-delete / admin soft-delete (placeholder), block unauthorized delete | DISC-01 | High |
| Solution Beta | signed URL request, upload, save metadata, owner hard-delete / admin soft-delete beta (placeholder) | DISC-02 | High |
| Unified Discussion / Replies | mixed post, problem-page reply + nest, `DISCUSSION_REPLY` deep-link, deleted parent placeholder | DISC-02b, DISC-02c | High |
| Cascade Deletion | account/problem deletion after owner self-deletes | DISC-02d | High |
| Perceived Grade | submit perceived grade and verify reflected result | DISC-03 | Medium |
| Problem Discovery | grade-range filter, asc/desc sort, invalid range/missing wall behavior | DISC-04 | High |
| Problem Discovery UI | wall Filter dialog, most recent/easiest/hardest, clear filters | DISC-05 | High |
| Discussion Report UI | ⋮ Report on comments/betas, category + reason validation, guest/owner gating | DISC-06 | High |
| Notifications Inbox | navbar bell unread poll, `/notifications` paged `GET /all`, mark-read + deep-link | NOTIF-01 | High |
| Admin Report Queue | admin-only `/reports`, ranked list, detail + required notes, dismiss/remove | REPORT-01 | High |
| Admin Moderation Logbook | admin-only `/logbook`, paged list, read-only detail, `.txt` download | LOGBOOK-01 | High |
| Owner Appeal | `/appeals?reportId=`, deletion reason, one-time form | APPEAL-01 | High |
| Admin Appeal Queue | admin-only `/appeal-queue`, `AppealDTO` list/detail, required comments, approve/deny | APPEAL-02 | High |
| API Reliability | health/meta, shared JSON error envelope, corrected 400/401/403/404/405/409/415 statuses, reply after self-delete | API-01 through API-08 | High |
| Theming and UX Stability | critical page render in light/dark mode, key nav interactions | visual sanity pass during smoke | Medium |

## Change-Impact Guide

When code changes in these areas, minimum regression scope should include:

- **Auth/session files changed** (`useRequireAuth`, auth forms, accountSession):
  - Re-run all AUTH + account access checks.
- **Role/permission/backend security changed**:
  - Re-run account role changes + setter/admin/guest restricted actions.
- **Wall/problem controllers or APIs changed**:
  - Re-run WALL-01/02/03/04/05 and DISC-03.
  - Confirm `/api/home/...` paths and `PATCH` for wall reset / problem delete.
- **Discovery/filter APIs changed** (`/api/search`, `ProblemFilteringService`):
  - Re-run DISC-04 and related integration tests in `ClimbingProblemFilteringTest`.
- **Wall filter UI changed** (`wall/[wallSectionID]/page.js`, `fetchFilteredWallSectionProblems`):
  - Re-run DISC-05 and `wall-page.test.js` filter cases.
- **Discussion/beta APIs changed**:
  - Re-run DISC-01/02 fully; include DISC-02b/02c when reply, mixed, delete placeholder, or notification deep-link paths change.
  - Include DISC-02d when discussion delete or account/problem cascade deletion changes.
- **Discussion report UI changed** (`problem/[problemId]/page.js`, `src/api/reports.js`):
  - Re-run DISC-06 and `problem-page.test.js` report cases.
- **Notification inbox changed** (`src/api/notifications.js`, `NotificationBell.js`, `/notifications`, `notificationNavigation.js`):
  - Re-run NOTIF-01 and `notifications.test.js` / `notifications-page.test.js` / `NotificationBell.test.js`.
- **Admin report queue changed** (`src/api/reports.js`, `/reports`, `reportQueue.js`, report DTO wall/problem snapshots):
  - Re-run REPORT-01 and `reports-page.test.js`.
- **Admin logbook changed** (`src/api/moderation.js`, `/logbook`, `moderationLogbook.js`):
  - Re-run LOGBOOK-01 and `logbook-page.test.js`.
- **Owner appeal changed** (`src/api/appeals.js`, `/appeals`, `ownerAppeal.js`):
  - Re-run APPEAL-01 and `appeals-page.test.js`.
- **Admin appeal queue changed** (`src/api/appeals.js`, `/appeal-queue`, `appealQueue.js`):
  - Re-run APPEAL-02 and `appeal-queue-page.test.js`.
- **Error handling changed** (`GlobalExceptionHandler`, `ApiErrorResponseWriter`, `api/error/*`, `config/security/*`):
  - Re-run API-02 through API-07, `GlobalExceptionHandlerTest`, and `SecurityErrorEnvelopeTest`.
  - Include API-08 and `DiscussionReplyTest` when discussion delete or reply code changes.
- **Routing/navigation/layout changed**:
  - Re-run guest browse + account/wall/problem entry points.

## Sign-off Template

- **Build/Commit:**
- **Tester:**
- **Date:**
- **Cases executed:**
- **Pass count / Fail count:**
- **Known issues accepted for release:**
