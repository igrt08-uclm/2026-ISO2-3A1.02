# Test design · UC01 – Client (C6 v1.0.0) · #188 – Manage diagnostic appointments

T.04 design for `IU_PatientAppointments`. The headless Swing JUnit class `IU_PatientAppointmentsTest` lives in
`client/c6-portal/src/test/java/es/uclm/esi/iso2/client/portal/presentation/`. Each TC01C row maps to one method.
[#187](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/187) and
[#188](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/188) are the requirements.

**Source key.** **P** is the [UC01 client plan](../../plans/UC01-client.md). **V227–234** means
[the corresponding C6 design text lines](../../plans/C6-design.md#L227-L234). **C6 rules 2 and 4** are the
[linked-patient and appointment rules](../../plans/C6-design.md#L190-L211).
**U** is the [C6 client UML](../../design/C6-client-design.puml#L29-L40) and
[appointment screen note](../../design/C6-client-design.puml#L73-L79).
**M** is [Marcos's Design confirmation in #189](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/189#issuecomment-7259156428),
including Confirmed values, the empty-list label and the unexpected-error texts as implemented.
**I** is [Javier's screen commit](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/commit/17dad2133d4d3846674aab05a966fd3ba89f284a)
as approved in M for those texts. **R** is the denial/recovery review recorded in P Status and
[Javier's fix](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/commit/bb878671ee6c8b1010878f2ddf8269cf37420013).

**Fixtures.** Construct the panel on the Swing event dispatch thread for `patient`, without showing a window.
The in-memory `IPatientAppointmentService` fake records requester, appointment ID, text inputs and call sequence.
Each test sets the rows or error the service returns. A1 is booked for 30/11/2026 09:00, room R1, Radiograph,
Remove jewellery, unconfirmed and without a pending request. A2 is rescheduled for 30/11/2026 11:00, room R2,
Ultrasound, Drink water, confirmed and pending. The cancellation predicate records the question and returns the
test's answer. The Back callback counts its invocations.

## 1. Parameters and testing values

| Action | Input or state | Equivalence classes | Testing values |
|---|---|---|---|
| Open / load | Read response and previous state | Nonempty, empty, denied, validation error, unexpected error | Two rows in supplied order; zero rows (Limit Val.); one previously selected row; denied then success (Conjeture) |
| Selection | Selected row and confirmation flag | None, unconfirmed, confirmed | No row (Limit Val.), first unconfirmed row, confirmed row, selection cleared (Conjeture) |
| Confirm | Service result and follow-up read | Success, validation, denied, unexpected; successful or failed reload | Confirmed A1, stale cancelled/past, denied, Offline (Conjeture) |
| Reschedule | Preferred dates and reason | Valid, blank, above maximum, duplicate pending | Tuesday morning / Work shift; empty values (Limit Val.), 501 characters (Limit Val.); two errors together (Conjeture) |
| Reschedule | Submit result and follow-up read | Success, validation, denied, unexpected; successful or failed reload | REQ-0001, blank/too long/duplicate, denied, Offline (Conjeture) |
| Cancel | Answer and service result | Decline or accept; success, validation, denied, unexpected; successful or failed reload | False/true; CANCELLED DTO; stale state; denied; Offline (Conjeture) |
| Back / Welcome | Permission, callback and screen state | Available under denial; Welcome permitted or denied, callback present or absent | Back callback once; Welcome manual checks N1–N3 |

## 2. Combination of the values

- Each service action covers success, validation, denial and unexpected failure. Confirm, submit and accepted cancel each cover success with a
  successful refresh and success with a failed refresh. The three refresh cases sample validation failure, denial
  and unexpected failure. A failed mutation checks that there is no refresh.
- Each-use selection cases isolate no row, an unconfirmed row, a confirmed row and clearing a selection. Denial
  cases exercise disabling with Back available, and reload recovery covers a new list and an empty list.
- Reschedule combines a valid pair, each independently blank or overlong field, both blank, and duplicate pending.
  The fake scripts the server responses. The server cases cover ownership, status filtering and scheduling-need state.
- The finite set here is **34 automated cases**. Text and appointment domains are unbounded. The Welcome
  navigation and native modal paths have manual steps in section 5.

## 3. Coverage (white box)

Decision targets use the last two digits of the TC01C IDs.

| Decision | Outcome / cases |
|---|---|
| Load shows rows or empty state | Rows 01, 06; empty 02, 07 |
| Load accepts or catches a service failure | Success 01–02; denial 03; validation 04; unexpected 05 |
| Displayed row confirmed / pending | Both values for each field in 01 |
| Available selection enables controls | Selected 09–10; none 08, 11; denied 03, 15, 23, 29 |
| Confirm enabled for selected unconfirmed row only | Enabled 09; disabled 10 and 11 |
| Cancellation accepted | Yes 27–31; no 26 |
| Successful action reloads or reports refresh failure | Reload succeeds 12, 18, 27; fails 16, 24, 30 |
| Action handles validation, denial and unexpected failure | Confirm 13–15, 17; reschedule 19–23, 25, 33, 34; cancel 28–29, 31 |
| Error list single or multiple | One 19; multiple 21 |

**Condition/decision and MC/DC.** Holding selection present, compare 09 and 10 to isolate the confirmation flag.
With denial false and an unconfirmed fixture, compare 09 and 11 to isolate selection. Denial clears the table
(R), so denied with an existing selection after that action is infeasible through the public flow. Cases 03 and
06 check the denied transition and recovery. For the display guard, null list and out-of-range selection have
no specified screen behaviour (section 5). The native modal dialog and listener branches unreachable in normal
headless use are outside the automated branch target.

## 4. Test cases

Status checks assert the source wording. They ignore decoration such as the warning symbol and check the
red/green/normal colour specified in P Q4/Q8. Failed actions record the attempted service call, with no successful
write scripted. All input data and responses in the tests are synthetic fixtures.

| ID | Action | Input and precondition | Expected result | Source | JUnit method |
|---|---|---|---|---|---|
| TC01C-01 | Load | Open with A2 then A1, one confirmed and pending | One load for the requester. Title, all seven columns and both rows in service order, with date format, Yes/No and Pending/—. Single selection and read-only cells. | P Q4/Q9, V227–229, M, #188 | `loadsRowsInServiceOrder` |
| TC01C-02 | Load | Open with an empty list | Empty table, empty-list message in the status label in normal colour and actions disabled. | P Q5/Q8, V227, M, #188 | `showsEmptyList` |
| TC01C-03 | Load | Reload selected rows after a direct denial | Clears stale rows and selection. Denial message in red, all three actions disabled, Back enabled. | P Q5 and Status, V234, R | `clearsStaleRowsOnDeniedLoad` |
| TC01C-04 | Load | Service rejects with the no-linked-patient validation message | Shows the server message in red with no appointment rows. | P Design summary, C6 rule 2, #188 | `showsMissingLinkedPatient` |
| TC01C-05 | Load | Service throws an unexpected error with message Offline | Shows The appointments could not be read: Offline in red. | P Q8, M, I | `showsUnexpectedLoadError` |
| TC01C-06 | Load | Rows → denied → successful nonempty load. Explicitly select the new unconfirmed row | Stale row is gone. Selecting the new row enables its three actions. | P Q5 and Status, R | `reenablesActionsAfterSuccessfulLoad` |
| TC01C-07 | Load | Rows → denied → successful empty load | Empty-list status in normal colour, no rows and no enabled actions. Back remains enabled. | P Q5/Q8 and Status, V227/V234, R, M | `showsEmptyStateAfterDeniedLoad` |
| TC01C-08 | Selection | Open nonempty table with no row selected | All three actions disabled. Four button labels/mnemonics follow P Q4 and Back is enabled. Clicking disabled actions sends no mutation or question. | P Q4–Q5, V229, U | `disablesActionsWithoutSelection` |
| TC01C-09 | Selection | Select an unconfirmed row | All three actions enabled. | P Q5, V229, U | `enablesActionsForUnconfirmedSelection` |
| TC01C-10 | Selection | Switch from unconfirmed to confirmed row | Confirm disabled; Reschedule and Cancel enabled. Disabled Confirm sends no mutation. | P Q5, V229, U | `disablesConfirmForConfirmedSelection` |
| TC01C-11 | Selection | Clear an unconfirmed selection | Selected row becomes absent and all three actions are disabled again. | P Q5, V229, U | `disablesActionsWhenSelectionIsCleared` |
| TC01C-12 | Confirm | Select unconfirmed A1 and press Confirm; reload returns confirmed A1 | Delegates A1 for the requester, reloads once, displays new confirmed flag and green Appointment A1 confirmed. | P Design summary, V232, #188 | `confirmsSelectedAppointmentAndReloads` |
| TC01C-13 | Confirm | C6 rejects a stale cancelled appointment | Shows Cancelled appointments cannot be modified in red; no reload. | P Cases to cover, C6 rule 4, #188 | `showsCancelledConfirmationError` |
| TC01C-14 | Confirm | C6 rejects an appointment that is now past | Shows Past appointments cannot be modified in red; no reload. | P Cases to cover, C6 rule 4, #188 | `showsPastConfirmationError` |
| TC01C-15 | Confirm | C6 denies the confirmation | Shows portal denial in red, clears rows, disables actions, keeps Back enabled. No reload. | P Q5 and Status, V234, R | `showsConfirmationDenial` |
| TC01C-16 | Confirm | Mutation succeeds and the reload fails with ValidationException | Calls confirm once, attempts one reload and shows the refresh failure in red. | P Q7 and Design summary, V233 | `showsConfirmationRefreshFailure` |
| TC01C-17 | Confirm | Mutation throws an unexpected error with message Offline | Shows The appointment could not be confirmed: Offline in red; no reload. | P Q8, M, I | `showsUnexpectedConfirmationError` |
| TC01C-18 | Reschedule | Submit A1, Tuesday morning and Work shift through the handler. Reload returns pending A1 at its original slot | Passes requester, ID and both fields unchanged, reloads once, retains A1's visible date and time, shows Pending and green Reschedule request REQ-0001 submitted to admissions staff. | P Q6 and Design summary, V230/V232, #187/#188 | `submitsRescheduleAndDisplaysPending` |
| TC01C-19 | Reschedule | Submit blank preferred dates and a valid reason; fake rejects the dates | Forwards the blank to C6, shows Preferred dates are required in red and performs no reload. | P Q6 and Cases to cover, C6 rule 4, #188 | `showsMissingPreferredDates` |
| TC01C-20 | Reschedule | Submit 501-character reason and valid preferred dates; fake rejects the reason | Forwards the text to C6, shows The reason must be at most 500 characters in red and performs no reload. | P Q6 and Cases to cover, C6 rule 4 | `showsOverlongReason` |
| TC01C-21 | Reschedule | Submit both fields blank; fake rejects both | Displays Preferred dates are required and The reason is required together in red. No reload or successful mutation. | P Q6 and Cases to cover, C6 rule 4, #188 | `showsBothRequiredFieldErrors` |
| TC01C-22 | Reschedule | Submit A1 with an existing pending request; fake rejects duplicate | Shows There is already a pending reschedule request for this appointment in red. No reload. | P Cases to cover, C6 rule 4 | `showsDuplicatePendingRequest` |
| TC01C-23 | Reschedule | C6 denies the submit | Shows portal denial in red, clears rows, disables actions and keeps Back enabled. No reload. | P Q5/Q6 and Status, V234, R | `showsRescheduleDenial` |
| TC01C-24 | Reschedule | Submit succeeds and reload is denied | Calls submit once, attempts one reload and shows the refresh failure in red. | P Q7 and Design summary, V233 | `showsRescheduleRefreshFailure` |
| TC01C-25 | Reschedule | Submit throws unexpected error Offline | Shows The reschedule request could not be sent: Offline in red; no reload. | P Q8, M, I | `showsUnexpectedRescheduleError` |
| TC01C-26 | Cancel | Select A1 and decline the confirmation | Exact question displayed via the callback. No cancel call, reload, change to rows, selection or status. | P Design summary, V231, #188, D-022 | `leavesAppointmentUnchangedWhenCancelDeclined` |
| TC01C-27 | Cancel | Select A1 and accept; C6 returns CANCELLED and reload returns empty list | Exact question, cancel delegated once with the requester and A1, then one reload. Empty upcoming table and green Appointment A1 cancelled. | P Design summary, V231–232, #188, D-022 | `cancelsSelectedAppointmentAndReloads` |
| TC01C-28 | Cancel | Accept; C6 rejects a stale cancelled appointment | Shows Cancelled appointments cannot be modified in red; no reload. | P Cases to cover, C6 rule 4, #188 | `showsCancellationValidationError` |
| TC01C-29 | Cancel | Accept; C6 denies cancel | Shows portal denial in red, clears rows, disables actions, keeps Back enabled. No reload. | P Q5 and Status, V234, R | `showsCancellationDenial` |
| TC01C-30 | Cancel | Accept; cancel succeeds and the reload throws an unexpected exception | Calls cancel once, attempts one reload and shows the refresh failure in red. | P Q7 and Design summary, V233 | `showsCancellationRefreshFailure` |
| TC01C-31 | Cancel | Accept; cancel throws unexpected error Offline | Shows The appointment could not be cancelled: Offline in red; no reload. | P Q8, M, I | `showsUnexpectedCancellationError` |
| TC01C-32 | Back | Portal access denied; press Back | Back runs its callback once. No extra service call or question. | P Q4–Q5 and State for Adam, V229/V234 | `runsBackCallbackWhenAccessIsDenied` |
| TC01C-33 | Reschedule | Submit valid preferred dates with blank reason; fake rejects the reason | Forwards both texts, shows The reason is required in red and performs no reload. | P Q6 and Cases to cover, C6 rule 4, #188 | `showsMissingReason` |
| TC01C-34 | Reschedule | Submit 501-character preferred dates and a valid reason; fake rejects the dates | Forwards both texts, shows Preferred dates must be at most 500 characters in red and performs no reload. | P Q6 and Cases to cover, C6 rule 4 | `showsOverlongPreferredDates` |

## 5. Not covered / Not defined

- **Q1 (Javier/Design).** If access is denied during the refresh after a successful mutation, should the stale rows
  be cleared and actions disabled as well as showing the generic refresh error? TC01C-24 checks the generic
  error specified by V233. Direct load and action denials follow V234 and R.
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: "The list could not be refreshed" is shown and the rows are kept.
- **Q2 (Javier/Design).** Should C6 treat a null list returned by the service as empty or as a contract failure?
  The contract declares a list. The automated empty cases supply an empty list.
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: treated as an empty list.
- **Q3 (Javier/Design).** After an unsuccessful read other than denial, should a previous table and its selection
  be preserved or cleared? The plan specifies the visible error and spells out clearing only for denial.
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: rows and selection are kept.
- **Q4 (Javier/Design).** Should the screen restore selection after successful refresh? The plan specifies the
  restored data and message and leaves selection unspecified. The tests use explicit selection.
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: the selection is NOT restored.
- **Q5 (Coordinator via Javier).** Confirm the `client-c1-access` version from P Q2.
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: 1.2.10-SNAPSHOT (a build fact, not a test case).

**Manual cases.** Run these on a graphical session. The headless suite covers the submit handler. The native
`JOptionPane` path and the Welcome navigation in `client-c1-access` require their own fixture.

| ID | Action and inputs | Expected result | Source |
|---|---|---|---|
| M1 | Select an appointment and open Request reschedule | Dialog Request Reschedule shows Preferred dates and Reason, Submit request and Cancel | P Q6, V230 |
| M2 | Enter both texts and choose Cancel | Dialog closes and no request is sent | P Q6 |
| M3 | Enter both texts and submit with a selected appointment | The submitted ID and texts belong to that appointment and the screen follows TC01C-18 | P Q6, V230–232, #188 |
| M4 | Submit with a selected appointment, preferred dates present and reason blank | The server error The reason is required is visible and no pending request is saved | P Q6, C6 rule 4, #188 |
| M5 | From the real Welcome navigation, select A1, press Cancel appointment and decline the confirmation | Actual confirmation dialog asks Cancel appointment A1? This action cannot be undone. A1 and the selection remain unchanged | V231, P Design summary, #188 |
| N1 | Open Welcome with USE_PATIENT_PORTAL and a callback. Press My appointments or Alt+Y, then Back | The button opens the panel with header My Appointments and window title suffix ` - My appointments`. Back returns to Welcome | P Q2/Q3 and State for Adam, navigation commit `db8413d` |
| N2 | Open Welcome without USE_PATIENT_PORTAL and with a callback | My appointments absent | P Q2 and State for Adam |
| N3 | Open Welcome with USE_PATIENT_PORTAL and without a callback using the old constructor | My appointments absent and old constructor still works | P State for Adam |
