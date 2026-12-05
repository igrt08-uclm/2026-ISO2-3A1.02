# Test design · UC21 client – Global statistics (C9 1.2.0) · #295

Table of cases for `IU_GlobalStatistics` (`client/c9-statistics`), written by Requirements (David) from `doc/plans/C9-design.md` ("Client layout and texts") before the screen exists. To be confirmed by Testing (Adam Gouram). Fake: `IGlobalStatisticsService` (records its arguments and gives a scripted report or exception). The tests run on the Swing event thread without opening a window.

**Fixtures:** requester `admin`. Report G1: 120 active and 30 inactive patients, 15 orders created, appointments Booked 5, Rescheduled 2, Cancelled 3, Executed 4, 4 procedures performed, 3 reports validated, 20 logins, 2 failed logins, actions by role `ADMIN 12`, `PHYSICIAN 8` and by type `LOGIN_OK 20`, `LOGIN_FAILED 2` (in that order). Report G0: 120 active and 30 inactive patients, every other count 0 and no actions.

| ID | Action | Expected result |
|---|---|---|
| TC21C-01 | open the screen | From is `today - 30 days` and To is `today`, as `dd/MM/yyyy`; the service is not called |
| TC21C-02 | Generate statistics with From `01/11/2026` and To `30/11/2026` | the service is called once with the requester and the two dates |
| TC21C-03 | Generate statistics with G1 | the table **Metric / Value** has the seven rows in this order: Active patients (current) `120`, Inactive patients (current) `30`, Orders created `15`, Procedures performed `4`, Reports validated `3`, Logins `20`, Failed logins `2` |
| TC21C-04 | Generate statistics with G1 | the table **Appointments by status** (**Status / Count**) has Booked `5`, Rescheduled `2`, Cancelled `3`, Executed `4` in that order |
| TC21C-05 | Generate statistics with G1 | the table **Actions by role** (**Role / Actions**) has `ADMIN 12` and `PHYSICIAN 8` in that order |
| TC21C-06 | Generate statistics with G1 | the table **Actions by type** (**Action / Count**) has `LOGIN_OK 20` and `LOGIN_FAILED 2` in that order |
| TC21C-07 | Generate statistics with G1 | no message is shown |
| TC21C-08 | Generate statistics with G0 | message "No activity was recorded in the selected period."; the metric table shows the zeros (patients 120 and 30), the status table shows four zeros and the tables of actions are empty |
| TC21C-09 | From `31-01-2026`, then To empty | message "Enter valid dates in dd/MM/yyyy format."; the service is not called |
| TC21C-10 | the service throws `ValidationException` "The end date cannot be before the start date." | that text is shown and the four tables are empty |
| TC21C-11 | the service throws `AccessDeniedException` | message "You do not have permission to generate global statistics."; Generate statistics and the two fields are disabled; Back stays enabled |
| TC21C-12 | the service throws a `RuntimeException` | message "The global statistics could not be generated."; the four tables are empty |
| TC21C-13 | Generate twice with different reports | the second one replaces the rows of the first in the four tables |
| TC21C-14 | an error after a good result | the rows of the good result are removed from the four tables |
| TC21C-15 | Back | the action runs once; Back is enabled in every state |

## Not covered here
The server (`GlobalStatisticsService`), the wiring in `Main` and the welcome button.
