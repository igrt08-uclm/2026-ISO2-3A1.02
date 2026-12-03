# Test design · UC12 – Server (C3 v1.1.0) · #282 – Discharge a patient

Designed by Testing following lesson T.04 (Testing Management): parameters of each method, equivalence classes,
boundary values and error guessing, combination of the values, and planned white-box coverage. Every expected result
and text comes strictly from the approved specification and issues (`AGENTS.md`, *Cross-agent handoff* #3); anything
not decided by Design is listed in section 5 and not asserted.

**Sources:**
- `#280` (*UC12 – Manage patient demographic data (discharge) (C3 v1.1.0)*, agreed requirements 30/11/2026) and `#282` (*UC12 – Server (C3 v1.1.0)*).
- `doc/plans/C3-design.md` (Q1–Q7 lines 22–59, contracts lines 105–114, domain rules, validations, audit & user-facing texts lines 121–149).
- `doc/plans/UC12-discharge-server.md` (implementation plan and Q1–Q12).
- `doc/design/common/C3-common.puml` (lines 33, 43–50) and `doc/design/C3-server-design.puml` (lines 38, 76–78, 86–92, 100–107).
- `doc/plans/C4-patch-1.1.3.md` (contract `IClinicalOrderService.cancelPendingNeedsOfPatient`, lines 14–15, 23–24, 37–44).
- `doc/plans/C5-patch-1.2.2.md` (contracts `IAppointmentService.cancelAppointmentsOfPatient` and `restorePatientCancellation` and entity `PatientCancellation`, lines 14–19, 28–30, 38–42).
- `DECISIONS.md` (D-022, D-023, D-024, D-030, D-033, D-036).

**Code under test (`server-c3-patients` 1.1.0 and `common`):** `PatientService.dischargePatient(String requester, String patientId)` and `DischargeResult`.
**JUnit 6 test classes:** `PatientServiceTest` (`@Nested class DischargeTests`) and `DischargeResultTest`.

**Test data (precondition of every case).** Fresh in-memory `InMemoryPatientRepository`, a recording `IAuditRecorder`
(capturing `(author, action, resource)` in order), fake `IAppointmentService` (C5) and fake `IClinicalOrderService`
(C4) that record calls in a shared invocation log and can return configured results or throw `ValidationException` /
`AccessDeniedException`, and the existing `FakeRoleManagementService` with the users and permissions below (reusing the
users from `UC12-server-test-design.md`, C3 1.0.1 and C3 1.0.2):

| User | Active | Permissions |
|---|---|---|
| `lmartin` | yes | `MANAGE_PATIENTS` (Admissions staff) |
| `admin` | yes | `MANAGE_ROLES`, `CONFIGURE_SYSTEM`, `CONFIGURE_INTEGRATIONS` |
| `rlopez` | yes | `ORDER_PROCEDURES` only |
| `cruiz` | yes | `MANAGE_APPOINTMENTS` only |
| `execution-user` | yes | `RECORD_EXECUTIONS` only |
| `report-user` | yes | `WRITE_REPORTS` only |
| `jfernandez` | yes | none (patient account) |
| `pnavarro` | **no** | `MANAGE_PATIENTS` (inactive account) |
| `nobody` | — (does not exist) | — |

Unless a case says otherwise, `PatientService` is built with the 5-argument constructor, starts with `loadSeedData()`
(`P-0001` Lucía Ejemplo Prueba `HC-0000001`, `P-0002` Mario Demo Simulado `HC-0000002`, `P-0003` Elena Muestra Ficticia
`HC-0000003`, all `active = true`), the audit recorder is cleared after `loadSeedData()`, and the C5/C4 fakes return
empty results by default (`PatientCancellation` with empty lists and empty `List<SchedulingNeed>`).

---

## 1. Parameters and testing values

| Method | Parameter | Equivalence classes | Testing values |
|---|---|---|---|
| `dischargePatient` | `requester` | Active user with `MANAGE_PATIENTS` | `lmartin` |
| | | Active user without `MANAGE_PATIENTS` | `admin`, `rlopez` (`ORDER_PROCEDURES`), `cruiz` (`MANAGE_APPOINTMENTS`), `execution-user` (`RECORD_EXECUTIONS`), `report-user` (`WRITE_REPORTS`), `jfernandez` (patient) |
| | | Inactive user with `MANAGE_PATIENTS` | `pnavarro` (Limit Val.: has the required permission, only inactive) |
| | | Unknown user | `nobody` |
| | | Conjeture (EG) | `null`; denied user followed by an allowed user; denied user with invalid/unknown/inactive `patientId` |
| `dischargePatient` | `patientId` | Existing active patient | `"P-0001"` |
| | | Existing inactive (already discharged) patient | `"P-0001"` pre-stored with `active = false`; `"P-0001"` discharged twice in a row (EG) |
| | | Unknown patient id | `"P-9999"`; `"p-0001"` (EG: lowercase case-sensitivity) |
| | | Blank | `null`, `""` (Limit Val.), `"   "`, `"\t"` (Limit Val.) |
| `dischargePatient` | C5 `cancelAppointmentsOfPatient` outcome | Succeeds with 0 appointments and 0 waitlist entries | empty `PatientCancellation("P-0001", [], [])` (Limit Val.: 0 items) |
| | | Succeeds with 1 item per list | 1 appointment `APT-0001`, 1 waitlist entry `WL-0001` (Limit Val.: single id, no comma) |
| | | Succeeds with multiple items | 2 appointments (`APT-0001`, `APT-0002`), 2 waitlist entries (`WL-0001`, `WL-0002`) |
| | | Succeeds with only one non-empty list | appointments only (0 waitlist); waitlist only (0 appointments) |
| | | Fails with `ValidationException` | throws `ValidationException("C5 failure reason")` |
| | | Fails with `AccessDeniedException` | throws `AccessDeniedException("lmartin")` |
| `dischargePatient` | C4 `cancelPendingNeedsOfPatient` outcome | Succeeds with 0 needs | `[]` (Limit Val.: 0 items) |
| | | Succeeds with 1 need | `[NEED-0001]` (Limit Val.: single id, no comma) |
| | | Succeeds with multiple needs | `[NEED-0001, NEED-0002]` |
| | | Fails with `ValidationException` | throws `ValidationException("C4 failure reason")` (EG: rollback after non-empty C5 result) |
| | | Fails with `AccessDeniedException` | throws `AccessDeniedException("lmartin")` (EG: rollback after non-empty C5 result) |
| `DischargeResult` | `patient`, `cancelledAppointmentIds`, `removedWaitlistEntryIds`, `cancelledNeedIds` | Discharged `Patient` + non-empty lists / empty lists | `P-0001` (`active = false`) with `["APT-0001"]`, `["WL-0001"]`, `["NEED-0001"]`, and with `[]`, `[]`, `[]` (Limit Val.) |

**Outputs and side effects (`C3-design.md:23-25, 37-50, 99, 124-135`):**
- Normal return: `DischargeResult` carrying the deactivated `Patient` (`active = false`, all other fields unchanged) and the lists of cancelled appointment ids, removed waitlist entry ids and cancelled scheduling need ids (each possibly empty).
- Exceptions:
  - `AccessDeniedException` when requester lacks `MANAGE_PATIENTS` (checked first), with 1 audit entry recorded (exact action/resource pending §5 #1; `null` author pending §5 #10).
  - `ValidationException` with a single error message for blank `patientId`, unknown `patientId`, already discharged patient, or C5/C4 failure (wrapped with the exact prefix of `C3-design.md:131`).
- Side effects on success (strict order: C5 cancel → C4 cancel → save patient with `active = false` → audit):
  - `APPOINTMENT_CANCELLED` (`"APPOINTMENTS:" + ids`), only if `cancelledAppointmentIds` is non-empty.
  - `WAITLIST_REMOVED` (`"WAITLIST:" + ids`), only if `removedWaitlistEntryIds` is non-empty.
  - `SCHEDULING_NEED_CANCELLED` (`"NEEDS:" + ids`), only if `cancelledNeedIds` is non-empty.
  - `PATIENT_DISCHARGED` (`"PATIENT:" + patientId`), always.
- Side effects on C4 failure: C5 `restorePatientCancellation(requester, cancellation)` is called with the `PatientCancellation` returned by C5 in step 1; patient stays `active = true`; no audit entries are written.

---

## 2. Combination of the values

- **Strategy:** `dischargePatient` combines five dimensions: `requester` (4 equivalence classes), `patientId` (4 equivalence classes), C5 outcome (4 behavioural classes: empty, non-empty, `ValidationException`, `AccessDeniedException`), C4 outcome (4 behavioural classes: empty, non-empty, `ValidationException`, `AccessDeniedException`), and the presence/absence of each of the 3 cancellation lists (appointments, waitlist, needs) for selective audit emission.
- **Each-use & targeted pairwise:**
  - Permission and input/state guards are isolated with **each use** against valid values (`TC12D-01`–`TC12D-23`), with one case per distinct input, plus targeted **error-guessing combinations** for guard precedence (permission before `null`, `""`, unknown, and already-inactive `patientId` in `TC12D-11`–`TC12D-14`, denial before allowed call in `TC12D-15`, repeated discharge in `TC12D-23`).
  - Selective audit emission uses **each-use / single-list and boundary combinations** (`TC12D-24`, `TC12D-26`–`TC12D-30`): all 3 non-empty with multiple ids, all 3 non-empty with 1 id each, all 3 empty, appointments+needs without waitlist, waitlist only, needs only. Full 2³ = 8 combinations of empty/non-empty lists are unnecessary because each `if (!ids.isEmpty())` audit guard is independent.
  - Failure & rollback combinations cover both exception types (`ValidationException` and `AccessDeniedException`) at both failure points (C5 in `TC12D-32`–`TC12D-33`, C4 after non-empty C5 in `TC12D-34`–`TC12D-35`) — a full **2 × 2 pairwise** matrix of `{C5, C4} × {ValidationException, AccessDeniedException}`.
- **Theoretical maximum number of test cases:**
  - Over the raw input domain (`String × String` plus unbounded lists of appointments, waitlist entries and needs), the theoretical maximum is **unbounded (infinite)**.
  - Over the equivalence classes of section 1 (`requester` 4 × `patientId` 4 × C5 outcome 6 × C4 outcome 5 = **480** combinations; or factoring the 3 independent empty/non-empty lists as 2³ = 8 instead of C5/C4 success variants: 4 × 4 × (8 + 2 C5 failures + 2 C4 failures) = **192** combinations).
  - **Each-use minimum:** 6 cases (the largest number of classes in one parameter, C5 outcome), expanded to **37 cases** (`TC12D-01`–`TC12D-37`, one case per input) to cover every unauthorized actor kind, every boundary value, strict execution order, the 2 × 2 failure/rollback matrix, invariants, and `DischargeResult`.

---

## 3. Planned coverage (white box, derived from specification)

Derived from the designed flow of `PatientService.dischargePatient` (`C3-design.md:35-50, 123-135`, `C3-server-design.puml:100-107`). T = true, F = false.

| Decision / branch (planned) | T / F vectors and mapped cases |
|---|---|
| `!hasPermission(requester, MANAGE_PATIENTS)` | T: `TC12D-02`–`TC12D-14`, `TC12D-15` (1st call); F: `TC12D-01`, `TC12D-15` (2nd call), `TC12D-16`–`TC12D-35`. (1 condition: decision = MC/DC.) |
| `patientId == null \|\| patientId.isBlank()` | (T, –): `TC12D-16` (`null`); (F, T): `TC12D-17` (`""`), `TC12D-18` (`"   "`), `TC12D-19` (`"\t"`); (F, F): `TC12D-20`–`TC12D-35`. (MC/DC: 3 = n + 1 cases.) |
| `patient == null` (not found) | T: `TC12D-20` (`"P-9999"`), `TC12D-21` (`"p-0001"`); F: `TC12D-01`, `TC12D-22`–`TC12D-35`. |
| `!patient.isActive()` (already discharged) | T: `TC12D-22`, `TC12D-23` (2nd call); F: `TC12D-01`, `TC12D-23` (1st call), `TC12D-24`–`TC12D-35`. |
| Catch `ValidationException \| AccessDeniedException` on C5 `cancelAppointmentsOfPatient` | Normal: `TC12D-01`, `TC12D-24`–`TC12D-31`, `TC12D-34`–`TC12D-35`; `ValidationException`: `TC12D-32`; `AccessDeniedException`: `TC12D-33`. |
| Catch `ValidationException \| AccessDeniedException` on C4 `cancelPendingNeedsOfPatient` (triggers C5 `restorePatientCancellation`) | Normal: `TC12D-01`, `TC12D-24`–`TC12D-31`; `ValidationException`: `TC12D-34`; `AccessDeniedException`: `TC12D-35`. |
| `!cancelledAppointmentIds.isEmpty()` | T: `TC12D-24`, `TC12D-26`, `TC12D-28`; F: `TC12D-27`, `TC12D-29`, `TC12D-30`. |
| `!removedWaitlistEntryIds.isEmpty()` | T: `TC12D-24`, `TC12D-26`, `TC12D-29`; F: `TC12D-27`, `TC12D-28`, `TC12D-30`. |
| `!cancelledNeedIds.isEmpty()` | T: `TC12D-24`, `TC12D-26`, `TC12D-28`, `TC12D-30`; F: `TC12D-27`, `TC12D-29`. |
| `DischargeResult` getters | `TC12D-36`, `TC12D-37` (no contractual branching; null-safety open in §5 #8). |

---

## 4. Test cases

All cases of `PatientService.dischargePatient` belong to `PatientServiceTest` inside `@Nested class DischargeTests`. `TC12D-36` and `TC12D-37` belong to `DischargeResultTest`.

### 4.1 Permission (Security, Functional suitability)

| ID | Input | Preconditions | Expected result (with source) | Postconditions | JUnit test |
|---|---|---|---|---|---|
| TC12D-01 | `dischargePatient("lmartin", "P-0001")` | EC valid: `lmartin` active with `MANAGE_PATIENTS`; `P-0001` active; C5 and C4 return empty lists | Returns `DischargeResult` with `P-0001` (`active = false`) and empty lists (`C3-design.md:23-25, 52, 99, 124, 133-135`; `#280`; `#282`) | `P-0001` stored with `active = false`; 1 audit entry `("lmartin", "PATIENT_DISCHARGED", "PATIENT:P-0001")` | `PatientServiceTest.DischargeTests.admissionsStaffCanDischargePatient` |
| TC12D-02 | `dischargePatient("admin", "P-0001")` | EC invalid: `admin` active with `MANAGE_ROLES`, `CONFIGURE_SYSTEM`, `CONFIGURE_INTEGRATIONS` (no `MANAGE_PATIENTS`); `P-0001` active | Throws `AccessDeniedException` (`C3-design.md:52, 124`; `#280`; `#282`) | 1 denial audit entry recorded for `"admin"` (action/resource pending §5 #1); C5 and C4 not called; `P-0001` stays `active = true` | `PatientServiceTest.DischargeTests.administratorIsDenied` |
| TC12D-03 | `dischargePatient("rlopez", "P-0001")` | EC invalid: `rlopez` active with only `ORDER_PROCEDURES`; `P-0001` active | Throws `AccessDeniedException` (`C3-design.md:52, 124`; `#280`; `#282`) | 1 denial audit entry recorded for `"rlopez"` (action/resource pending §5 #1); C5 and C4 not called; `P-0001` stays `active = true` | `PatientServiceTest.DischargeTests.physicianWithOrderProceduresOnlyIsDenied` |
| TC12D-04 | `dischargePatient("cruiz", "P-0001")` | EC invalid: `cruiz` active with only `MANAGE_APPOINTMENTS`; `P-0001` active | Throws `AccessDeniedException` (`C3-design.md:52, 124`; `#280`; `#282`) | 1 denial audit entry recorded for `"cruiz"` (action/resource pending §5 #1); C5 and C4 not called; `P-0001` stays `active = true` | `PatientServiceTest.DischargeTests.userWithManageAppointmentsOnlyIsDenied` |
| TC12D-05 | `dischargePatient("execution-user", "P-0001")` | EC invalid: `execution-user` active with only `RECORD_EXECUTIONS`; `P-0001` active | Throws `AccessDeniedException` (`C3-design.md:52, 124`; `#280`; `#282`) | 1 denial audit entry recorded for `"execution-user"` (action/resource pending §5 #1); C5 and C4 not called; `P-0001` stays `active = true` | `PatientServiceTest.DischargeTests.userWithRecordExecutionsOnlyIsDenied` |
| TC12D-06 | `dischargePatient("report-user", "P-0001")` | EC invalid: `report-user` active with only `WRITE_REPORTS`; `P-0001` active | Throws `AccessDeniedException` (`C3-design.md:52, 124`; `#280`; `#282`) | 1 denial audit entry recorded for `"report-user"` (action/resource pending §5 #1); C5 and C4 not called; `P-0001` stays `active = true` | `PatientServiceTest.DischargeTests.userWithWriteReportsOnlyIsDenied` |
| TC12D-07 | `dischargePatient("jfernandez", "P-0001")` | EC invalid: `jfernandez` active patient account (no `MANAGE_PATIENTS`); `P-0001` active | Throws `AccessDeniedException` (`C3-design.md:52, 124`; `#280`; `#282`) | 1 denial audit entry recorded for `"jfernandez"` (action/resource pending §5 #1); C5 and C4 not called; `P-0001` stays `active = true` | `PatientServiceTest.DischargeTests.patientUserIsDenied` |
| TC12D-08 | `dischargePatient("pnavarro", "P-0001")` | BV / EC invalid: `pnavarro` has `MANAGE_PATIENTS` but `active = false`; `P-0001` active | Throws `AccessDeniedException` (`C3-design.md:52, 124`; `#280`; `#282`) | 1 denial audit entry recorded for `"pnavarro"` (action/resource pending §5 #1); C5 and C4 not called; `P-0001` stays `active = true` | `PatientServiceTest.DischargeTests.inactiveUserWithManagePatientsIsDenied` |
| TC12D-09 | `dischargePatient("nobody", "P-0001")` | EC invalid: `nobody` does not exist in C1; `P-0001` active | Throws `AccessDeniedException` (`C3-design.md:52, 124`; `#280`; `#282`) | 1 denial audit entry recorded for `"nobody"` (action/resource pending §5 #1); C5 and C4 not called; `P-0001` stays `active = true` | `PatientServiceTest.DischargeTests.unknownUserIsDenied` |
| TC12D-10 | `dischargePatient(null, "P-0001")` | EG: `null` requester; `P-0001` active | Throws `AccessDeniedException` (no `NullPointerException`) (`C3-design.md:124`; `#282`) | 1 denial audit entry recorded (author pending §5 #10, action/resource pending §5 #1); C5 and C4 not called; `P-0001` stays `active = true` | `PatientServiceTest.DischargeTests.nullRequesterIsDenied` |
| TC12D-11 | `dischargePatient("admin", null)` | EG: `admin` lacks `MANAGE_PATIENTS`; `patientId` is `null` | Throws `AccessDeniedException`, never `ValidationException` — permission check runs before `null` id validation (`C3-design.md:124-126`; `#282`) | 1 denial audit entry recorded for `"admin"` (action/resource pending §5 #1); C5 and C4 not called; repository unchanged | `PatientServiceTest.DischargeTests.permissionComesBeforeNullPatientId` |
| TC12D-12 | `dischargePatient("admin", "")` | EG: `admin` lacks `MANAGE_PATIENTS`; `patientId` is `""` | Throws `AccessDeniedException`, never `ValidationException` — permission check runs before empty id validation (`C3-design.md:124-126`; `#282`) | 1 denial audit entry recorded for `"admin"` (action/resource pending §5 #1); C5 and C4 not called; repository unchanged | `PatientServiceTest.DischargeTests.permissionComesBeforeEmptyPatientId` |
| TC12D-13 | `dischargePatient("admin", "P-9999")` | EG: `admin` lacks `MANAGE_PATIENTS`; `"P-9999"` does not exist | Throws `AccessDeniedException`, never `ValidationException` — permission check runs before existence check (`C3-design.md:124-127`; `#282`) | 1 denial audit entry recorded for `"admin"` (action/resource pending §5 #1); C5 and C4 not called; repository unchanged | `PatientServiceTest.DischargeTests.permissionComesBeforeUnknownPatientId` |
| TC12D-14 | `dischargePatient("admin", "P-0001")` | EG: `admin` lacks `MANAGE_PATIENTS`; `"P-0001"` is pre-stored with `active = false` | Throws `AccessDeniedException`, never `ValidationException` — permission check runs before already-discharged check (`C3-design.md:124-128`; `#282`) | 1 denial audit entry recorded for `"admin"` (action/resource pending §5 #1); C5 and C4 not called; repository unchanged | `PatientServiceTest.DischargeTests.permissionComesBeforeAlreadyDischargedCheck` |
| TC12D-15 | `dischargePatient("admin", "P-0001")` then `dischargePatient("lmartin", "P-0001")` | EG: `P-0001` active; C5 and C4 return empty lists | 1st call throws `AccessDeniedException`; 2nd call succeeds and returns `DischargeResult` with `P-0001` (`active = false`) (`C3-design.md:124, 133-135`; `#280`) | `P-0001` is `active = false`; audit has 2 entries: denial for `"admin"` (action/resource pending §5 #1) followed by `("lmartin", "PATIENT_DISCHARGED", "PATIENT:P-0001")` | `PatientServiceTest.DischargeTests.denialDoesNotBlockSubsequentAuthorizedDischarge` |

### 4.2 Patient id validation and state checks (Functional suitability, Usability)

| ID | Input | Preconditions | Expected result (with source) | Postconditions | JUnit test |
|---|---|---|---|---|---|
| TC12D-16 | `dischargePatient("lmartin", null)` | EC invalid: `lmartin` has `MANAGE_PATIENTS`; seed patients active | Throws `ValidationException` with exact single error `["The patient is required"]` (`C3-design.md:125-126`) | C5 and C4 not called; audit log empty; all seed patients stay `active = true` | `PatientServiceTest.DischargeTests.nullPatientIdIsRejected` |
| TC12D-17 | `dischargePatient("lmartin", "")` | BV / EC invalid: `lmartin` has `MANAGE_PATIENTS`; seed patients active | Throws `ValidationException` with exact single error `["The patient is required"]` (`C3-design.md:125-126`) | C5 and C4 not called; audit log empty; all seed patients stay `active = true` | `PatientServiceTest.DischargeTests.emptyPatientIdIsRejected` |
| TC12D-18 | `dischargePatient("lmartin", "   ")` | BV / EC invalid: `lmartin` has `MANAGE_PATIENTS`; seed patients active | Throws `ValidationException` with exact single error `["The patient is required"]` (`C3-design.md:125-126`) | C5 and C4 not called; audit log empty; all seed patients stay `active = true` | `PatientServiceTest.DischargeTests.spacesOnlyPatientIdIsRejected` |
| TC12D-19 | `dischargePatient("lmartin", "\t")` | BV / EC invalid: `lmartin` has `MANAGE_PATIENTS`; seed patients active | Throws `ValidationException` with exact single error `["The patient is required"]` (`C3-design.md:125-126`) | C5 and C4 not called; audit log empty; all seed patients stay `active = true` | `PatientServiceTest.DischargeTests.tabOnlyPatientIdIsRejected` |
| TC12D-20 | `dischargePatient("lmartin", "P-9999")` | EC invalid: `lmartin` has `MANAGE_PATIENTS`; seed has `P-0001`–`P-0003` | Throws `ValidationException` with exact single error `["There is no patient with the id P-9999"]` (`C3-design.md:125, 127`; `#280`; `#282`) | C5 and C4 not called; audit log empty; all seed patients stay `active = true` | `PatientServiceTest.DischargeTests.unknownPatientIdIsRejected` |
| TC12D-21 | `dischargePatient("lmartin", "p-0001")` | EG: `lmartin` has `MANAGE_PATIENTS`; seed has uppercase `"P-0001"` | Throws `ValidationException` with exact single error `["There is no patient with the id p-0001"]` (`C3-design.md:125, 127`; `#280`; `#282`) | C5 and C4 not called; audit log empty; all seed patients stay `active = true` | `PatientServiceTest.DischargeTests.lowercasePatientIdIsRejectedAsUnknown` |
| TC12D-22 | `dischargePatient("lmartin", "P-0001")` | EC invalid: `lmartin` has `MANAGE_PATIENTS`; `P-0001` is pre-stored with `active = false` | Throws `ValidationException` with exact single error `["The patient P-0001 is already discharged"]` (`C3-design.md:125, 128`; `#280`) | C5 and C4 not called; audit log empty; `P-0001` stays `active = false` | `PatientServiceTest.DischargeTests.alreadyInactivePatientIsRejected` |
| TC12D-23 | `dischargePatient("lmartin", "P-0001")` called twice in a row | EG: `lmartin` has `MANAGE_PATIENTS`; `P-0001` initially `active = true`; audit and fake call logs cleared after 1st call | 1st call succeeds; 2nd call throws `ValidationException` with exact single error `["The patient P-0001 is already discharged"]` (`C3-design.md:125, 128`; `#280`) | On the 2nd call: C5 and C4 not called; no new audit entry written; `P-0001` stays `active = false` | `PatientServiceTest.DischargeTests.secondDischargeOfSamePatientIsRejected` |

### 4.3 Successful discharge: call order, result, audit entries and invariants (Functional suitability)

| ID | Input | Preconditions | Expected result (with source) | Postconditions | JUnit test |
|---|---|---|---|---|---|
| TC12D-24 | `dischargePatient("lmartin", "P-0001")` | EC valid: `P-0001` active; C5 returns `PatientCancellation` with `APT-0001`, `APT-0002` and `WL-0001`, `WL-0002`; C4 returns `NEED-0001`, `NEED-0002` | Returns `DischargeResult` with `patient` = `P-0001` (`active = false`), `cancelledAppointmentIds = ["APT-0001", "APT-0002"]`, `removedWaitlistEntryIds = ["WL-0001", "WL-0002"]`, `cancelledNeedIds = ["NEED-0001", "NEED-0002"]` (`C3-design.md:23-25, 99, 133-135`; `C3-common.puml:43-50`; `#280`) | `P-0001` stored with `active = false`; C5 `restorePatientCancellation` not called; audit has 4 entries by `"lmartin"` (relative order not asserted, §5 #6): `("lmartin", "APPOINTMENT_CANCELLED", "APPOINTMENTS:APT-0001,APT-0002")`, `("lmartin", "WAITLIST_REMOVED", "WAITLIST:WL-0001,WL-0002")`, `("lmartin", "SCHEDULING_NEED_CANCELLED", "NEEDS:NEED-0001,NEED-0002")`, `("lmartin", "PATIENT_DISCHARGED", "PATIENT:P-0001")` (`C3-design.md:45-50, 135`; `C3-server-design.puml:86-92`) | `PatientServiceTest.DischargeTests.fullDischargeCallsC5ThenC4DeactivatesAndAuditsAllEvents` |
| TC12D-25 | `dischargePatient("lmartin", "P-0001")` | BV / EG: instrumented C5, C4, repository and audit recorder record events in one shared timeline; C5 returns 1 appointment + 1 waitlist entry, C4 returns 1 need | Shared call log is strictly: 1) `C5.cancelAppointmentsOfPatient("lmartin", "P-0001")`, 2) `C4.cancelPendingNeedsOfPatient("lmartin", "P-0001")` (while `P-0001` is still `active = true` and audit log is still empty), 3) `repo.save(P-0001 with active = false)` (while audit log is still empty), 4) audit entries (`C3-design.md:37-44, 129-135`; `C3-server-design.puml:100-107`) | `P-0001` stored with `active = false`; all 4 audit entries present only after step 3 | `PatientServiceTest.DischargeTests.dischargeExecutesInStrictOrderC5ThenC4ThenDeactivateThenAudit` |
| TC12D-26 | `dischargePatient("lmartin", "P-0001")` | BV: C5 returns 1 appointment (`APT-0001`) and 1 waitlist entry (`WL-0001`); C4 returns 1 need (`NEED-0001`) | Returns `DischargeResult` with singleton lists `["APT-0001"]`, `["WL-0001"]`, `["NEED-0001"]` (`C3-design.md:23-25, 46-48, 99`) | Audit resources formatted without extra commas (relative order not asserted, §5 #6): `"APPOINTMENTS:APT-0001"`, `"WAITLIST:WL-0001"`, `"NEEDS:NEED-0001"`, `"PATIENT:P-0001"` (`C3-design.md:46-48`) | `PatientServiceTest.DischargeTests.singleItemIdsAreFormattedWithoutCommasInAudit` |
| TC12D-27 | `dischargePatient("lmartin", "P-0001")` | BV: `P-0001` active; C5 returns empty `PatientCancellation`; C4 returns `[]` | Returns `DischargeResult` with `P-0001` (`active = false`) and all three id lists empty (`C3-design.md:46-48, 99, 135`) | Both C5 and C4 were called in order; audit has **only** 1 entry: `("lmartin", "PATIENT_DISCHARGED", "PATIENT:P-0001")` (none of `APPOINTMENT_CANCELLED`, `WAITLIST_REMOVED`, `SCHEDULING_NEED_CANCELLED`) (`C3-design.md:46-48`) | `PatientServiceTest.DischargeTests.dischargeWithNothingToCancelAuditsOnlyPatientDischarged` |
| TC12D-28 | `dischargePatient("lmartin", "P-0001")` | EC valid: C5 returns `[APT-0001]` and `[]` waitlist; C4 returns `[NEED-0001]` | Returns `DischargeResult` with `["APT-0001"]`, `[]`, `["NEED-0001"]` (`C3-design.md:46-48, 99`) | Audit has `APPOINTMENT_CANCELLED` (`"APPOINTMENTS:APT-0001"`), `SCHEDULING_NEED_CANCELLED` (`"NEEDS:NEED-0001"`), `PATIENT_DISCHARGED` (`"PATIENT:P-0001"`), and **no** `WAITLIST_REMOVED` (`C3-design.md:46-48`) | `PatientServiceTest.DischargeTests.dischargeWithoutWaitlistEntriesOmitsWaitlistAudit` |
| TC12D-29 | `dischargePatient("lmartin", "P-0001")` | EC valid: C5 returns `[]` appointments and `[WL-0001]` waitlist; C4 returns `[]` | Returns `DischargeResult` with `[]`, `["WL-0001"]`, `[]` (`C3-design.md:46-48, 99`) | Audit has `WAITLIST_REMOVED` (`"WAITLIST:WL-0001"`) and `PATIENT_DISCHARGED` (`"PATIENT:P-0001"`), and **no** `APPOINTMENT_CANCELLED` or `SCHEDULING_NEED_CANCELLED` (`C3-design.md:46-48`) | `PatientServiceTest.DischargeTests.dischargeWithOnlyWaitlistEntriesAuditsWaitlistAndDischarge` |
| TC12D-30 | `dischargePatient("lmartin", "P-0001")` | EC valid: C5 returns empty `PatientCancellation`; C4 returns `[NEED-0001]` | Returns `DischargeResult` with `[]`, `[]`, `["NEED-0001"]` (`C3-design.md:46-48, 99`) | Audit has `SCHEDULING_NEED_CANCELLED` (`"NEEDS:NEED-0001"`) and `PATIENT_DISCHARGED` (`"PATIENT:P-0001"`), and **no** `APPOINTMENT_CANCELLED` or `WAITLIST_REMOVED` (`C3-design.md:46-48`) | `PatientServiceTest.DischargeTests.dischargeWithOnlyPendingNeedsAuditsNeedsAndDischarge` |
| TC12D-31 | `dischargePatient("lmartin", "P-0001")`, then `getPatient("lmartin", "P-0001")`, `searchPatients("lmartin", "")`, and `registerPatient("lmartin", validPatient)` | EC valid: seed `P-0001`–`P-0003` active; snapshot all fields of `P-0001`, `P-0002`, `P-0003` before discharge | `P-0001` is NOT deleted: readable by `getPatient` and returned by `searchPatients` with `active = false` and every other field (`patientId`, `identifier`, `nationalId`, `fullName`, `dateOfBirth`, `sex`, `address`, `phone`, `email`) identical (`C3-design.md:133-134`; `#280`; D-022; D-024) | `P-0002` and `P-0003` unchanged and `active = true`; `IRoleManagementService` receives no user-deactivation call (patient's `UserAccount` unchanged, `C3-design.md:133-134`, `#280`); next `registerPatient` assigns `P-0004` | `PatientServiceTest.DischargeTests.dischargePreservesRecordFieldsOtherPatientsPortalAccountAndIdCounter` |

### 4.4 Failure handling and rollback (Reliability, Functional suitability)

| ID | Input | Preconditions | Expected result (with source) | Postconditions | JUnit test |
|---|---|---|---|---|---|
| TC12D-32 | `dischargePatient("lmartin", "P-0001")` | EC invalid: `P-0001` active; C5 `cancelAppointmentsOfPatient` throws `ValidationException("C5 failure reason")` | Throws `ValidationException` with exact single error `["The patient P-0001 could not be discharged because their appointments could not be cancelled: C5 failure reason"]` (`C3-design.md:38, 129-132`; `#280`) | C4 `cancelPendingNeedsOfPatient` NOT called; C5 `restorePatientCancellation` NOT called (`C3-design.md:38`); `P-0001` stays `active = true`; audit log empty (`C3-design.md:44`) | `PatientServiceTest.DischargeTests.c5ValidationFailureAbortsWithoutCallingC4OrRestore` |
| TC12D-33 | `dischargePatient("lmartin", "P-0001")` | EC invalid: `P-0001` active; C5 `cancelAppointmentsOfPatient` throws `AccessDeniedException("lmartin")` | Caught and wrapped into `ValidationException` with a single error starting with `"The patient P-0001 could not be discharged because their appointments could not be cancelled: "` and containing `"lmartin"` (`C3-design.md:38, 129-132`; `#280`; see §5 #2) | C4 `cancelPendingNeedsOfPatient` NOT called; C5 `restorePatientCancellation` NOT called (`C3-design.md:38`); `P-0001` stays `active = true`; audit log empty (`C3-design.md:44`) | `PatientServiceTest.DischargeTests.c5AccessDeniedFailureAbortsWithoutCallingC4OrRestore` |
| TC12D-34 | `dischargePatient("lmartin", "P-0001")` | EC invalid / EG: `P-0001` active; C5 `cancelAppointmentsOfPatient` succeeds returning `cancellation` (`APT-0001`, `WL-0001`); C4 `cancelPendingNeedsOfPatient` throws `ValidationException("C4 failure reason")` | Throws `ValidationException` with exact single error `["The patient P-0001 could not be discharged because their appointments could not be cancelled: C4 failure reason"]` (`C3-design.md:39-44, 129-132`; `C3-server-design.puml:104-106`; `#280`) | C5 `restorePatientCancellation("lmartin", cancellation)` called once with the exact `PatientCancellation` returned by step 1 (`C3-design.md:40-41`); `P-0001` stays `active = true`; audit log empty (`C3-design.md:44`) | `PatientServiceTest.DischargeTests.c4ValidationFailureRestoresC5CancellationAndLeavesPatientActive` |
| TC12D-35 | `dischargePatient("lmartin", "P-0001")` | EC invalid / EG: `P-0001` active; C5 `cancelAppointmentsOfPatient` succeeds returning `cancellation` (`APT-0001`, `WL-0001`); C4 `cancelPendingNeedsOfPatient` throws `AccessDeniedException("lmartin")` | Caught and wrapped into `ValidationException` with a single error starting with `"The patient P-0001 could not be discharged because their appointments could not be cancelled: "` and containing `"lmartin"` (`C3-design.md:39-44, 129-132`; `C3-server-design.puml:104-106`; `#280`; see §5 #2) | C5 `restorePatientCancellation("lmartin", cancellation)` called once with the exact `PatientCancellation` returned by step 1 (`C3-design.md:40-41`); `P-0001` stays `active = true`; audit log empty (`C3-design.md:44`) | `PatientServiceTest.DischargeTests.c4AccessDeniedFailureRestoresC5CancellationAndLeavesPatientActive` |

### 4.5 Domain class `DischargeResult` (coverage of `common`, D-033)

| ID | Input | Preconditions | Expected result (with source) | Postconditions | JUnit test |
|---|---|---|---|---|---|
| TC12D-36 | Construct `DischargeResult` with `P-0001` (`active = false`) and non-empty id lists `["APT-0001"]`, `["WL-0001"]`, `["NEED-0001"]` | EC valid: `DischargeResult` entity in `common` | `getPatient()`, `getCancelledAppointmentIds()`, `getRemovedWaitlistEntryIds()` and `getCancelledNeedIds()` return `P-0001` and the three non-empty lists (`C3-design.md:23-25, 99`; `C3-common.puml:43-50`) | None (value object, not persisted; see §5 #8) | `DischargeResultTest.gettersReturnGivenPatientAndNonEmptyIdLists` |
| TC12D-37 | Construct `DischargeResult` with `P-0001` (`active = false`) and empty id lists `[]`, `[]`, `[]` | BV: `DischargeResult` entity in `common` | `getPatient()`, `getCancelledAppointmentIds()`, `getRemovedWaitlistEntryIds()` and `getCancelledNeedIds()` return `P-0001` and three empty lists (`C3-design.md:23-25, 99`; `C3-common.puml:43-50`) | None (value object, not persisted; see §5 #8) | `DischargeResultTest.gettersReturnGivenPatientAndEmptyIdLists` |

---

## 5. Open questions for Design (not asserted)

Questions 1–6, 8 and 10 asked to Design in issue #282 (02/12/2026); still unanswered.

1. **Audit action and resource on denied `dischargePatient` (discrepancy with existing C3 operations):**
   `C3-design.md:50` and `C3-design.md:124` specify `register(requester, "ACCESS_DENIED", "MANAGE_PATIENTS")`, whereas the existing `PatientService` operations (`searchPatients`, `getPatient`, `registerPatient`, `modifyPatient`) register `"PATIENT_ACCESS_DENIED"` with resource `"PATIENT:" + patientId` or `"patients"` (`PatientService.java:35-37`, `UC12-server-test-design.md:99, 213`). While unanswered, `TC12D-02`–`TC12D-15` assert `AccessDeniedException` and that 1 audit entry was recorded without fixing the action or resource constant (`AGENTS.md`, *Cross-agent handoff* #3).
2. **Exact formatting of `reason` when wrapping C5/C4 exceptions (`C3-design.md:129-132`):**
   `C3-design.md:131` specifies `"The patient " + patientId + " could not be discharged because their appointments could not be cancelled: " + reason`, but does not specify how `reason` is extracted when C5/C4 throws:
   - a `ValidationException` with multiple error messages (`String.join("; ", e.getErrors())`, `e.getErrors().get(0)`, or `e.getMessage()`), or
   - an `AccessDeniedException` (`e.getMessage()` vs a fixed text).
   Multi-error formatting and the exact `AccessDeniedException` suffix are not asserted (`TC12D-33` and `TC12D-35` assert only the designed prefix and cause keyword, per `AGENTS.md` *Cross-agent handoff* #3).
3. **Leading/trailing whitespace in `patientId`:**
   `C3-design.md:126-127` does not state whether a non-blank `patientId` with surrounding spaces (e.g. `" P-0001 "`) is trimmed before lookup or rejected as not found (existing `getPatient` and `modifyPatient` do not trim). Not asserted.
4. **Calling `restorePatientCancellation` when C5 returned an empty `PatientCancellation` and C4 fails:**
   `C3-design.md:40` says C3 calls `restorePatientCancellation` with the result of step 1 if step 2 fails, without stating whether it is still invoked (a no-op in C5, `C5-patch-1.2.2.md:452`) or skipped when `cancelledAppointments` and `removedEntries` are both empty. Not asserted.
5. **Failure of `restorePatientCancellation` during rollback:**
   `C3-design.md:40-41, 129-132` does not specify what exception or message `dischargePatient` produces if `restorePatientCancellation` itself throws `ValidationException` or `AccessDeniedException` while rolling back a failed C4 call. Not asserted.
6. **Relative order of the audit entries on a successful discharge:**
   `C3-design.md:46-48` and `C3-server-design.puml:89-91` list `APPOINTMENT_CANCELLED`, `WAITLIST_REMOVED`, `SCHEDULING_NEED_CANCELLED`, and `PATIENT_DISCHARGED`, and state all are written after step 3, without explicitly stating whether the exact relative order among the three cancellation entries is contractual. While unanswered, `TC12D-24`–`TC12D-30` assert the exact set/count of expected audit entries without asserting their relative order.
8. **`DischargeResult` defensive copying, unmodifiability, `null` lists, and `equals`/`hashCode`:**
   `C3-design.md:99` and `C3-common.puml:43-50` define the four attributes of `DischargeResult` without specifying defensive copying, unmodifiable lists, handling of `null` arguments, or `equals`/`hashCode`. Not asserted.
9. **Cross-component permission alignment (`MANAGE_PATIENTS` vs `MANAGE_APPOINTMENTS`):**
   **Decided by Design (Denis, PR #335, 02/12/2026): confirmed as implemented, out of scope, not tested.** As raised in `C5-patch-1.2.2.md` Q2 (`lines 43-47`), C3/C4/C5 discharge operations require `MANAGE_PATIENTS` (`C3-design.md:52-53`), while C5's internal calls to C4 `markSchedulingNeedPending` / `markSchedulingNeedBooked` require `ORDER_PROCEDURES` or `MANAGE_APPOINTMENTS`.
10. **Audit author when `requester` is `null`:**
    `C3-design.md:124` writes `register(requester, "ACCESS_DENIED", "MANAGE_PATIENTS")` without explicitly addressing `requester == null`. While unanswered, `TC12D-10` asserts that 1 denial audit entry was recorded without fixing the author value.

### Resolved questions (Implementation, Javier)

7. **Constructors of `PatientService` and `null` C5/C4 dependencies:**
   Resolved in `doc/plans/UC12-discharge-server.md` (Q3): existing 2-argument and 3-argument constructors are kept for backward compatibility (throwing `IllegalStateException` if `dischargePatient` is called), and 4-argument and 5-argument constructors accept `IAppointmentService` and `IClinicalOrderService`. `DischargeTests` uses the 5-argument constructor.
