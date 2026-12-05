# DECISIONS

Radiodiagnostics and Medical Imaging Management System (SESCAM)
Iteration 6 (Milestone 4) – Analysis discipline
- C6 Patient portal ([#186](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/186)): UC01 ([#187](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/187)) and UC04 ([#190](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/190))

Iteration 8 (Milestone 5) – Analysis discipline
- C6 Patient portal ([#186](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/186)): UC03 ([#274](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/274)) and UC05 ([#277](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/277)), sections D and E (D68–D75)

Each entry records the context, the decision and the rationale. The numbering continues from [AN-C5-DECISIONS.md](../AN-C5-DECISIONS.md); the rules of [AN-IT1-DECISIONS.md](../AN-IT1-DECISIONS.md), [AN-C2-C3-DECISIONS.md](../AN-C2-C3-DECISIONS.md), [AN-C4-DECISIONS.md](../AN-C4-DECISIONS.md) and [AN-C5-DECISIONS.md](../AN-C5-DECISIONS.md) still apply (BCE pattern D07, naming D08, `AuditLog` written by every use case D10, permission check shown explicitly D16). The decisions of the team are written `D-0xx`; the decisions of the analysis, `Dxx`.
Status: **Agreed** = decided by the team · **To confirm** = proposed, pending team approval.

Artefacts of this iteration (PlantUML, the official version since D-046):
- [`UC01-patient-appointments-sequence.puml`](UC01-patient-appointments-sequence.puml)
- [`UC04-patient-feedback-sequence.puml`](UC04-patient-feedback-sequence.puml)
- [`UC03-procedure-history-sequence.puml`](UC03-procedure-history-sequence.puml) (Iteration 8)
- [`UC05-follow-up-guidelines-sequence.puml`](UC05-follow-up-guidelines-sequence.puml) (Iteration 8)

The alternative scenarios are drawn in the diagrams as `alt`/`else` fragments. The messages of the main flow keep consecutive numbers; the messages of an alternative scenario take the number of the step where it starts plus a letter (`3a`, `3b`…).

---

## A. Scope of Iteration 6

### D45 – Iteration 6 covers UC01 and UC04
- **Status:** Agreed ([#186](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/186), [Meeting 9](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-9))
- **Context:** C6 is done in Milestone 4 together with C7 ([AN-C7-DECISIONS.md](AN-C7-DECISIONS.md)), due on 29/11/2026. UC03 and UC05 are deferred to Iteration 8 (#186).
- **Decision:** This document covers the analysis of UC01 and UC04. The interfaces declared for UC03 and UC05 (`getCompletedProcedureHistory`, `getClinicalGuidelines`) are not analysed.
- **Rationale:** D-011: each iteration only models its own use cases.

---

## B. Use case flows

The messages of each sequence diagram are traced to these steps (AN-IT1 D06).

### UC01 – View and manage own scheduled appointments
**Main flow (view)**
1. The patient opens their appointments. → msgs 1–2
2. The system checks the permission (UC18) and finds the patient linked to the user account (D48). → msgs 3–4
3. The system reads the upcoming appointments of the patient, with the test type of each one, registers the access and shows them (D50). → msgs 5–8

**Main flow (confirm)**
4. The patient confirms an appointment. → msgs 9–10
5. The system checks the permission and that the appointment is the patient's own, upcoming and not cancelled, records the confirmation (D51), registers it and shows a confirmation. → msgs 11–16

**Main flow (request reschedule)**
6. The patient asks to reschedule an appointment, with their preferred dates and a reason. → msgs 17–18
7. The system checks the permission, the appointment and the mandatory fields, stores the request for the admissions staff (D52), registers it and shows a confirmation. The appointment is not moved. → msgs 19–25

**Main flow (cancel)**
8. The patient cancels an appointment and confirms it. → msgs 26–29
9. The system checks the permission and the appointment, cancels it as UC13 does (D53), registers it and shows a confirmation. → msgs 30–36

**Alternative flows**
- 3a / 11a / 19a / 30a. No permission: the attempt is registered in the audit log and access is denied (D47).
- 8a. The patient has no upcoming appointments: the screen says so.
- 16a / 25a / 36a. The appointment does not exist, is not the patient's own, is past or is cancelled: the reason is shown and nothing changes.
- 25b. A mandatory field of the reschedule request is missing: the error is shown and nothing is sent.
- 28a. The patient does not confirm the cancellation: nothing is sent and nothing changes.

### UC04 – Submit incident reports and satisfaction surveys
**Main flow (choose an appointment)**
1. The patient opens the feedback screen. → msgs 1–2
2. The system checks the permission, finds the linked patient, reads all their appointments, registers the access and shows them. → msgs 3–7

**Main flow (incident report)**
3. The patient chooses one of their appointments, past or upcoming, and describes the incident. → msgs 8–9
4. The system checks the permission, that the appointment is the patient's own and the mandatory fields, stores the report (D54), registers it and shows a confirmation. → msgs 10–16

**Main flow (satisfaction survey)**
5. The patient chooses one of their past appointments, rates the care received and may add comments. → msgs 17–18
6. The system checks the permission, that the appointment is the patient's own, that it is past and has no survey yet (D55) and the mandatory fields, stores the survey, registers it and shows a confirmation. → msgs 19–27

**Alternative flows**
- 3a / 10a / 19a. No permission: the attempt is registered in the audit log and access is denied (D47).
- 16a / 27a. The appointment does not exist or is not the patient's own: the reason is shown and nothing is stored.
- 27b. The appointment is not past yet or already has a survey: the reason is shown.
- 16b / 27c. A mandatory field is missing: the error is shown and nothing is stored.

---

## C. Analysis model

### D46 – Permission of C6
- **Status:** To confirm (patch of C1, D-036; owner of C1: Ignacio)
- **Context:** #186 says that every operation of C6 requires a user with the Patient role (UC18), and that a new permission is a patch of C1.
- **Decision:** `USE_PATIENT_PORTAL`, given to the Patient, for UC01 and UC04.
- **Rationale:** One permission per kind of work, as in C2–C5 (AN-C4 D29, AN-C5 D37).

### D47 – Failed permission checks and every access are registered
- **Status:** Agreed (#186 §7, #189, #192)
- **Decision:** When the permission check fails, the control registers the attempt (`ACCESS_DENIED`) before denying access. Every access of the patient to their appointments is registered too (`APPOINTMENTS_ACCESSED`, msg 7 of UC01 and msg 6 of UC04), as well as every action (confirm, reschedule request, cancel, incident report, survey).
- **Rationale:** #186 says that every patient access and action emits an audit event (UC19); the failed checks are an alternative scenario of every server sub-issue of C6.

### D48 – The user account knows its patient
- **Status:** To confirm (affects C1 and C3: requirements and patches, D-036)
- **Context:** #189 says that the server returns the appointments of the **authenticated** patient (UC22), and #186 §9 that a patient only acts on their own records. Today nothing links a `UserAccount` (C1) with a `Patient` (C3), so the system cannot know which patient is logged in.
- **Decision:** New association `UserAccount` `0..1` — `0..1` `Patient`. The control finds the patient of the user with `getLinkedPatient(user)` (msgs 4, 12, 20, 31 of UC01; 4, 11, 20 of UC04), and every check of an appointment uses that patient, never a `patientId` sent by the client.
- **Alternatives:** The client sends the `patientId` (it could act on another patient's data); matching by e-mail or identifier (not reliable).
- **Rationale:** It is the minimum data needed for "a patient can only see and act on their own appointments" (#189). Who creates the link (C1 when the account is created, or C3 when the patient is registered) is a question for Requirements.

### D49 – C6 uses the entities of C2 and C5 directly in the analysis
- **Status:** Agreed (D-023, AN-C5 D39)
- **Decision:** In the analysis, the controls of C6 talk directly to `Appointment` and `SchedulingNeed` (C5, C4) and `TestType` (C2). In design these accesses become interfaces of each component. Confirming and cancelling change an `Appointment`, which belongs to C5: the operations that C6 needs from C5 (`getAppointmentsByPatient`, `confirmAppointment`, `cancelAppointment`) are a patch of C5 (D-036).
- **Rationale:** The analysis model shows responsibilities, not modules; each component owns its data (D-023).

### D50 – What the patient sees in UC01
- **Status:** To confirm (open question of #186 §10)
- **Decision:** UC01 shows only the **upcoming** appointments of the patient that are not cancelled (BOOKED or RESCHEDULED), with date, time, room, test type and its preparation (from `TestType`, AN-C2-C3 D14), and whether the patient has already confirmed it. Past and cancelled appointments are not shown in UC01; UC04 shows all of them (msg 5), and the history of completed procedures is UC03 (Iteration 8).
- **Rationale:** Only upcoming appointments can be confirmed, rescheduled or cancelled (#188), so the list only shows what the patient can act on.

### D51 – Confirming an appointment is an attribute, not a status
- **Status:** To confirm (open question of #186 §10)
- **Decision:** `Appointment` gets the attribute `confirmedByPatient` (boolean, false when it is booked). Confirming sets it to true (msg 14) and does not change the status. Confirm, request reschedule and cancel are allowed only for upcoming appointments in status BOOKED or RESCHEDULED (`isManageable`, msgs 13, 21, 32).
- **Alternatives:** A new status CONFIRMED.
- **Rationale:** A new status would change the diagrams and the rules of C5 (UC13, UC14, UC15 read the BOOKED appointments). Whether a rescheduled appointment keeps the confirmation is left to the team; it is proposed that UC13 sets it back to false.

### D52 – `RescheduleRequest`, and how UC13 sees it
- **Status:** To confirm (open question of #186 §10; the gap in UC13 is a patch of C5, D-036)
- **Context:** #186 §9 says that C6 stores the reschedule requests and offers them through its interface, that showing them in UC13 is a patch of C5, and that until then they are simulated (D-023).
- **Decision:** New entity `RescheduleRequest` (`requestId`, `date`, `preferredDates`, `reason`, `status`: PENDING or HANDLED), linked to the `Appointment` it is about (`RescheduleRequest` `*` — `1` `Appointment`). It is created PENDING (msg 23) and the appointment is not moved. UC13 (C5) has no message yet to read the pending requests or to mark them HANDLED when it rebooks: this is a point for the team.
- **Alternatives:** An attribute of `Appointment` (only one request, and the reason and dates would be lost).
- **Rationale:** The request has its own data and its own status, and it is handled later by another actor.

### D53 – Cancelling from the portal is the same as in UC13
- **Status:** To confirm (depends on AN-C5 D41)
- **Decision:** The patient's cancellation does the same as UC13 (msgs 31–32 of UC13): status CANCELLED and the slot is freed (msg 33); the appointment is not deleted (D-022). The scheduling need goes back to PENDING (msg 34) only if AN-C5 D41 is approved; otherwise msg 34 is removed.
- **Rationale:** The same rule in both places, whoever cancels.

### D54 – `IncidentReport` and `SatisfactionSurvey`
- **Status:** To confirm (open question of #186 §10)
- **Decision:** Two separate entities, without a common parent:
  - `IncidentReport` (`reportId`, `date`, `description`), `*` — `1` `Appointment` and `*` — `1` `Patient`.
  - `SatisfactionSurvey` (`surveyId`, `date`, `ratings`, `comments` optional), `0..1` — `1` `Appointment` and `*` — `1` `Patient`.
  The scale of `ratings` (proposal: one score from 1 to 5 for each aspect of the care) and the aspects that are rated are a question for Requirements.
- **Alternatives:** An abstract `PatientFeedback` with two subclasses; one entity with a type.
- **Rationale:** They only share the patient, the appointment and the date, and they follow different rules (D55). The analysis model only shows what a use case uses. The link to the patient is kept because #192 asks to link them "to the patient who sends them" and C9 will count them per patient.

### D55 – Rules of the incident reports and the surveys
- **Status:** Agreed for the first two points (#186 §9, #191, #192) · To confirm for the third
- **Decision:**
  - An incident report can be sent for any appointment of the patient, past, upcoming or cancelled (msg 12 only checks that it is the patient's own).
  - A survey is only for a **past** appointment, one per appointment (msgs 22–23). "Past" means that its date and time are before now, not that it was executed, so that C6 does not depend on C7 (#186 §9).
  - Reports and surveys are not changed or deleted once sent: UC04 has no messages for that.
- **Rationale:** #186 §9 says that no use case of this version manages them; they are counted later in C9.

---

## D. Iteration 8: scope and use case flows

### D68 – Iteration 8 covers UC03 and UC05
- **Status:** Agreed ([#186](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/186), [#274](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/274), [#277](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/277))
- **Context:** D45 deferred UC03 and UC05 to Iteration 8 (Milestone 5, due on 06/12/2026). Their requirements were agreed on 30/11/2026 in #274 and #277.
- **Decision:** Sections D and E analyse UC03 and UC05. The rules of sections A–C still apply (D46–D49 in particular). UC03 needs C7 (UC09, UC10) and UC05 needs C4 (UC07) and C2 (UC17), as `agents/components.md` says.
- **Rationale:** D-011: each iteration only models its own use cases.

### UC03 – Consult the history of own completed diagnostic procedures
**Main flow (history)**
1. The patient opens their history of procedures. → msgs 1–2
2. The system checks the permission and finds the linked patient (D48). → msgs 3–4
3. The system reads the performed executions of the patient, with the date, test type and physician of each one, and which of them have a validated report (D71), registers the access and shows them, the newest first. → msgs 5–10

**Main flow (open a procedure)**
4. The patient selects a procedure. → msgs 11–12
5. The system checks the permission, that the procedure is the patient's own and was performed, reads its validated report, registers the access, reads the addenda and the images of the study (D72) and shows them. → msgs 13–21

**Alternative flows**
- 3a / 13a. No permission: the attempt is registered in the audit log and access is denied (D47).
- 10a. The patient has no completed procedures: the screen says so.
- 21a. RIS/PACS is not available: the report and its addenda are shown without images, with a message.
- 21b. The procedure has no validated report yet: the screen says that the report is not available yet.
- 21c. The procedure does not exist, is not the patient's own or was not performed: the reason is shown.

### UC05 – Consult clinical guidelines and scheduling information for follow-ups
**Main flow (follow-ups)**
1. The patient opens their follow-ups. → msgs 1–2
2. The system checks the permission and finds the linked patient (D48). → msgs 3–4
3. The system reads the follow-up orders of the patient (UC07), their upcoming and overdue pending scheduling needs and the test type of each order (D73), registers the access and shows them. → msgs 5–9

**Main flow (clinical guidelines)**
4. The patient selects the test type of a follow-up. → msgs 10–11
5. The system checks the permission, reads the clinical guidelines of the test type (D74), registers the access and shows them. → msgs 12–15

**Alternative flows**
- 3a / 12a. No permission: the attempt is registered in the audit log and access is denied (D47).
- 9a. The patient has no follow-ups: the screen says so.
- 15a. The test type has no guidelines: the screen says that there are none.
- 15b. The test type does not exist: the reason is shown.

---

## E. Analysis model of Iteration 8

### D69 – Permission and audit of UC03 and UC05
- **Status:** Agreed for the rule (#274 step 4, #277 answer 3) · To confirm for the names (as D46)
- **Decision:** UC03 and UC05 use the same permission as UC01 and UC04, `USE_PATIENT_PORTAL` (D46), so the patch of C1 does not grow. As in D47, the denied attempts are registered (`ACCESS_DENIED`) and so is every consultation: `PROCEDURE_HISTORY_ACCESSED` (UC03 msg 9), `PROCEDURE_ACCESSED` (UC03 msg 17, also when the report is not available yet), `FOLLOW_UPS_ACCESSED` (UC05 msg 8) and `GUIDELINES_ACCESSED` (UC05 msg 14).
- **Rationale:** #186 says that every operation of C6 needs the Patient role and that every access of the portal is audited (UC19).

### D70 – C6 uses the entities of C2, C4 and C7 directly in the analysis
- **Status:** Agreed for the rule (D-023, D49) · To confirm for the patches (D-036)
- **Decision:** As in D49, the controls of UC03 and UC05 talk directly to `ProcedureExecution`, `DiagnosticReport` and `Addendum` (C7), `FollowUpOrder` and `SchedulingNeed` (C4), `Appointment` (C5) and `TestType` (C2). In design they become interfaces of each component. The operations that C6 needs and those components do not offer yet are patches: C7 (the performed executions of a patient and their validated reports and addenda), C4 (the follow-ups of a patient and their needs) and C2 (the guidelines, #300).
- **Rationale:** Each component owns its data (D-023); changes in finished components go in D-036 patches.

### D71 – What UC03 lists
- **Status:** Agreed (#274: requirements and answers 1–2; the physician and the "completed" rule confirmed by the team on 30/11/2026)
- **Decision:** A completed procedure is a `ProcedureExecution` of the patient with `performed` = true (AN-C7 D62): a procedure that was not done is not in the history. Each one is listed with its date (`ProcedureExecution.date`), its test type (through its `Appointment`, msgs 6–7), the physician who recorded the execution (AN-C7 D61) and whether its report is available, the newest first. Only **VALIDATED** reports count as available (`getValidatedReports`, msg 8); a DRAFT is never shown to the patient.
- **Alternatives:** The physician shown is the author of the report (AN-C7 D64) instead of the one who did the procedure.
- **Rationale:** #274 asks for date, test type, physician and report state, and only validated reports for the patient.

### D72 – Report, addenda and images in UC03
- **Status:** Agreed (#274; the images without a report confirmed by the team on 30/11/2026)
- **Decision:** When the patient opens one of their procedures (`belongsTo`, msg 15), the system reads its validated report (msg 16) with its addenda (AN-C7 D66, msg 18) and the images of its study through `IU_HospitalSystem` (`getStudy`, msgs 19–20), as UC09 does (AN-C7 D67). If RIS/PACS is not available, the report is shown without images (21a). If there is no validated report yet, nothing else is read: the images are not shown either (21b).
- **Alternatives:** Show the images even without a validated report.
- **Rationale:** #274 shows "its report and its images" together; images without the radiologist's report could be misread by the patient.

### D73 – What UC05 lists
- **Status:** Agreed (#277 step 2; the needs listed confirmed by the team on 30/11/2026)
- **Decision:** The follow-ups are the `FollowUpOrder`s of the patient (UC07 msg 6, `getFollowUpByPatient`), with their test type and recurrence interval. For each order, the system shows its scheduling needs with a due date from today on and the overdue ones that are still PENDING (`getOpenNeeds`, msg 6), and whether each one is already booked: a need BOOKED has an appointment, a PENDING one does not (AN-C4 D33). The appointment itself is consulted in UC01.
- **Alternatives:** Also read the `Appointment` of each booked need to show its exact date (one more dependency on C5).
- **Rationale:** #277 asks for "the date or interval foreseen and whether an appointment is already booked"; the need already has the due date and the booked state.

### D74 – Clinical guidelines of a test type
- **Status:** Agreed (#277 answers 1–2, #300) · To confirm for the storage and the access rule
- **Decision:** `TestType` gets its own attribute `clinicalGuidelines` (text, optional), separate from the preparation instructions (AN-C2-C3 D14). The administrator writes it with the examination catalogue of UC17; the diagram of UC17 does not change, because it already saves any field of an entry (`saveEntry`, msgs 7–10). UC05 reads it with `getClinicalGuidelines(testTypeId)` (msg 13, the operation of #186 §6). The guidelines are general information, not data of the patient, so the control does not check that the test type belongs to a follow-up of the patient; it does not need the linked patient either.
- **Alternatives:** A separate entity `ClinicalGuideline` (`*` — `1` `TestType`), only needed if a test type has several guidelines or versions.
- **Rationale:** #277 answer 2 leaves the storage to Analysis and Design; one text per test type is the smallest model that meets it.

### D75 – New classes of the analysis model
- **Status:** To confirm (in this pull request)
- **Decision:** The analysis class diagram gets `IU_PatientProcedureHistory` and `Control_PatientProcedureHistory` (UC03), and `IU_PatientFollowUps` and `Control_PatientFollowUps` (UC05), with their associations to the entities of D70. No new entity is needed: `clinicalGuidelines` is an attribute (D74).
- **Rationale:** One boundary and one control per use case (AN-IT1 D07, D08).
