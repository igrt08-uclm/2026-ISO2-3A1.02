# Plan – C7 – Patch 1.1.1: patient read of performed procedures, validated reports and studies (#337)

| | |
|---|---|
| **Issue** | #337 · branch `feature/C7-server-patch-1.1.1` |
| **Use case** | UC03 (#274, sub-issues #275 and #276) · no new use case: PATCH of C7 (D-014, D-032) |
| **Specification** | issue #337 and the C7 part of `doc/plans/C6-design.md` (D70) |
| **Design** | `doc/plans/C6-design.md`, rows `IPatientProcedureReadService` and `IValidatedReportImagingReader` |
| **Plan approved by** | David, 04/12/2026 |

Patch of a finished component, in its own branch and pull request, approved by the owner of C7 (D-036). #337 was
assigned to David by the Coordinator on 04/12/2026; the branch had no commits of its own.

## Questions and answers
- **Q1 – Which role check?** **A (proposed):** the same as `PatientFollowUpService` (C6): the requester must have the
  role `PATIENT` and the permission `USE_PATIENT_PORTAL`; the denial is registered with `ACCESS_DENIED` and the
  target `USE_PATIENT_PORTAL`, as the other C7 services do. *Check with the code before step 2.*
- **Q2 – Which key reads the study?** **A:** the existing convention of C7: `execution.getAppointmentId()`, passed to
  `IValidatedReportImagingReader.readStudyForValidatedReport` (C2, already merged in #338).
- **Q3 – Same error for missing, foreign and unperformed executions?** **A:** yes: `ValidationException("Procedure
  unavailable.")`, so a patient cannot find out whether an execution of another patient exists (D70).
- **Q4 – Versions (rule 9).** **A (confirmed by the Coordinator on 04/12/2026):** `server-c7-reports` `1.1.1-SNAPSHOT`
  (from `1.1.0`); `common` one MINOR per patch: the next free number after 1.28.0, that is 1.29.0-SNAPSHOT, renumbered
  in the patch that merges later. #337 has to merge before #351 to keep 1.1.1 and 1.1.2.
- **Q5 – Audit of successful reads?** **A (proposed):** none in C7 (the caller, UC03, registers its own event); the
  study read is audited by C2. Same criterion as the other read patches. *Marcos can overrule it.*

## Files
| File | Action | What | Step |
|---|---|---|---|
| `common/.../reports/domain/PerformedProcedureSummary.java` | create | view: execution id, date/time, test-type id, physician, validated report available | 1 |
| `common/.../reports/domain/ValidatedProcedureReport.java` | create | view: the validated report and its addenda | 1 |
| `common/.../reports/contracts/IPatientProcedureReadService.java` | create | the three reads of the issue | 1 |
| `server/c7-reports/.../service/PatientProcedureReadService.java` | create | implements the contract | 2 |
| `pom.xml`, `server/c7-reports/pom.xml`, `common/pom.xml` | change | versions (Q4) | 3 |
| tests of the three new classes | create | **Adam** (rule 17) | – |

## Steps
Tick each step with the hash of its commit (green `mvn -B -Pmaintenance clean verify`, 0 new findings).
- [x] 1. (`1272b02`) Contract and view classes in `common` (read-only; the views have no setters).
- [x] 2. (`a81cc1c`) `PatientProcedureReadService`: role and permission, linked patient (`getLinkedPatientId`), ownership,
  performed and validated checks; `readProcedureStudy` calls C2 and returns empty if RIS/PACS gives nothing.
- [x] 3. Versions of the poms (Q4) (`163975a`).
- [x] 4. Hand over to Adam: state, notes for the tests and the cases below (*State for Adam*).

## Cases to cover (Adam)
- No role `PATIENT`, or no `USE_PATIENT_PORTAL`: denied and `ACCESS_DENIED` registered, in the three operations.
- No linked patient: validation error; `listPerformedProcedures` gives only the executions of the linked patient,
  only the performed ones, newest first.
- `readValidatedReport`: own validated report with its addenda; own execution without a validated report gives
  empty; foreign, missing and unperformed executions give "Procedure unavailable." (same message).
- `readProcedureStudy`: repeats the checks; study found; RIS/PACS unavailable gives empty; a draft report or no report
  gives empty (as `readValidatedReport`).
- Blank or `null` requester: access denied (the permission is checked before the validation). Blank or `null` execution id: "Procedure unavailable." (C6 design, D75).

## Verification
- [ ] Every acceptance criterion of #337 checked, with the test that proves it.
- [ ] `mvn -B -Pmaintenance clean verify` adds 0 findings; `mvn -B verify` green after the tests of Adam.
- [ ] Pull request approved by the owner of C7 (D-036); `agents/components.md` in a later `docs/` pull request (rule 23).

## Status
- **In progress:** nothing.
- **Next step:** the tests are written (see the test design; to be confirmed by Testing, Adam); then `mvn -B verify`, renumber `common` if another patch merges first (this
  one has to merge before #351) and open the pull request.
- **Open questions:** none. Marcos accepted Q5 on 04/12/2026 ("Fine for me"); the Coordinator confirmed the numbers and the order on 04/12/2026 (16:01, WhatsApp).
- **Last update:** 04/12/2026, David (steps 1 to 4 done)

## State for Adam
- **Date:** 04/12/2026. **Commits:** step 1 `1272b02`, step 2 `a81cc1c`, step 3 `163975a`.
- **Build:** `mvn -B -Pmaintenance clean verify -pl server/c7-reports -am -Djacoco.skip=true`: BUILD SUCCESS; `common` 101
  and `server/c7-reports` 138 tests, no failures; 0 CPD, 0 PMD and 0 SpotBugs findings. The three new classes have no
  tests yet. No existing test had to change.
- **Notes for the tests:** the constructor of `PatientProcedureReadService` takes the three repositories of C7, the
  contract `IValidatedReportImagingReader` of C2 (a fake that gives or does not give the study is enough), the role
  service (roles, `USE_PATIENT_PORTAL` and `getLinkedPatientId`) and the audit recorder. A denial is registered as
  `ACCESS_DENIED` with the target `USE_PATIENT_PORTAL`; a success registers nothing. A missing, foreign or unperformed
  execution gives "Procedure unavailable."; a blank id gives the same text (C6 design, D75). The three repositories must
  be the ones `DiagnosticReportService` writes to (the wiring is part of UC03, not of this patch).
- **Update 04/12/2026:** `common` 1.29.0-SNAPSHOT is confirmed (#346 1.25.0, #347 1.26.0, #349 1.27.0, #350 1.28.0, #337 1.29.0, #351 1.30.0); merge order #346, #347, #349, #350, #337, #351. `develop` merged into the branch.
