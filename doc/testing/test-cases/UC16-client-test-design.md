# Test design · UC16 client – Operational reports (C9 1.1.0) · #292

Table of cases for `IU_OperationalReports` (`client/c9-statistics`), written by Requirements (David) from `doc/plans/C9-design.md` ("Client layout and texts") before the screen exists. To be confirmed by Testing (Adam Gouram). Fakes: `IOperationalReportService` (records its arguments and gives a scripted report or exception) and `ISystemParameterService` (only `getTestTypes` and `getSchedules` are used). The tests run on the Swing event thread without opening a window.

**Fixtures:** requester `admissions`; test types `T1` "MRI" and `T2` "X-Ray"; schedules of rooms `R2` (active), `R1` (active, two schedules) and `R3` (inactive). Report P1: 10 appointments, 2 cancelled (20.0 %), occupancy 62.5 %, waiting time (4 samples, average 2.5, min 1, max 4), rooms `R1` 300/400 min 75.0 % and `R2` 200/400 min 50.0 %. Report P0: 0 appointments.

| ID | Action | Expected result |
|---|---|---|
| TC16C-01 | `loadFilters()` | the test combo lists **All test types**, **MRI**, **X-Ray** in that order |
| TC16C-02 | `loadFilters()` | the room combo lists **All rooms**, **R1**, **R2** (no repeats, no inactive room, alphabetical) |
| TC16C-03 | `loadFilters()` | From is `today - 30 days` and To is `today`, as `dd/MM/yyyy` |
| TC16C-04 | Generate report with both **All** items | the service is called once with the requester, the two dates, `testTypeId = null` and `room = null` |
| TC16C-05 | select **MRI** and room **R2**, Generate report | the service gets `testTypeId = "T1"` and `room = "R2"` |
| TC16C-06 | Generate report with P1 | the summary **Metric / Value** has five rows in this order: Total occupancy rate `62.5 %`, Average waiting time `2.5 days`, Minimum waiting time `1 days`, Maximum waiting time `4 days`, Cancelled appointments `2 (20.0 %)` |
| TC16C-07 | Generate report with P1 | the room table has the columns **Room**, **Booked (min)**, **Offered (min)**, **Occupancy (%)** and the rows `R1 / 300 / 400 / 75.0 %` and `R2 / 200 / 400 / 50.0 %` |
| TC16C-08 | report with appointments but no waiting samples and no occupancy | the occupancy and the three waiting figures show `Not available`; the cancelled row shows the count |
| TC16C-09 | Generate report with P0 | both tables are empty; message "No appointments found in the selected period." |
| TC16C-10 | From `31-01-2026`, then To empty | message "Enter valid dates in dd/MM/yyyy format."; the service is not called |
| TC16C-11 | the service throws `ValidationException` "The end date cannot be before the start date." | that text is shown and both tables are empty |
| TC16C-12 | the service throws `AccessDeniedException` | message "You do not have permission to generate operational reports."; Generate report, the fields and both combos are disabled; Back stays enabled |
| TC16C-13 | the service throws a `RuntimeException` | message "The operational report could not be generated."; both tables are empty |
| TC16C-14 | `getTestTypes` throws `AccessDeniedException` in `loadFilters()` | same as TC16C-12 |
| TC16C-15 | `getSchedules` throws `AccessDeniedException` in `loadFilters()` | same as TC16C-12 |
| TC16C-16 | Generate twice with different reports | the second one replaces the rows of the first in both tables |
| TC16C-17 | an error after a good result | the rows of the good result are removed from both tables |
| TC16C-18 | Back | the action runs once; Back is enabled in every state |

## Not covered here
The server (`OperationalReportService`), the wiring in `Main` and the welcome button.
