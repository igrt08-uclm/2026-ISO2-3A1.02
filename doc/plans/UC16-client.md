# Plan · UC16 client – Operational reports (C9 1.1.0) · #292

Client of UC16 (`GENERATE_REPORTS`): the screen `IU_OperationalReports` in the module `client/c9-statistics`. It follows the section "Client layout and texts" of [C9-design.md](C9-design.md) and the [client diagram](../design/C9-client-design.puml). The server (`OperationalReportService`, C9 1.1.0) is in `feature/UC16-server`. This branch is stacked on `feature/UC11-client`, which already has the module.

## Decisions
- The screen is `IU_OperationalReports(IOperationalReportService, ISystemParameterService, requester, onBack)`; it reads nothing until `loadFilters()` is called, as `IU_OwnMetrics`.
- Test types come from `getTestTypes(requester)` and rooms from `getSchedules(requester)`: the distinct resources of the active schedules, in alphabetical order. Each combo has its **All …** item (sends `null`).
- From and To are text fields with `dd/MM/yyyy`; by default `today - 30 days` and `today`. A wrong format is rejected by the screen; a reversed period is rejected by the server and its text is shown.
- Unique mnemonics (micro-decision, rule 1): **Generate report** `G`, **Back** `K`.
- The cancellation row shows `N (XX.X %)`; the report is only on screen, without file export (FR16).
- The module goes from 1.0.0-SNAPSHOT to 1.1.0-SNAPSHOT (module pom and root pom).

## Steps
| Step | Deliverable | Done |
|---|---|---|
| 1 | Version of the module and root pom to 1.1.0-SNAPSHOT | yes |
| 2 | This plan and the [table of cases](../testing/test-cases/UC16-client-test-design.md) | yes |
| 3 | JUnit tests from the table (before the screen) | yes |
| 4 | `IU_OperationalReports` | yes |
| 5 | Wiring of `OperationalReportService` in `Main` and welcome button | pending (with UC11 and UC21) |
| 6 | `mvn verify` and maintenance profile green | yes (findings of the maintenance report to be discussed: see the pull request) |
