# Plan – C3 – Patch 1.1.1: reads of the patients for UC02 and UC21 (#348)

| | |
|---|---|
| **Issue** | #348 · branch `feature/C3-patch-1.1.1` |
| **Use cases** | UC02 (#284) and UC21 (#294) · no new use case: PATCH of C3 (D-014, D-032) |
| **Specification** | issue #348 (what must be readable and by whom) |
| **Design** | `doc/plans/C8-design.md` (Q5) and `doc/plans/C9-design.md` (UC21); `doc/design/common/C3-common.puml` |
| **Plan approved by** | David, 04/12/2026 |

Patch of a finished component, in its own branch and pull request, approved by the owner of C3 (D-036). #348 was
assigned to David on 04/12/2026 with the agreement of the Coordinator.

## Questions and answers
- **Q1 – The contact of a patient for the Timer (UC02).** **A (design of C8, approved):** `IPatientContactReader.
  getPatientContact(patientId) : PatientContact` in `common.patients.contracts`, realized by `PatientService`. It is an
  internal reader for the Timer (D93): no requester, no permission, no audit; it is wired only into C8 in `Main`. It
  gives `patientId`, `fullName`, `email`, `phone` and `active`; `null` if the patient does not exist or the id is blank.
  An inactive patient is returned with `active = false`, and C8 decides not to notify it (D-024).
- **Q2 – The patient counts for UC21.** **A (design of C9, approved):** `IPatientStatisticsReadService.
  countPatients(requester) : PatientCounts` (`active`, `inactive`), realized by `PatientService`. It needs
  `GENERATE_STATISTICS` (new permission of #346), counts all the patients today and gives totals only, never personal
  data. A denial is registered as `PATIENT_ACCESS_DENIED` on the resource `patients`, as the other reads of C3; a success
  registers nothing, because C9 registers `GLOBAL_STATISTICS_GENERATED`.
- **Q3 – `findAll` in the repository.** `IPatientRepository` has no method to list every patient (only `search`).
  **A (micro-decision, AGENTS rule 1):** add `findAll()` to the interface and to `InMemoryPatientRepository`. It is the
  only implementation of the interface.
- **Q4 – Versions (rule 9).** **A (confirmed by the Coordinator on 04/12/2026):** `server-c3-patients`
  `1.1.1-SNAPSHOT` (from `1.1.0-SNAPSHOT`); `common` one MINOR after the last patch in the order, so 1.31.0-SNAPSHOT
  if this patch merges after #351; it is renumbered in the patch that merges later.
- **Q5 – Order of merge.** **A:** after #346 (it needs `GENERATE_STATISTICS`); the rest of the order of the Coordinator
  does not change.
- **Q6 – `agents/`.** **A:** not changed here: rule 23 says `agents/*.md` are updated afterwards in one `docs/` pull
  request.

## Files
| File | Action | What | Step |
|---|---|---|---|
| `common/.../patients/domain/PatientContact.java` | create | view of the contact data | 1 |
| `common/.../patients/domain/PatientCounts.java` | create | view with `active` and `inactive` | 1 |
| `common/.../patients/contracts/IPatientContactReader.java` | create | internal reader (Q1) | 1 |
| `common/.../patients/contracts/IPatientStatisticsReadService.java` | create | the count (Q2) | 1 |
| `server/c3-patients/.../persistence/IPatientRepository.java`, `InMemoryPatientRepository.java` | change | `findAll()` (Q3) | 2 |
| `server/c3-patients/.../service/PatientService.java` | change | implements both contracts | 3 |
| `pom.xml`, `server/c3-patients/pom.xml`, `common/pom.xml` | change | versions (Q4) | 4 |
| tests of the new code | create | **Adam** (rule 17) | – |

## Steps
Tick each step with the hash of its commit (green `mvn -B -Pmaintenance clean verify`, 0 new findings).
- [x] 1. (`b92f432`) Contracts and views in `common` (read-only; the views have no setters).
- [x] 2. (`56ca5a1`) `findAll()` in the repository.
- [x] 3. (`56ca5a1`) `PatientService` implements `IPatientContactReader` and `IPatientStatisticsReadService`.
- [x] 4. Versions of the poms (Q4, confirmed by the Coordinator on 04/12/2026: server-c3-patients 1.1.1-SNAPSHOT, common 1.31.0-SNAPSHOT) (`63dfefa`).
- [x] 5. Hand over to Adam: state, notes for the tests and the cases below (*State for Adam*).

## Cases to cover (for Adam's test design)
- `getPatientContact`: an active patient gives its data and `active = true`; an inactive one gives `active = false`; an
  unknown, blank and `null` id gives `null`; nothing is registered in the audit log; the existing reads do not change.
- `countPatients`: no patients gives 0 and 0; active and inactive are counted apart; a patient discharged after
  registering moves from active to inactive; only `GENERATE_STATISTICS` is allowed (`MANAGE_PATIENTS` alone is denied)
  and the denial is registered as `PATIENT_ACCESS_DENIED`; a success registers nothing.

## Verification
- [ ] Every acceptance criterion of #348 checked, with the test that proves it.
- [ ] `mvn -B -Pmaintenance clean verify` adds 0 findings; `mvn -B verify` green after the tests of Adam.
- [ ] Pull request approved by the owner of C3 (D-036).

## Status
- **In progress:** nothing.
- **Next step:** the tests are written (see the test design; to be confirmed by Testing, Adam); then `mvn -B verify`, update the branch with `develop` and open the pull request after #346.
- **Open questions:** none.
- **Last update:** 04/12/2026, David (steps 1, 2, 3 and 5 done)

## State for Adam
- **Date:** 04/12/2026. **Commits:** step 1 `b92f432`, steps 2 and 3 `56ca5a1`.
- **Build:** `mvn -B -Pmaintenance clean verify -pl server/c3-patients -am -Djacoco.skip=true`: BUILD SUCCESS; `common` 101
  and `server/c3-patients` 200 tests, no failures; 0 CPD, 0 PMD and 0 SpotBugs findings. The new code has no tests yet. No
  existing test had to change.
- **Notes for the tests:** `PatientService` implements both contracts; `getPatientContact` needs no fake of C1. The count
  needs a role service that says yes to `GENERATE_STATISTICS` (the permission is created by #346). Discharge a patient with
  `dischargePatient` to move it from active to inactive. Cases to cover: see *Cases to cover*.
