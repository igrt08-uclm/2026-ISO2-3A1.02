# Plan – Patch of C2 1.1.3 (#246)

| | |
|---|---|
| **Issue** | #246 (patch of C2 *Configuration and integrations* needed by C6 and C7, agreed in Meeting 9) · assigned to Javier · branch `feature/C2-server-patch-1.1.3` |
| **Use case** | none: it is a PATCH of C2 (D-014, D-032). It adds no use case and does not change what any current user can do |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner. `server-c2-configuration` `1.1.3`, `common` `1.13.0` |
| **Specification** | #246; `doc/plans/C6-design.md` and `doc/plans/C7-design.md` (section *Required D-036 follow-up patches*, row C2; D67) |
| **Design** | `doc/design/common/C2-common.puml` and `doc/design/C2-server-design.puml` (already updated in `develop`: `ImagingStudy`, `getStudy`) |
| **Plan approved by** | Javier Villanueva Crespo, 29/11/2026 (including the merge of `develop` and the yes of rule 9 for the poms of step 4) |

## Decisions already taken
- Agreed in Meeting 9 (22/11/2026) and in #246. Criterion of David: touch as little as possible.
- **Reads (Javier, 29/11/2026, option B):** only `getTestType` accepts the new permissions `USE_PATIENT_PORTAL`, `RECORD_EXECUTIONS` and `WRITE_REPORTS`, as in the patch of C3. `getTestTypes`, `getSchedules`, `getAppointmentPolicies` and `getPriorities` keep `checkReadPermission` as it is. This follows the C7 design (row C2, point 1) and C6 (the portal reads the name and preparation of a test type); #246 says "the other reads" too, and C6 names `checkReadPermission`: the difference is told to the owner in the pull request.
- **Tests: Adam writes and adapts them** (as in the patches of C1, C3, C4 and C5). Nobody in this plan writes, edits or deletes a test.
- The permissions are created by the patch of C1 (#244, PR #249, merged). They are checked by their code with `hasPermission`.
- `getStudy` on `IIntegrationManagementService` is an abstract method, as in the contract of the design. `FakeIntegrationManagementService` in `client/c2-configuration/src/test` will need a stub from Adam before the full test build.
- The patches of C1, C3, C4 and C5 are already merged in `develop`.

## Questions and answers
- **Q1 – Reads.** **A:** a new private method `checkTestTypeReadPermission` accepts the three permissions of `checkReadPermission` plus the three new ones, and is used only by `getTestType`. A denial is registered as in `checkReadPermission` (group `TEST_TYPE`).
- **Q2 – `ImagingStudy`.** **A:** immutable class in `common` (`es.uclm.esi.iso2.common.configuration.domain`) with `studyId`, `modality`, `studyDate` (`LocalDate`) and `imageReferences` (unmodifiable copy), constructor and getters, as `IntegrationConfiguration`.
- **Q3 – `IRisPacsGateway.getStudy(studyId)` and the simulator.** **A:** the simulator returns `ImagingStudy(studyId, "SIMULATED", today, [studyId + "-IMG-1", studyId + "-IMG-2", studyId + "-IMG-3"])`. For the date it takes a `java.time.Clock` (design: `LocalDate.now(clock)`); the no-argument constructor uses the system clock (micro-decision of Implementation, rule 1).
- **Q4 – `IntegrationManagementService.getStudy(requester, studyId)`.** **A:** order of the checks: permission `WRITE_REPORTS` (denial registered as `INTEGRATION_ACCESS_DENIED`, resource `INTEGRATION`, as the other operations of the class); blank `studyId` → `ValidationException("The study is required")`; RIS/PACS integration not `ACTIVE` → `ValidationException("RIS/PACS is not available")`; otherwise the gateway answers and the access is audited `STUDY_ACCESSED` on `"STUDY:" + studyId`.
- **Q5 – Versions (rule 9).** **A:** `common` `1.12.0-SNAPSHOT` → `1.13.0-SNAPSHOT` and `server-c2-configuration` `1.1.2` → `1.1.3-SNAPSHOT`, in the poms that name them (the pom of each module and the managed versions in the root `pom.xml`). Own commit. The clients do not change.
- **Q6 – `agents/`.** **A:** not changed here (rule 23); the line of #246 about `agents/` is wrong for that reason; the owner is told in the pull request.
- **Q7 – Build.** **A:** `mvn verify` with tests cannot be green until Adam adds the stubs of `getStudy` to two fakes: `FakeHospitalSystem` (server, implements `IRisPacsGateway`) and `FakeIntegrationManagementService` (client). Steps 2 to 4 are checked with check A; the full build is run after Adam's tests.

## Files
| File | Action | What | Step |
|---|---|---|---|
| `server/c2-configuration/.../service/SystemParameterService.java` | change | `checkTestTypeReadPermission` and its use in `getTestType`; Javadoc (Q1) | 1 |
| `common/.../configuration/domain/ImagingStudy.java` | create | the entity (Q2) | 2 |
| `common/.../configuration/contracts/IIntegrationManagementService.java` | change | `getStudy` with Javadoc (Q4) | 2 |
| `server/c2-configuration/.../integration/IRisPacsGateway.java`, `RisPacsGatewaySimulator.java` | change | `getStudy` (Q3) | 3 |
| `server/c2-configuration/.../service/IntegrationManagementService.java` | change | `getStudy` (Q4) | 3 |
| `pom.xml`, `common/pom.xml`, `server/c2-configuration/pom.xml` | change | versions (Q5) — **needs Javier's yes (rule 9)** | 4 |
| `doc/plans/C2-patch-1.1.3.md` | create/update | this plan | 5 |

No test, no file of `agents/` and no client changes.

## How the pieces fit
```mermaid
flowchart LR
    T["getTestType"] -->|"CONFIGURE_SYSTEM, ORDER_PROCEDURES, MANAGE_APPOINTMENTS + USE_PATIENT_PORTAL, RECORD_EXECUTIONS, WRITE_REPORTS"| N["checkTestTypeReadPermission (new)"]
    R["getTestTypes, getSchedules, getAppointmentPolicies, getPriorities"] -->|"the first three"| C["checkReadPermission (unchanged)"]
    S["getStudy (new)"] -->|"WRITE_REPORTS"| I["IntegrationManagementService"]
    I -->|"RIS/PACS ACTIVE"| G["IRisPacsGateway.getStudy (simulator)"]
    I --> A["audit STUDY_ACCESSED"]
```

## How to work (read before step 1)
- Run every command from the root of the repository in **Git Bash**. One step = one commit. Before a step, write it as *In progress* in **Status**; after the commit, tick it here with the short hash.
- Code, comments and Javadoc in English; lines under 120 characters, 4-space indentation.
- Never edit, create or delete a file under `src/test`. Never `git push`, create a branch, `--no-verify`, `reset --hard`, `clean` or `rebase`. Commits use the Git identity already configured, with no co-author line and no tool signature (rule 13).
- Checks (filters of `agents/token-efficiency.md`): **A** `mvn -B -ntp -Dmaven.test.skip=true -Djacoco.skip=true verify 2>&1 | grep -E "ERROR|BUILD|SKIPPED"`; **full** `mvn -B -ntp verify 2>&1 | grep -E "Tests run:|FAIL|ERROR|WARN|BUILD|coverage checks" | grep -v " -- in "`.

## Steps
- [x] **0. Bring `develop` into the branch** (merge, never rebase): the branch is behind `develop`. **Needs Javier's yes.** — fast-forward to `a9e2eea`.
- [x] **1. `SystemParameterService`: `getTestType` accepts the three new permissions** (Q1). Checks: A and full (the server tests do not depend on the client fake). — `16b3fd0`
- [x] **2. `common`: `ImagingStudy` and `getStudy` in `IIntegrationManagementService`** (Q2, Q4). Check A. — `a002060`
- [x] **3. `server-c2-configuration`: gateway, simulator and `IntegrationManagementService.getStudy`** (Q3, Q4). Check A. — `67c4c5d`
- [x] **4. Versions of `common` and `server-c2-configuration`** (Q5). **Ask Javier for a yes before changing the poms (rule 9).** Check A. — `642d09f`
- [x] **5. Hand over to Adam.** Tick the steps, fill in *State for Adam* and **Status**. No push until Javier says so.

## State for Adam
State of 29/11/2026, at the end of step 4. The code is in `16b3fd0` (reads), `a002060` (`common`) and `67c4c5d` (server), the versions in `642d09f`. Step 1 had the full build green. After step 2 the build with tests fails to compile in two test doubles, as expected:
- `server/c2-configuration/src/test/.../service/FakeHospitalSystem.java` must implement `getStudy(String)` of `IRisPacsGateway`.
- `client/c2-configuration/src/test/.../presentation/FakeIntegrationManagementService.java` must implement `getStudy(String, String)`.
- Note (Q6): `agents/` is not changed here (rule 23); #246 says the opposite.
- Note: the test double of roles needs users with only `USE_PATIENT_PORTAL`, `RECORD_EXECUTIONS` or `WRITE_REPORTS`.

## Cases to cover
Adam designs the table (rule 17); the cases that the decisions of this plan define:
- `getTestType` with a user that has only `USE_PATIENT_PORTAL`, only `RECORD_EXECUTIONS` or only `WRITE_REPORTS`: the test type is returned. With an inactive user with each of them, or without any permission: access denied and registered.
- `getTestTypes`, `getSchedules`, `getAppointmentPolicies` and `getPriorities` with a user that has only one of the three new permissions: access denied.
- `getStudy` with `WRITE_REPORTS`, an active RIS/PACS and a study id: the study with three images, and `STUDY_ACCESSED` registered. Blank id: "The study is required". RIS/PACS not active: "RIS/PACS is not available". User without `WRITE_REPORTS`: access denied.
- `ImagingStudy`: getters, and the list of images cannot be modified.
- `FakeIntegrationManagementService` of the client: stub of `getStudy`.

## Status
- In progress: nothing.
- Next step: Javier pushes the branch and tells Adam (two stubs and the new cases); pull request only when Javier asks; tell the owner of C2 (approval, D-036) about the line of #246 on `agents/` and the difference with the issue on the reads (option B).
