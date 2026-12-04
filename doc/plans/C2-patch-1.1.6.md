# Plan – Patch of C2 1.1.6 (#347)

| | |
|---|---|
| **Issue** | #347 (patch of C2 *Configuration and integrations* needed by UC11 and UC16 and, later, UC02) · assigned to David on 04/12/2026 · branch `feature/C2-patch-1.1.6` (from `develop`) |
| **Use case** | none: it is a PATCH of C2 (D-014, D-032). It adds no use case |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner. `server-c2-configuration` `1.1.6`; `common` is **not** changed (no contract is added) |
| **Specification** | #347, #288 (UC11), #291 (UC16) |
| **Design** | proposed by Design (Marcos) in a comment of #347 on 04/12/2026, from `doc/plans/C9-design.md` (PR #361): **no new interface**; the read permission of `SystemParameterService` also accepts `CONSULT_OWN_METRICS` and `GENERATE_REPORTS`. Owner of C2 to approve (D-036) |
| **Plan approved by** | David, 04/12/2026 |

## What was checked (04/12/2026, `develop`)
- A correction of Requirements: the first comment of #347 said that the reads of the test types and the schedules need
  `CONFIGURE_SYSTEM`. That is **not true**: `getTestTypes`, `getSchedules`, the policies and the priorities already
  accept `CONFIGURE_SYSTEM`, `ORDER_PROCEDURES` or `MANAGE_APPOINTMENTS`, and `getTestType` also accepts
  `USE_PATIENT_PORTAL`, `RECORD_EXECUTIONS` and `WRITE_REPORTS`.
- So, with the **default roles**, UC11 and UC16 can already read: the physician has `ORDER_PROCEDURES` and the
  admissions staff `MANAGE_APPOINTMENTS`. The change of Design matters only for a role built in UC18 with
  `CONSULT_OWN_METRICS` or `GENERATE_REPORTS` and without those. UC21 uses the administrator, who has
  `CONFIGURE_SYSTEM`.
- The issue allows closing it without code if the existing contracts are enough. It is a decision of Design whether to
  keep the small change (below) or to close; this plan does the small change because Design asked for it.

## Decisions already taken
- Design (#347, Marcos): `SystemParameterService.checkReadPermission` (and the one of one test type) also accept
  `CONSULT_OWN_METRICS` and `GENERATE_REPORTS`, so that C9 reads `getTestTypes`, `getTestType` and `getSchedules`
  read-only without `CONFIGURE_SYSTEM`.
- The UC02 read of the preparation instructions of a test type (for the Timer, C8) is left by Design to Denis, in the
  design of C8.
- Tests: Adam writes and adapts the tests (D-034, rule 17). Nobody in this plan writes, edits or deletes a test.
- The permissions are created by the patch of C1 #346; the tests of this patch need it merged first.

## Questions and answers
- **Q1 – Which reads?** `checkReadPermission(requester, group)` serves four groups: test types, schedules, appointment
  policies and priorities. **A (proposed):** only the **test types and the schedules** accept the two new permissions,
  because the design only asks for those and UC11 and UC16 do not need the policies or the priorities. So the policies
  and the priorities are not opened to the new permissions.
- **Q2 – Denial.** **A:** unchanged: it is registered as `PARAMETER_ACCESS_DENIED` on the group, as today.
- **Q3 – Audit of a success.** **A:** unchanged: the reads of C2 do not register a success; C9 registers its own event.
- **Q4 – Javadoc.** **A:** the class Javadoc and the one of the two check methods ("none of the three permissions",
  "none of the six permissions") are updated.
- **Q5 – Versions (rule 9).** **A (proposed, to be confirmed by the Coordinator):** `server-c2-configuration` →
  `1.1.6-SNAPSHOT` (after #338, `1.1.5`). `common` does not change.
- **Q6 – `agents/`.** **A:** not changed here: rule 23.
- **Q7 – Keep or close.** **Open, for Design (Marcos):** keep this small change, or close #347 without code because the
  default roles already work. This plan waits for the pull request until he answers.

## Files
| File | Action | What | Step |
|---|---|---|---|
| `server/c2-configuration/src/main/java/es/uclm/esi/iso2/server/configuration/service/SystemParameterService.java` | change | the two read checks accept the two permissions for test types and schedules (Q1); Javadoc (Q4) | 1 |
| `pom.xml`, `server/c2-configuration/pom.xml` | change | version (Q5) — **needs the yes of rule 9** | 2 |
| `server/c2-configuration/src/test/…/SystemParameterServiceTest.java` | change | **Adam** (rule 17), not this plan | – |

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`, tests aside while Adam adapts them).
- [x] 1. `SystemParameterService`: the read permission (Q1) (`cda9d93`).
- [x] 2. Versions of the poms (rule 9, confirmed by the Coordinator on 04/12/2026: server-c2-configuration 1.1.6-SNAPSHOT) (`83983fe`).
- [x] 3. Hand over to Adam: state, notes for the tests and the cases below (*State for Adam*).

## Cases to cover (for Adam's test design)
- A user with only `CONSULT_OWN_METRICS` reads `getTestTypes`, `getTestType` and `getSchedules`; the same with only
  `GENERATE_REPORTS`.
- The same user is denied on the policies and the priorities, and the denial is registered as
  `PARAMETER_ACCESS_DENIED` on `APPOINTMENT_POLICY` or `PRIORITY`.
- A user with none of the permissions is still denied and registered; the cases of `CONFIGURE_SYSTEM`,
  `ORDER_PROCEDURES`, `MANAGE_APPOINTMENTS` and the three of one test type do not change.
- Writing (save, deactivate) still needs `CONFIGURE_SYSTEM` for the two new permissions.

## Extension: reads of UC02 and UC21 (to approve)
Design source: C8 design, PR #367 (`doc/plans/C8-design.md`, Q5), approved by Requirements on 04/12/2026.

- **E-Q1 – What is added?** **A:** `ITestTypeReader.getTestTypeForNotifications(testTypeId) : TestType` in
  `common.configuration.contracts`, realized by `SystemParameterService`. It is an internal reader for the Timer of C8
  (D93): no requester, no permission, no audit; it is wired only into C8 in `Main`. A blank or unknown id gives `null`.
- **E-Q2 – Does `common` change now?** **A:** yes: a new contract is a MINOR of `common` (D-036). Until now this patch
  did not touch `common`; the number goes after #346 (1.26.0 if the order stays #346, #347, ...) and the later patches
  move one place. **For the Coordinator.**

| File | Action | Step |
|---|---|---|
| `common/.../configuration/contracts/ITestTypeReader.java` | create | E1 |
| `SystemParameterService.java` | implements it (`testTypes.findById`, `null` for blank) | E2 |
| `pom.xml`, `common/pom.xml` | `common` MINOR (E-Q2) | E3 |

- [x] E1. (`3255b15`) The interface in `common`.
- [x] E2. (`3255b15`) `SystemParameterService` implements it.
- [x] E3. Version of `common` 1.26.0-SNAPSHOT (confirmed by the Coordinator on 04/12/2026) (`913d8da`).

**Cases for Adam:** known id gives the test type; unknown, blank and `null` give `null`; nothing is registered in the
audit log; the existing reads do not change.

## Verification
- [ ] Every acceptance criterion of #347 checked: UC11 and UC16 can read the schedules and the test types with their
  own permission; the UC02 read is moved to the design of C8 (Denis); design agreed before the code; tests updated
  (Adam); version; `agents/components.md` in a later `docs/` pull request (rule 23); `mvn -B verify` green;
  `mvn -B -Pmaintenance clean verify` adds no CPD, PMD or SpotBugs finding (rule 24); pull request approved by the
  owner of C2.

## Status
- **In progress:** nothing.
- **Next step:** the tests are written (see the test design; to be confirmed by Testing, Adam); then `mvn -B verify` and the pull request (order: #346, #347, #349, #350, #337, #351).
- **Open questions:** Design (Marcos): Q7 (keep or close). Coordinator: Q5 (version).
- **Last update:** 04/12/2026, David (steps 1 and 3 done)

## State for Adam
- **Date:** 04/12/2026. **Commit:** step 1 `cda9d93`.
- **Build:** `mvn -B -ntp -Pmaintenance clean verify -pl server/c2-configuration -am -Djacoco.skip=true`: BUILD
  SUCCESS; `common` 101 and `server/c2-configuration` 250 tests, no failures, errors or skipped; 0 CPD, 0 PMD and 0
  SpotBugs findings. The two new permissions have no tests yet. `common` does not change.
- **No existing test changes:** only the checks of the read permission changed, and the old cases still hold.
- **Notes for the tests:** the service only compares the codes `CONSULT_OWN_METRICS` and `GENERATE_REPORTS`, so a fake
  `IRoleManagementService` that says yes to them is enough (the permissions are created by the patch of C1 #346). A
  user with only one of them must read `getTestTypes`, `getTestType` and `getSchedules`, and must be denied on
  `getAppointmentPolicies` and `getPriorities` (registered as `PARAMETER_ACCESS_DENIED`). Cases to cover: see
  *Cases to cover*.
- **Update 04/12/2026 (extension, `3255b15`):** the reader is in; `common` 101 and `server/c2-configuration` 250 tests pass, 0 findings. New cases for Adam in the plan; no existing test changed.
- **Update 04/12/2026 (16:01, WhatsApp, Ignacio):** the Coordinator confirmed the numbers and the order of the patches (`common`: #346 1.25.0, #347 1.26.0, #349 1.27.0, #350 1.28.0, #337 1.29.0, #351 1.30.0). `develop` merged into the branch.
