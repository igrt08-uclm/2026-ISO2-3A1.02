# Plan – C3 Patients Design, Iteration 8: discharge of UC12 (#280)

> Plan for the Design discipline of the discharge of UC12 (C3 1.1.0), following [AGENTS.md](../../AGENTS.md)
> (D-025, D-046, D-047, D-048) and [doc/plans/TEMPLATE.md](TEMPLATE.md). It fixes the domain rules, contracts,
> screen flow and user-facing texts owned by Design (*Decision ownership*, `AGENTS.md`), and the operations of the
> patches of C4 (#301) and C5 (#302) that the discharge needs (D80).

| | |
|---|---|
| **Use case issue** | #280 *UC12 – Manage patient demographic data (discharge)* (`Refs #280`) · sub-issues #281 (client), #282 (server) · branch `feature/c3-design-it8` |
| **Versions** | C3 `1.1.0` (server and client of `c3-patients`) · patches C4 `1.1.2` (#301), C5 `1.2.2` (#302) · Product `v0.8.0` · Milestone 5 (06/12/2026) |
| **Specification & analysis** | #280 (agreed requirements, 30/11/2026), #47 §6, [AN-C2-C3-DECISIONS.md](../AN-C2-C3-DECISIONS.md) D76–D80, [UC12-manage-patients-sequence.puml](../analysis/UC12-manage-patients-sequence.puml) msgs 15–30 |
| **Design sources** | `doc/design/common/{C3,C4,C5}-common.puml`, [C7-design.md](C7-design.md) (format), `DECISIONS.md` (D-011, D-022, D-023, D-024, D-030, D-036) |
| **Plan approved by** | Denis Ionescu (owner of C3), 30/11/2026 |

---

## Questions and answers (Step 2)

Pending points of the analysis, answered by Denis (Design of C3) on 30/11/2026:

- **Q1 – C3 contract?**
  **A:** `IPatientService.dischargePatient(requester : String, patientId : String) : DischargeResult`. `DischargeResult`
  (C3 `common`) holds the discharged `Patient` and the ids of the cancelled appointments, removed waitlist entries
  and cancelled scheduling needs, so the screen can show what was cancelled (msg 30).
- **Q2 – Operations of the patches (D80)?**
  **A:**
  - **C5 (#302)**, on `IAppointmentService`:
    `cancelAppointmentsOfPatient(requester, patientId) : PatientCancellation` and
    `restorePatientCancellation(requester, cancellation) : void`. `PatientCancellation` (C5 `common`) holds the
    `patientId`, the appointments as they were **before** being cancelled and the waitlist entries as they were
    before being removed.
  - **C4 (#301)**: status `CANCELLED` in `SchedulingNeedStatus`, and
    `IClinicalOrderService.cancelPendingNeedsOfPatient(requester, patientId) : List<SchedulingNeed>`.
- **Q3 – How is a half-done discharge undone (D78)?**
  **A:** Each patch operation is all or nothing inside its own component: it checks every record first and only then
  changes them (in-memory data, D-030). The discharge calls them in this order:
  1. C5 `cancelAppointmentsOfPatient`. If it fails, nothing has changed anywhere.
  2. C4 `cancelPendingNeedsOfPatient` (last, so the needs that step 1 sent back to `PENDING` are cancelled too, D78).
     If it fails, C3 calls C5 `restorePatientCancellation` with the result of step 1, which puts every appointment
     back in its previous status, its need back to `BOOKED`, and every entry back to `WAITING`.
  3. The patient is saved with `active = false`. This in-memory save is the last step and does not fail.

  The audit records are written only after step 3 (D77), so an undone discharge leaves no record of cancellations.
- **Q4 – Audit events (D77, also asked for D69)?**
  **A:** Confirmed, written by C3 after every change: `APPOINTMENT_CANCELLED` (`"APPOINTMENTS:" + ids`),
  `WAITLIST_REMOVED` (`"WAITLIST:" + ids`), `SCHEDULING_NEED_CANCELLED` (`"NEEDS:" + ids`), each only if its list is
  not empty, and always `PATIENT_DISCHARGED` (`"PATIENT:" + patientId`); ids joined by `,`. The patch operations of
  C4 and C5 register nothing themselves, to avoid two records of one change (#301 and #302 ask that the cancellations
  are registered: C3 does it). A denied attempt registers `ACCESS_DENIED` (`"MANAGE_PATIENTS"`).
- **Q5 – Permissions?**
  **A:** `MANAGE_PATIENTS` for `dischargePatient` (D77, no C1 patch). The patch operations of C4 and C5 accept
  `MANAGE_PATIENTS` (the requester is the admissions staff member who discharges, #302).
- **Q6 – Reschedule request of a cancelled appointment (D79)?**
  **A:** Not changed by the discharge in Iteration 8: the request stays as it is and the portal shows the appointment
  as cancelled. This remains an **open question for Requirements** (D79); if Requirements decides otherwise, it is a
  patch of C6.
- **Q7 – Screen?**
  **A:** A *Discharge* button in the existing `IU_ManagePatients` (new `onDischarge(patientId)`), with the
  confirmation of the review checklist (U).

---

## Required D-036 patches (code PRs outside this PR)

| Component | Owner | Patch | Diagram change in this PR |
|---|---|---|---|
| **C4** (#301) | C4 owner | `CANCELLED` in `SchedulingNeedStatus`; `cancelPendingNeedsOfPatient`; `CANCELLED` needs are never returned by `getPendingSchedulingNeeds` and are rejected by `markSchedulingNeedBooked` / `markSchedulingNeedPending` (`"The scheduling need " + needId + " is cancelled"`). | `C4-common.puml`, `C4-server-design.puml` |
| **C5** (#302) | C5 owner | `cancelAppointmentsOfPatient`, `restorePatientCancellation`, `PatientCancellation`. | `C5-common.puml`, `C5-server-design.puml` |

---

## Files

| File | Action |
|---|---|
| `doc/plans/C3-design.md` | create (this plan) |
| `doc/plans/C3-context.md` | create (D-047) |
| `doc/design/common/C3-common.puml` | `dischargePatient`, `DischargeResult` |
| `doc/design/C3-server-design.puml`, `C3-client-design.puml` | discharge operation, dependencies on C4/C5, notes |
| `doc/design/common/C4-common.puml`, `C4-server-design.puml` | patch #301 |
| `doc/design/common/C5-common.puml`, `C5-server-design.puml` | patch #302 |
| `doc/design/C3-*.png`, `C4-*.png`, `C5-*.png` | re-rendered with `plantuml -tpng` (D-046) |

*(Rule 23 / D-048: `AGENTS.md`, `DECISIONS.md`, `agents/*.md` and `.github/` are not modified.)*

---

## Target design specification

### Packages & Maven modules (D-032)
- `common`: `es.uclm.esi.iso2.common.patients.{domain,contracts}` (C3), plus the patch types in `common.orders` (C4) and `common.appointments` (C5)
- `server/c3-patients`: `es.uclm.esi.iso2.server.patients.{service,persistence}`
- `client/c3-patients`: `es.uclm.esi.iso2.client.patients.presentation`

### 1. Domain

| Class | Component | Attributes | Notes |
|---|---|---|---|
| `DischargeResult` «entity» | C3 `common` | `-patient : Patient`, `-cancelledAppointmentIds : List<String>`, `-removedWaitlistEntryIds : List<String>`, `-cancelledNeedIds : List<String>` | Result of a discharge, not persisted; lists may be empty. |
| `PatientCancellation` «entity» | C5 `common` (#302) | `-patientId : String`, `-cancelledAppointments : List<Appointment>`, `-removedEntries : List<WaitlistEntry>` | The appointments and entries **as they were before** the change, so they can be restored (Q3). |
| `SchedulingNeedStatus` «enumeration» | C4 `common` (#301) | `PENDING`, `BOOKED`, **`CANCELLED`** | New value (D79). |

Existing types used: `Patient` (`active` becomes `false`), `Appointment`, `AppointmentStatus`, `WaitlistEntry`, `WaitlistStatus` (C5), `SchedulingNeed` (C4).

### 2. Contracts
- **`IPatientService` (C3 1.1.0):** `+dischargePatient(requester : String, patientId : String) : DischargeResult throws AccessDeniedException, ValidationException`
- **`IAppointmentService` (C5 patch #302):**
  - `+cancelAppointmentsOfPatient(requester : String, patientId : String) : PatientCancellation throws AccessDeniedException, ValidationException`
  - `+restorePatientCancellation(requester : String, cancellation : PatientCancellation) : void throws AccessDeniedException, ValidationException`
- **`IClinicalOrderService` (C4 patch #301):** `+cancelPendingNeedsOfPatient(requester : String, patientId : String) : List<SchedulingNeed> throws AccessDeniedException, ValidationException`

### 3. Server
- `PatientService` «control» gets `dischargePatient` and now also uses `IAppointmentService` and `IClinicalOrderService` (injected like its other dependencies; wired in `Main`).
- `AppointmentService` (C5) and `ClinicalOrderService` (C4) implement the patch operations; no new repository.

### 4. Presentation
- `IU_ManagePatients` «boundary» gets `+onDischarge(patientId : String) : void`; the rest of the screen does not change.

---

## Domain rules, validations, audit & user-facing texts (Design-owned)

### `PatientService.dischargePatient` (C3 1.1.0)
1. **Permission:** `MANAGE_PATIENTS`; on failure `register(requester, "ACCESS_DENIED", "MANAGE_PATIENTS")` and `AccessDeniedException` (msgs 17a–17b).
2. **Checks** (each stops with that single error, msg 18):
   - blank `patientId` → `"The patient is required"`
   - not found → `"There is no patient with the id " + patientId` (18b)
   - `active == false` → `"The patient " + patientId + " is already discharged"` (18a)
3. **Cancellations** in the order of Q3. If step 1 or 2 fails, the `ValidationException` or `AccessDeniedException`
   of C5/C4 is caught and one `ValidationException` is thrown:
   `"The patient " + patientId + " could not be discharged because their appointments could not be cancelled: " + reason`
   (msg 25a); nothing has changed.
4. **Deactivation:** the patient is saved with `active = false`; the rest of the data and the `UserAccount` linked to
   the patient do not change (D79, the history stays readable in the portal).
5. **Audit** as Q4, then return `DischargeResult`.

### `AppointmentService` (C5 patch #302)
- `cancelAppointmentsOfPatient`: blank id → `"The patient is required"`. Takes the appointments of the patient in
  `BOOKED` or `RESCHEDULED` (`EXECUTED` and `CANCELLED` do not change, D78) and the waitlist entries in `WAITING`.
  Each appointment becomes `CANCELLED`, frees its slot and sends its need back to `PENDING` through
  `markSchedulingNeedPending`, as `cancelAppointment` does (UC13, AN-C5 D41); each entry becomes `REMOVED`.
  A patient with nothing to cancel returns an empty `PatientCancellation`.
- `restorePatientCancellation`: puts each appointment back in its previous status and slot, marks its need `BOOKED`
  through `markSchedulingNeedBooked`, and each entry back to `WAITING`. It is only called by the discharge.

### `ClinicalOrderService` (C4 patch #301)
- `cancelPendingNeedsOfPatient`: blank id → `"The patient is required"`. Every need of the patient in `PENDING`
  becomes `CANCELLED` (D78, D79); `BOOKED` needs are not touched (their appointments were already cancelled by C5,
  so they are `PENDING` at this point). Returns the cancelled needs (empty list if none). Orders do not change (D-039).

### `IU_ManagePatients` (C3 client 1.1.0)

| Element | Exact text / behaviour |
|---|---|
| Button | `Discharge`, enabled only when one **active** patient is selected (inactive patients are shown as inactive and cannot be discharged again) |
| Confirmation | `"Discharge patient " + fullName + " (" + patientId + ")? Their scheduled appointments, waitlist entries and pending scheduling needs will be cancelled. This cannot be undone."` — declined: nothing is sent (msg 15b) |
| Success | `"Patient " + patientId + " discharged. Cancelled appointments: " + ids + "."`, or `"Patient " + patientId + " discharged. They had no scheduled appointments."`; the list is searched again with the same filters |
| Errors | The server texts above (`⚠` + errors joined with `"; "`, as in C7) |
| Access denied | Existing message of the screen; inputs disabled, `Back` enabled |

---

## Design diagrams (discharge of UC12)

Rendered previews of the `.puml` files (D-046); the `.puml` files are the source of truth.

### `C3-server-design`
Source: [`C3-server-design.puml`](../design/C3-server-design.puml) · shared types: [`common/C3-common.puml`](../design/common/C3-common.puml)

![C3 server design](../design/C3-server-design.png)

### `C3-client-design`
Source: [`C3-client-design.puml`](../design/C3-client-design.puml)

![C3 client design](../design/C3-client-design.png)

---

## Steps
- [ ] 1. This plan, `C3-context.md`, the C3 diagrams and the C4/C5 patch contracts, with the PNGs re-rendered.
- [ ] 2. Review of PR (`Refs #280`), approved by another member (D-001); C4/C5 owners confirm their contracts (D-036).

## Verification
- [ ] Every message of UC12 msgs 15–30 and alternative 15b, 17a, 18a, 18b, 25a maps to an operation, rule or text.
- [ ] All `!includesub` references resolve; the C3, C4 and C5 diagrams render.
- [ ] No shared process files changed (rule 23, D-048).

## Status
- **In progress:** Step 1
- **Next step:** review by Denis, then pull request
- **Open questions:** D79 (reschedule request of a cancelled appointment) for Requirements
- **Last update:** 30/11/2026, Denis Ionescu
