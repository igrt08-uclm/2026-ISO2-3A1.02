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
| 5 | Wiring of `OwnMetricsService` in `Main` and welcome button | yes (`cd3d3cb`) |
| 6 | `mvn verify` and maintenance profile green | pending |

## Step 5 welcome integration (approved by David)

1. Record the [welcome test design](../testing/test-cases/C9-welcome-test-design.md) and add
   `IU_WelcomeOwnMetricsTest` in `client/c1-access/src/test` for `TC11W-01` through `TC11W-04`.
2. Add the optional `onOwnMetrics` callback to `IU_Welcome`. Show **My Order Metrics** only when
   it has a callback and the user has `CONSULT_OWN_METRICS`. The welcome mnemonic is Alt+K (rule 1; Alt+E is used by UC08).
3. In `Main`, wire `OwnMetricsService` to the existing read services and open `IU_OwnMetrics`.
   Back returns to the welcome screen. Call `loadFilters()` when opening the screen.
4. Run the full maintenance build, inspect the C1 access reports and record the implementation commit.

## Status

- **In progress** Step 5 on `feature/UC21-client`. The wiring and welcome tests are implemented locally.
- **Verification** All 12 welcome cases passed. The full maintenance build ended with `EXIT 1` because
  `client-c1-access` covered 563 of 718 lines (78.41%, minimum 80%). The tests exercise
  `IU_Welcome` callback gating. JaCoCo reports 0 of 153 lines covered in `Main`.
  A separate maintenance report run ended with `EXIT 0` and reported zero PMD violations, SpotBugs
  findings and CPD duplications in `client-c1-access`.
- **Next step** Agree on cases for `Main.showWelcome` and `Main.showOwnMetrics`, then rerun the full build.
  When the build is green and the Git index is writable, commit and record the hash here.
- **Open questions** Which cases does Testing approve for the C9 wiring?
- **Commit blocker** Windows denied creation of the linked worktree Git `index.lock`.
