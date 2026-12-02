# Smart Roster - Demo Script

A 3-5 minute recorded walkthrough for the assessment submission. The script covers
the required beats: login -> generate -> show conflicts -> fix -> approve leave ->
self-view.

Target length: **4 minutes 30 seconds**. Record at 1080p or 720p with the browser at
100% zoom. Use the seeded demo accounts and a fresh December 2026 roster.

---

## Before recording

### 1. Reset to a clean demo database (local only)

```bash
docker compose down -v
docker compose up --build -d
```

Wait for the backend to seed the demo organisation, then open the frontend at
<http://localhost:5173>. On a deployed environment, use a fresh Neon branch and
re-seed with `SPRING_PROFILES_ACTIVE=dev`, or restore the demo database before
recording.

### 2. Apply the three pre-flight assignments (once, not recorded)

These assignments make the multi-resource and leave-revalidation beats visible. They
are normal admin actions, not fixtures or hidden shortcuts.

1. Sign in as `admin@datastraw.test` / `Admin@123`.
2. Open **Brands > Quartz > Assign employee**.
   - Employee: **Priya Menon**
   - Process: **RETENTION**
   - Click **Create assignment**.
3. Repeat for **Brands > Quartz > Assign employee**.
   - Employee: **Aditya Joshi**
   - Process: **RETENTION**
   - Click **Create assignment**.
4. Repeat for **Brands > Quartz > Assign employee**.
   - Employee: **Harish Kumar**
   - Process: **ACC**
   - Click **Create assignment**.
5. Confirm the pending leave on Harish exists. Open **Employees > Harish Kumar >
   Leave**. The row should show a pending **Comp off** on **10 Dec 2026** from the
   seed. Do not approve it yet.

Why these three:

- Priya and Aditya cover Quartz RETENTION with different weekly off days (Monday and
  Tuesday), so one of them is always available and the other is a free backup.
- Harish is assigned to Quartz ACC. Quartz ACC's existing person, Dev Patel, is off
  on Thursdays, so Harish is scheduled on Thursday 10 December - the exact day of
  his pending comp-off. Approving it has a real roster impact.

> If you cannot reset the deployed demo, the pre-flight assignments may already
> exist. The assignment form will return a duplicate error; close it and continue.

---

## Recording script

### 0:00 - 0:20 | Login and orientation

**Show:** Login screen.

**Do:**

1. Click the **Admin** demo account button, then **Sign in**.
2. Land on **Employees**.
3. Briefly point at the left rail: Employees, Brands, Processes, Pods, Holidays,
   Company roster, Generate, Coverage, Pod view, Brand view, Process view, My week.
4. Point at the footer: **Administrator** scope.

**Say:**

> This is the Smart Roster Management System for Datastraw. The server enforces
> scope for admins, pod leads and employees. I am signed in as an administrator, so
> I can generate the month and resolve conflicts.

### 0:20 - 0:55 | Generate December 2026

**Show:** **Generate** in the left rail.

**Do:**

1. Set the month picker to **December 2026**.
2. Click **Generate draft** (or **Regenerate draft** if a draft already exists).
3. Wait for the notice: `Draft generated with ... entries and ... high-severity
   conflicts.`

**Say:**

> Generation reads assignments, each brand's operating calendar and minimum
> headcount, weekly availability, approved leave and public holidays. It is
> deterministic: dates first, then brands and processes by id, fewest assignments
> first, lowest employee id as the tie-break, and a booking guard so nobody is
> double-booked. The draft is immediately validated.

### 0:55 - 1:40 | Show the conflicts

**Show:** Click **Open roster grid** (or **Company roster**).

**Do:**

1. Point at the month chips: **Draft**, entries, coverage percentage, high conflicts.
2. Point at a rust cell in the grid and the **Conflict panel** on the right. Read one
   high-severity message aloud, for example a `NO_AVAILABLE_EMPLOYEE` or
   `INSUFFICIENT_COVERAGE` row.
3. Scroll to **Quartz / RETENTION** and point out that it is covered: Priya and
   Aditya alternate, and the other is free.
4. Scroll to **Quartz / ACC** or a single-resource brand and point at the weekly gap.
5. Tick **Rows with conflicts** to narrow the grid.

**Say:**

> The grid is a planning view for every authenticated role; only admins can act on
> it. Rust is a HIGH conflict, amber is LOW. Quartz RETENTION is healthy because two
> people cover one required seat. A single-resource brand is a single point of
> failure: when its one person has a weekly off, the system reports a real coverage
> gap instead of silently assigning somebody unqualified. The panel also shows when
> no free eligible backup exists.

### 1:40 - 2:40 | Fix a change through the impact desk

**Show:** The **Change handling** panel in the right column of the company roster.

**Do:**

1. Keep the mode on **Absence**.
2. Employee: **Priya Menon**.
3. From: **2026-12-03**. To: **2026-12-03**.
4. Click **Run impact simulation**.
5. Point at the before/after entries and high-conflict metrics, then the affected
   **Quartz / RETENTION** slot showing `1 -> 0 / 1 - Gap`.
6. In **Override reason for backup assignment**, type:
   `Priya unavailable on 3 Dec; Aditya covers Quartz retention.`
7. Click the suggested backup **Aditya Joshi**.
8. Wait for the notice: `Backup assigned ... Coverage and conflicts recalculated.`
9. Point at the grid cell changing from Priya's initials to Aditya's initials.

**Say:**

> Simulation is read-only: it builds an in-memory booking map and shows exactly which
> brand/process slots are affected, the coverage delta and the eligible backups. It
> persists nothing. Applying a backup is a separate real edit: the server requires
> the override reason, writes the entry audit fields, appends an immutable edit log
> and revalidates the affected dates. That is why the reason is mandatory.

**If the date does not show Priya:** use **2026-12-01** through **2026-12-05** and
apply the first suggested backup; the same principle is visible. If a suggested
backup is unavailable because of a weekly off, choose another date in the range.

### 2:40 - 3:30 | Approve leave with date-scoped revalidation

**Show:** **Employees > Harish Kumar > Leave**.

**Do:**

1. Open the **Leave** tab.
2. Find the pending **Comp off** on **10 Dec 2026**.
3. Click **Approve**.
4. In the dialog, point at the note **Only scheduled dates are revalidated**.
5. Optionally add: `Approved. Cover Quartz ACC on 10 Dec.`
6. Click **Approve leave**.
7. Read the notice: `Leave approved. Revalidated 1 scheduled date. 1 high conflict
   on those dates.`

**Say:**

> Approval is not a blind status change. The server recomputes conflicts only for the
> dates in the leave range where this person is actually scheduled. Here Harish is
> scheduled on Quartz ACC on 10 December, so that one date is revalidated and becomes
> a HIGH coverage conflict. The rest of the month keeps its existing conflict history.
> Rejection still uses the normal decision endpoint.

### 3:30 - 4:15 | Personal week heatmap

**Show:** Click **My week** on the employee record.

**Do:**

1. The URL becomes `/roster/me?employeeId=30`.
2. In the **Week of** date input, choose **2026-12-09**. The page normalises the week
   to Sunday **6 December** through Saturday **12 December**.
3. Point at **10 December**: rust background, **On leave**, and the Quartz ACC
   placement still listed.
4. Point at the legend: teal scheduled, rust approved leave, deep paper weekly off,
   paper-card free.
5. Point at the counts: scheduled, on leave, weekly off, free.

**Say:**

> This is the same roster data seen from one person's perspective, not a separate
> plan. The week is Sunday to Saturday. The 10th is rust because approved leave takes
> precedence, and the placement remains visible so the planner can see what has to be
> covered. A pod lead can open only their own pod; an employee can open only
> themselves. The API enforces that scope even if the URL is typed directly.

### 4:15 - 4:30 | Close

**Show:** Company roster or the employee week.

**Say:**

> The engine is deterministic and explainable, conflicts are first-class records, and
> every human override is audited. The same build runs locally with Docker and is
> deployed with Render, Vercel and Neon. The README contains the setup, the
> architecture diagram and the eight design answers.

---

## Optional 20-second scope proof

If time allows, add this before the close:

1. Click **Sign out**.
2. Sign in as `emp30@datastraw.test` / `Emp@123`.
3. The app redirects to Harish's own employee record.
4. Click **My week**; the heatmap opens without an `employeeId` query parameter.
5. State: "The same request for another employee returns 403; the UI is not the
   security boundary."

---

## Demo checklist

- [ ] December 2026 selected everywhere.
- [ ] Pre-flight assignments created: Priya + Aditya on Quartz RETENTION, Harish on
      Quartz ACC.
- [ ] Generation notice visible long enough to read.
- [ ] Conflict panel and at least one HIGH message shown.
- [ ] Simulation clearly labelled read-only, then a backup applied with a reason.
- [ ] Leave approval notice reports the revalidated date count.
- [ ] Heatmap set to the week of 6-12 December and the 10th visible.
- [ ] Browser notifications, personal tabs and real secrets are not visible.
- [ ] Final length between 3 and 5 minutes.

## Troubleshooting while recording

- **No December draft appears** - generate it first; the coverage screen can be empty
  before a draft exists.
- **Priya is not scheduled on 3 December** - use the full 1-5 December range; the
  simulation lists every affected slot.
- **The backup button is disabled or absent** - the other person is off or already
  booked. Pick another date in the range, or simulate Aditya instead of Priya.
- **Harish's leave shows "No scheduled dates needed recomputing"** - the Quartz ACC
  assignment was not created, or Dev was scheduled on the 10th. Re-check the
  pre-flight assignment and regenerate.
- **A 403 appears** - the signed-in account is outside the record's scope. Sign in as
  the admin for the full walkthrough.
