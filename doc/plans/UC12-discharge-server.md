# Plan – UC12 – Server (C3 v1.1.0) (#282)

> Plan for sub-issue #282 *UC12 – Server (C3 v1.1.0)*, following [AGENTS.md](../../AGENTS.md) (D-025, D-034, D-047, D-048) and [TEMPLATE.md](TEMPLATE.md).

| | |
|---|---|
| **Sub-issue** | #282 *UC12 – Server (C3 v1.1.0)* · branch `feature/UC12-discharge-server` · `Refs #282` |
| **Use case** | #280 *UC12 – Manage patient demographic data (discharge) (C3 v1.1.0)* · FR12 · C3 `1.1.0` |
| **Specification** | #280, #282, #47 *C3. Patients* §6 (via [C3-context.md](C3-context.md) lines 20–25 and [C3-design.md](C3-design.md) lines 105–110), [AN-C2-C3-DECISIONS.md](../AN-C2-C3-DECISIONS.md) (D25, D26, D76–D80), [UC12-manage-patients-sequence.puml](../analysis/UC12-manage-patients-sequence.puml) (msgs 15–30), `DECISIONS.md` (D-011, D-014, D-022, D-023, D-024, D-030, D-032, D-033, D-034, D-036, D-047, D-048) |
| **Design** | [C3-server-design.puml](../design/C3-server-design.puml), [C3-common.puml](../design/common/C3-common.puml), [C3-design.md](C3-design.md) |
| **Plan approved by** | Javier Villanueva Crespo, 02/12/2026 |

---

## Questions and answers

All questions answered by Javier on 02/12/2026:

- **Q1 – Versions and `pom.xml` (rule 9)?**
  **A:** Raise `server-c3-patients` from `1.0.2` to `1.1.0-SNAPSHOT` (`pom.xml:44`, `server/c3-patients/pom.xml:15`) and `common` from `1.20.0-SNAPSHOT` to `1.21.0-SNAPSHOT` (`pom.xml:29`, `common/pom.xml:14`, provisional until Ignacio confirms it, because `1.20.0-SNAPSHOT` was already taken by #302 on `develop`) in a dedicated first step. Parent stays `0.7.0`.
- **Q2 – Modifying `Main.java` in `client/c1-access` (rule 9)?**
  **A:** Yes, wire `IAppointmentService` and `IClinicalOrderService` into `PatientService` in `client/c1-access/.../Main.java` in a separate step within #282 (same approach as #302 *Patch of C5 1.2.2*), rather than leaving `Main` calling the 2-argument constructor until #281 *UC12 – Client (C3 v1.1.0)*.
- **Q3 – `PatientService` constructors and breaking the initialization cycle in `Main.java`?**
  **A:** Option A: keep the existing 2-argument and 3-argument constructors (`PatientService.java:54-60,81-83`) passing `null, null` for the discharge dependencies so existing tests stay green (`PatientServiceTest.java:82,1059,1280,1300,1321,1338`, `PatientSeedDataTest.java:31`); if `dischargePatient` is called on an instance without them, throw `IllegalStateException` before calling C5/C4. Add 4-argument and 5-argument constructors with `private final IAppointmentService` and `private final IClinicalOrderService` (`C3-design.md:113`, `C3-server-design.puml:32-39`). Break the runtime cycle in `Main.java:73-81` using an `AtomicReference<IPatientService>` and a forwarding `IPatientService` delegate passed to `ClinicalOrderService` and `AppointmentService`, constructing `patientService` right after `appointmentService` and setting the reference in `public Main()`.
- **Q4 – `DischargeResult` in `common`?**
  **A:** Create `es.uclm.esi.iso2.common.patients.domain.DischargeResult` (`C3-common.puml:43-50`, `C3-design.md:99`) as an immutable `public class` (no setters, no `equals`/`hashCode`, matching `Patient.java:10-100` and `PatientCancellation.java:10-43`), with a 4-argument constructor `(Patient patient, List<String> cancelledAppointmentIds, List<String> removedWaitlistEntryIds, List<String> cancelledNeedIds)` copying each list defensively (`list == null ? List.of() : List.copyOf(list)`) and the four getters (`getPatient`, `getCancelledAppointmentIds`, `getRemovedWaitlistEntryIds`, `getCancelledNeedIds`).
- **Q5 – Audit event and target resource when permission is denied?**
  **A:** Discrepancy between `C3-design.md:50,124` (`"ACCESS_DENIED"`, `"MANAGE_PATIENTS"`) and `PatientService.java:35,176-181,230-232` (`"PATIENT_ACCESS_DENIED"`, `resourceOf(patientId)`). Reuse `checkPermission(requester, resourceOf(patientId))` (`"PATIENT_ACCESS_DENIED"` and `resourceOf(patientId)`) for consistency with `getPatient`, `registerPatient`, `modifyPatient`, #301 (`ORDER_ACCESS_DENIED`), and #302 (`APPOINTMENT_ACCESS_DENIED`), and keep the question open for Design (Denis and Marcos).
- **Q6 – Null/blank `patientId` validation and check order?**
  **A:** Follow `C3-design.md:125-128` after the permission check: (1) `patientId == null || patientId.isBlank()` → `ValidationException` `"The patient is required"`; (2) `existing(patientId)` → `"There is no patient with the id " + patientId`; (3) `!current.isActive()` → `"The patient " + patientId + " is already discharged"`. Add the null/blank check only in `dischargePatient`, without modifying `existing()`, `getPatient`, `modifyPatient`, and without calling `.strip()` on `patientId` (consistent with `existing()`, `ClinicalOrderService.java:210`, and `AppointmentService.java:399`).
- **Q7 – Wrapping C5/C4 errors and rollback failure (`restorePatientCancellation`)?**
  **A:** Catch `AccessDeniedException | ValidationException` from step 1 (C5) or step 2 (C4) and throw `ValidationException` with `"The patient " + patientId + " could not be discharged because their appointments could not be cancelled: " + reason`, using `e.getMessage() == null ? "" : e.getMessage()` as `reason` (`C3-design.md:129-132`). If step 2 (C4) fails and `appointmentService.restorePatientCancellation(requester, cancellation)` throws `AccessDeniedException | ValidationException`, attach the rollback exception via `thrown.addSuppressed(restoreEx)` and throw the design `ValidationException`.
- **Q8 – Audit on success and constants in `PatientService`?**
  **A:** Add constants after `ACCESS_DENIED` (`PatientService.java:35`) and `PATIENT` (`PatientService.java:37`). After `patients.save(discharged)` (`active = false`, keeping all other fields unchanged and leaving any linked `UserAccount` untouched per D79), register in order (`C3-design.md:46-49`, `C3-server-design.puml:89-91`): `APPOINTMENT_CANCELLED` (`"APPOINTMENTS:" + ids`), `WAITLIST_REMOVED` (`"WAITLIST:" + ids`), `SCHEDULING_NEED_CANCELLED` (`"NEEDS:" + ids`) — each only if its list is non-empty, ids joined with `","` — and always `PATIENT_DISCHARGED` (`"PATIENT:" + discharged.getPatientId()`).
- **Q9 – Javadoc scope (rule 18)?**
  **A:** Update the class Javadoc of `IPatientService.java:9-11` and `PatientService.java:18-25`, write full English Javadoc for `DischargeResult`, `IPatientService.dischargePatient`, and the new `PatientService` constructors (and private helpers), and keep `@Override` methods inheriting Javadoc from the interface.
- **Q10 – Updating `doc/plans/C3-context.md` and excluding `agents/` (rule 23)?**
  **A:** Update only the `#282` row, `Links`, and `Last update` in `doc/plans/C3-context.md` (`lines 11,38,42`) in the last step, leaving `#281` untouched and leaving `agents/components.md` / `agents/architecture.md` for a separate `docs/` pull request.
- **Q11 – Build checks without editing `src/test` (rule 17)?**
  **A:** Adding `dischargePatient` to `IPatientService` breaks compilation of five existing test doubles in other modules (`client/c3-patients`, `client/c4-orders` x2, `server/c4-orders`, `server/c5-appointments`). Do not touch any file under `src/test`; validate each step by compiling production across all modules and running tests of `common` and `server/c3-patients` with `-Djacoco.skip=true`, leaving full `mvn -B verify` for after Adam's commit.
- **Q12 – Contract baseline for `#47` *C3. Patients* §6?**
  **A:** `#47 §6` could not be fetched directly via `gh` due to sandbox permissions on the local CLI config; `C3-context.md:20-25`, `C3-design.md:105-110`, and `C3-common.puml:33` (approved by Denis on 30/11/2026) are taken as the active contract specification.

---

## Files

All paths are relative to the repository root.

| Module | Package / Location | File | Action | What | Step |
|---|---|---|---|---|---|
| root | — | `pom.xml` | change | managed `common` `1.21.0-SNAPSHOT` (line 29), `server-c3-patients` `1.1.0-SNAPSHOT` (line 44) **(rule 9, approved)** | 1 |
| `common` | — | `common/pom.xml` | change | version `1.21.0-SNAPSHOT` (line 14) **(rule 9, approved)** | 1 |
| `server/c3-patients` | — | `server/c3-patients/pom.xml` | change | version `1.1.0-SNAPSHOT` (line 15) **(rule 9, approved)** | 1 |
| docs | `doc/plans` | `doc/plans/UC12-discharge-server.md` | create | this plan | 1 |
| `common` | `es.uclm.esi.iso2.common.patients.domain` | `DischargeResult.java` | create | immutable discharge result class with 4 fields, null-safe `List.copyOf`, 4 getters, Javadoc | 2 |
| `common` | `es.uclm.esi.iso2.common.patients.contracts` | `IPatientService.java` | change | class Javadoc, import `DischargeResult`, `dischargePatient` contract + Javadoc | 3 |
| `server/c3-patients` | `es.uclm.esi.iso2.server.patients.service` | `PatientService.java` | change | class Javadoc, constants, fields, 4/5-arg constructors, `dischargePatient` and helpers | 3 |
| `client/c1-access` | `es.uclm.esi.iso2.client` | `Main.java` | change | `AtomicReference<IPatientService>` + delegator, `PatientService` 4-arg wiring, `Main()` constructor **(rule 9, approved)** | 4 |
| docs | `doc/plans` | `doc/plans/C3-context.md` | change | `#282` row, `Links`, `Last update` (rule 23) | 5 |

Unchanged:
- `doc/design/*` (`C3-common.puml` and `C3-server-design.puml` already match the target design).
- `agents/components.md` and `agents/architecture.md` (updated later in a `docs/` pull request, rule 23).
- `IPatientRepository`, `InMemoryPatientRepository`, `PatientSeedData`, `Patient`, `Sex`, `DuplicatePatientException`, and `searchPatients` / `getPatient` / `registerPatient` / `modifyPatient`.
- All files under `src/test` (owned by Adam, rule 17). Five test doubles implementing `IPatientService` will require stubs from Adam before the full reactor test build compiles (listed in *State for Adam*).

---

## How the pieces fit

```mermaid
flowchart TD
    M["Main (client/c1-access)"] -->|"wires via AtomicReference + IPatientService delegate"| PS["PatientService (C3 1.1.0)"]
    M -->|"passes IPatientService delegate"| C4["ClinicalOrderService (C4)"]
    M -->|"passes IPatientService delegate"| C5["AppointmentService (C5)"]
    PS -->|"1. checkPermission(MANAGE_PATIENTS)"| R["IRoleManagementService"]
    PS -->|"2. blank id / existing / active"| PR["IPatientRepository"]
    PS -->|"3. cancelAppointmentsOfPatient(requester, patientId)"| C5I["IAppointmentService (C5)"]
    PS -->|"4. cancelPendingNeedsOfPatient(requester, patientId)"| C4I["IClinicalOrderService (C4)"]
    PS -.->|"if step 4 fails: restorePatientCancellation"| C5I
    PS -->|"5. save(patient with active = false)"| PR
    PS -->|"6. APPOINTMENT_CANCELLED, WAITLIST_REMOVED, SCHEDULING_NEED_CANCELLED, PATIENT_DISCHARGED"| A["IAuditRecorder (C1)"]
    PS -->|"7. returns"| DR["DischargeResult (common)"]
```

---

## Checks

- **Check A (targeted tests — `common` and `server/c3-patients`):**
  `mvn -B -ntp verify -Djacoco.skip=true -pl common,server/c3-patients`
  Compiles `common` and `server/c3-patients` and runs all existing unit tests in both modules (skipping JaCoCo until Adam adds tests for `DischargeResult` and `dischargePatient`).
- **Check B (whole reactor production compile):**
  `mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true`
  Compiles main production code of every module (including `client/c1-access`) without compiling the five unadapted test fakes in other modules.
- **Check C (after Adam's test commit):**
  `mvn -B -ntp verify` (must be green with JaCoCo >= 80 % lines and >= 70 % branches per module, D-033) and `mvn -B -ntp -Pmaintenance clean verify` (rule 24, checking `target/cpd.xml`, `target/pmd.xml`, and `target/spotbugsXml.xml` in `common`, `server/c3-patients`, and `client/c1-access`).

---

## Steps

One step = one commit. Tick each step with its commit hash after running the check(s) and `git diff --check`. Do not commit or push until explicitly approved.

- [x] **1. Versions and plan (rule 9, approved by Javier).** (`9245882`)
  - `pom.xml`: line 29 (`common` managed dependency) `1.20.0-SNAPSHOT` → `1.21.0-SNAPSHOT`; line 44 (`server-c3-patients` managed dependency) `1.0.2` → `1.1.0-SNAPSHOT`.
  - `common/pom.xml` line 14: `<version>1.20.0-SNAPSHOT</version>` → `<version>1.21.0-SNAPSHOT</version>`.
  - `server/c3-patients/pom.xml` line 15: `<version>1.0.2</version>` → `<version>1.1.0-SNAPSHOT</version>`.
  - Keep parent version `0.7.0` and all other modules unchanged.
  - Create `doc/plans/UC12-discharge-server.md` (this file).
  - Module(s): root, `common`, `server/c3-patients`, `doc/plans`.
  - Checks: Check A (`mvn -B -ntp verify -Djacoco.skip=true -pl common,server/c3-patients`), then Check B (`mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true`).
  - Commit: `build(UC12): raise server-c3-patients to 1.1.0-SNAPSHOT and common to 1.21.0-SNAPSHOT (#282)`

- [x] **2. `common`: create `DischargeResult` domain entity.** (`37b6a5d`)
  - Create `common/src/main/java/es/uclm/esi/iso2/common/patients/domain/DischargeResult.java`:
    - `public class DischargeResult` with `private final` fields: `Patient patient`, `List<String> cancelledAppointmentIds`, `List<String> removedWaitlistEntryIds`, `List<String> cancelledNeedIds`.
    - Public 4-argument constructor guarding null lists (`list == null ? List.of() : List.copyOf(list)`).
    - Four public getters (`getPatient`, `getCancelledAppointmentIds`, `getRemovedWaitlistEntryIds`, `getCancelledNeedIds`).
    - Complete English Javadoc on class, constructor, and every getter (rule 18).
  - Module: `common`.
  - Checks: Check A, then Check B.
  - Commit: `feat(UC12): add DischargeResult domain entity (#282)`

- [x] **3. `common` & `server/c3-patients`: `IPatientService.dischargePatient` and `PatientService` implementation.** (`bfd6126`)
  - `common/src/main/java/es/uclm/esi/iso2/common/patients/contracts/IPatientService.java`:
    - Update class Javadoc (lines 9–11) to include discharging a patient (`MANAGE_PATIENTS`), cancelling scheduled appointments, waitlist entries and pending scheduling needs via C5 and C4, auditing the cancellations and the discharge, and never deleting records.
    - Import `es.uclm.esi.iso2.common.patients.domain.DischargeResult;` in alphabetical order (before line 4).
    - Add `DischargeResult dischargePatient(String requester, String patientId) throws AccessDeniedException, ValidationException;` after `modifyPatient` (line 59) with full English Javadoc (`@param`, `@return`, `@throws`).
  - `server/c3-patients/src/main/java/es/uclm/esi/iso2/server/patients/service/PatientService.java`:
    - Update class Javadoc (lines 18–25) to mention discharge (`UC12`), `MANAGE_PATIENTS`, all-or-nothing cancellations through C5 and C4, deactivation (`active = false`), and audit events.
    - Import `IAppointmentService`, `Appointment`, `PatientCancellation`, `WaitlistEntry`, `IClinicalOrderService`, `SchedulingNeed`, and `DischargeResult`.
    - Add audit action constants after `ACCESS_DENIED` (line 35): `APPOINTMENT_CANCELLED`, `WAITLIST_REMOVED`, `SCHEDULING_NEED_CANCELLED`, `PATIENT_DISCHARGED`; and resource prefixes after `PATIENT` (line 37): `APPOINTMENTS_RESOURCE = "APPOINTMENTS:"`, `WAITLIST_RESOURCE = "WAITLIST:"`, `NEEDS_RESOURCE = "NEEDS:"`.
    - Add `private final IAppointmentService appointmentService;` and `private final IClinicalOrderService clinicalOrderService;` fields after `auditRecorder` (line 44).
    - Add 5-argument constructor `(IPatientRepository, IRoleManagementService, IAuditRecorder, IAppointmentService, IClinicalOrderService)` and 4-argument constructor `(IRoleManagementService, IAuditRecorder, IAppointmentService, IClinicalOrderService)` with complete English Javadoc; delegate existing 3-argument constructor (lines 54–60) with `null, null` so existing tests compile unchanged.
    - Implement `@Override public DischargeResult dischargePatient(String requester, String patientId)` after `modifyPatient` (line 147) with small private helpers (`cancelAppointments`, `cancelPendingNeeds`, `restoreSilently`, `dischargeFailed`, `registerIfNotEmpty`):
      1. `checkPermission(requester, resourceOf(patientId));` (`PATIENT_ACCESS_DENIED`).
      2. If `patientId == null || patientId.isBlank()` → throw `ValidationException(List.of("The patient is required"))`.
      3. `Patient current = existing(patientId);` (`"There is no patient with the id " + patientId`).
      4. If `!current.isActive()` → throw `ValidationException(List.of("The patient " + patientId + " is already discharged"))`.
      5. If `appointmentService == null || clinicalOrderService == null` → throw `IllegalStateException("Appointment and clinical order services are required")`.
      6. Call `appointmentService.cancelAppointmentsOfPatient(requester, patientId)` (C5); on failure wrap in `ValidationException`.
      7. Call `clinicalOrderService.cancelPendingNeedsOfPatient(requester, patientId)` (C4); on failure call `restoreSilently(requester, cancellation, thrown)` (`restorePatientCancellation`, attaching any rollback exception with `addSuppressed`) and throw the wrapped `ValidationException`.
      8. Build `discharged` (`active = false`, all other fields preserved) and save via `patients.save(discharged)`.
      9. Extract `cancelledAppointmentIds`, `removedWaitlistEntryIds`, `cancelledNeedIds`, register non-empty lists (`APPOINTMENT_CANCELLED`, `WAITLIST_REMOVED`, `SCHEDULING_NEED_CANCELLED`) then `PATIENT_DISCHARGED` (`resourceOf(discharged.getPatientId())`), and return `new DischargeResult(...)`.
  - Module(s): `common`, `server/c3-patients`.
  - Checks: Check A (existing `PatientServiceTest` and `PatientSeedDataTest` pass), then Check B (all production modules compile).
  - Commit: `feat(UC12): implement patient discharge in IPatientService and PatientService (#282)`

- [x] **4. `client/c1-access`: wire `Main.java` breaking the circular initialization (rule 9, approved by Javier).** (`83ceb3b`)
  - `client/c1-access/src/main/java/es/uclm/esi/iso2/client/Main.java`:
    - Add imports for `AccessDeniedException`, `DuplicatePatientException`, `IPatientService`, `DischargeResult`, `Patient`, `ValidationException`, `List`, and `AtomicReference`.
    - Replace `patientService` at line 73 with `private final AtomicReference<IPatientService> patientServiceRef = new AtomicReference<>();` and a private `IPatientService` delegator (`patientServiceDelegate`) forwarding the 5 contract methods to `patientServiceRef.get()`.
    - Pass `patientServiceDelegate` to `clinicalOrderService` (line 75) and `appointmentService` (line 80).
    - Declare `private final PatientService patientService = new PatientService(roleManagementService, auditService, appointmentService, clinicalOrderService);` right after `appointmentService` (before `waitlistService` at line 82, so `waitlistService`, `dailyScheduleService`, `procedureExecutionService`, `diagnosticReportService`, `loadSeedData`, and `IU_ManagePatients` receive the real instance directly).
    - Add `public Main() { patientServiceRef.set(patientService); }` with English Javadoc.
  - Module: `client/c1-access`.
  - Checks: Check A (`common,server/c3-patients`), then Check B (all production modules compile, including `client/c1-access`).
  - Commit: `feat(UC12): wire C4 and C5 into PatientService in Main (#282)`

- [x] **5. Update `C3-context.md` and hand over to Adam (no push).** (`7eb6486`)
  - `doc/plans/C3-context.md`: update only line 11 (`Last update`), line 38 (`#282 UC12 – Server (C3 v1.1.0)` → `` `feature/UC12-discharge-server` `` | `implementation done; tests pending (Adam)`), and line 42 (`Links` append ` · plan [UC12-discharge-server.md](UC12-discharge-server.md)`). Do not change the `#281` row or any `agents/*.md` file (rule 23).
  - Update `doc/plans/UC12-discharge-server.md`: tick steps 1–4 with their commit hashes, fill *State for Adam* and *Status*.
  - Checks: Check A, Check B, and `git diff --check` (no trailing whitespace).
  - Commit: `docs(UC12): update C3 context and hand over #282 to Adam`

---

## State for Adam

- **Branch & status:** `feature/UC12-discharge-server` (local, not pushed). Production implementation for `DischargeResult`, `IPatientService.dischargePatient`, `PatientService`, and `Main` wiring is complete, and `doc/plans/C3-context.md` is updated; no files under `src/test` were touched by Implementation (rule 17).
- **Implementation commits:**
  - `9245882` — `build(UC12): raise server-c3-patients to 1.1.0-SNAPSHOT and common to 1.21.0-SNAPSHOT (#282)`
  - `37b6a5d` — `feat(UC12): add DischargeResult domain entity (#282)`
  - `bfd6126` — `feat(UC12): implement PatientService.dischargePatient and IPatientService contract (#282)`
  - `83ceb3b` — `feat(UC12): wire PatientService discharge dependencies in Main (#282)`
  - `7eb6486` — `docs(UC12): update C3-context for #282 (#282)`
- **Build results (current branch):**
  - Whole reactor production compile (`mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true`): **BUILD SUCCESS** across all modules (including `client/c1-access`).
  - Targeted tests (`mvn -B -ntp verify -Djacoco.skip=true -pl common,server/c3-patients`): **BUILD SUCCESS** — `common`: 92 tests run, 0 failures, 0 errors, 0 skipped; `server/c3-patients`: 165 tests run, 0 failures, 0 errors, 0 skipped.
- **Compilation blockers until Adam's commit:** Adding `dischargePatient` to `IPatientService` causes five existing test doubles in other modules to fail compilation until they add a stub for `DischargeResult dischargePatient(String requester, String patientId)`:
  1. `client/c3-patients/src/test/java/es/uclm/esi/iso2/client/patients/presentation/FakePatientService.java` (line 21)
  2. `client/c4-orders/src/test/java/es/uclm/esi/iso2/client/orders/presentation/FakePatientService.java` (line 18)
  3. `client/c4-orders/src/test/java/es/uclm/esi/iso2/client/orders/presentation/FollowUpPatientServiceFake.java` (line 18)
  4. `server/c4-orders/src/test/java/es/uclm/esi/iso2/server/orders/service/FakePatientService.java` (line 17)
  5. `server/c5-appointments/src/test/java/es/uclm/esi/iso2/server/appointments/service/TestDoubles.java` (line 178, `FakePatientService`)
  (The dynamic proxies in `server/c7-reports` keep compiling.)
- **How to construct `PatientService` in tests:**
  - Existing 2-arg and 3-arg constructors still exist (`PatientServiceTest` and `PatientSeedDataTest` continue passing unchanged); calling `dischargePatient` on them throws `IllegalStateException`.
  - New tests of `dischargePatient` must use the 5-argument constructor `PatientService(IPatientRepository, IRoleManagementService, IAuditRecorder, IAppointmentService, IClinicalOrderService)` (or the 4-argument convenience constructor) with test doubles for `IAppointmentService` and `IClinicalOrderService` that can both succeed (returning populated or empty `PatientCancellation` / `List<SchedulingNeed>`) and throw `ValidationException` or `AccessDeniedException` (including on `restorePatientCancellation` for the suppressed-exception case).
- **Fixed decisions for tests (Q3–Q8):**
  - Blank or `null` `patientId` fails with `"The patient is required"` after the permission check; whitespace around an existing id is not stripped (`existing(patientId)` uses exact lookup).
  - If C5 or C4 throws `AccessDeniedException | ValidationException`, `PatientService` wraps `e.getMessage()` (or `""` if `null`) into `"The patient " + patientId + " could not be discharged because their appointments could not be cancelled: " + reason`. If rollback `restorePatientCancellation` also throws, it is attached via `addSuppressed` on the thrown `ValidationException`.
  - Open question affecting audit assertions on denial (Q5): currently registers `PATIENT_ACCESS_DENIED` with `resourceOf(patientId)` (`"patients"` if `null`, `"PATIENT:" + patientId` otherwise), pending Design's confirmation against `C3-design.md:124` (`"ACCESS_DENIED"`, `"MANAGE_PATIENTS"`). Assert `AccessDeniedException` and the audit attempt without hardcoding the unconfirmed constant if still open (`AGENTS.md:187-188`).
- **After Adam's commit:** Run `mvn -B -ntp verify` (green, >= 80 % lines and >= 70 % branches per D-033) and `mvn -B -ntp -Pmaintenance clean verify` (rule 24) before opening the pull request (`Refs #282`).

---

## Cases to cover

Expected outcomes below come only from `#280`, `#282`, `C3-design.md:22-56,99,123-135`, `C3-server-design.puml:86-108`, and Q1–Q12 above; nothing else is assumed.

- **Permissions:**
  - Active user with `MANAGE_PATIENTS` is allowed.
  - Active user without `MANAGE_PATIENTS` (e.g., `ORDER_PROCEDURES`, `MANAGE_APPOINTMENTS`, `RECORD_EXECUTIONS`, `WRITE_REPORTS`, `USE_PATIENT_PORTAL`, or no permissions), inactive user even with `MANAGE_PATIENTS`, unknown user, and `null` requester → `AccessDeniedException`, audit entry recorded for the denial, no call to C5/C4, patient remains unchanged/active.
- **Validation & patient state (after permission check):**
  - `patientId` is `null`, `""`, and `"   "` → `ValidationException` with `"The patient is required"`, nothing saved or audited, C5/C4 not called.
  - Unknown `patientId` (and `" P-0001 "` with surrounding spaces) → `ValidationException` with `"There is no patient with the id " + patientId`, nothing saved or audited.
  - Already inactive (`active == false`) patient (including calling `dischargePatient` a second time on the same patient) → `ValidationException` with `"The patient " + patientId + " is already discharged"`, nothing saved or audited, C5/C4 not called.
  - `PatientService` built with 2-arg or 3-arg constructor (without C5/C4) on an active patient → `IllegalStateException`, patient remains active.
- **Happy paths & order of operations:**
  - Active patient with scheduled appointments, waitlist entries, and pending scheduling needs:
    - C5 `cancelAppointmentsOfPatient` is called before C4 `cancelPendingNeedsOfPatient`, both with `(requester, patientId)`.
    - Patient is saved with `active = false` and all other demographic fields (`patientId`, `identifier`, `nationalId`, `fullName`, `dateOfBirth`, `sex`, `address`, `phone`, `email`) preserved.
    - `DischargeResult` contains the deactivated `Patient` (`isActive() == false`) and the lists of cancelled appointment ids, removed waitlist entry ids, and cancelled scheduling need ids in order.
    - Audit log records, after deactivation and in order: `APPOINTMENT_CANCELLED` (`"APPOINTMENTS:id1,id2"`), `WAITLIST_REMOVED` (`"WAITLIST:id1,id2"`), `SCHEDULING_NEED_CANCELLED` (`"NEEDS:id1,id2"`), and `PATIENT_DISCHARGED` (`"PATIENT:" + patientId`).
    - Patient remains searchable (`searchPatients`) and readable (`getPatient`) with `active == false` (nothing deleted, D-022).
  - Active patient with empty cancellations (e.g., only `WAITLIST_REMOVED`, or all three lists empty):
    - Audit entries for empty lists are **not** written; `PATIENT_DISCHARGED` (`"PATIENT:" + patientId`) is always written.
    - `DischargeResult` returns empty lists.
- **C5/C4 failure & all-or-nothing rollback:**
  - C5 `cancelAppointmentsOfPatient` throws `ValidationException` or `AccessDeniedException`:
    - Throws `ValidationException` `"The patient " + patientId + " could not be discharged because their appointments could not be cancelled: " + reason`.
    - C4 `cancelPendingNeedsOfPatient` and C5 `restorePatientCancellation` are not called; patient stays `active = true`; no success audit entry written.
  - C5 succeeds and C4 `cancelPendingNeedsOfPatient` throws `ValidationException` or `AccessDeniedException`:
    - `appointmentService.restorePatientCancellation(requester, cancellation)` is called once with the `PatientCancellation` returned by step 1.
    - Throws `ValidationException` `"The patient " + patientId + " could not be discharged because their appointments could not be cancelled: " + reason`.
    - Patient stays `active = true`; no audit entry (`APPOINTMENT_CANCELLED`, `WAITLIST_REMOVED`, `SCHEDULING_NEED_CANCELLED`, `PATIENT_DISCHARGED`) is written.
  - C4 fails and `restorePatientCancellation` also throws `AccessDeniedException` or `ValidationException`:
    - Still throws `ValidationException` with the design message and the rollback failure attached in `getSuppressed()`; patient stays `active = true`; no success audit entry written.
- **`DischargeResult` (in `common`):**
  - 4-argument constructor stores `patient` and unmodifiable copies of the three id lists (mutating caller's lists does not mutate `DischargeResult`; getters reject modification); passing `null` for any list yields an empty unmodifiable list.

---

## Verification

- [ ] Every acceptance criterion of #282 and #280 is covered: active patient deactivated (`active = false`), scheduled appointments / waitlist / pending needs cancelled through C5 and C4 (all or nothing with rollback), non-existent / inactive / blank rejected with reason, unauthorized attempt rejected and audited, nothing deleted, existing read/modify behavior preserved.
- [ ] `server/c3-patients` depends only on `common` (D-032).
- [ ] `doc/plans/C3-context.md` updated only on `#282` lines (rule 23); no file under `agents/` or `src/test` touched by Implementation (rules 17 and 23).
- [ ] Check A and Check B green after implementation steps; full `mvn -B -ntp verify` (all modules, >= 80 % lines and >= 70 % branches, D-033) green after Adam's commit.
- [ ] `mvn -B -Pmaintenance clean verify` (rule 24) reports no new duplicated code (`target/cpd.xml`), PMD violations (`target/pmd.xml`), or SpotBugs findings (`target/spotbugsXml.xml`) in `common`, `server/c3-patients`, and `client/c1-access`.

---

## Status

- **In progress:** nothing.
- **Next step:** Waiting for Javier to adjust `client/c1-access/.../Main.java` (commit `83ceb3b` added 9 uncovered lines and dropped `client-c1-access` line coverage to 79.82 %, 2 lines below the 80 % threshold of D-033). Once Javier pushes that fix, pull, run full `mvn -B -ntp clean verify` and `mvn -B -ntp -Pmaintenance clean verify`, and push.
- **Testing status (Adam, 02/12/2026):**
  - Added test design `doc/testing/test-cases/UC12-discharge-server-test-design.md` (TC12D-01 to TC12D-37) and updated `doc/testing/test-cases/README.md`.
  - Added `dischargePatient` stubs to the 5 `IPatientService` test doubles in other modules (`client/c3-patients`, `client/c4-orders` ×2, `server/c4-orders`, `server/c5-appointments`).
  - Implemented 37 JUnit 6 tests: `DischargeResultTest` (TC12D-36..37, `common`: 94/94 green, `DischargeResult` 100 % lines) and `PatientServiceTest.DischargeTests` (TC12D-01..35, `server/c3-patients`: 200/200 green, `PatientService` 97.0 % lines / 96.7 % branches), with `FakeAppointmentService` and `FakeClinicalOrderService`.
  - `mvn -B -ntp -Pmaintenance verify -pl common,server/c3-patients,server/c4-orders,server/c5-appointments,client/c3-patients,client/c4-orders -am`: **BUILD SUCCESS** (0 failures, all coverage checks met).
  - Full reactor `mvn -B -ntp clean verify`: all tests pass across every module (0 failures), blocked only by `client-c1-access` JaCoCo line coverage (79.82 % < 80 %).
- **Open questions:** (1) Design (Denis and Marcos): confirm `PATIENT_ACCESS_DENIED` + `resourceOf(patientId)` vs `C3-design.md:124` (`ACCESS_DENIED` + `MANAGE_PATIENTS`), target resource when `patientId` is blank, and the 8 open questions posted in `#282` (still unanswered, not asserted); (2) Coordinator (Ignacio): confirm `common` `1.21.0-SNAPSHOT` and `server-c3-patients` `1.1.0-SNAPSHOT` and merge order with other Iteration 8 branches; (3) already-open Design note from #302: C4 `markSchedulingNeedPending` permission mismatch (`MANAGE_APPOINTMENTS` vs `MANAGE_PATIENTS`, `C5-patch-1.2.2.md:478-479`).
- **Last update:** 02/12/2026, Adam (37 tests + 5 stubs + test design committed locally; blocked on `Main.java` coverage in `client-c1-access`).
