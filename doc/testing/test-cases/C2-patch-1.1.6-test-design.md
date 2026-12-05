# C2 1.1.6 — reads for C9 (CONSULT_OWN_METRICS, GENERATE_REPORTS) and internal test type reader for C8 (#347)

Written by Requirements (David) at the request of the team, from the plan and the contract and not from the code, following lesson T.04 and rule 17 (the tests are written from this table; the implementer does not change them). To be confirmed by Testing (Adam Gouram).

The [approved patch plan](../../plans/C2-patch-1.1.6.md) (Q1–Q6 and E-Q1–E-Q2), the [issue #347](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/347), and the C8 design (Q5: the Timer reads a test type without a user) supply the expected results. Implementation reference for structural coverage: `cda9d93` (permission), `3255b15` (reader).

## 1. Parameter classes

| Parameter | Equivalence classes and representatives | Limit Val. | Conjecture (error guessing) |
|---|---|---|---|
| `requester` (test types, schedules) | Active user with `CONSULT_OWN_METRICS` only (`metrics`); active user with `GENERATE_REPORTS` only (`reports`); inactive user with one of them (`metricsOff`, `reportsOff`); unknown user with no permissions (`nobody`) | Zero of the two new permissions | The new check accepts the permission on the policies or priorities too, or accepts an inactive user, or denies without registering |
| `requester` (policies, priorities) | `metrics`, `reports` | Permission not in the group | The new permissions open the appointment policies or priorities (Q1) |
| `requester` (writes) | `metrics`, `reports` | Permission not in the write group | A write accepts the new permissions instead of `CONFIGURE_SYSTEM` |
| `testTypeId` (reader) | Known id (`CT-HEAD`); unknown id (`MR-KNEE`); `null`; empty `""`; spaces only `"   "` | Length 0, spaces only, absent | Blank id reaches the repository, or an unknown id throws instead of returning `null` |
| Audit (reader) | Nothing saved yet; test type saved | Audit size unchanged | The reader registers a success or a denial |

## 2. Combinations and fixtures

Each test method starts with fresh state (`@BeforeEach`) and exercises a single input/scenario. Audit assertions compare the audit list before and after the Act step. The fake `FakeRoleManagementService` gets the users `metrics`, `metricsOff`, `reports` and `reportsOff` (one active and one inactive account per new permission, as in the plan).

## 3. Decision, condition/decision and MC/DC coverage

| Changed decision | Witnesses |
|---|---|
| `hasMetricsPermission(requester)` inside `checkReadPermission` (group TEST_TYPE or SCHEDULE) | `TC-C2P6-01` (`metrics`) and `TC-C2P6-02` (`reports`) pass; `TC-C2P6-04` (inactive) and `TC-C2P6-06` (`nobody`) are denied. `TC-C2P6-03` isolates the group test: the same user is denied on APPOINTMENT_POLICY and PRIORITY. |
| `hasMetricsPermission(requester)` inside `checkTestTypeReadPermission` | `TC-C2P6-01` (`getTestType` passes with `metrics`), `TC-C2P6-06` (denied with none). |
| `blank(testTypeId) ? null : testTypes.findById(...)` in `getTestTypeForNotifications` | `TC-C2P6-07` (known id, false branch) vs. `TC-C2P6-09` (blank, true branch); `TC-C2P6-08` (unknown id, `findById` gives `null`). |

## 4. Test cases

One JUnit 6 (`org.junit.jupiter`) `@Test` method per ID (a `@ParameterizedTest` only where the same case runs for several requesters or values). `@DisplayName` starts with the case ID.

| ID | Class and method | Fixture and input | Expected result, audit and postcondition |
|---|---|---|---|
| TC-C2P6-01 | `SystemParameterServiceTest.ConsultOwnMetricsReadTests.metricsUserReadsTestTypesAndSchedulesWithoutAudit` | One test type and one schedule saved by admin; requester `metrics` | `getTestTypes`, `getTestType` and `getSchedules` return the same as the admin; audit unchanged. |
| TC-C2P6-02 | `SystemParameterServiceTest.ConsultOwnMetricsReadTests.reportsUserReadsTestTypesAndSchedulesWithoutAudit` | Same as TC-C2P6-01; requester `reports` | Same results as TC-C2P6-01; audit unchanged. |
| TC-C2P6-03 | `SystemParameterServiceTest.ConsultOwnMetricsReadTests.newPermissionsCannotReadPoliciesOrPriorities` (`@ParameterizedTest`, `metrics`, `reports`) | One policy and one priority saved by admin | Throws `AccessDeniedException` on `getAppointmentPolicies` and on `getPriorities`; audit gets `(requester, PARAMETER_ACCESS_DENIED, APPOINTMENT_POLICY)` and `(requester, PARAMETER_ACCESS_DENIED, PRIORITY)`. |
| TC-C2P6-04 | `SystemParameterServiceTest.ConsultOwnMetricsReadTests.inactiveMetricsUserIsDeniedAndAudited` | Requester `metricsOff` (inactive, `CONSULT_OWN_METRICS`) | `getTestTypes` and `getSchedules` throw `AccessDeniedException`; audit gets `(metricsOff, PARAMETER_ACCESS_DENIED, TEST_TYPE)` and `(metricsOff, PARAMETER_ACCESS_DENIED, SCHEDULE)`. |
| TC-C2P6-05 | `SystemParameterServiceTest.ConsultOwnMetricsReadTests.newPermissionsCannotWrite` (`@ParameterizedTest`, `metrics`, `reports`) | Requester with the new permission only; one write each: `createTestType`, `saveSchedule`, `deactivateSchedule`, `deactivateTestType` | Each throws `AccessDeniedException`; the stored test type and schedule do not change; audit gets one `PARAMETER_ACCESS_DENIED` per write. |
| TC-C2P6-06 | `SystemParameterServiceTest.ConsultOwnMetricsReadTests.unknownUserStillDeniedOnTestTypesAndSchedules` | Requester `nobody` (no permissions) | `getTestTypes`, `getTestType`, `getSchedules` throw `AccessDeniedException`, each audited with its group (`TEST_TYPE`, `SCHEDULE`). |
| TC-C2P6-07 | `SystemParameterServiceTest.TestTypeNotificationReaderTests.readerGivesSavedTestType` | `CT-HEAD` saved by admin; reader `ITestTypeReader` | Returns the same test type as `getTestType(ADMIN, "CT-HEAD")`. |
| TC-C2P6-08 | `SystemParameterServiceTest.TestTypeNotificationReaderTests.readerGivesNullForUnknownId` | Id `MR-KNEE` (not saved) | Returns `null`; no exception. |
| TC-C2P6-09 | `SystemParameterServiceTest.TestTypeNotificationReaderTests.readerGivesNullForBlankId` (`@ParameterizedTest`, `null`, `""`, `"   "`) | `CT-HEAD` saved | Returns `null`; no exception. |
| TC-C2P6-10 | `SystemParameterServiceTest.TestTypeNotificationReaderTests.readerRegistersNothingInAudit` | `CT-HEAD` saved; calls with known, unknown and blank ids | Audit list is equal before and after the three calls (no success, no denial). |

## 5. Undefined cases and open questions

- **Q7 (Design, Marcos):** keep the small change or close #347 without code. The tests are written for the change as it is in the branch; if the change is closed, the cases are not needed.
- **Not asserted:** the reads of the policies and the priorities for `reports`/`metrics` beyond TC-C2P6-03; the protocols (not in the plan).
- **No change to earlier expectations:** `TC17S-01`–`TC17S-73` and the existing `common` and `server-c2-configuration` tests remain unchanged. Only the fake `FakeRoleManagementService` gets the four new accounts.
