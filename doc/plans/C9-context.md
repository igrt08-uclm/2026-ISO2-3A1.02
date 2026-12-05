# Context – C9 Statistics (#287)

| | |
|---|---|
| **Component** | C9 Statistics · modules `server-c9-statistics` and `client-c9-statistics` · [Design plan](C9-design.md) |
| **Iteration** | It10 · Milestone 7 · [component #287](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/287) |
| **Last update** | 04/12/2026 · Denis · UC21 Design (`feature/c9-design-uc21`) |

## Decisions that apply

- [D-023, D-032, D-036](../../DECISIONS.md) govern data ownership, modules and patches on finished components.
- [D-046, D-047](../../DECISIONS.md) govern PlantUML sources and component context.
- [AN-C9 D96–D99, D102–D104](../analysis/AN-C9-DECISIONS.md) cover read-only scope, calculations, selection, audit and role checks. See [Questions and answers](C9-design.md#questions-and-answers) for Requirements confirmations.
- [AN-C9 D100–D101](../analysis/AN-C9-DECISIONS.md) cover UC21; Denis owns its Design according to the [plan](C9-design.md).

## Contracts (section 6 of #287)

| Operation | In one line |
|---|---|
| `getOwnMetrics(requester, fromDate, toDate, testTypeId)` | Own orders by creation date, waiting time, utilisation and follow-up adherence. `CONSULT_OWN_METRICS`. [UC11 design](C9-design.md#uc11--own-metrics) |
| `generateOperationalReport(requester, fromDate, toDate, testTypeId, room)` | Appointments by start date, cancellations, waiting time and room occupancy. `GENERATE_REPORTS`. [UC16 design](C9-design.md#uc16--operational-reports) |
| `generateGlobalStatistics(requester, fromDate, toDate)` | Current patients, orders, appointments by status, procedures and reports of the period, logins and actions per role and type. `GENERATE_STATISTICS`. [UC21 design](C9-design.md#uc21--global-statistics) |
| C1 #346, C2 #347, C3 #348, C4 #349, C5 #350, C7 #351 | Permissions, schedule and catalogue reads, order/need reads and appointment reads. [Patch contracts](C9-design.md#d-036-patch-contracts) |

## Design (`doc/design/`)

UC11 & UC16 Design ready for PR review. [Design status](C9-design.md#status)

| Side | Classes | File |
|---|---|---|
| common | `WaitingTimeSummary`, `OwnMetricsReport`, `RoomOccupancyEntry`, `OperationalReport`, `GlobalStatisticsReport`, `IOwnMetricsService`, `IOperationalReportService`, `IGlobalStatisticsService` | [C9-common.puml](../design/common/C9-common.puml) |
| server | `OwnMetricsService`, `OperationalReportService`, `GlobalStatisticsService`, `StatisticsCalculator` | [C9-server-design.puml](../design/C9-server-design.puml) |
| client | `IU_OwnMetrics`, `IU_OperationalReports`, `IU_GlobalStatistics` | [C9-client-design.puml](../design/C9-client-design.puml) |

## Sub-issues

| Use case | Design branch | Status |
|---|---|---|
| [#288 UC11 (C9 1.0.0)](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/288) | `feature/c9-design-it10` | Design PR ready. [Plan](C9-design.md) |
| [#291 UC16 (C9 1.1.0)](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/291) | `feature/c9-design-it10` | Design PR ready. [Plan](C9-design.md) |
| [#294 UC21 (C9 1.2.0)](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/294) | `feature/c9-design-uc21` | Design PR (Denis). [Plan](C9-design.md#uc21--global-statistics) |

## Links

- [C9 use cases](../use-cases/C9-use-cases.puml), [Analysis decisions](../analysis/AN-C9-DECISIONS.md), [UC11 sequence](../analysis/UC11-own-metrics-sequence.puml), [UC16 sequence](../analysis/UC16-operational-reports-sequence.puml), [UC21 sequence](../analysis/UC21-global-statistics-sequence.puml).

## Discrepancies between sources

- UC08's `IAppointmentReadService.findActiveAppointmentByNeed` is defined on sibling branch `feature/c4-design-it9` (`doc/plans/C4-design-it9.md`) and combines with C9's methods in #350. David verbally confirmed AN-C9 D97–D99 and D102 on 04/12/2026 (recorded in [C9-design.md](C9-design.md#questions-and-answers)); AN-C9-DECISIONS.md still shows *To confirm* until Analysis flips them.
