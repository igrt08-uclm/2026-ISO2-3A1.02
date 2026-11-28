# Plan – Patch of C1 1.2.5 (#244)

| | |
|---|---|
| **Issue** | #244 (patch of C1 *Access and security* needed by C6 and C7, agreed in Meeting 9) · assigned to Javier · branch `feature/C1-patch-1.2.5` (from `develop` `2ce27d2`) |
| **Use case** | none: it is a PATCH of C1 (D-014, D-032). It adds no use case and changes nothing a current user can do: no function checks the new permissions yet |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner (Ignacio). `server-c1-access` `1.2.5`; `common` goes to `1.11.0` because a contract is added |
| **Specification** | #244; D46 and D48 of `doc/analysis/AN-C6-DECISIONS.md` (both *To confirm*); D57 of `doc/analysis/AN-C7-DECISIONS.md`; `doc/plans/C6-design.md` (Q3, section *Required D-036 follow-up patches*) and `doc/plans/C7-design.md` (same section) |
| **Design** | `doc/design/common/C1-common.puml` and `doc/design/C1-server-design.puml` (already updated by the design pull requests #224 and #225) |
| **Plan approved by** | Javier Villanueva Crespo, 28/11/2026 (including the yes of rule 9 for the poms of step 3) |

## Decisions already taken
- Agreed in Meeting 9 (22/11/2026) and in #244. Criterion of David: touch as little as possible.
- **Tests (Javier, 28/11/2026):** Adam writes and adapts the tests (D-034, rule 17). Nobody in this plan writes, edits or deletes a test. The build with tests is red until Adam finishes, so the pull request is not opened before.
- **`getLinkedPatientId` is a default method (Javier, 28/11/2026)**, like `hasPermission` (D-036): it reads `getUsers()`, so `RoleManagementService` and the test doubles of C1 to C5 and of `client-c1-access` are not touched.
- No production code checks `USE_PATIENT_PORTAL`, `RECORD_EXECUTIONS` or `WRITE_REPORTS` yet: C5, C2, C3 and C4 do it in their own patches.

## Questions and answers
- **Q1 – Approval of Ignacio.** #244 says "pending approval by the owner of C1" (D-036). **A:** the pull request needs it; the owner has not been asked about the plan yet. Open question in **Status**.
- **Q2 – Order of the permissions.** **A:** at the end, after `MANAGE_APPOINTMENTS`: `USE_PATIENT_PORTAL`, `RECORD_EXECUTIONS`, `WRITE_REPORTS`. As in the previous patches, indexes already used do not move.
- **Q3 – Descriptions.** **A:** `USE_PATIENT_PORTAL`: "Use the patient portal: own appointments, incident reports and surveys"; `RECORD_EXECUTIONS`: "Record procedure executions and document incidents"; `WRITE_REPORTS`: "Write, edit and review diagnostic reports" (titles of UC01/UC04 in `AN-C6-DECISIONS.md` and UC10/UC09 in `AN-C7-DECISIONS.md`; Design may reword them).
- **Q4 – Permissions of each role.** **A:** `PATIENT` gets `USE_PATIENT_PORTAL`; `PHYSICIAN` gets `ORDER_PROCEDURES`, `RECORD_EXECUTIONS` and `WRITE_REPORTS` (the new ones last). `SYSTEM_ADMINISTRATOR` and `ADMISSIONS_STAFF` do not change.
- **Q5 – `UserAccount`.** **A:** a nullable `patientId` with `getPatientId()`; the 5-argument constructor stays and delegates with `null`; a new 6-argument constructor takes the `patientId` last (design D48; the name is `patientId`, as in `C6-design.md`, not `getLinkedPatient` as the analysis says).
- **Q6 – `getLinkedPatientId(username)`.** **A:** default method of `IRoleManagementService`: it returns the `patientId` of the user with that username, and `null` if the user does not exist or has none. It does not check that the user is active (the callers check the permission with `hasPermission`).
- **Q7 – Seed links.** **A:** `jfernandez` is linked to `P-0001` and `mgarcia` to `P-0002` (`C6-design.md`); the other users have none.
- **Q8 – Changing the roles must keep the link.** `RoleManagementService.withRoles` builds a new `UserAccount` with the 5-argument constructor, so assigning or revoking a role would lose the `patientId`. **A:** it uses the 6-argument constructor with `user.getPatientId()`. This is the only change in `RoleManagementService`.
- **Q9 – Versions (rule 9).** **A:** `server-c1-access` `1.2.4` → `1.2.5-SNAPSHOT` (`server/c1-access/pom.xml:15`, `pom.xml:34`); `common` `1.10.0` → `1.11.0-SNAPSHOT` (`common/pom.xml:14`, `pom.xml:29`). `client-c1-access` does not change. The Coordinator may change the number of `common` (it is a proposal; C5 and C2 also add contracts). The poms go in their own commit.
- **Q10 – `agents/`.** **A:** not changed here: rule 23 says `agents/*.md` are updated afterwards in one `docs/` pull request. The line of #244 that says `agents/` is updated is wrong for the same reason; Ignacio is told in the pull request.
- **Q11 – Visible effect in UC18.** `IU_ManageRoles` lists `findAll()`, so the administrator sees 10 permissions and can assign the new ones. **A:** accepted, written for Adam.

## Files
| File | Action | What | Step |
|---|---|---|---|
| `common/src/main/java/es/uclm/esi/iso2/common/access/domain/UserAccount.java` | change | `patientId`, 6-argument constructor, `getPatientId()` (Q5) | 1 |
| `common/src/main/java/es/uclm/esi/iso2/common/access/contracts/IRoleManagementService.java` | change | default `getLinkedPatientId` (Q6) | 1 |
| `server/c1-access/src/main/java/es/uclm/esi/iso2/server/access/persistence/InMemoryPermissionRepository.java` | change | three constants, last in the list; class Javadoc (Q2, Q3) | 2 |
| `server/c1-access/src/main/java/es/uclm/esi/iso2/server/access/persistence/InMemoryRoleRepository.java` | change | permissions of `PATIENT` and `PHYSICIAN` (Q4) | 2 |
| `server/c1-access/src/main/java/es/uclm/esi/iso2/server/access/persistence/InMemoryUserAccountRepository.java` | change | links of `jfernandez` and `mgarcia` (Q7) | 2 |
| `server/c1-access/src/main/java/es/uclm/esi/iso2/server/access/service/RoleManagementService.java` | change | `withRoles` keeps the `patientId` (Q8) | 2 |
| `common/pom.xml`, `server/c1-access/pom.xml`, `pom.xml` | change | versions (Q9) — **needs Javier's yes (rule 9)** | 3 |
| `doc/plans/C1-patch-1.2.5.md` | create/update | this plan | 4 |

No test, no file of `agents/`, `DECISIONS.md`, `doc/AN-*`, other components or `client/c1-access` changes.

## How the pieces fit
```mermaid
flowchart LR
    UA["UserAccount<br/>+ patientId (nullable)"]
    IR["IRoleManagementService<br/>+ default getLinkedPatientId(username)"]
    IR -->|"reads getUsers()"| UA
    PR["InMemoryPermissionRepository<br/>... + USE_PATIENT_PORTAL, RECORD_EXECUTIONS, WRITE_REPORTS"]
    RR["InMemoryRoleRepository"]
    RR -->|"PATIENT"| P["USE_PATIENT_PORTAL (D46)"]
    RR -->|"PHYSICIAN"| H["ORDER_PROCEDURES, RECORD_EXECUTIONS, WRITE_REPORTS (D57)"]
    UR["InMemoryUserAccountRepository<br/>jfernandez → P-0001, mgarcia → P-0002"] --> UA
    C5["later: C5 patch (ownership check), C6, C7"] --> IR
```

## How to work (read before step 1)
- Run every command from the root of the repository in **Git Bash**. One step = one commit. Before a step, write it as *In progress* in **Status**; after the commit, tick it here with the short hash.
- Code, comments and Javadoc in English; every public member you create has Javadoc. Lines under 120 characters, 4-space indentation.
- Never edit, create or delete a file under `src/test`. Never `git push`, create a branch, `--no-verify`, `reset --hard`, `clean` or `rebase`. Commits use the Git identity already configured, with no co-author line and no tool signature (rule 13).
- Checks (filters of `agents/token-efficiency.md`):
  - **A (main code compiles):** `mvn -B -ntp -Dmaven.test.skip=true -Djacoco.skip=true verify 2>&1 | grep -E "ERROR|BUILD|SKIPPED"`
  - **B (tests, no coverage):** `mvn -B -ntp -fae -Djacoco.skip=true -Dmaven.test.failure.ignore=true verify 2>&1 | grep -E "Tests run:|FAIL|ERROR|BUILD" | grep -v " -- in "`
  - **Full build:** `mvn -B -ntp verify 2>&1 | grep -E "Tests run:|FAIL|ERROR|WARN|BUILD|coverage checks" | grep -v " -- in "`
- Before each commit, `git status --short` lists only the files of the step. If a check gives something unexpected, stop, do not commit, and write it in **Status**. Never change a test to make it pass.

## Steps
- [x] **1. `common`: `UserAccount.patientId` and `getLinkedPatientId`** (Q5, Q6). Check A. — `109cfdd`
- [x] **2. `server-c1-access`: permissions, roles, seed links and `withRoles`** (Q2, Q3, Q4, Q7, Q8). Check A, then B: the failures expected are only the tests that list the permissions and the permissions of each role (they are listed in *State for Adam* after this step). ** — `2c63be9`
- [x] **3. Versions** (Q9). **Ask Javier for a yes before changing the poms (rule 9).** Check A. — `63796f5`
- [x] **4. Hand over to Adam.** Tick steps 1 to 3, fill in *State for Adam* and **Status**. No push: Javier pushes and tells Adam.

## State for Adam
State of 28/11/2026, at the end of step 3. The code of the patch is in `109cfdd` (`common`), `2c63be9` (server) and `63796f5` (versions). The main code of every module compiles. The build with the tests gives `server-c1-access` `Tests run: 182, Failures: 4, Errors: 0`, only in the four tests below; every other module passes. Tests to adapt in this branch (nothing else should fail):
- `InMemoryPermissionRepositoryTest.findAllReturnsTheSevenPermissionsInOrder` and `tc19s09aConsultAuditIsTheFifthPermissionWithItsDescription`: now ten permissions, in this order: `MANAGE_ROLES`, `CONFIGURE_SYSTEM`, `CONFIGURE_INTEGRATIONS`, `MANAGE_PATIENTS`, `CONSULT_AUDIT`, `ORDER_PROCEDURES`, `MANAGE_APPOINTMENTS`, `USE_PATIENT_PORTAL`, `RECORD_EXECUTIONS`, `WRITE_REPORTS`; the DisplayNames "seven" and "fifth" no longer hold.
- `InMemoryRoleRepositoryTest.eachRoleHasItsPermissions` (rows 2 and 4): `PHYSICIAN` has `ORDER_PROCEDURES`, `RECORD_EXECUTIONS` and `WRITE_REPORTS`; `PATIENT` has `USE_PATIENT_PORTAL`.
- Note (Q11): `IU_ManageRoles` (UC18) now lists the new permissions, so the administrator can assign or revoke them; nothing checks them yet.
- Note (Q10): `agents/` is not changed here (rule 23); #244 says the opposite.

## Cases to cover
Adam designs the table (rule 17); these are the cases that the decisions of this plan define:
- `UserAccount`: the 5-argument constructor gives `getPatientId() == null`; the 6-argument one returns what it was given.
- `getLinkedPatientId`: the `patientId` of a user that has one; `null` for a user without it; `null` for an unknown username and for `null`.
- `InMemoryPermissionRepository`: ten permissions in the order of Q2 with the descriptions of Q3; `findByCode` returns the three new ones.
- `InMemoryRoleRepository`: the permissions of the four roles (Q4).
- `InMemoryUserAccountRepository`: `jfernandez` → `P-0001`, `mgarcia` → `P-0002`, the others `null`.
- `RoleManagementService`: assigning and revoking a role keeps the `patientId` of the user.

## Verification
- [x] Every item of #244 is done, except the line about `agents/` (Q10).
- [ ] No test file, no file of `agents/` or of other components changed (`git diff --stat develop...HEAD`).
- [x] With Adam's tests, `mvn -B verify` is green, coverage included.
- [ ] The pull request is approved by Ignacio (D-036).

## Status
- **In progress:** nothing
- **Next step:** Javier pushes `feature/C1-patch-1.2.5` and tells Adam; then the pull request (`Closes #244`) is opened and approved by Ignacio (D-036). The patches of C5, C2, C3 and C4 start after it is merged.
- **Open questions:**
  1. Ignacio (owner of C1): approval of the patch and of the number `common` 1.11.0.
  2. Requirements and Design: D46 and D48 are still *To confirm*; the wording of the three descriptions (Q3) is Design's.
- **Last update:** 28/11/2026, Javier Villanueva Crespo — fixed `IRoleManagementService.getLinkedPatientId` NPE on users without `patientId` (D-01 / TC18S-15) and the two "8 permissions" counts in this plan; `mvn -B verify` green across all 14 modules with coverage checks met (`common` 61 tests, `server-c1-access` 197 tests).
