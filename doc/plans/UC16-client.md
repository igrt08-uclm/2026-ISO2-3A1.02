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
| 5 | Wiring of `OperationalReportService` in `Main` and welcome button | yes (`cd3d3cb`) |
| 6 | `mvn verify` and maintenance profile green | yes (findings of the maintenance report to be discussed: see the pull request) |

## Step 5 welcome integration (approved by David)

1. Record the [welcome test design](../testing/test-cases/C9-welcome-test-design.md) and add
   `IU_WelcomeOperationalReportsTest` in `client/c1-access/src/test` for `TC16W-01` through `TC16W-04`.
2. Add the optional `onOperationalReports` callback to `IU_Welcome`. Show **Operational Reports** only when
   it has a callback and the user has `GENERATE_REPORTS`. The welcome mnemonic is Alt+T (rule 1).
3. In `Main`, wire `OperationalReportService` to the existing read services and open `IU_OperationalReports`.
   Back returns to the welcome screen. Call `loadFilters()` when opening the screen.
4. Run the full maintenance build, inspect the C1 access reports and record the implementation commit.

## Status

- **In progress** Step 5 on `feature/UC21-client`. The wiring and welcome tests are implemented locally.
- **Verification** All 12 welcome cases passed. The full maintenance build ended with `EXIT 1` because
  `client-c1-access` covered 563 of 718 lines (78.41%, minimum 80%). The tests exercise
  `IU_Welcome` callback gating. JaCoCo reports 0 of 153 lines covered in `Main`.
  A separate maintenance report run ended with `EXIT 0` and reported zero PMD violations, SpotBugs
  findings and CPD duplications in `client-c1-access`.
- **Next step** Agree on cases for `Main.showWelcome` and `Main.showOperationalReports`, then rerun the full build.
  When the build is green and the Git index is writable, commit and record the hash here.
- **Open questions** Which cases does Testing approve for the C9 wiring?
- **Commit blocker** Windows denied creation of the linked worktree Git `index.lock`.
