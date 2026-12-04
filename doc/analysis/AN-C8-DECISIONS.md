# DECISIONS

Radiodiagnostics and Medical Imaging Management System (SESCAM)
Iteration 9 (Milestone 6) – Analysis discipline
- C8 Notifications: UC02 ([#284](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/284)), D88–D95

Each entry records the context, the decision and the rationale. The numbering continues from [AN-C4-DECISIONS.md](../AN-C4-DECISIONS.md) (UC08, D81–D87, of the same iteration); the rules of [AN-IT1-DECISIONS.md](../AN-IT1-DECISIONS.md), [AN-C2-C3-DECISIONS.md](../AN-C2-C3-DECISIONS.md), [AN-C4-DECISIONS.md](../AN-C4-DECISIONS.md), [AN-C5-DECISIONS.md](../AN-C5-DECISIONS.md), [AN-C6-DECISIONS.md](AN-C6-DECISIONS.md) and [AN-C7-DECISIONS.md](AN-C7-DECISIONS.md) still apply (BCE pattern D07, naming D08, `AuditLog` written by every use case D10, permission check shown explicitly D16). The decisions of the team are written `D-0xx`; the decisions of the analysis, `Dxx`.
Status: **Agreed** = decided by the team · **To confirm** = proposed, pending team approval.

Artefacts of this iteration (PlantUML, the official version since D-046):
- [`UC02-notifications-sequence.puml`](UC02-notifications-sequence.puml)

As in C6 and C7, the alternative scenarios are `alt`/`else` fragments, and their messages take the number of the step where they start plus a letter.

---

## A. Scope of Iteration 9

### D88 – Iteration 9 covers UC02 in the new component C8
- **Status:** Agreed ([#284](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/284), [#344](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/344))
- **Context:** The requirements of UC02 were agreed on 03/12/2026 in #284. UC08 (C4), of the same iteration, is analysed in sections D and E of [AN-C4-DECISIONS.md](../AN-C4-DECISIONS.md).
- **Decision:** This document analyses UC02 (C8 1.0.0). C8 is new, so all its classes are new.
- **Rationale:** D-011: each iteration only models its own use cases.

---

## B. Use case flow

### UC02 – Receive automatic notifications and reminders about appointments
**Main flow (reminders)**
1. The Timer starts the check of the notifications (D89). → msg 1
2. The system reads the appointments BOOKED or RESCHEDULED that start in the next 24 hours. → msg 2
3. For each one without a reminder yet (D91), the system reads the patient and the preparation instructions of the test type, sends the reminder through the messaging service (D92) and saves it as sent. → msgs 3–8
4. The system registers the notification in the audit log. → msg 9

**Main flow (report available)**
5. In the same check, the system reads the validated reports (D89). → msg 10
6. For each one without a notice yet (D91), the system reads the patient, sends the notice without the content of the report, saves it as sent and registers it. → msgs 11–16

**Main flow (read the notifications)**
7. The patient opens their notifications. → msgs 17–18
8. The system checks the permission and finds the linked patient (AN-C6 D48). → msgs 19–20
9. The system reads the notifications of the patient, registers the access and shows them, the newest first (D93). → msgs 21–23

**Alternative flows**
- 4 / 12. The patient is inactive (discharged): nothing is sent or saved (D-024); the `opt` fragments are not entered.
- 2. The appointment was cancelled or is EXECUTED: it is not read, so there is no reminder.
- 8a / 15a. The messaging service is not available: the notification is saved as FAILED, the failure is registered and it is tried again in the next check (D91).
- 6a / 13a. The patient has no phone and no e-mail: the notification is saved as NOT_DELIVERED and registered (D91).
- 19a. No permission: the attempt is registered in the audit log and access is denied (AN-C6 D47).
- 23a. The patient has no notifications: the screen says so.

---

## C. Analysis model

### D89 – One hourly check for the reminders and the report notices
- **Status:** Agreed for the interval and the period (#284 step 1, rules) · To confirm for the report notices in the same check
- **Context:** #284 says that the Timer starts the reminders and that a validated report starts the notice. The patch of C7 ([#351](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/351)) asks that C8 can **read** the reports that became VALIDATED.
- **Decision:** The Timer is the only trigger of C8: `checkNotifications` (msg 1) runs every hour and covers both the reminders (msgs 2–9) and the report notices (msgs 10–16). The interval (1 hour) and the period of the reminders (24 hours) are fixed values of C8, not parameters of C2. C7 does not call C8: a report validated in UC09 is notified in the next check, at most one hour later.
- **Alternatives:** UC09 notifies C8 when it validates a report (C7 would depend on C8, and the finished UC09 would change).
- **Rationale:** #351 is a read patch, so C8 asks C7 and not the other way round; one trigger keeps a single flow for the retries (D91).

### D90 – `Notification`
- **Status:** To confirm
- **Decision:** New entity `Notification` (`notificationId`, `type`: REMINDER or REPORT_AVAILABLE, `text`, `date`, `status`: SENT, FAILED or NOT_DELIVERED), `*` — `1` `Patient`, and `*` — `0..1` `Appointment` (a reminder) or `*` — `0..1` `DiagnosticReport` (a report notice). `save` (msgs 8, 15) creates it, or updates the one of the same appointment or report after a failed attempt (D91). The text is kept so that the patient can read it later in the list (msg 21) even if the appointment changes.
- **Alternatives:** Two entities, `Reminder` and `ReportNotice`; not storing the notifications and reading them from the audit log (but the audit log of UC19 is not for the patient).
- **Rationale:** #284 needs to know which appointments and reports were already notified (once each) and the patient reads a list of them (step 5).

### D91 – Once per appointment and per report; what is tried again
- **Status:** Agreed for "once" and for the retry of a failure (#284) · To confirm for NOT_DELIVERED (question in #284)
- **Decision:** Before sending, the control reads the notification of the appointment or report (`getReminder`, msg 3; `getReportNotice`, msg 11). It sends only if there is none, or if the last attempt was FAILED: a failure of the channel is tried again in the next check, and every failed attempt is registered (`NOTIFICATION_FAILED`). A notification SENT is never sent again. A notification NOT_DELIVERED (no phone and no e-mail) is not tried again, because nothing changes in the next check. A reminder stops being tried when the appointment leaves the 24-hour window (it is no longer read in msg 2).
- **Rationale:** #284: "a reminder is sent once per appointment and a report notice once per report"; "the failure is registered and the notification is tried again in the next check"; "no phone or e-mail: registered as not delivered".

### D92 – What is sent, and the simulated messaging service
- **Status:** Agreed for the content (#284 steps 2–3) and the simulation (D-016) · To confirm for the choice of e-mail or SMS (question in #284) and the name of the boundary (AN-C2-C3 D21)
- **Decision:**
  - The reminder carries the date, time and room of the appointment, the test type and its preparation instructions (`TestType`, AN-C2-C3 D14, msg 5). The report notice only says that a report is available; it never carries its content.
  - The messages go through a new boundary with an external system, `IU_MessagingSystem` (msgs 6, 13), to the actor *Messaging service*, which is simulated: no real message leaves the system (D-016). The name follows the other external boundaries (`IU_HospitalSystem`, AN-C2-C3 D21).
  - Proposal for the channel: e-mail if the patient has one, otherwise SMS.
- **Rationale:** #284 rules: the channel (e-mail or SMS) is simulated behind an interface.

### D93 – Permission, audit and the list of the patient
- **Status:** Agreed for the permission and the audit of the sending (#284 step 4, rules) · To confirm for `NOTIFICATIONS_ACCESSED` and for what the list shows (question in #284)
- **Decision:**
  - The Timer is internal and needs no permission; its records are written with the user `system`: `NOTIFICATION_SENT`, `NOTIFICATION_FAILED` and `NOTIFICATION_NOT_DELIVERED`, with the patient (AN-C2-C3 D25).
  - The patient reads with `USE_PATIENT_PORTAL` (AN-C6 D46) and only their own notifications, through their linked patient (AN-C6 D48, msg 20). The denied attempt is registered (`ACCESS_DENIED`) and, as every access of the portal (AN-C6 D47), so is the consultation (`NOTIFICATIONS_ACCESSED`, msg 22).
  - The list shows every notification of the patient, the newest first, with its status, also those FAILED or NOT_DELIVERED: the list in the client is where the patient can read them when the message did not arrive.
- **Rationale:** #284 step 5 and rules (#186 §9: a patient only sees their own notifications).

### D94 – C8 uses the entities of C2, C3, C5 and C7 directly in the analysis
- **Status:** Agreed for the rule (D-023, AN-C4 D34) · To confirm for the patches (D-036)
- **Decision:** The control of UC02 talks directly to `Appointment` (C5), `DiagnosticReport` (C7), `Patient` (C3) and `TestType` (C2). In design they become interfaces of each component, read by an internal caller (the Timer), which are the patches [#350](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/350) (C5: appointments in a time window), [#351](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/351) (C7: validated reports), [#348](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/348) (C3: contact data and active state) and [#347](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/347) (C2: preparation instructions). `Notification` is C8's own data.
- **Rationale:** Each component owns its data (D-023); changes in finished components go in D-036 patches.

### D95 – New classes of the analysis model
- **Status:** To confirm (in this pull request)
- **Decision:** The analysis class diagram gets `IU_Notifications`, `Control_Notifications`, the boundary `IU_MessagingSystem` and the entity `Notification` (D90), with its associations to `Patient`, `Appointment` and `DiagnosticReport`. The Timer is an actor, not a class.
- **Rationale:** One boundary and one control per use case (AN-IT1 D07, D08); one boundary per external system (AN-C2-C3 D21).
