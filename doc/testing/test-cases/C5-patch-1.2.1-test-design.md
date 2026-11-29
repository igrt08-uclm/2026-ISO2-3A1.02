# Test design · C5 1.2.1 · Patient confirmation, ownership and execution (#245)

**Designed by Testing (Adam Gouram) following lesson T.04.** Sources: [#245](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/245), [patch Q1–Q8 and State for Adam](../../plans/C5-patch-1.2.1.md), [C6 D48, D50–D53](../../plans/C6-design.md), [C7 D62](../../plans/C7-design.md), common 1.12.0 contracts at b7c557b. Commit c4da14d locates the structural decisions. Existing audit and slot conventions follow the [UC13](UC13-server-test-design.md) and [UC14](UC14-server-test-design.md) designs.

## 1. Parameters and testing values

| Parameter | Equivalence classes and representatives | Limit Val. | Conjeture (error guessing) |
|---|---|---|---|
| Effective grant | M = MANAGE_APPOINTMENTS, P = USE_PATIENT_PORTAL, R = RECORD_EXECUTIONS, N = none | One grant or zero | A physician could see another worklist. |
| Identity | Linked to target P-0001, linked to P-0002, unlinked (null); requester and physician equal/different | One matching identity versus zero | An absent link could bypass ownership. |
| Appointment ID | Existing APT-0001, unknown APT-9999, blank (null, empty, whitespace) | Zero characters or one space | Successful access might be recorded for a missing target. |
| Time and status | Before/after fixed now; BOOKED, RESCHEDULED, CANCELLED, EXECUTED | One minute before/after now for confirmation | Execution could release a slot. |
| Confirmation | Legacy or explicit constructor, stored false/true | Both Boolean values | Moving could retain an obsolete confirmation. |
| Seed day | Monday/Friday startup | Next working day and seven days earlier | Counting from startup produces a different date. |

## 2. Combination of values

Use fresh repositories, clock and recording doubles per invocation. Use the UC13 fixture (2026-11-24 08:00 UTC), P-0001, TT-01, Room 1, APT-0001 and NEED-0001. Use valid grid slots for scheduling. Arrange specific statuses and flags directly in the repository; supply a second valid pending need for the competing booking. Snapshot repository, audit and C4 counters before acting. Configure grants per invocation to preserve existing test fixtures. For UC14 reuse the day with two patients and two physicians. Compare the same actor with different grants when isolating permissions.

## 3. Decision, condition/decision and MC/DC coverage

| Decision | Vectors, outcomes and independent effects |
|---|---|
| M or P, then ownership when relying on P | M only → admit, P only and own → admit, N → deny. Compare each admitted TC13S-102 variant with TC13S-106. The implementation uses sequential single-condition checks. |
| Ownership denial: blank(link) or link differs | Own (F,F → F), other (F,T → T), unlinked (T,unevaluated → T), TC13S-102/105. Other/own isolates mismatch. A null link short-circuits equality. Holding mismatch false while making the link blank is infeasible for a valid target. |
| Execution denial: lacks M and lacks R | M only (F,T → F), R only (T,F → F), neither (T,T → T); TC13S-114/115 and 117/118. Compare each permitted vector with neither. The second logical value is masked for M. |
| Physician worklist: M or (R and nonnull requester and requester equals physician) | TC14S-17/18: compare M only versus N targeting another; R only versus N targeting self; R only targeting self versus targeting another. These pairs isolate M, R and equality. A null requester cannot have effective R under C1; the evaluated false outcome and independent pair for the nonnull guard are infeasible. |
| Confirmation status, past and idempotence; release path | TC13S-102–105,107 vary status, time, ownership or flag against a successful case. TC13S-110 covers direct portal release; existing staff cancellation tests cover the pending lookup. These are sequential decisions. |

## 4. Cases, outputs and postconditions

Each ID identifies one JUnit method. Parameterize alternatives in a row with fresh fixtures. TC13S-100/101 belong to AppointmentModelTest, later TC13S cases to AppointmentServiceTest and TC14S cases to DailyScheduleServiceTest. The previous maxima are 99 and 16. Model tests have no audit. For mutations compare returned and stored fields with the starting fixture. Reads and refusals preserve appointments. Audit deltas use the acting requester. Validation adds no success event. Denial means AccessDeniedException carrying the requester and one APPOINTMENT_ACCESS_DENIED on the specified resource, or SCHEDULE_ACCESS_DENIED on schedule in UC14. A denotes APPOINTMENT:APT-0001.

| ID | Method | Inputs and operation | Expected output and postconditions |
|---|---|---|---|
| TC13S-100 | legacyConstructorDefaultsToUnconfirmed | Construct with nine arguments | Flag false. |
| TC13S-101 | constructorRetainsConfirmation | Ten arguments, last false/true | Flag equals supplied value. |
| TC13S-102 | confirmsEligibleAppointment | Confirm future BOOKED/RESCHEDULED, flag false, M or own P; include one minute after now | Only flag becomes true; one APPOINTMENT_CONFIRMED on A. |
| TC13S-103 | repeatedConfirmationIsIdempotent | Own P confirms future BOOKED twice | Field-equal results, stored flag true, exactly one confirmation event across both calls. |
| TC13S-104 | refusesTerminalConfirmation | Own P, future CANCELLED/EXECUTED | ValidationException with cancelled/executed message below. |
| TC13S-105 | refusesConfirmationWithoutOwnership | Other/unlinked P confirms valid target | Denial on A. |
| TC13S-106 | requiresPortalOrManager | N requests confirm/cancel/list by patient, valid targets | Denial on appointments; no C4 release. |
| TC13S-107 | refusesPastConfirmation | Own P, BOOKED one minute before now | ValidationException with “The appointment APT-0001 is in the past”. |
| TC13S-108 | validatesConfirmationId | M confirms blank/unknown ID | ValidationException. |
| TC13S-109 | movingClearsConfirmation | M moves confirmed BOOKED to another valid free slot | RESCHEDULED, flag false, new slot, same appointment and need; APPOINTMENT_RESCHEDULED on A. |
| TC13S-110 | portalCancellationReleasesNeedDirectly | Own P cancels future BOOKED with booked need | CANCELLED, slot free, need pending; exactly one C4 markSchedulingNeedPending(requester, needId), zero pending-list calls during cancellation; APPOINTMENT_CANCELLED on A. |
| TC13S-111 | refusesCancellationWithoutOwnership | Other/unlinked P cancels future BOOKED | Denial on A, no C4 lookup or release. |
| TC13S-112 | executedAppointmentCannotBeMovedOrCancelled | M reschedules to valid free slot or cancels; own P cancels; starting EXECUTED | ValidationException with executed message, no C4 release. |
| TC13S-113 | portalListsLinkedPatientOnly | Own P lists P-0001 with own booked and cancelled records plus another patient's record | Exactly own two IDs, APPOINTMENT_ACCESSED on PATIENT:P-0001. |
| TC13S-114 | permittedStaffReadOneAppointment | M/R gets valid ID | Full stored appointment, APPOINTMENT_ACCESSED on A. |
| TC13S-115 | refusesAppointmentReadWithoutGrant | P/N gets valid ID | Denial on appointments. |
| TC13S-116 | validatesAppointmentReadId | M gets blank/unknown ID | ValidationException. |
| TC13S-117 | executionPreservesConfirmation | M/R execute BOOKED/RESCHEDULED with flag false/true | Only status becomes EXECUTED, APPOINTMENT_EXECUTED on A. |
| TC13S-118 | refusesExecutionWithoutGrant | P/N executes valid BOOKED | Denial on appointments. |
| TC13S-119 | refusesTerminalExecution | R executes CANCELLED/EXECUTED | ValidationException with cancelled/executed message. |
| TC13S-120 | validatesExecutionId | R executes blank/unknown ID | ValidationException. |
| TC13S-121 | executedAppointmentRetainsSlot | Execute booked appointment, query free slots as M, then book original slot for another valid pending need | Occupied interval absent, adjacent valid free interval present; competing booking throws ValidationException, creates no appointment, leaves second need pending, adds no booking event. |
| TC13S-122 | refusesPatientListWithoutOwnership | Other/unlinked P lists P-0001 | Denial on PATIENT:P-0001. |
| TC14S-17 | physicianWorklistAllowsManagerOrOwnRecorder | M targets mgarcia from another username, or mgarcia with R targets self on DAY | APT-0002 then APT-0001, WORKLIST_ACCESSED on physician:mgarcia@2026-11-24. |
| TC14S-18 | physicianWorklistDeniesOtherOrUngranted | R targets other, or N targets self/other | Schedule denial, no rows disclosed. |
| TC14S-19 | executionGrantCannotReadGeneralOrRoomSchedule | R requests DAY schedule or Room 1 worklist | Schedule denial for each. |

The executed message is “The appointment APT-0001 has already been executed”. The cancelled message for confirmation and execution is “The appointment APT-0001 is cancelled”. Snapshot the mutation audit before any follow-up read.

## 5. Not defined and changed expected values

Q3 distinguishes past and future without explicitly defining the exact start instant. Exclude that instant, ordering of simultaneous errors, object identity, cancellation's resulting confirmation flag and internal permission-query order. The three abstract operations require compatible overrides in client FakeAppointmentService (confirmAppointment, getAppointment, markAppointmentExecuted). Compilation verifies their signatures. The patch defines no client behaviour for these stubs.

| Existing method | Previous expectation → approved expectation |
|---|---|
| AppointmentModelTest.appointmentStatus | Three values → four in order BOOKED, RESCHEDULED, CANCELLED, EXECUTED (Q1). Update display name. |
| AppointmentServiceTest.seedIsLoadedInAnEmptySystem | IDs APT-0001..0003 → append APT-0004; needs NEED-0001, 0002, 0003 → append NEED-0005; statuses BOOKED, CANCELLED, RESCHEDULED → append BOOKED. All still CT-HEAD, Room CT-1. Fourth tuple has P-0001, mgarcia, 09:00–09:20 on nextWorkingDay minus seven days (Q8). |
| AppointmentServiceTest.seedIsLoadedOnlyOnceAndNotAudited | Three after two loads → four; audit stays empty (Q8). |
| AppointmentServiceTest.idsContinueAfterTheSeed | Next APT-0004 → APT-0005; update display name (Q8). |
| AppointmentServiceTest.seedOfAMondayIsOnTuesday | All on 2026-11-24 → first three on 2026-11-24 and APT-0004 on 2026-11-17 (Q8). |
| AppointmentServiceTest.seedOfAFridayIsOnMonday | All on 2026-11-30 → first three on 2026-11-30 and APT-0004 on 2026-11-23 (Q8). |
| IU_ManageAppointmentsTest.tc13c32IsCancelled (TC13C-32) | [false, false, true] → [false, false, true, false]. EXECUTED is the fourth status and only CANCELLED returns true (Q1). |

TC13C-32 was absent from State for Adam in the plan because it is a client test.
