# Test design · UC10 – Client (C7 v1.0.0) · #195 – Record procedure execution details and document incidents

The client IDs start at **TC10C-04**. [TC10C-01 through TC10C-03](UC10-server-test-design.md#common-classes-of-uc10)
belong to the common classes. The T.04 suite covers `IU_RecordExecution` in `client/c7-reports` and the
`Record execution` button in `IU_Welcome` in `client/c1-access`, as requested in the plan. The test classes are
`IU_RecordExecutionTest` and `IU_WelcomeRecordExecutionTest` in their production packages.
[UC10 #194](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/194) and
[client #195](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/195) define the requirements.

**Source key.** **P** is the [UC10 client plan](../../plans/UC10-client.md), including David's Q4–Q9 pending Design
confirmation. **V188–193** means the corresponding [C7 UI design lines](../../plans/C7-design.md#L188-L193).
**C7 rules U2/U3/U5** are the [worklist, appointment and record rules](../../plans/C7-design.md#L153-L172).
**C7 domain** is [the execution DTO contract](../../plans/C7-design.md#L107-L108).
**U** is the [client UML](../../design/C7-client-design.puml#L34-L44) and
[its note N1](../../design/C7-client-design.puml#L93-L99).
**R** is [David's Date-field fix](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/commit/633f577c00e4d60acfeac478bb27988f7c25ad36)
also recorded in P. **W** is [David's Welcome change](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/commit/557a052).
**D57, D61** refer to [AN-C7](../../analysis/AN-C7-DECISIONS.md).

**Fixtures.** Create and operate the panel on the Swing event dispatch thread without displaying a window.
A hand-written fake of `IProcedureExecutionService` scripts returns and exceptions and records arguments and calls.
The requester is `p1`. On 30/11/2026, A1 (09:00, R1) is booked and A2 (11:00, R2) is rescheduled, both for
Test Patient. The test type displays Radiograph and Check the safety checklist. Consent and contrast default to
required in the fixture. A3 is a fixture on 01/12/2026. The predicate answers the configured confirmation and
records prompts. An empty response means an empty list. All test data are synthetic.

## 1. Parameters and testing values

| Action | Input/state | Equivalence classes | Testing values |
|---|---|---|---|
| Opening / Load | Date and previous data | Today, valid date, invalid format/calendar, change day | Today, 30/11/2026, 01/12/2026, 2026-11-30 (Conjeture), 31/11/2026 (Limit Val.) |
| Load | Worklist reply | Nonempty, empty, validation, denied, unexpected | Two rows in supplied order; zero rows (Limit Val.); previous rows and draft; Offline (Conjeture) |
| Select | Row, test type and result | Selected; consent and contrast independently on/off; validation, denied, unexpected | A1 or A2, four requirement combinations, cancelled appointment (Conjeture) |
| Edit | Performed and Incident | Checked and unchecked | Off/on for Incident; turn Performed off with required fields (Conjeture) |
| Save | Form and answer | Absent/open; accept/decline | Empty form (Limit Val.), valid draft, decline |
| Save | Clinical input and service reply | Performed, unperformed with reason, incident/no incident, validation, denied, unexpected | Contrast A / 10 mL, incident text, one or two errors, disabled controls with values (Conjeture) |
| Refresh | Read after recorded execution | Rows, zero rows, validation, denied, unexpected | Same date with A2 or none; failures after a successful write (Conjeture) |
| Back / Welcome | Access and navigation callback | Denial with Back available; allowed/denied with callback or missing callback | Back once; permission/callback combinations; previous constructor |

## 2. Combination of the values

- Each service action covers success, validation, denial and an unexpected exception. Confirmed saves exercise
  both success variants and all three exceptional refresh responses. A rejected save checks that there is no refresh.
- Select uses the four consent × contrast combinations. Each checkbox is exercised independently, with Performed
  turned off while both requirements apply and Incident toggled in both directions.
- Each-use save cases isolate no form, declined confirmation, performed with/without incident, unperformed with a
  reason, and disabled fields with values. A single and multiple server validation errors exercise draft preservation.
- Welcome holds the callback or permission fixed while varying the other, and checks the pre-existing overload.
- The finite set here is **37 automated cases** (33 C7 screen cases and 4 C1 Welcome cases). The date and
  clinical text domains remain unbounded.

## 3. Coverage (white box)

The numbers refer to the last two digits of TC10C IDs.

| Decision | Outcomes / cases |
|---|---|
| Date parses / fails | 05 / 08–09 |
| Initial load returns populated / empty worklist | 05, 06 / 07 |
| Worklist read or form open throws validation, denial or unexpected exception | Read 10–12; open 17–19 |
| Selection results in a form read / clearing the list does not open a form | 13 / 06. Listener coverage is partial. |
| Consent needed and contrast needed | On/on 13, off/off 14, on/off 15, off/on 16 |
| Incident description enabled / disabled | 20; no incident during save 24, 27 |
| Save available when a form is open | Disabled 22; enabled and actionable 23–31. The direct no-form handler guard is outside the UI contract. |
| Save declined / accepted | 23 / 24–34 |
| Consent, contrast and description payload fields enabled / disabled | 25 / 27; performed false in 26 |
| Save success with / without incident | 25–26 / 24 |
| Save validation, denial or unexpected exception | 28–31, 40 |
| Refresh succeeds / validation, denial or unexpected failure | 24–26 / 32–34 |
| Welcome callback and permission allow button | 36 / 37–39 |

**Condition/decision and MC/DC.** For Welcome, compare 36/37 with the callback fixed to isolate permission,
and 36/38 with permission fixed to isolate the callback. In the consent-payload condition
`enabled && checked`, 24/27 give enabled versus disabled with a checked input, and 24/40 hold enabled while
varying the checked flag. For field enablement independent of performed status, 13/21 hold the test type fixed.
For selection, the tests exercise a settled row and clearing the list. Intermediate drag events have no required
visible result. For Save, separate the no-form guard from the two answers to the confirmation.

## 4. Test cases

A rejected service call is an attempt, without a saved execution. Assertions compare source text and ignore
decoration such as the warning glyph. The fake does not validate clinical fields. The application server's validation
and filtering have their own server tests. Screen assertions check the payload, calls and visible state.

| ID | Action | Input and precondition | Expected result | Source | JUnit method |
|---|---|---|---|---|---|
| TC10C-04 | Opening | Create the panel on the EDT | Title Procedure Execution, Date formatted for today, no service call, empty table and disabled empty form. Date, Load and Back enabled. The labels and mnemonics match the plan. | P Behaviour, V188/V190, U | `opensWithTodayAndDisabledForm` |
| TC10C-05 | Load | Type 30/11/2026 and click Load worklist; fake supplies A1 then A2 by start time | Reads the date for the requester. Shows the five columns in order and both rows with HH:mm times and their service data. | P Q5/Q7 and Behaviour, V188–189, C7 rule U2 | `loadsWorklistFromDateField` |
| TC10C-06 | Load | Start with an open edited form. Call loadWorklist for 01/12/2026; fake returns a different appointment | Date shows 01/12/2026. The new rows replace the old ones and the form is empty and disabled. | P Behaviour, R, V188–190 | `loadingAnotherDayReplacesRowsAndClearsForm` |
| TC10C-07 | Load | Service returns zero entries | Empty table and form. You have no pending procedures for this day. | P Behaviour, V188 | `showsEmptyWorklist` |
| TC10C-08 | Load | Date is written 2026-11-30 | No service call. The date must be written as dd/MM/yyyy. | P Q5 | `rejectsDateInWrongFormat` |
| TC10C-09 | Load | Date reads 31/11/2026, one day beyond November's last valid day | No service call. The date must be written as dd/MM/yyyy. | P Q5 | `rejectsImpossibleCalendarDate` |
| TC10C-10 | Load | Reload an existing list and edited form; service rejects the read with validation | Shows the server error, with previous list and form cleared. | P Behaviour, U | `showsWorklistValidationAndClearsOldData` |
| TC10C-11 | Load | Reload an existing list and form; service denies access | Clears both and disables Date, Load, table and form inputs. Shows the permission message. Back stays enabled. | P Behaviour, V193, U | `showsWorklistDenial` |
| TC10C-12 | Load | Service throws unexpected error Offline | Empty list and form. The worklist could not be read: Offline. | P Q6 and Behaviour | `showsUnexpectedWorklistError` |
| TC10C-13 | Select | Select A2 in the loaded table. Test type needs consent and contrast | Opens A2 for the requester. Shows full patient name, test type and safety data as read-only. Performed selected, other checkboxes and text blank. Safety, consent, contrast and Save enabled; description disabled. | P Q7/Q8 and Behaviour, V190, U, #195 | `opensSelectedProcedureAndShowsRequirements` |
| TC10C-14 | Select | Select A1 whose type needs neither consent nor contrast | Safety and Save enabled; consent and both contrast fields disabled. | P Q8, V190, U | `disablesOptionalFieldsWhenNeitherRequired` |
| TC10C-15 | Select | Select A1 whose type requires only consent | Consent enabled and both contrast fields disabled. | P Q8, V190, U | `enablesConsentIndependentlyOfContrast` |
| TC10C-16 | Select | Select A1 whose type requires only contrast | Consent disabled and both contrast fields enabled. | P Q8, V190, U | `enablesContrastIndependentlyOfConsent` |
| TC10C-17 | Select | Old form with a draft. Select A2; server rejects A2 as cancelled | The appointment A2 is cancelled. Previous form cleared and disabled. | P Behaviour, C7 rule U3, U | `showsFormValidationWithoutStaleDraft` |
| TC10C-18 | Select | Open A2; server denies | Denial message and all inputs disabled except Back. Prior rows and form cleared. | P Behaviour, V193, U | `showsFormAccessDenial` |
| TC10C-19 | Select | Opening A2 throws unexpected error Offline | The form could not be opened: Offline. Form empty and disabled. | P Q6 and Behaviour | `showsUnexpectedFormError` |
| TC10C-20 | Edit | Toggle Incident on and then off | Description enabled only when Incident is checked. | P Behaviour, V190, #195 | `togglesIncidentDescription` |
| TC10C-21 | Edit | Uncheck Performed for an open form requiring consent and contrast | Safety, consent and both contrast fields stay enabled. Performed is unchecked. | P Q8, V190 | `keepsRequirementsEnabledWhenNotPerformed` |
| TC10C-22 | Save | Try clicking Save without an open form | Save disabled and no question or write. | P Opening / Save behaviour, U | `doesNotSaveWithoutAnOpenForm` |
| TC10C-23 | Save | Fill a draft and decline the question for A1 | Exact question. No record or reload call; retains the draft. | P Save behaviour, V191, D61 | `keepsDraftWhenSaveDeclined` |
| TC10C-24 | Save | Performed A1, required checks confirmed and contrast entered. Edit Date without loading. Accept; service returns EXE-0001 with no incident and refresh returns A2 only | Passes requester, ID and all clinical data; the five server fields are empty. Shows the success text, clears the form and fetches A2 for the previously loaded day. | P Q9 and Save behaviour, V191–192, C7 domain, #194/#195 | `savesPerformedExecutionAndReloadsSameDay` |
| TC10C-25 | Save | Performed A1 with both checks, contrast and an incident; completed DTO also has incident; refresh is empty | Sends incident and its description with clinical data. Shows execution confirmation plus incident sentence, form cleared and same day refreshed. | P Save behaviour, V192, #195 | `addsIncidentConfirmation` |
| TC10C-26 | Save | Uncheck Performed, leave safety unchecked, mark Incident and enter Patient did not attend on a type without consent or contrast requirements | Sends performed and safety false, incident true and the reason; unused consent/contrast empty. Service success clears the form and reloads. | P Q8 and Save behaviour, V190–192, C7 design Q4, #195 | `savesUnperformedProcedureWithReason` |
| TC10C-27 | Save | Consent and contrast disabled. Programmatically check disabled consent and enter contrast values; turn Incident off after entering text. Fake accepts the record | One write sends consent false and blank contrast and incident description. Retains performed/safety from the form. | P Save behaviour, V190, C7 rule U5 | `omitsValuesOfDisabledFields` |
| TC10C-28 | Save | Attempt with safety unchecked; service rejects | Shows The safety checks must be confirmed and retains the draft, no reload. | P Q9 and Save behaviour, C7 rule U5, #195 | `keepsDraftOnSafetyValidation` |
| TC10C-29 | Save | Missing substance and incident description; service returns both errors | Shows The contrast substance is required and The incident description is required together. No reload; other draft data unchanged. | P Q9 and Save behaviour, C7 rule U5 and shared validation, #195 | `showsAllValidationErrorsAndPreservesDraft` |
| TC10C-30 | Save | Accept; recording is denied | Shows denial message, clears list and form, disables inputs except Back. No refresh. | P Behaviour, V193, U | `showsSaveAccessDenial` |
| TC10C-31 | Save | Accept; recording throws unexpected error Offline | The execution could not be recorded: Offline and no refresh. | P Q6 and Save behaviour | `showsUnexpectedSaveError` |
| TC10C-32 | Refresh | Record succeeds, then same-day reload throws ValidationException | One write and one follow-up read. Form remains empty; Execution recorded, but the worklist could not be refreshed. | P Q9 and Save behaviour, V193 | `reportsValidationFailureRefreshingAfterSave` |
| TC10C-33 | Refresh | Record succeeds, then same-day reload throws an unexpected exception | One write and one follow-up read. Form remains empty; Execution recorded, but the worklist could not be refreshed. | P Q9 and Save behaviour, V193 | `reportsUnexpectedFailureRefreshingAfterSave` |
| TC10C-34 | Refresh | Record succeeds, then same-day reload is denied | Write and reload each called once. Denial clears data and disables inputs except Back. Combined message left to Q1. | P Behaviour, V193, U | `disablesInputsWhenRefreshIsDenied` |
| TC10C-35 | Back | Deny worklist, then click Back | Calls navigation callback once with no extra service calls or question. | P Q7 and Behaviour, V193, U | `runsBackCallbackAfterDenial` |
| TC10C-36 | Welcome | Callback present and RECORD_EXECUTIONS granted. Also show Daily schedule | Record execution (Alt+R) appears after Daily schedule and before Log out. Clicking calls its callback once. | P Q4, P Welcome and Main, W, D57 | `showsRecordExecutionAndInvokesCallback` |
| TC10C-37 | Welcome | Callback present and RECORD_EXECUTIONS absent | Record execution is absent. | P Q4, W, D57 | `hidesRecordExecutionWithoutPermission` |
| TC10C-38 | Welcome | RECORD_EXECUTIONS granted; callback null | Record execution is absent. | P Welcome and Main, W | `hidesRecordExecutionWithoutCallback` |
| TC10C-39 | Welcome | RECORD_EXECUTIONS granted; use prior constructor | Record execution absent. The existing Log out action remains usable. | P Welcome and Main, W | `keepsPreviousWelcomeConstructorWorking` |
| TC10C-40 | Save | Performed A1 with safety confirmed and valid contrast, consent left unchecked although required | Forwards consent false. Shows The patient's consent must be confirmed and preserves draft without refresh. | P Q9 and Save behaviour, C7 rule U5, #195 | `keepsDraftOnConsentValidation` |

## 5. Not covered / Not defined

- **Q1 (David/Design).** Which message takes precedence when access is denied during the refresh after a successful
  save? P and V193 give a generic refresh message and permission-denial wording. TC10C-34 checks the denied controls
  and the completed write without choosing the combined message.
  Current behaviour (David, 29/11), not asserted until Design confirms it: if the reload is denied, the message "Access denied: you do not have permission to record procedure executions." replaces the success message, the list and the form are emptied and everything is disabled except Back; the execution is already saved.
- **Q2 (David/Design).** If Date is edited after loading and before saving, should successful refresh also restore the
  displayed Date to the loaded day? TC10C-24 verifies the date passed to the service.
  Current behaviour (David, 29/11), not asserted until Design confirms it: the Date field keeps the edited value, although the reloaded list is the one of the loaded day.
- **Q3 (David/Design).** Should the client trim contrast or incident text and date input, or forward/parse it as typed?
  P specifies the form data and date format without defining surrounding whitespace.
  Current behaviour (David, 29/11), not asserted until Design confirms it: surrounding spaces are trimmed in the date, the contrast substance, the dose and the incident description. Note: the server does not trim (answer Q6 of UC10-server-test-design.md); the difference is left to Design.
- **Q4 (David/Design).** If a nonempty worklist refreshes to empty after a save, should a separate empty-worklist
  indicator accompany the success status? The success status in V192 is asserted.
  Current behaviour (David, 29/11), not asserted until Design confirms it: there is no separate indicator; the table stays empty and the success message is kept.
- **Q5 (David/Design).** After an unexpected save failure, should the application preserve the draft as it does after
  validation errors? The current plan only guarantees preservation for validation.
  Current behaviour (David, 29/11), not asserted until Design confirms it: after an unexpected failure when saving, the form keeps what was typed.
- **Q6 (David/Design).** Should invalid date input clear a previously loaded list and draft? P Q5 sets the error text.
  Current behaviour (David, 29/11), not asserted until Design confirms it: a badly written date empties the list and the form.
- **Graphical integration, planned.** Log in as `mgarcia`, open Record execution from Welcome, verify the
  window title, load the first working day of the seeded appointments, save an execution with an incident through
  the real confirmation dialog, and verify same-day refresh and Back returning to Welcome. This is the
  [manual verification in P](../../plans/UC10-client.md#verification) (Q4/Q7, V191–193). The automated tests exercise
  the panel, its confirmation callback and the Welcome action without constructing Main's frame.
