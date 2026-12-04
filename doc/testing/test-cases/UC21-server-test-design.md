# Test design · UC21 – Global statistics (C9 v1.2.0) · #296

Table of cases for `GlobalStatisticsService` (`server/c9-statistics`). Written by Requirements (David) at the request of the team, from `doc/plans/C9-design.md` (shared rules 1 and 2, UC21) and `doc/plans/C9-server.md`, not from the code (rule 17). The JUnit tests are written from this table by another session; the implementer does not change them. To be confirmed by Testing (Adam Gouram). Fakes: C1 roles/permissions, audit recorder, `IPatientStatisticsReadService`, `IOrderStatisticsReadService`, `IAppointmentReadService`, `IExecutionStatusReadService`, `IAuditStatisticsReadService` (scripted entries); every fake records its calls.

**Fixtures:** `admin` with `GENERATE_STATISTICS`; `staff` without it. Period 2026-11-01..2026-11-30. C3: 7 active and 3 inactive patients. C4: 12 orders in the period. C5: counts by status BOOKED 5, EXECUTED 3, CANCELLED 2. C7: 4 performed procedures, 3 validated reports. Audit entries: 5 `LOGIN_OK`, 2 `LOGIN_FAILED`, 3 `ORDER_CREATED`, authors with roles `ADMIN`, `PHYSICIAN`, one author with a list of two roles, one with an empty list.

## Parameters and values
| Parameter or state | Classes | Boundaries / error guessing |
|---|---|---|
| requester | with `GENERATE_STATISTICS`; without; `null`/blank | `""`, `"   "` |
| dates | valid; `null` (each one); reversed | equal dates; the period is passed to the reads exactly as received |
| activity | all zero; some | one single `LOGIN_FAILED` entry; patients only |
| audit entries | with roles; one role; two roles; empty list; same count on two keys | ordering tie by name |

## Cases
| ID | Input / precondition | Expected result |
|---|---|---|
| TC21S-01 | `admin`, fixture above | report with period, 7 active and 3 inactive patients, 12 orders, appointments by status as given, 4 performed procedures, 3 validated reports |
| TC21S-02 | `staff` without permission | `AccessDeniedException`; audit `ACCESS_DENIED` with target `GENERATE_STATISTICS`; no read of C3, C4, C5, C7 or C1 audit; no `GLOBAL_STATISTICS_GENERATED` |
| TC21S-03 | `null` and blank requester; `staff` with `null` dates | access denied (permission before the dates) |
| TC21S-04 | `fromDate = null`, then `toDate = null` | `ValidationException` exactly "The period is required."; no read, no audit entry |
| TC21S-05 | `toDate` before `fromDate` | `ValidationException` exactly "The end date cannot be before the start date." |
| TC21S-06 | `fromDate = toDate` | valid |
| TC21S-07 | success | the five reads (`countPatients`, `countOrdersInPeriod`, `countAppointmentsByStatus`, `getExecutionStatistics`, `getAuditEntriesForStatistics`) are called once with the requester and the period received |
| TC21S-08 | audit entries 5 `LOGIN_OK`, 2 `LOGIN_FAILED` | `logins = 5`, `failedLogins = 2` |
| TC21S-09 | audit entries | `actionsByType` counts every entry by its action (including the logins) |
| TC21S-10 | entry whose author has two roles | counted once under each of the two roles in `actionsByRole` |
| TC21S-11 | entry whose author has no roles (empty list) | counted under `UNKNOWN` |
| TC21S-12 | maps | `actionsByRole` and `actionsByType` sorted by count, highest first, then by name; two keys with the same count are in alphabetical order |
| TC21S-13 | no audit entries | empty maps, `logins = 0`, `failedLogins = 0` |
| TC21S-14 | an appointment status without appointments | the status is present with 0 or absent consistently with C5's map; the report does not fail |
| TC21S-15 | everything zero | `hasActivity() == false`; audit entry still recorded; no exception |
| TC21S-16 | only patients (active or inactive) in the system | `hasActivity() == false` (patients do not count) |
| TC21S-17 | only one `LOGIN_FAILED` entry | `hasActivity() == true` |
| TC21S-18 | success, also without activity | audit `GLOBAL_STATISTICS_GENERATED` once with target `PERIOD:2026-11-01..2026-11-30`, written after the reads; the entry is not counted in its own report |
| TC21S-19 | a read throws an unexpected exception | it propagates; `GLOBAL_STATISTICS_GENERATED` is not recorded |
| TC21S-20 | the service does not use waiting time or occupancy | no read of schedules or test types (D100) |

## Doubts (to confirm before writing the tests)
- TC21S-14: whether the report map includes all statuses with 0 or only the ones C5 returns.
- Open question of #371: an entry written with author `system` counts as role `SYSTEM` only if C1 gives it in `authorRoles`; the service does not add `SYSTEM` itself (see the plan). No test asserts a `SYSTEM` role until Denis decides.

## Decisions taken while writing the tests
- TC21S-14: the report gives the map of C5 as it is; a missing status is read as 0 by the test.
- TC21S-20 checks that only the count reads of C4 and C5 are used; the service has no access to schedules or test types by construction.

## Not covered here
UC11 and UC16, the patches that supply the reads (their own designs), the client of C9 and the wiring in `Main`.
