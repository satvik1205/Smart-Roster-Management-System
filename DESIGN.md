# Smart Roster Management System — Design

This document explains the architecture, data model, authorization rules and visual
system behind Phases 1–5. Phase 1 covers authentication, master data and scoped
reads/writes. Phase 2 adds brand operating rules, employee weekly availability, leave
requests and public holidays. Phase 3 adds the roster engine: monthly generation,
persisted draft entries, conflict revalidation, backup fixes and a HIGH-conflict
publish gate. Phase 4 adds scoped planning views, audited manual edits, change-impact
simulation, leave approval with date-scoped revalidation and a personal week heatmap.
Phase 5 adds the multi-stage Docker image, the Render / Vercel / Neon deployment
contract, the final README and the demo script. Phases 1–5 change no authorization
semantics without tests.

---

## 1. System shape

```text
Browser (React SPA)
    │  fetch + Bearer access token
    ▼
Spring Security filter chain
    │  RateLimitFilter → JwtAuthenticationFilter → authorization
    ▼
Controllers (/api/v1)
    │  validated request records
    ▼
Services (@Transactional)
    │  AccessGuard + business rules
    ▼
Spring Data repositories
    │
    ▼
PostgreSQL 16
```

The backend is stateless. No HTTP session is created; identity travels in a signed
access token. The frontend is a static SPA served by Vite in development and by any
static host in production.

### Layering rules

| Layer        | Owns                                                        | Never does |
| ------------ | ----------------------------------------------------------- | ---------- |
| `web`        | HTTP mapping, `@Valid`, status codes, error translation     | Business rules or entity exposure |
| `service`    | Transactions, scoping, uniqueness/conflict rules            | HTTP concerns |
| `repository` | Query methods only                                          | Authorization |
| `security`   | Token parsing, authentication, `AccessGuard` decisions      | Entity mutation |
| `dto`        | Explicit request/response records                           | JPA annotations |

Services return DTOs built from entities inside the transaction. This avoids lazy
loading problems and keeps the API contract independent of the database model.

---

## 2. Domain model

```text
AppUser 1 ──── 0..1 Employee * ──── 1 Pod 1 ──── 1 AppUser (pod lead)
   │                  │
   │ 1..*             │ 1..*
   ▼                  ▼
RefreshToken      Assignment * ──── 1 Brand
                       │
                       └────────── 1 ProcessEntity
```

### AppUser

| Field        | Notes |
| ------------ | ----- |
| `id`         | Identity |
| `email`      | Unique, case-insensitive lookups, stored lower-case for employees |
| `passwordHash` | BCrypt |
| `role`       | `ADMIN`, `POD_LEAD`, `EMPLOYEE` |
| `active`     | Disabled accounts cannot log in or refresh |
| `createdAt`  | Audit timestamp |

Pod leads are `AppUser` rows without an `Employee` record. Employees have both an
`AppUser` and an `Employee` record linked one-to-one.

### Pod

| Field     | Notes |
| --------- | ----- |
| `id`      | Identity |
| `name`    | Unique, max 80 characters |
| `podLead` | Required `AppUser` with role `POD_LEAD` |

Business rule: one lead can own at most one pod. `PodService` checks this on create
and on lead reassignment, returning `409 POD_LEAD_ASSIGNED`. The selected lead must
exist, be active and have the `POD_LEAD` role.

### Employee

| Field    | Notes |
| -------- | ----- |
| `id`     | Identity |
| `user`   | One-to-one `AppUser`, unique, required |
| `pod`    | Required many-to-one |
| `name`   | Display name, max 120 characters |
| `active` | Soft-delete flag mirrored to `AppUser.active` |

Deletion is a soft delete: both the employee and the login are disabled, assignments
remain for audit history, and the record stays readable to admins.

### Brand

| Field    | Notes |
| -------- | ----- |
| `id`     | Identity |
| `name`   | Case-insensitive uniqueness, max 80 characters |
| `active` | Operational flag |

Brands use a hard delete because they are reference data. A brand referenced by an
assignment cannot be deleted; PostgreSQL raises a foreign-key violation, translated
to `409 CONFLICT`. This is intentional rather than cascading assignment loss.

### ProcessEntity / ProcessType

Processes are a closed enum: `CS`, `ACC`, `RETENTION`, `NDR`, `OPS`. The table holds
one row per process with a unique enum value. Only creation is exposed; renaming or
removing a process would invalidate existing assignments and is out of scope.

### Assignment

| Field      | Notes |
| ---------- | ----- |
| `id`       | Identity |
| `employee` | Required |
| `brand`    | Required |
| `process`  | Required |

A database-level unique constraint on `(employee_id, brand_id, process_id)` prevents
duplicates; the service checks first and returns `409 ASSIGNMENT_EXISTS`.

### RefreshToken

| Field       | Notes |
| ----------- | ----- |
| `id`        | Identity |
| `user`      | Required many-to-one |
| `tokenHash` | SHA-256 hex of the raw refresh JWT, unique |
| `expiresAt` | Absolute expiry |
| `revokedAt` | Set on rotation, logout, or administrative invalidation |

Raw refresh tokens are never stored. A database leak therefore does not expose
usable sessions.

### Why `ProcessEntity` instead of naming the entity `Process`

`java.lang.Process` is a platform class. Naming the JPA entity `Process` would force
fully qualified references or accidental shadowing. The API and UI still call the
concept “process”; only the Java class is `ProcessEntity`.

### Phase 2 scheduling foundations

```text
Brand 1 ──── 0..1 BrandOperatingRule 1 ──── * BrandProcessRule * ──── 1 ProcessEntity
Employee 1 ──── 0..1 EmployeeAvailability 1 ──── * weeklyOffDays (DayOfWeek)
Employee 1 ──── * LeaveRequest
PublicHoliday (global, one row per date)
```

#### BrandOperatingRule / BrandProcessRule

| Field | Notes |
| ----- | ----- |
| `brand` | One rule set per brand (unique FK) |
| `calendarType` | `DAYS_365`, `EXCEPT_HOLIDAYS`, `SUN_HOLIDAY_OFF` |
| `processRules` | One child row per process with `minHeadcount` |

`GET` never fails for a brand without a stored rule; it synthesises `DAYS_365` with
all minimums at `0` so the UI can render a first-time form. `PUT` is a full replace:
every known process must appear exactly once, otherwise the API returns
`400 INVALID_OPERATING_RULES`. Missing processes are created, known ones updated and
stale rows removed through the owning collection (`orphanRemoval`).

#### EmployeeAvailability

A single row per employee holds a `Set<DayOfWeek>` of weekly off days. The request is
validated with `@Size(max = 2)` and the service also de-duplicates and rejects three
distinct days. A maximum of two days is the product rule for Phase 2.

#### LeaveRequest

| Field | Notes |
| ----- | ----- |
| `employee` | Required |
| `type` | `LEAVE` or `COMP_OFF` |
| `startDate`, `endDate` | Inclusive range, `start <= end` |
| `status` | `PENDING`, `APPROVED`, `REJECTED` |
| `reason`, `decisionNote` | Optional free text, trimmed |
| `createdAt`, `decidedAt` | Written from the injected `Clock` |

Overlap detection is a JPQL range check (`startDate <= :end AND endDate >= :start`)
restricted to `PENDING` and `APPROVED`, so rejected history never blocks a new
request. A conflict returns `409 LEAVE_OVERLAP`. Decisions are one-way: deciding a
request that is no longer `PENDING` returns `409 LEAVE_ALREADY_DECIDED`, and only
`APPROVED`/`REJECTED` are accepted as decision values.

#### PublicHoliday

| Field | Notes |
| ----- | ----- |
| `name` | Max 120 characters |
| `date` | Unique, one holiday per date |

Holiday semantics: `DAYS_365` ignores the register, `EXCEPT_HOLIDAYS` closes on
published dates, `SUN_HOLIDAY_OFF` closes Sundays plus published dates. Holiday
writes are admin-only; reads are open to every authenticated role.

### Phase 3 roster engine

```text
Employee 1 ──── * RosterEntry * ──── 1 Brand
                         │
                         └────────── 1 ProcessEntity

RosterConflict ──── 0..1 Brand / ProcessEntity / Employee
```

#### RosterEntry

| Field | Notes |
| ----- | ----- |
| `employee`, `brand`, `process` | Required references |
| `workDate` | One placement per employee per date by service rule |
| `published` | Draft until the month is published |
| `generatedAt`, `publishedAt` | Written from the injected `Clock` |

There is deliberately no database unique constraint on `(employee, workDate)`.
Validation must be able to persist a duplicate so it can report `OVERLAP`; normal
generation prevents duplicates with an in-memory booking map. A month reads as
"generated" when at least one entry exists and "published" when every entry in the
month is published.

#### RosterConflict

| Field | Notes |
| ----- | ----- |
| `type` | Six-value `ConflictType` enum |
| `severity` | Derived from type: HIGH except `PREFERENCE_VIOLATED` LOW |
| `workDate`, `brand`, `process`, `employee` | Context; nullable depending on type |
| `message` | Operator-facing explanation |
| `createdAt` | Written from the injected `Clock` |

Validation semantics: inactive brand, closed day with entries, inactive employee or
an employee no longer assigned → `RULE_VIOLATED`; no available eligible employee →
`NO_AVAILABLE_EMPLOYEE`; some availability but below the minimum →
`INSUFFICIENT_COVERAGE`; available capacity meets the minimum but seats are unfilled
→ `COVERAGE_GAP`; approved leave or a weekly off day with an entry →
`PREFERENCE_VIOLATED`; the same employee placed twice on one date → `OVERLAP`.
`RosterValidationService` is the single source of truth and recomputes the month from
persisted entries plus current master data.

### Phase 4 views, manual edits and change handling

```text
RosterEntry 1 ──── * RosterEditLog
RosterQueryService    → pod / brand / process / seven-day schedule views
RosterEditService     → PATCH entry, audit row, date-scoped revalidation
SimulateChangeService → absence / reassignment preview, backups, no writes
LeaveApprovalService  → approve leave, revalidate scheduled dates only
```

#### RosterEntry audit fields

| Field | Notes |
| ----- | ----- |
| `overrideReason` | Last manual-edit reason, max 500 characters |
| `lastEditedAt` | Written from the injected `Clock` |
| `lastEditedBy` | Editor email at the time of the edit |

The audit fields are descriptive; the immutable history lives in `RosterEditLog`.
Generated entries keep them null. Every manual edit writes both, so the grid can show
"Manual override" without reading the log.

#### RosterEditLog

| Field | Notes |
| ----- | ----- |
| `entryId`, `workDate` | The edited placement |
| `previousEmployee`, `newEmployee` | Nullable for future entry kinds; both recorded now |
| `brand`, `process` | Target slot at the time of the edit |
| `overrideReason` | Required, non-blank, max 500 characters |
| `editedBy`, `editedAt` | Actor and injected-clock timestamp |

The log is append-only. There is no update or delete endpoint. Edits reject a target
employee who is inactive or not assigned to the target brand/process
(`EMPLOYEE_NOT_ELIGIBLE`), require brand and process together (`INVALID_TARGET_SLOT`),
and require an override reason. An explicit override removes the employee's other
entry on that date, keeping a single booking; without a reason the request fails
validation before any write. Dates cannot move.

Views read stored entries; they do not generate on the fly. The pod view filters
members and entries by pod and is scoped by `requirePodRead`. Brand and process views
are open to authenticated users, matching existing reference-data reads. The
seven-day schedule starts at `?start=YYYY-MM-DD` (default today from the `Clock`),
uses the employee's weekly off pattern and approved leave, and returns each day with
`weeklyOff`, `onApprovedLeave`, `scheduled` and its entries.

Simulation never persists. Absence mode takes `employeeId` + `startDate`/`endDate`;
reassignment mode takes `entryId` + `proposedEmployeeId`. The service builds a
hypothetical booking map, recomputes conflicts in memory, and returns before/after
counts, affected brand/process/date slots, introduced/resolved conflicts and backups.
Applying a backup is a separate real `PATCH` with its own override reason.

Leave approval is a Phase 4 endpoint next to the existing decision endpoint. It
delegates to `RosterValidationService.recomputeDates(month, dates)` for only the
scheduled dates in the leave range, so unrelated dates keep their conflict history.
Rejections continue to use `PATCH /leave-requests/{id}/decision`.

---

## 3. Authentication

### Login

1. Look up the user by email (case-insensitive).
2. Verify BCrypt password.
3. Reject inactive users with `401 ACCOUNT_DISABLED`.
4. Issue an access JWT (15 min) and refresh JWT (14 days).
5. Store only the refresh token hash, expiry and user link.
6. Return tokens plus a `UserDto` including `employeeId` for employees.

### Access token

Claims: `sub` (email), `uid`, `role`, `type=access`, `jti`, `iat`, `exp`. The JWT
filter parses it, checks `type`, loads the active user, and creates an
`AuthPrincipal`. Invalid, expired or non-access tokens produce `401 UNAUTHORIZED`.
Refresh tokens are not accepted as access tokens.

### Refresh rotation

1. Parse signature/expiry and require `type=refresh`.
2. Hash the raw token and find the stored row.
3. Reject missing, revoked or expired rows with `401 INVALID_REFRESH_TOKEN`.
4. Reject inactive users.
5. Mark the presented row revoked and issue a new pair in the same transaction.

Reusing a rotated token fails. There is no grace window; concurrent refreshes can
invalidate each other, which is the safer default for Phase 1.

### Logout

With a refresh token: revoke that token if it belongs to the caller. Without one:
revoke every active refresh token for the caller. Access tokens remain valid until
expiry because the system is stateless; the frontend clears them immediately.

### Rate limiting

`RateLimitFilter` applies to `POST /auth/login` and `POST /auth/refresh` only. It
keeps an in-memory sliding window per client IP (`X-Forwarded-For` first hop, else
remote address), default 20 requests per 60 seconds. Excess requests get
`429 RATE_LIMITED` with `Retry-After`. This is a single-instance guard, not a
distributed rate limiter; a multi-instance deployment would move this to a shared
store or gateway.

---

## 4. Authorization

Authorization is intentionally centralized in `AccessGuard` (`@Component("access")`)
and called by services. Controllers never decide access. Method security is enabled
so the guard can also be referenced from expressions if needed, but the explicit
service calls keep rules testable and readable.

### Matrix

| Resource    | Admin | Pod lead | Employee |
| ----------- | ----- | -------- | -------- |
| Employee read | Any | Same pod only | Self only |
| Employee write | Yes | No | No |
| Assignment read | Any | Same pod only | Self only |
| Assignment write | Yes | No | No |
| Brand read | Yes | Yes | Yes |
| Brand write | Yes | No | No |
| Process read | Yes | Yes | Yes |
| Process write | Yes | No | No |
| Pod read | Yes | Yes | Yes |
| Pod write | Yes | No | No |
| Operating-rule read | Yes | Yes | Yes |
| Operating-rule write | Yes | No | No |
| Availability read | Any | Same pod only | Self only |
| Availability write | Any | Same pod only | Self only |
| Leave read | Any | Same pod only | Self only |
| Leave request | Any employee | Same pod only | Self only |
| Leave decision | Yes | Same pod only | No |
| Holiday read | Yes | Yes | Yes |
| Holiday write | Yes | No | No |
| Roster / conflict read | Yes | Yes | Yes |
| Pod roster view | Any pod | Own pod only | Own pod only |
| Brand / process roster view | Yes | Yes | Yes |
| Seven-day schedule read | Any | Same pod only | Self only |
| Roster generate / revalidate | Yes | No | No |
| Roster publish / override | Yes | No | No |
| Conflict fix with backup | Yes | No | No |
| Manual roster edit | Yes | No | No |
| Simulate roster change | Yes | No | No |
| Leave approval + revalidation | Yes | Same pod only | No |

`requireEmployeeScheduleWrite` covers availability and leave creation (admin
anywhere, pod lead in-pod, employee self). `requireLeaveDecision` is narrower: admin
anywhere, pod lead in-pod, never the requesting employee — a person cannot approve
their own leave. Roster reads use `requireAuthenticated`: the grid is company-wide
planning data for every role. Phase 4 adds `requirePodRead` (admin any pod, pod lead
own pod, employee own pod). Manual roster edits and simulations are `requireAdmin`,
matching generation and publishing; leave approval uses `requireLeaveDecision`, so a
pod lead can approve inside their pod but never their own request. Generation,
revalidation, publishing and conflict fixes use `requireAdmin`, so the frontend cannot
unlock a write by hiding a button.

List endpoints filter at the query level rather than fetching everything and hiding
rows in the frontend:

- Admin: `findAll...`
- Pod lead: `findAllByPodPodLeadId...`
- Employee: `findByUserId...`

Direct reads load the record then call `AccessGuard`, producing `403 ACCESS_DENIED`
for another employee or another pod. A missing record is `404 NOT_FOUND`. This
distinction is deliberate and covered by `IdorMatrixIT`.

### Why the frontend is not trusted

The SPA hides write buttons and filters navigation by role, but every request is
re-authorized server-side. An employee can craft a `POST /brands` request; it still
returns `403`. An employee can request another employee's ID; it still returns `403`.
The 403 is verified in the integration suite, not just in the UI.

### CORS

Exact origins from `CORS_ALLOWED_ORIGINS`, credentials enabled, methods limited to
the verbs actually used. Wildcards are not accepted. In development the Vite proxy
means the browser often talks same-origin, but CORS is configured correctly for a
separately hosted frontend.

---

## 5. Error model

`ApiException` carries an HTTP status and stable code. `GlobalExceptionHandler`
translates domain, validation, integrity and unexpected failures into one JSON
shape:

```json
{
  "timestamp": "...",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "Request validation failed",
  "path": "/api/v1/employees",
  "fieldErrors": { "email": "must be a well-formed email address" }
}
```

| Status | Typical codes |
| ------ | ------------- |
| 400 | `VALIDATION_ERROR`, `BAD_REQUEST`, `INVALID_POD_LEAD`, `INACTIVE_POD_LEAD`, `INVALID_ROSTER_PERIOD`, `CONFLICT_NOT_FIXABLE`, `INVALID_BACKUP` |
| 401 | `UNAUTHORIZED`, `INVALID_CREDENTIALS`, `ACCOUNT_DISABLED`, `INVALID_REFRESH_TOKEN` |
| 403 | `ACCESS_DENIED` |
| 404 | `NOT_FOUND` |
| 409 | `EMAIL_IN_USE`, `BRAND_EXISTS`, `POD_EXISTS`, `POD_LEAD_ASSIGNED`, `ASSIGNMENT_EXISTS`, `CONFLICT`, `ROSTER_NOT_GENERATED`, `PUBLISH_BLOCKED`, `ROSTER_DOUBLE_BOOKED` |
| 429 | `RATE_LIMITED` |
| 500 | `INTERNAL_ERROR` |

Security filter failures bypass `@RestControllerAdvice`, so `SecurityConfig` writes
the same `ApiError` shape directly for 401/403. Unexpected exceptions are logged
server-side but return a generic message; internal details are not leaked.

---

## 6. Backend structure and decisions

### Clock injection

`AppConfig` defines `Clock` and `PasswordEncoder` beans. `JwtService` and
`AuthService` depend on `Clock`, which makes expiry tests deterministic and avoids
a `SecurityConfig → JwtService → Clock` construction cycle.

### Filter registration

`JwtAuthenticationFilter` and `RateLimitFilter` are Spring beans and are added to
the security chain explicitly. Their servlet auto-registration is disabled with
`FilterRegistrationBean#setEnabled(false)` so they do not run twice.

### Schema management

`ddl-auto=update` in dev and `create-drop` in tests. Flyway is intentionally absent
in Phase 1 to keep the bootstrapping simple; introducing it later should baseline
the existing schema rather than recreate it.

### Roster engine

- `RosterContextLoader` loads one month's employees, brands, processes, assignments,
  operating rules, availability, approved leave and holidays inside a read
  transaction. `RosterContext` precomputes open days, eligibility, minimums and
  per-employee unavailable dates so services never traverse lazy graphs.
- `RosterGenerationService` iterates dates → brands by id → processes by id,
  filters candidates by active status, assignment, availability and the booking map,
  then sorts by fewest month assignments and lowest employee id. The
  `Map<Long, Set<LocalDate>>` map is the double-booking guard.
- `RosterValidationService` recomputes conflicts from persisted entries plus current
  master data. Generation, revalidation and publish all call it, so stored conflicts
  cannot drift from the rules that produced them.
- `BackupSuggestionService` ranks eligible, available, unbooked employees by month
  assignments and returns at most three. Only coverage-type conflicts expose fixes.
- `RosterPublishService` recomputes first, blocks HIGH findings unless `override` is
  true, and stamps `publishedAt` on every entry. Regenerating replaces the month and
  returns an unpublished draft.
- `RosterQueryService` builds the month, coverage and conflict read models inside the
  transaction, including per-brand-process required/scheduled slots and counts.

### No entity exposure

All controller signatures use records. DTOs flatten relationships into IDs and
display names (`podName`, `podLeadEmail`, `brandName`, `processName`,
`employeeName`). This prevents lazy-loading serialization traps and keeps the API
stable if the entity graph changes.

### Validation

Request records use Jakarta Validation (`@NotBlank`, `@Email`, `@Size`, `@NotNull`,
`@Min`). Validation errors are collected into `fieldErrors` by field name. Service
level rules cover cross-entity concerns such as duplicate names, role checks, pod
lead availability and assignment uniqueness.

### Seed design

`DataSeeder` runs only under `dev` and `test`, and exits if any user exists. It
creates deterministic data for demos and tests:

- 1 admin, 5 pod leads, 30 employees, 5 pods, 5 processes, 8 brands.
- Cobalt: 5 assignments across 2 employees.
- Quartz: 4 assignments across 3 employees, including two people on CS.
- Six single-resource brands: one employee covering all five processes each.
- Total: 39 assignments.
- 8 operating rules (40 process rules), 5 public holidays in 2026.
- 30 availability rows: weekday `(n mod 5) + 1` plus Sunday, so `emp1` is off
  Monday and Sunday.
- 2 leave requests: `emp29` approved leave 2026-12-15 → 2026-12-16, `emp30`
  pending comp-off 2026-12-10.
- Quartz has no RETENTION assignment, so generated months intentionally surface
  Quartz/RETENTION coverage conflicts for the conflict panel and report to explain.

The 1:1 lead-to-pod seed means a new pod cannot be created until an unassigned
`POD_LEAD` account exists. The UI explains this; the API returns a conflict rather
than silently stealing a lead.

### Testing strategy

- Unit tests mock repositories to exercise auth edge cases and clock control.
- Integration tests boot the full context against PostgreSQL, use `@Transactional`
  rollback, and drive MockMvc with real JWTs.
- `TestDatabase` creates `smart_roster_test` if the admin connection allows it; the
  suite still requires a real PostgreSQL server because the target database is
  PostgreSQL-specific and H2 is intentionally excluded.
- IDOR tests assert both list scoping and direct-record 403s.
- `RosterIT` covers the Phase 3 scenarios against 2027-03 with isolated test brands:
  leave-driven `NO_AVAILABLE_EMPLOYEE` and `INSUFFICIENT_COVERAGE`, the multi-resource
  no-conflict case, both calendar types, no double-booking, fairness, publish blocking
  and override, overlap/preference revalidation, the inline fix, admin-only writes and
  invalid periods.
- Phase 4 suites use isolated 2027-05…09 fixtures: `PodIdorIT` (pod lead A → pod B =
  403), `ManualEditIT` (edit → audit row → revalidated conflicts, ineligible target and
  double booking), `SimulateChangeIT` (correct affected slots and backups, nothing
  persisted), `PublishedEditIT` (non-admin edit on a published month = 403) and
  `LeaveApprovalIT` (only scheduled dates in the range are revalidated).
- The suite currently reports 97 tests, 0 failures.

---

## 7. Frontend design

### Data flow

`AuthContext` owns the session. On load it calls `/auth/me` when tokens exist,
clears stale tokens on 401, and exposes `login`, `logout` and `refreshUser`.
`ProtectedRoute` blocks unauthenticated routes and preserves the attempted path.

`apiClient` is a small typed `fetch` wrapper:

- Attaches `Authorization` from local storage.
- On 401 (except login/refresh), performs a single shared refresh, then retries the
  original request exactly once.
- On refresh failure, clears tokens and emits `roster:auth-expired`.
- Normalizes API errors into `ApiError` with status, code and field errors.

No Axios interceptor layer and no Zustand store: the session is small enough for
React context, and `fetch` keeps the dependency surface minimal.

### Routes and pages

- `/login` — split hero/form, demo credential fill, show/hide password.
- `/employees` — searchable, pod-filterable ledger with role-scoped metrics.
- `/employees/:id` — identity, then Assignments / Availability / Leave tabs, admin
  edit/soft delete.
- `/brands` — registry cards, per-brand process coverage, single vs multi-resource.
- `/brands/:id` — Assignments and Operating rules tabs, admin assignment add/remove.
- `/processes` — canonical process register with coverage counts.
- `/pods` — pod cards with lead, visible people, assignments, brands, admin forms.
- `/holidays` — public holiday register, admin create/edit/delete, read-only otherwise.
- `/roster` — company assignment grid with sticky day headers, per-cell initials,
  capacity bars, brand/process filters and a conflict side panel. Admins can click a
  placement to open the manual edit dialog, revalidate, publish with an explicit
  override, fix coverage conflicts inline and run the change-impact desk.
- `/roster/generate` — month draft generation, month status and an engine summary.
- `/roster/coverage` — brand-process coverage report with required/scheduled slots,
  coverage bars, high-conflict counts and an at-risk list.
- `/roster/pods` and `/roster/pods/:podId` — pod chooser then a scoped person-by-day
  grid with member list and pod conflicts. Employees and pod leads only see their own
  pod; the API enforces the same rule.
- `/roster/brands` and `/roster/brands/:brandId` — brand chooser then a process-by-day
  grid with coverage bars and the brand calendar note.
- `/roster/processes` and `/roster/processes/:processId` — process chooser then a
  brand-by-day grid, useful for seeing one process across the company.
- `/roster/me` — seven-day heatmap for one person: approved leave, weekly off,
  scheduled placements and free days, with previous/next week navigation.
- Shared Phase 4 components: `ManualEditDialog` keeps the slot fixed, previews impact
  through the simulation endpoint and requires an override reason; `SimulateChangePanel`
  handles absence/reassignment previews and applies backups as real edits;
  `ApproveLeaveDialog` calls the approval endpoint and reports revalidated dates.

The employee landing route is `/employees/:id`; other roles land on `/employees`.
Unknown paths redirect through the protected shell. Roster pages keep the selected
month in the URL (`?month=YYYY-MM`) so links and reloads preserve context.

### Design system (Unslop)

- Off-white paper (`#f7f6f1`), near-black ink (`#14201e`), single teal accent
  (`#0f766e`), rust for destructive actions. No purple, no gradients used as
  decoration, no emoji.
- IBM Plex Sans for prose and headings, IBM Plex Mono for labels, counts and
  identifiers. Uppercase micro-labels with wide tracking.
- Hairline borders, flat cards, square corners, restrained shadows. Data density is
  shown with mono numerals and thin rules rather than colorful badges.
- The roster grid uses sticky day headers and a sticky brand column, mono employee
  initials per cell, teal capacity fills, amber left borders for the conflict panel
  and rust for HIGH findings. Sundays are tinted for calendar context rather than
  decorated. The seven-day heatmap reuses the same palette: teal scheduled, rust leave,
  deep paper weekly off, paper-card free.
- The login screen is the only full-bleed dark surface; the working app is light and
  ledger-like.
- Every page states its access scope in plain language so the role model is visible,
  not implied.

Accessibility: semantic headings, labelled inputs, `aria-current` navigation,
dialog `role`/`aria-modal`, escape-to-close, visible focus rings, status/alert roles
for notices, and text labels alongside color.

### Scope-aware counts

Pages that show people or assignment totals rely on the API-scoped lists. An
employee therefore sees only their own record and assignments; a pod lead sees their
pod. The UI says so explicitly instead of implying company-wide totals. This keeps
the frontend honest without duplicating authorization logic.

---

## 8. Deployment topology (Phase 5)

The application ships as two independently deployable pieces plus a managed database:

| Piece | Host | Build | Notes |
| --- | --- | --- | --- |
| API | Render (Docker) | `backend/Dockerfile` with build context `backend/`: Maven build stage, Java 17 JRE runtime stage, non-root user | Render injects `PORT`; the entrypoint maps it to `server.port` |
| SPA | Vercel | Vite build from `frontend/`, `vercel.json` sets the SPA rewrite and security headers | `VITE_API_BASE_URL` is embedded at build time |
| Database | Neon PostgreSQL | None; Hibernate `ddl-auto=update` on first boot | Use the pooled JDBC URL with `sslmode=require` |

The environment contract is `DATASOURCE_URL`, `JWT_SECRET`, `CORS_ORIGINS` and
`VITE_API_BASE_URL`. `application.yml` prefers the new names and falls back to
`SPRING_DATASOURCE_*`, `CORS_ALLOWED_ORIGINS` and `SERVER_PORT`, so an existing
environment keeps working. CORS lists exact origins only: credentials are sent, so a
wildcard is rejected by design. With `SPRING_PROFILES_ACTIVE=dev` the demo
organisation is seeded when `app_users` is empty; that is a demo convenience, not
production hardening (no secret manager, migration tool or in-app TLS in this phase).

`docker-compose.yml` runs PostgreSQL 16 and the API together for local work and calls
the database by its service name (`postgres`), so the host-side `DATASOURCE_URL` is
not reused inside the container. The frontend stays on `npm run dev` locally or on
Vercel.

---

## 9. Trade-offs and deferred work

| Decision | Why now | Cost / later |
| -------- | ------- | ------------ |
| Hibernate `ddl-auto` | Fast Phase 1 bootstrap | Add Flyway with a baseline before production |
| JWT access tokens cannot be revoked | Stateless simplicity | Short TTL; add denylist/refresh-family tracking if needed |
| In-memory rate limiter | No extra infrastructure | Move to Redis/gateway for multiple instances |
| Refresh rotation without grace window | Security-first | Concurrent tabs can force a re-login |
| Hard delete for brands | Reference data | Assignments block deletion; no archival UI |
| Soft delete for employees | Preserve assignment history | No restore endpoint yet |
| No pagination | Seeded dataset is small | Add page/size contracts before data grows |
| Pod creation needs an unassigned lead | Enforces one-pod-per-lead | User provisioning is a Phase 2+ concern |
| Pod/brand/process reads open to all roles | Org-wide reference visibility | Revisit if commercial confidentiality requires it |
| Weekly off days capped at two | Product rule for Phase 2 | Needs a per-brand policy if teams need three |
| Leave overlap blocks pending + approved | Prevents double booking | Swap/cancel flows remain deferred |
| No leave balance or accrual ledger | Phase 2 is request + decision only | Add balances when comp-off accrual is specified |
| Operating rules replace whole process set | Keeps the contract unambiguous | Bulk edit must round-trip every process |
| No unique employee/date constraint | Lets validation persist and report `OVERLAP` | Generator and fix path must guard duplicates themselves |
| Deterministic greedy generation | Explainable, reproducible and testable fairness | Not a global optimum; a solver can replace it later |
| Publish gate recomputes conflicts | Master-data edits cannot slip through silently | Publishing can block after a change; override is explicit |
| Inline fix accepts only suggested backups | Stays inside eligibility/availability rules | Manual grid editing is a separate admin path with an audit trail |
| Roster reads open to all authenticated roles | Company-wide planning visibility | Revisit if rosters become commercially sensitive |
| Pod view scoped, brand/process views open | Pod membership is sensitive; brand/process planning is org-wide | Tighten if brand ownership becomes confidential |
| Manual edits carry a free-text reason | Fast operator workflow, auditable trail | Add reason codes if reporting needs categories |
| Simulation recomputes in memory | No draft slots or schema for hypothetical rosters | Large months repeat validation cost; acceptable at current size |

Phase 5 ships the deployment artifacts, final README, demo script and polish audit.
A later phase can add shift templates, swap flows, notifications and exports on top
of these rules, availability, leave, roster and edit-log records, without changing
the Phases 1–5 authorization semantics without tests.
