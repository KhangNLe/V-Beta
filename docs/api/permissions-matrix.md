# Permissions Matrix

This matrix summarizes who can call which endpoints based on current backend behavior.

Legend:

- `Public` = no bearer token required
- `Authenticated` = valid Firebase bearer token required
- `Action-gated` = authenticated + role/action permission check

All routes below are under `/api`.

## Endpoint Access by Role

| Endpoint | Guest | Climber | Setter | Admin | Access Rule |
|---|---|---|---|---|---|
| `GET /api/health` | Yes | Yes | Yes | Yes | Public |
| `GET /api/v1/meta` | Yes | Yes | Yes | Yes | Public |
| `GET /api/home/wall-sections` | Yes | Yes | Yes | Yes | Public |
| `GET /api/home/wall-sections/{wallSectionId}/problems` | Yes | Yes | Yes | Yes | Public |
| `GET /api/home/wall-sections/{wallSectionId}/problems/{problemId}` | Yes | Yes | Yes | Yes | Public |
| `GET /api/search/{wallSectionId}?min=&max=` | Yes | Yes | Yes | Yes | Public |
| `POST /api/accounts/session` | No | Yes | Yes | Yes | Authenticated |
| `GET /api/account` | No | Yes | Yes | Yes | Authenticated |
| `DELETE /api/account/deletion` | No | Yes | Yes | Yes | Authenticated |
| `GET /api/accounts` | No | No | No | Yes | Action-gated (`VIEW_ACCOUNTS`) |
| `PATCH /api/accounts/{userId}/role` | No | No | No | Yes | Action-gated (`CHANGE_ROLE`) |
| `POST /api/home/wall-section/creation` | No | No | No | Yes | Action-gated (`CREATE_WALL`) |
| `DELETE /api/home/wall-section/{wallSectionId}/delete` | No | No | No | Yes | Action-gated (`DELETE_WALL`) |
| `PATCH /api/home/wall-section/{wallSectionId}/reset` | No | No | Yes | Yes* | Action-gated (`RESET_WALL`) |
| `POST /api/home/wall-sections/{wallSectionId}/problems/create` | No | No | Yes | Yes* | Action-gated (`CREATE_PROBLEM`) |
| `PATCH /api/home/wall-sections/{wallSectionId}/problems/{problemId}/delete` | No | No | Yes | Yes* | Action-gated (`DELETE_PROBLEM`) |
| `POST /api/discussion/add-comments` | No | Yes | Yes | Yes | Authenticated |
| `GET /api/discussion/solution-beta/upload-url` | No | Yes | Yes | Yes | Authenticated |
| `POST /api/discussion/solution-beta/save` | No | Yes | Yes | Yes | Authenticated |
| `POST /api/discussion/discussion-content` | No | Yes | Yes | Yes | Authenticated |
| `POST /api/discussion/discussion/reply` | No | Yes | Yes | Yes | Authenticated |
| `DELETE /api/discussion/discussion-content` | No | Depends | Depends | Yes | Authenticated + owner **hard-delete** / admin **soft-delete** |
| `POST /api/discussion/problems/{problemId}/suggest-grade` | No | Yes | Yes | Yes | Action-gated (`GRADE_PROBLEM`) |
| `DELETE /api/discussion/comment/delete` | No | Depends | Depends | Yes | Action-gated (`DELETE_COMMENT`) + owner **hard-delete** / admin **soft-delete** |
| `DELETE /api/discussion/solution-beta` | No | Depends | Depends | Yes | Authenticated + owner **hard-delete** / admin **soft-delete** |
| `GET /api/social/image/signed-url` | No | Depends | Depends | Depends | Authenticated + target-specific (see notes) |
| `PATCH /api/social/image/upload` | No | Depends | Depends | Depends | Authenticated + target-specific (see notes) |
| `DELETE /api/social/image/problem` | No | No | Yes | No | Action-gated (`UPLOAD_PROBLEM_IMAGE`) |
| `DELETE /api/social/image/wall` | No | No | No | Yes | Action-gated (`UPLOAD_WALL_IMAGE`) |
| `POST /api/report/create` | No | Yes | Yes | Yes | Authenticated (not action-gated; no `CREATE_REPORT`) |
| `GET /api/report/reports` | No | No | No | Yes | Action-gated (`VIEW_REPORTS`) |
| `GET /api/report/reports?reportId=` | No | No | No | Yes | Action-gated (`VIEW_REPORTS`) |
| `POST /api/moderate/report` | No | No | No | Yes | Action-gated (`MODERATE_REPORT`) |
| `GET /api/moderate/logbook` | No | No | No | Yes | Action-gated (`VIEW_MODERATION_LOGS`) |
| `GET /api/moderate/logbook?moderationId=` | No | No | No | Yes | Action-gated (`VIEW_MODERATION_LOGS`) |
| `POST /api/moderate/appeal` | No | Yes | Yes | Yes | Authenticated (owner of a `CONTENT_REMOVED` discussion) |
| `GET /api/moderate/appeal/notice` | No | Yes* | Yes* | Yes | Authenticated (owner of the removed discussion) |
| `GET /api/moderate/appeal` | No | No | No | Yes | Action-gated (`VIEW_APPEALS`) |
| `GET /api/moderate/appeal?appealId=` | No | No | No | Yes | Action-gated (`VIEW_APPEALS`) |
| `GET /api/moderate/appeal?reportId=` | No | No | No | Yes | Action-gated (`VIEW_APPEALS`) |
| `PATCH /api/moderate/appeal` | No | No | No | Yes | Action-gated (`MODERATE_APPEAL`) |
| `GET /api/notification/short` | No | Yes | Yes | Yes | Authenticated (not action-gated). Own unread rows only |
| `GET /api/notification/all` | No | Yes | Yes | Yes | Authenticated (not action-gated). Own rows, 10 per page |
| `PATCH /api/notification/short?notificationId=` | No | Yes | Yes | Yes | Authenticated (not action-gated). Own row only |

`Yes*` means backend action permission allows it; specific frontend UI exposure may differ by current role-based UI gating.

## Action Definitions Used by Backend

- `CREATE_BETA`
- `DELETE_BETA`
- `CREATE_COMMENT`
- `DELETE_COMMENT`
- `CREATE_PROBLEM`
- `DELETE_PROBLEM`
- `RESET_WALL`
- `CREATE_WALL`
- `DELETE_WALL`
- `CHANGE_ROLE`
- `VIEW_ACCOUNTS`
- `GRADE_PROBLEM`
- `VIEW_REPORTS`
- `MODERATE_REPORT`
- `VIEW_MODERATION_LOGS`
- `VIEW_APPEALS`
- `MODERATE_APPEAL`
- `UPLOAD_WALL_IMAGE`
- `UPLOAD_PROBLEM_IMAGE`

Image upload notes:

- `GET /api/social/image/signed-url` and `PATCH /api/social/image/upload` require authentication. `WALL_SECTION` targets require `UPLOAD_WALL_IMAGE` (admin). `CLIMBING_PROBLEM` targets require `UPLOAD_PROBLEM_IMAGE` (setter). `USER_ACCOUNT` targets require the caller's account id to match `userid` / `userId` on the request (any role).
- `DELETE /api/social/image/wall` requires `UPLOAD_WALL_IMAGE`. `DELETE /api/social/image/problem` requires `UPLOAD_PROBLEM_IMAGE`.
- Admin does **not** receive `UPLOAD_PROBLEM_IMAGE` in seed data; only setters delete/upload problem images.

## Notes

- Final permission results are role-permission table driven in the database.
- Some discussion endpoints are authenticated but not action-gated at controller level.
- `POST /api/report/create`, `POST /api/moderate/appeal`, `GET /api/moderate/appeal/notice`, `GET /api/notification/short`, `GET /api/notification/all`, and `PATCH /api/notification/short` are authenticated only. Guest `401` comes from Spring Security. There is no `CREATE_REPORT` action. Queue/detail uses `VIEW_REPORTS` (admin). Resolve uses `MODERATE_REPORT` (admin). Logbook uses `VIEW_MODERATION_LOGS` (admin). Appeal queue/detail uses `VIEW_APPEALS` (admin). Appeal resolve uses `MODERATE_APPEAL` (admin). Inbox mark-read is own-row only (another user's id is **404**).
- Create-report notifies **admins** of `REPORT_CREATED`. Climber/setter callers still get `200`; they do not receive that inbox event. If the reporter is an admin, they are skipped as a recipient.
- `GET /api/notification/short` returns the caller's unread rows with `notificationId`, catalog `summary`, and `click` metadata. Moderation events map to `click.kind = REPORT_QUEUE` and `click.reportId`. `DISCUSSION_REPLY` maps to `click.kind = PROBLEM_DISCUSSION` with wall/problem/discussion ids. Report reason and admin notes are omitted.
- `POST /api/discussion/discussion/reply` is authenticated only. Incomplete or mismatched payloads return **400**. A missing account returns **401**. A missing parent or inactive problem returns **404**. A deleted parent or duplicate reply returns **409**.
- `GET /api/notification/all` returns a 10-row page of the caller's read **and** unread rows (newest first). `offset` is 1-based (default `1`). Same DTO as `/short`; `readAt` is omitted. A missing account returns **401**. The `/notifications` UI overlays unread ids from `/short`.
- `GET /api/report/reports` returns grouped OPEN cases ranked by `Σ (weight × count)`. Climber/setter and missing `VIEW_REPORTS` return **403**. An admin does not see reports on their own discussion (or a user-account report targeting themselves); that is a `200` with an empty `reports` list, not 404. Discussion cases include problem and wall snapshots for `/reports` detail.
- `POST /api/moderate/report` requires `MODERATE_REPORT`. Climber/setter and missing permission return **403**. The acting admin cannot close a report they filed, and cannot close reports on their own discussion; those ids are skipped (the request can still `200`). Appeal decisions (`APPEAL_APPROVED` / `APPEAL_DENIED`) are rejected with **400** before any report is closed.
- `GET /api/moderate/logbook` requires `VIEW_MODERATION_LOGS`. Climber/setter and missing permission return **403**. Empty pages are **200** with `"moderationLogs": []`. Unknown `moderationId` is **404**. `offSetPlace <= 0` is **400**. The admin UI is `/logbook`.
- `POST /api/moderate/appeal` is authenticated only. The caller must own the `CONTENT_REMOVED` discussion. Ineligible reports return **403**, an unknown `reportId` returns **404**, and duplicate appeals return **409**.
- `GET /api/moderate/appeal/notice` is authenticated. The caller must own the removed discussion. Ineligible reports return **403**, and an unknown `reportId` returns **404**. `canAppeal` is true only for the owner. Snapshots omit reporter identity.
- `GET /api/moderate/appeal` requires `VIEW_APPEALS`. Climber/setter and missing permission return **403**. Empty queues are **200** with `"appeals": []`. Unknown `appealId` or `reportId` is **404**. Appeals filed by the viewing admin are omitted from the queue and treated as missing on get-by-id.
- `PATCH /api/moderate/appeal` requires `MODERATE_APPEAL`. Climber/setter and missing permission return **403**. Only `OPEN` appeals can be decided (`APPROVED` or `DENIED`; `OPEN` is **400**). The acting admin cannot decide an appeal they filed (treated as missing). Approve restores the discussion, sets the report to `CONTENT_RESTORED`, writes `APPEAL_APPROVED` to the logbook, and notifies the owner with `CONTENT_RESTORED`. Deny keeps the discussion deleted, sets the report to `APPEAL_DENIED`, writes `APPEAL_DENIED` to the logbook, and notifies the owner with `APPEAL_DENIED`.
- Queue-resolve notifications: dismiss writes `REPORT_DISMISSED` to each reporter (owner is not notified). Remove writes `REPORT_APPROVED` to each reporter and `CONTENT_REMOVED` once to the owner. Event actor is the admin.
- Appeal notifications: create writes `APPEAL_SUBMITTED` to admins (skipping the appellant). Approve writes `CONTENT_RESTORED` to the owner. Deny writes `APPEAL_DENIED` to the owner. Resolve event actor is the admin.
- Every action-gated endpoint returns **403** `FORBIDDEN` when the role lacks the action, and **401** `UNAUTHORIZED` when the caller is a guest, the token is invalid, or the account is missing. The 403 message is `Role <ROLE> is not allowed to perform action <ACTION>`. See [`error-handling.md`](./error-handling.md).
- Problem delete is `PATCH /api/home/wall-sections/{wallSectionId}/problems/{problemId}/delete`. Wall reset is `PATCH /api/home/wall-section/{wallSectionId}/reset`. Upload URL is `GET /api/discussion/solution-beta/upload-url` with `CloudFileStorageRequest` query params (`@ModelAttribute`), not a JSON body.
- Comment/beta/mixed `DELETE` endpoints always mark `Discussion_Root` deleted. When the requester is the stored author, the comment/beta child rows and the GCS object are also permanently removed (self-deletes are not appealable). When an admin deletes another user's post, it is a **soft delete**: child rows and GCS objects are kept for appeal restore. Authorship comes from the stored root, not the request's `authorId` / `userId`. Problem timelines keep deleted roots as `isDeleted` placeholders. Comment requests require `deletedReason`; beta and mixed requests require `deleteReason`.
