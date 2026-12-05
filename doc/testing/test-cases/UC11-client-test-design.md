# Test design · UC11 client – My order metrics (C9 1.0.0) · #289

Table of cases for `IU_OwnMetrics` (`client/c9-statistics`), written by Requirements (David) from `doc/plans/C9-design.md` ("Client layout and texts") before the screen exists. To be confirmed by Testing (Adam Gouram). Fakes: `IOwnMetricsService` (records its arguments and gives a scripted report or exception) and `ISystemParameterService` (only `getTestTypes` is used). The tests run on the Swing event thread without opening a window.

**Fixtures:** requester `physician`; test types `T1` "MRI" and `T2` "X-Ray". Report R1: 3 orders, waiting time (2 samples, average 2.5, min 1, max 4), utilisation 25.0, follow-up adherence 50.0. Report R0: 0 orders.

| ID | Action | Expected result |
|---|---|---|
| TC11C-01 | `loadFilters()` | the combo lists **All test types**, **MRI**, **X-Ray** in that order |
| TC11C-02 | `loadFilters()` | From is `today - 30 days` and To is `today`, as `dd/MM/yyyy` |
| TC11C-03 | Calculate with **All test types** | the service is called once with the requester, the two dates and `testTypeId = null` |
| TC11C-04 | select **MRI** and Calculate | the service gets `testTypeId = "T1"` |
| TC11C-05 | Calculate with R1 | the table **Metric / Value** has the six rows in this order: Orders in period `3`, Average waiting time `2.5 days`, Minimum waiting time `1 days`, Maximum waiting time `4 days`, Resource utilisation `25.0 %`, Follow-up adherence `50.0 %` |
| TC11C-06 | report with no waiting samples, no utilisation and no adherence (but orders) | those figures show `Not available` |
| TC11C-07 | Calculate with R0 | no rows; message "No orders found in the selected period." |
| TC11C-08 | From `31-01-2026`, then To empty | message "Enter valid dates in dd/MM/yyyy format."; the service is not called |
| TC11C-09 | the service throws `ValidationException` "The end date cannot be before the start date." | that text is shown and the table is empty |
| TC11C-10 | the service throws `AccessDeniedException` | message "You do not have permission to consult own order metrics."; Calculate and the fields are disabled; Back stays enabled |
| TC11C-11 | the service throws a `RuntimeException` | message "The metrics could not be loaded."; the table is empty |
| TC11C-12 | `getTestTypes` throws `AccessDeniedException` in `loadFilters()` | same as TC11C-10 |
| TC11C-13 | Calculate twice with different reports | the second one replaces the rows of the first |
| TC11C-14 | an error after a good result | the rows of the good result are removed |
| TC11C-15 | Back | the action runs once; Back is enabled in every state |

## Not covered here
The server (`OwnMetricsService`), the wiring in `Main` and the welcome button.
