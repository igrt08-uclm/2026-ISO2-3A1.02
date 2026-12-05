# Plan · UC11 client – My order metrics (C9 1.0.0) · #289

Client of UC11 (`CONSULT_OWN_METRICS`): the screen `IU_OwnMetrics` in the new module `client/c9-statistics`. It follows the section "Client layout and texts" of [C9-design.md](C9-design.md) and the [client diagram](../design/C9-client-design.puml). The server (`OwnMetricsService`, C9 1.0.0) is in `feature/UC11-server` (#381). This branch is stacked on `feature/UC21-server`, so UC16 and UC21 will add their screens to the same module in their own branches.

## Decisions
- The screen is `IU_OwnMetrics(IOwnMetricsService, ISystemParameterService, requester, onBack)`; it reads nothing until `loadFilters()` is called, as the other screens of the project.
- Test types come from `ISystemParameterService.getTestTypes(requester)`; the combo has **All test types** (sends `null`) and the name of each type (sends its id).
- From and To are text fields with `dd/MM/yyyy`; by default `today - 30 days` and `today`. A wrong format is rejected by the screen; a reversed period is rejected by the server and its text is shown.
- The module is `client-c9-statistics` 1.0.0-SNAPSHOT (UC16 and UC21 will make it 1.1.0 and 1.2.0). `client-c1-access` goes to 1.2.18-SNAPSHOT for the wiring in `Main`.

## Steps
| Step | Deliverable | Done |
|---|---|---|
| 1 | Poms of the module, root pom and `client-c1-access` (approved by David) | yes |
| 2 | This plan and the [table of cases](../testing/test-cases/UC11-client-test-design.md) | yes |
| 3 | JUnit tests from the table (before the screen) | yes |
| 4 | `IU_OwnMetrics` | yes |
| 5 | Wiring of `OwnMetricsService` in `Main` and welcome button | pending (with UC16 and UC21) |
| 6 | `mvn verify` and maintenance profile green | pending |
