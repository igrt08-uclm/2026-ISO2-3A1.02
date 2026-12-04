# Plan – C8 Notifications Design (#284)

> Plan for the Design discipline of Component C8 (*Notifications*: UC02), following [AGENTS.md](../../AGENTS.md)
> (D-025, D-046, D-047, D-048) and [doc/plans/TEMPLATE.md](TEMPLATE.md). It fixes the domain rules, contracts, screen
> flow and user-facing texts owned by Design (*Decision ownership*, `AGENTS.md`), and the read contracts of the D-036
> patches that C8 needs (C2 #347, C3 #348, C5 #350, C7 #351).

| | |
|---|---|
| **Use case issue** | #284 *UC02 – Receive automatic notifications and reminders about appointments* (`Refs #284`) · branch `feature/c8-design-it9` |
| **Versions** | C8 `1.0.0` (module `c8-notifications`, server and client) · Product `v0.9.0` · Milestone 6 |
| **Specification & analysis** | #284 (agreed 03/12/2026), #356 (answers of Requirements, 04/12/2026), [AN-C8-DECISIONS.md](../analysis/AN-C8-DECISIONS.md) D88–D95, [UC02-notifications-sequence.puml](../analysis/UC02-notifications-sequence.puml) |
| **Design sources** | `doc/design/common/{C1,C2,C3,C5,C7}-common.puml`, [C7-design.md](C7-design.md) and [C3-design.md](C3-design.md) (format), `DECISIONS.md` (D-016, D-022, D-023, D-024, D-030, D-036) |
| **Plan approved by** | Denis Ionescu (Design of C8), 04/12/2026 |

---

## Questions and answers (Step 2)

Points left *To confirm* by the analysis, answered by Denis (Design of C8) on 04/12/2026:

- **Q1 – Contracts?**
  **A:** One public contract, `INotificationService.getMyNotifications(requester) : List<Notification>` (UC02 steps 7–9).
  The hourly check is not a client operation: `NotificationService.checkNotifications()` is public only on the server
  class and is called by `NotificationTimer` (D89, D93).
- **Q2 – `Notification` (D90)?**
  **A:** One entity with `type` (`REMINDER`, `REPORT_AVAILABLE`), `status` (`SENT`, `FAILED`, `NOT_DELIVERED`) and
  `channel` (`EMAIL`, `SMS`, `null` when not delivered). `appointmentId` is set for a reminder and `reportId` for a
  report notice; the other one is `null`. ID `NOT-0001`. A failed attempt is updated in place (same id, new date,
  status and channel), so there is never more than one notification per appointment or report (D91).
- **Q3 – Timer (D89)?**
  **A:** `NotificationTimer` runs `checkNotifications()` every hour with a `ScheduledExecutorService` (first run when
  the server starts); `Main` starts it and stops it on exit. The interval (1 hour) and the window (24 hours) are
  constants of C8, not C2 parameters (D89).
- **Q4 – Messaging service (D92)?**
  **A:** The analysis boundary `IU_MessagingSystem` becomes `IMessagingGateway` / `MessagingGatewaySimulator` (same
  pattern as `IRisPacsGateway` in C2): `send(channel, address, text) : boolean`; `false` means the service is not
  available. The simulator never sends a real message (D-016), returns `true` by default and has
  `setAvailable(boolean)` for tests and the demo.
- **Q5 – How does the Timer read data of other components without a user (D93, D94)?**
  **A:** Through **internal readers**, one per D-036 patch: no `requester` and no permission check, because the
  caller is the Timer and no user is involved (D93). They are wired **only** into `NotificationService` in `Main` and
  are never given to the client:
  - C5 (#350) `IReminderAppointmentReader.findAppointmentsStartingBetween(from : LocalDateTime, to : LocalDateTime) : List<Appointment>`
  - C7 (#351) `IReportNoticeReader.findValidatedReports() : List<ValidatedReportRef>` (view `reportId`, `patientId`, `validatedAt`; never the content of the report, #284)
  - C3 (#348) `IPatientContactReader.getPatientContact(patientId : String) : PatientContact` (view `patientId`, `fullName`, `email`, `phone`, `active`)
  - C2 (#347) `ITestTypeReader.getTestTypeForNotifications(testTypeId : String) : TestType`
- **Q6 – Linked patient (D93)?**
  **A:** As C6 (AN-C6 D48): `IRoleManagementService.getLinkedPatientId(requester)`; the client never sends a
  `patientId`.
- **Q7 – Screen?**
  **A:** `IU_Notifications`, a read-only list opened from the welcome screen with the button *My notifications*
  (only with `USE_PATIENT_PORTAL`).

---

## Required D-036 patches (code PRs outside this PR)

| Component | Patch | Operation for C8 | Rule |
|---|---|---|---|
| **C5** (#350) | `IReminderAppointmentReader` in `common.appointments.contracts`, realized by `AppointmentService` | `findAppointmentsStartingBetween(from, to)` | Appointments `BOOKED` or `RESCHEDULED` with `from ≤ start < to`; `null` arguments → empty list |
| **C7** (#351) | `IReportNoticeReader` + view `ValidatedReportRef` in `common.reports`, realized by `DiagnosticReportService` | `findValidatedReports()` | Every report `VALIDATED`, oldest validation first |
| **C3** (#348) | `IPatientContactReader` + view `PatientContact` in `common.patients`, realized by `PatientService` | `getPatientContact(patientId)` | `null` if the patient does not exist; inactive patients are returned with `active = false` |
| **C2** (#347) | `ITestTypeReader` in `common.configuration.contracts`, realized by `SystemParameterService` | `getTestTypeForNotifications(testTypeId)` | `null` if it does not exist |

None of these readers registers an audit event: the Timer registers what it sends (D93).

---

## Files

| File | Action |
|---|---|
| `doc/plans/C8-design.md`, `doc/plans/C8-context.md` | create |
| `doc/design/common/C8-common.puml` | create (`Notification`, the three enums, `INotificationService`) |
| `doc/design/C8-server-design.puml`, `C8-client-design.puml` (+ PNGs) | create |
| `doc/design/common/C2-common.puml`, `C3-common.puml`, `C5-common.puml`, `C7-common.puml` | add the readers and views of the patches (Q5) |

*(Rule 23 / D-048: `AGENTS.md`, `DECISIONS.md`, `agents/*.md` and `.github/` are not modified.)*

---

## Target design specification

### Packages & Maven modules (D-032)
- `common`: `es.uclm.esi.iso2.common.notifications.{domain,contracts}`
- `server/c8-notifications` (`server-c8-notifications`): `es.uclm.esi.iso2.server.notifications.{service,integration,persistence}`
- `client/c8-notifications` (`client-c8-notifications`): `es.uclm.esi.iso2.client.notifications.presentation`

### Classes
- **Domain:** `Notification` «entity», `NotificationType`, `NotificationStatus`, `NotificationChannel`.
- **Server:** `NotificationService` «control» (realizes `INotificationService`; uses `INotificationRepository`,
  `IMessagingGateway`, the four readers, `IRoleManagementService`, `IAuditRecorder`, `Clock`), `NotificationTimer`
  «control», `IMessagingGateway` / `MessagingGatewaySimulator` «boundary», `INotificationRepository` /
  `InMemoryNotificationRepository` (`Map`, D-030; `findReminderOf`, `findReportNoticeOf`, `findByPatient`).
- **Client:** `IU_Notifications(notificationService, requester, onBack)` with `loadNotifications()`,
  `showNotifications(list)`, `showEmpty()`, `showErrors(errors)`, `showAccessDenied()`.

---

## Domain rules, audit & user-facing texts (Design-owned)

### `checkNotifications()` (Timer, author `"system"`, no permission, D93)
1. `now = LocalDateTime.now(clock)`.
2. **Reminders:** `findAppointmentsStartingBetween(now, now.plusHours(24))`. For each appointment:
   - existing `findReminderOf(appointmentId)` with status `SENT` or `NOT_DELIVERED` → skip (D91);
   - `getPatientContact(patientId)` is `null` or `active == false` → skip, nothing is saved or registered (D-024);
   - text (below), with `getTestTypeForNotifications(testTypeId)`; then **deliver** (step 4).
3. **Report notices:** `findValidatedReports()`. For each report: existing `findReportNoticeOf(reportId)` with status
   `SENT` or `NOT_DELIVERED` → skip; inactive or unknown patient → skip; otherwise **deliver** the notice text.
4. **Deliver:** e-mail if the patient has one (not blank), otherwise SMS to the phone (D92).
   - Neither → status `NOT_DELIVERED`, `channel = null`, audit `NOTIFICATION_NOT_DELIVERED`.
   - `send(...)` returns `true` → `SENT`, audit `NOTIFICATION_SENT`.
   - `send(...)` returns `false` or throws → `FAILED`, audit `NOTIFICATION_FAILED`; it is tried again in the next check.
   - The notification is saved (created with a new id, or the `FAILED` one updated) with `date = now`. Audit target
     `"PATIENT:" + patientId`.
5. One failing appointment or report never stops the check; the others go on.

### `getMyNotifications(requester)` (patient)
1. No `USE_PATIENT_PORTAL` → `register(requester, "ACCESS_DENIED", "USE_PATIENT_PORTAL")` and `AccessDeniedException`.
2. `getLinkedPatientId(requester)` `null`/blank → `ValidationException("No patient record is linked to this user account")` (same text as C6).
3. Every notification of the patient, newest `date` first, with every status (D93). Audit `NOTIFICATIONS_ACCESSED`
   (`"PATIENT:" + patientId`), also when the list is empty.

### Texts of the notifications
| Type | Exact text |
|---|---|
| Reminder | `"Reminder: you have an appointment for " + testTypeName + " on " + dd/MM/yyyy + " at " + HH:mm + " in room " + room + ". Preparation: " + preparation` — when the test type has no preparation: `"... in room " + room + ". No preparation is needed."` |
| Report notice | `"A new diagnostic report is available. You can consult it in the patient portal."` (never the content, #284) |

### `IU_Notifications` (client)
| Element | Exact text / behaviour |
|---|---|
| Title and welcome button | Window title `Radiodiagnostics System - My notifications`; welcome button `My notifications`, only with `USE_PATIENT_PORTAL` |
| Table | Columns `Date` (`dd/MM/yyyy HH:mm`), `Type` (`Reminder`, `Report available`), `Status` (`Sent`, `Failed`, `Not delivered`), `Message`; read-only, newest first |
| Empty | `"You have no notifications."` |
| Access denied | `"You do not have permission to consult notifications."`; table empty, only `Back` enabled |
| Not linked / unexpected error | the server text of the `ValidationException` · `"The notifications could not be loaded."` |

---

## Design diagrams (UC02)

### `C8-server-design`
Source: [`C8-server-design.puml`](../design/C8-server-design.puml) · shared types: [`common/C8-common.puml`](../design/common/C8-common.puml)

![C8 server design](../design/C8-server-design.png)

### `C8-client-design`
Source: [`C8-client-design.puml`](../design/C8-client-design.puml)

![C8 client design](../design/C8-client-design.png)

---

## Steps
- [ ] 1. This plan, `C8-context.md`, the C8 diagrams and the readers of the patches, with the PNGs.
- [ ] 2. Pull request (`Refs #284`), approved by another member (D-001); patch owners confirm their readers (D-036).

## Verification
- [ ] Every message of UC02 (1–23) and alternatives 4/12, 6a/13a, 8a/15a, 19a, 23a maps to an operation, rule or text.
- [ ] All `!includesub` references resolve; the C8 diagrams render.
- [ ] No shared process files changed (rule 23, D-048).

## Status
- **In progress:** Step 1
- **Next step:** review by Denis, then pull request
- **Open questions:** none
- **Last update:** 04/12/2026, Denis Ionescu
