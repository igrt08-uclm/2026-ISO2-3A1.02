# Plan – C9 Statistics – Server (UC11 #290, UC16 #293, UC21 #296)

| | |
|---|---|
| **Sub-issues** | #290 *UC11 – Server (C9 v1.0.0)*, #293 *UC16 – Server (C9 v1.1.0)*, #296 *UC21 – Server (C9 v1.2.0)* · use cases #288, #291, #294 · component #287 |
| **Module** | `server/c9-statistics` (artifactId `server-c9-statistics`), package `es.uclm.esi.iso2.server.statistics.service` · new module; `1.0.0` with UC11, `1.1.0` with UC16, `1.2.0` with UC21 |
| **Design sources** | [C9-design.md](C9-design.md) (shared rules, UC11, UC16, UC21, patch contracts), [C9-context.md](C9-context.md), [C9-server-design.puml](../design/C9-server-design.puml), [C9-common.puml](../design/common/C9-common.puml), [AN-C9-DECISIONS.md](../analysis/AN-C9-DECISIONS.md) D96–D104 |
| **Test design** | [UC11](../testing/test-cases/UC11-server-test-design.md) (with the calculator), [UC16](../testing/test-cases/UC16-server-test-design.md), [UC21](../testing/test-cases/UC21-server-test-design.md). Written by Requirements, to be confirmed by Testing; the JUnit tests are written from them (rule 17). |

> **Status of this plan: APPROVED by David on 04/12/2026** (in the chat, with the proposals of the open questions as answers). Steps start one at a time (AGENTS.md, step 4).

## Scope
- Three read-only controls that calculate non-persisted views on demand: `OwnMetricsService` (UC11), `OperationalReportService` (UC16) and `GlobalStatisticsService` (UC21), plus the package-private helper `StatisticsCalculator` (waiting time, offered minutes, percentages) shared by UC11 and UC16.
- The client of C9 (`client/c9-statistics`) is out of this plan.

## Contracts it reads (D-036 patches, still unmerged)
| Contract | Patch | Used by |
|---|---|---|
| Permissions `CONSULT_OWN_METRICS`, `GENERATE_REPORTS`, `GENERATE_STATISTICS`; `IAuditStatisticsReadService` | C1 #346 (PR #371) | UC11, UC16, UC21 |
| `ISystemParameterService.getTestType`/`getSchedules` with the two metric permissions | C2 #347 (PR #372) | UC11, UC16 |
| `IOrderStatisticsReadService` (own orders, orders by need ids, count) | C4 #349 (PR #373) | UC11, UC16, UC21 |
| `IAppointmentReadService` (by need ids, in a period, count by status) | C5 #350 (PR #374) | UC11, UC16, UC21 |
| `IExecutionStatusReadService.getExecutionStatistics` | C7 #351 (PR #376) | UC21 |
| `IPatientStatisticsReadService.countPatients` | C3 #348 (PR #377) | UC21 |
| `IRoleManagementService`, `IAuditRecorder` | `develop` | all |

## Classes (from the design)
| Where | Class | Use case |
|---|---|---|
| `common` | `WaitingTimeSummary`, `RoomOccupancyEntry`, `OwnMetricsReport`, `OperationalReport`, `IOwnMetricsService`, `IOperationalReportService` | UC11, UC16 |
| `common` | `GlobalStatisticsReport`, `IGlobalStatisticsService` | UC21 |
| `server/c9-statistics` | `StatisticsCalculator`, `OwnMetricsService` (with `Clock`), `OperationalReportService`, `GlobalStatisticsService` | UC11, UC16, UC21 |
| `server/pom.xml`, root `pom.xml`, `server/c9-statistics/pom.xml` | new module and versions | rule 9, needs David's "yes" |
| `Main` of the server | wiring | last step |

## Rules (from the design)
- Check that the requester is active and has the permission; on denial record `ACCESS_DENIED` with the permission as target and throw `AccessDeniedException`. The permission is checked before the dates.
- Both dates are required ("The period is required.") and the end cannot be before the start ("The end date cannot be before the start date."); both ends are included; blank optional filters become null.
- Audit on success, also when empty: `OWN_METRICS_CONSULTED` (target `USER:<requester>`), `OPERATIONAL_REPORT_GENERATED` and `GLOBAL_STATISTICS_GENERATED` (target `PERIOD:<from>..<to>`, written after the read).
- Percentages are `numerator * 100.0 / denominator` and null when the denominator is zero; waiting time uses the order creation date and the appointment start date, never negative.

## Steps (one at a time, each with `mvn -B verify` green)
- [x] 1. Module skeleton `server/c9-statistics` v1.0.0 and product 0.10.0 (rule 9, needs the "yes"). `2b10c1b`
- [x] 2. `common`: UC11 and UC16 views and interfaces (no logic). Check: compiles, Javadoc in English. `ee4a8ec`
- [x] 3. `StatisticsCalculator`. Check: its table of cases. `c4eb997`
- [x] 4. `OwnMetricsService` (UC11). Check: its table of cases, audit checked. `0c350a0`
- [x] 5. `OperationalReportService` (UC16), module `1.1.0`. Check: its table of cases. `2a5d2a6`
- [x] 6. `common` UC21 types and `GlobalStatisticsService`, module `1.2.0`. Check: its table of cases. `6021b16`
- [ ] 7. Wiring in `Main`. Check: the program starts. **Decided (Javier, 04/12/2026):** the wiring goes in the client `Main` (`es.uclm.esi.iso2.client.Main`, the only class that creates the server services); there is no new server `Main`. It is done in the client part of C9, outside this server plan: the three services only need to be built there with the readers of C1, C2, C3, C4, C5 and C7.
- [ ] 8. Maintenance check: `mvn -B -Pmaintenance clean verify`, no new findings (rule 24); coverage 80 % lines, 70 % branches.
- [ ] 9. Clean-up of the local stacking when the patches are merged.

## Merge order and local stacking
The patches #346, #347, #349, #350, #337, #351 and #348 merge first (PRs #371 to #377). Until then the branch merges those patch branches locally. C8 (UC02) also changes `common`: the numbers are decided at merge time.

## Risks
- A patch contract changes in review and the module breaks: rebuild after each merge into the stack.
- UC21 audit statistics depend on the roles of the author text (open question of #371 about the user `system`).
- The waiting time and occupancy rules are long: the table of cases must come before the code.

## Open questions for David (with proposal)
1. Do you approve this plan (steps 1–9)? Proposal: yes.
2. One branch per use case (`feature/UC11-server`, `feature/UC16-server`, `feature/UC21-server`, each on the previous) or one branch? Proposal: three branches, one pull request each, in that order.
3. Versions of `common`: next free MINOR after C8 (1.34.0). Proposal: UC11 and UC16 1.35.0, UC21 1.36.0, tentative until the merge order is final.
4. Product version 0.10.0 (agents/components.md) and module `1.0.0` / `1.1.0` / `1.2.0`: do you approve the `pom.xml` changes (rule 9)?
5. Issues #290, #293 and #296 are assigned to Adam and Javier. Proposal: reassign them to you (D-041), as for UC03.
6. UC21: Denis owns its design. Proposal: tell him that you write its server unless he prefers to.
7. Who writes the table of cases of each use case? Proposal: Requirements prepares them and Testing confirms (as for the patches).
8. Is `Clock` injected in `OwnMetricsService` only (as in the design) or in the three services? Proposal: only where the design says.

## Answers of David (04/12/2026)

David approved the plan and the proposals of all the questions: 1. plan approved; 2. three branches, one pull request each, in the order UC11, UC16, UC21; 3. `common` 1.35.0 (UC11 and UC16) and 1.36.0 (UC21), tentative until the merge order is final; 4. product 0.10.0 and the `pom.xml` changes (rule 9) approved; 5. #290, #293 and #296 reassigned to David; 6. Denis is told that David writes the server of UC21; 7. Requirements prepares the table of cases and Testing confirms; 8. `Clock` only in `OwnMetricsService`.

## Decisions and deviations taken while implementing (for review)
- Module and branch versions: `server-c9-statistics` is `1.0.0-SNAPSHOT`, `1.1.0-SNAPSHOT` and `1.2.0-SNAPSHOT` on each branch, following the `-SNAPSHOT` of the other modules. `common` is `1.35.0-SNAPSHOT` (UC11, UC16) and `1.36.0-SNAPSHOT` (UC21), as approved.
- Product `0.10.0` is set in the parent of every pom (the root and all `cN` modules), because Maven needs the parent version to match.
- Patch merges (C1, C2, C3, C4, C5, C7) were merged locally into `feature/UC11-server`. The conflicts were only in the `<version>` lines of `pom.xml` and `common/pom.xml`; the highest version was kept each time.
- `StatisticsCalculator` also holds the shared checks `validatePeriod` and `blankToNull` (moved from `OwnMetricsService` in step 5), so the three services use the same code.
- UC16, rooms with a type filter: the room of the test type comes from `getTestType`. Its contract throws `ValidationException` when the test type does not exist; that case gives no room (the type's room is skipped).
- UC21, `hasActivity()`: false only when orders, appointments, procedures, validated reports, logins, failed logins and actions are all zero. The current patients do not count.
- UC21, `actionsByRole`: an author with no roles counts as `UNKNOWN`. The design also says `SYSTEM` for the Timer. This service does not add it: it depends on the `authorRoles` that C1 gives. Open question for Denis / C1.
- Constructor parameters: the order was chosen here (the design does not fix it).
- Tests: only the empty smoke test of the skeleton exists (rule 17). The tables of cases and their tests are still to be written by the other session.
- Maintenance (`-Pmaintenance`, PMD, CPD and SpotBugs) of `common` and `server/c9-statistics` was run after every step: no findings.

## Status
- **In progress:** nothing. Steps 1–6 are done, each in its own commit, on the branches `feature/UC11-server` (steps 1–4), `feature/UC16-server` (step 5) and `feature/UC21-server` (step 6).
- **Next step:** step 7 is blocked: it needs the decision in the step 7 note above. Steps 8 and 9 are not started.
- **Plan approved by:** David, 04/12/2026
- **Last update:** 2026-12-04, draft based on C9-design.md
