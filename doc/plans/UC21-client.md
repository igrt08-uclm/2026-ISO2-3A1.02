# Plan · UC21 client – Global statistics (C9 1.2.0) · #295

Client of UC21 (`GENERATE_STATISTICS`): the screen `IU_GlobalStatistics` in the module `client/c9-statistics`. It follows the section "Client layout and texts" of [C9-design.md](C9-design.md) (Design of UC21, Denis, 04/12/2026) and the [client diagram](../design/C9-client-design.puml). The server (`GlobalStatisticsService`, C9 1.2.0) is in `feature/UC21-server`. This branch is stacked on `feature/UC16-client`.

## Decisions
- The screen is `IU_GlobalStatistics(IGlobalStatisticsService, requester, onBack)`, as in the design: it has no filters to read, so it has no `loadFilters()` and the default period (`today - 30 days` to `today`, as `dd/MM/yyyy`) is set when it is created.
- Four read-only tables: **Metric / Value**, **Appointments by status** (**Status / Count**, in the order of `AppointmentStatus`: Booked, Rescheduled, Cancelled, Executed), **Actions by role** (**Role / Actions**) and **Actions by type** (**Action / Count**). The two last ones keep the order of the maps of the report (the server sorts them by count, highest first).
- With no activity (`hasActivity()` is false) the message is shown and the zeros are still shown.
- A wrong date format is rejected by the screen; a reversed period is rejected by the server and its text is shown.
- Unique mnemonics (micro-decision, rule 1): **Generate statistics** `G`, **Back** `K`.
- The module goes from 1.1.0-SNAPSHOT to 1.2.0-SNAPSHOT (module pom and root pom).

## Steps
| Step | Deliverable | Done |
|---|---|---|
| 1 | Version of the module and root pom to 1.2.0-SNAPSHOT | yes |
| 2 | This plan and the [table of cases](../testing/test-cases/UC21-client-test-design.md) | yes |
| 3 | JUnit tests from the table (before the screen) | yes |
| 4 | `IU_GlobalStatistics` | yes |
| 5 | Wiring of `GlobalStatisticsService` in `Main` and welcome button | pending (with UC11 and UC16) |
| 6 | `mvn verify` and maintenance profile green | yes (findings of the maintenance report to be discussed: see the pull request) |
