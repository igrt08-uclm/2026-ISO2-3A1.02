# Plan – Patch of C3 1.0.2 (#247)

| | |
|---|---|
| **Issue** | #247 (patch of C3 *Patients* needed by C6 and C7, agreed in Meeting 9) · assigned to Javier · branch `feature/C3-patch-1.0.2` (from `develop` `2ce27d2`) |
| **Use case** | none: it is a PATCH of C3 (D-014, D-032). It adds no use case and does not change the signatures of `IPatientService` |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner (Denis). `server-c3-patients` `1.0.2`; `common` does not change |
| **Specification** | #247; `doc/plans/C7-design.md` (section *Required D-036 follow-up patches*, row C3; D57); AN-C2-C3 D26 (the access is registered by C3) |
| **Design** | `doc/design/C3-server-design.puml` (no change: it does not name permissions, and the signatures do not change) |
| **Plan approved by** | Javier Villanueva Crespo, 28/11/2026 (including the yes of rule 9 for the pom of step 2) |

## Decisions already taken
- Agreed in Meeting 9 (22/11/2026) and in #247. Criterion of David: touch as little as possible.
- **Only `getPatient` accepts the new permissions (Javier, 28/11/2026).** `searchPatients` keeps the three it has (`MANAGE_PATIENTS`, `ORDER_PROCEDURES`, `MANAGE_APPOINTMENTS`), as the design asks.
- **Tests: Adam writes and adapts them** (as in the patch of C1, #244; Javier, 28/11/2026). Nobody in this plan writes, edits or deletes a test.
- The permissions `RECORD_EXECUTIONS` and `WRITE_REPORTS` are created by the patch of C1 (#244). This patch checks them by their code with `hasPermission`, so it compiles and is tested without that patch (the test double of roles gives the permissions).
- The role `PHYSICIAN` already reads patients with `ORDER_PROCEDURES`: the patch does not change what any current user can do.

## Questions and answers
- **Q1 – How are the reads separated?** **A:** `checkReadPermission` stays as it is for `searchPatients`. A new private method `checkPatientReadPermission` accepts the five permissions (the three of today, `RECORD_EXECUTIONS` and `WRITE_REPORTS`) and is used only by `getPatient`. It registers the denial as `PATIENT_ACCESS_DENIED` with the resource, as today.
- **Q2 – Audit.** **A:** unchanged: every read is registered as `PATIENT_ACCESSED` (AN-C2-C3 D26).
- **Q3 – Javadoc.** **A:** the class Javadoc and the one of the new method name the two new permissions (UC10 and UC09).
- **Q4 – Versions (rule 9).** **A:** `server-c3-patients` `1.0.1` → `1.0.2-SNAPSHOT` (`server/c3-patients/pom.xml:15` and the managed version in `pom.xml:44`). Nothing else changes: not `common`, not the client of C3. The pom goes in its own commit.
- **Q5 – `agents/`.** **A:** not changed here: rule 23 says `agents/*.md` are updated afterwards in one `docs/` pull request. The line of #247 that says `agents/` is updated is wrong for the same reason; the owner is told in the pull request.
- **Q6 – Tests and build.** **A:** the existing tests are not affected (the change only adds permissions). If any test fails, or the coverage of the module goes below 80 % of lines or 70 % of branches (D-033), stop. The new cases are written by Adam.

## Files
| File | Action | What | Step |
|---|---|---|---|
| `server/c3-patients/src/main/java/es/uclm/esi/iso2/server/patients/service/PatientService.java` | change | `checkPatientReadPermission` and its use in `getPatient`; Javadoc (Q1, Q3) | 1 |
| `server/c3-patients/pom.xml`, `pom.xml` | change | version (Q4) — **needs Javier's yes (rule 9)** | 2 |
| `doc/plans/C3-patch-1.0.2.md` | create/update | this plan | 3 |

No test, no file of `agents/`, `common`, other components or the client of C3 changes.

## How the pieces fit
```mermaid
flowchart LR
    S["searchPatients"] -->|"MANAGE_PATIENTS, ORDER_PROCEDURES, MANAGE_APPOINTMENTS"| C1["checkReadPermission (unchanged)"]
    G["getPatient"] -->|"the three + RECORD_EXECUTIONS + WRITE_REPORTS"| C2["checkPatientReadPermission (new)"]
    C1 --> H["IRoleManagementService.hasPermission"]
    C2 --> H
    R["registerPatient, modifyPatient"] -->|"MANAGE_PATIENTS"| C0["checkPermission (unchanged)"]
```

## How to work (read before step 1)
- Run every command from the root of the repository in **Git Bash**. One step = one commit. Before a step, write it as *In progress* in **Status**; after the commit, tick it here with the short hash.
- Code, comments and Javadoc in English; lines under 120 characters, 4-space indentation.
- Never edit, create or delete a file under `src/test`. Never `git push`, create a branch, `--no-verify`, `reset --hard`, `clean` or `rebase`. Commits use the Git identity already configured, with no co-author line and no tool signature (rule 13).
- Checks (filters of `agents/token-efficiency.md`): **A** `mvn -B -ntp -Dmaven.test.skip=true -Djacoco.skip=true verify 2>&1 | grep -E "ERROR|BUILD|SKIPPED"`; **full** `mvn -B -ntp verify 2>&1 | grep -E "Tests run:|FAIL|ERROR|WARN|BUILD|coverage checks" | grep -v " -- in "`.
- Before each commit, `git status --short` lists only the files of the step. If a check gives something unexpected, stop, do not commit, and write it in **Status**. Never change a test to make it pass.

## Steps
- [x] **1. `PatientService`: `getPatient` accepts `RECORD_EXECUTIONS` and `WRITE_REPORTS`** (Q1-Q3). Checks: A and full (expected green, nothing changes for the current tests). ** — `91d81ce`
- [x] **2. Version of `server-c3-patients`** (Q4). **Ask Javier for a yes before changing the poms (rule 9).** ** — `540018a`
- [x] **3. Hand over to Adam.** Tick steps 1 and 2, fill in *State for Adam* and **Status**. No push: Javier pushes and tells Adam.

## State for Adam
State of 28/11/2026, at the end of step 2. The code of the patch is in `91d81ce` and the version in `540018a`. The full build with the tests is green (nothing existing is affected) with the coverage of D-033. Nothing has to be adapted: only new cases are needed, those of *Cases to cover*.
- Note (Q5): `agents/` is not changed here (rule 23); #247 says the opposite.
- Note: the test double of roles of C3 (`FakeRoleManagementService`) does not have users with only `RECORD_EXECUTIONS` or only `WRITE_REPORTS`; Adam adds them with the cases.

## Cases to cover
Adam designs the table (rule 17); these are the cases that the decisions of this plan define:
- `getPatient` with a user that has only `RECORD_EXECUTIONS`, and with one that has only `WRITE_REPORTS`: the patient is returned and `PATIENT_ACCESSED` is registered.
- `getPatient` with an inactive user with each of the two permissions, and with a user without any permission: access denied and `PATIENT_ACCESS_DENIED` registered with the resource.
- `searchPatients` with a user that has only `RECORD_EXECUTIONS` or only `WRITE_REPORTS`: access denied (the search does not accept them).
- `registerPatient` and `modifyPatient` still require `MANAGE_PATIENTS`.

## Verification
- [ ] Every item of #247 is done, except the line about `agents/` (Q5).
- [ ] No test file, no file of `agents/` or of other components changed (`git diff --stat develop...HEAD`).
- [ ] With Adam's tests, `mvn -B verify` is green, coverage included.
- [ ] The pull request is approved by the owner of C3 (D-036).

## Status
- **In progress:** nothing
- **Next step:** Javier pushes `feature/C3-patch-1.0.2` and tells Adam, who writes the cases of *Cases to cover* in this branch. Then `mvn -B verify` must stay green and the pull request (`Closes #247`) is opened and approved by Denis (D-036).
- **Open questions:** Denis (owner of C3): approval of the patch. The new permissions exist only after the patch of C1 (#244) is merged.
- **Last update:** 28/11/2026, Javier Villanueva Crespo — steps 1-3 done; the build is green.
