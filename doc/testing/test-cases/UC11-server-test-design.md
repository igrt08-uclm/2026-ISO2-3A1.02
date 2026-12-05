# Test design · UC11 – Own metrics (C9 v1.0.0) · #290

Table of cases for `OwnMetricsService` and the package-private `StatisticsCalculator` (`server/c9-statistics`). Written by Requirements (David) at the request of the team, from `doc/plans/C9-design.md` (shared rules and UC11) and `doc/plans/C9-server.md`, not from the code (rule 17). The JUnit tests are written from this table by another session; the implementer does not change them. To be confirmed by Testing (Adam Gouram). Fakes: C1 roles/permissions, audit recorder, `IOrderStatisticsReadService`, `IAppointmentReadService`, `ISystemParameterService`; fixed `Clock`. Every fake records its calls.

**Fixtures:** clock fixed at 2026-12-04. Physician `doc1` with `CONSULT_OWN_METRICS`; `staff` without it. Period 2026-11-01..2026-11-30. Orders of `doc1` in the period: O1 (created 2026-11-02), O2 (2026-11-10). Appointments (non-cancelled): A1 for O1 (start 2026-11-05 09:00, end 10:00, room R1, BOOKED), A2 for O2 (start 2026-11-09 09:00, end 09:30, room R2, EXECUTED). Schedules: R1 active Monday–Friday 08:00–14:00; R2 active Monday 08:00–10:00.

## Parameters and values
| Method | Parameter or state | Classes | Boundaries / error guessing |
|---|---|---|---|
| `getOwnMetrics` | requester | with permission; without; `null`/blank; unknown | `""`, `"   "` |
| `getOwnMetrics` | `fromDate`, `toDate` | valid; `null` (each one); reversed | equal dates (1 day); orders on the first and last day; order on the day before and after |
| `getOwnMetrics` | `testTypeId` | `null`; blank; valid | `""`, `"  "` become `null` |
| `getOwnMetrics` | orders in the period | none; some | 0, 1, 2 |
| `getOwnMetrics` | appointments of the orders | none; BOOKED/RESCHEDULED/EXECUTED; CANCELLED | start before the order date (waiting time never negative) |
| `getOwnMetrics` | follow-up needs | eligible and executed; not executed; cancelled order; due date in the future; due date outside the period | due date today (included), tomorrow (excluded); the same need with 2 executed appointments counts once |
| `StatisticsCalculator` | numerator / denominator | denominator > 0; denominator 0 | 0/5, 5/5, 1/3 |
| `StatisticsCalculator` | waiting samples | none; one; several | same day (0 days); appointment before order (0) |

## Service cases
| ID | Input / precondition | Expected result |
|---|---|---|
| TC11S-01 | `doc1`, O1, O2 with A1, A2, period 11-01..11-30 | `orderCount = 2`; the report carries the period and the test type filter received |
| TC11S-02 | `staff` without permission | `AccessDeniedException`; audit `ACCESS_DENIED` with target `CONSULT_OWN_METRICS`; no read of C4, C5 or C2; no `OWN_METRICS_CONSULTED` |
| TC11S-03 | `null` and blank requester | access denied (permission before validation); audit `ACCESS_DENIED` |
| TC11S-04 | `staff` without permission and `null` dates | access denied, not validation error (permission before the dates) |
| TC11S-05 | `fromDate = null`, then `toDate = null` | `ValidationException` with exactly "The period is required."; no audit entry; no read |
| TC11S-06 | `toDate` before `fromDate` | `ValidationException` with exactly "The end date cannot be before the start date." |
| TC11S-07 | `fromDate = toDate` | valid, the report covers one day |
| TC11S-08 | O1 (created 11-02) and A1 (start 11-05); O2 (11-10) and A2 (start 11-09) | waiting times 3 and 0 (never negative): samples 2, average 1.5, min 0, max 3 |
| TC11S-09 | CANCELLED appointment of an order | it is not read (only non-cancelled) and gives no waiting sample or minutes |
| TC11S-10 | A1 (60 min) and A2 (30 min) | `bookedMinutes = 90` |
| TC11S-11 | rooms R1 and R2 of the appointments | offered minutes are those of the distinct rooms only, each room once (R1 and R2 schedules in the period) |
| TC11S-12 | booked 90, offered > 0 | `resourceUtilisationPercent = booked * 100.0 / offered` |
| TC11S-13 | offered minutes 0 (no schedule for the rooms) | `resourceUtilisationPercent` is `null`, no exception |
| TC11S-14 | no orders in the period | zero counts and minutes; waiting time unavailable (`0, null, null, null`); percentages `null`; C5 and C2 schedules are NOT read; audit still recorded |
| TC11S-15 | orders only of other physicians | never counted (only `getOwnOrdersInPeriod` of the requester) |
| TC11S-16 | test type filter given | passed to C4; blank filter becomes `null` |
| TC11S-17 | need due 11-20 with an EXECUTED appointment, need due 11-25 not executed, both eligible | `eligible = 2`, `executed = 1`, adherence 50.0 |
| TC11S-18 | need with due date after today (2026-12-04) | not eligible |
| TC11S-19 | need due today (2026-12-04) with period ending after today | eligible (on or before today); due date outside the period is not |
| TC11S-20 | follow-up order CANCELLED | its needs are not eligible |
| TC11S-21 | one need with two EXECUTED appointments | counted once |
| TC11S-22 | no eligible needs | `followUpAdherencePercent = null`, counts 0 |
| TC11S-23 | success (also with an empty result) | audit `OWN_METRICS_CONSULTED` once with target `USER:doc1`; recorded before returning; no clinical data in the entry |
| TC11S-24 | denial | audit with the permission as target, never with `OWN_METRICS_CONSULTED` |
| TC11S-25 | a read of C4 or C5 throws an unexpected exception | it propagates; no `OWN_METRICS_CONSULTED` is recorded |
| TC11S-26 | `Clock` | "today" for adherence comes only from the injected clock |

## `StatisticsCalculator` cases
| ID | Input | Expected result |
|---|---|---|
| TC11K-01 | percentage 1 of 4 | 25.0 |
| TC11K-02 | percentage 1 of 3 | `1 * 100.0 / 3` (33.33...), no rounding in the calculator |
| TC11K-03 | percentage 0 of 5; 5 of 5 | 0.0; 100.0 |
| TC11K-04 | percentage with denominator 0 | `null` |
| TC11K-05 | waiting times of 3, 0 and 6 days | samples 3, average 3.0, min 0, max 6 |
| TC11K-06 | appointment start before the order date | days = 0, not negative |
| TC11K-07 | appointment on the same day as the order | 0 days |
| TC11K-08 | appointments of orders that cannot be resolved | no sample for the waiting time, but their minutes still count as booked |
| TC11K-09 | no samples | `WaitingTimeSummary(0, null, null, null)` and `isAvailable() == false` |
| TC11K-10 | booked minutes of an appointment 09:00–10:30 | 90 |
| TC11K-11 | only BOOKED, RESCHEDULED and EXECUTED count for waiting time and booked minutes | other states are ignored |
| TC11K-12 | offered minutes of an active schedule Monday 08:00–10:00 in a period with 2 Mondays | 240; inactive schedule gives 0; weekday not in the schedule gives 0 |
| TC11K-13 | offered minutes with a schedule whose end is not after its start | not added (only positive durations) |
| TC11K-14 | period of 1 day matching the weekday, and 1 day not matching | duration once; 0 |
| TC11K-15 | `validatePeriod`: both dates, one `null`, reversed | as TC11S-05 and TC11S-06; both limits included |
| TC11K-16 | `blankToNull`: `null`, `""`, `"  "`, `"X"` | `null`, `null`, `null`, `"X"` |

TC11K-15 and TC11K-16 are written with the UC16 branch, where `validatePeriod` and `blankToNull` move into the calculator (in the UC11 branch the checks are still in `OwnMetricsService` and are covered by TC11S-05, TC11S-06 and TC11S-16).

## Doubts (to confirm before writing the tests)
- Rounding of percentages: the plan says `numerator * 100.0 / denominator` with no rounding; the tests compare with a tolerance of 0.001.
- TC11S-11: the plan does not say whether the offered minutes of a room are counted when the room has schedules but no appointment of the physician (only rooms of the physician's appointments are used).

## Decisions taken while writing the tests
- Rounding: percentages are compared with a tolerance of 0.0000001 (no rounding in the calculator).
- TC11S-11: only the rooms of the appointments of the physician add offered minutes (R3 has a schedule but no appointment and is not counted).
- TC11S-20: a follow-up need with status `CANCELLED` is not eligible (the order itself has no status).
- TC11S-18 and TC11S-19 use the period 2026-12-01..2026-12-31, because a need due after today cannot be inside November with the clock at 2026-12-04.
- TC11K-08 and TC11K-11 (unresolved orders and appointment states) are checked at service level: TC11S-09 (cancelled), TC16S-10 and TC16S-12.

## Not covered here
UC16 and UC21 (their own designs), the client of C9, and the wiring in `Main` (blocked, see the plan).
