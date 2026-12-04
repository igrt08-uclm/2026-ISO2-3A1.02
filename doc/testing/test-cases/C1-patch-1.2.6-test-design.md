# Test design · Patch of C1 1.2.6 (#346) – statistics and reports permissions, audit read for UC21

Test design of the patch (issue #346). Written by Requirements (David) at the request of the team, because Testing could not do it in time; the tests are to be confirmed by Testing (Adam Gouram). Written following the format of the [1.2.5 test design](C1-patch-1.2.5-test-design.md).

Sources: [issue #346](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/346), the [patch plan](../../plans/C1-patch-1.2.6.md) (Q1–Q8, *State for Adam*), and the diff of `feature/C1-patch-1.2.6` against `develop`.

## 1. Parameters and testing values

| Method | Parameter | Classes and testing values |
|---|---|---|
| Permission reads | Code | `CONSULT_OWN_METRICS`, `GENERATE_REPORTS`, `GENERATE_STATISTICS` (each new permission). |
| Permission order | Index | Full list of 13 codes. The three new ones are appended at indexes 10, 11 and 12. |
| Role reads | Seed role | Each of the four roles with its exact list. Each new permission is held by exactly one role. |
| Audit statistics read | Requester | Active user with `GENERATE_STATISTICS`; active user with only `CONSULT_AUDIT`; inactive user with `GENERATE_STATISTICS`; unknown user; null. |
| Audit statistics read | Period | Both days included; day before `fromDate`; day after `toDate`; `fromDate == toDate`; null dates; `toDate` before `fromDate`. |
| Audit statistics read | Author | Known user with one role; known user with two roles; `system`; unknown user. |
| Audit log consultation | Requester | Active user with `GENERATE_STATISTICS` only (the old read must still need `CONSULT_AUDIT`). |

## 2. Combination of the values

For the permission and role tables, check each new permission against each role (the permission is in one role and in no other). For the statistics read, vary one property at a time: requester state, period edge, author type. The denied cases use a fresh service with no entries, so an empty result cannot hide a leak.

## 3. Coverage

The new read has these single-condition decisions: the permission check (true in TC-C1P6-10, false in TC-C1P6-11 to TC-C1P6-13), the null-date guard (true in TC-C1P6-17, false in the rest), the order guard (true in TC-C1P6-18, false in the rest), the period check (true for days inside, false for days outside; TC-C1P6-13 covers both), and the author branches (system, unknown, known with one or two roles). Each single condition has a true and a false case, so the set covers decision, condition/decision and MC/DC for these conditions.

## 4. Test cases

Each case starts with fresh fixtures. Read-only cases leave the repositories as they were.

| ID | Input and precondition | Expected result | Test method | Postcondition | Source |
|---|---|---|---|---|---|
| TC-C1P6-01 | Code `CONSULT_OWN_METRICS` | Permission with description "Consult operational metrics about own orders" | `tcC1P601FindsConsultOwnMetricsPermission` | Read only | Q1/Q2 |
| TC-C1P6-02 | Code `GENERATE_REPORTS` | Permission with description "Generate operational reports on schedule occupancy rates" | `tcC1P602FindsGenerateReportsPermission` | Read only | Q1/Q2 |
| TC-C1P6-03 | Code `GENERATE_STATISTICS` | Permission with description "Generate global statistics and usage reports" | `tcC1P603FindsGenerateStatisticsPermission` | Read only | Q1/Q2 |
| TC-C1P6-04 | Fresh repository | 13 permissions; the first 10 unchanged; indexes 10, 11, 12 are `CONSULT_OWN_METRICS`, `GENERATE_REPORTS`, `GENERATE_STATISTICS` | `tcC1P604ThirteenPermissionsWithNewOnesAppended` | Read only | Q1 |
| TC-C1P6-05 | Seed roles | PHYSICIAN is `[ORDER_PROCEDURES, RECORD_EXECUTIONS, WRITE_REPORTS, CONSULT_OWN_METRICS]` | `tcC1P605PhysicianGetsConsultOwnMetricsLast` | Read only | Q3 |
| TC-C1P6-06 | Seed roles | ADMISSIONS_STAFF is `[MANAGE_PATIENTS, MANAGE_APPOINTMENTS, GENERATE_REPORTS]` | `tcC1P606AdmissionsStaffGetsGenerateReportsLast` | Read only | Q3 |
| TC-C1P6-07 | Seed roles | SYSTEM_ADMINISTRATOR is `[MANAGE_ROLES, CONFIGURE_SYSTEM, CONFIGURE_INTEGRATIONS, CONSULT_AUDIT, GENERATE_STATISTICS]` | `tcC1P607AdministratorGetsGenerateStatisticsLast` | Read only | Q3 |
| TC-C1P6-08 | Seed roles | PATIENT stays `[USE_PATIENT_PORTAL]`; each new permission is held by exactly one role | `tcC1P608NewPermissionsBelongToOneRoleOnly` | Read only | Q3 |
| TC-C1P6-09 | Active user with `GENERATE_STATISTICS` in the role repository | Entries of the period are returned | `tcC1P609AllowedReadReturnsEntriesOfThePeriod` | Nothing registered in the audit log | Q7 |
| TC-C1P6-10 | Active user with only `CONSULT_AUDIT` | `AccessDeniedException`; one `AUDIT_ACCESS_DENIED` on `GENERATE_STATISTICS` | `tcC1P610ConsultAuditAloneIsDenied` | Only the denial is registered | Q7 |
| TC-C1P6-11 | Inactive user with `GENERATE_STATISTICS`; unknown user; null requester | `AccessDeniedException`; one denial registered each time | `tcC1P611InactiveUnknownOrNullRequesterIsDenied` | Only the denial is registered | Q7 |
| TC-C1P6-12 | Entries on the day before, on `fromDate` at 00:00, on `toDate` at 23:59 and on the day after | Only the entries of `fromDate` and `toDate` (both included) are returned | `tcC1P612PeriodIncludesBothEndDays` | Read only | Q7 |
| TC-C1P6-13 | Entry by `system` | Roles of the author are `["SYSTEM"]` | `tcC1P613SystemAuthorHasSystemRole` | Read only | Q7 |
| TC-C1P6-14 | Entry by a user not in the account repository | Roles of the author are an empty list | `tcC1P614UnknownAuthorHasNoRoles` | Read only | Q7 |
| TC-C1P6-15 | Entry by a user with two roles | Roles of the author are both ids | `tcC1P615AuthorWithTwoRolesGetsBoth` | Read only | Q7 |
| TC-C1P6-16 | Null `fromDate` or null `toDate` | `ValidationException`; nothing registered | `tcC1P616NullDateIsValidationError` | Nothing registered | Q7 |
| TC-C1P6-17 | `toDate` before `fromDate` | `ValidationException`; nothing registered | `tcC1P617EndBeforeStartIsValidationError` | Nothing registered | Q7 |
| TC-C1P6-18 | Denied requester with null dates | `AccessDeniedException`, not `ValidationException` (permission is checked first) | `tcC1P618PermissionIsCheckedBeforeDates` | Only the denial is registered | Q7 |
| TC-C1P6-19 | Active user with only `GENERATE_STATISTICS` calls the old `getActivityLog` | `AccessDeniedException` (the old read still needs `CONSULT_AUDIT`) | `tcC1P619ActivityLogStillNeedsConsultAudit` | Only the denial is registered | Q7 |
| TC-C1P6-21 | Three entries on three days saved in the real `InMemoryAuditLogRepository` | The summaries come newest first, as the contract says (the shared fake does not sort) | `tcC1P621EntriesComeNewestFirst` | Read only | Q7 |
| TC-C1P6-20 | Any summary | Only the getters `timestamp`, `action` and `authorRoles`; the list of roles cannot be changed | `tcC1P620SummaryHasNoUsernameAndIsUnmodifiable` | Read only | Q7 |

Existing cases also check the permission order and the audit permission (TC19S-09a) with 13 permissions, and the roles of the four seed roles (TC18S-03), after the changes in section 5.

## 5. Findings and scope

### Changed expected values (existing tests, minimal change)

| Test | Old → new | Source |
|---|---|---|
| `InMemoryPermissionRepositoryTest.findAllReturnsTheTenPermissionsInOrder` | 10 → 13; three codes appended at the end | Q1 |
| `InMemoryPermissionRepositoryTest.tc19s09aConsultAuditIsTheFifthPermissionWithItsDescription` | list size 10 → 13 | Q1 |
| `InMemoryRoleRepositoryTest.eachRoleHasItsPermissions` (3 rows) | PHYSICIAN + `CONSULT_OWN_METRICS`; ADMISSIONS_STAFF + `GENERATE_REPORTS`; SYSTEM_ADMINISTRATOR + `GENERATE_STATISTICS` | Q3 |
| `InMemoryRoleRepositoryTest.tc19s10OnlyTheAdministratorHasConsultAuditAsItsLastPermission` | the last permission of the administrator is now `GENERATE_STATISTICS`; the check is on the one before it (`CONSULT_AUDIT`) | Q3 |
| `RoleManagementServiceIntegrationTest.tc19s08ConsultAuditCanBeRevokedFromEveryRole` | the administrator keeps `GENERATE_STATISTICS` after `CONSULT_AUDIT` is revoked | Q3 |

### Not defined and documentation notes

- The Javadoc of `IAuditStatisticsReadService` says the entries come newest first. The code does not sort them: it relies on `InMemoryAuditLogRepository.find`, which sorts. The fake repository used in the unit tests does not sort, so no unit test checks the order. Implementation owns the decision.
- Blank usernames have no behaviour specified; no assertion is made.
- The confirmation of Denis (UC21) for the contract of part 2 is still open in the plan (Q7).
