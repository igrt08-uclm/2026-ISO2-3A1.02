# Test design · UC01 – Server (C6 v1.0.0) · #189 – Manage diagnostic appointments

T.04 test design for `PatientAppointmentService`. Each TC01S case has one JUnit method in the service package.
[UC01 #187](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/187) and
[server #189](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/189) define the acceptance criteria.

**Source key.** **P** and **State for Adam** refer to the questions and handoff in [the UC01 server plan](../../plans/UC01-server.md).
**C1–C4** are rules 1–4 under [C6 domain rules, lines 173–211](../../plans/C6-design.md#L173-L211).
**D46–D53** are [AN-C6 decisions](../../analysis/AN-C6-DECISIONS.md).
**M** is [Marcos's Design confirmation on #189](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/189#issuecomment-7259156428),
which resolves the provisional EXECUTED, audit and test-type fallback behaviours in the plan.
The [server UML](../../design/C6-server-design.puml#L34-L43) and [common UML](../../design/common/C6-common.puml#L4-L43) define the classes and contract.

**Fixtures.** Fixed clock at 2026-11-29T10:00:00Z (UTC). `patient` has `USE_PATIENT_PORTAL` and is linked to P1 unless
specified. `staff` has only `MANAGE_APPOINTMENTS` and no linked patient. `A1` is owned by P1, is BOOKED and starts after
the clock unless specified. The C5 double stores appointments and filters by the requested patient. The C2 double
supplies named test types with preparation instructions. Use a fresh in-memory request repository and a recording
C6 audit per case. C5 delegation is verified separately from policy inside C5, including the C4 scheduling-need update.

## 1. Parameters and testing values

| Operations | Parameter/state | Equivalence classes | Testing values |
|---|---|---|---|
| All six | Requester permission | Required permission granted / denied | Patient versus staff with the other permission (Conjeture) |
| Four patient operations | Patient linked to account | Valid / missing | P1, null (Limit Val.), spaces (Conjeture) |
| Confirm, reschedule, cancel | Appointment ID | Own, absent, belongs to another account, blank | A1, AX, A2, null (Limit Val.), spaces (Conjeture) |
| Four patient operations | Appointment status and start | BOOKED or RESCHEDULED / CANCELLED or EXECUTED; past / now / upcoming | All four statuses; one minute before, equal to and one minute after now (Limit Val.); future EXECUTED (Conjeture) |
| List | Appointments, C2 and pending state | No / multiple eligible appointments; metadata available / denied / invalid; pending / handled | Empty (Limit Val.), mixed reverse-ordered list, successful lookup and both exceptions, pending and handled requests |
| Confirm | Confirmation flag | Unconfirmed / confirmed | false and true (Conjeture: repeat) |
| Reschedule | Preferred dates and reason | Blank, valid, too long | null, empty and spaces; 500 and 501 characters (Limit Val.); surrounding spaces (Conjeture) |
| Reschedule | Existing request | None, PENDING, HANDLED | Empty repository; duplicate; successive REQ-0001 and REQ-0002 (Limit Val.) |
| Staff pending/handle | Requests and request ID | Empty/mixed; blank/unknown/existing; PENDING/HANDLED | null, spaces, REQ-9999, REQ-0001 (Limit Val. for null/empty collection) |

## 2. Combination of the values

- Pairwise operation × required permission gives 6 × 2 = 12 combinations. Each operation has an allowed and denied case.
- Each-use cases cover the shared patient and appointment checks. Representative confirmation cases isolate ID, owner, status
  and time. Rescheduling and cancellation repeat ownership denials. Ordered precedence is exercised with denied permission
  plus missing input, missing link plus missing ID, cancelled plus past, and invalid texts plus a pending request.
- The mixed listing fixture covers status, time, ownership, ordering, enrichment and pending-state combinations. Fallback
  tests use each declared C2 exception. Each text has an independent blank and over-limit case, a shared inclusive boundary
  and an aggregated error case.
- There are 46 service cases and 3 common C6 cases. The string and schedule input domains are unbounded.

## 3. Coverage (white box)

The decision table uses the last two digits of TC01S IDs. Confirmed precedence comes from P Q7/Q10 and M.

| Decision | True | False |
|---|---|---|
| Required permission granted per operation | 01, 07, 18, 32, 36, 39 | 05, 09, 29, 33, 38, 40 |
| Linked patient missing | 06, 10 | 01, 07 |
| Appointment ID absent or blank | 11, 12 | 07 |
| Match found in the linked patient's appointments | 07 | 13, 14 |
| Cancelled | 15, 35 | 07, 17 |
| Starts after now | 02 (upcoming), 07 | 02 (past and now), 16, 31 |
| Listable status | 02 (BOOKED/RESCHEDULED), 07, 08 | 02 (CANCELLED/EXECUTED), 17 |
| C2 read returns normally | 02 | 03, 04 |
| Appointment has a pending request | 02 (earlier) | 02 (later with handled request) |
| Already confirmed | 08 | 07 |
| Preferred dates / reason blank | 20–21 / 22–23 | 18, 19 |
| Dates / reason longer than 500 | 24 / 25 | 19 |
| Reschedule field errors present | 26 | 18 |
| Duplicate pending request for this appointment | 27 | 18, 28, 45 |
| Request ID absent or blank | 41, 42 | 39 |
| Request exists | 39 | 43 |
| Existing request PENDING | 39 | 44 |

**Condition/decision and MC/DC.** For `BOOKED OR RESCHEDULED`, TC01S-02 compares BOOKED to CANCELLED for the
first condition and RESCHEDULED to CANCELLED for the second. All three are future appointments. For the full
worklist predicate, comparing future BOOKED with future CANCELLED isolates status, and comparing future BOOKED
with past or equal-time BOOKED isolates time. Null, blank and valid linked patient are covered by 06/10/01, appointment
ID by 11/12/07, request ID by 41/42/39, dates by 20/21/18 and reason by 22/23/18. For each null-or-blank check,
the null branch short-circuits. A blank non-null value and a valid value isolate the blank condition. Other
decisions have one condition or use the same outcome in both callers.

## 4. Test cases

**VE** means one `ValidationException` with exactly the stated message(s), no C6 audit, no C6 request mutation
and no C5 confirmation or cancellation. A successful C5 read may emit its own audit event in integration.
For the two field errors, the case checks their contents without asserting order. **Deny** means
`AccessDeniedException` for the requester (message `Access denied to <requester>` from the
[shared constructor](../../../common/src/main/java/es/uclm/esi/iso2/common/access/contracts/AccessDeniedException.java)) and exactly one C6
`ACCESS_DENIED` event on the missing permission. **C6 access audit** is `(patient, APPOINTMENTS_ACCESSED, PATIENT:P1)`.
A C6 unit test records C6 events. M confirms that real C5 and C6 events both remain in integration.

| ID | Operation | Input and precondition | Expected result | Source | JUnit method |
|---|---|---|---|---|---|
| TC01S-01 | `getMyUpcomingAppointments` | Patient; no own appointments | Empty list; C6 access audit for P1 | C1/C2/C4, D50 | `listsEmptyWorklist` |
| TC01S-02 | `getMyUpcomingAppointments` | Patient; own BOOKED at +2 min supplied before own RESCHEDULED at +1; own CANCELLED and EXECUTED at +1; own BOOKED at −1 and 0; other patient BOOKED at +1. Earlier eligible appointment has a pending request, later one has a handled request | Earlier RESCHEDULED then later BOOKED only; verifies C5 lookup arguments (patient, P1); each view has its C2 name/preparation and pending flag true/false; one C6 access audit | C1–C4, D48/D50/D52, M | `filtersOrdersAndEnrichesOwnUpcomingAppointments` |
| TC01S-03 | `getMyUpcomingAppointments` | Patient; T1 lookup throws AccessDeniedException for one eligible appointment, T2 lookup succeeds for another | Both appear in start order; first has empty name and preparation, second has T2 data; access audit | M, State for Adam, C4 | `listsAppointmentWhenTestTypeAccessIsDenied` |
| TC01S-04 | `getMyUpcomingAppointments` | Patient; T1 lookup throws ValidationException | Appointment still listed with empty name and preparation; access audit | M, State for Adam, C4 | `listsAppointmentWhenTestTypeIsInvalid` |
| TC01S-05 | `getMyUpcomingAppointments` | Staff with MANAGE_APPOINTMENTS only | Deny USE_PATIENT_PORTAL before linked-patient lookup | C1, D46–D47, M | `deniesListWithoutPortalPermission` |
| TC01S-06 | `getMyUpcomingAppointments` | Patient permission with null linked patient | VE: No patient record is linked to this user account; no C5 lookup | C2, D48 | `requiresLinkedPatientForList` |
| TC01S-07 | `confirmAppointment` | Patient; A1 BOOKED in future, unconfirmed | Delegates to C5 for A1, returns confirmed A1, unchanged status; C6 APPOINTMENT_CONFIRMED on APPOINTMENT:A1 | C1–C4, D51, M | `confirmsOwnAppointment` |
| TC01S-08 | `confirmAppointment` | Patient; A1 RESCHEDULED in future, already confirmed | Delegates idempotently, A1 remains confirmed; no new C6 audit | C4, D51, M, State for Adam | `doesNotAuditRepeatedConfirmation` |
| TC01S-09 | `confirmAppointment` | Staff only; null ID | Deny USE_PATIENT_PORTAL before validating input | C1, P Q7, M | `deniesConfirmationBeforeValidation` |
| TC01S-10 | `confirmAppointment` | Patient permission with spaces-only linked patient and null ID | VE: No patient record is linked to this user account; no C5 lookup | C2, P Q7 | `requiresLinkedPatientBeforeCheckingAppointmentId` |
| TC01S-11 | `confirmAppointment` | Patient; null ID | VE: The appointment is required; no C5 lookup | C3, P Q7 | `requiresAppointmentIdForConfirmation` |
| TC01S-12 | `confirmAppointment` | Patient; spaces-only ID | VE: The appointment is required; no C5 lookup | C3, P Q7 | `rejectsBlankConfirmationId` |
| TC01S-13 | `confirmAppointment` | Patient; AX absent | VE: The appointment AX was not found for your account; no C5 mutation | C3, #189 | `rejectsUnknownConfirmationId` |
| TC01S-14 | `confirmAppointment` | Patient; A2 is another patient's appointment | VE: The appointment A2 was not found for your account; no C5 mutation | C3, D48, #189 | `rejectsAnotherPatientsConfirmation` |
| TC01S-15 | `confirmAppointment` | Patient; own A1 CANCELLED before now | VE: Cancelled appointments cannot be modified; no C5 mutation | C4, P Q7 | `rejectsCancelledBeforePast` |
| TC01S-16 | `confirmAppointment` | Patient; own A1 BOOKED starting exactly now | VE: Past appointments cannot be modified; no C5 mutation | C4, P Q10 | `rejectsConfirmationAtStartTime` |
| TC01S-17 | `confirmAppointment` | Patient; own A1 EXECUTED in future | VE: Executed appointments cannot be modified; no C5 mutation | C4, M | `rejectsFutureExecutedConfirmation` |
| TC01S-18 | `requestReschedule` | Patient; own A1 BOOKED in future; valid dates and reason; empty request repository | Saved REQ-0001, A1, P1, fixed time, supplied dates/reason, PENDING; no change to C5 appointment; C6 RESCHEDULE_REQUESTED on RESCHEDULE_REQUEST:REQ-0001 | C1–C4, P Q8, D52, #187/#189 | `savesPendingRequestWithoutMovingAppointment` |
| TC01S-19 | `requestReschedule` | Patient; own A1 RESCHEDULED in future; both texts of exactly 500 characters | Saved as in 18 with both texts of 500 characters | C4, C6 design lines 206–207 | `acceptsTextsAtLimit` |
| TC01S-20 | `requestReschedule` | Patient; own A1; null preferred dates and valid reason | VE: Preferred dates are required | C4 | `rejectsNullPreferredDates` |
| TC01S-21 | `requestReschedule` | Patient; own A1; spaces-only preferred dates and valid reason | VE: Preferred dates are required | C4, State for Adam | `rejectsBlankPreferredDates` |
| TC01S-22 | `requestReschedule` | Patient; own A1; valid dates and null reason | VE: The reason is required | C4 | `rejectsNullReason` |
| TC01S-23 | `requestReschedule` | Patient; own A1; valid dates and spaces-only reason | VE: The reason is required | C4, State for Adam | `rejectsBlankReason` |
| TC01S-24 | `requestReschedule` | Patient; own A1; preferred dates of 501 characters, valid reason | VE: Preferred dates must be at most 500 characters | C4 | `rejectsLongPreferredDates` |
| TC01S-25 | `requestReschedule` | Patient; own A1; valid dates, reason of 501 characters | VE: The reason must be at most 500 characters | C4 | `rejectsLongReason` |
| TC01S-26 | `requestReschedule` | Patient; own A1; existing pending request, dates empty and reason 501 characters | One VE: Preferred dates are required + The reason must be at most 500 characters; existing request retained | C4, P Q7 | `collectsFieldErrorsBeforeCheckingDuplicate` |
| TC01S-27 | `requestReschedule` | Patient; own A1; valid texts; existing PENDING request for A1 | VE: There is already a pending reschedule request for this appointment; existing request retained | C4, P Q7, D52 | `rejectsDuplicatePendingRequest` |
| TC01S-28 | `requestReschedule` | Patient; own A1; valid texts; REQ-0001 for A1 is HANDLED | Saved REQ-0002 with PENDING and audit targeting REQ-0002; first request retained | C4, P Q8, D52 | `allowsNewRequestAfterHandling` |
| TC01S-29 | `requestReschedule` | Staff only; null ID and null texts | Deny USE_PATIENT_PORTAL | C1, P Q7, M | `deniesRescheduleWithoutPortalPermission` |
| TC01S-30 | `requestReschedule` | Patient; A2 belongs to another patient; invalid texts | VE: The appointment A2 was not found for your account; no new request | C3/C4, P Q7, #189 | `checksOwnershipBeforeRescheduleFields` |
| TC01S-31 | `requestReschedule` | Patient; own A1 BOOKED before now; valid texts | VE: Past appointments cannot be modified; no new request | C4, P Q10, D52 | `rejectsPastReschedule` |
| TC01S-32 | `cancelAppointment` | Patient; own A1 RESCHEDULED and in future | Delegates to C5 for A1; returns CANCELLED A1 and it is still present; C6 APPOINTMENT_CANCELLED on APPOINTMENT:A1 | C1–C4, D53, D-022, M | `cancelsWithoutDeletingAppointment` |
| TC01S-33 | `cancelAppointment` | Staff only; A1 | Deny USE_PATIENT_PORTAL | C1, M | `deniesCancellationWithoutPortalPermission` |
| TC01S-34 | `cancelAppointment` | Patient; A2 belongs to another patient | VE: The appointment A2 was not found for your account; no C5 mutation | C3/C4, D48/D53, #189 | `rejectsAnotherPatientsCancellation` |
| TC01S-35 | `cancelAppointment` | Patient; own A1 CANCELLED and in future | VE: Cancelled appointments cannot be modified; no C5 mutation | C4, D53 | `rejectsAlreadyCancelledAppointment` |
| TC01S-36 | `getPendingRescheduleRequests` | Staff; empty repository; service convenience constructor | Empty list; no C6 audit or linked-patient lookup | C1/C4, P Q4–Q5/Q9, M | `listsEmptyPendingRequestsWithDefaultRepository` |
| TC01S-37 | `getPendingRescheduleRequests` | Staff; one HANDLED and two PENDING requests | Both pending requests only; no C6 audit or linked-patient lookup | P Q4, C6 design §3, D52, M | `returnsOnlyPendingRequests` |
| TC01S-38 | `getPendingRescheduleRequests` | Patient portal permission only | Deny MANAGE_APPOINTMENTS | C1, P Q4, M | `deniesPendingListWithoutAdmissionsPermission` |
| TC01S-39 | `markRescheduleRequestHandled` | Staff; existing PENDING REQ-0001 | Returns HANDLED copy, preserves other fields and original PENDING value, replaces stored request, removes it from pending list; C6 RESCHEDULE_REQUEST_HANDLED on RESCHEDULE_REQUEST:REQ-0001 | C1/C4, C6 design §1, D52 | `handlesAndKeepsRequest` |
| TC01S-40 | `markRescheduleRequestHandled` | Patient portal permission only; null request ID | Deny MANAGE_APPOINTMENTS before ID validation | C1, P Q4, M | `deniesHandlingBeforeValidation` |
| TC01S-41 | `markRescheduleRequestHandled` | Staff; null request ID | VE: The reschedule request is required | C4 | `rejectsNullRequestId` |
| TC01S-42 | `markRescheduleRequestHandled` | Staff; spaces-only request ID | VE: The reschedule request is required | C4 | `rejectsBlankRequestId` |
| TC01S-43 | `markRescheduleRequestHandled` | Staff; unknown REQ-9999 | VE: There is no reschedule request with the id REQ-9999 | C4 | `rejectsUnknownRequestId` |
| TC01S-44 | `markRescheduleRequestHandled` | Staff; existing HANDLED REQ-0001 | VE: The reschedule request REQ-0001 is already handled; record remains unchanged | C4, D52 | `rejectsAlreadyHandledRequest` |
| TC01S-45 | `requestReschedule` | Patient; own A1; valid texts; existing PENDING REQ-0001 for a different appointment A3 | Saved REQ-0002 for A1 with PENDING and audit targeting REQ-0002; REQ-0001 remains PENDING | C4, P Q8, D52 | `allowsRequestWhenAnotherAppointmentHasPendingRequest` |
| TC01S-46 | `requestReschedule` | Patient; own A1; otherwise valid short texts with surrounding spaces | Saved as in 18 with the spaces removed, per Javier's handoff | State for Adam, 98626a1 | `storesTrimmedRescheduleTexts` |

### Common classes of UC01

| ID | Input | Expected result | Source |
|---|---|---|---|
| TC01C-01 | Construct `PatientAppointmentView` with an appointment, name, preparation and pending flag true | Every accessor exposes its supplied value | [C6 common UML, lines 4–11](../../design/common/C6-common.puml#L4-L11), C6 design §1, D50 |
| TC01C-02 | Construct PENDING `RescheduleRequest` with all seven fields, then call `handled()` | The original keeps all fields and stays PENDING. The returned copy preserves every other field and is HANDLED | [C6 common UML, lines 13–30](../../design/common/C6-common.puml#L13-L30), C6 design §1, D52 |
| TC01C-03 | Read `RescheduleRequestStatus.values()` | Exactly the literals PENDING and HANDLED | [C6 common UML, lines 26–30](../../design/common/C6-common.puml#L26-L30), D52 |

## 5. Not covered / Not defined

Confirmed by Design (Marcos, #189, 29/11): EXECUTED appointments are neither listed nor modified, with the text "Executed appointments cannot be modified"; confirm and cancel keep the double audit entry; denials are audited as ACCESS_DENIED; reads are not audited. The existing cases already cover these points.

- **Q1 (Javier/Design).** Is a secondary key required when eligible appointments have equal start times (C4)?
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: no second criterion, stable sort by time, so the order of C5 is kept.
- **Q2 (Javier/Design).** What is the behaviour if C5 lookup, confirmation or cancellation fails after its own side effects?
  The plan specifies C6 validation, delegation and normal auditing.
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: no rollback, the exception goes up and nothing is audited (checked in confirm).
- **Q3 (Javier/Design).** Does request ID formatting have specified behaviour beyond four digits?
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: REQ-%04d with size+1, after 9999 it continues as REQ-10000, no limit.
- **Q4 (Javier/Design).** Should a raw value longer than 500 characters pass when trimming brings it to 500?
  The handoff describes trimming before validation, while C6 design lines 206–207 give the limit without specifying that order.
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: 500-character limit applied after strip.
- **Q5 (Javier/Design).** Are C6/C7 DTO lists validated or defensively copied?
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: lists are neither validated nor copied, returned as they are.
- **Integration.** The C6 module depends on `common` and does not link the C5 implementation. Service tests verify C5
  calls and C6 audit. A cross-component fixture would wire C4/C5/C6 with one audit recorder and a future booked
  appointment. Confirm once and repeat to check that C6 audits only the transition and C5 keeps its own events.
  Request a reschedule and reload through C5 to check the slot is unchanged. Cancel and reload to check that the same
  appointment is CANCELLED, the C4 need is PENDING and both C5 and C6 cancellation events remain (C4, D53, M).
