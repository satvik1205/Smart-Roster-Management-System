# Smart Roster Management System

A working roster platform for a multi-brand customer-experience operation. The
system models pods, employees, brands, processes and assignments, then generates a
monthly roster, detects coverage and rule conflicts, supports audited human edits,
and shows the result at company, pod, brand, process and personal-week level.

Phases 1-4 delivered the application. Phase 5 adds the deployment artifacts, final
documentation, a demo script and a polish audit. The backend is Spring Boot 3.5 /
PostgreSQL; the frontend is Vite + React + TypeScript + Tailwind.

> **Deployment status:** the application is ready to deploy, but the live URLs are
> placeholders until the Render and Vercel projects are created. Replace the values
> in [Deployment URLs](#deployment-urls) and the submission checklist before sending
> the assignment.

---

## Live deployment

| Piece | Host | Placeholder URL |
| --- | --- | --- |
| Frontend | Vercel | `https://<VERCEL_APP>.vercel.app` |
| Backend API | Render | `https://<RENDER_SERVICE>.onrender.com/api/v1` |
| Database | Neon | `postgresql://<NEON_HOST>/neondb` (not public) |

The exact deployment steps are in [Deployment](#deployment). The demo account and
walkthrough are in [DEMO_SCRIPT.md](./DEMO_SCRIPT.md).

---

## Stack

| Layer | Choice |
| --- | --- |
| Backend | Spring Boot 3.5.16, Java 17 bytecode, Spring Security, Spring Data JPA |
| Database | PostgreSQL 16 (Docker locally, Neon in the cloud) |
| Auth | JJWT 0.12.6, HMAC-SHA256 access token + rotating refresh token |
| Build | Maven Wrapper / Maven 3.9, Maven Surefire |
| Frontend | React 18.3, TypeScript 5.7, Vite 5.4, Tailwind 3.4 |
| Routing | React Router 6 |
| Fonts / UI | IBM Plex Sans + IBM Plex Mono, teal / amber / rust on paper |
| Deployment | Multi-stage Docker image on Render, static SPA on Vercel |

No H2, Flyway, Axios, Zustand or JPA entities on the wire. The schema is created by
Hibernate `ddl-auto` because this is a pre-production build. CORS allows only exact
configured origins and never a wildcard with credentials.

---

## Architecture

```mermaid
flowchart LR
    subgraph Client["Browser"]
        U["Admin / Pod lead / Employee"]
        SPA["React SPA<br/>Vite + TypeScript + Tailwind<br/>IBM Plex design system"]
    end

    subgraph Vercel["Vercel"]
        STATIC["Static build<br/>dist/ + SPA rewrite"]
    end

    subgraph Render["Render (Docker)"]
        API["Spring Boot API<br/>JWT filter · AccessGuard<br/>DTO-only controllers"]
        ENGINE["Roster engine<br/>generator · validation<br/>manual edits · simulation"]
    end

    subgraph Neon["Neon PostgreSQL"]
        DB[("PostgreSQL 16<br/>employees · brands · pods<br/>assignments · rosters<br/>conflicts · audit log")]
    end

    U -->|HTTPS| STATIC
    STATIC -->|serves SPA| SPA
    SPA -->|"fetch /api/v1<br/>Bearer access token"| API
    API --> ENGINE
    API -->|"JPA / JDBC<br/>sslmode=require"| DB
```

Request flow:

1. Vercel serves the built SPA and rewrites unknown paths to `index.html`, so deep
   links such as `/roster/pods/2?month=2026-12` survive a refresh.
2. The SPA calls the Render API through `VITE_API_BASE_URL` using the shared
   `apiClient` fetch wrapper. The access token travels in the `Authorization` header.
3. Spring Security validates the JWT, `AccessGuard` re-checks the caller's scope,
   and services map DTOs inside transactions.
4. The roster engine reads assignments, operating rules, availability, approved
   leave and public holidays, writes entries, and stores the result of the single
   `RosterValidationService.recompute` pass as conflicts.

---

## Repository layout

```text
.
├── backend/
│   ├── src/main/java/com/datastraw/roster/
│   │   ├── config/        Security, CORS, Clock, PasswordEncoder
│   │   ├── domain/        JPA entities and enums
│   │   ├── dto/           Request/response records (no entity serialization)
│   │   ├── repository/    Spring Data repositories
│   │   ├── security/      JwtService, filters, AccessGuard, AuthPrincipal
│   │   ├── seed/          DataSeeder (dev/test profiles)
│   │   ├── service/       Auth, master data, roster engine, views and edits
│   │   └── web/           REST controllers, ApiException, GlobalExceptionHandler
│   ├── src/test/java/     Unit tests and full-context integration tests
│   ├── Dockerfile         Multi-stage Spring Boot image (build context is backend/)
│   ├── .dockerignore      Backend build-context excludes (keeps pom.xml and src/)
│   └── pom.xml
├── frontend/
│   ├── src/api/           Fetch wrapper, token storage, refresh-once retry
│   ├── src/components/    Shared UI, roster grid, dialogs, conflict panel
│   ├── src/context/       AuthContext session bootstrap
│   ├── src/layouts/       Role-aware application shell
│   ├── src/lib/           Month, weekday and roster display helpers
│   ├── src/pages/         All route screens
│   ├── vercel.json        Vercel build, SPA rewrite, security headers
│   └── vite.config.ts     Dev proxy /api -> localhost:8080
├── .dockerignore          Repo-root Docker ignores (not used by the backend context)
├── docker-compose.yml     PostgreSQL 16 + backend for local Docker
├── .env.example           Every environment variable, including deployment aliases
├── DEMO_SCRIPT.md         3-5 minute recorded walkthrough
├── DESIGN.md              Data model, access matrix, design rationale
└── AGENTS.md              Contribution conventions
```

---

## Prerequisites

- JDK 17 or newer (the build targets Java 17; it has also been built on JDK 25)
- Node.js 20 or newer and npm
- PostgreSQL 13 or newer, or Docker Desktop
- Free ports `5432` (database), `8080` (API) and `5173` (Vite)

---

## Local setup

### 1. Start PostgreSQL

With Docker:

```bash
docker compose up -d postgres
```

Or use an existing local PostgreSQL and create the database:

```sql
CREATE DATABASE smart_roster;
```

Defaults are `postgres` / `root` on `localhost:5432`; all values are environment
overridable. If your local credentials differ, set `DATASOURCE_URL`,
`DATASOURCE_USERNAME` and `DATASOURCE_PASSWORD` before starting the backend.

### 2. Run the backend

Windows PowerShell:

```powershell
cd backend
$env:SPRING_PROFILES_ACTIVE = "dev"
.\mvnw.cmd spring-boot:run
```

macOS / Linux:

```bash
cd backend
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
```

The API listens on <http://localhost:8080>. The `dev` profile seeds the demo
organisation on the first start only. If `app_users` already has rows, seeding is
skipped. The API health check is any authenticated endpoint; unauthenticated calls
return `401`, which is expected.

### 3. Run the frontend

```bash
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173>. Vite proxies `/api` to `http://localhost:8080`, so the
default relative `VITE_API_BASE_URL=/api/v1` needs no CORS configuration locally.

### 4. Sign in

| Role | Email | Password |
| --- | --- | --- |
| Admin | `admin@datastraw.test` | `Admin@123` |
| Pod lead | `lead1@datastraw.test` ... `lead5@datastraw.test` | `Lead@123` |
| Employee | `emp1@datastraw.test` ... `emp30@datastraw.test` | `Emp@123` |

---

## Docker setup

The `backend/Dockerfile` builds the Spring Boot jar with Maven and runs it as a
non-root user on a Java 17 JRE. Its build context is the `backend/` directory, so the
`COPY` sources are `pom.xml` and `src` rather than `backend/pom.xml`. The
`docker-compose.yml` starts PostgreSQL 16 and the backend together; the frontend
continues to run with `npm run dev` or on Vercel.

```bash
# Build and start PostgreSQL + the API
docker compose up --build

# Follow logs
docker compose logs -f backend

# Stop the stack but keep the database volume
docker compose down

# Stop and delete the local database volume
docker compose down -v
```

The API is available at <http://localhost:8080>. The compose backend receives the
internal database hostname (`postgres`), so it does not use the host-side
`DATASOURCE_URL` from `.env`. It uses `POSTGRES_DB`, `POSTGRES_USER`,
`POSTGRES_PASSWORD`, `JWT_SECRET` and `CORS_ORIGINS` from `.env`, with working
defaults when `.env` is absent. `SPRING_PROFILES_ACTIVE=dev` seeds the demo data.

To build the image directly (the context must be `backend/`):

```bash
docker build -t smart-roster-backend ./backend
docker run --rm -p 8080:8080 \
  -e PORT=8080 \
  -e SPRING_PROFILES_ACTIVE=dev \
  -e DATASOURCE_URL="jdbc:postgresql://host.docker.internal:5432/smart_roster" \
  -e DATASOURCE_USERNAME=postgres \
  -e DATASOURCE_PASSWORD=root \
  -e JWT_SECRET="replace-with-a-32-byte-secret" \
  -e CORS_ORIGINS="http://localhost:5173" \
  smart-roster-backend
```

---

## Environment variables

`.env.example` is the single template. The four deployment-critical names are
present exactly as required:

| Variable | Required | Local default | Purpose |
| --- | --- | --- | --- |
| `DATASOURCE_URL` | Yes | `jdbc:postgresql://localhost:5432/smart_roster` | JDBC URL. Neon needs `jdbc:postgresql://...?sslmode=require`. |
| `JWT_SECRET` | Yes | dev-only value | HMAC key, at least 32 bytes. Replace it for every shared deployment. |
| `CORS_ORIGINS` | Yes | `http://localhost:5173` | Comma-separated exact origins. No wildcard. |
| `VITE_API_BASE_URL` | Yes | `/api/v1` | Frontend API base. On Vercel use the Render URL + `/api/v1`. |

Optional backend variables:

| Variable | Default | Purpose |
| --- | --- | --- |
| `DATASOURCE_USERNAME` | `postgres` | Database user |
| `DATASOURCE_PASSWORD` | `root` | Database password |
| `SPRING_PROFILES_ACTIVE` | none | `dev` seeds the demo organisation |
| `SPRING_JPA_DDL_AUTO` | `update` | Hibernate schema mode |
| `PORT` | `8080` | Render injects this; the Docker entrypoint also honours it |
| `SERVER_PORT` | `8080` | Backward-compatible local alias |
| `JWT_ACCESS_EXPIRY` | `900000` (15 min) | Access token lifetime, ms |
| `JWT_REFRESH_EXPIRY` | `1209600000` (14 days) | Refresh token lifetime, ms |
| `RATE_LIMIT_MAX_REQUESTS` | `20` | Auth requests per client IP per window |
| `RATE_LIMIT_WINDOW_SECONDS` | `60` | Rate-limit window |

`DATASOURCE_*`, `CORS_ORIGINS` and `PORT` take precedence. The Spring-style
`SPRING_DATASOURCE_*`, `CORS_ALLOWED_ORIGINS` and `SERVER_PORT` names remain as
fallbacks, so an existing environment keeps working.

Vite reads environment files from `frontend/`, not the repository root. For local
overrides create `frontend/.env.local` with `VITE_API_BASE_URL=/api/v1`. On Vercel,
set the variable in the project settings. Never commit a real `.env` or secret.

---

## Deployment

The recommended free-tier layout is **Neon** for PostgreSQL, **Render** for the
Spring Boot API and **Vercel** for the SPA.

### 1. Create the Neon database

1. Sign in to <https://neon.tech> and create a project, for example
   `smart-roster`. Choose a region close to the Render service.
2. Open the project dashboard and copy the pooled connection string. It looks like
   `postgresql://neondb_owner:<password>@<host>/neondb?sslmode=require`.
3. Convert it to a JDBC URL and record the credentials:

   ```text
   DATASOURCE_URL=jdbc:postgresql://<host>/neondb?sslmode=require
   DATASOURCE_USERNAME=neondb_owner
   DATASOURCE_PASSWORD=<password>
   ```

4. No migration step is needed. Hibernate `ddl-auto=update` creates the schema on
   the first backend start. With `SPRING_PROFILES_ACTIVE=dev` the demo data is
   seeded if `app_users` is empty. This is a demo convenience, not production
   hardening.

### 2. Deploy the backend on Render

1. Push the repository to GitHub.
2. In Render choose **New > Web Service** and connect the repository.
3. Configure the service:
   - **Language / runtime:** Docker
   - **Root Directory:** `backend`
   - **Dockerfile Path:** `./Dockerfile` (relative to the Root Directory; leaving it
     blank uses `Dockerfile` in that directory)
   - **Docker Build Context Directory:** `.` under **Advanced** (relative to the Root
     Directory, so the context is `backend/`; leaving it blank also defaults to the
     Root Directory)
   - **Instance type:** free is enough for the demo
   - **Health check path:** leave empty (the API returns `401` without a token)

   The Root Directory is what makes the context `backend/`. That is why
   `backend/Dockerfile` uses `COPY pom.xml` and `COPY src` instead of
   `COPY backend/pom.xml`: a Docker service on Render cannot read files above its
   Root Directory, so `backend/pom.xml` does not exist inside this context.
4. Add environment variables:

   | Key | Value |
   | --- | --- |
   | `DATASOURCE_URL` | Neon JDBC URL from step 1 |
   | `DATASOURCE_USERNAME` | Neon role |
   | `DATASOURCE_PASSWORD` | Neon password |
   | `JWT_SECRET` | Random 32+ byte secret |
   | `CORS_ORIGINS` | `https://<VERCEL_APP>.vercel.app` (add every exact origin) |
   | `SPRING_PROFILES_ACTIVE` | `dev` for seeded demo data; omit for an empty database |
   | `SPRING_JPA_DDL_AUTO` | `update` |

5. Deploy. Render builds the multi-stage Dockerfile, sets `PORT`, and the
   entrypoint starts Spring on that port. The first request after an idle period
   can take 30-60 seconds on the free instance.
6. Verify:

   ```bash
   curl -i https://<RENDER_SERVICE>.onrender.com/api/v1/auth/me
   # expected: HTTP 401 with code UNAUTHORIZED
   curl -s -X POST https://<RENDER_SERVICE>.onrender.com/api/v1/auth/login \
     -H "Content-Type: application/json" \
     -d '{"email":"admin@datastraw.test","password":"Admin@123"}'
   # expected: 200 with accessToken and refreshToken
   ```

### 3. Deploy the frontend on Vercel

1. In Vercel choose **Add New > Project** and import the same repository.
2. Set **Root Directory** to `frontend`. Vercel detects Vite; `frontend/vercel.json`
   supplies the build command, output directory, SPA rewrite and security headers.
3. Add the environment variable:

   ```text
   VITE_API_BASE_URL=https://<RENDER_SERVICE>.onrender.com/api/v1
   ```

   Vite embeds this at build time, so redeploy after changing it.
4. Deploy. Open the production URL and sign in with the demo admin.
5. Add the final Vercel origin to the Render `CORS_ORIGINS` value, then redeploy or
   restart the backend. A wildcard is not supported because credentials are sent.

### 4. Optional: custom domains

Add the custom frontend domain in Vercel and the custom API domain in Render, then
put the exact frontend origin in `CORS_ORIGINS` and the exact API origin in
`VITE_API_BASE_URL`. Update the submission checklist in this README.

---

## How the roster works

The engine is deliberately small and deterministic:

1. Iterate dates ascending, then brands by id, then processes by id.
2. For each brand/process read the operating rule. `DAYS_365` operates daily,
   `EXCEPT_HOLIDAYS` closes on published holidays, and `SUN_HOLIDAY_OFF` closes
   Sundays and holidays.
3. Build the candidate set from active employees assigned to that brand/process who
   are not on approved leave, not on a weekly off day and not already booked that
   date. Pending leave remains advisory and does not block a placement.
4. Prefer the candidate with the fewest assignments in the month, then the lowest
   employee id. A `Map<Long, Set<LocalDate>>` booking guard makes double-booking
   impossible.
5. Persist entries, then call `RosterValidationService.recompute` once. Stores the
   resulting conflicts: `NO_AVAILABLE_EMPLOYEE`, `INSUFFICIENT_COVERAGE`,
   `OVERLAP`, `RULE_VIOLATED`, `COVERAGE_GAP` (all HIGH) and
   `PREFERENCE_VIOLATED` (LOW).
6. Publishing recomputes again and returns `409 PUBLISH_BLOCKED` when HIGH
   conflicts remain unless the request explicitly overrides. Inline fixes accept
   only coverage conflicts and only a currently suggested backup. Every manual edit
   needs a non-blank override reason, writes an immutable `RosterEditLog`, and
   revalidates only the affected dates.
7. Simulation is read-only. It builds an in-memory booking map, recomputes conflicts
   and returns the affected slots and eligible backups without persisting. Applying
   a backup is a separate real edit with its own reason.

---

## Seeded data (`dev` and `test` profiles)

| Entity | Count | Notes |
| --- | ---: | --- |
| App users | 36 | 1 admin, 5 pod leads, 30 employee accounts |
| Pods | 5 | Alpha, Beta, Gamma, Delta, Epsilon - one lead each |
| Employees | 30 | Round-robin across the five pods |
| Brands | 8 | Aurora, Nimbus, Zenith, Vertex, Solstice, Meridian, Cobalt, Quartz |
| Processes | 5 | CS, ACC, RETENTION, NDR, OPS |
| Assignments | 39 | 5 on Cobalt, 4 on Quartz, 30 across six single-resource brands |
| Operating rules | 8 | One per brand, five process rules each |
| Public holidays | 5 | 2026-01-01, 01-26, 08-15, 10-02, 12-25 |
| Availability | 30 | One row per employee, two weekly off days each |
| Leave requests | 2 | One approved, one pending comp-off |

Assignment shape:

- **Cobalt** - 2 employees across CS, ACC, RETENTION, NDR and OPS.
- **Quartz** - 3 employees across CS, ACC, NDR and OPS, with a deliberate CS
  overlap (two people cover CS).
- **Aurora, Nimbus, Zenith, Vertex, Solstice, Meridian** - one employee each,
  covering all five processes.

Operating-rule shape:

- `Aurora`, `Solstice` - `DAYS_365`, minimum 1 per process.
- `Nimbus`, `Vertex`, `Cobalt` - `EXCEPT_HOLIDAYS`; Cobalt requires 2 on CS.
- `Zenith`, `Meridian`, `Quartz` - `SUN_HOLIDAY_OFF`; Quartz requires 2 on CS.

Quartz has no RETENTION assignment, so a generated month carries a legitimate
Quartz/RETENTION coverage conflict. That gap is intentional: it gives the conflict
panel and coverage report something real to explain.

Availability: employee `n` is off weekday `(n mod 5) + 1` (Monday-Friday) plus
Sunday, so `emp1` is off Monday and Sunday.

Leave: `emp29` has approved `LEAVE` on 2026-12-15 to 2026-12-16; `emp30` has a
pending `COMP_OFF` on 2026-12-10. Requests overlapping those ranges return
`409 LEAVE_OVERLAP`.

The seeder is idempotent at the database level: it exits early when any user exists.
Use a fresh database or drop the schema if you change seed definitions.

---

## API reference

All paths are prefixed with `/api/v1`. Every endpoint except login/refresh requires
`Authorization: Bearer <accessToken>`.

| Method | Path | Access | Result |
| --- | --- | --- | --- |
| GET / HEAD | `/`, `/health` | Public | 200 `{"status":"ok"}` for uptime monitors |
| POST | `/auth/login` | Public | 200 session, 401 bad credentials/disabled |
| POST | `/auth/refresh` | Public, valid refresh token | 200 rotated session |
| GET | `/auth/me` | Authenticated | 200 current user |
| POST | `/auth/logout` | Authenticated | 204, revokes refresh token(s) |
| GET | `/employees` | Scoped list | 200 |
| GET | `/employees/{id}` | Self / own pod / admin | 200, 403 IDOR, 404 |
| POST | `/employees` | Admin | 201 |
| PUT | `/employees/{id}` | Admin | 200 |
| DELETE | `/employees/{id}` | Admin | 204 soft delete |
| GET | `/brands` | Authenticated | 200 |
| GET | `/brands/{id}` | Authenticated | 200 |
| POST | `/brands` | Admin | 201 |
| PUT | `/brands/{id}` | Admin | 200 |
| DELETE | `/brands/{id}` | Admin | 204 |
| GET | `/processes` | Authenticated | 200 |
| POST | `/processes` | Admin | 201 |
| GET | `/pods` | Authenticated | 200 |
| GET | `/pods/{id}` | Authenticated | 200 |
| POST | `/pods` | Admin | 201 |
| PUT | `/pods/{id}` | Admin | 200 |
| GET | `/assignments` | Scoped list | 200 |
| GET | `/assignments/{id}` | Self / own pod / admin | 200, 403 IDOR |
| POST | `/assignments` | Admin | 201 |
| DELETE | `/assignments/{id}` | Admin | 204 |
| GET | `/brands/{brandId}/operating-rules` | Authenticated | 200 (defaults when unconfigured) |
| PUT | `/brands/{brandId}/operating-rules` | Admin | 200, 400 `INVALID_OPERATING_RULES`, 404 |
| GET | `/employees/{employeeId}/availability` | Self / own pod / admin | 200, 403, 404 |
| PUT | `/employees/{employeeId}/availability` | Self / own pod / admin | 200, 400 `VALIDATION_ERROR` (max 2 days) |
| GET | `/public-holidays` | Authenticated | 200 ordered by date |
| GET | `/public-holidays/{id}` | Authenticated | 200, 404 |
| POST | `/public-holidays` | Admin | 201, 409 `PUBLIC_HOLIDAY_EXISTS` |
| PUT | `/public-holidays/{id}` | Admin | 200, 409, 404 |
| DELETE | `/public-holidays/{id}` | Admin | 204, 404 |
| GET | `/leave-requests` | Scoped list (`?employeeId=`) | 200 |
| GET | `/leave-requests/{id}` | Self / own pod / admin | 200, 403, 404 |
| POST | `/leave-requests` | Self / own pod / admin | 201, 400 `INVALID_DATE_RANGE`, 409 `LEAVE_OVERLAP` |
| PATCH | `/leave-requests/{id}/decision` | Admin / own pod lead | 200, 400 `INVALID_LEAVE_DECISION`, 403, 404, 409 `LEAVE_ALREADY_DECIDED` |
| POST | `/rosters/generate` | Admin | 200 draft month, 400 `INVALID_ROSTER_PERIOD` / `VALIDATION_ERROR` |
| GET | `/rosters/{year}/{month}` | Authenticated | 200 entries, coverage and conflict counts |
| GET | `/rosters/{year}/{month}/conflicts` | Authenticated | 200 conflicts with backup suggestions |
| POST | `/rosters/{year}/{month}/revalidate` | Admin | 200 refreshed conflicts, 409 `ROSTER_NOT_GENERATED` |
| POST | `/rosters/{year}/{month}/publish` | Admin | 200 `PublishResultDto`, 409 `PUBLISH_BLOCKED` / `ROSTER_NOT_GENERATED` |
| POST | `/rosters/{year}/{month}/conflicts/{conflictId}/fix` | Admin | 200 updated month, 400 `CONFLICT_NOT_FIXABLE` / `INVALID_BACKUP`, 404, 409 `ROSTER_DOUBLE_BOOKED` |
| GET | `/rosters/{year}/{month}/pods/{podId}` | Admin / own pod | 200 pod view, 403 IDOR, 404 |
| GET | `/rosters/{year}/{month}/brands/{brandId}` | Authenticated | 200 brand view, 404 |
| GET | `/rosters/{year}/{month}/processes/{processId}` | Authenticated | 200 process view, 404 |
| GET | `/employees/{id}/schedule?start=YYYY-MM-DD` | Self / own pod / admin | 200 seven-day schedule, 403, 404 |
| PATCH | `/rosters/entries/{entryId}` | Admin | 200 edited entry + conflicts, 400 `INVALID_TARGET_SLOT` / `EMPLOYEE_NOT_ELIGIBLE` / `VALIDATION_ERROR`, 404 |
| POST | `/rosters/{year}/{month}/simulate-change` | Admin | 200 impact preview (not persisted), 400 `INVALID_SIMULATION` / `INVALID_DATE_RANGE` |
| POST | `/leaves/{id}/approve` | Admin / own pod lead | 200 approval + revalidated dates, 403, 404, 409 `LEAVE_ALREADY_DECIDED` |

### Error contract

```json
{
  "timestamp": "2026-12-01T18:20:00Z",
  "status": 403,
  "code": "ACCESS_DENIED",
  "message": "Not allowed to access this employee",
  "path": "/api/v1/employees/7",
  "fieldErrors": null
}
```

Stable codes include `UNAUTHORIZED`, `INVALID_CREDENTIALS`, `ACCOUNT_DISABLED`,
`INVALID_REFRESH_TOKEN`, `ACCESS_DENIED`, `VALIDATION_ERROR`, `NOT_FOUND`,
`EMAIL_IN_USE`, `BRAND_EXISTS`, `POD_EXISTS`, `POD_LEAD_ASSIGNED`,
`ASSIGNMENT_EXISTS`, `RATE_LIMITED`, `CONFLICT`, `INTERNAL_ERROR`,
`INVALID_OPERATING_RULES`, `PUBLIC_HOLIDAY_EXISTS`, `INVALID_DATE_RANGE`,
`LEAVE_OVERLAP`, `INVALID_LEAVE_DECISION`, `LEAVE_ALREADY_DECIDED`,
`INVALID_ROSTER_PERIOD`, `ROSTER_NOT_GENERATED`, `PUBLISH_BLOCKED`,
`CONFLICT_NOT_FIXABLE`, `INVALID_BACKUP`, `ROSTER_DOUBLE_BOOKED`,
`INVALID_TARGET_SLOT`, `EMPLOYEE_NOT_ELIGIBLE` and `INVALID_SIMULATION`.

---

## Access model

| Capability | Admin | Pod lead | Employee |
| --- | --- | --- | --- |
| Read own profile | Yes | Yes | Yes |
| Read employees | All | Own pod only | Self only |
| Read brands / processes | All | All | All |
| Read pods | All | All | All |
| Read assignments | All | Own pod only | Self only |
| Create/update/delete people | Yes | No | No |
| Create/update brands | Yes | No | No |
| Create processes | Yes | No | No |
| Create/update pods | Yes | No | No |
| Create/delete assignments | Yes | No | No |
| Read brand operating rules | All | All | All |
| Update brand operating rules | Yes | No | No |
| Read weekly availability | All | Own pod only | Self only |
| Update weekly availability | All | Own pod only | Self only |
| Read public holidays | All | All | All |
| Write public holidays | Yes | No | No |
| Read leave requests | All | Own pod only | Self only |
| Create leave requests | Any employee | Own pod only | Self only |
| Decide leave requests | All | Own pod only | No |
| Read roster and conflicts | All | All | All |
| Read pod roster view | All | Own pod only | Own pod only |
| Read brand / process views | All | All | All |
| Read own seven-day schedule | All | Own pod only | Self only |
| Generate/revalidate/publish | Yes | No | No |
| Fix coverage with a backup | Yes | No | No |
| Manual roster edit | Yes | No | No |
| Simulate a roster change | Yes | No | No |
| Approve leave + revalidate | All | Own pod only | No |

Authorization is enforced in `AccessGuard` on the server. The frontend hides
actions for convenience, but every write and direct record read is re-checked by
the API. An employee requesting another employee receives `403 ACCESS_DENIED`; the
row is not returned with data redacted.

Authentication lifecycle:

- Access token: signed JWT, 15 minutes by default, claims `sub`, `uid`, `role`, `type`.
- Refresh token: signed JWT with a UUID `jti`, 14 days by default; only its SHA-256
  hash is stored.
- Refreshing revokes the presented token and issues a new pair (rotation). Reusing
  an old refresh token returns `401 INVALID_REFRESH_TOKEN`.
- Logout revokes the supplied refresh token, or all active tokens for the user.
- Soft-deleting an employee also disables the login.
- Login and refresh are rate-limited per client IP (`429 RATE_LIMITED`).

---

## Testing and verification

Backend tests require PostgreSQL. The test bootstrap creates `smart_roster_test` if
the configured user has `CREATEDB` rights, then runs with `ddl-auto=create-drop`,
the `test` profile and transaction rollback per test.

```bash
cd backend
./mvnw test          # Windows: .\mvnw.cmd test
```

Coverage includes `AuthServiceTest`, `AuthControllerIT`, `EmployeeControllerIT`,
`BrandControllerIT`, `IdorMatrixIT`, `BrandOperatingRuleIT`,
`EmployeeAvailabilityIT`, `LeaveRequestIT`, `PublicHolidayIT`, `RosterIT`,
`PodIdorIT`, `ManualEditIT`, `SimulateChangeIT`, `PublishedEditIT` and
`LeaveApprovalIT`.

Expected result: **98 tests, 0 failures**.

Frontend verification:

```bash
cd frontend
npm run build        # tsc --noEmit + production Vite build
npm run preview      # serve the built app locally
```

Override the test database if needed:

```bash
TEST_DATABASE_URL=jdbc:postgresql://localhost:5432/smart_roster_test
TEST_DATABASE_ADMIN_URL=jdbc:postgresql://localhost:5432/postgres
TEST_DATABASE_USERNAME=postgres
TEST_DATABASE_PASSWORD=root
```

---

## Tell Us How You Think

### 1. How did you model employees, brands, processes, pods, and their relationships?

Employees are the operational people. An `AppUser` is the login identity and may
own one `Employee` record, so authentication and HR data stay separate. Every
employee belongs to one pod; every pod has one pod lead (`AppUser`) and belongs to
the company structure. Brands and processes are independent master-data entities.
The many-to-many relationship between an employee, a brand and a process is the
`Assignment` entity, which means one person can cover multiple brands or processes,
and a brand/process can be covered by one or several people.

Scheduling rules hang off the brand: `BrandOperatingRule` stores the calendar type,
`BrandProcessRule` stores the minimum headcount per process, `EmployeeAvailability`
stores at most two weekly off days, `LeaveRequest` stores approved or pending
absence, and `PublicHoliday` stores closed dates. `RosterEntry` is the generated or
edited placement (employee, brand, process, date, audit fields). `RosterConflict`
stores the result of validation, and `RosterEditLog` is an immutable audit trail.
The database enforces uniqueness for assignment triples and rule rows, and the API
exposes only DTO records, never JPA entities.

### 2. How does your system generate a roster and determine whether it satisfies the required constraints?

Generation is a deterministic greedy pass. It iterates dates ascending, brands by
id and processes by id, reads the brand rule, and skips days the brand is closed. For
each required seat it builds the candidate set: active employees assigned to that
brand/process, not on approved leave, not on a weekly off, and not already booked
that date. It chooses the candidate with the fewest month assignments, then the
lowest employee id, and records the booking in a `Map<Long, Set<LocalDate>>`.

After writing entries, `RosterValidationService.recompute` is the single source of
truth for constraints. It checks coverage against the operating minimum, rule
compliance, overlap/double-booking and preference violations, and persists conflict
rows with a type and severity. Generation, revalidation and publish all call the
same method, so the answer to "does this roster satisfy the constraints?" cannot
drift between screens. Publishing is blocked while any HIGH conflict remains unless
an administrator supplies an explicit override.

### 3. How did you handle the difference between single-resource brands and brands with multiple employees?

There is no separate code path for the two shapes. The assignment graph decides:
a single-resource brand simply has one employee assigned to all of its processes,
while a multi-employee brand has more assignment rows, either across processes or
with several people on the same process. The generator always works at the
brand/process level, so both shapes get the same rule evaluation, fairness ordering
and booking guard. The difference shows up in the candidate pool size and in the
coverage result. A single-resource brand has a single point of failure; a
multi-resource brand can absorb one absence if another eligible person is free. The
seed data deliberately contains both shapes (six single-resource brands, plus
Cobalt and Quartz) so the behaviour is testable.

### 4. What happens when an employee manages all processes for a brand but is unavailable on a required working day?

That employee is removed from every candidate pool for the date, so each uncovered
brand/process row becomes a `NO_AVAILABLE_EMPLOYEE` HIGH conflict. The company grid
shows the affected cells and the coverage report shows the gap; nothing is silently
substituted. If another assigned employee is eligible, the conflict panel can offer
that person as a backup and an admin can apply the fix. If no eligible backup
exists, the roster stays visibly uncovered and publishing is blocked unless an admin
overrides with a recorded reason. An approved leave approval or a manual edit
recomputes only the affected dates, so the rest of the month keeps its conflict
history. This is intentional: an operational gap should be a decision, not a hidden
fallback.

### 5. How does your system handle conflicting requirements or insufficient staffing?

Conflicts are first-class records, not console warnings. `RosterValidationService`
classifies them as `NO_AVAILABLE_EMPLOYEE`, `INSUFFICIENT_COVERAGE`, `OVERLAP`,
`RULE_VIOLATED`, `COVERAGE_GAP` or `PREFERENCE_VIOLATED`. All are HIGH except
`PREFERENCE_VIOLATED`, which is LOW. The roster UI shows counts per row, a conflict
panel with suggested backups, and a coverage report. Inline fixes are deliberately
narrow: only coverage conflicts, only a currently suggested backup, and a booked
employee returns `409 ROSTER_DOUBLE_BOOKED`. Admins can move a placement through
the audited manual-edit flow, but the target must still be active and assigned; an
explicit override removes any other booking for that employee on the same date.
Publishing remains blocked by HIGH conflicts unless the admin explicitly overrides,
which keeps the final decision visible and accountable.

### 6. Which parts of the process did you automate, and which did you leave under human control? Why?

Automated: monthly generation, candidate selection, fairness ordering, rule
evaluation, conflict detection, revalidation, backup suggestions, leave-impact
revalidation and the publish gate. These are repeatable, rule-driven tasks where a
machine is faster and more consistent.

Human-controlled: master data (people, brands, processes, pods, assignments),
operating rules and minimums, leave approval/rejection, manual reassignment with a
mandatory reason, choosing whether to accept a backup, and any publish override.
These decisions carry operational context and accountability that the data does not
capture - for example, whether a person can realistically cover another brand, or
whether a known gap is acceptable for one day. Keeping them explicit also produces
an audit trail (`RosterEditLog`, `lastEditedBy`, `overrideReason`) instead of
pretending the system can make every judgement safely.

### 7. If the company doubled its team and brand count, what would you change about your solution?

The domain model and access rules already scale; the first changes would be
operational. I would replace the in-memory candidate scan with indexed, date-scoped
queries and batch-load assignments, rules, availability and leave for the month so
generation stays predictable at roughly 60 employees and 16 brands. I would add
pagination to list endpoints, virtualise the month grid, and move generation to a
background job with progress reporting if months become large. I would add database
indexes on `(work_date, brand_id, process_id)`, `(employee_id, work_date)` and leave
ranges, plus load tests that assert fairness and no-double-booking at double scale.
Only after those measurements would I consider a constraint solver; a greedy pass
is easier to explain and is sufficient while the candidate pools stay small.

### 8. If you had one additional week to work on this, what would you improve first?

I would improve the resolution side of the engine rather than add more screens.
Today the system detects a gap and suggests backups, but a planner still has to
work through conflicts one at a time. I would add an "auto-repair" preview that
proposes a set of reassignments for the month, shows the before/after coverage and
fairness impact through the existing simulation path, and lets the admin accept
individual changes with reasons. That builds directly on the audited edit and
simulation services, keeps the human in control, and addresses the highest-value
operational pain: turning a detected problem into a safe plan quickly. I would pair
it with automated CI (tests + frontend build on every push) and a load test at
double the seeded scale.

---

## Deployment URLs

Replace these placeholders after creating the Render and Vercel projects:

| Item | Placeholder | Final value |
| --- | --- | --- |
| Frontend | `https://<VERCEL_APP>.vercel.app` | |
| Backend API | `https://<RENDER_SERVICE>.onrender.com` | |
| API base used by frontend | `https://<RENDER_SERVICE>.onrender.com/api/v1` | |
| Database host | `<NEON_HOST>` | |
| GitHub repository | `https://github.com/<USER>/<REPO>` | |
| LinkedIn profile | `https://www.linkedin.com/in/<PROFILE>` | |

`CORS_ORIGINS` must contain the exact final frontend origin. Vite preview
deployments have changing hostnames; add each exact preview origin you need or
disable preview deployments. Never use `*`.

---

## Submission checklist

- [ ] Repository pushed to GitHub with this README, `.env.example`,
      `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml` and
      `frontend/vercel.json`.
- [ ] Neon PostgreSQL project created and schema seeded.
- [ ] Render backend deployed from `backend/Dockerfile` with Root Directory
      `backend` and all required env variables.
- [ ] `GET /api/v1/auth/me` returns `401` without a token and login returns `200`.
- [ ] Vercel frontend deployed with `VITE_API_BASE_URL` pointing at Render.
- [ ] `CORS_ORIGINS` contains the exact Vercel origin and login works in the browser.
- [ ] Demo account `admin@datastraw.test` / `Admin@123` works on the live URL.
- [ ] `DEMO_SCRIPT.md` rehearsed and recorded as a 3-5 minute walkthrough.
- [ ] All eight [Tell Us How You Think](#tell-us-how-you-think) answers reviewed.
- [ ] `./mvnw test` green (98 tests, 0 failures) on the submission commit.
- [ ] `npm run build` green on the submission commit.
- [ ] Final frontend, backend, repository and LinkedIn URLs pasted into the table
      above and into the submission email.

### Submission email

Send to `ozair.shaikh@datastraw.in` and `aryan.jaiswal@datastraw.in`, CC
`talent@datastraw` (confirm the exact CC address in the brief), with the subject:

```text
Smart Roster Management System Assignment - <Your Full Name>
```

Include the live application URL, the GitHub repository, an accessible LinkedIn
profile link, and a 2-3 sentence approach note. This README is the long-form
approach note: [Architecture](#architecture), [How the roster works](#how-the-roster-works)
and the eight [Tell Us How You Think](#tell-us-how-you-think) answers cover the
solution, the trade-offs and the reasoning.

---

## Troubleshooting

- **Connection refused / datasource startup failure** - PostgreSQL is not running or
  the URL, user or password differs. Start `docker compose up -d postgres`, or fix
  `DATASOURCE_URL` / `DATASOURCE_USERNAME` / `DATASOURCE_PASSWORD`.
- **Neon connection fails** - keep the `jdbc:postgresql://` prefix and
  `sslmode=require`; do not paste the raw `postgresql://` URL into
  `DATASOURCE_URL`.
- **CORS error in the browser** - the frontend origin is not an exact entry in
  `CORS_ORIGINS`. Add it, restart the backend, and avoid trailing slashes.
- **Seed counts are zero** - the backend was started without the `dev` profile, or
  `app_users` already contains rows.
- **401 after 15 minutes** - expected; the frontend refreshes once automatically.
  If refresh also fails, sign in again.
- **403 on a record you expect to see** - you are outside that record's scope. Admin
  has full access; pod leads see their pod; employees see themselves.
- **429 on login** - more than 20 auth requests in a minute from one IP. Wait for
  the window or raise `RATE_LIMIT_MAX_REQUESTS` locally.
- **Tests cannot create the test database** - grant `CREATEDB` or create
  `smart_roster_test` manually, then re-run.
- **Ports already in use** - change `BACKEND_PORT`, `POSTGRES_PORT` or Vite's port.
- **Render cold start** - the free instance sleeps. The first request can take
  30-60 seconds; the UI will show the normal network error if it times out.

---

## Phase boundaries

Phases 1-5 are complete:

- Authentication, refresh rotation, logout and `/me`
- Role-scoped employee and assignment reads with server-enforced IDOR protection
- Admin master-data writes for employees, brands, processes, pods and assignments
- Brand operating rules, weekly availability, leave requests and public holidays
- Deterministic monthly generation with fairness and no double-booking
- Conflict detection, revalidation, inline backup fixes and a publish gate
- Company roster, generation, coverage, pod, brand and process planning views
- Audited manual edits, change-impact simulation and scoped leave approval
- Personal seven-day heatmap
- Docker, Render, Vercel and Neon deployment artifacts
- Final README, eight reasoning answers, demo script and polish audit

Phase 5 does not include shift templates, shift swaps, multi-shift days, capacity
planning, notifications, exports, pagination, audit-log browsing, user
administration beyond employee creation, or production deployment hardening
(TLS termination inside the app, a secret manager, migration tooling).

See [DESIGN.md](./DESIGN.md) for the data model and design decisions,
[AGENTS.md](./AGENTS.md) for contribution conventions, and
[DEMO_SCRIPT.md](./DEMO_SCRIPT.md) for the walkthrough.
