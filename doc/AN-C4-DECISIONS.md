# DECISIONS

Radiodiagnostics and Medical Imaging Management System (SESCAM)
Iteration 4 (Milestone 3) – Analysis discipline
- C4 Clinical orders ([#65](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/65)): UC06 ([#66](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/66)) and UC07 ([#69](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/69))

Iteration 9 (Milestone 6) – Analysis discipline
- C4 Clinical orders ([#65](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/65)): UC08 ([#72](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/72)), sections D and E (D81–D87)

Each entry records the context, the decision and the rationale. The numbering continues from [AN-C2-C3-DECISIONS.md](AN-C2-C3-DECISIONS.md); the rules of [AN-IT1-DECISIONS.md](AN-IT1-DECISIONS.md) and [AN-C2-C3-DECISIONS.md](AN-C2-C3-DECISIONS.md) still apply (BCE pattern D07, naming D08, `AuditLog` written by every use case D10, permission check shown explicitly D16, one communication diagram per use case for its client and server parts D22). The decisions of the team are written `D-0xx`; the decisions of the analysis, `Dxx`.
Status: **Agreed** = decided by the team · **To confirm** = proposed, pending team approval.

Artefacts of this iteration (PlantUML, the official version since D-046):
- [`analysis/UC06-order-procedure-sequence.puml`](analysis/UC06-order-procedure-sequence.puml)
- [`analysis/UC07-order-followup-sequence.puml`](analysis/UC07-order-followup-sequence.puml)
- [`analysis/UC08-track-orders-sequence.puml`](analysis/UC08-track-orders-sequence.puml) (Iteration 9)

From Iteration 9 on, the alternative scenarios are `alt`/`else` fragments, and their messages take the number of the step where they start plus a letter (as in AN-C6 and AN-C7).

---

## A. Scope of Iteration 4

### D27 – Iteration 4 covers UC06 and UC07, without UC08
- **Status:** Agreed ([Meeting 8](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-8))
- **Context:** C4 was moved from Milestone 2 to Milestone 3 in Meeting 6 (AN-C2-C3 D24), together with C5, due on 22/11/2026. C5 has its own document, [AN-C5-DECISIONS.md](AN-C5-DECISIONS.md).
- **Decision:** This document covers the analysis of UC06 and UC07. UC08 belongs to Iteration 9 (D-013) and is not analysed.
- **Rationale:** D-011: each iteration only models its own use cases.

---

## B. Use case flows

The messages of each communication diagram are traced to these steps (AN-IT1 D06).

### UC06 – Order a diagnostic procedure
**Main flow**
1. The physician selects a patient. → msgs 1–2
2. The system checks the permission of the physician (UC18) and that the patient is active (UC12). → msgs 3–4
3. The system shows the order form with the active test types, the configured priorities and the orders already placed for the patient. → msgs 5–8
4. The physician chooses the test type and the priority, and writes the clinical indication and the justification. → msgs 9–10
5. The system checks the permission again and validates the order. → msgs 11–12
6. The system creates the order and a pending scheduling need for C5. → msgs 13–14
7. The system registers the order in the audit log and shows a confirmation. → msgs 15–16

**Alternative flows**
- 2a / 5a. No permission: the attempt is registered in the audit log and access is denied.
- 2b. The patient is not active: the screen explains why and does not allow ordering.
- 3a. Deactivated test types are not offered (D-022).
- 5b. A mandatory field is missing, or the patient, test type or priority is not valid: the reasons are shown and the order is not created.

### UC07 – Order periodic follow-up procedures
**Main flow**
1. The physician selects a patient. → msgs 1–2
2. The system checks the permission of the physician (UC18) and that the patient is active (UC12). → msgs 3–4
3. The system shows the form with the test types eligible for follow-up and the follow-up orders of the patient. → msgs 5–7
4. The physician chooses the test type, writes the clinical indication and the justification, and defines the recurrence interval. → msgs 8–9
5. The system checks the permission again and validates the order. → msgs 10–11
6. The system creates the follow-up order and the scheduling needs of the next 12 months (D-040). → msgs 12–13
7. The system registers the order in the audit log and shows a confirmation. → msgs 14–15

**Alternative flows**
- 2a / 5a. No permission: the attempt is registered in the audit log and access is denied.
- 2b. The patient is not active: the screen explains why and does not allow ordering.
- 5b. The recurrence interval is missing or not positive, or the test type is not eligible for follow-up: the reasons are shown and the order is not created.

---

## C. Analysis model

### D28 – `TestType` and `Priority` become subclasses of `SystemParameter`
- **Status:** Agreed (extends AN-C2-C3 D14)
- **Context:** D14 kept `SystemParameter` without subclasses until a use case needed a specific group. UC06 and UC07 use two of them.
- **Decision:** `TestType` (modality, room, duration, preparation, follow-up eligibility, active) and `Priority` (level) become subclasses of `SystemParameter`. The other groups are not added, because no use case of C4 uses them.
- **Rationale:** The analysis model only shows the classes that a use case needs.

### D29 – Permission of C4
- **Status:** To confirm (patch of C1, D-036; owner of C1: Ignacio)
- **Context:** The permissions that exist are `CONFIGURE_SYSTEM`, `CONFIGURE_INTEGRATIONS` and `MANAGE_PATIENTS` (D-036). UC06 and UC07 need the permission of the physician role (#65).
- **Decision:** `ORDER_PROCEDURES`, given to the Physician, for UC06 and UC07.
- **Rationale:** One permission per kind of work, as in C2 and C3. Giving it is a patch of C1, asked in an issue and approved by its owner (D-036).

### D30 – Failed permission checks are registered
- **Status:** Agreed (#68, #71)
- **Decision:** In UC06 and UC07, when the permission check fails, the control registers the attempt in the audit log (`ACCESS_DENIED`) before denying access.
- **Rationale:** It is an alternative scenario of the server sub-issues of C4.

### D31 – `ClinicalOrder` is the abstract parent of the two kinds of order, and records who asked for it
- **Status:** Agreed ([Meeting 9](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-9), #178)
- **Decision:** `ClinicalOrder` (`orderId`, `indication`, `justification`, `creationDate`) is abstract, with `DiagnosticOrder` (associated with one `Priority`) and `FollowUpOrder` (`recurrenceInterval`). Every order is for one `Patient` and one `TestType`, generates one or more `SchedulingNeed`, and records the physician who asked for it (association `ClinicalOrder` `*` — `1` `UserAccount`), which UC06 (msg 13) and UC07 (msg 12) save when the order is created. Each use case keeps its own boundary and control, following D07.
- **Alternatives:** Two independent entities that repeat the common attributes; a single `Order` entity with an optional recurrence. For the physician: leaving it only in the audit log (UC19).
- **Rationale:** Both orders share most of their data and feed C5 in the same way. The physician who asked for the order is only known when it is created; UC08 (Iteration 9) shows each physician their **own** orders, and the worklists "per physician" of UC14 may need it (AN-C5 D44). It is not new functionality (D-039): it is the minimum data that FR08 needs, and the server already receives the `requester` of every operation (#138).

### D32 – Orders are not edited or cancelled
- **Status:** Agreed (D-039)
- **Decision:** UC06 and UC07 have no messages to edit or cancel an order.

### D33 – Scheduling needs
- **Status:** Agreed (D-040, contracts of #65)
- **Decision:** New entity `SchedulingNeed` (`needId`, `dueDate`, `status`: PENDING or BOOKED). A diagnostic order creates one; a follow-up order creates, when it is created and without a timer, the needs of the next 12 months (msg 13 of UC07). C5 (UC13) reads the pending ones (`getPendingSchedulingNeeds`) and marks them as booked (`markSchedulingNeedBooked`).
- **Rationale:** It is the link between the orders of C4 and the appointments of C5.

### D34 – C4 uses the entities of C2 and C3 directly in the analysis
- **Status:** Agreed (D-023, AN-C2-C3 D26)
- **Decision:** In the analysis, the controls of C4 talk directly to `Patient` (C3), `TestType` and `Priority` (C2). In design these accesses become the interfaces of each component (`getPatient`, `getTestType`). The access to patient data through `getPatient` is registered by C3 (D26), so it is not repeated in these diagrams.
- **Rationale:** The analysis model shows responsibilities, not modules.

---

## D. Iteration 9: scope and use case flow

### D81 – Iteration 9 covers UC08
- **Status:** Agreed ([#72](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/72), [#344](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/344))
- **Context:** D27 left UC08 out of Iteration 4 because it needs the appointments of C5 and the executions and reports of C7. Its requirements were agreed on 03/12/2026 in #72. UC02 (C8), of the same iteration, has its own document, [AN-C8-DECISIONS.md](analysis/AN-C8-DECISIONS.md).
- **Decision:** Sections D and E analyse UC08 (C4 1.2.0). The rules of sections A–C still apply (D29–D34 in particular).
- **Rationale:** D-011: each iteration only models its own use cases.

### UC08 – Track own orders and consult execution schedules
**Main flow (own orders)**
1. The physician opens their orders. → msgs 1–2
2. The system checks the permission (UC18). → msg 3
3. The system reads the orders that the physician asked for (D31), with the patient, the test type and the scheduling needs of each one, and for each booked need its appointment and, if it was executed, the execution and the state of its report (D83). → msgs 4–10
4. The system registers the access and shows the orders, the newest first, with patient, test type, status and date of the appointment (D84). → msgs 11–12

**Main flow (execution schedules)**
5. The physician selects an order. → msgs 13–14
6. The system checks the permission and that the order is the physician's own. → msgs 15–16
7. The system computes the free slots of the room of the test type in the next 30 days (D85), registers the access and shows them. → msgs 17–21

**Alternative flows**
- 3a / 15a. No permission: the attempt is registered in the audit log and access is denied (D30).
- 12a. The physician has no orders: the screen says so.
- 21a. No free slots for the test type in the next 30 days: the screen says so.
- 21b. The order does not exist or is not the physician's own: the reason is shown.
- A discharged patient: the needs of their orders are CANCELLED (AN-C2-C3 D79), so the order is listed as cancelled and stays readable (D-024). It is not a separate branch of the diagram.

---

## E. Analysis model of Iteration 9

### D82 – Permission and audit of UC08
- **Status:** Agreed for the permission (#72, #344 answer 1) · To confirm for the names of the events
- **Decision:** UC08 uses `ORDER_PROCEDURES` (D29), so C1 does not change. As in D30, a denied attempt is registered (`ACCESS_DENIED`), and so is every consultation: `OWN_ORDERS_ACCESSED` (msg 11) and `EXECUTION_SCHEDULES_ACCESSED` (msg 20).
- **Rationale:** #72 step 5: the access is registered in the audit log (UC19).

### D83 – The status of an order is derived, not stored
- **Status:** Agreed for the five statuses (#72 step 3) · To confirm for a procedure not performed (question in #72)
- **Decision:** `ClinicalOrder` gets no status attribute. The control derives it from data that already exists, from the last state reached:
  - *pending scheduling*: the need is PENDING (D33);
  - *booked*: the need is BOOKED and its appointment is BOOKED or RESCHEDULED (AN-C5 D40), with its date;
  - *executed*: the appointment is EXECUTED (AN-C7 D62) and its report is not VALIDATED (no report yet, or DRAFT);
  - *report validated*: the report of the execution is VALIDATED (AN-C7 D64);
  - *cancelled*: the need is CANCELLED (AN-C2-C3 D79).
  An appointment cancelled in UC13 gives its need back as PENDING (AN-C5 D41), so the order is shown as pending scheduling again. A procedure recorded with `performed` = false also leaves the appointment EXECUTED (AN-C7 D62); it is shown as *executed* until #72 says otherwise.
- **Alternatives:** A `status` attribute in `ClinicalOrder`, updated by C5 and C7 (every component would write in C4, against D-023).
- **Rationale:** #72 builds the list of statuses from existing data; the order itself never changes (D32, D-039).

### D84 – One row per scheduling need
- **Status:** To confirm (question in #72)
- **Context:** A diagnostic order has one scheduling need, but a follow-up order has the needs of the next 12 months (D33, D-040), each with its own state and appointment. A single status per order does not say which of them it refers to.
- **Decision:** The list shows one row per scheduling need, with its order: a diagnostic order is one row, and a follow-up order is one row per need, each with its due date and its own status (D83). The rows are sorted by the creation date of the order, the newest first, and the needs of the same order by due date.
- **Alternatives:** One row per order, with the status of its next open need (the first one that is not executed or cancelled).
- **Rationale:** It shows the physician the fulfilment of each procedure ordered (FR08) without choosing which need represents the order.

### D85 – Execution schedules: free slots of the next 30 days, computed
- **Status:** Agreed for the rule (#72 step 4 and answers 1–2) · To confirm for the reuse of UC13
- **Decision:** The execution schedules of an order are the free slots of the room of its test type (AN-C2-C3 D14) in the next 30 days, a fixed value. They are computed as in UC13 (AN-C5 D40, msgs 8–10): from the `Schedule` of the room, the duration of the `TestType` and the appointments already booked (msgs 17–19). Nothing is booked or stored. Only the physician's own order can be consulted (`isRequestedBy`, msg 16).
- **Rationale:** FR08 is read-only: booking belongs to the admissions staff (UC13). Computing the slots in the same way avoids two definitions of a free slot.

### D86 – UC08 uses the entities of C3, C5 and C7 directly in the analysis
- **Status:** Agreed for the rule (D-023, D34) · To confirm for the patches (D-036)
- **Decision:** As in D34, the control of UC08 talks directly to `Patient` (C3), `TestType` and `Schedule` (C2), `Appointment` (C5) and `ProcedureExecution` and `DiagnosticReport` (C7). In design they become interfaces of each component. The reads that do not exist yet for the physician are the patches [#350](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/350) (C5: free slots and the appointment of each order, without `MANAGE_APPOINTMENTS`) and [#351](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/351) (C7: execution and report state of each order). The orders and needs are C4's own data. The access to patient data through `getPatient` is registered by C3 (AN-C2-C3 D26).
- **Rationale:** Each component owns its data (D-023); changes in finished components go in D-036 patches.

### D87 – New classes of the analysis model
- **Status:** To confirm (in this pull request)
- **Decision:** The analysis class diagram gets `IU_TrackOrders` and `Control_TrackOrders`, with their associations to the entities of D86. No new entity or attribute is needed (D83).
- **Rationale:** One boundary and one control per use case (AN-IT1 D07, D08).
