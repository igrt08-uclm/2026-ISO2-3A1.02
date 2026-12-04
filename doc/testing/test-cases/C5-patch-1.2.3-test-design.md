# Test design · C5 1.2.3 · Read-only reads of appointments for UC08, UC11, UC16, UC02 and UC21 (#350)

Written by Requirements (David) at the request of the team, from the plan and the contract and not from the code, following lesson T.04 and rule 17 (the tests are written from this table; the implementer does not change them). To be confirmed by Testing (Adam Gouram). Sources: [#350](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/350), [patch plan Q1–Q9, Cases to cover and Extension](../../plans/C5-patch-1.2.3.md), and `common` 1.28.0-SNAPSHOT contracts (`IAppointmentReadService`, `IReminderAppointmentReader`). Fixture, audit and slot conventions follow the [C5 1.2.2](C5-patch-1.2.2-test-design.md) design.

## 1. Parameters and testing values

| Parameter | Equivalence classes and representatives | Limit Val. | Conjeture (error guessing) |
|---|---|---|---|
| Effective grant | `ORDER_PROCEDURES` (own orders), `MANAGE_APPOINTMENTS` (manager), `CONSULT_OWN_METRICS`, `GENERATE_REPORTS`, `GENERATE_STATISTICS`; denied: only `USE_PATIENT_PORTAL`, only `MANAGE_APPOINTMENTS` for the metric reads, unknown user `nobody` | One required grant vs. one unrelated grant vs. none | `MANAGE_APPOINTMENTS` could be accepted by the metric reads, or `ORDER_PROCEDURES` by the period reads. |
| Scheduling need | Need with `BOOKED` appointment, `RESCHEDULED`, `EXECUTED`, only `CANCELLED`, rebooked after a cancellation (old `CANCELLED` + new `BOOKED`); unknown `NEED-9999`; `null`, `""`, `"   "` | Empty and blank ids | A cancelled appointment could be returned as the current one. |
| Physician of the appointment | `DR-A` (owner of the need), `DR-B` (other physician) | Owner vs. not owner | A physician could read the appointments of another physician (Q2). |
| Appointment status | `BOOKED`, `RESCHEDULED`, `EXECUTED`, `CANCELLED` | Each status alone and all four together | `CANCELLED` could leak into the UC11 result, or a status could be missing from the UC21 count. |
| Date of the period | Days inside, on the first and last day, outside; period of 1 day, 31 days, more than 31 days | First and last day, reversed dates | Last day could be excluded (time of day), or a period longer than 31 days could be rejected. |
| Filters of the period | No filter (`null`, blank), `TT-01` only, `ROOM-1` only, both | Blank string vs. `null` | A blank filter could match nothing. |

## 2. Combination of values

Use fresh in-memory repositories (`AppointmentRepositoryFake`, `InMemoryAppointmentRepository`), a fixed clock, and the recording test doubles (`FakeRoleManagementService`, `RecordingAuditRecorder`) per test. Each permission case isolates one grant against valid data (each-use combination). Snapshot the audit log before each read.

## 3. Decision coverage (ownership and permission)

| Decision | Outcomes and cases |
|---|---|
| `checkAnyPermission` in `findActiveAppointmentByNeed` (`ORDER_PROCEDURES` or `MANAGE_APPOINTMENTS`) | T → `TC-C5P3-03`, `TC-C5P3-04`; F → `TC-C5P3-01`, `TC-C5P3-02` |
| Owner filter (`manager \|\| requester.equals(physician)`) | manager T → `TC-C5P3-13`; not manager and owner T → `TC-C5P3-03`; not manager and foreign F → `TC-C5P3-12` (empty) |
| `CANCELLED` filter (`status != CANCELLED`) | `CANCELLED` (F) → `TC-C5P3-07`; `BOOKED`, `RESCHEDULED`, `EXECUTED` (T) → `TC-C5P3-05`, `TC-C5P3-06` |
| Period check (`toDate.isBefore(fromDate)`) | T → `TC-C5P3-31`; F → `TC-C5P3-24`, `TC-C5P3-29` |
| Reader window (`from <= start < to`) | start = `from` (T) → `TC-C5P3-38`; start = `to` (F) → `TC-C5P3-38` |

## 4. Cases, outputs and postconditions

Each ID identifies one JUnit 6 method whose `@DisplayName` starts with the ID. Denial means `AccessDeniedException` carrying the requester and exactly one `APPOINTMENT_ACCESS_DENIED` entry on the resource `appointments`, with no state change. A successful read adds zero audit entries (Q3). Results that return lists are sorted by start and then by id (Q5).

| ID | Inputs and operation | Preconditions | Expected result | Postconditions | JUnit class and method |
|---|---|---|---|---|---|
| TC-C5P3-01 | `findActiveAppointmentByNeed("portalUser", "NEED-0001")` | `portalUser` has only `USE_PATIENT_PORTAL`; `NEED-0001` has a `BOOKED` appointment of `DR-A` | `AccessDeniedException("portalUser")` | 1 `APPOINTMENT_ACCESS_DENIED` on `"appointments"`; repository unchanged | `AppointmentReadServiceTest.findActiveByNeedDeniesWithoutOrderOrManagerPermission` |
| TC-C5P3-02 | `findActiveAppointmentByNeed("nobody", "NEED-0001")` | `nobody` has no permissions | `AccessDeniedException("nobody")` | 1 `APPOINTMENT_ACCESS_DENIED` on `"appointments"` | `AppointmentReadServiceTest.findActiveByNeedDeniesUnknownUser` |
| TC-C5P3-03 | `findActiveAppointmentByNeed("drA", "NEED-0001")` | `drA` has `ORDER_PROCEDURES`; `drA` is the physician of the `BOOKED` appointment | Returns that appointment | No audit | `AppointmentReadServiceTest.findActiveByNeedAllowsOrderProcedures` |
| TC-C5P3-04 | `findActiveAppointmentByNeed("admissions", "NEED-0001")` | `admissions` has `MANAGE_APPOINTMENTS`; the appointment belongs to `DR-A` | Returns that appointment | No audit | `AppointmentReadServiceTest.findActiveByNeedAllowsManageAppointments` |
| TC-C5P3-05 | Same as TC-C5P3-03, the need has a `RESCHEDULED` appointment | `drA` has `ORDER_PROCEDURES` | Returns the `RESCHEDULED` appointment | No audit | `AppointmentReadServiceTest.findActiveByNeedReturnsRescheduled` |
| TC-C5P3-06 | Same as TC-C5P3-03, the need has an `EXECUTED` appointment | `drA` has `ORDER_PROCEDURES` | Returns the `EXECUTED` appointment | No audit | `AppointmentReadServiceTest.findActiveByNeedReturnsExecuted` |
| TC-C5P3-07 | `findActiveAppointmentByNeed("drA", "NEED-0002")` | `NEED-0002` has only a `CANCELLED` appointment | Empty | No audit | `AppointmentReadServiceTest.findActiveByNeedWithOnlyCancelledIsEmpty` |
| TC-C5P3-08 | Same as TC-C5P3-03 on `NEED-0003` | `NEED-0003` has a `CANCELLED` appointment (`APT-0010`) and then a new `BOOKED` one (`APT-0011`) | Returns `APT-0011` | No audit | `AppointmentReadServiceTest.findActiveByNeedReturnsRebookedAppointment` |
| TC-C5P3-09 | `findActiveAppointmentByNeed("drA", "NEED-9999")` | No appointment of that need | Empty | No audit | `AppointmentReadServiceTest.findActiveByNeedUnknownIsEmpty` |
| TC-C5P3-10 | `findActiveAppointmentByNeed("drA", null)` | `drA` has `ORDER_PROCEDURES` | `ValidationException` with `["The scheduling need is required"]` | No audit | `AppointmentReadServiceTest.findActiveByNeedRejectsNullNeedId` |
| TC-C5P3-11 | `findActiveAppointmentByNeed("drA", "   ")` | `drA` has `ORDER_PROCEDURES` | `ValidationException` with `["The scheduling need is required"]` | No audit | `AppointmentReadServiceTest.findActiveByNeedRejectsBlankNeedId` |
| TC-C5P3-12 | `findActiveAppointmentByNeed("drB", "NEED-0001")` | `drB` has only `ORDER_PROCEDURES`; the appointment belongs to `DR-A` | Empty (foreign need) | No audit | `AppointmentReadServiceTest.findActiveByNeedHidesForeignNeedFromOrderProcedures` |
| TC-C5P3-13 | Same as TC-C5P3-12 with `MANAGE_APPOINTMENTS` | `drB` has `MANAGE_APPOINTMENTS` | Returns the appointment of `DR-A` | No audit | `AppointmentReadServiceTest.findActiveByNeedManagerSeesForeignNeed` |
| TC-C5P3-14 | `findAppointmentsByNeedIds("portalUser", ["NEED-0001"])` | `portalUser` has only `USE_PATIENT_PORTAL` | `AccessDeniedException("portalUser")` | 1 `APPOINTMENT_ACCESS_DENIED` on `"appointments"` | `AppointmentReadServiceTest.findByNeedIdsDeniesWithoutConsultOwnMetrics` |
| TC-C5P3-15 | `findAppointmentsByNeedIds("drA", ["NEED-0001", "NEED-0002"])` | `NEED-0001` has a `BOOKED` appointment of `DR-A`; `NEED-0002` has a `CANCELLED` one of `DR-A` | Only the `BOOKED` appointment | No audit | `AppointmentReadServiceTest.findByNeedIdsReturnsOnlyNotCancelled` |
| TC-C5P3-16 | `findAppointmentsByNeedIds("drB", ["NEED-0001"])` | `drB` has `CONSULT_OWN_METRICS`; `NEED-0001` belongs to `DR-A` | Empty; never the appointment of `DR-A` | No audit | `AppointmentReadServiceTest.findByNeedIdsNeverReturnsForeignAppointments` |
| TC-C5P3-17 | `findAppointmentsByNeedIds("drA", ["NEED-0001", "NEED-9999"])` | `NEED-9999` has no appointment | Only the appointment of `NEED-0001` | No audit | `AppointmentReadServiceTest.findByNeedIdsIgnoresUnknownNeeds` |
| TC-C5P3-18 | `findAppointmentsByNeedIds("drA", [])` | `drA` has `CONSULT_OWN_METRICS` | Empty list | No audit | `AppointmentReadServiceTest.findByNeedIdsEmptyListGivesEmpty` |
| TC-C5P3-19 | `findAppointmentsByNeedIds("drA", null)` | `drA` has `CONSULT_OWN_METRICS` | `ValidationException` with `["The scheduling needs are required"]` | No audit | `AppointmentReadServiceTest.findByNeedIdsRejectsNullList` |
| TC-C5P3-20 | `findAppointmentsByNeedIds("drA", ["NEED-0003", "NEED-0001"])` | Two appointments of `DR-A` with different starts | Sorted by start, then by id | No audit | `AppointmentReadServiceTest.findByNeedIdsSortedByStartThenId` |
| TC-C5P3-21 | `findAppointmentsByNeedIds("admissions", ["NEED-0001"])` | `admissions` has only `MANAGE_APPOINTMENTS` | `AccessDeniedException("admissions")` | 1 `APPOINTMENT_ACCESS_DENIED` on `"appointments"` | `AppointmentReadServiceTest.findByNeedIdsDeniesManageAppointmentsAlone` |
| TC-C5P3-22 | `findAppointmentsInPeriod("portalUser", from, to, null, null)` | `portalUser` has only `USE_PATIENT_PORTAL` | `AccessDeniedException("portalUser")` | 1 `APPOINTMENT_ACCESS_DENIED` on `"appointments"` | `AppointmentReadServiceTest.findInPeriodDeniesWithoutGenerateReports` |
| TC-C5P3-23 | `findAppointmentsInPeriod("reports", from, to, null, null)` | `reports` has `GENERATE_REPORTS`; the period has `BOOKED`, `RESCHEDULED`, `EXECUTED` and `CANCELLED` appointments | All four, in every state | No audit | `AppointmentReadServiceTest.findInPeriodReturnsEveryState` |
| TC-C5P3-24 | Period `[2026-12-01, 2026-12-03]`, appointments on 12-01 at 08:00 and on 12-03 at 23:30 | `reports` has `GENERATE_REPORTS` | Both appointments (first and last day included) | No audit | `AppointmentReadServiceTest.findInPeriodIncludesBothEndDays` |
| TC-C5P3-25 | `findAppointmentsInPeriod("reports", from, to, "TT-01", null)` | Appointments of `TT-01` and `TT-02` in the period | Only the `TT-01` ones | No audit | `AppointmentReadServiceTest.findInPeriodFiltersByTestType` |
| TC-C5P3-26 | `findAppointmentsInPeriod("reports", from, to, null, "ROOM-1")` | Appointments in `ROOM-1` and `ROOM-2` | Only the `ROOM-1` ones | No audit | `AppointmentReadServiceTest.findInPeriodFiltersByRoom` |
| TC-C5P3-27 | `findAppointmentsInPeriod("reports", from, to, "TT-01", "ROOM-1")` | Four appointments mixing both fields | Only the one that matches both | No audit | `AppointmentReadServiceTest.findInPeriodFiltersByTestTypeAndRoom` |
| TC-C5P3-28 | `findAppointmentsInPeriod("reports", from, to, "  ", "")` | Any appointments in the period | Same as no filter: all of the period | No audit | `AppointmentReadServiceTest.findInPeriodBlankFiltersMeanNoFilter` |
| TC-C5P3-29 | Period of 60 days | `reports` has `GENERATE_REPORTS`; an appointment in the middle | Allowed; returns the appointment | No audit | `AppointmentReadServiceTest.findInPeriodAllowsLongPeriod` |
| TC-C5P3-30 | `findAppointmentsInPeriod("reports", null, to, null, null)` and `(… , from, null, …)` | `reports` has `GENERATE_REPORTS` | `ValidationException` with `["The period is required."]` (both calls) | No audit | `AppointmentReadServiceTest.findInPeriodRejectsMissingDate` |
| TC-C5P3-31 | `findAppointmentsInPeriod("reports", 12-03, 12-01, null, null)` | `reports` has `GENERATE_REPORTS` | `ValidationException` with `["The end date cannot be before the start date."]` | No audit | `AppointmentReadServiceTest.findInPeriodRejectsReversedDates` |
| TC-C5P3-32 | `findAppointmentsInPeriod("portalUser", null, null, null, null)` | `portalUser` has only `USE_PATIENT_PORTAL` | `AccessDeniedException` (permission before dates) | 1 `APPOINTMENT_ACCESS_DENIED` on `"appointments"` | `AppointmentReadServiceTest.findInPeriodChecksPermissionBeforeDates` |
| TC-C5P3-33 | `countAppointmentsByStatus("portalUser", from, to)` | `portalUser` has only `USE_PATIENT_PORTAL` | `AccessDeniedException("portalUser")` | 1 `APPOINTMENT_ACCESS_DENIED` on `"appointments"` | `AppointmentReadServiceTest.countDeniesWithoutGenerateStatistics` |
| TC-C5P3-34 | `countAppointmentsByStatus("stats", from, to)` with no appointment in the period | `stats` has `GENERATE_STATISTICS` | Map with the four statuses, each with 0 | No audit | `AppointmentReadServiceTest.countReturnsEveryStatusWithZero` |
| TC-C5P3-35 | `countAppointmentsByStatus("stats", 12-01, 12-03)` | Two `BOOKED` (12-01 and 12-03), one `CANCELLED` (12-02) and one `EXECUTED` (12-01) inside the period; one `CANCELLED` on 11-30 and one `EXECUTED` on 12-04 outside | `BOOKED` 2, `CANCELLED` 1, `EXECUTED` 1 (days outside are not counted; both end days included) | No audit | `AppointmentReadServiceTest.countCountsByStartDateBothIncluded` |
| TC-C5P3-45 | `countAppointmentsByStatus("portalUser", null, null)` | `portalUser` has only `USE_PATIENT_PORTAL` | `AccessDeniedException` (not `ValidationException`: the permission is checked before the period) | 1 `APPOINTMENT_ACCESS_DENIED` | `AppointmentReadServiceTest.countChecksPermissionBeforePeriod` |
| TC-C5P3-46 | `countAppointmentsByStatus("stats", 12-01, null)` | `stats` has `GENERATE_STATISTICS` | `ValidationException("The period is required.")` | No audit | `AppointmentReadServiceTest.countRejectsMissingEndDate` |
| TC-C5P3-36 | `countAppointmentsByStatus("stats", 12-03, 12-01)` and with a missing date | `stats` has `GENERATE_STATISTICS` | `ValidationException` (reversed: `"The end date cannot be before the start date."`; missing: `"The period is required."`) | No audit | `AppointmentReadServiceTest.countRejectsBadPeriod` |
| TC-C5P3-37 | `findAppointmentsStartingBetween(from, to)` with one appointment in each state, all starting inside the window | Appointments `BOOKED`, `RESCHEDULED`, `EXECUTED`, `CANCELLED` | Only `BOOKED` and `RESCHEDULED` | No audit, no permission asked | `AppointmentReadServiceTest.startingBetweenReturnsOnlyBookedAndRescheduled` |
| TC-C5P3-38 | `findAppointmentsStartingBetween(08:00, 09:00)` | Appointments starting at 08:00 (`BOOKED`) and at 09:00 (`BOOKED`) | Only the one at 08:00 (lower bound in, upper bound out) | No audit | `AppointmentReadServiceTest.startingBetweenIncludesFromExcludesTo` |
| TC-C5P3-39 | `findAppointmentsStartingBetween(null, to)` and `(from, null)` | Any appointments | Empty list in both calls | No audit | `AppointmentReadServiceTest.startingBetweenNullBoundsGiveEmpty` |
| TC-C5P3-40 | `getFreeSlots("ordersOnly", "TT-01", from, to)` | `ordersOnly` has only `ORDER_PROCEDURES` | Returns the free slots (same as with `MANAGE_APPOINTMENTS`) | No audit | `AppointmentReadServiceTest.freeSlotsAllowOrderProcedures` |
| TC-C5P3-41 | `getFreeSlots("nobody", "TT-01", from, to)` | `nobody` has no permissions | `AccessDeniedException("nobody")` | 1 `APPOINTMENT_ACCESS_DENIED` on `"appointments"` | `AppointmentReadServiceTest.freeSlotsDeniesWithoutOrderOrManager` |
| TC-C5P3-42 | `findByNeedId("NEED-0001")` on `InMemoryAppointmentRepository` | Three appointments of `NEED-0001` (one `CANCELLED`) and one of `NEED-0002` | The three of `NEED-0001`, cancelled included, in saved order | Repository unchanged | `InMemoryAppointmentRepositoryTest.findByNeedIdReturnsAllAppointmentsOfTheNeed` |
| TC-C5P3-43 | `findByNeedId("NEED-9999")` | No appointment of that need | Empty list | Repository unchanged | `InMemoryAppointmentRepositoryTest.findByNeedIdUnknownIsEmpty` |
| TC-C5P3-44 | A successful call of each read (`findActiveAppointmentByNeed`, `findAppointmentsByNeedIds`, `findAppointmentsInPeriod`, `countAppointmentsByStatus`) | The right permission for each | Result returned | Audit log empty after each call | `AppointmentReadServiceTest.successfulReadsRegisterNothing` |

## 5. Notes and open points

- **Cases 01–13, 14–21, 22–32, 33–36, 37–39 are the new reads.** Cases 40–41 cover the change in `getFreeSlots`; the existing `getFreeSlots` cases of `MANAGE_APPOINTMENTS` do not change.
- **Permissions `CONSULT_OWN_METRICS`, `GENERATE_REPORTS` and `GENERATE_STATISTICS`** are created by the patch of C1 #346. The test uses a fake role service that answers yes to those codes; it does not need the real C1 data.
- **Messages of the validations** are those of the plan (Q4): "The scheduling need is required", "The scheduling needs are required", "The period is required." and "The end date cannot be before the start date.".
- **No existing test is changed** by this design. Only new tests are added.
