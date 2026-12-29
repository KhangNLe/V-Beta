# Manual Test Cases

This document defines the manual regression checklist for validating core user flows before release.

## Test Environment Preconditions

- Backend running (`server/`) and reachable at `http://localhost:8080`
- Frontend running (`v-beta/`) and reachable at `http://localhost:3000`
- Firebase and backend env variables configured
- Cloud SQL proxy and storage integrations available (if testing beta upload)
- Test accounts available for:
  - guest (not signed in)
  - climber
  - setter
  - admin

## Smoke Test Suite (Run Every Release)

### AUTH-01: Login (Email/Password)

- Steps:
  1. Open `/login`
  2. Enter valid email/password
  3. Submit
- Expected:
  - user is authenticated
  - redirected to `main-page` or `verify-email` based on account state

### AUTH-02: Signup and Verification Flow

- Steps:
  1. Open `/signup`
  2. Create account with valid values
  3. Confirm verification email flow from `/verify-email`
- Expected:
  - account session sync succeeds
  - verified user can continue to main app

### AUTH-03: Forgot Password

- Steps:
  1. Open `/forgot-password`
  2. Submit registered email
- Expected:
  - success message appears
  - reset email flow can be completed

### AUTH-04: Google Login

- Steps:
  1. Use Google sign-in from login/signup form
- Expected:
  - successful sign-in
  - session synced to backend

### NAV-01: Guest Browse

- Steps:
  1. Access `main-page` while signed out
  2. Open a wall section
  3. Open a problem page
- Expected:
  - guest banner visible
  - browse allowed
  - restricted actions blocked

### WALL-01: Admin Wall Section Management

- Steps:
  1. Sign in as admin
  2. Add a wall section
  3. Delete a wall section
- Expected:
  - add/delete succeed
  - list refreshes correctly

### WALL-02: Setter Problem Management

- Steps:
  1. Sign in as setter
  2. Open a wall section
  3. Create problem
  4. Delete problem
  5. Reset wall section
- Expected:
  - setter actions succeed
  - updated problem list reflects operations

### WALL-04: Admin Wall Section Photo

- Steps:
  1. Sign in as admin
  2. On `/main-page`, confirm a section without a photo shows the default co-op image
  3. Open **Edit wall**, choose a JPEG/PNG/WebP (or iPhone HEIC) photo, and confirm the bucket is not updated until **Save changes**
  4. Save and confirm the thumbnail updates
  5. Replace the photo, save, and confirm the new photo is shown
  6. Choose **Remove photo** and confirm the default co-op image returns
  7. Sign in as a climber or setter and confirm **Edit wall** is hidden
- Expected:
  - file pick only previews; upload starts on **Save changes** or **Add section**
  - HEIC shows **Uploading iPhone photo…** while it converts
  - replace removes the previous stored object
  - wall thumbnails do not expand
  - non-admins cannot open **Edit wall**

### WALL-05: Setter Climbing Problem Photo

- Steps:
  1. Sign in as setter
  2. On a wall section page, confirm a problem without a photo shows the default problem-holder image
  3. Open **Edit problem**, choose a photo, and confirm the bucket is not updated until **Save changes**
  4. Save and confirm the problem card updates
  5. Open the problem page and click the photo
  6. Choose **Remove photo** and confirm the default problem-holder image returns
  7. Sign in as a climber or admin and confirm **Edit problem** is hidden
- Expected:
  - file pick only previews; upload starts on **Save changes** or **Add problem**
  - the problem page opens a larger view; wall-section problem cards do not
  - replace removes the previous stored object
  - climbers and admins cannot open **Edit problem**

### WALL-03: Invalid Wall Section Routing

- Steps:
  1. Navigate directly to an invalid wall section URL
- Expected:
  - error/toast shown
  - redirected back to `main-page`

### DISC-01: Comment Create/Delete (Owner and Admin)

- Steps:
  1. As climber, post a comment on a problem
  2. Delete own comment
  3. As another non-admin user, attempt deleting other user comment
  4. As admin, delete another user comment
- Expected:
  - owner delete succeeds and the comment remains as a timeline placeholder (`isDeleted`) with `"The discussion had been deleted by the author."`
  - non-owner non-admin delete is blocked
  - admin delete succeeds and the comment remains as a timeline placeholder with `"The discussion had been deleted by one of the admin."`
  - placeholder rows hide Reply / Report / Delete; the discussion root remains in both cases; owner reason is `"User deleted their own discussion"`, admin reason is `"Admin forced delete the discussion"`
  - owner delete permanently removes the `Discussion_Comment` row (hard delete); admin delete keeps it (soft delete, restorable by appeal)
  - an admin sending their own id as `authorId` for another user's comment still gets a soft delete (authorship comes from the stored root)

### DISC-02: Solution Beta Upload/Delete

- Steps:
  1. On the problem page composer, attach a video only (no text) and Post
  2. Confirm beta appears in discussion
  3. Delete beta as owner
  4. As admin, delete another user's beta
- Expected:
  - signed URL/upload/save flow succeeds (`POST /api/discussion/solution-beta/save`)
  - beta entry is visible after refresh
  - owner/admin deletion rules are enforced
  - deleted betas remain as timeline placeholders (`isDeleted`, no Watch Beta)
  - owner delete permanently removes the `Solution_Beta` row and GCS object; admin delete keeps both (soft delete, restorable by appeal)
  - owner reason is `"User deleted their own discussion"`, admin reason is `"Admin forced delete the discussion"`

### DISC-02b: Mixed Comment + Beta Post/Delete

- Steps:
  1. On the problem page composer, enter text, attach a video, and Post
  2. Confirm the timeline shows the comment text and **Watch Beta**
  3. Delete the post as owner (**Delete Post**)
  4. As admin, delete another user's mixed post
- Expected:
  - signed URL upload then `POST /api/discussion/discussion-content` succeeds
  - delete uses `DELETE /api/discussion/discussion-content` with matching comment + videoURL
  - post remains as a timeline placeholder (`isDeleted`) in both cases
  - owner delete permanently removes the comment row, beta row, and GCS object; admin delete keeps them (soft delete, restorable by appeal)

### DISC-02d: Account/Problem Deletion After Self-Delete

- Steps:
  1. As a climber, post a comment, a beta, and a mixed post on a problem, then delete each as the owner
  2. Delete that climber account (or, as setter, delete the problem)
- Expected:
  - account/problem deletion succeeds (self-deleted roots have no child rows and are not treated as integrity errors)
  - the self-deleted roots are removed along with the account/problem

### DISC-02c: Discussion Reply + Reply Notification (UI + API)

- Steps:
  1. As user A, create a top-level comment/mixed/beta on a problem
  2. As user B, open the problem page, click **Reply**, and post a comment-only reply (or call `POST /api/discussion/discussion/reply`)
  3. Confirm the reply nests under the parent and user A unread inbox includes `DISCUSSION_REPLY` with `click.kind = PROBLEM_DISCUSSION`
  4. As user A, open the notification and confirm the problem page scrolls/highlights the reply
  5. Delete the parent (as owner, then repeat with an admin delete); confirm it stays as a placeholder and child replies remain nested
  6. Retry reply to the deleted parent and a duplicate identical reply
- Expected:
  - reply create returns `201` with `parentDiscussionId` set (UI uses `postDiscussionReply`)
  - parent author (not self) receives one unread `DISCUSSION_REPLY` row
  - deleted parent (owner hard-delete or admin soft-delete) shows placeholder copy; new replies to it and duplicate identical replies are rejected with `409`
  - report and delete still work against active reply roots

### DISC-03: Suggest Perceived Grade

- Steps:
  1. Use **Suggest Difficulty** next to the climb info card and submit a grade
- Expected:
  - request succeeds
  - perceived grade display updates

### DISC-04: Problem Discovery by Grade Range (API)

- Steps:
  1. Call `GET /api/search/{wallSectionId}?min={lowest}&max={highest}` for a known wall
  2. Call the same range with `&sort=asc` and `&sort=desc`
  3. Retry with `min > max`
  4. Retry with a non-existent wall section id
- Expected:
  - valid ranges return only active problems within the inclusive grade bounds
  - ascending/descending responses are ordered by assigned grade
  - invalid range returns `400`
  - missing wall returns `404`
  - keyword/text search is not required for this case

### DISC-05: Wall Section Filter UI

- Steps:
  1. Open a wall section as guest or signed-in user
  2. Open **Filter**, choose min–max grades and Most Recent / Easiest / Hardest
  3. Apply and confirm the problem list and filter hint update
  4. Select min harder than max and confirm Apply is disabled/dimmed
  5. Clear filters and confirm the default list is restored
- Expected:
  - Filter is available without setter role
  - Easiest/Hardest use `/api/search` with `sort=asc|desc`
  - Most Recent uses `/api/search` without sort and orders by newest `createdDate`
  - Clear returns to the default wall problems fetch

### DISC-06: Report Comment or Solution Beta (UI)

- Steps:
  1. As a guest, open a problem with discussion and confirm there is no ⋮ menu
  2. As a signed-in climber who does not own the row, open ⋮ on a comment and on a beta
  3. Confirm **Report** is present and **Delete** is not
  4. Open Report with no category/reason and confirm Submit is disabled
  5. Enter a 251-character reason and confirm Submit stays disabled
  6. Submit a valid category + reason (≤250 characters)
  7. As the content owner, open ⋮ and confirm **Report** is hidden and **Delete** is present
- Expected:
  - guests cannot report
  - signed-in users can report others' comments and betas
  - category is required; reason is required and capped at 250 characters
  - successful submit calls `POST /api/report/create` with `reportTargetType: DISCUSSION`
  - owner cannot report their own discussion; duplicate reports surface an error toast

### NOTIF-01: Notification Bell and All-Inbox Page

- Steps:
  1. As a guest, confirm there is no notification bell
  2. Sign in and confirm the navbar bell is present
  3. Open the bell and confirm unread items come from `GET /api/notification/short`
  4. Choose **Show all notifications** and confirm `/notifications` loads `GET /api/notification/all?offset=1`
  5. When there are more than 10 rows, click **Next** and confirm `offset=2`; **Previous** returns to page 1
  6. Open an unread row and confirm `PATCH /api/notification/short?notificationId=` then navigation to `/reports?reportId=`, `/appeals?reportId=`, or `/appeal-queue?reportId=`
  7. Return to `/notifications` and confirm that row no longer looks unread
- Expected:
  - guests cannot open the inbox
  - signed-in users can poll unread, page the full inbox, and mark one row read
  - all-inbox page size is 10; `offset` is 1-based
  - read vs unread on `/notifications` uses unread ids from `/short` (`readAt` is not on the `/all` DTO)
  - report-queue event types go to `/reports`; owner deletion/appeal types go to `/appeals`; admin `APPEAL_SUBMITTED` goes to `/appeal-queue`

### REPORT-01: Admin Report Queue and Resolve (UI)

- Steps:
  1. As a climber/setter, open `/reports` and confirm redirect to `/main-page`
  2. As admin, open **Reports** and confirm ranked OPEN cases (date, reporter, category)
  3. Open a discussion case and confirm wall section, problem, content preview, and reporter reason
  4. Confirm **Dismiss** and **Approve deletion** are disabled with empty notes
  5. Enter notes and Dismiss; confirm `POST /api/moderate/report` with `REPORT_DISMISSED` and the queue refreshes
  6. Open another case, enter notes, Approve deletion; confirm `CONTENT_REMOVED` and the discussion is gone from the problem page
- Expected:
  - non-admin cannot use the page
  - list order matches API `queueScore` (category weight × count)
  - resolve requires notes (max 255) and sends all OPEN `reportIds` on that case
  - errors surface as toasts; successful resolve removes the case from the list

### LOGBOOK-01: Admin Moderation Logbook (UI)

- Steps:
  1. As a climber/setter, open `/logbook` and confirm redirect to `/main-page`
  2. As admin, open **Logbook** and confirm newest-first rows (decision, actor, time, report id, notes)
  3. Open a row and confirm read-only detail (no dismiss/remove). Follow the report link when present
  4. Click **Download .txt** and confirm a text file with those decisions
- Expected:
  - non-admin cannot use the page
  - entries include `REPORT_DISMISSED`, `CONTENT_REMOVED`, `APPEAL_APPROVED`, and `APPEAL_DENIED` when those rows exist
  - logbook cannot be edited
  - empty logbook shows “No logbook entries.”

### APPEAL-01: Owner Deletion Notice and One-Time Appeal (UI)

- Steps:
  1. As owner, open a `CONTENT_REMOVED` notification and land on `/appeals?reportId=`
  2. Confirm admin reason, removed content summary, report category, and report reason (no reporter identity)
  3. Submit an appeal reason (max 250) and confirm the form closes / status is pending
  4. Reload and confirm the form stays closed (second submit blocked)
  5. After admin deny/approve, confirm status text (denied stays removed / approved restored)
- Expected:
  - owner can view the deletion reason, report category, and report reason
  - reporter identity is not shown
  - only one appeal is submittable
  - `POST /api/moderate/appeal` is called once
  - non-owners see an error, not the form

### APPEAL-02: Admin Appeal Queue (UI)

- Steps:
  1. As admin, open an `APPEAL_SUBMITTED` notification and land on `/appeal-queue?reportId=`
  2. Confirm `AppealDTO` fields: appellant, appeal reason, removed content, reporter category/reason
  3. Confirm Approve/Deny stay disabled until admin comments are entered
  4. Approve or deny with comments and confirm `PATCH /api/moderate/appeal` (`appealId`, `appealStatus`, `adminReason`)
  5. Open **Appeals** in the navbar and confirm the OPEN list
  6. As climber, open `/appeal-queue` and confirm redirect to `/main-page`
- Expected:
  - admin does not land on `/appeals` and does not see “Appeal is not allowed”
  - `GET /api/moderate/appeal` is used, not `/appeal/notice`
  - notes are required (max 255); `APPROVED` restores, `DENIED` keeps the content removed

### ACCOUNT-01: View Account Profile

- Steps:
  1. Sign in
  2. Open `/account`
- Expected:
  - email, username, role displayed correctly

### ACCOUNT-02: Account Deletion

- Steps:
  1. Trigger account deletion flow for current user
- Expected:
  - account is deleted server-side
  - user can no longer access protected routes with deleted account session

### ACCOUNT-03: Admin Role Promotion/Demotion

- Steps:
  1. As admin, promote climber to setter
  2. Validate setter capabilities
  3. Demote back to climber
- Expected:
  - role updates succeed
  - effective permissions change accordingly

## API and Reliability Checks

### API-01: Health and Meta

- Verify:
  - `GET /api/health` returns healthy response
  - `GET /api/v1/meta` returns app metadata

### API-02: Unauthorized Access

- Steps:
  1. Call `GET /api/account` without a token
  2. Call it again with an invalid/expired token
- Expected:
  - both return `401` with `code: "UNAUTHORIZED"`
  - messages are `Authentication required` and `Invalid or expired Firebase token`
  - app handles failures gracefully

For API-02 through API-06, every error body must be JSON with `code`, `message`, `status`, `path`, and `timestamp`, and `status` must match the HTTP status.

### API-03: Missing Resource

- Steps:
  1. As an admin, call `GET /api/report/reports?reportId=` with an id that does not exist
- Expected:
  - `404` with `code: "NOT_FOUND"` and message `Report not found`

### API-04: Permission Denied

- Steps:
  1. As a climber, call `GET /api/accounts`
  2. As a climber, call `GET /api/report/reports`
- Expected:
  - both return `403` with `code: "FORBIDDEN"`
  - messages are `Role CLIMBER is not allowed to perform action VIEW_ACCOUNTS` and `Role CLIMBER is not allowed to perform action VIEW_REPORTS`

### API-07: Unknown URL, Wrong Method, and Wrong Content Type

- Steps:
  1. As a signed-in user, call `GET /api/does-not-exist`
  2. As a signed-in user, call `PUT /api/account`
  3. As a signed-in user, call `POST /api/report/create` with `Content-Type: text/plain`
- Expected:
  - step 1 returns `404` with `code: "NOT_FOUND"`
  - step 2 returns `405` with `code: "METHOD_NOT_ALLOWED"` and an `Allow` header that includes `GET`
  - step 3 returns `415` with `code: "UNSUPPORTED_MEDIA_TYPE"`

### API-08: Reply After Deleting Your Own Post

- Steps:
  1. As user A, post a comment on a problem
  2. As user B, post a comment and a beta on the same problem, then delete both
  3. As user B, reply to user A's comment
- Expected:
  - the reply succeeds with `201`

### API-05: Duplicate Report and Appeal

- Steps:
  1. Submit the same report twice with `POST /api/report/create`
  2. As the owner of removed content, submit an appeal twice with `POST /api/moderate/appeal`
- Expected:
  - each second call returns `409` with `code: "CONFLICT"`
  - messages are `Report already exists` and `Appeal already exists`

### API-06: Invalid Payload

- Steps:
  1. Call `POST /api/report/create` with a blank `reportReason`
  2. Call `GET /api/search/{wallSectionId}?min=V10&max=V2`
  3. As an admin, call `GET /api/moderate/logbook?offSetPlace=0`
- Expected:
  - all return `400` with `code: "VALIDATION_ERROR"`

## API Reliability Execution

Local run on 2026-12-29 against `http://localhost:8080`:

- API-02 through API-08 passed.
- Each error body was JSON with `code`, `message`, `status`, `path`, and `timestamp`.
- API-08 posted a comment and a beta as user B, deleted both, then replied to user A with `201`.

## Execution Notes

- Record tester, date, and pass/fail for each case.
- Capture screenshot/video evidence for failures.
- Log defects with:
  - test case ID
  - reproduction steps
  - expected vs actual result
  - environment details

## Suggested Result Template

- `Case ID`
- `Status` (Pass/Fail/Blocked)
- `Tester`
- `Date`
- `Notes`
