# Phase 3 API Coverage — Teldrive 2.0.14 & Teldrive 1.8.3

The Teldrive `2.0.14` operations come from `api/teldrive.openapi.yaml`, and the Teldrive `1.8.3` operations come from the audited `tgdrive/teldrive` (`d400a2df41db17ba220cd06973fc8df5c6f2854c`) specification in `.planning/phases/02.1-teldrive-1-8-3-setup-compatibility/02.1-RESEARCH.md` and `03-RESEARCH.md`.

## Teldrive 2.0.14 (`ServerApiFamily.Modern`)

| capability | decision | reason |
|---|---|---|
| `GET /health/live` | OPT-OUT | Server health/version setup probing belongs to Phase 2 (`SETUP-01`). |
| `GET /health/ready` | OPT-OUT | Readiness probing is outside Phase 3 authentication. |
| `POST /v1/auth/telegram/start` | OPT-OUT | Phone-number SMS/OTP login is deferred out of MVP-0 (`03-CONTEXT.md`). |
| `POST /v1/auth/telegram/qr/start` | INTEGRATE | Starts Modern Telegram QR sign-in flow (`AUTH-01`, `D-03`, `03-02`). |
| `POST /v1/auth/telegram/qr/poll` | INTEGRATE | Polls Modern QR state (`202` pending/`password_required` -> `200` `TokenPair`) via manual `Response<ResponseBody>` (`AUTH-01`, `03-02`). |
| `POST /v1/auth/telegram/verify-code` | OPT-OUT | Phone-number SMS/OTP code verification is deferred out of MVP-0 (`03-CONTEXT.md`). |
| `POST /v1/auth/telegram/verify-password` | INTEGRATE | Completes inline Telegram 2FA cloud password verification (`AUTH-01`, `D-05`, `03-02`). |
| `POST /v1/auth/refresh` | INTEGRATE | Serialized single-attempt `TokenPair` rotation on `401` before session expiry (`AUTH-03`, `D-10`, `03-01`, `03-02`). |
| `POST /v1/auth/cookie/telegram/verify-code` | OPT-OUT | Browser HttpOnly cookie auth is unused; Android uses `TokenPair` + Tink DataStore (`D-10`). |
| `POST /v1/auth/cookie/telegram/verify-password` | OPT-OUT | Browser HttpOnly cookie auth is unused; Android uses `TokenPair` + Tink DataStore (`D-10`). |
| `POST /v1/auth/cookie/telegram/qr/poll` | OPT-OUT | Browser HttpOnly cookie auth is unused; Android uses `TokenPair` + Tink DataStore (`D-10`). |
| `POST /v1/auth/cookie/refresh` | OPT-OUT | Browser HttpOnly cookie refresh is unused; Android uses `POST /v1/auth/refresh`. |
| `POST /v1/auth/cookie/logout` | OPT-OUT | Browser HttpOnly cookie logout is unused; Android uses `POST /v1/auth/logout`. |
| `GET /v1/me` | INTEGRATE | Pre-save `X-Api-Key` / `Bearer` JWT verification (`AUTH-02`, `D-09`) and `Verify session` check (`D-13`, `03-02`, `03-04`). |
| `GET /v1/me/photo` | OPT-OUT | User avatar display falls outside MVP-0 authentication. |
| `GET /v1/me/preferences` | OPT-OUT | Web UI preferences fall outside MVP-0 authentication. |
| `PATCH /v1/me/preferences` | OPT-OUT | Web UI preferences fall outside MVP-0 authentication. |
| `POST /v1/auth/logout` | INTEGRATE | Best-effort `TokenPair` revocation on explicit **Sign out** / **Change server** (`D-13`, `03-02`, `03-04`). |
| `GET /v1/users/search` | OPT-OUT | Sharing and user search fall outside Phase 3 authentication. |
| `GET /v1/admin/users` | OPT-OUT | Admin user management falls outside Phase 3 authentication. |
| `PATCH /v1/admin/users/{userId}` | OPT-OUT | Admin user management falls outside Phase 3 authentication. |
| `POST /v1/admin/users/{userId}/revoke-access` | OPT-OUT | Admin user management falls outside Phase 3 authentication. |
| `GET /v1/api-keys` | OPT-OUT | In-app API key creation/listing falls outside Phase 3 sign-in (`AUTH-02` accepts pasted keys). |
| `POST /v1/api-keys` | OPT-OUT | In-app API key creation falls outside Phase 3 sign-in. |
| `DELETE /v1/api-keys/{apiKeyId}` | OPT-OUT | In-app API key revocation falls outside Phase 3 sign-in. |
| `GET /v1/sessions` | OPT-OUT | Multi-session management UI falls outside Phase 3 authentication. |
| `DELETE /v1/sessions/{sessionId}` | OPT-OUT | Multi-session management UI falls outside Phase 3 authentication. |
| `GET /v1/channels` | OPT-OUT | Channel management belongs to post-MVP-0 upload phases (`v0.4.0`). |
| `POST /v1/channels` | OPT-OUT | Channel management belongs to post-MVP-0 upload phases (`v0.4.0`). |
| `GET /v1/channels/discover` | OPT-OUT | Channel management belongs to post-MVP-0 upload phases (`v0.4.0`). |
| `POST /v1/channels/sync` | OPT-OUT | Channel management belongs to post-MVP-0 upload phases (`v0.4.0`). |
| `POST /v1/channels/{channelId}/select` | OPT-OUT | Channel management belongs to post-MVP-0 upload phases (`v0.4.0`). |
| `DELETE /v1/channels/{channelId}` | OPT-OUT | Channel management belongs to post-MVP-0 upload phases (`v0.4.0`). |
| `GET /v1/bots` | OPT-OUT | Bot provisioning falls outside Phase 3 authentication. |
| `POST /v1/bots` | OPT-OUT | Bot provisioning falls outside Phase 3 authentication. |
| `POST /v1/bots/provision` | OPT-OUT | Bot provisioning falls outside Phase 3 authentication. |
| `POST /v1/bots/{botId}/provision` | OPT-OUT | Bot provisioning falls outside Phase 3 authentication. |
| `DELETE /v1/bots/{botId}` | OPT-OUT | Bot provisioning falls outside Phase 3 authentication. |
| `POST /v1/events/ticket` | OPT-OUT | Real-time SSE events fall outside Phase 3 authentication. |
| `GET /v1/events` | OPT-OUT | Real-time SSE events fall outside Phase 3 authentication. |
| `GET /v1/files` | OPT-OUT | Modern folder browsing belongs to Phase 4 (`FILES-01`, `FILES-02`). |
| `POST /v1/files/bookmarks` | OPT-OUT | File bookmarks and mutations fall outside Phase 3 authentication (`v0.3.0+`). |
| `DELETE /v1/files/bookmarks` | OPT-OUT | File bookmarks and mutations fall outside Phase 3 authentication (`v0.3.0+`). |
| `GET /v1/files/{fileId}` | OPT-OUT | File metadata belongs to Phase 4 / `v0.3.0+`. |
| `PATCH /v1/files/{fileId}` | OPT-OUT | File mutations belong to `v0.3.0+`. |
| `DELETE /v1/files/{fileId}` | OPT-OUT | File mutations belong to `v0.3.0+`. |
| `POST /v1/files/{fileId}/move` | OPT-OUT | File mutations belong to `v0.3.0+`. |
| `POST /v1/files/{fileId}/copy` | OPT-OUT | File mutations belong to `v0.3.0+`. |
| `POST /v1/files/{fileId}/restore` | OPT-OUT | File mutations belong to `v0.3.0+`. |
| `DELETE /v1/files/{fileId}/purge` | OPT-OUT | File mutations belong to `v0.3.0+`. |
| `DELETE /v1/files/trash` | OPT-OUT | File mutations belong to `v0.3.0+`. |
| `GET /v1/files/{fileId}/content/{fileName}` | OPT-OUT | Streaming file downloads belong to Phase 4 (`FILES-03`). |
| `HEAD /v1/files/{fileId}/content/{fileName}` | OPT-OUT | Streaming file downloads belong to Phase 4 (`FILES-03`). |
| `GET /v1/files/{fileId}/content` | OPT-OUT | Streaming file downloads belong to Phase 4 (`FILES-03`). |
| `HEAD /v1/files/{fileId}/content` | OPT-OUT | Streaming file downloads belong to Phase 4 (`FILES-03`). |
| `GET /v1/files/{fileId}/view-state` | OPT-OUT | Playback/view state belongs to `v1.0.0`. |
| `PUT /v1/files/{fileId}/view-state` | OPT-OUT | Playback/view state belongs to `v1.0.0`. |
| `DELETE /v1/files/{fileId}/view-state` | OPT-OUT | Playback/view state belongs to `v1.0.0`. |
| `POST /v1/files/bulk/move` | OPT-OUT | Bulk file mutations belong to `v0.3.0+`. |
| `POST /v1/files/bulk/trash` | OPT-OUT | Bulk file mutations belong to `v0.3.0+`. |
| `GET /v1/files/statistics/categories` | OPT-OUT | Storage/category statistics fall outside Phase 3 authentication. |
| `GET /v1/files/statistics/drive` | OPT-OUT | Storage/drive statistics fall outside Phase 3 authentication. |
| `POST /v1/folders` | OPT-OUT | Folder creation belongs to `v0.3.0+`. |
| `GET /v1/uploads` | OPT-OUT | Background uploads belong to `v0.4.0`. |
| `POST /v1/uploads` | OPT-OUT | Background uploads belong to `v0.4.0`. |
| `GET /v1/uploads/statistics` | OPT-OUT | Background uploads belong to `v0.4.0`. |
| `POST /v1/uploads/imports` | OPT-OUT | Background uploads belong to `v0.4.0`. |
| `GET /v1/uploads/{uploadId}` | OPT-OUT | Background uploads belong to `v0.4.0`. |
| `DELETE /v1/uploads/{uploadId}` | OPT-OUT | Background uploads belong to `v0.4.0`. |
| `GET /v1/uploads/{uploadId}/parts` | OPT-OUT | Background uploads belong to `v0.4.0`. |
| `PUT /v1/uploads/{uploadId}/parts/{partNo}` | OPT-OUT | Background uploads belong to `v0.4.0`. |
| `POST /v1/uploads/{uploadId}/complete` | OPT-OUT | Background uploads belong to `v0.4.0`. |
| `POST /v1/files/{fileId}/shares` | OPT-OUT | Share-link management belongs to `v1.0.0`. |
| `GET /v1/files/{fileId}/shares` | OPT-OUT | Share-link management belongs to `v1.0.0`. |
| `PATCH /v1/shares/{shareId}` | OPT-OUT | Share-link management belongs to `v1.0.0`. |
| `DELETE /v1/shares/{shareId}` | OPT-OUT | Share-link management belongs to `v1.0.0`. |
| `POST /v1/files/{fileId}/grants` | OPT-OUT | Share-link grants belong to `v1.0.0`. |
| `GET /v1/files/{fileId}/grants` | OPT-OUT | Share-link grants belong to `v1.0.0`. |
| `PATCH /v1/grants/{grantId}` | OPT-OUT | Share-link grants belong to `v1.0.0`. |
| `DELETE /v1/grants/{grantId}` | OPT-OUT | Share-link grants belong to `v1.0.0`. |
| `GET /v1/shared` | OPT-OUT | Shared-drive views belong to `v1.0.0`. |
| `GET /v1/shared/with-me` | OPT-OUT | Shared-drive views belong to `v1.0.0`. |
| `POST /v1/public/shares/{token}/download-session` | OPT-OUT | Public shares are outside MVP-0 (`01-03` OpenAPI exclusion). |
| `GET /v1/public/shares/{token}` | OPT-OUT | Public shares are outside MVP-0. |
| `GET /v1/public/shares/{token}/files` | OPT-OUT | Public shares are outside MVP-0. |
| `GET /v1/public/shares/{token}/files/{fileId}/content/{fileName}` | OPT-OUT | Public shares are outside MVP-0. |
| `HEAD /v1/public/shares/{token}/files/{fileId}/content/{fileName}` | OPT-OUT | Public shares are outside MVP-0. |
| `GET /v1/public/shares/{token}/content/{fileName}` | OPT-OUT | Public shares are outside MVP-0. |
| `HEAD /v1/public/shares/{token}/content/{fileName}` | OPT-OUT | Public shares are outside MVP-0. |
| `GET /v1/public/shares/{token}/files/{fileId}/content` | OPT-OUT | Public shares are outside MVP-0. |
| `HEAD /v1/public/shares/{token}/files/{fileId}/content` | OPT-OUT | Public shares are outside MVP-0. |
| `GET /v1/public/shares/{token}/content` | OPT-OUT | Public shares are outside MVP-0. |
| `HEAD /v1/public/shares/{token}/content` | OPT-OUT | Public shares are outside MVP-0. |
| `POST /v1/public/shares/{token}/folders` | OPT-OUT | Public shares are outside MVP-0. |
| `PATCH /v1/public/shares/{token}/files/{fileId}` | OPT-OUT | Public shares are outside MVP-0. |
| `DELETE /v1/public/shares/{token}/files/{fileId}` | OPT-OUT | Public shares are outside MVP-0. |
| `POST /v1/public/shares/{token}/uploads` | OPT-OUT | Public shares are outside MVP-0. |
| `PUT /v1/public/shares/{token}/uploads/{uploadId}/parts/{partNo}` | OPT-OUT | Public shares are outside MVP-0. |
| `POST /v1/public/shares/{token}/uploads/{uploadId}/complete` | OPT-OUT | Public shares are outside MVP-0. |
| `DELETE /v1/public/shares/{token}/uploads/{uploadId}` | OPT-OUT | Public shares are outside MVP-0. |
| `GET /v1/jobs` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `POST /v1/jobs` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `GET /v1/jobs/statistics` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `GET /v1/jobs/queues` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `POST /v1/jobs/queues/{queue}/pause` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `POST /v1/jobs/queues/{queue}/resume` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `DELETE /v1/jobs/purge` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `GET /v1/jobs/{jobId}` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `DELETE /v1/jobs/{jobId}` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `POST /v1/jobs/{jobId}/cancel` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `POST /v1/jobs/{jobId}/retry` | OPT-OUT | Background job administration falls outside Phase 3 authentication. |
| `GET /v1/periodic-jobs` | OPT-OUT | Periodic job administration falls outside Phase 3 authentication. |
| `POST /v1/periodic-jobs` | OPT-OUT | Periodic job administration falls outside Phase 3 authentication. |
| `GET /v1/periodic-jobs/catalog` | OPT-OUT | Periodic job administration falls outside Phase 3 authentication. |
| `POST /v1/periodic-jobs/reset` | OPT-OUT | Periodic job administration falls outside Phase 3 authentication. |
| `PUT /v1/periodic-jobs/{periodicJobId}` | OPT-OUT | Periodic job administration falls outside Phase 3 authentication. |
| `DELETE /v1/periodic-jobs/{periodicJobId}` | OPT-OUT | Periodic job administration falls outside Phase 3 authentication. |
| `POST /v1/periodic-jobs/{periodicJobId}/run` | OPT-OUT | Periodic job administration falls outside Phase 3 authentication. |
| `POST /v1/periodic-jobs/{periodicJobId}/pause` | OPT-OUT | Periodic job administration falls outside Phase 3 authentication. |
| `POST /v1/periodic-jobs/{periodicJobId}/resume` | OPT-OUT | Periodic job administration falls outside Phase 3 authentication. |
| `GET /v1/storage/stats` | OPT-OUT | Storage statistics fall outside Phase 3 authentication. |

## Teldrive 1.8.3 (`ServerApiFamily.Legacy183`)

| capability | decision | reason |
|---|---|---|
| `GET /api/version` | OPT-OUT | Legacy `1.8.3` version detection belongs to Phase 02.1 (`LEGACY-01`). |
| `GET /api/auth/ws` (WebSocket) | INTEGRATE | Teldrive `1.8.3` WebSocket QR and inline 2FA flow (`LEGACY-02`, `D-05`, `D-11`, `03-03`). |
| `POST /api/auth/login` | INTEGRATE | Exchanges `SessionCreate` for `204` + `Set-Cookie: access_token` bound to origin (`LEGACY-02`, `D-12`, `03-03`). |
| `GET /api/files` (`?page=1&limit=1`) | INTEGRATE | Primary `Verify session` auth probe returning `401` on revoked `access_token` (`LEGACY-02`, `D-13`, `03-03`); full paging belongs to Phase 4 (`LEGACY-03`). |
| `GET /api/auth/session` | INTEGRATE | Optional post-`200` user display name/username metadata lookup during `Verify session` (`D-13`, `03-03`). |
| `POST /api/auth/logout` | INTEGRATE | Best-effort `1.8.3` session revocation on explicit **Sign out** / **Change server** (`D-13`, `03-03`, `03-04`). |
| `GET /api/files/{id}/{name}` & other `1.8.3` routes | OPT-OUT | Legacy downloads (`LEGACY-03`) belong to Phase 4; remaining `1.8.3` routes fall outside MVP-0 auth. |
