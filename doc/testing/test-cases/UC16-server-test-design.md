# Test design · UC16 – Operational reports (C9 v1.1.0) · #293

Table of cases for `OperationalReportService` (`server/c9-statistics`). Written by Requirements (David) at the request of the team, from `doc/plans/C9-design.md` (shared rules and UC16) and `doc/plans/C9-server.md`, not from the code (rule 17). The JUnit tests are written from this table by another session; the implementer does not change them. To be confirmed by Testing (Adam Gouram). The calculation cases shared with UC11 (percentages, waiting time, offered minutes) are in `UC11-server-test-design.md` (TC11K). Fakes: C1 roles/permissions, audit recorder, `IOrderStatisticsReadService` (`getOrdersByNeedIds`), `IAppointmentReadService` (`findAppointmentsInPeriod`), `ISystemParameterService` (`getSchedules`, `getTestType`); every fake records its calls.

**Fixtures:** `manager` with `GENERATE_REPORTS`; `staff` without it. Period 2026-11-01..2026-11-30. Appointments in the period: A1 (room R1, test type T1, 60 min, BOOKED, need N1), A2 (R1, T1, 30 min, EXECUTED, N2), A3 (R2, T2, 60 min, CANCELLED, N3), A4 (R2, T2, 30 min, RESCHEDULED, N4). Orders of N1, N2, N4 resolvable. Schedules: R1 and R2 active; R3 active without appointments; R4 inactive. T1 has room R1.

## Parameters and values
| Method | Parameter or state | Classes | Boundaries / error guessing |
|---|---|---|---|
| `generateOperationalReport` | requester | with `GENERATE_REPORTS`; without; `null`/blank | `""`, `"   "` |
| | dates | valid; `null` (each one); reversed | equal dates; appointments on the first and last day |
| | `testTypeId`, `room` | both `null`; only room; only type; both; blank | blank becomes `null`; type that does not exist |
| | appointments | none; all states; only cancelled | 0, 1, 4 |
| | rooms | in appointments only; in schedules only; inactive schedule | R3 (no appointment), R4 (inactive) |
| | denominators | total 0; offered 0 | rate `null`, no division by zero |

## Cases
| ID | Input / precondition | Expected result |
|---|---|---|
| TC16S-01 | `manager`, A1–A4, no filters | `totalAppointments = 4`, `cancelledAppointments = 1`, `cancellationRatePercent = 25.0` |
| TC16S-02 | `staff` without permission | `AccessDeniedException`; audit `ACCESS_DENIED` with target `GENERATE_REPORTS`; no read of C4, C5 or C2; no `OPERATIONAL_REPORT_GENERATED` |
| TC16S-03 | `null` and blank requester; `null` dates with `staff` | access denied (permission before the dates) |
| TC16S-04 | `fromDate = null`, then `toDate = null` | `ValidationException` exactly "The period is required."; no audit entry |
| TC16S-05 | `toDate` before `fromDate` | `ValidationException` exactly "The end date cannot be before the start date." |
| TC16S-06 | appointments on the first and the last day of the period | both included |
| TC16S-07 | an appointment the day before and the day after | not requested/used (the read is by period); the period passed to C5 is exactly the one received |
| TC16S-08 | no appointments in the period | zero counts and minutes; empty room list; `waitingTime` unavailable; `cancellationRatePercent` and `totalOccupancyPercent` `null`; audit still recorded |
| TC16S-09 | only cancelled appointments | `cancelled = total`, rate 100.0; waiting time unavailable (no non-cancelled needs); booked minutes 0 |
| TC16S-10 | A1–A4 | booked minutes count only BOOKED, RESCHEDULED and EXECUTED: 60 + 30 + 30 = 120 |
| TC16S-11 | waiting time | orders resolved with `getOrdersByNeedIds` for the need ids of the non-cancelled appointments only (N3 is not asked) |
| TC16S-12 | an order cannot be resolved | no waiting sample for it; its booked minutes still count |
| TC16S-13 | no filters | rooms = distinct rooms with active schedules together with the rooms of the appointments (R1, R2, R3; R4 inactive is out) |
| TC16S-14 | `room = "R1"` | only room R1 in the list; offered and booked minutes of R1 only |
| TC16S-15 | only `testTypeId = T1` | room of T1 from `getTestType` (R1) together with the rooms of the matching appointments |
| TC16S-16 | `testTypeId` that does not exist (C2 throws `ValidationException`) | no room from the type; the rest of the report is produced; no exception |
| TC16S-17 | room with a schedule and no appointments (R3) | appears with booked 0, offered > 0, occupancy 0.0 |
| TC16S-18 | room with appointments and no active schedule | offered 0, `occupancyPercent = null` |
| TC16S-19 | per room | `occupancyPercent = booked * 100.0 / offered` |
| TC16S-20 | total | `totalBookedMinutes` and `totalOfferedMinutes` are the sums over the rooms of the list; `totalOccupancyPercent` from those sums, not the average of the percentages |
| TC16S-21 | both filters blank (`""`, `"  "`) | treated as `null` |
| TC16S-22 | the report carries `testTypeId` and `roomFilter` as received (after normalising) | yes |
| TC16S-23 | success, also with an empty report | audit `OPERATIONAL_REPORT_GENERATED` once with target `PERIOD:2026-11-01..2026-11-30`; no clinical data |
| TC16S-24 | an exception of C4/C5/C2 (other than the unknown type) | it propagates and nothing is audited as generated |

## Doubts (to confirm before writing the tests)
- TC16S-15: whether the room of the type is added only when found or also when no appointment matches (the design says "if found").
- TC16S-07: the plan does not say if the service filters again by date after C5; the test only checks the period passed to the read.

## Decisions taken while writing the tests
- TC16S-15: the room of the type is added when `getTestType` finds it; with an unknown type no room is added (TC16S-16).
- TC16S-07: the fake of C5 filters by the dates, so the test checks both the period passed to the read and that appointments outside it are not counted.
- Rooms are looked up by name in the tests; the order of the room list is not specified by the design.

## Not covered here
UC11 and UC21, calculator internals (TC11K), the client of C9 and the wiring in `Main`.
