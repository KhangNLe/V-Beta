# Request/Response Examples

This file provides practical API examples for common frontend flows.

Base URL (local):

- `http://localhost:8080`

All application routes are under `/api`. CORS is configured for `/api/**`.

Auth header for protected routes:

```http
Authorization: Bearer <firebase_id_token>
```

## Error Responses

Every error uses the same JSON body. The "Error examples" lists below give the status for each case.

Duplicate report, `POST /api/report/create` (409):

```json
{
  "code": "CONFLICT",
  "message": "Report already exists",
  "status": 409,
  "path": "/api/report/create",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

Blank field, `PATCH /api/moderate/appeal` (400):

```json
{
  "code": "VALIDATION_ERROR",
  "message": "adminReason: must not be blank",
  "status": 400,
  "path": "/api/moderate/appeal",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

Role not allowed, `GET /api/accounts` as a climber (403):

```json
{
  "code": "FORBIDDEN",
  "message": "Role CLIMBER is not allowed to perform action VIEW_ACCOUNTS",
  "status": 403,
  "path": "/api/accounts",
  "timestamp": "2026-12-28T17:43:00Z"
}
```

See [`error-handling.md`](./error-handling.md) for all codes and mappings.

## 1) Sync Account Session

### Request

```http
POST /api/accounts/session
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "username": "climber01",
  "email": "climber01@example.com"
}
```

### Response (201)

```json
{
  "userId": 7,
  "username": "climber01",
  "email": "climber01@example.com",
  "role": "CLIMBER"
}
```

## 2) Get Current Account

### Request

```http
GET /api/account
Authorization: Bearer <firebase_id_token>
```

### Response (200)

```json
{
  "userId": 7,
  "username": "climber01",
  "email": "climber01@example.com",
  "role": "CLIMBER"
}
```

## 3) List Wall Sections (Public)

### Request

```http
GET /api/home/wall-sections
```

### Response (200)

```json
[
  {
    "wallSectionID": 1,
    "wallSectionName": "Main Wall",
    "wallSectionInfo": "Comp style problems",
    "imageURL": "https://storage.googleapis.com/bucket/image/wallSection-1/uuid-section.webp"
  },
  {
    "wallSectionID": 2,
    "wallSectionName": "Cave",
    "wallSectionInfo": "Steep cave",
    "imageURL": null
  }
]
```

`imageURL` is `string | null`. When present, it is the public GCS URL for the wall thumbnail.

## 4) Create Wall Section (Admin Action)

### Request

```http
POST /api/home/wall-section/creation
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "wallSectionName": "Training Wall",
  "wallSectionInfo": "Endurance circuits",
  "objectFileName": null,
  "imageURL": null
}
```

`objectFileName` and `imageURL` are optional (omit or `null` when creating without an image).

### Response (201)

```json
{
  "wallSectionID": 5,
  "wallSectionName": "Training Wall",
  "wallSectionInfo": "Endurance circuits",
  "imageURL": null
}
```

## 4b) List Problems for Wall Section (Public)

### Request

```http
GET /api/home/wall-sections/1/problems
```

### Response (200)

```json
[
  {
    "problemId": 22,
    "holdColor": "BLUE",
    "info": "Crimpy sequence",
    "createdDate": "2026-04-20",
    "assignedGrade": "V5",
    "imageURL": "https://storage.googleapis.com/bucket/image/problem-22/uuid-photo.jpg"
  },
  {
    "problemId": 23,
    "holdColor": "RED",
    "info": "Slab warmup",
    "createdDate": "2026-04-21",
    "assignedGrade": "V1",
    "imageURL": null
  }
]
```

## 5) Get Problem Detail (Public)

### Request

```http
GET /api/home/wall-sections/1/problems/22
```

### Response (200)

```json
{
  "climbingProblem": {
    "problemId": 22,
    "holdColor": "BLUE",
    "info": "Crimpy sequence",
    "createdDate": "2026-04-20T18:10:00",
    "assignedGrade": "V5",
    "imageURL": "https://storage.googleapis.com/bucket/image/problem-22/uuid-photo.jpg"
  },
  "perceiveGrade": "V5",
  "discussion": [
    {
      "discussionId": 301,
      "userId": 7,
      "username": "climber01",
      "parentDiscussionId": null,
      "comment": "Fun movement.",
      "videoURL": null,
      "createdDate": "2026-04-20T19:00:00",
      "isDeleted": false
    },
    {
      "discussionId": 302,
      "userId": 7,
      "username": "climber01",
      "parentDiscussionId": null,
      "comment": null,
      "videoURL": "https://storage.googleapis.com/bucket/wallSection-1/problem-22/uuid-beta_22.mp4",
      "createdDate": "2026-04-20T20:02:00",
      "isDeleted": false
    },
    {
      "discussionId": 303,
      "userId": 7,
      "username": "climber01",
      "parentDiscussionId": null,
      "comment": "Heel hook then match",
      "videoURL": "https://storage.googleapis.com/bucket/wallSection-1/problem-22/uuid-mixed_22.mp4",
      "createdDate": "2026-04-20T20:15:00",
      "isDeleted": false
    },
    {
      "discussionId": 304,
      "userId": null,
      "username": null,
      "parentDiscussionId": null,
      "comment": "The discussion had been deleted by the author.",
      "videoURL": null,
      "createdDate": "2026-04-20T21:00:00",
      "isDeleted": true
    }
  ]
}
```

## 6) Add Comment

### Request

```http
POST /api/discussion/add-comments
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "problemId": 22,
  "commentInfo": "Felt like soft V5."
}
```

### Response (201)

```json
{
  "discussionId": 401,
  "userId": 7,
  "username": "climber01",
  "parentDiscussionId": null,
  "comment": "Felt like soft V5.",
  "videoURL": null,
  "createdDate": "2026-04-21T09:11:00"
}
```

## 7) Request Signed Upload URL for Solution Beta

This is a `GET`. Spring binds `CloudFileStorageRequest` from query parameters (`@ModelAttribute`). Do not send a JSON body; browsers reject GET requests that include one.

### Request

```http
GET /api/discussion/solution-beta/upload-url?fileName=beta_22.mp4&contentType=video%2Fmp4&problemId=22&wallSectionId=1
Authorization: Bearer <firebase_id_token>
```

### Response (200)

```json
{
  "signedURL": "https://storage.googleapis.com/...",
  "method": "PUT",
  "uploadObjectName": "wallSection-1/problem-22/uuid-beta_22.mp4",
  "publicURL": "https://storage.googleapis.com/bucket/wallSection-1/problem-22/uuid-beta_22.mp4"
}
```

## 7a) Request Signed Upload URL for Wall / Problem / Profile Image

Same signed-PUT contract as solution betas. Spring binds `ImageStorageRequest` from query parameters (`@ModelAttribute`).

### Request (wall section — admin)

```http
GET /api/social/image/signed-url?fileName=section-image.webp&contentType=image%2Fwebp&imageTargetType=WALL_SECTION&wallSectionId=1
Authorization: Bearer <firebase_id_token>
```

### Request (climbing problem — setter)

```http
GET /api/social/image/signed-url?fileName=problem-image.jpg&contentType=image%2Fjpeg&imageTargetType=CLIMBING_PROBLEM&problemId=1
Authorization: Bearer <firebase_id_token>
```

### Response (200)

```json
{
  "signedURL": "https://storage.googleapis.com/...",
  "method": "PUT",
  "uploadObjectName": "image/wallSection-1/uuid-section-image.webp",
  "publicURL": "https://storage.googleapis.com/bucket/image/wallSection-1/uuid-section-image.webp"
}
```

## 7b) Save Image Metadata After GCS Upload

### Request (wall section)

```http
PATCH /api/social/image/upload?targetType=WALL_SECTION&objectFileName=image/wallSection-1/uuid-section-image.webp&imageUrl=https://storage.googleapis.com/bucket/image/wallSection-1/uuid-section-image.webp&wallSectionId=1
Authorization: Bearer <firebase_id_token>
```

### Request (climbing problem)

```http
PATCH /api/social/image/upload?targetType=CLIMBING_PROBLEM&objectFileName=image/problem-1/uuid-problem-image.jpg&imageUrl=https://storage.googleapis.com/bucket/image/problem-1/uuid-problem-image.jpg&climbingProblemId=1
Authorization: Bearer <firebase_id_token>
```

### Response (200)

Empty body.

## 7c) Delete Wall or Problem Image

```http
DELETE /api/social/image/wall?wallSectionId=1
Authorization: Bearer <admin_firebase_id_token>
```

```http
DELETE /api/social/image/problem?climbingProblemId=1
Authorization: Bearer <setter_firebase_id_token>
```

### Response (200)

Empty body.

## 8) Save Solution Beta Metadata

### Request

```http
POST /api/discussion/solution-beta/save
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "problemId": 22,
  "objectFileName": "wallSection-1/problem-22/uuid-beta_22.mp4",
  "videoURL": "https://storage.googleapis.com/bucket/wallSection-1/problem-22/uuid-beta_22.mp4"
}
```

### Response (201)

```json
{
  "discussionId": 402,
  "userId": 7,
  "username": "climber01",
  "parentDiscussionId": null,
  "comment": null,
  "videoURL": "https://storage.googleapis.com/bucket/wallSection-1/problem-22/uuid-beta_22.mp4",
  "createdDate": "2026-04-20T20:02:00"
}
```

## 8a) Save Mixed Discussion Content (comment + video)

Call after the same signed-URL upload used for solution betas.

### Request

```http
POST /api/discussion/discussion-content
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "problemId": 22,
  "commentInfo": "Heel hook then match",
  "objectFileName": "wallSection-1/problem-22/uuid-mixed_22.mp4",
  "videoURL": "https://storage.googleapis.com/bucket/wallSection-1/problem-22/uuid-mixed_22.mp4"
}
```

### Response (201)

```json
{
  "discussionId": 403,
  "userId": 7,
  "username": "climber01",
  "parentDiscussionId": null,
  "comment": "Heel hook then match",
  "videoURL": "https://storage.googleapis.com/bucket/wallSection-1/problem-22/uuid-mixed_22.mp4",
  "createdDate": "2026-04-20T20:15:00"
}
```

## 8b) Delete Mixed Discussion Content

Owner or admin. Owner (example below): the root is marked deleted and the comment row, beta row, and GCS object are permanently removed. Admin deleting another user's post: soft delete; child rows and GCS object are kept for appeal restore. Authorship comes from the stored root, not `authorId`.

### Request

```http
DELETE /api/discussion/discussion-content
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "authorId": 7,
  "discussionId": 403,
  "problemId": 22,
  "commentContent": "Heel hook then match",
  "videoURL": "https://storage.googleapis.com/bucket/wallSection-1/problem-22/uuid-mixed_22.mp4",
  "deleteReason": "User deleted their own discussion"
}
```

Admin deleting another user's post uses `"Admin forced delete the discussion"` for `deleteReason`.

### Response (200)

Empty body. Subsequent problem-detail timelines keep this discussion as a placeholder (`isDeleted = true`) with a removal message; comment text and `videoURL` are not returned on the placeholder.

## 8c) Reply to a Discussion

Reply to a top-level post or another reply. Comment-only example below; omit `commentInfo` and set both video fields for a beta reply, or set all three for mixed.

### Request

```http
POST /api/discussion/discussion/reply
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "parentDiscussionId": 403,
  "problemId": 22,
  "replyToId": 7,
  "commentInfo": "Nice heel hook — worked for me too",
  "objectFileName": null,
  "videoURL": null
}
```

### Response (201)

```json
{
  "discussionId": 510,
  "userId": 8,
  "username": "climber02",
  "parentDiscussionId": 403,
  "comment": "Nice heel hook — worked for me too",
  "videoURL": null,
  "createdDate": "2026-10-20T18:30:00"
}
```

Side effect: parent author (`replyToId`) receives a `DISCUSSION_REPLY` inbox row unless they are the replier.

### Error examples

- `400` — incomplete video pair, or mismatched `replyToId`/problem
- `401` — missing auth or no account matches the UID
- `404` — missing parent or inactive problem
- `409` — parent is already deleted, or duplicate identical reply under the same parent

## 9) Suggest Perceived Grade

### Request

```http
POST /api/discussion/problems/22/suggest-grade
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "perceiveGrade": "V6"
}
```

### Response (201)

Returns updated problem-detail payload (same shape as problem detail endpoint).

## 9.1) Delete Comment

Owner or admin. Always marks `Discussion_Root.deleted_at` / `deleted_by` / `deleted_reason`. Owner delete (example below) also permanently removes the comment row. Admin deleting another user's comment is a soft delete; the comment row remains for appeal restore. Authorship comes from the stored root, not `authorId`.

### Request

```http
DELETE /api/discussion/comment/delete
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "authorId": 7,
  "problemId": 22,
  "discussionId": 301,
  "commentContent": "Felt like soft V5.",
  "deletedReason": "User deleted their own discussion"
}
```

Admin deleting another user's comment uses `"Admin forced delete the discussion"` for `deletedReason`.

### Response (200)

Empty body. Subsequent problem-detail timelines keep this discussion as a placeholder (`isDeleted = true`) with a removal message; original comment text is not returned.

## 9.2) Delete Solution Beta

Owner or admin. Always marks `Discussion_Root` deleted. Owner delete (example below) also permanently removes the solution-beta row and GCS object. Admin deleting another user's beta is a soft delete; solution-beta metadata and GCS object are kept for appeal restore. Authorship comes from the stored root, not `userId`.

### Request

```http
DELETE /api/discussion/solution-beta
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "userId": 7,
  "problemId": 22,
  "discussionId": 402,
  "publicUrl": "https://storage.googleapis.com/bucket/wallSection-1/problem-22/uuid-beta_22.mp4",
  "deleteReason": "User deleted their own discussion"
}
```

Admin deleting another user's beta uses `"Admin forced delete the discussion"` for `deleteReason`.

### Response (200)

Empty body. Subsequent problem-detail timelines keep this discussion as a placeholder (`isDeleted = true`) with a removal message; `videoURL` is not returned on the placeholder.

## 10) Promote/Demote User Role (Admin)

### Request

```http
PATCH /api/accounts/7/role
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "roleType": "SETTER"
}
```

### Response (200)

```json
{
  "userId": 7,
  "username": "climber01",
  "email": "climber01@example.com",
  "role": "SETTER"
}
```

## 11) Reset Wall / Delete Problem (Setter Action)

### Reset wall section

```http
PATCH /api/home/wall-section/1/reset
Authorization: Bearer <firebase_id_token>
```

Response: `200` empty body.

### Delete climbing problem

```http
PATCH /api/home/wall-sections/1/problems/22/delete
Authorization: Bearer <firebase_id_token>
```

Response: `200` array of remaining `ClimbingProblemResponse` records for that wall section.

### Update climbing problem (keep or clear photo)

```http
PATCH /api/home/wall-sections/1/problems/22/update
Authorization: Bearer <firebase_id_token>
Content-Type: application/json
```

Keep the current photo (text-only save):

```json
{
  "holdColor": "BLUE",
  "info": "Crimpy sequence",
  "assignedGrade": "V5",
  "objectFileName": null,
  "imageURL": "https://storage.googleapis.com/bucket/image/problem-22/uuid-photo.jpg"
}
```

Clear the photo:

```json
{
  "holdColor": "BLUE",
  "info": "Crimpy sequence",
  "assignedGrade": "V5",
  "objectFileName": null,
  "imageURL": null
}
```

Response: `200` updated `ClimbingProblemResponse`. Required action: `CREATE_PROBLEM`.

## 12) Filter Problems by Grade Range (Public)

### Request

```http
GET /api/search/1?min=V0&max=V5
```

### Response (200)

```json
[
  {
    "problemId": 2,
    "holdColor": "RED",
    "info": "RED V0-V1",
    "createdDate": "2026-07-21T12:00:00",
    "assignedGrade": "V0",
    "imageURL": "https://storage.googleapis.com/bucket/image/problem-2/uuid-photo.webp"
  },
  {
    "problemId": 8,
    "holdColor": "BLACK",
    "info": "Compression boulder",
    "createdDate": "2026-07-22T09:00:00",
    "assignedGrade": "V4",
    "imageURL": null
  }
]
```

Same `ClimbingProblemResponse` shape as wall problem lists (`imageURL` is `string | null`).

## 13) Filter Problems by Grade Range Ascending (Public)

### Request

```http
GET /api/search/1?min=V0&max=V5&sort=asc
```

### Response (200)

Same `ClimbingProblemResponse` array shape as above, ordered easier → harder by `assignedGrade`.

## 14) Filter Problems by Grade Range Descending (Public)

### Request

```http
GET /api/search/1?min=V0&max=V5&sort=desc
```

### Response (200)

Same array shape, ordered harder → easier by `assignedGrade`.

### Error examples

- `400` when lowest grade is harder than highest (`/api/search/1?min=V10&max=V2`)
- `404` when wall section does not exist

## 15) Create Content Report (Authenticated)

Reporter identity is the Firebase UID. Success is `200` with an empty body. There is no `CREATE_REPORT` action gate.

### Request

```http
POST /api/report/create
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "reportTargetType": "DISCUSSION",
  "reportReason": "Spammy comment",
  "reportCategoryName": "SPAM",
  "targetId": 301
}
```

`reportTargetType` values: `DISCUSSION`, `WALL_SECTION`, `CLIMBING_PROBLEM`, `USER_ACCOUNT`.

`reportCategoryName` values: `INAPPROPRIATE_CONTENT`, `HARASSMENT_BULLYING`, `SPAM`, `OFF_TOPIC`.

`reportReason` is required and at most 250 characters.

The problem-page Report dialog is the current UI for this endpoint (`DISCUSSION` only). Category must be selected; submit is disabled until category and reason are valid.

### Response (200)

Empty body.

### Error examples

- `400` when `reportReason` is blank or required fields/enums are missing
- `401` when the caller is a guest, the Firebase token is invalid, or no account matches the UID
- `404` when the target is missing/deleted, or the reporter owns the discussion / is the reported user
- `409` when a duplicate report already exists (`Report already exists`)

## 16) Get Admin Report Queue (Action-gated)

Requires `VIEW_REPORTS`. Each element is one **target** (for example one discussion), not one reporter row. Ranked by `queueScore` descending.

### Request — queue

```http
GET /api/report/reports
Authorization: Bearer <firebase_id_token>
```

### Request — case detail

```http
GET /api/report/reports?reportId=11
Authorization: Bearer <firebase_id_token>
```

`reportId` may be any OPEN (or dismissed) report on that target. Detail still returns only remaining **OPEN** siblings. If the viewer owns the discussion, `reports` is `[]`.

### Response (200)

```json
{
  "reports": [
    {
      "report": {
        "targetType": "DISCUSSION",
        "discussion": {
          "discussionId": 40,
          "userId": 8,
          "username": "alex",
          "parentDiscussionId": null,
          "comment": "hello",
          "videoURL": null,
          "createdDate": "2026-08-16T10:00:00"
        },
        "climbingProblem": {
          "problemId": 100,
          "holdColor": "Red",
          "info": "Crimpy warmup",
          "createdDate": "2026-08-01",
          "assignedGrade": "V4",
          "imageURL": null
        },
        "wallSection": {
          "wallSectionID": 10,
          "wallSectionName": "Cave",
          "wallSectionInfo": "Steep cave",
          "imageURL": "https://storage.googleapis.com/bucket/image/wallSection-10/uuid-section.webp"
        },
        "user": null,
        "reporters": [
          {
            "reportId": 11,
            "reporter": {
              "userId": 2,
              "username": "sam",
              "email": "sam@example.com",
              "role": "CLIMBER"
            },
            "categoryName": "SPAM",
            "reportReason": "Spammy comment",
            "createdAt": "2026-08-16T15:00:00Z"
          }
        ]
      },
      "categories": [
        {
          "categoryName": "SPAM",
          "reportCount": 1,
          "categoryScore": 2
        }
      ],
      "queueScore": 2
    }
  ]
}
```

Two reporters on the same discussion with different categories produce **one** array element, two `reporters`, two `categories`, and `queueScore` as the sum of `categoryScore`. Discussion cases include `climbingProblem` and `wallSection` from the discussion's problem.

The admin UI at `/reports` lists this payload in API order and opens a detail dialog to dismiss (`REPORT_DISMISSED`) or remove (`CONTENT_REMOVED`) with required notes (max 255).

### Error examples

- `401` when the caller is a guest, the Firebase token is invalid, or no account matches the UID
- `403` when the caller is not allowed `VIEW_REPORTS`
- `404` when `reportId` does not exist

Empty queue or a hidden/dismissed-only case is `200` with `"reports": []`, not 404.

## 17) Resolve Report Queue (Action-gated)

Requires `MODERATE_REPORT`. Success is `200` with an empty body. Each `reportIds` value is one reporter row; omitted OPEN siblings stay open.

### Request — dismiss

```http
POST /api/moderate/report
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "reportIds": [11, 12],
  "decision": "REPORT_DISMISSED",
  "reason": "Does not violate gym guidelines."
}
```

### Request — remove content

```json
{
  "reportIds": [11, 12],
  "decision": "CONTENT_REMOVED",
  "reason": "Does not belong on this wall."
}
```

`decision` values accepted here: `REPORT_DISMISSED`, `CONTENT_REMOVED`. `APPEAL_APPROVED` and `APPEAL_DENIED` are rejected.

`reason` is required and stored on `Moderation_Action.admin_notes`.

### Response (200)

Empty body. Unknown, already-closed, admin-filed, and admin-owned-discussion ids are skipped; the call still returns `200`.

Dismiss notifies each reporter (`REPORT_DISMISSED`) and does not notify the owner. Remove closes each report, soft-deletes the discussion once, notifies each reporter (`REPORT_APPROVED`), and notifies the owner once (`CONTENT_REMOVED`).

### Error examples

- `400` when `reportIds` is missing, `decision` is missing, `reason` is blank, or `decision` is an appeal type (`Appeal decisions are not supported on this endpoint.`)
- `401` when the caller is a guest, the Firebase token is invalid, or no account matches the UID
- `403` when the caller is not allowed `MODERATE_REPORT`

## 18) Get Unread Notifications (Authenticated)

Poll unread inbox rows (`readAt` is null). Each item includes `notificationId`, catalog `summary`, `click` metadata, and `createdAt`. It does not include the report reason or admin notes.

Any authenticated role may call this endpoint. Callers only receive their own rows. `REPORT_CREATED` and `APPEAL_SUBMITTED` inbox rows are written for admins only (the reporter/appellant is skipped if they are an admin). Queue-resolve writes `REPORT_DISMISSED` / `REPORT_APPROVED` to reporters and `CONTENT_REMOVED` to the owner. Appeal resolve writes `CONTENT_RESTORED` or `APPEAL_DENIED` to the owner. A successful discussion reply writes `DISCUSSION_REPLY` to the parent author (skipped for self-replies).

Moderation events have `target_type = REPORT`, so `click.kind` is `REPORT_QUEUE` and `click.reportId` is set. Discussion reply events have `target_type = DISCUSSION`, so `click.kind` is `PROBLEM_DISCUSSION` with `wallSectionId`, `problemId`, and `discussionId`. Unused click ids are `null`.

### Request

```http
GET /api/notification/short
Authorization: Bearer <firebase_id_token>
```

### Response (200) — admin after a new report

```json
[
  {
    "notificationId": 81,
    "summary": {
      "eventTypeName": "REPORT_CREATED",
      "description": "A user submitted a content report"
    },
    "click": {
      "kind": "REPORT_QUEUE",
      "reportId": 11,
      "wallSectionId": null,
      "problemId": null,
      "discussionId": null,
      "userId": null
    },
    "createdAt": "2026-08-14T19:11:00Z"
  }
]
```

### Response (200) — reporter after dismiss

```json
[
  {
    "notificationId": 82,
    "summary": {
      "eventTypeName": "REPORT_DISMISSED",
      "description": "An admin dismissed a report you submitted"
    },
    "click": {
      "kind": "REPORT_QUEUE",
      "reportId": 11,
      "wallSectionId": null,
      "problemId": null,
      "discussionId": null,
      "userId": null
    },
    "createdAt": "2026-08-18T18:00:00Z"
  }
]
```

### Response (200) — owner after content removed

```json
[
  {
    "notificationId": 83,
    "summary": {
      "eventTypeName": "CONTENT_REMOVED",
      "description": "One of your content had been reported and removed."
    },
    "click": {
      "kind": "REPORT_QUEUE",
      "reportId": 11,
      "wallSectionId": null,
      "problemId": null,
      "discussionId": null,
      "userId": null
    },
    "createdAt": "2026-08-18T18:00:00Z"
  }
]
```

### Response (200) — parent author after a reply

```json
[
  {
    "notificationId": 90,
    "summary": {
      "eventTypeName": "DISCUSSION_REPLY",
      "description": "Someone replied to a discussion post that you made."
    },
    "click": {
      "kind": "PROBLEM_DISCUSSION",
      "reportId": null,
      "wallSectionId": 1,
      "problemId": 22,
      "discussionId": 510,
      "userId": null
    },
    "createdAt": "2026-10-20T18:30:05Z"
  }
]
```

`discussionId` is the reply root. Self-replies do not create an inbox row.

### Error examples

- `401` when unauthenticated, the Firebase token is invalid, or no account matches the UID

## 19) Get All Notifications (Authenticated)

Paged inbox of the caller's **read and unread** rows, newest first. Page size is 10. `offset` is 1-based (default `1`). Same `QuickNotificationDTO` as `/short` (`notificationId`, catalog `summary`, `click`, `createdAt`). `readAt` is omitted.

Any authenticated role may call this endpoint. Callers only receive their own rows.

The `/notifications` page uses this endpoint. Because `readAt` is omitted, `fetchAllNotifications` also polls `GET /short` and treats ids present there as unread.

### Request — page 1

```http
GET /api/notification/all
Authorization: Bearer <firebase_id_token>
```

### Request — page 2

```http
GET /api/notification/all?offset=2
Authorization: Bearer <firebase_id_token>
```

### Response (200)

```json
[
  {
    "notificationId": 81,
    "summary": {
      "eventTypeName": "REPORT_CREATED",
      "description": "A user submitted a content report"
    },
    "click": {
      "kind": "REPORT_QUEUE",
      "reportId": 11,
      "wallSectionId": null,
      "problemId": null,
      "discussionId": null,
      "userId": null
    },
    "createdAt": "2026-08-14T19:11:00Z"
  }
]
```

Empty array is a valid `200` when the requested page has no rows.

### Error examples

- `400` when `offset` is not an integer
- `401` when the caller is a guest, the Firebase token is invalid, or no account matches the UID

## 20) Mark Notification Read (Authenticated)

Marks one of the caller's notifications as read. Success is `200` with an empty body. A second call on the same id is a no-op.

### Request

```http
PATCH /api/notification/short?notificationId=81
Authorization: Bearer <firebase_id_token>
```

### Response (200)

Empty body.

### Error examples

- `400` when `notificationId` is missing
- `401` when the caller is a guest, the Firebase token is invalid, or no account matches the UID
- `404` when the id does not exist or the row belongs to another user

## 21) Get Moderation Logbook (Action-gated)

Requires `VIEW_MODERATION_LOGS`. Newest logbook rows first. Page size is 25. `offSetPlace` is 1-based (default `1`). When `moderationId` is set, the response is that one row.

### Request — page 1

```http
GET /api/moderate/logbook
Authorization: Bearer <firebase_id_token>
```

### Request — later page

```http
GET /api/moderate/logbook?offSetPlace=2
Authorization: Bearer <firebase_id_token>
```

### Request — one row

```http
GET /api/moderate/logbook?moderationId=40
Authorization: Bearer <firebase_id_token>
```

### Response (200)

```json
{
  "moderationLogs": [
    {
      "moderationId": 40,
      "report": {
        "targetType": "DISCUSSION",
        "discussion": {
          "discussionId": 301,
          "userId": 8,
          "username": "alex",
          "parentDiscussionId": null,
          "comment": "hello",
          "videoURL": null,
          "createdDate": "2026-08-16T10:00:00"
        },
        "climbingProblem": null,
        "wallSection": null,
        "user": null,
        "reporters": [
          {
            "reportId": 11,
            "reporter": {
              "userId": 2,
              "username": "sam",
              "email": "sam@example.com",
              "role": "CLIMBER"
            },
            "categoryName": "SPAM",
            "reportReason": "Spammy comment",
            "createdAt": "2026-08-16T15:00:00Z"
          }
        ]
      },
      "resolvedBy": {
        "userId": 3,
        "username": "testAdmin",
        "email": "testAdmin@gmail.com",
        "role": "ADMIN"
      },
      "decision": "REPORT_DISMISSED",
      "adminNote": "Does not violate gym guidelines.",
      "createdAt": "2026-08-18T18:05:00Z"
    }
  ]
}
```

`discussion` may be `null` when the discussion root has no comment/beta child row. `reporters` is the decided report only, not every sibling on that target.

Empty logbook or a page past the last row is `200` with `"moderationLogs": []`, not 404.

The admin UI at `/logbook` lists this payload newest-first (page size 25), opens a read-only detail dialog, and can download all pages as a `.txt` file.

### Error examples

- `400` when `offSetPlace` is `0` or negative
- `401` when the caller is a guest, the Firebase token is invalid, or no account matches the UID
- `403` when the caller is not allowed `VIEW_MODERATION_LOGS`
- `404` when `moderationId` does not exist

## 22) Create Appeal (Authenticated)

Any authenticated role may call this endpoint. The caller must own the `CONTENT_REMOVED` discussion. Success is `201` with an empty body.

### Request

```http
POST /api/moderate/appeal
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "reportId": 11,
  "appealReason": "This was a joke, please restore."
}
```

Sets the report to `APPEAL_PENDING` and notifies admins (`APPEAL_SUBMITTED`), skipping the appellant if they are an admin.

### Response (201)

Empty body.

### Error examples

- `400` when `reportId` is missing or `appealReason` is blank
- `401` when the caller is a guest, the Firebase token is invalid, or no account matches the UID
- `403` when the report is ineligible or the caller is not the owner (`Appeal is not allowed`)
- `404` when the report does not exist (`Report not found`)
- `409` when an appeal already exists (`Appeal already exists`)

## 22b) Get Owner Deletion Notice (Authenticated)

Any authenticated role may call this endpoint. The caller must own the reported discussion. Status must be `CONTENT_REMOVED`, `APPEAL_PENDING`, `CONTENT_RESTORED`, or `APPEAL_DENIED`. `canAppeal` is true only before the owner submits.

### Request

```http
GET /api/moderate/appeal/notice?reportId=11
Authorization: Bearer <firebase_id_token>
```

### Response (200)

```json
{
  "reportId": 11,
  "reportStatus": "CONTENT_REMOVED",
  "adminReason": "Does not belong on this wall.",
  "report": {
    "targetType": "DISCUSSION",
    "discussion": {
      "discussionId": 301,
      "userId": 8,
      "username": "alex",
      "parentDiscussionId": null,
      "comment": "hello",
      "videoURL": null,
      "createdDate": "2026-08-16T10:00:00"
    },
    "climbingProblem": null,
    "wallSection": null,
    "user": null,
    "reporters": [
      {
        "reportId": 11,
        "reporter": null,
        "categoryName": "SPAM",
        "reportReason": "Spammy",
        "createdAt": "2026-08-16T10:05:00Z"
      }
    ]
  },
  "appealStatus": null,
  "canAppeal": true,
  "appeal": null
}
```

The UI at `/appeals?reportId=` uses this payload for the deletion reason, content summary, report category/reason, one-time appeal form, and (when present) the nested `AppealDTO`. `reporters[].reporter` is `null` for the owner. Admins view user appeals on `/appeal-queue` via `GET /api/moderate/appeal` (`AppealDTO`), not this notice endpoint.

When an appeal exists, `appeal` is an `AppealDTO` (`appealId`, `report`, `appealUser`, `appealReason`) matching section 23.
### Error examples

- `401` when the caller is a guest, the Firebase token is invalid, or no account matches the UID
- `403` when the report is ineligible or the caller is not the owner (`Appeal is not allowed`)
- `404` when the report does not exist (`Report not found`)

## 23) Get Appeals (Action-gated)

Requires `VIEW_APPEALS`. With no `appealId`, the response is OPEN appeals newest-first. With `appealId`, the response is that one row (any status). Appeals filed by the viewing admin are omitted from the queue and treated as missing on get-by-id.

### Request — queue

```http
GET /api/moderate/appeal
Authorization: Bearer <firebase_id_token>
```

### Request — one row

```http
GET /api/moderate/appeal?appealId=7
Authorization: Bearer <firebase_id_token>
```

### Response (200)

```json
{
  "appeals": [
    {
      "appealId": 7,
      "report": {
        "targetType": "DISCUSSION",
        "discussion": {
          "discussionId": 301,
          "userId": 8,
          "username": "alex",
          "parentDiscussionId": null,
          "comment": "hello",
          "videoURL": null,
          "createdDate": "2026-08-16T10:00:00"
        },
        "climbingProblem": null,
        "wallSection": null,
        "user": null,
        "reporters": [
          {
            "reportId": 11,
            "reporter": {
              "userId": 2,
              "username": "sam",
              "email": "sam@example.com",
              "role": "CLIMBER"
            },
            "categoryName": "SPAM",
            "reportReason": "Spammy comment",
            "createdAt": "2026-08-16T15:00:00Z"
          }
        ]
      },
      "appealUser": {
        "userId": 8,
        "username": "alex",
        "email": "alex@example.com",
        "role": "CLIMBER"
      },
      "appealReason": "This was a joke, please restore."
    }
  ]
}
```

Empty queue is `200` with `"appeals": []`, not 404.

### Error examples

- `401` when the caller is a guest, the Firebase token is invalid, or no account matches the UID
- `403` when the caller is not allowed `VIEW_APPEALS`
- `404` when `appealId` / `reportId` does not exist or the appeal was filed by the viewing admin

## 24) Resolve Appeal (Action-gated)

Requires `MODERATE_APPEAL`. Success is `200` with an empty body. Only `OPEN` appeals can be decided. `OPEN` is not a valid decision status. The `/appeal-queue` detail dialog sends this body.

### Request — approve restore

```http
PATCH /api/moderate/appeal
Content-Type: application/json
Authorization: Bearer <firebase_id_token>
```

```json
{
  "appealId": 7,
  "appealStatus": "APPROVED",
  "adminReason": "Restored after review."
}
```

Approve restores the discussion, sets the report to `CONTENT_RESTORED`, writes logbook `APPEAL_APPROVED`, and notifies the owner (`CONTENT_RESTORED`).

### Request — deny

```json
{
  "appealId": 7,
  "appealStatus": "DENIED",
  "adminReason": "Removal stands."
}
```

Deny keeps the discussion deleted, sets the report to `APPEAL_DENIED`, writes logbook `APPEAL_DENIED`, and notifies the owner (`APPEAL_DENIED`).

### Response (200)

Empty body.

### Error examples

- `400` when `appealId` is missing, `appealStatus` is missing/`OPEN`, or `adminReason` is blank
- `401` when the caller is a guest, the Firebase token is invalid, or no account matches the UID
- `403` when the caller is not allowed `MODERATE_APPEAL`
- `404` when the appeal is missing / already decided / filed by the acting admin

