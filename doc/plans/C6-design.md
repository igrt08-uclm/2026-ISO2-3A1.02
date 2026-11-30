# Plan – C6 Patient portal Design (#186)

> Plan for the Design discipline of Component C6 (*Patient portal*: UC01 and UC04), following
> [AGENTS.md](../../AGENTS.md) (D-025, D-046, D-047, D-048) and [doc/plans/TEMPLATE.md](TEMPLATE.md).
> Covers every domain rule, validation, limit, contract, DTO, screen flow, and user-facing text owned by Design
> (*Decision ownership*, `AGENTS.md`) so Implementation and Testing can work without ambiguity.

| | |
|---|---|
| **Component issue** | #186 *C6. Patient portal* (`Refs #186`; no separate design issue) · branch `feature/c6-design` |
| **Use cases & versions** | UC01 (#187, #188, #189; FR01, C6 `1.0.0`), UC04 (#190, #191, #192; FR04, C6 `1.1.0`) · Product `v0.6.0` · Milestone 4 · *(UC03/UC05 deferred to It8, D-011, D45)* |
| **Specification & analysis** | #186 (§6, §9, §10), #187–#192, [AN-C6-DECISIONS.md](../analysis/AN-C6-DECISIONS.md) (D45–D55), [UC01-patient-appointments-sequence.puml](../analysis/UC01-patient-appointments-sequence.puml), [UC04-patient-feedback-sequence.puml](../analysis/UC04-patient-feedback-sequence.puml) |
| **Design sources & precedent** | [doc/design/README.md](../design/README.md), [doc/plans/C5-design.md](C5-design.md), `doc/design/common/{_style,shared-contracts,C1-common,C2-common,C5-common}.puml`, `DECISIONS.md` (D-008, D-011, D-015, D-016, D-022, D-023, D-025, D-027, D-029, D-030, D-032, D-036, D-041, D-046, D-047, D-048) |
| **Plan approved by** | Marcos Loro (25/11/2026) |

---

## Questions and answers (Step 2)

All open items from `#186` §10, [AN-C6-DECISIONS.md](../analysis/AN-C6-DECISIONS.md) (D46–D55), and cross-component inspection of C1–C5 Java code — confirmed by Marcos (25/11/2026):

- **Q1 – Delivery order and PlantUML files (D-046, D-047)?**
  **A:** One plan (`doc/plans/C6-design.md`) and one branch (`feature/c6-design`, linked `Refs #186`, D-048), delivering modular PlantUML files (`doc/design/common/C6-common.puml`, `doc/design/C6-server-design.puml`, `doc/design/C6-client-design.puml`) plus `doc/plans/C6-context.md` (D-047) in **two sequential steps**: **Step 1 = UC01**, **Step 2 = UC04**. UC03 and UC05 (`getCompletedProcedureHistory`, `getClinicalGuidelines`) stay excluded (D-011, D45).
- **Q2 – Service decomposition and `requester` vs `patientId` (`#186` §6, D48)?**
  **A:** **2 cohesive services**, 1-to-1 with Analysis `Control_*` and component versions:
  - `IPatientAppointmentService` / `PatientAppointmentService` → `Control_PatientAppointments` (UC01, C6 `1.0.0`)
  - `IPatientFeedbackService` / `PatientFeedbackService` → `Control_PatientFeedback` (UC04, C6 `1.1.0`)
  Every method takes `requester : String` first and resolves the linked patient on the server — **never** accepting a client-supplied `patientId` (`#189`, D48).
- **Q3 – Linking `UserAccount` (C1) ↔ `Patient` (C3) (D48)?**
  **A:** **Option A:** Add nullable `-patientId : String` to `UserAccount` (C1 `common`) and `+getLinkedPatientId(username : String) : String` to `IRoleManagementService` (realized via a D-036 PATCH on C1 + `common`). Keep the existing 5-arg `UserAccount` constructor delegating with `patientId = null` so zero existing C1–C5 tests break. Keeps C1 decoupled from C3 and avoids needing `MANAGE_PATIENTS` on C3. If a caller has `USE_PATIENT_PORTAL` but `getLinkedPatientId(requester)` is `null`/blank, throw `ValidationException`.
- **Q4 – Cross-component D-036 patches on finished C1, C2, C4, C5 (OUTSIDE this design PR) & updating `C1-common.puml` / `C5-common.puml`?**
  **A:** Update `doc/design/common/C1-common.puml`, `doc/design/C1-server-design.puml`, `doc/design/common/C5-common.puml`, and `doc/design/C5-server-design.puml` in this PR so `C6-server-design.puml` renders the exact patched contracts via `!includesub` (D-046). The corresponding Java code patches stay in their own D-036 PATCH PRs approved by their component owners (listed in *Required D-036 patches* below).
- **Q5 – UC01 view DTO and `RescheduleRequest` details (D50, D52)?**
  **A:**
  - Add non-persisted derived view `PatientAppointmentView(appointment, testTypeName, preparation, hasPendingRescheduleRequest)` so both `IU_PatientAppointments` and `IU_PatientFeedback` depend only on their own C6 service. UC01 lists only **upcoming non-cancelled** (`BOOKED`/`RESCHEDULED`, `start.isAfter(now)`) appointments.
  - `RescheduleRequest(requestId, appointmentId, patientId, requestedAt, preferredDates, reason, status)` with `preferredDates : String` (free text, non-blank) and `RescheduleRequestStatus { PENDING, HANDLED }`. Reject a second `PENDING` request for the same appointment.
  - Expose `+getPendingRescheduleRequests(requester : String) : List<RescheduleRequest>` and `+markRescheduleRequestHandled(requester : String, requestId : String) : RescheduleRequest` (requiring `MANAGE_APPOINTMENTS`) on `IPatientAppointmentService` for C5's future patch (`#186` §9).
- **Q6 – UC04 `IncidentReport`, `SatisfactionSurvey`, cancelled appointments, and read methods (D54, D55)?**
  **A:**
  - `SatisfactionSurvey.ratings` is `Map<SurveyAspect, Integer>` with `enum SurveyAspect { CARE_QUALITY, WAITING_TIME, COMMUNICATION, FACILITIES }`, scale `1..5`, all 4 aspects required; `comments : String` optional (normalized to `""` when `null`).
  - Surveys are allowed only for **past, non-cancelled** (`BOOKED`/`RESCHEDULED`, `start.isBefore(now)`) appointments of the linked patient that do not already have a survey (one per appointment, immutable once sent). Incident reports are allowed for **any** appointment of the linked patient (past, upcoming, or cancelled; multiple reports allowed; immutable once sent).
  - Keep `IPatientFeedbackService` minimal to the 3 UC04 operations (`getMyAppointments`, `submitIncidentReport`, `submitSatisfactionSurvey`).
- **Q7 – Process & branch (`AGENTS.md` Rule 7, D-041)?**
  **A:** Marcos moved `#186` to *In progress* on the project board, explicitly instructed creating `feature/c6-design` from `develop`, approved all defaults and this plan (25/11/2026), and installed `plantuml` CLI (`1.2026.8`) so `.png` previews are generated directly via `plantuml -tpng` (D-046).

---

## Required D-036 follow-up patches on finished components (code PRs outside this PR)

Per D-036, finished components are patched in their own branches/PRs approved by their component owners before C6 implementation runs end-to-end:

| Component | Patch scope (code) | Exact change | Breaking impact |
|---|---|---|---|
| **C1** (`server-c1-access`, `common`) | Owner: Ignacio | 1) Add `USE_PATIENT_PORTAL` to `InMemoryPermissionRepository` and grant it to `PATIENT` in `InMemoryRoleRepository` (D46). 2) Add nullable `patientId : String` to `UserAccount` (keep 5-arg constructor defaulting to `null` + add 6-arg constructor) and `getLinkedPatientId(username : String) : String` to `IRoleManagementService` / `RoleManagementService` (D48). 3) Link seeded `jfernandez` → `"P-0001"` (and `mgarcia` → `"P-0002"`) in `InMemoryUserAccountRepository`. | Zero — 5-arg `UserAccount` constructor preserved |
| **C2** (`server-c2-configuration`) | C2 owner | Add `USE_PATIENT_PORTAL` to `SystemParameterService.checkReadPermission` so patients can read `TestType` name and preparation instructions for UC01/UC04. | Zero — no interface change |
| **C4** (`server-c4-orders`) | C4 owner | Allow `USE_PATIENT_PORTAL` **strictly on `ClinicalOrderService.markSchedulingNeedPending`** (not on the shared `checkSchedulingPermission` helper that guards `getPendingSchedulingNeeds`, `markSchedulingNeedBooked`, and `getOrder`) so patient cancellation succeeds without exposing other patients' orders (D53). | Zero — no interface change |
| **C5** (`server-c5-appointments`, `common`) | C5 owner | 1) Add `confirmedByPatient : boolean` to `Appointment` (keep 9-arg constructor defaulting to `false` + add 10-arg constructor; reset to `false` on reschedule in `AppointmentService.rescheduleAppointment`, D51). 2) Add `confirmAppointment(requester : String, appointmentId : String) : Appointment` to `IAppointmentService` / `AppointmentService` (idempotent if already confirmed; rejects past/cancelled). 3) Allow `USE_PATIENT_PORTAL` in `AppointmentService` on `getAppointmentsOfPatient`, `confirmAppointment`, and `cancelAppointment`, **enforcing patient ownership** (`IRoleManagementService.getLinkedPatientId(requester)` must match the target `patientId` / `appointment.getPatientId()`) whenever the caller relies on `USE_PATIENT_PORTAL`. 4) *(Recommended for UC04 demo)* Seed at least one past `BOOKED` appointment for `"P-0001"` in `AppointmentSeedData` so UC04 satisfaction surveys can be exercised out of the box. | Zero — 9-arg `Appointment` constructor preserved |

---

## Files

| File | Action | What |
|---|---|---|
| `doc/plans/C6-design.md` | create | This design plan, domain rules, user-facing texts, PlantUML specs, and step log |
| `doc/plans/C6-context.md` | create | C6 component context summary from `CONTEXT-TEMPLATE.md` (D-047) |
| `doc/design/common/C1-common.puml` | update | Add `-patientId : String` to `UserAccount` and `+getLinkedPatientId(username : String) : String` to `IRoleManagementService` (D48) |
| `doc/design/C1-server-design.puml` | update | Add `+getLinkedPatientId(username : String) : String` to `RoleManagementService` |
| `doc/design/common/C5-common.puml` | update | Add `-confirmedByPatient : boolean` to `Appointment` and `+confirmAppointment(requester : String, appointmentId : String) : Appointment` to `IAppointmentService` (D51) |
| `doc/design/C5-server-design.puml` | update | Add `+confirmAppointment(requester : String, appointmentId : String) : Appointment` to `AppointmentService` |
| `doc/design/common/C6-common.puml` | create | Single-source-of-truth `!startsub`/`!endsub` definitions for C6 domain types and contracts (UC01 in Step 1, UC04 in Step 2) |
| `doc/design/C6-server-design.puml` | create | C6 Server Design Class Diagram (UC01 in Step 1, UC04 in Step 2) |
| `doc/design/C6-client-design.puml` | create | C6 Client Design Class Diagram (UC01 in Step 1, UC04 in Step 2) |
| `doc/design/C6-server-design.png` | create | Rendered preview from `C6-server-design.puml` (`plantuml -tpng`, D-046) |
| `doc/design/C6-client-design.png` | create | Rendered preview from `C6-client-design.puml` (`plantuml -tpng`, D-046) |
| `doc/design/C1-{server,client}-design.png`, `doc/design/C5-{server,client}-design.png` | update | Re-rendered from the patched C1 and C5 `.puml` files (D-046) |

*(Note per Rule 23 / D-048: `AGENTS.md`, `DECISIONS.md`, `agents/*.md`, and `.github/` are NOT modified in this branch.)*

---

## Target design specification

### Package mapping & Maven modules (D-032)
- `common`: `es.uclm.esi.iso2.common.portal.domain` and `es.uclm.esi.iso2.common.portal.contracts`
- `server/c6-portal` (`artifactId`: `server-c6-portal`): `es.uclm.esi.iso2.server.portal.service` and `es.uclm.esi.iso2.server.portal.persistence`
- `client/c6-portal` (`artifactId`: `client-c6-portal`): `es.uclm.esi.iso2.client.portal.presentation`

### 1. `common` → `Domain (entities)` (`es.uclm.esi.iso2.common.portal.domain`)

| Class / Enum | UC / Version | Stereotype | Attributes / Literals | Notes |
|---|---|---|---|---|
| `PatientAppointmentView` | UC01 (`1.0.0`), reused by UC04 | `«entity»` | `-appointment : Appointment`, `-testTypeName : String`, `-preparation : String`, `-hasPendingRescheduleRequest : boolean` | **Derived query view, not persisted** (D50). Enriches C5 `Appointment` with C2 `TestType` (`name`, `preparation`) and pending reschedule flag. |
| `RescheduleRequest` | UC01 (`1.0.0`) | `«entity»` | `-requestId : String`, `-appointmentId : String`, `-patientId : String`, `-requestedAt : LocalDateTime`, `-preferredDates : String`, `-reason : String`, `-status : RescheduleRequestStatus` | Persisted (D52). ID format `REQ-0001`. Immutable with state-transition helper `handled()`. Never deleted (D-022). |
| `RescheduleRequestStatus` | UC01 (`1.0.0`) | `«enumeration»` | `PENDING`, `HANDLED` | D52 |
| `SurveyAspect` | UC04 (`1.1.0`) | `«enumeration»` | `CARE_QUALITY`, `WAITING_TIME`, `COMMUNICATION`, `FACILITIES` | D54. Fixed aspects rated on a `1..5` integer scale. |
| `IncidentReport` | UC04 (`1.1.0`) | `«entity»` | `-reportId : String`, `-appointmentId : String`, `-patientId : String`, `-submittedAt : LocalDateTime`, `-description : String` | Persisted (D54). ID format `INC-0001`. Immutable once created; never edited or deleted (D55, D-022). |
| `SatisfactionSurvey` | UC04 (`1.1.0`) | `«entity»` | `-surveyId : String`, `-appointmentId : String`, `-patientId : String`, `-submittedAt : LocalDateTime`, `-ratings : Map<SurveyAspect, Integer>`, `-comments : String` | Persisted (D54). ID format `SRV-0001`. Defensive unmodifiable copy of `ratings`; `comments` normalized to `""` when `null`. Immutable once created (D55). |

### 2. `common` → `Contracts (interfaces)` (`es.uclm.esi.iso2.common.portal.contracts`)

All service operations take `requester : String` first (D48):

- **`IPatientAppointmentService` (`«Interface»`, UC01 — C6 `1.0.0`):**
  - `+getMyUpcomingAppointments(requester : String) : List<PatientAppointmentView> throws AccessDeniedException, ValidationException`
  - `+confirmAppointment(requester : String, appointmentId : String) : Appointment throws AccessDeniedException, ValidationException`
  - `+requestReschedule(requester : String, appointmentId : String, preferredDates : String, reason : String) : RescheduleRequest throws AccessDeniedException, ValidationException`
  - `+cancelAppointment(requester : String, appointmentId : String) : Appointment throws AccessDeniedException, ValidationException`
  - `+getPendingRescheduleRequests(requester : String) : List<RescheduleRequest> throws AccessDeniedException` *(admissions staff contract for future C5 patch, `#186` §9; requires `MANAGE_APPOINTMENTS`)*
  - `+markRescheduleRequestHandled(requester : String, requestId : String) : RescheduleRequest throws AccessDeniedException, ValidationException` *(admissions staff contract for future C5 patch, `#186` §9; requires `MANAGE_APPOINTMENTS`)*
- **`IPatientFeedbackService` (`«Interface»`, UC04 — C6 `1.1.0`):**
  - `+getMyAppointments(requester : String) : List<PatientAppointmentView> throws AccessDeniedException, ValidationException`
  - `+submitIncidentReport(requester : String, appointmentId : String, description : String) : IncidentReport throws AccessDeniedException, ValidationException`
  - `+submitSatisfactionSurvey(requester : String, appointmentId : String, ratings : Map<SurveyAspect, Integer>, comments : String) : SatisfactionSurvey throws AccessDeniedException, ValidationException`

### 3. `server` (`es.uclm.esi.iso2.server.portal.{service,persistence}`)

- **`Service (control)`:**
  - `PatientAppointmentService` (`«control»`, realizes `IPatientAppointmentService` & `Control_PatientAppointments (UC01)`):
    - Uses `IRescheduleRequestRepository`, `IAppointmentService`, `ISystemParameterService`, `IRoleManagementService`, `IAuditRecorder`, and `Clock` (injected constructor for deterministic tests + default constructor with `InMemoryRescheduleRequestRepository` and `Clock.systemDefaultZone()`, matching `AppointmentService`).
    - Throws `AccessDeniedException`, `ValidationException`.
  - `PatientFeedbackService` (`«control»`, realizes `IPatientFeedbackService` & `Control_PatientFeedback (UC04)`):
    - Uses `IIncidentReportRepository`, `ISatisfactionSurveyRepository`, `IAppointmentService`, `ISystemParameterService`, `IRoleManagementService`, `IAuditRecorder`, and `Clock` (injected + default constructor).
    - Throws `AccessDeniedException`, `ValidationException`.
- **`Persistence`:**
  - `IRescheduleRequestRepository` & `InMemoryRescheduleRequestRepository` (`-requests : Map<String, RescheduleRequest>`, `LinkedHashMap`, nullable returns):
    - `+findById(requestId : String) : RescheduleRequest`
    - `+findPending() : List<RescheduleRequest>`
    - `+findPendingByAppointment(appointmentId : String) : RescheduleRequest`
    - `+findAll() : List<RescheduleRequest>`
    - `+save(request : RescheduleRequest) : void`
  - `IIncidentReportRepository` & `InMemoryIncidentReportRepository` (`-reports : Map<String, IncidentReport>`, `LinkedHashMap`):
    - `+findById(reportId : String) : IncidentReport`
    - `+findByPatient(patientId : String) : List<IncidentReport>`
    - `+findByAppointment(appointmentId : String) : List<IncidentReport>`
    - `+findAll() : List<IncidentReport>`
    - `+save(report : IncidentReport) : void`
  - `ISatisfactionSurveyRepository` & `InMemorySatisfactionSurveyRepository` (`-surveys : Map<String, SatisfactionSurvey>`, `LinkedHashMap`, nullable returns):
    - `+findById(surveyId : String) : SatisfactionSurvey`
    - `+findByAppointment(appointmentId : String) : SatisfactionSurvey`
    - `+findByPatient(patientId : String) : List<SatisfactionSurvey>`
    - `+findAll() : List<SatisfactionSurvey>`
    - `+save(survey : SatisfactionSurvey) : void`

### 4. `Presentation` (`es.uclm.esi.iso2.client.portal.presentation`)

Matches C3/C5 Swing conventions (`JPanel`, `confirm: Predicate<String>`, `onBack: Runnable`, `Main.java` / `IU_Welcome.java`):

- **`IU_PatientAppointments` (`«boundary»`, realizes `IU_PatientAppointments (UC01)`):**
  - `+IU_PatientAppointments(patientAppointmentService : IPatientAppointmentService, requester : String, confirm : Predicate<String>, onBack : Runnable)`
  - `+loadData() : void`
  - `+onConfirmAppointment(appointmentId : String) : void`
  - `+onRequestReschedule(appointmentId : String, preferredDates : String, reason : String) : void`
  - `+onCancelAppointment(appointmentId : String) : void`
  - `+showAppointments(appointments : List<PatientAppointmentView>) : void`
  - `+showNoAppointments() : void`
  - `+showErrors(errors : List<String>) : void`
  - `+showAccessDenied() : void`
  - `+showConfirmation(message : String) : void`
- **`IU_PatientFeedback` (`«boundary»`, realizes `IU_PatientFeedback (UC04)`):**
  - `+IU_PatientFeedback(patientFeedbackService : IPatientFeedbackService, requester : String, onBack : Runnable)`
  - `+loadData() : void`
  - `+onSubmitIncidentReport(appointmentId : String, description : String) : void`
  - `+onSubmitSatisfactionSurvey(appointmentId : String, ratings : Map<SurveyAspect, Integer>, comments : String) : void`
  - `+showAppointments(appointments : List<PatientAppointmentView>) : void`
  - `+showNoAppointments() : void`
  - `+showErrors(errors : List<String>) : void`
  - `+showAccessDenied() : void`
  - `+showConfirmation(message : String) : void`

---

## Domain rules, validations, limits, audit policy & user-facing texts (Design-owned)

Explicitly fixed here per *Decision ownership* (`AGENTS.md`) so Implementation and Testing share exact expectations:

### Domain rules, validations & limits
1. **Permissions & audit (D46, D47):**
   - Patient operations (`getMyUpcomingAppointments`, `confirmAppointment`, `requestReschedule`, `cancelAppointment`, `getMyAppointments`, `submitIncidentReport`, `submitSatisfactionSurvey`) require `USE_PATIENT_PORTAL`. On failure: register `(requester, "ACCESS_DENIED", "USE_PATIENT_PORTAL")` via `IAuditRecorder` and throw `AccessDeniedException(requester)`.
   - Admissions operations (`getPendingRescheduleRequests`, `markRescheduleRequestHandled`) require `MANAGE_APPOINTMENTS`. On failure: register `(requester, "ACCESS_DENIED", "MANAGE_APPOINTMENTS")` and throw `AccessDeniedException(requester)`.
   - **Audit actions emitted by C6 directly** (so C6 unit tests with mocked C5 verify every AC in `#186` §7, `#189`, `#192`):
     - `APPOINTMENTS_ACCESSED` (`PATIENT:<patientId>`) — `getMyUpcomingAppointments`, `getMyAppointments`
     - `APPOINTMENT_CONFIRMED` (`APPOINTMENT:<appointmentId>`) — `confirmAppointment`
     - `RESCHEDULE_REQUESTED` (`RESCHEDULE_REQUEST:<requestId>`) — `requestReschedule`
     - `RESCHEDULE_REQUEST_HANDLED` (`RESCHEDULE_REQUEST:<requestId>`) — `markRescheduleRequestHandled`
     - `APPOINTMENT_CANCELLED` (`APPOINTMENT:<appointmentId>`) — `cancelAppointment`
     - `INCIDENT_REPORTED` (`INCIDENT_REPORT:<reportId>`) — `submitIncidentReport`
     - `SURVEY_SUBMITTED` (`SATISFACTION_SURVEY:<surveyId>`) — `submitSatisfactionSurvey`
     *(C5 also audits its own operations when invoked, same pattern as C3 `PATIENT_ACCESSED` in AN-C5 D39.)*
2. **Linked patient resolution (D48):**
   - After permission check passes, resolve `patientId = roleManagementService.getLinkedPatientId(requester)`.
   - If `patientId == null || patientId.isBlank()`, throw `ValidationException` with `"No patient record is linked to this user account"`.
3. **Appointment lookup & ownership:**
   - Retrieve the patient's appointments via `appointmentService.getAppointmentsOfPatient(requester, patientId)` and find matching `appointmentId`.
   - If `appointmentId` is null/blank: `"The appointment is required"`.
   - If not found among the linked patient's appointments (either does not exist or belongs to another patient — do not leak other patients' IDs): `"The appointment " + appointmentId + " was not found for your account"`.
4. **UC01 upcoming & manageable rules (D50, D51, D52, D53):**
   - **Upcoming:** `appointment.getStart().isAfter(LocalDateTime.now(clock))` (no minimum notice, `#186` §9).
   - **Manageable:** owned by linked patient, status is `BOOKED` or `RESCHEDULED` (not `CANCELLED`), and upcoming (`start.isAfter(now)`).
   - Reject with `ValidationException`:
     - If `status == CANCELLED`: `"Cancelled appointments cannot be modified"`.
     - If `!start.isAfter(now)`: `"Past appointments cannot be modified"`.
   - **`getMyUpcomingAppointments`:** returns only manageable appointments (`status != CANCELLED && start.isAfter(now)`), sorted by `start` ascending, enriched with `TestType.name`, `TestType.preparation`, and `hasPendingRescheduleRequest = (rescheduleRepo.findPendingByAppointment(id) != null)`.
   - **`confirmAppointment`:** if manageable, delegates to `appointmentService.confirmAppointment(requester, appointmentId)` (idempotent if already `confirmedByPatient == true`) and logs `APPOINTMENT_CONFIRMED`.
   - **`requestReschedule`:** validates appointment is manageable AND:
     - `preferredDates` non-blank (`"Preferred dates are required"`) and `<= 500` chars (`"Preferred dates must be at most 500 characters"`).
     - `reason` non-blank (`"The reason is required"`) and `<= 500` chars (`"The reason must be at most 500 characters"`).
     - No existing `PENDING` request for `appointmentId` (`"There is already a pending reschedule request for this appointment"`).
     - Creates `RescheduleRequest` (`REQ-0001`, `requestedAt = LocalDateTime.now(clock)`, `status = PENDING`), saves it, logs `RESCHEDULE_REQUESTED`. Appointment is **not** moved.
   - **`markRescheduleRequestHandled`:** validates `requestId` non-blank (`"The reschedule request is required"`), exists (`"There is no reschedule request with the id " + requestId`), and is `PENDING` (`"The reschedule request " + requestId + " is already handled"`). Saves `request.handled()`, logs `RESCHEDULE_REQUEST_HANDLED`.
   - **`cancelAppointment`:** validates appointment is manageable, delegates to `appointmentService.cancelAppointment(requester, appointmentId)` (sets status `CANCELLED` and reverts `SchedulingNeed` to `PENDING` in C4, D-022 / D53), logs `APPOINTMENT_CANCELLED`.
5. **UC04 feedback rules (D54, D55):**
   - **`getMyAppointments`:** returns **all** appointments of the linked patient (past, upcoming, and cancelled), sorted by `start` descending (most recent first), enriched with `TestType.name`, `TestType.preparation`, and `hasPendingRescheduleRequest = false`.
   - **`submitIncidentReport`:** validates appointment belongs to linked patient (any status, past or upcoming) AND `description` non-blank (`"The incident description is required"`) and `<= 1000` chars (`"The incident description must be at most 1000 characters"`). Creates `IncidentReport` (`INC-0001`, `submittedAt = LocalDateTime.now(clock)`), saves, logs `INCIDENT_REPORTED`.
   - **`submitSatisfactionSurvey`:** validates appointment belongs to linked patient AND:
     - `status != CANCELLED` (`"Cancelled appointments cannot receive a satisfaction survey"`).
     - `start.isBefore(LocalDateTime.now(clock))` (`"Satisfaction surveys can only be submitted for past appointments"`).
     - `surveyRepo.findByAppointment(appointmentId) == null` (`"A satisfaction survey has already been submitted for this appointment"`).
     - `ratings != null` and contains every `SurveyAspect.values()` entry with non-null value in `1..5` (missing/null: `"A rating for every aspect is required"`; out of range: `"Every rating must be between 1 and 5"`).
     - `comments`: optional (`null` normalized to `""`); if length `> 1000`: `"Comments must be at most 1000 characters"`.
     - Creates `SatisfactionSurvey` (`SRV-0001`, `submittedAt = LocalDateTime.now(clock)`), saves, logs `SURVEY_SUBMITTED`.

### User-facing texts & UI flows (Design-owned)

| Screen | Element / Situation | Exact text / behaviour |
|---|---|---|
| `IU_PatientAppointments` | Screen title / empty state | Title: `"My Appointments"`. Empty list: `"You have no upcoming scheduled appointments."` |
| `IU_PatientAppointments` | Table columns | `ID`, `Date & Time`, `Test Type`, `Room`, `Preparation`, `Confirmed`, `Reschedule` (`"Pending"` / `"—"`) |
| `IU_PatientAppointments` | Buttons & state | `Confirm appointment` (disabled if selected appointment is already confirmed), `Request reschedule`, `Cancel appointment`, `Back` |
| `IU_PatientAppointments` | Reschedule request dialog | Title: `"Request Reschedule"`; fields `Preferred dates` (required) and `Reason` (required); buttons `Submit request` and `Cancel` |
| `IU_PatientAppointments` | Cancel confirmation question | `"Cancel appointment " + appointmentId + "? This action cannot be undone."` — if declined, nothing is sent and nothing changes |
| `IU_PatientAppointments` | Success confirmations | Confirm: `"Appointment " + appointmentId + " confirmed."` · Reschedule: `"Reschedule request " + requestId + " submitted to admissions staff."` · Cancel: `"Appointment " + appointmentId + " cancelled."` |
| `IU_PatientAppointments` | Reload failure after action | `"Action completed, but the appointment list could not be refreshed."` |
| `IU_PatientAppointments` | Access denied | `"Access denied: you do not have permission to use the patient portal."` (disables action inputs, keeps *Back* enabled) |
| `IU_PatientFeedback` | Screen title / empty state | Title: `"Incident Reports & Satisfaction Surveys"`. Empty list: `"You have no appointments available for feedback."` |
| `IU_PatientFeedback` | Table columns | `ID`, `Date & Time`, `Test Type`, `Room`, `Status` |
| `IU_PatientFeedback` | Form labels | Incident tab/section: `Description` (required), button `Submit incident report`. Survey tab/section: `Care quality (1–5)`, `Waiting time (1–5)`, `Communication (1–5)`, `Facilities (1–5)` (all required), `Comments (optional)`, button `Submit satisfaction survey`. Plus `Back`. |
| `IU_PatientFeedback` | Success confirmations | Incident: `"Incident report " + reportId + " submitted."` · Survey: `"Satisfaction survey " + surveyId + " submitted. Thank you for your feedback."` |
| `IU_PatientFeedback` | Reload failure / Access denied | Reload failure: `"Feedback submitted, but the appointment list could not be refreshed."` · Access denied: `"Access denied: you do not have permission to use the patient portal."` |

---

## PlantUML design specification (final state after Step 2)

### `doc/design/common/C6-common.puml`
Defines `!startsub`/`!endsub` blocks for:
- Step 1 (UC01): `PatientAppointmentView`, `RescheduleRequest`, `RescheduleRequestStatus`, `IPatientAppointmentService`
- Step 2 (UC04): `SurveyAspect`, `IncidentReport`, `SatisfactionSurvey`, `IPatientFeedbackService`

### `doc/design/C6-server-design.puml`
- `common/Domain (entities)`: includes `Appointment`, `AppointmentStatus` (`C5-common`), `PatientAppointmentView`, `RescheduleRequest`, `RescheduleRequestStatus` (Step 1), plus `SurveyAspect`, `IncidentReport`, `SatisfactionSurvey` (Step 2).
- `common/Contracts (interfaces)`: includes `AccessDeniedException`, `ValidationException`, `IAuditRecorder` (`shared-contracts`), `IRoleManagementService` (`C1-common`), `ISystemParameterService` (`C2-common`), `IAppointmentService` (`C5-common`), `IPatientAppointmentService` (Step 1), plus `IPatientFeedbackService` (Step 2).
- `server/Service (control)`: `PatientAppointmentService <<control>>` (Step 1), `PatientFeedbackService <<control>>` (Step 2).
- `server/Persistence`: `IRescheduleRequestRepository` & `InMemoryRescheduleRequestRepository` (Step 1), plus `IIncidentReportRepository`, `InMemoryIncidentReportRepository`, `ISatisfactionSurveyRepository`, `InMemorySatisfactionSurveyRepository` (Step 2).

### `doc/design/C6-client-design.puml`
- `common/Domain (entities)`: includes `Appointment`, `AppointmentStatus` (`C5-common`), `PatientAppointmentView`, `RescheduleRequest`, `RescheduleRequestStatus` (Step 1), plus `SurveyAspect`, `IncidentReport`, `SatisfactionSurvey` (Step 2).
- `common/Contracts (interfaces)`: includes `AccessDeniedException`, `ValidationException` (`shared-contracts`), `IPatientAppointmentService` (Step 1), plus `IPatientFeedbackService` (Step 2).
- `Presentation`: `IU_PatientAppointments <<boundary>>` (Step 1), `IU_PatientFeedback <<boundary>>` (Step 2).

---

## Steps

Tick each step with the hash of its commit (green `mvn -B verify`).

- [x] 1. **UC01 Design (C6 `1.0.0`):** Update `C1-common.puml`, `C1-server-design.puml`, `C5-common.puml`, and `C5-server-design.puml` for D48/D51 contracts; create `doc/design/common/C6-common.puml`, `doc/design/C6-server-design.puml`, `doc/design/C6-client-design.puml` (UC01 scope), and `doc/plans/C6-context.md` (D-047); verify `mvn -B verify` is green; commit on `feature/c6-design`. (`df9d9d1`)
- [x] 2. **UC04 Design (C6 `1.1.0`):** Extend `doc/design/common/C6-common.puml`, `doc/design/C6-server-design.puml`, `doc/design/C6-client-design.puml`, and `doc/plans/C6-context.md` with UC04 (`SurveyAspect`, `IncidentReport`, `SatisfactionSurvey`, `IPatientFeedbackService`, `PatientFeedbackService`, repositories, `IU_PatientFeedback`); verify `mvn -B verify` is green; commit on `feature/c6-design`. (`d7c9537`)
- [x] 3. **Rendered previews:** Generate `doc/design/C6-server-design.png` and `doc/design/C6-client-design.png` via `plantuml -tpng` (D-046) and fix left-to-right layout so previews are not clipped. (`72d27d1`, `631cbe8`)
- [x] 4. **Review fixes & synced PNGs:** Scope C4 `USE_PATIENT_PORTAL` patch strictly to `markSchedulingNeedPending`, require ownership check on C5 `USE_PATIENT_PORTAL` patch, add reschedule dialog UI texts, re-render modified `C1`/`C5` PNGs (D-046), and update `C6-context.md`. (`de3e4be`)

## Verification
- [x] Every UC01 and UC04 requirement, alternative scenario, and acceptance criterion in `#186`–`#192` and `AN-C6-DECISIONS.md` (D45–D55) is covered by the design.
- [x] All `!includesub` references across `doc/design/*.puml` resolve to existing `!startsub`/`!endsub` blocks.
- [x] `doc/plans/C6-context.md` matches `CONTEXT-TEMPLATE.md` and cites every source (D-047, rule 12).
- [x] No shared process files (`AGENTS.md`, `DECISIONS.md`, `agents/*.md`, `.github/`) modified (rule 23, D-048).
- [x] `mvn -B verify` is green.

## Status
- **In progress:** nothing
- **Next step:** Review and merge PR #224 (`Refs #186`); once merged, tick the *Design* RADIT box on `#187`–`#192` (rule 22) and coordinate the D-036 PATCH PRs for C1, C2, C4, and C5 before UC01/UC04 implementation.
- **Open questions:** none (all Step 2 defaults approved by Marcos on 25/11/2026).
- **Last update:** 25/11/2026, Marcos Loro

## Iteration 8 · Milestone 5

| | |
|---|---|
| **Design branch** | `feature/c6-design-it8` from `develop` |
| **Scope** | UC03 (C6 1.2.0, #274–#276) and UC05 (C6 1.3.0, #277–#279) |
| **Sources** | #186 §6, #274, #277, [AN-C6 D68–D75](../analysis/AN-C6-DECISIONS.md), [UC03 analysis](../analysis/UC03-procedure-history-sequence.puml), [UC05 analysis](../analysis/UC05-follow-up-guidelines-sequence.puml) |
| **Plan approved by** | Marcos Loro, 30/11/2026 |

### Questions and answers

- **D69 · Which audit events?** Use `PROCEDURE_HISTORY_ACCESSED`, `PROCEDURE_ACCESSED`, `FOLLOW_UPS_ACCESSED`, and `GUIDELINES_ACCESSED` for the four consultations, and `ACCESS_DENIED` for permission denials. Use requester and target identifier in the audit record. Exclude report, guideline and image content.
- **D70 · Which components provide the data?** C7 owns performed executions, validated reports and addenda. C6 enriches the C7 history rows through the existing C2 `getTestType`, using the execution's test-type ID. C7 verifies ownership and validated status before calling a dedicated C2 server-side imaging contract. The existing `getStudy` keeps its `WRITE_REPORTS` check. C4 owns follow-up orders and open needs. C2 owns the guideline text under #300.
- **D73 · Which needs appear?** Include needs dated today or later with state `PENDING` or `BOOKED`, and overdue needs still `PENDING`. Show the recurrence interval, need due date and whether it is booked. The appointment is consulted through UC01.
- **D74 · How are guidelines stored and accessed?** One optional guideline text per test type, separate from preparation instructions. A requester with the `PATIENT` role and `USE_PATIENT_PORTAL` can read that general text through the audited guideline operation. The UC05 screen opens it from the selected follow-up's test type.
- **D75 · Which screens and services?** Two read-only portal screens and one C6 service per screen. Show separate empty and unavailable states. Use “Procedure unavailable” for a missing, foreign, or unperformed procedure.

### Files and steps

- Extend `doc/design/common/C6-common.puml` with C6 query contracts and view types. Extend `doc/design/C6-client-design.puml` and `doc/design/C6-server-design.puml` with the screens, services and dependencies. Render both matching PNGs.
- Extend `doc/plans/C6-context.md` and this plan with the contracts, screen states, dependency handoffs and step evidence.
- [x] UC03 design and verification (#274). PlantUML client and server previews rendered and inspected. `mvn -B verify` and `git diff --check` passed. Commit `8b09aa7`.
- [x] UC05 design and verification (#277). PlantUML client and server previews rendered and inspected. `mvn -B verify` and `git diff --check` passed. Commit `f2c54da`.
- [x] PR #317 review corrections. The updated server preview was rendered and inspected. `mvn -B verify` and `git diff --check` passed. Commit `3d0a481`.

### UC03 · Procedure history (C6 1.2.0)

**Client.** The **My Procedure History** screen loads the patient's history and shows **Date**, **Test type**, **Physician**, and **Report** with the state **Available** or **Not yet available**. Selecting a row opens **Findings**, **Impression**, **Addenda**, and **Image references** returned by RIS/PACS, following the reference-based display of UC09. Back returns to the portal menu. Clear the detail on selection changes and read failures. Reuse the portal access-denied handling.

| Result | Display |
|---|---|
| Empty history | No completed procedures. |
| Own performed execution with a missing or draft report | The report is not available yet. |
| Blank, missing, foreign, or unperformed execution ID | Procedure unavailable. |
| Validated report with RIS/PACS unavailable | Images are currently unavailable. Keep the report and addenda visible. |

**C6 service.** Both operations require an authenticated requester with the `PATIENT` role and `USE_PATIENT_PORTAL` (#186 §6). Check role membership and permission through C1 before reading data, audit a failed check as `ACCESS_DENIED`, then resolve the linked patient from `requester` via C1, and follow existing C6 validation for a missing linked patient. The history call maps C7 summaries to C6 views using C2 `getTestType`, sorts by execution date/time descending, and records `PROCEDURE_HISTORY_ACCESSED` for the linked patient, including an empty list. The open call obtains the authorized C7 result and records `PROCEDURE_ACCESSED` for the execution, including the pending-report path. It returns an empty `Optional` for a pending report and makes no imaging request. With a validated report, it requests the study and maps the report, addenda and study references to the C6 view. An unavailable study produces empty image references and `imagesUnavailable = true`. Authorization and validation failures propagate separately from imaging availability.

**Proposed dependency contracts for D-036 owner review.** The C6 server diagram references these contracts.

| Owner | Contract and behavior |
|---|---|
| C7 · `IPatientProcedureReadService` | `listPerformedProcedures(requester) : List<PerformedProcedureSummary>` returns execution ID, execution date/time, test-type ID, recording physician and validated-report availability. `readValidatedReport(requester, executionId) : Optional<ValidatedProcedureReport>` returns a validated report and its addenda, or empty for an own performed execution with no validated report. `readProcedureStudy(requester, executionId) : Optional<ImagingStudy>` repeats the ownership, performed and validated checks and returns empty for RIS/PACS unavailability. C7 requires both the `PATIENT` role and `USE_PATIENT_PORTAL`, audits denials, resolves the requester's linked patient on each operation, and maps missing, foreign and unperformed executions to the same validation error. |
| C2 · `IValidatedReportImagingReader` | `readStudyForValidatedReport(requester, studyId) : Optional<ImagingStudy>` is an internal server dependency wired only into the C7 patient read service. C7 derives the key from the verified execution using the existing C7 RIS/PACS lookup convention. The portal client supplies only the execution ID. C2 checks RIS/PACS availability and audits the study read. An unavailable integration or failed upstream retrieval yields empty; other failures propagate. The existing `IIntegrationManagementService.getStudy` retains `WRITE_REPORTS`. |

**Verification coverage.** Trace D69–D72 and #274 against the two contracts and the list/detail states, including denial when either the role or permission is missing, empty history, report pending, foreign or unperformed selection, and RIS/PACS failure. Unit and integration test design remains with Testing.

### UC05 · Follow-ups and clinical guidelines (C6 1.3.0)

**Client.** The **My Follow-ups** screen loads `getMyFollowUps(requester)` and displays **Test type** and **Recurrence interval (months)** for each order. Selecting a follow-up shows its **Due date** and **Status** rows, displayed as **Booked** or **Pending**, and loads **Clinical guidelines** through the selected order's test-type ID. Clear the previous selection's details and guideline text when changing rows. Keep the selected schedule visible when only the guideline lookup fails. Back returns to the portal menu. Reuse the portal access-denied handling.

| Result | Display |
|---|---|
| Empty follow-up list | No follow-ups. |
| Selected order with no open needs | No open scheduling needs. |
| Known type with absent or blank guidelines | No clinical guidelines are available for this test type. |
| Blank or unknown test-type ID on guideline lookup | Test type unavailable. |

**C6 service.** Both operations require an authenticated requester with the `PATIENT` role and `USE_PATIENT_PORTAL` (#186 §6). Check role membership and permission through C1 before reading data and audit a failed check as `ACCESS_DENIED`. The list resolves the linked patient from `requester` using C1, calls the C4 read contract and maps results to C6 views with the C2 test-type name. It retains follow-up orders with zero open needs and records `FOLLOW_UPS_ACCESSED` for the linked patient even when the list is empty. The guideline read calls the audited C2 operation with `requester` and `testTypeId`. This read can run without a linked patient or follow-up. Neither operation accepts a patient ID from the client.

| Owner | Proposed dependency contract for D-036 owner review |
|---|---|
| C4 · `IPatientFollowUpReadService` | `getOpenFollowUpSchedules(requester) : List<OpenFollowUpSchedule>` requires the `PATIENT` role and `USE_PATIENT_PORTAL`, audits denials, and resolves the linked patient from the requester. Each result combines an own `FollowUpOrder` and its qualifying `SchedulingNeed` list, which may be empty. Determine today once using the C4 clock. Include only `PENDING` and `BOOKED` with due date on or after today, and `PENDING` with due date before today. An overdue `BOOKED` need is excluded. If #301 introduces `CANCELLED`, it is excluded at every date. No appointment read is required. |
| C2 · `IClinicalGuidelineReadService` (#300) | `getClinicalGuidelines(requester, testTypeId) : Optional<String>` requires the `PATIENT` role and `USE_PATIENT_PORTAL` and audits denials. C2 records `GUIDELINES_ACCESSED` once before returning any result for a known type, including an empty result for a type without guidelines. Blank IDs and unknown types produce validation errors. C2 stores the optional guideline text per test type. Existing shared catalogue responses, including `getTestType`, omit guideline text. UC17 administrators read and edit the field through the catalogue editor's configuration-only path, gated by `CONFIGURE_SYSTEM`. The C2 owner defines that editor contract in #300 and preserves the stored guideline when existing operations update other catalogue fields. |

**Verification coverage.** Trace D69, D70, D73 and D74 against #277 and #300. Check the design paths for denial when either the role or permission is missing, for omission of guidelines from shared catalogue responses, for auditing each dedicated read of a known type, for authorized admin editing, and for no follow-ups, orders without open needs, needs due today, overdue pending and overdue booked needs, known types without guidelines and missing test types. Unit and integration test design remains with Testing.

### Iteration 8 status

- **In progress:** nothing.
- **Next step:** Review the proposed dependency contracts in the UC03 and UC05 sections of [PR #317](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/317) with the C2, C4 and C7 owners. Sync #186 §6 after the signatures are approved.
- **External dependencies:** D-036 patch issues and owner approvals for C7 patient reads and C4 follow-up reads, plus C2 owner approval for #300 and a tracking decision for the UC03 imaging contract.
- **Last update:** 30/11/2026, Marcos Loro.
