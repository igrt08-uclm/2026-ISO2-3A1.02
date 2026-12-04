# Plan – C9 Statistics Design (#287)

Iteration 10 · Milestone 7 · `feature/c9-design-it10`

Marcos approved proceeding with the local Design draft on 04/12/2026. This draft covers [UC11 (C9 1.0.0, #288)](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/288) and [UC16 (C9 1.1.0, #291)](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/291). Denis owns [UC21 (C9 1.2.0, #294)](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/294).

Sources: [AN-C9 D96–D104](../analysis/AN-C9-DECISIONS.md), [UC11 sequence](../analysis/UC11-own-metrics-sequence.puml), [UC16 sequence](../analysis/UC16-operational-reports-sequence.puml), [C9 use cases](../use-cases/C9-use-cases.puml), and [team decisions](../../DECISIONS.md) (D-023, D-032, D-036, D-046, D-047).

## Questions and answers

David (Requirements) verbally confirmed the following interpretations on 04/12/2026 (recorded here; AN-C9-DECISIONS.md status update to *Agreed* can follow in a docs PR).

| Analysis item | Interpretation in this draft |
|---|---|
| D97, *Analysis reading* | BOOKED, RESCHEDULED and EXECUTED appointments contribute to waiting time and booked minutes. A missing order omits the waiting-time sample. Follow-up adherence includes non-cancelled needs due in the inclusive period and on or before today. Figures with no sample or zero denominator are unavailable. Each use case has its own control and both use the same calculation helper. |
| D98 | UC11 selects the requester's own orders by creation date, optionally by test type. It follows their need IDs to appointments without another date filter and measures offered schedule minutes in the selected period for those appointments' rooms. |
| D99 | UC16 selects appointments by local start date in every state. Optional test type and room filters are combined when both are given. CANCELLED contributes to total and cancelled counts only. |
| D102, event names and UC11 period check | Use `ACCESS_DENIED`, `OWN_METRICS_CONSULTED` and `OPERATIONAL_REPORT_GENERATED`. Audit successful empty reports as well. UC11 rejects an end date earlier than the start date, as UC16 does. The UC21 event is reserved for Denis. |

## Target design

| Maven location | Java packages |
|---|---|
| `common` | `es.uclm.esi.iso2.common.statistics.domain`, `es.uclm.esi.iso2.common.statistics.contracts` |
| `server/c9-statistics` (`server-c9-statistics`) | `es.uclm.esi.iso2.server.statistics.service` |
| `client/c9-statistics` (`client-c9-statistics`) | `es.uclm.esi.iso2.client.statistics.presentation` |

C9 calculates non-persisted views on demand. The [common diagram blocks](../design/common/C9-common.puml) define the field types and public contracts. `IOwnMetricsService.getOwnMetrics(requester, fromDate, toDate, testTypeId)` returns `OwnMetricsReport`. `IOperationalReportService.generateOperationalReport(requester, fromDate, toDate, testTypeId, room)` returns `OperationalReport`. Both declare `AccessDeniedException` and `ValidationException`.

- `WaitingTimeSummary` exposes the sample count, mean, minimum and maximum. The three figures are null with zero samples and `isAvailable()` returns `sampleCount > 0`.
- `OwnMetricsReport` echoes the period and nullable type filter and carries the order count, waiting time, booked and offered minutes, utilisation percentage, eligible and executed follow-up counts, and adherence percentage.
- `RoomOccupancyEntry` carries a room, booked and offered minutes and nullable occupancy percentage.
- `OperationalReport` echoes the period and nullable type and room filters. It carries the total and cancelled appointment counts, cancellation percentage, total booked and offered minutes, total occupancy percentage, waiting time and a defensive unmodifiable copy of the room entries sorted alphabetically by room.

### Shared server rules

1. Check that the requester is active and has the use case permission. On denial record `ACCESS_DENIED` with that permission name as target and throw `AccessDeniedException`.
2. Require both dates. A missing date raises `ValidationException("The period is required.")`. A reversed period raises `ValidationException("The end date cannot be before the start date.")`. Date ranges include both endpoints. Normalize blank optional filters to null.
3. Count waiting-time samples from BOOKED, RESCHEDULED and EXECUTED appointments with a resolvable order. Calculate `Math.max(0L, ChronoUnit.DAYS.between(order.getCreationDate(), appointment.getStart().toLocalDate()))`. An empty sample produces `WaitingTimeSummary(0, null, null, null)`.
4. Sum booked minutes with `Duration.between(appointment.getStart(), appointment.getEnd()).toMinutes()` for those three appointment states, independent of order resolution. For each active schedule of a target room, add the positive schedule duration in minutes on each date in the period matching its days of week. Compute percentages as `numerator * 100.0 / denominator` for positive denominators and null for zero denominators.

`OwnMetricsService` and `OperationalReportService` realize their common interfaces. Both receive `IRoleManagementService`, `IAuditRecorder`, `IOrderStatisticsReadService`, `IAppointmentReadService` and `ISystemParameterService`. `OwnMetricsService` also receives a `Clock`. Package-private `StatisticsCalculator` shares waiting-time, offered-minutes and percentage calculations and is available for reuse by a future UC21 control in the same package.

### UC11 · Own metrics

- Require `CONSULT_OWN_METRICS`. Read only the requester's orders with `getOwnOrdersInPeriod`. With zero orders, return zero counts and minutes and unavailable metrics, without reading appointments or schedules.
- For matching orders, read non-cancelled appointments by need IDs with `findAppointmentsByNeedIds`. Calculate waiting time against their orders. For resource utilisation, sum those appointments' booked minutes and the offered minutes of their distinct rooms from `getSchedules`.
- For adherence, select needs from the matching `FollowUpOrder` instances where status differs from CANCELLED and the due date is in the inclusive period and on or before `LocalDate.now(clock)`. Count eligible needs with an EXECUTED appointment once per need. Divide executed needs by eligible needs as a percentage.
- Before returning either result, record `OWN_METRICS_CONSULTED` with target `"USER:" + requester`.

### UC16 · Operational reports

- Require `GENERATE_REPORTS`. Read appointments of every state with `findAppointmentsInPeriod`. With zero appointments, return zero counts and minutes, an empty room list, unavailable waiting time and null rates.
- Count CANCELLED appointments and divide by all matching appointments as a percentage. For waiting time, resolve orders for the need IDs of non-cancelled appointments using `getOrdersByNeedIds`.
- Obtain schedules through `getSchedules`. With a room filter, use only that room. With only a type filter, use the room of the test type from `getTestType` if found, together with all distinct rooms in the matching appointments. With neither filter, use all distinct rooms with active schedules together with all distinct rooms in the matching appointments.
- Compute per-room booked and offered minutes and occupancy. Sum the minutes across rooms and calculate the total rate from those sums.
- Before returning either result, record `OPERATIONAL_REPORT_GENERATED` with target `"PERIOD:" + fromDate + ".." + toDate`.

## D-036 patch contracts

The patches are separate from this C9 draft. D103 identifies the source-component reads.

| Patch | Contract |
|---|---|
| [C1 #346](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/346) | Part 1 adds `CONSULT_OWN_METRICS` (physician), `GENERATE_REPORTS` (admissions staff) and `GENERATE_STATISTICS` (system administrator). The handoff reports David implemented this on `feature/C1-patch-1.2.6`. Part 2 proposes `IAuditStatisticsReadService` for Denis's UC21. |
| [C2 #347](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/347) | Add the two C9 permissions to `SystemParameterService.checkReadPermission` for the existing read operations `getTestTypes`, `getTestType` and `getSchedules` without requiring `CONFIGURE_SYSTEM`. C9 uses the existing interface. The UC02 Timer read belongs to Denis. |
| [C4 #349](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/349) | Add `IOrderStatisticsReadService` in `common.orders.contracts`, realized in `server-c4-orders`, and `OrderWithNeeds(order : ClinicalOrder, needs : List<SchedulingNeed>)` in `common.orders.domain`. |
| [C5 #350](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/350) | Extend the UC08 `IAppointmentReadService` in `common.appointments.contracts`, realized by `AppointmentService`. Keep the UC08 `findActiveAppointmentByNeed` contract and leave UC02 and UC21 reads to Denis. |

The two C4 and two C5 operations below throw `AccessDeniedException` and `ValidationException`.

| Operation | Permission and result |
|---|---|
| `getOwnOrdersInPeriod(requester : String, fromDate : LocalDate, toDate : LocalDate, testTypeId : String) : List<OrderWithNeeds>` | `CONSULT_OWN_METRICS`. Read own orders via `IClinicalOrderRepository.findByRequester` and needs via `ISchedulingNeedRepository.findByOrderId`. Filter by inclusive creation date and optional test type. |
| `getOrdersByNeedIds(requester : String, needIds : Collection<String>) : Map<String, ClinicalOrder>` | `GENERATE_REPORTS`. Map each found need ID to its order. Denis may add `countOrdersInPeriod` under `GENERATE_STATISTICS` for UC21. |
| `findAppointmentsByNeedIds(requester : String, needIds : Collection<String>) : List<Appointment>` | `CONSULT_OWN_METRICS`. Return non-cancelled appointments matching the given need IDs. |
| `findAppointmentsInPeriod(requester : String, fromDate : LocalDate, toDate : LocalDate, testTypeId : String, room : String) : List<Appointment>` | `GENERATE_REPORTS`. Return all states filtered by inclusive `start.toLocalDate()` and each supplied optional filter. |

UC08's `findActiveAppointmentByNeed` is specified on sibling branch `feature/c4-design-it9` (`doc/plans/C4-design-it9.md`), not yet merged into `develop`; #350 combines it with the two C9 methods above.

## Client layout and texts

The [client diagram](../design/C9-client-design.puml) defines each constructor with its C9 service, `ISystemParameterService`, requester and `onBack`. `loadFilters()` populates test types and, for UC16, rooms from schedules. From and To accept `dd/MM/yyyy` and default to `today.minusDays(30)` and `today`. Each boundary has a Back button using `onBack`. Show the empty message without figures on empty results. Access denial disables inputs and the report action and keeps Back enabled.

| Use case | Title and welcome button | Controls and read-only results |
|---|---|---|
| UC11, `CONSULT_OWN_METRICS` | **My Order Metrics** | Test type combo with **All test types** and the configured types. **Calculate** calls `onCalculateMetrics()`. The **Metric / Value** table shows **Orders in period**, **Average waiting time**, **Minimum waiting time**, **Maximum waiting time**, **Resource utilisation**, **Follow-up adherence**. |
| UC16, `GENERATE_REPORTS` | **Operational Reports** | Test type combo with **All test types** and the configured types. Room combo with **All rooms** and rooms from schedules. **Generate report** calls `onGenerateReport()`. The **Metric / Value** summary shows **Total occupancy rate**, **Average waiting time**, **Minimum waiting time**, **Maximum waiting time**, **Cancelled appointments**. The room table has **Room**, **Booked (min)**, **Offered (min)** and **Occupancy (%)**. FR16 displays the report on screen without file export. |

Use `X.X days` for average waiting time, `N days` for minimum and maximum, `XX.X %` for rates, `N (XX.X %)` for the cancellation count and rate, and `Not available` for unavailable figures.

| Condition | UC11 | UC16 |
|---|---|---|
| Empty | No orders found in the selected period. | No appointments found in the selected period. |
| Invalid date format | Enter valid dates in dd/MM/yyyy format. | Enter valid dates in dd/MM/yyyy format. |
| End before start | The end date cannot be before the start date. | The end date cannot be before the start date. |
| Access denied | You do not have permission to consult own order metrics. | You do not have permission to generate operational reports. |
| Unexpected error | The metrics could not be loaded. | The operational report could not be generated. |

## Files and steps

| Step | Deliverable | Commit |
|---|---|---|
| 1 | Record specification, pending Requirements decisions and patch contracts in this plan and [C9 context](C9-context.md). | `6a22f74` |
| 2 | Define reusable common blocks, [server design](../design/C9-server-design.puml) with inline patch contracts, and [client design](../design/C9-client-design.puml) with both boundaries. | `6a22f74` |
| 3 | Render the [server PNG](../design/C9-server-design.png) and [client PNG](../design/C9-client-design.png), verify includes, check whitespace and run Maven. | `6a22f74` |

## Verification

- PlantUML rendered both diagrams successfully and their layouts were reviewed. Server PNG: 3330 × 1936. Client PNG: 3217 × 975. All shared sub-block references resolve.
- `mvn -B -ntp verify`: BUILD SUCCESS, exit 0. Existing tests and coverage checks passed.
- `git diff --check` and the trailing-whitespace scan of the new text files passed.

## Status

Design ready for review on `feature/c9-design-it10` (`6a22f74`); David confirmed AN-C9 D97–D99 & D102 on 04/12/2026. Opening PR (`Refs #287, #288, #291`), posting #347/#349/#350 contracts for owner review, and handing off UC21 to Denis.
