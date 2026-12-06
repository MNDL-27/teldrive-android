# Phase 2 API Coverage — Teldrive 2.0.14

The operation list comes from `api/teldrive.openapi.yaml`. Phase 2 adds the setup probe. The shared transport and session plumbing support the feature calls in later phases.

| capability | decision | reason |
|---|---|---|
| `GET /health/live` | INTEGRATE | Phase 2 setup liveness and compatibility probe for SETUP-01. |
| `GET /health/ready` | OPT-OUT | Setup uses the liveness endpoint. |
| `POST /v1/auth/telegram/start` | OPT-OUT | Authentication flows belong to Phase 3. |
| `POST /v1/auth/telegram/qr/start` | OPT-OUT | Authentication flows belong to Phase 3. |
| `POST /v1/auth/telegram/qr/poll` | OPT-OUT | Authentication flows belong to Phase 3. |
| `POST /v1/auth/telegram/verify-code` | OPT-OUT | Authentication flows belong to Phase 3. |
| `POST /v1/auth/telegram/verify-password` | OPT-OUT | Authentication flows belong to Phase 3. |
| `POST /v1/auth/refresh` | OPT-OUT | Authentication flows belong to Phase 3. |
| `POST /v1/auth/cookie/telegram/verify-code` | OPT-OUT | Authentication flows belong to Phase 3. |
| `POST /v1/auth/cookie/telegram/verify-password` | OPT-OUT | Authentication flows belong to Phase 3. |
| `POST /v1/auth/cookie/telegram/qr/poll` | OPT-OUT | Authentication flows belong to Phase 3. |
| `POST /v1/auth/cookie/refresh` | OPT-OUT | Authentication flows belong to Phase 3. |
| `POST /v1/auth/cookie/logout` | OPT-OUT | Authentication flows belong to Phase 3. |
| `GET /v1/me` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/me/photo` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/me/preferences` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `PATCH /v1/me/preferences` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/auth/logout` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/users/search` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/admin/users` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `PATCH /v1/admin/users/{userId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/admin/users/{userId}/revoke-access` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/api-keys` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/api-keys` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/api-keys/{apiKeyId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/sessions` | OPT-OUT | Phase 2 manages local session state and storage. |
| `DELETE /v1/sessions/{sessionId}` | OPT-OUT | Phase 2 manages local session state and storage. |
| `GET /v1/channels` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/channels` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/channels/discover` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/channels/sync` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/channels/{channelId}/select` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/channels/{channelId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/bots` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/bots` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/bots/provision` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/bots/{botId}/provision` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/bots/{botId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/events/ticket` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/events` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/files` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `POST /v1/files/bookmarks` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `DELETE /v1/files/bookmarks` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `GET /v1/files/{fileId}` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `PATCH /v1/files/{fileId}` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `DELETE /v1/files/{fileId}` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `POST /v1/files/{fileId}/move` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `POST /v1/files/{fileId}/copy` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `POST /v1/files/{fileId}/restore` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `DELETE /v1/files/{fileId}/purge` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `DELETE /v1/files/trash` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `GET /v1/files/{fileId}/content/{fileName}` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `HEAD /v1/files/{fileId}/content/{fileName}` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `GET /v1/files/{fileId}/content` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `HEAD /v1/files/{fileId}/content` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `GET /v1/files/{fileId}/view-state` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `PUT /v1/files/{fileId}/view-state` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `DELETE /v1/files/{fileId}/view-state` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `POST /v1/files/bulk/move` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `POST /v1/files/bulk/trash` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `GET /v1/files/statistics/categories` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `GET /v1/files/statistics/drive` | OPT-OUT | Phase 4 covers file browsing and downloads. File mutations belong to later releases. |
| `POST /v1/folders` | OPT-OUT | Folder functionality belongs to the file feature phases. |
| `GET /v1/uploads` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/uploads` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/uploads/statistics` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/uploads/imports` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/uploads/{uploadId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/uploads/{uploadId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/uploads/{uploadId}/parts` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `PUT /v1/uploads/{uploadId}/parts/{partNo}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/uploads/{uploadId}/complete` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/files/{fileId}/shares` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/files/{fileId}/shares` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `PATCH /v1/shares/{shareId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/shares/{shareId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/files/{fileId}/grants` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/files/{fileId}/grants` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `PATCH /v1/grants/{grantId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/grants/{grantId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/shared` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/shared/with-me` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/public/shares/{token}/download-session` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/public/shares/{token}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/public/shares/{token}/files` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/public/shares/{token}/files/{fileId}/content/{fileName}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `HEAD /v1/public/shares/{token}/files/{fileId}/content/{fileName}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/public/shares/{token}/content/{fileName}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `HEAD /v1/public/shares/{token}/content/{fileName}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/public/shares/{token}/files/{fileId}/content` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `HEAD /v1/public/shares/{token}/files/{fileId}/content` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/public/shares/{token}/content` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `HEAD /v1/public/shares/{token}/content` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/public/shares/{token}/folders` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `PATCH /v1/public/shares/{token}/files/{fileId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/public/shares/{token}/files/{fileId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/public/shares/{token}/uploads` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `PUT /v1/public/shares/{token}/uploads/{uploadId}/parts/{partNo}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/public/shares/{token}/uploads/{uploadId}/complete` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/public/shares/{token}/uploads/{uploadId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/jobs` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/jobs` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/jobs/statistics` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/jobs/queues` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/jobs/queues/{queue}/pause` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/jobs/queues/{queue}/resume` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/jobs/purge` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/jobs/{jobId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/jobs/{jobId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/jobs/{jobId}/cancel` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/jobs/{jobId}/retry` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/periodic-jobs` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/periodic-jobs` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/periodic-jobs/catalog` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/periodic-jobs/reset` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `PUT /v1/periodic-jobs/{periodicJobId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `DELETE /v1/periodic-jobs/{periodicJobId}` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/periodic-jobs/{periodicJobId}/run` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/periodic-jobs/{periodicJobId}/pause` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `POST /v1/periodic-jobs/{periodicJobId}/resume` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
| `GET /v1/storage/stats` | OPT-OUT | This capability falls outside the Phase 2 setup and session foundation. |
