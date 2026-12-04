# Plan – Patch of C1 1.2.6 (#346)

| | |
|---|---|
| **Issue** | #346 (patch of C1 *Access and security* needed by UC11, UC16 and UC21 of C9) · assigned to David on 04/12/2026, because Javier is not available · branch `feature/C1-patch-1.2.6` (from `develop` `2233538`) |
| **Use case** | none: it is a PATCH of C1 (D-014, D-032). It adds no use case |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner (Ignacio). `server-c1-access` `1.2.6`; `common` raises MINOR only if a contract is added (part 2) |
| **Specification** | #346, #287 (C9), #294 and #344 (agreed on 03/12/2026) |
| **Design** | part 1 needs none. Part 2 (a read of the audit log with the role of each author): contract proposed by Design (Marcos) on 04/12/2026, see Q7; Denis' confirmation for UC21 is open |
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
- So the issue is not closed without code. Part 2 uses the contract of Design (Q7).

## Questions and answers
- **Q1 – Order of the permissions.** **A (proposed):** at the end, after `WRITE_REPORTS`: `CONSULT_OWN_METRICS`,
  `GENERATE_REPORTS`, `GENERATE_STATISTICS`. Indexes already used do not move, as in the previous patches.
- **Q2 – Descriptions.** **A (Design, Marcos, 04/12/2026):** `CONSULT_OWN_METRICS`: "Consult operational metrics about
  own orders"; `GENERATE_REPORTS`: "Generate operational reports on schedule occupancy rates";
  `GENERATE_STATISTICS`: "Generate global statistics and usage reports". Applied in `edbc5bb`.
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
- **Q7 – Part 2: contract. (proposed by Design, Marcos, 04/12/2026; Denis to confirm for UC21)** **A:** a read-only
  contract in `common.access.contracts`, implemented by `AuditService` (it already has `auditLogRepository`,
  `userAccountRepository` and `roleRepository`, so its constructor does not change):
  - View `AuditActivitySummary` in `common.access.domain`, not stored: `LocalDateTime timestamp`, `String action`,
    `List<String> authorRoles` (role ids of the author; `["SYSTEM"]` for `"system"`; empty if the author is
    unknown). It has **no username**, to keep the privacy rule of #294.
  - Interface `IAuditStatisticsReadService`:
    `List<AuditActivitySummary> getAuditEntriesForStatistics(String requester, LocalDate fromDate, LocalDate toDate)
    throws AccessDeniedException, ValidationException`.
  - **Permission and audit:** an active user with `GENERATE_STATISTICS` (not `CONSULT_AUDIT`). A denial is registered
    as `AUDIT_ACCESS_DENIED` with target `GENERATE_STATISTICS`. A success registers nothing (C9 registers
    `GLOBAL_STATISTICS_GENERATED`). `null` dates or `toDate` before `fromDate` give `ValidationException`.
- **Q8 – Part 2: version of `common`.** **A (proposed):** a contract is added without breaking any, so `common` goes
  MINOR over the version on `develop` when the patch is merged (D-036), to be confirmed by the Coordinator with the
  merge order. Open: the id of the role of a user with several roles, and what `action` text is used (the existing
  `AuditLog.getAction()`).

## Files
| File | Action | What | Step |
|---|---|---|---|
| `server/c1-access/src/main/java/es/uclm/esi/iso2/server/access/persistence/InMemoryPermissionRepository.java` | change | three constants with Javadoc and the list `permissions` (Q1, Q2) | 1 |
| `server/c1-access/src/main/java/es/uclm/esi/iso2/server/access/persistence/InMemoryRoleRepository.java` | change | the permission of each role (Q3) | 2 |
| `pom.xml`, `server/c1-access/pom.xml` | change | version of `server-c1-access` (Q5) — **needs the yes of rule 9** | 3 |
| `common/src/main/java/es/uclm/esi/iso2/common/access/domain/AuditActivitySummary.java` | create | the view of Q7 | 5 |
| `common/src/main/java/es/uclm/esi/iso2/common/access/contracts/IAuditStatisticsReadService.java` | create | the interface of Q7 with its Javadoc | 5 |
| `server/c1-access/src/main/java/es/uclm/esi/iso2/server/access/service/AuditService.java` | change | `implements` the interface; the read of Q7 | 6 |
| `common/pom.xml` (and `pom.xml`) | change | version of `common` (Q8) — **needs the yes of rule 9** | 7 |
| `server/c1-access/src/test/…/InMemoryPermissionRepositoryTest.java`, `InMemoryRoleRepositoryTest.java` and the tests that count permissions | change | **Adam** (rule 17), not this plan | – |

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`, tests aside while Adam adapts them).
- [x] 1. Three permissions in `InMemoryPermissionRepository` (`ea3605d`).
- [x] 2. Give them to the roles in `InMemoryRoleRepository` (`edcb87e`).
- [x] 3. Versions of the poms (rule 9): `server-c1-access` `1.2.6-SNAPSHOT` (`432cb22`; confirmed by Ignacio to David, 04/12/2026).
- [x] 4. Hand over to Adam: state, notes for the tests, and the list of tests that count 10 permissions (*State for Adam* below).
- [x] 5. Part 2, `common`: the view and the interface of Q7 (`5398740`; David's yes 04/12/2026; Denis' confirmation still open).
- [x] 6. Part 2, `AuditService` implements the interface (Q7) (`dd77fe5`).
- [x] 7. Version of `common` `1.24.0-SNAPSHOT` → `1.25.0-SNAPSHOT` (`432cb22`; same confirmation). If another patch (#337, #347 to #351) merges first with the same MINOR, the number of `common` is changed when this one is merged.

## Verification
- [ ] Every acceptance criterion of #346 checked: the three permissions exist and are given by default to the
  physician, the admissions staff and the administrator (steps 1 and 2); the check of `getActivityLog` is written
  here (done) and part 2 is either implemented or closed by Design; design agreed before the code; tests updated
  (Adam); versions; `agents/components.md` in a later `docs/` pull request (rule 23); `mvn -B verify` green; pull
  request approved by the owner of C1.

## Status
- **In progress:** nothing.
- **Next step:** review of the pull request #371 and approval of the Coordinator (owner of C1, D-036). The tests are done
  (the 7 existing tests adapted and the tests of the new read written by Requirements, to be confirmed by Testing) and
  Denis confirmed the contract of part 2 (04/12/2026). Rule 24 report: 0 CPD, 0 PMD and 0 SpotBugs findings.
- **Open questions:** Design (Marcos, Denis): should a failed login typed with the username `system` count as role
  `SYSTEM` or as unknown? (`rolesOf` compares the text of the author.) Decision entry for the new audit read (box D).
- **Last update:** 04/12/2026, David (all steps done; waiting for the tests). `develop` merged into the branch (`280da81`).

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
- **Other modules (04/12/2026):** all the other modules pass with the new permissions, `common` and C2 to C7 of the
  server, the clients of C2 to C7, and `client-c1-access` (138 tests, which Maven skips while `server-c1-access` fails;
  run with `-pl client/c1-access -am -Dmaven.test.failure.ignore=true`). The only failures are the 7 above.
- The tests of the new permissions (`CONSULT_OWN_METRICS`, `GENERATE_REPORTS`, `GENERATE_STATISTICS`: code,
  description, role that has each one) are new cases for the test design.
- **Part 2 (steps 5 and 6, `5398740`, `dd77fe5`):** new in `common`: `AuditActivitySummary` and
  `IAuditStatisticsReadService`; new in `AuditService`: `getAuditEntriesForStatistics`. Same build as before: 7 tests
  fail (the ones above), none new, `common` 101 pass. Cases for the test design of the new read:
  - Denied without `GENERATE_STATISTICS` (also with `CONSULT_AUDIT` only, and for an inactive or unknown user):
    `AccessDeniedException` and one `AUDIT_ACCESS_DENIED` on `GENERATE_STATISTICS`.
  - Allowed: nothing is registered; the entries of the period (both days included) with the roles of the author;
    `system` gives `["SYSTEM"]`; an unknown author gives an empty list; a user with two roles gives both ids.
  - `null` dates and `toDate` before `fromDate`: `ValidationException`; the permission is checked first, so a denied
    requester with bad dates gets `AccessDeniedException`.
  - The summary has no username or target; its list of roles cannot be changed.
  - Order: the newest first, as the Javadoc says. The code does not sort; `InMemoryAuditLogRepository.find` already
    does (`NEWEST_FIRST`).
