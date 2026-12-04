# Design – UC08 – Track own orders and consult execution schedules

| | |
|---|---|
| **Component** | C4 Clinical orders 1.2.0 · FR08 |
| **Iteration** | Iteration 9 · Milestone 6 |
| **Issues** | [#72 UC08](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/72) · [#73 Client](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/73) · [#74 Server](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/74) |
| **Branch** | `feature/c4-design-it9` |
| **Analysis** | [AN-C4 D81–D87](../AN-C4-DECISIONS.md#d81--iteration-9-covers-uc08) · [UC08 sequence](../analysis/UC08-track-orders-sequence.puml) · [PR #355](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/355) |
| **Design approved by** | Marcos, 04/12/2026 |

## Questions and answers

- **Where does the UC08 control live?** `OrderTrackingService` realizes `Control_TrackOrders`, following `PatientFollowUpReadService`. C5's `AppointmentService` already injects `IClinicalOrderService`. The separate C4 service can read C5 without a constructor cycle.
- **What does each row represent?** One scheduling need, with status derived from C4, C5 and C7. David confirmed D83 and D84 on 04/12 in PR #355, including the case recorded with `performed = false` and the row granularity.
- **How are schedules obtained?** Reuse the C5 free-slot computation for the selected own order, from today through today plus 30 days inclusive. C4 checks that the test type remains active before asking C5.
- **Where do the new reads belong?** C5 owns appointment and slot reads, and C7 owns execution and report reads. The dependency contracts below go through the D-036 patch issues.

## Proposed D-036 dependency contracts

### C5 [#350](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/350)

In `server-c5-appointments`, extend the existing `es.uclm.esi.iso2.common.appointments.contracts.IAppointmentService` free-slot read to allow `ORDER_PROCEDURES` as well as `MANAGE_APPOINTMENTS`. C2 `getTestType` and `getSchedules` already allow `ORDER_PROCEDURES`.

```text
getFreeSlots(requester : String, testTypeId : String, fromDate : LocalDate, toDate : LocalDate) : List<TimeSlot> throws AccessDeniedException, ValidationException
```

Add `IAppointmentReadService` to the same contracts package, realized by `AppointmentService`.

```text
findActiveAppointmentByNeed(requester : String, needId : String) : Optional<Appointment> throws AccessDeniedException, ValidationException
```

Allow `ORDER_PROCEDURES` or `MANAGE_APPOINTMENTS`. Audit denial as `APPOINTMENT_ACCESS_DENIED` with target `"ORDER_PROCEDURES"` or `"appointments"`. Reject null or blank need IDs with `ValidationException`. Read `IAppointmentRepository.findByNeedId(needId : String) : List<Appointment>` and return the current `BOOKED`, `RESCHEDULED` or `EXECUTED` appointment, or `Optional.empty()`. Ignore earlier `CANCELLED` appointments for a rebooked need (AN-C5 D41).

Denis can add C8 UC02 reads to `IAppointmentReadService` in #350. C9 UC11, UC16 and UC21 can extend the interface in the same patch.

### C7 [#351](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/351)

Add `es.uclm.esi.iso2.common.reports.contracts.IExecutionStatusReadService`, implemented in `server-c7-reports`.

```text
getReportStatusByAppointment(requester : String, appointmentId : String) : Optional<ReportStatus> throws AccessDeniedException, ValidationException
```

Allow `ORDER_PROCEDURES` and audit denial as `ACCESS_DENIED` with target `"ORDER_PROCEDURES"`. Reject null or blank appointment IDs with `ValidationException`. Use `IProcedureExecutionRepository.findByAppointment` and `IDiagnosticReportRepository.findByExecution`. Return `Optional.of(report.getStatus())` when both records exist and `Optional.empty()` otherwise.

Denis can add C8 UC02 reads and C9 UC21 can add its reads or counts in #351.

## Target design

### C4 common

In `es.uclm.esi.iso2.common.orders.domain`, define the non-persisted view `OrderTrackingEntry` with these fields.

| Type | Fields |
|---|---|
| `String` | `orderId`, `needId`, `patientId`, `patientName`, `testTypeId`, `testTypeName` |
| `LocalDate` | `creationDate`, `dueDate` |
| `OrderFulfilmentStatus` | `status` |
| Nullable `LocalDateTime` | `appointmentStart` |

`OrderFulfilmentStatus` is an enum in the same package with `PENDING_SCHEDULING`, `BOOKED`, `EXECUTED`, `REPORT_VALIDATED`, and `CANCELLED`.

In `es.uclm.esi.iso2.common.orders.contracts`, define `IOrderTrackingService`.

```text
getOwnOrders(requester : String) : List<OrderTrackingEntry> throws AccessDeniedException, ValidationException
getExecutionSchedules(requester : String, orderId : String) : List<TimeSlot> throws AccessDeniedException, ValidationException
```

### C4 server

`es.uclm.esi.iso2.server.orders.service.OrderTrackingService` realizes the read-only interface and requires an active user with `ORDER_PROCEDURES` through C1 on both operations. On denial, record `ORDER_ACCESS_DENIED` with target `"ORDER_PROCEDURES"` and throw `AccessDeniedException`. D82 and the analysis sequence use the generic name `ACCESS_DENIED` for this path. The design uses `ORDER_ACCESS_DENIED`, the existing C4 event used by `ClinicalOrderService` and `PatientFollowUpReadService`. The authorization and lookup APIs already provided by C1, C2 and C3 suffice.

Add `findByRequester(requester : String) : List<ClinicalOrder>` to `IClinicalOrderRepository` and `InMemoryClinicalOrderRepository`. Return orders for which `order.getRequester().equals(requester)`, in insertion order, or an empty list.

**Own orders.** Read orders by requester and their needs via `ISchedulingNeedRepository.findByOrderId`. Use `IPatientService.getPatient(requester, patientId)` for the patient name. C3 accepts `ORDER_PROCEDURES` and records `PATIENT_ACCESSED` (AN-C2-C3 D26 and AN-C4 D86). Use `ISystemParameterService.getTestType(requester, testTypeId)` for the test-type name. If that lookup throws `ValidationException`, retain the row with `testTypeName = ""`. Propagate access denials and unexpected failures.

| Scheduling need and related records | Derived status | Appointment start |
|---|---|---|
| `CANCELLED`, including a pending need cancelled on patient discharge (D-024) | `CANCELLED` | null |
| `PENDING`, including a UC13 cancellation that returned the need to `PENDING` (AN-C5 D41) | `PENDING_SCHEDULING` | null |
| `BOOKED` with no active appointment returned by C5 | `PENDING_SCHEDULING` | null |
| `BOOKED` with a `BOOKED` or `RESCHEDULED` appointment | `BOOKED` | `appointment.getStart()` |
| `BOOKED` with an `EXECUTED` appointment and C7 returning `Optional.of(ReportStatus.VALIDATED)` | `REPORT_VALIDATED` | `appointment.getStart()` |
| `BOOKED` with an `EXECUTED` appointment and C7 returning empty or `Optional.of(ReportStatus.DRAFT)`, including applicable `performed = false` records | `EXECUTED` | `appointment.getStart()` |

Call `IAppointmentReadService.findActiveAppointmentByNeed(requester, needId)` only for `BOOKED` needs. Call `IExecutionStatusReadService.getReportStatusByAppointment(requester, appointment.getAppointmentId())` only for `EXECUTED` appointments. Sort by creation date descending, then due date ascending, preserving repository order on ties. Record `OWN_ORDERS_ACCESSED` with target `"USER:" + requester` before returning, including an empty result.

**Execution schedules.** After authorization, reject null or blank IDs, missing orders and orders belonging to another requester with the same `ValidationException` text, “Order not found.” Use `today = LocalDate.now(clock)` from the injected `Clock`. Read the order's test type from C2. If inactive, throw `ValidationException` with “This test type is no longer active; no execution schedules are available.” Propagate the C2 validation message if lookup fails. Call `IAppointmentService.getFreeSlots(requester, order.getTestTypeId(), today, today.plusDays(30))`. The range comprises 31 inclusive calendar days and fits `AppointmentService.MAX_RANGE_DAYS = 31`. After retrieval, record `EXECUTION_SCHEDULES_ACCESSED` with target `"ORDER:" + orderId`, including when the slot list is empty.

### C4 client

In `es.uclm.esi.iso2.client.orders.presentation`, add `IU_TrackOrders <<boundary>>`.

```text
IU_TrackOrders(orderTrackingService : IOrderTrackingService, requester : String, onBack : Runnable)
loadData() : void
onSelectOrder(orderId : String) : void
```

The `IU_Welcome` entry button and window title read **My Orders & Schedules**. The entry is available to users with `ORDER_PROCEDURES`. The Swing screen is read-only and has **Refresh** and **Back** controls. **Refresh** calls `loadData()`; **Back** invokes `onBack`. On access denial, disable the tables and Refresh and keep Back enabled.

| Table | Columns |
|---|---|
| **Own orders** | **Patient**, **Test type**, **Order date** (`dd/MM/yyyy`), **Due date** (`dd/MM/yyyy`), **Status**, **Appointment** (`dd/MM/yyyy HH:mm`, blank when absent) |
| **Available execution schedules – next 30 days** | **Room**, **Date** (`dd/MM/yyyy`), **Start** (`HH:mm`), **End** (`HH:mm`) |

Display one row per need. In enum order the status labels are **Pending scheduling**, **Booked**, **Executed**, **Report validated**, and **Cancelled**. The detail starts blank. Clear it on selection changes, reload and errors. A selected row supplies its order ID to the schedules read.

| State | Exact display text |
|---|---|
| Empty orders | You have no clinical orders. |
| Empty free slots | No free execution slots are available in the next 30 days. |
| Missing or foreign order | Order not found. |
| Deactivated test type | This test type is no longer active; no execution schedules are available. |
| Access denied | You do not have permission to track orders. |
| Unexpected orders load failure | The orders could not be loaded. |
| Unexpected schedules load failure | The execution schedules could not be loaded. |

## Files and PlantUML summary

| File | Action |
|---|---|
| [C4-design-it9.md](C4-design-it9.md) | Create the UC08 design and handoff. |
| [C4-common.puml](../design/common/C4-common.puml) | Add shared enum, view and tracking contract definitions. |
| [C4-server-design.puml](../design/C4-server-design.puml) | Add the UC08 control, repository read and C5/C7 dependencies. Declare the proposed patch interfaces inline as in the [C6 server design](../design/C6-server-design.puml). |
| [C4-client-design.puml](../design/C4-client-design.puml) | Add the boundary and its contract, view and slot dependencies. |
| [Server PNG](../design/C4-server-design.png) and [client PNG](../design/C4-client-design.png) | Regenerate both previews. |
| [C4-context.md](C4-context.md) | Update UC08 decisions, contracts, diagrams and issue status. |

## Steps

- [ ] 1. Document the approved design and proposed D-036 interfaces. Commit hash pending.
- [ ] 2. Update the common, server and client diagrams, render both previews, and update the C4 context. Commit hash pending.
- [ ] 3. Verify the design and hand off #350 and #351 for owner review. Commit hash pending.

## Verification

- [x] Trace #72, #73 and #74 to the D81–D87 design paths for ownership, permissions and audit, one row per need, all five states, slot retrieval and the read-only screen.
- [x] Check design paths for empty data, no active appointment, unknown or foreign order, deactivated test type and failed reads.
- [x] Render both diagrams with resolved `!includesub` references and inspect the previews. PlantUML uses the diagram IDs for output filenames. Move the rendered files to the tracked preview paths. Server is 3506 × 3364 and client is 3073 × 1159.
- [x] `git diff --check` passes. `mvn -B -ntp verify` reports `BUILD SUCCESS` and all coverage checks pass.

The checklist covers the Design discipline. Unit and integration test design remains with Testing.

## Status

- **In progress:** Nothing. Design files and verification are ready for parent review.
- **Next step:** Review and commit the C4 design files and record the commit hash. Share the proposed `IAppointmentReadService` and `IExecutionStatusReadService` contracts with the C5 and C7 owners in #350 and #351.
- **Open questions:** D-036 owner review for #350 and #351.
- **Last update:** 04/12/2026, Marcos Loro.
