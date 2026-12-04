# AGENTS.md

Conventions and operating notes for anyone (human or agent) changing this
repository. Read this before editing. Phases 1–5 are complete: authentication,
master data, brand operating rules, weekly availability, leave requests, public
holidays, the roster engine, scoped planning views, audited manual edits,
change-impact simulation, leave approval with revalidation, the personal week
heatmap, and the Phase 5 Docker / Render / Vercel / Neon deployment artifacts with
final docs and demo script. Do not start Phase 6 (shift templates, swaps,
notifications, exports) without an explicit request.

---

## Ground rules

- Keep the backend authoritative for authorization. Never rely on the frontend to
  hide or permit an operation.
- Never expose JPA entities from controllers. Add or extend DTO records instead.
- Do not add H2, Flyway, Axios or Zustand. The database is PostgreSQL, schema is
  Hibernate `ddl-auto`, HTTP is `fetch`, and state is React context.
- Do not use wildcard CORS with credentials. Configure exact origins.
- No TODO placeholders, fake success paths, or silently swallowed errors.
- Preserve the IBM Plex / teal / paper visual system. No purple, no emoji, no
  decorative gradients. New screens should look like they belong in the ledger.
- Do not weaken or delete IDOR tests. New endpoints need scope tests.
- Use `@Transactional` on services that touch multiple entities. Keep DTO mapping
  inside the transaction to avoid lazy-loading failures.
- Password hashes are BCrypt; refresh tokens are stored only as SHA-256 hashes.
  Never log raw tokens, passwords, or secrets.

---

## Layout

```text
backend/src/main/java/com/datastraw/roster/
  config/      SecurityConfig, AppConfig (Clock, PasswordEncoder)
  domain/      JPA entities and enums (Phase 3: RosterEntry, RosterConflict,
               ConflictType, ConflictSeverity; Phase 4: RosterEditLog and
               RosterEntry audit fields)
  dto/         request/response records
  repository/  Spring Data interfaces
  security/    JwtService, filters, CustomUserDetailsService, AccessGuard, AuthPrincipal
  seed/        DataSeeder (@Profile dev,test)
  service/     business rules, scoping, the roster engine and Phase 4 query /
               edit / simulation / leave-approval services
  web/         controllers, ApiException, GlobalExceptionHandler

backend/src/test/java/com/datastraw/roster/
  AuthServiceTest        unit tests with mocked repositories and fixed Clock
  *IT                    full-context MockMvc integration tests against PostgreSQL
  BaseIntegrationTest    shared login helpers, @Transactional rollback
  Phase4TestSupport      shared Phase 4 fixtures and request helpers
  TestDatabase           creates smart_roster_test when permitted

frontend/src/
  api/apiClient.ts       fetch wrapper, token storage, refresh-once retry
  context/AuthContext.tsx
  components/            ProtectedRoute, ui primitives plus MonthPicker,
                         CapacityBar, ConflictPanel, RosterDayGrid,
                         ManualEditDialog, SimulateChangePanel,
                         ApproveLeaveDialog
  layouts/AppLayout.tsx  role-aware shell
  lib/roster.ts          month/weekday/label/initials helpers
  pages/                 route screens (including CompanyRosterPage,
                         RosterGeneratePage, BrandCoveragePage, PodRosterViewPage,
                         BrandRosterViewPage, ProcessRosterViewPage,
                         EmployeeSelfViewPage)
  types/index.ts         API contract types
  vercel.json            Vite build, SPA rewrite and security headers

backend/Dockerfile      multi-stage Spring Boot image; build context is backend/
backend/.dockerignore   backend build-context excludes (never pom.xml or src/)
.dockerignore           repo-root ignores; not applied to the backend context
docker-compose.yml      local PostgreSQL 16 + backend
.env.example            local, deployment and test environment template
DEMO_SCRIPT.md          3-5 minute walkthrough
```

---

## Commands

Run from the repository root unless noted.

```powershell
# Backend (Windows)
cd backend
$env:SPRING_PROFILES_ACTIVE = "dev"
.\mvnw.cmd spring-boot:run
.\mvnw.cmd test

# Backend (macOS/Linux)
cd backend
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
./mvnw test

# Frontend
cd frontend
npm install
npm run dev
npm run build

# Local Docker stack (PostgreSQL 16 + backend)
docker compose up --build
docker compose down -v
```

- Deployment uses `DATASOURCE_URL`, `JWT_SECRET`, `CORS_ORIGINS` and
  `VITE_API_BASE_URL`; `application.yml` still accepts the `SPRING_DATASOURCE_*`,
  `CORS_ALLOWED_ORIGINS`, `SERVER_PORT` and `PORT` aliases.
- The Render service uses **Root Directory `backend`**, **Dockerfile Path
  `./Dockerfile`** and build context `.` (both relative to the root directory).
  The Dockerfile COPY sources are `pom.xml` and `src`; do not change them to
  `backend/...` or Render will fail with `"/backend/pom.xml": not found`.
- Backend tests need PostgreSQL on `localhost:5432`. They use the `test` profile,
  `ddl-auto=create-drop`, the `smart_roster_test` database, and per-test rollback.
- Test profile credentials default to `postgres` / `root`. Override with
  `TEST_DATABASE_URL`, `TEST_DATABASE_ADMIN_URL`, `TEST_DATABASE_USERNAME`,
  `TEST_DATABASE_PASSWORD`.
- The frontend dev server proxies `/api` to `http://localhost:8080`; leave
  `VITE_API_BASE_URL` unset/relative in development.
- Do not run `mvn test` and `spring-boot:run` against the same test database. Dev
  uses `smart_roster`; tests use `smart_roster_test`.

---

## Adding an endpoint

1. Add request/response records under `dto/`. Validate requests with Jakarta
   annotations and `@Valid` in the controller.
2. Add repository queries for scoped access. Filter lists in SQL/Spring Data, not
   after fetching everything.
3. Add the service method with `@Transactional` (or `readOnly = true`) and call
   `AccessGuard` before returning or mutating data.
4. Add a controller method under `/api/v1` returning DTOs and appropriate status:
   201 create, 204 delete, 200 otherwise.
5. Conflict/validation failures should use `ApiException` so
   `GlobalExceptionHandler` produces the standard error body.
6. Add an integration test for allowed access, denied access, and not-found if the
   endpoint takes an ID.
7. Mirror new types in `frontend/src/types/index.ts` and wire the UI without
   assuming the server will allow the action.

### AccessGuard

Current methods:

- `requireAuthenticated`
- `requireAdmin`
- `requireEmployeeRead(current, employee)`
- `requireEmployeeWrite`
- `requireAssignmentRead(current, assignment)`
- `requireAssignmentWrite`
- `requireBrandWrite`
- `requirePodWrite`
- `requireProcessWrite`
- `requireEmployeeScheduleWrite(current, employee)`
- `requireLeaveDecision(current, employee)`
- `requirePodRead(current, pod)`

Admin can read/write everything. A pod lead can read employees/assignments whose
pod lead is the caller. An employee can read only their own employee/assignment.
Brand, process and pod reads are open to authenticated users. Phase 2 adds:
`requireEmployeeScheduleWrite` allows admin anywhere, a pod lead inside their pod,
and an employee for themselves (availability and leave creation);
`requireLeaveDecision` allows admin anywhere and a pod lead inside their pod, but
never the requesting employee. Phase 3 adds no new guard methods: roster and
conflict reads use `requireAuthenticated` because the grid is company-wide planning
data; generate, revalidate, publish and conflict fixes use `requireAdmin`. Phase 4
adds `requirePodRead`: admin any pod, pod lead only their own pod, employee only
their own pod. Brand and process roster views stay open to authenticated users.
Manual edits and simulations are `requireAdmin`; leave approval uses
`requireLeaveDecision`. If a new resource needs different rules, add a dedicated
guard method and tests rather than inlining role checks in a controller.

---

## Backend conventions

- Java 17 language level even if a newer JDK is installed.
- Lombok is used for entities/constructors (`@Getter`, `@Setter`,
  `@NoArgsConstructor`, `@RequiredArgsConstructor`). Keep the processor path in
  `pom.xml` working; the project has been built on JDK 25.
- Constructor injection only. No field injection.
- Records for DTOs. Static `from(entity)` factories are the established pattern.
- Return `List<T>` for collections, not arrays or pages.
- Keep `open-in-view: false`; map inside transactions.
- Emails: trim and lower-case on create; lookups are case-insensitive.
- Soft delete means `Employee.active = false` and `AppUser.active = false`.
- Names are trimmed at the service boundary; unique names are checked
  case-insensitively where required.
- Use the injected `Clock` for time. Do not call `Instant.now()` in services.
- Error codes are part of the API contract. Reuse existing ones before inventing
  new codes, and keep the JSON shape stable.
- Operating rules are a full replace: `PUT /brands/{id}/operating-rules` must
  include every known process exactly once (`400 INVALID_OPERATING_RULES`
  otherwise). An unconfigured brand reads as `DAYS_365` with zero minimums.
- Weekly availability accepts at most two distinct days. Duplicates are collapsed;
  three days fail with `VALIDATION_ERROR` keyed on `weeklyOffDays`.
- Leave overlap checks include `PENDING` and `APPROVED` only and return
  `409 LEAVE_OVERLAP`. Decisions are one-way (`409 LEAVE_ALREADY_DECIDED`).
- Roster generation is deterministic: dates ascending → brands by id → processes by
  id. Candidates are active, assigned, available and not already booked; selection
  is fewest month assignments first, then lowest employee id. Keep the
  `Map<Long, Set<LocalDate>>` booking guard so no employee is double-booked.
- Only `APPROVED` leave blocks generation. Pending leave is advisory and does not
  prevent a placement.
- `RosterValidationService` is the single source of truth for conflicts. Generation,
  revalidation and publish all persist the result of `recompute`. Do not duplicate
  coverage logic in the generator or controller.
- Conflict severity comes from `ConflictType`: every type is HIGH except
  `PREFERENCE_VIOLATED`, which is LOW.
- Regeneration deletes the month's entries and conflicts and returns an unpublished
  draft. Publishing an empty month is `409 ROSTER_NOT_GENERATED`; HIGH conflicts
  without `override` return `409 PUBLISH_BLOCKED`.
- Inline fixes accept only coverage-type conflicts and only a currently suggested
  backup (`400 CONFLICT_NOT_FIXABLE` / `400 INVALID_BACKUP`). A booked employee
  returns `409 ROSTER_DOUBLE_BOOKED`.
- Manual edits change the employee (and optionally brand + process together), never
  the date. Every edit requires a non-blank `overrideReason` (max 500), writes
  `overrideReason`/`lastEditedAt`/`lastEditedBy` on the entry, appends an immutable
  `RosterEditLog`, then calls `recomputeDates` for the affected dates. Inactive or
  unassigned targets return `400 EMPLOYEE_NOT_ELIGIBLE`; partial slot moves return
  `400 INVALID_TARGET_SLOT`; an explicit override removes the employee's other
  assignment on that date so they are booked once. Without a reason the request
  fails validation before any write.
- Simulation is read-only: absence (`employeeId` + dates) or reassignment (`entryId`
  + `proposedEmployeeId`) builds an in-memory booking map, recomputes conflicts and
  returns affected slots plus backups without persisting. Applying a backup is a real
  edit with its own reason.
- Leave approval calls `recomputeDates(month, dates)` and revalidates only scheduled
  dates in the leave range. Rejections keep using
  `PATCH /leave-requests/{id}/decision`.
- Roster view DTOs map inside the transaction. The pod view is scoped with
  `requirePodRead`; brand and process views are open to authenticated users.

---

## Frontend conventions

- Functional components, hooks, strict TypeScript. `npm run build` runs
  `tsc --noEmit`; `noUnusedLocals` and `noUnusedParameters` are enabled.
- All HTTP goes through `api` from `src/api/apiClient.ts`. Do not call `fetch`
  directly from components (auth bootstrap/logout already route through `api`).
- Access the session through `useAuth()`. Do not read token storage in components.
- Role checks in the UI are for presentation only. Always handle a 403 from the API
  with `Notice`.
- Reuse `PageHeader`, `Notice`, `Modal`, `EmptyState`, `LoadingBlock`, `StatusTag`
  and the `.btn-*`, `.input`, `.label`, `.chip`, `.eyebrow` classes instead of
  introducing one-off styles.
- Use IBM Plex Sans for prose/headings and IBM Plex Mono for labels, counts and IDs.
  Accent is teal; destructive actions use rust. No emoji.
- Keep role/scope explanations visible on data screens. The product promise is that
  access is scoped to the person, not just the page.
- New routes go under the protected `AppLayout` unless they are public. Preserve
  the employee-to-own-record redirect behavior.
- Roster screens keep the month in the URL as `?month=YYYY-MM` so links survive a
  reload. Use `MonthPicker`, `CapacityBar` and `ConflictPanel` rather than new
  one-off controls. The roster grid is a planning view for every authenticated
  role; generation, revalidation, publishing, inline fixes, manual edits and
  simulations are admin actions.
- Pod, brand and process views use `RosterDayGrid`; do not build another month grid.
  Pod access is enforced by the API, so an out-of-scope `podId` must surface as a
  `Notice`, not a hidden empty page. Keep chooser routes working when no id is in
  the URL.
- `ManualEditDialog` keeps the slot fixed in the UI (backend also supports a full
  brand/process move). It must show the simulation preview before saving and require
  an override reason. `SimulateChangePanel` applies backups as real PATCH edits and
  must not pretend a simulation persisted anything.
- Leave approval uses `ApproveLeaveDialog` (`POST /leaves/{id}/approve`) and reports
  revalidated dates; rejection keeps using the existing decision endpoint.
- The personal week heatmap lives at `/roster/me` with `?start=YYYY-MM-DD`. Reuse
  the paper/teal/rust palette: teal scheduled, rust approved leave, deep paper
  weekly off, paper-card free.
- Buttons that submit forms need matching `form` attributes inside `Modal` footers.
  Modals close on Escape; keep that behavior.

---

## Seed data

`DataSeeder` runs only for `dev` and `test` and exits if any `AppUser` exists.
Changing seed definitions requires a fresh database (or dropping the tables); the
seeder does not upsert.

Required counts: 1 admin, 5 pod leads, 30 employees, 5 pods (Alpha–Epsilon), 5
processes, 8 brands, 39 assignments, 8 operating rules, 5 public holidays, 30
availability rows and 2 leave requests. Cobalt uses 2 employees; Quartz uses 3 with
a CS overlap; six brands are single-resource across all five processes.

Phase 2 seed details that tests rely on:

- Availability for employee index `i` is weekday `(i % 5) + 1` plus Sunday, so
  `emp1` is off Monday and Sunday.
- `emp29` has an approved `LEAVE` on 2026-12-15 → 2026-12-16; `emp30` has a
  pending `COMP_OFF` on 2026-12-10.
- Operating rules: Aurora/Solstice `DAYS_365`, Nimbus/Vertex/Cobalt
  `EXCEPT_HOLIDAYS`, Zenith/Meridian/Quartz `SUN_HOLIDAY_OFF`; Cobalt and Quartz
  require 2 on CS, everything else 1.
- Holidays are the five 2026 dates: 2026-01-01, 01-26, 08-15, 10-02, 12-25.
- Quartz has no RETENTION assignment. Generated months therefore show legitimate
  Quartz/RETENTION coverage conflicts; that gap is intentional, not seed drift.

Demo credentials:

- `admin@datastraw.test` / `Admin@123`
- `lead1..5@datastraw.test` / `Lead@123`
- `emp1..30@datastraw.test` / `Emp@123`

Tests depend on these emails and on round-robin pod placement. Do not reorder seed
loops casually.

---

## Testing expectations

- Auth changes: update `AuthServiceTest` and `AuthControllerIT`.
- Employee/brand/assignment access changes: update the relevant IT and
  `IdorMatrixIT`.
- Phase 2 changes: update `BrandOperatingRuleIT`, `EmployeeAvailabilityIT`,
  `LeaveRequestIT` or `PublicHolidayIT` as appropriate.
- Phase 3 changes: update `RosterIT`. Keep the seven required scenarios covered:
  single-resource leave → `NO_AVAILABLE_EMPLOYEE` HIGH, multi-resource minimum 2
  with one leave → no conflict, two leaves → `INSUFFICIENT_COVERAGE` HIGH,
  `DAYS_365` schedules Sunday, `SUN_HOLIDAY_OFF` never schedules Sunday, no employee
  double-booked, and fairness stays within one assignment.
- Phase 4 changes: update `PodIdorIT`, `ManualEditIT`, `SimulateChangeIT`,
  `PublishedEditIT` or `LeaveApprovalIT`. Keep the required coverage: pod lead A →
  pod B = 403, edit → audit row → revalidated conflicts, correct simulated affected
  brands and backups, non-admin edit on a published month = 403, and only impacted
  dates revalidated on approval. Simulation tests use scoped assertions because the
  seeded organisation already has legitimate company-wide HIGH conflicts.
- New ID-bearing endpoints: assert both `200` for the owner/admin and `403` for an
  out-of-scope caller. Keep `404` semantics for missing records. The conflict-fix
  endpoint is covered by `RosterIT`.
- Integration tests must remain transactional and rolled back. Do not leave seeded
  mutations behind for other tests.
- Run the full suite before reporting success: `.\mvnw.cmd test` (Windows) or
  `./mvnw test`.
- Run `npm run build` after frontend changes. A passing dev server is not enough.
- Current reference result: 98 tests, 0 failures.

---

## Phase boundary

Phase 1 includes authentication, master-data CRUD, scoped reads and the shell UI.
Phase 2 includes brand operating rules, weekly availability, leave requests and
public holidays with their APIs and tabs. Phase 3 includes monthly roster
generation, `RosterEntry`/`RosterConflict`, conflict revalidation, inline backup
fixes, the publish gate and the company roster / generation / coverage screens.
Phase 4 includes `RosterQueryService`, `RosterEditService`, `SimulateChangeService`,
`LeaveApprovalService`, pod/brand/process/self views, audited manual edits, the
change-impact desk, leave approval with date-scoped revalidation and the seven-day
heatmap screens.
Phase 5 includes the multi-stage `Dockerfile`, `docker-compose.yml` (PostgreSQL 16),
`frontend/vercel.json`, the `DATASOURCE_URL` / `JWT_SECRET` / `CORS_ORIGINS` /
`VITE_API_BASE_URL` environment contract, the final README with deployment steps and
the eight reasoning answers, `DEMO_SCRIPT.md` and the visual polish audit.

Phases 1–5 do not include shift templates, shift swaps, multi-shift days, capacity
planning, notifications, exports, pagination, audit-log browsing, user administration
beyond employee creation, or production deployment hardening (secret manager,
migration tooling, in-app TLS). Phase 6 work needs an explicit instruction; do not
invent its contracts.
