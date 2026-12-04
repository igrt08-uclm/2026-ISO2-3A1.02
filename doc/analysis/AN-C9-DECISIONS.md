# DECISIONS

Radiodiagnostics and Medical Imaging Management System (SESCAM)
Iteration 10 (Milestone 7) – Analysis discipline
- C9 Statistics ([#287](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/287)): UC11 ([#288](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/288)), UC16 ([#291](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/291)) and UC21 ([#294](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/294)), D96–D104

Each entry records the context, the decision and the rationale. The numbering continues from [AN-C8-DECISIONS.md](AN-C8-DECISIONS.md) (D88–D95); the rules of [AN-IT1-DECISIONS.md](../AN-IT1-DECISIONS.md), [AN-C2-C3-DECISIONS.md](../AN-C2-C3-DECISIONS.md), [AN-C4-DECISIONS.md](../AN-C4-DECISIONS.md), [AN-C5-DECISIONS.md](../AN-C5-DECISIONS.md), [AN-C6-DECISIONS.md](AN-C6-DECISIONS.md) and [AN-C7-DECISIONS.md](AN-C7-DECISIONS.md) still apply (BCE pattern D07, naming D08, `AuditLog` written by every use case D10, permission check shown explicitly D16). The decisions of the team are written `D-0xx`; the decisions of the analysis, `Dxx`.
Status: **Agreed** = decided by the team · **To confirm** = proposed, pending team approval.

Artefacts of this iteration (PlantUML, the official version since D-046):
- [`UC11-own-metrics-sequence.puml`](UC11-own-metrics-sequence.puml)
- [`UC16-operational-reports-sequence.puml`](UC16-operational-reports-sequence.puml)
- [`UC21-global-statistics-sequence.puml`](UC21-global-statistics-sequence.puml)

As in C6, C7 and C8, the alternative scenarios are `alt`/`else` fragments, and their messages take the number of the step where they start plus a letter.

---

## A. Scope of Iteration 10

### D96 – Iteration 10 covers UC11, UC16 and UC21 in the new component C9
- **Status:** Agreed ([#344](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/344), wiki *It10 C9 Statistics*)
- **Context:** The requirements of the three use cases were agreed on 03/12/2026. #344 asks Analysis to start C9 after UC08 and UC02.
- **Decision:** This document analyses UC11 (C9 1.0.0), UC16 (1.1.0) and UC21 (1.2.0). C9 is new and only reads: it stores nothing, so it has no entity of its own.
- **Rationale:** D-011: each iteration only models its own use cases.

---

## B. Use case flows

### UC11 – Consult operational metrics about own orders
**Main flow**
1. The physician chooses a period (by default the last 30 days) and, optionally, a test type. → msgs 1–2
2. The system checks the permission (UC18). → msg 3
3. The system reads the orders that the physician asked for in the period (D98), their scheduling needs, their appointments and the schedules of the rooms. → msgs 4–7
4. The system calculates the waiting time, the resource utilisation and the follow-up adherence (D97), registers the access and shows them in a table. → msgs 8–9

**Alternative flows**
- 3a. No permission: the attempt is registered in the audit log and access is denied.
- 4a. The end of the period is before the start: rejected with a readable message (D102).
- 9a. No orders in the period: the screen says so and shows no figures.
- A metric that cannot be calculated is shown as "not available" (D97); it is not a separate branch of the diagram.

### UC16 – Generate operational reports on schedule occupancy rates
**Main flow**
1. The admissions staff choose a period and, optionally, a test type or a room. → msgs 1–2
2. The system checks the permission (UC18). → msg 3
3. The system reads the appointments of the period in every state (D99), their scheduling needs and orders, and the schedules of the rooms. → msgs 4–7
4. The system calculates the occupancy per room and in total, the waiting time and the cancellations (D97), registers the generation and shows the report. → msgs 8–9

**Alternative flows**
- 3a. No permission: the attempt is registered in the audit log and access is denied.
- 4a. The end of the period is before the start: rejected with a readable message.
- 9a. No appointments in the period: the report says so and shows no figures.

### UC21 – Generate global statistics and usage reports
**Main flow**
1. The system administrator chooses a period. → msgs 1–2
2. The system checks the permission (UC18). → msg 3
3. The system counts the patients, orders, appointments by state, performed procedures and validated reports (D100). → msgs 4–8
4. The system reads the records of the audit log of the period and the role of each user, and counts the logins, the failed logins and the actions per role and per type of action (D101). → msgs 9–10
5. The system registers the generation and shows the report. → msgs 11–12

**Alternative flows**
- 3a. No permission: the attempt is registered in the audit log and access is denied.
- 4a. The end of the period is before the start: rejected with a readable message.
- 12. No activity in the period: the report says so and shows zeros; it is the same message 12 with zero counts.

---

## C. Analysis model

### D97 – The definitions of the figures
- **Status:** Agreed for the definitions (#344 answer 2, wiki *It10 C9 Statistics*) · To confirm for the details written in *Analysis reading*
- **Decision:** The three use cases use the same definitions, calculated when asked from the data of C2, C4 and C5; nothing is stored:
  - **Waiting time:** from the creation of the order (`ClinicalOrder.creationDate`, AN-C4 D31) to the start of its appointment (`Appointment.start`), as average, minimum and maximum.
  - **Occupancy** (UC16) and **resource utilisation** (UC11): the booked time of the appointments (end − start) over the time offered by the `Schedule` of the rooms in the period.
  - **Cancellations** (UC16): the number of appointments CANCELLED and their share over all the appointments of the period, counted by the date of the appointment.
  - **Follow-up adherence** (UC11): of the scheduling needs of the follow-up orders (UC07), the share whose appointment was EXECUTED.
- **Analysis reading:**
  - An appointment counts for the waiting time and the booked time when it is BOOKED, RESCHEDULED or EXECUTED (#288: "booked or executed"); a CANCELLED one does not.
  - For the adherence, the needs counted are those of the follow-up orders of UC11 (D98) whose due date is in the period and not after today, so that future needs do not lower the share; a CANCELLED need (AN-C2-C3 D79) is not counted.
  - A figure is "not available" when its denominator is zero: no appointment for the waiting time, no time offered by the schedules, no follow-up need for the adherence.
  - Each use case keeps its own control (AN-IT1 D07); whether the calculations are shared by one class is a question of Design.
- **Rationale:** #344: the same definitions in UC11, UC16 and UC21, using only data that exists (C5 stores no booking or cancellation dates).

### D98 – What UC11 counts
- **Status:** To confirm
- **Decision:** UC11 counts the orders that the physician asked for (AN-C4 D31) **created in the period** (`getOrdersByRequester`, msg 4), of the test type chosen if any. Their needs and appointments are read from them (msgs 5–6). The utilisation uses the schedules of the rooms where those appointments were booked, over the same period (msg 7).
- **Alternatives:** Count the orders whose appointment starts in the period.
- **Rationale:** #288 says "no orders in the period", so the period filters the orders; a physician never sees other physicians' orders.

### D99 – What UC16 counts
- **Status:** To confirm
- **Decision:** UC16 counts the appointments **whose date is in the period** (`getAppointments`, msg 4), in every state, of the test type or the room chosen if any. The cancelled ones are counted for the cancellations; the others for the occupancy and the waiting time (D97). Through their needs it reads the creation date of their orders (msgs 5–6).
- **Rationale:** #291 counts the cancellations "in the period of the date of the cancelled appointment"; using the same date for the other figures keeps one period for the whole report.

### D100 – Global statistics of UC21
- **Status:** To confirm
- **Decision:**
  - Patients: the current number of active and inactive patients (`Patient.active`, AN-C2-C3 D25), not of the period: `Patient` has no registration or discharge date.
  - Orders created in the period; appointments of the period by state (as D99); procedures performed in the period (`ProcedureExecution` with `performed` = true, by its date, AN-C7 D61–D62); reports validated in the period (`validationDate`, AN-C7 D64).
  - The waiting time is not shown: #294 makes it optional, and it is already in UC16.
- **Rationale:** #294 step 2; only totals, never data of a patient.

### D101 – Usage report of UC21
- **Status:** To confirm
- **Decision:** From the records of the audit log of the period (msg 9): the logins are the records of `registerAccess` (UC22 msg 7) and the failed logins those of `LOGIN_FAILED` (UC22 msgs 3a, 5a, 5c). The actions are counted per type of action and per role of the user of each record (msg 10); the records of the Timer of C8 (user `system`, AN-C8 D93) are counted under "system". Nothing is shown per user: the detail is in UC19.
- **Rationale:** #294 step 3 and rules.

### D102 – Permissions, audit and the period
- **Status:** Agreed for the permissions (#344 answer 1, patch [#346](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/346)) · To confirm for the names of the events and the period check in UC11
- **Decision:**
  - UC11 uses `CONSULT_OWN_METRICS` (physician), UC16 `GENERATE_REPORTS` (admissions staff) and UC21 `GENERATE_STATISTICS` (system administrator), in the single patch of C1.
  - A denied attempt is registered (`ACCESS_DENIED`), and so is every use: `OWN_METRICS_CONSULTED`, `OPERATIONAL_REPORT_GENERATED` and `GLOBAL_STATISTICS_GENERATED`.
  - The three use cases reject a period whose end is before its start (4a). #291 and #294 say so; #288 does not, but the same rule is proposed for UC11 so that the three behave alike.
- **Rationale:** #288, #291 and #294 step 4 / 5: every access is registered (UC19).

### D103 – C9 uses the entities of C1, C2, C3, C4, C5 and C7 directly in the analysis
- **Status:** Agreed for the rule (D-023, AN-C4 D34) · To confirm for the patches (D-036)
- **Decision:** The controls of C9 talk directly to `UserAccount` and `AuditLog` (C1), `Schedule` (C2), `Patient` (C3), `ClinicalOrder` and `SchedulingNeed` (C4), `Appointment` (C5), and `ProcedureExecution` and `DiagnosticReport` (C7). In design they become interfaces of each component, which are the read patches [#346](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/346) to [#351](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/351). UC21 only needs totals (`count…`, msgs 4–8), never personal data.
- **Rationale:** Each component owns its data (D-023); changes in finished components go in D-036 patches.

### D104 – New classes of the analysis model
- **Status:** To confirm (in this pull request)
- **Decision:** The analysis class diagram gets `IU_OwnMetrics` and `Control_OwnMetrics` (UC11), `IU_OperationalReports` and `Control_OperationalReports` (UC16), and `IU_GlobalStatistics` and `Control_GlobalStatistics` (UC21), with their associations to the entities of D103. No new entity (D96).
- **Rationale:** One boundary and one control per use case (AN-IT1 D07, D08).
