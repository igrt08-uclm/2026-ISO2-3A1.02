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
| 5 | Wiring of `GlobalStatisticsService` in `Main` and welcome button | yes (`cd3d3cb`) |
| 6 | `mvn verify` and maintenance profile green | yes (findings of the maintenance report to be discussed: see the pull request) |

## Step 5 welcome integration (approved by David)

1. Record the [welcome test design](../testing/test-cases/C9-welcome-test-design.md) and add
   `IU_WelcomeGlobalStatisticsTest` in `client/c1-access/src/test` for `TC21W-01` through `TC21W-04`.
2. Add the optional `onGlobalStatistics` callback to `IU_Welcome`. Show **Global statistics** only when
   it has a callback and the user has `GENERATE_STATISTICS`. The welcome mnemonic is Alt+B (rule 1).
3. In `Main`, wire `GlobalStatisticsService` to the existing read services and open `IU_GlobalStatistics`.
   Back returns to the welcome screen. David confirmed that the UC21 diagram governs. Pass the service, requester and Back callback to the screen.
4. Run the full maintenance build, inspect the C1 access reports and record the implementation commit.

## Status

- **In progress** Step 5 on `feature/UC21-client`. The wiring and welcome tests are implemented locally.
- **Verification** All 12 welcome cases passed. The full maintenance build ended with `EXIT 1` because
  `client-c1-access` covered 563 of 718 lines (78.41%, minimum 80%). The tests exercise
  `IU_Welcome` callback gating. JaCoCo reports 0 of 153 lines covered in `Main`.
  A separate maintenance report run ended with `EXIT 0` and reported zero PMD violations, SpotBugs
  findings and CPD duplications in `client-c1-access`.
- **Next step** Agree on cases for `Main.showWelcome` and `Main.showGlobalStatistics`, then rerun the full build.
  When the build is green and the Git index is writable, commit and record the hash here.
- **Open questions** Which cases does Testing approve for the C9 wiring?
- **Commit blocker** Windows denied creation of the linked worktree Git `index.lock`.
