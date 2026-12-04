# Plan – Patch of C1 1.2.6 (#346)

| | |
|---|---|
| **Issue** | #346 (patch of C1 *Access and security* needed by UC11, UC16 and UC21 of C9) · assigned to David on 04/12/2026, because Javier is not available · branch `feature/C1-patch-1.2.6` (from `develop` `2233538`) |
| **Use case** | none: it is a PATCH of C1 (D-014, D-032). It adds no use case |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner (Ignacio). `server-c1-access` `1.2.6`; `common` raises MINOR only if a contract is added (part 2) |
| **Specification** | #346, #287 (C9), #294 and #344 (agreed on 03/12/2026) |
| **Design** | part 1 needs none. Part 2 (a read of the audit log with the role of each author) is **not designed yet**: it is asked from Design in a comment of #346 |
| **Plan approved by** | David, 04/12/2026 |

## Decisions already taken
- All three permissions go in this one patch (agreed on 03/12 in #344).
- UC02 (#284) and UC08 (#72) need no new permission: they use `USE_PATIENT_PORTAL` and `ORDER_PROCEDURES`.
- Tests: Adam writes and adapts the tests (D-034, rule 17). Nobody in this plan writes, edits or deletes a test. The
  build with tests can be red until Adam finishes, so the pull request is not opened before.

## What was checked (04/12/2026, `develop`)
- `CONSULT_OWN_METRICS`, `GENERATE_REPORTS` and `GENERATE_STATISTICS` do not exist in `InMemoryPermissionRepository`.
- `IAuditService.getActivityLog(requester, filters)` is **not enough** for UC21:
  1. `AuditLog` has `id`, `timestamp`, `author` (username), `action` and `targetResource`; it has no role of the author.
  2. It requires `CONSULT_AUDIT`, not `GENERATE_STATISTICS`; it would work for the administrator only because that role
     has both.
  3. The filters are the text `key=value;…` with `author`, `action`, `target`, `from` and `to`; there is no filter by
     role.
- So the issue is not closed without code. Part 2 waits for the contract of Design.

## Questions and answers
- **Q1 – Order of the permissions.** **A (proposed):** at the end, after `WRITE_REPORTS`: `CONSULT_OWN_METRICS`,
  `GENERATE_REPORTS`, `GENERATE_STATISTICS`. Indexes already used do not move, as in the previous patches.
- **Q2 – Descriptions.** **A (proposed):** `CONSULT_OWN_METRICS`: "Consult the operational metrics of the own orders";
  `GENERATE_REPORTS`: "Generate operational reports on the occupancy of the schedules"; `GENERATE_STATISTICS`:
  "Generate global statistics and usage reports of the system". Design or Requirements may change the wording.
- **Q3 – Permissions of each role.** **A (agreed in #346):** `PHYSICIAN` gets `CONSULT_OWN_METRICS`;
  `ADMISSIONS_STAFF` gets `GENERATE_REPORTS`; `SYSTEM_ADMINISTRATOR` gets `GENERATE_STATISTICS` (each one last in its
  list). `PATIENT` gets none.
- **Q4 – Visible effect in UC18.** `IU_ManageRoles` lists `findAll()`, so the administrator will see 13 permissions and
  can assign the new ones. **A (proposed):** accepted, written for Adam.
- **Q5 – Versions (rule 9).** **A (proposed, to be confirmed by the Coordinator):** `server-c1-access` `1.2.5` →
  `1.2.6-SNAPSHOT` (`server/c1-access/pom.xml` and `pom.xml`). `common` is not changed in part 1. The merge order with
  the other patches (#347 to #351) is decided by the Coordinator (D-036).
- **Q6 – `agents/`.** **A:** not changed here: rule 23 says `agents/*.md` are updated afterwards in one `docs/` pull
  request.
- **Q7 – Part 2.** **A:** blocked until Design proposes the contract (a read of the audit log with the role of each
  author, or the roles of a user so that C9 joins them with the log) and the permission it checks. If it ends up in
  another patch, the Coordinator decides where it goes.

## Files
| File | Action | What | Step |
|---|---|---|---|
| `server/c1-access/src/main/java/es/uclm/esi/iso2/server/access/persistence/InMemoryPermissionRepository.java` | change | three constants with Javadoc and the list `permissions` (Q1, Q2) | 1 |
| `server/c1-access/src/main/java/es/uclm/esi/iso2/server/access/persistence/InMemoryRoleRepository.java` | change | the permission of each role (Q3) | 2 |
| `pom.xml`, `server/c1-access/pom.xml` | change | version of `server-c1-access` (Q5) — **needs the yes of rule 9** | 3 |
| `server/c1-access/src/test/…/InMemoryPermissionRepositoryTest.java`, `InMemoryRoleRepositoryTest.java` and the tests that count permissions | change | **Adam** (rule 17), not this plan | – |

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`, tests aside while Adam adapts them).
- [x] 1. Three permissions in `InMemoryPermissionRepository` (`ea3605d`).
- [x] 2. Give them to the roles in `InMemoryRoleRepository` (`edcb87e`).
- [ ] 3. Versions of the poms (rule 9; after the Coordinator confirms them).
- [ ] 4. Hand over to Adam: state, notes for the tests, and the list of tests that count 10 permissions.
- [ ] 5. Part 2, **only after the contract of Design exists**; new plan or update of this one.

## Verification
- [ ] Every acceptance criterion of #346 checked: the three permissions exist and are given by default to the
  physician, the admissions staff and the administrator (steps 1 and 2); the check of `getActivityLog` is written
  here (done) and part 2 is either implemented or closed by Design; design agreed before the code; tests updated
  (Adam); versions; `agents/components.md` in a later `docs/` pull request (rule 23); `mvn -B verify` green; pull
  request approved by the owner of C1.

## Status
- **In progress:** nothing.
- **Next step:** step 3 (versions of the poms) once Ignacio confirms them; then step 4, the hand-over to Adam.
- **Open questions:** Design (Marcos, Denis): contract of part 2 and the final text of Q2. Coordinator (Ignacio):
  versions and merge order with #347 to #351.
- **Last update:** 04/12/2026, David (steps 1 and 2 done)

## State for Adam
- **Date:** 04/12/2026. **Commits:** step 1 `ea3605d`, step 2 `edcb87e`.
- **Build:** `mvn -B -ntp test -pl server/c1-access -am -Djacoco.skip=true` compiles; `common` 101 tests pass;
  `server/c1-access` 197 tests, **7 fail** because they have the old permissions written in: the repository now has 13
  permissions (not 10) and each role has one more at the end.
- **Tests to adapt (not touched):**
  - `InMemoryPermissionRepositoryTest.findAllReturnsTheTenPermissionsInOrder`
  - `InMemoryPermissionRepositoryTest.tc19s09aConsultAuditIsTheFifthPermissionWithItsDescription` (counts 10)
  - `InMemoryRoleRepositoryTest.eachRoleHasItsPermissions` (the 3 roles that get a permission)
  - `InMemoryRoleRepositoryTest.tc19s10OnlyTheAdministratorHasConsultAuditAsItsLastPermission` (the last permission
    of the administrator is now `GENERATE_STATISTICS`)
  - `RoleManagementServiceIntegrationTest.tc19s08ConsultAuditCanBeRevokedFromEveryRole`
- **Not run yet:** the tests of the other modules that use C1 (`client/c1-access` and C2 to C7), which may also count
  permissions.
- The tests of the new permissions (`CONSULT_OWN_METRICS`, `GENERATE_REPORTS`, `GENERATE_STATISTICS`: code,
  description, role that has each one) are new cases for the test design.
