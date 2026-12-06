# Phase 02.1 API coverage

| capability | decision | reason |
|---|---|---|
| `GET /api/health/live` | INTEGRATE | Keep modern server discovery as the first attempt. |
| `GET /api/version` | INTEGRATE | Verify Teldrive 1.8.3 after the modern route returns HTTP 404. |
| `GET /api/auth/ws`, `POST /api/auth/login` | OPT-OUT | Phase 3 implements legacy QR sign-in and session exchange under LEGACY-02. |
| `GET /api/files`, `GET /api/files/{id}/{name}` | OPT-OUT | Phase 4 implements legacy browsing and downloads under LEGACY-03. |
| Other legacy operations | OPT-OUT | Phase 02.1 uses only the unauthenticated version check. |
