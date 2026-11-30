# Test design · UC04 – Client (C6 v1.1.0) · #191 – Submit incident reports and satisfaction surveys

Designed by Testing (Adam Gouram) following lesson T.04.

T.04 test design for `IU_PatientFeedback` (in `client/c6-portal/src/test/java/es/uclm/esi/iso2/client/portal/presentation/IU_PatientFeedbackTest.java`) and the Welcome screen navigation button for UC04 (in `client/c1-access/src/test/java/es/uclm/esi/iso2/client/access/presentation/IU_WelcomePatientFeedbackTest.java`). Each `TC04C` row maps to one JUnit 6 method. Numbering starts at `TC04C-05` because `TC04C-01`..`TC04C-04` belong to the `common` domain tests of UC04 (`UC04-server-test-design.md`).
[UC04 #190](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/190) and
[client #191](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/191) define the requirements and alternative scenarios.

**Source key.** **Plan Qn** and **State for Adam** refer to [the UC04 client plan](../../plans/UC04-client.md). **D160–169** is the screen contract ([C6-design.md, lines 160–169](../../plans/C6-design.md#L160-L169)), **D212–221** are the server feedback rules ([C6-design.md, lines 212–221](../../plans/C6-design.md#L212-L221)), **D235–239** are the Design-owned user-facing texts ([C6-design.md, lines 235–239](../../plans/C6-design.md#L235-L239)), and **C2** is the linked-patient rule ([C6-design.md, line 192](../../plans/C6-design.md#L192)). **UML** is [C6-client-design.puml, lines 42–52](../../design/C6-client-design.puml#L42-L52).

**Fixtures.** Construct `IU_PatientFeedback` on the Swing EDT in headless mode (`java.awt.headless=true`) for requester `"patient"`, without showing a window. A hand-written in-memory `IPatientFeedbackService` fake records every call (`getMyAppointments`, `submitIncidentReport`, `submitSatisfactionSurvey`) with requester, appointment ID, text inputs and ratings map, and returns scripted responses or exceptions. Four synthetic appointments cover all statuses and times: `A1` past `BOOKED` (`28/11/2026 09:00`, room `R1`, `Radiograph`), `A2` future `RESCHEDULED` (`02/12/2026 11:00`, room `R2`, `Ultrasound`), `A3` future `CANCELLED` (`03/12/2026 12:00`, room `R3`, `MRI`), and `A4` past `EXECUTED` (`27/11/2026 08:30`, room `R1`, `CT Scan`). The `onBack` callback counts its invocations. For `IU_Welcome`, construct the panel on the EDT with a synthetic `UserAccount`, `USE_PATIENT_PORTAL` permission toggled, and a counting `onPatientFeedback` callback.

## 1. Parameters and testing values

| Action | Input or state | Equivalence classes | Testing values |
|---|---|---|---|
| Open / load (`loadData`) | Service response and previous state | Non-empty list, empty list, access denied, validation error, unexpected runtime error | 4 rows covering all statuses in supplied order; 0 rows (Limit Val.); previously selected row then denied load (Conjeture); denied then non-empty or empty recovery (Conjeture); `ValidationException` (no linked patient); `IllegalStateException("Offline")` (Conjeture) |
| Selection | Selected row and appointment status/time | No selection, selected row (past, upcoming, cancelled), selection cleared | No row (Limit Val.); past `BOOKED`, future `RESCHEDULED`, future `CANCELLED` rows; `clearSelection()` (Conjeture) |
| Back | Screen state | Accessible under denial | Click *Back* after `AccessDeniedException` (Conjeture) |
| Incident report | Description text | Valid, blank, over maximum length | `"Long delay at reception"`; `"   "` spaces-only (Limit Val. / Conjeture); 1001 characters (Limit Val.) |
| Incident report | Service outcome and follow-up reload | Success + reload ok, success + reload fails, validation error, access denied, unexpected runtime error | `INC-0001` + reload ok; `INC-0001` + reload throws `ValidationException`; blank description / >1000 chars / unknown appointment; `AccessDeniedException`; `IllegalStateException("Offline")` (Conjeture) |
| Satisfaction survey | Rating combos (4 aspects) | All 4 selected (`1..5`), one or more left empty (`""` -> `null`) | `{5, 4, 3, 2}` and `{1, 5, 4, 3}` (Limit Val. `1` and `5`); `FACILITIES` empty (`null`, Limit Val.); `WAITING_TIME` empty (`null`) |
| Satisfaction survey | Comments text | Non-empty valid, empty, over maximum length | `"Very attentive staff"`; `""` empty (Limit Val.); 1001 characters (Limit Val.) |
| Satisfaction survey | Service outcome and follow-up reload | Success + reload ok, success + reload fails, single or multiple validation errors, access denied, unexpected runtime error | `SRV-0001` / `SRV-0002` + reload ok; `SRV-0001` + reload throws `AccessDeniedException`; missing rating / cancelled / not past / duplicate / combined missing rating + >1000-char comments (Conjeture); `AccessDeniedException`; `IllegalStateException("Offline")` (Conjeture) |
| Welcome navigation (`IU_Welcome`) | `USE_PATIENT_PORTAL` permission, `onPatientFeedback` callback, constructor overload | Permitted + callback, no permission + callback, permitted + null callback, previous 15-arg constructor | `USE_PATIENT_PORTAL` with callback; `MANAGE_APPOINTMENTS` only (Conjeture); `null` callback (Limit Val.); 15-parameter constructor (Conjeture) |

## 2. Combination of the values

- Each of the three service interactions (`loadData`, `submitIncidentReport`, `submitSatisfactionSurvey`) covers success, `ValidationException`, `AccessDeniedException`, and unexpected `RuntimeException`.
- Both submission actions additionally combine success with a successful reload and success with a failed reload (`ValidationException` on incident reload, `AccessDeniedException` on survey reload). Every failed submission verifies that no reload is triggered and that the user's form inputs remain intact (Plan Q8).
- Each-use selection cases isolate no row, selection across past/upcoming/cancelled appointments (verifying buttons stay enabled regardless of status or date, Plan Q5), and clearing selection. Denial recovery covers both a subsequent non-empty load and a subsequent empty load.
- For `IU_Welcome`, pairwise combinations of `(permission present/absent)` × `(callback present/absent)` plus backward compatibility with the 15-parameter constructor yield 4 automated cases.
- The finite set here is **32 automated client cases** (`TC04C-05`..`TC04C-36`: 28 in `IU_PatientFeedbackTest` and 4 in `IU_WelcomePatientFeedbackTest`). Text and appointment domains are unbounded.

## 3. Coverage (white box)

Decision targets use the `TC04C` numeric suffix (`05`..`36`).

| Decision | True / branch 1 | False / branch 2 |
|---|---|---|
| `display`: list is empty vs non-empty | Empty `06`, `11` | Non-empty `05`, `10` |
| `loadData`: success vs `AccessDeniedException` vs `ValidationException` vs `RuntimeException` | Success `05`–`06`; denied `07` | Validation `08`; unexpected `09` |
| `updateButtons`: `selectedView() != null && !denied` | Enabled `10`, `13` | No selection `12`, `14`; denied `07`, `20`, `30` |
| `btnIncident` click when row selected vs disabled | Selected `16`–`22` | No selection `12` |
| `btnSurvey` click when row selected vs disabled | Selected `23`–`32` | No selection `12` |
| `selectedRatings`: combo empty (`""`) vs numeric (`"1"`..`"5"`) | Empty (`null`) `25`, `29` | Numeric `23`, `24`, `25` |
| `onSubmitIncidentReport`: success vs denied vs validation vs runtime | Success `16`, `21` | Denied `20`; validation `17`–`19`; runtime `22` |
| `onSubmitSatisfactionSurvey`: success vs denied vs validation vs runtime | Success `23`, `24`, `31` | Denied `30`; validation `25`–`29`; runtime `32` |
| `afterSubmission`: `reload()` succeeds vs fails | Succeeds `16`, `23`, `24` | Fails `21`, `31` |
| `showErrors`: single error vs multiple errors joined | Single `08`, `17`–`19`, `25`–`28` | Multiple `29` |
| `IU_Welcome`: `onPatientFeedback != null && hasPermission(permissions, USE_PATIENT_PORTAL)` | Shown `33` | No permission `34`; `null` callback `35`; 15-arg ctor `36` |

**Condition/decision and MC/DC.**
- `selectedView() != null && !denied`: holding `denied == false`, compare `13` (row selected -> true) and `12`/`14` (no row -> false) to isolate `selectedView() != null`. Denial clears the table (`showAccessDenied()`), so `selectedView() != null && denied == true` is infeasible through the public UI flow; `07`, `20`, `30` verify the denied transition and `10`, `11` verify recovery (`denied` reset to `false`).
- `choice == null || choice.isEmpty()` in `selectedRatings()`: empty choice `""` makes `isEmpty()` true (`25`, `29`); numeric choices `"1"`..`"5"` make both false (`23`, `24`). A `null` selected item is unreachable from the fixed `RATINGS` combo model.
- `onPatientFeedback != null && hasPermission(permissions, USE_PATIENT_PORTAL)` in `IU_Welcome`: `33` (T && T -> T), `34` (T && F -> F, isolates permission), `35` (F && T -> F, isolates callback).

## 4. Test cases

Status checks assert the Design-owned wording (ignoring leading decoration such as `⚠`) and check the colour from Plan Q2/Q8 (green for success, red for errors, normal foreground for informational/empty text). Where a text is open in §5 (the *Status* column representation and unexpected `RuntimeException` prefix), tests check the state/keyword rather than the unconfirmed wording.

### Screen cases (`IU_PatientFeedbackTest`)

| ID | Action | Input and precondition | Expected result | Source | JUnit method |
|---|---|---|---|---|---|
| TC04C-05 | Load | Open with `A3`, `A2`, `A1`, `A4` (all 4 statuses, past & upcoming) | One `getMyAppointments(patient)` call. Header `"Incident Reports & Satisfaction Surveys"`; 5 columns (`ID`, `Date & Time`, `Test Type`, `Room`, `Status`), read-only, single selection; 4 rows in service order with `dd/MM/yyyy HH:mm` dates and non-null status; tabs `"Incident report"` and `"Satisfaction survey"`; Design form labels; 4 combos starting empty with options `""`, `"1"`..`"5"`. | Plan Q2–Q4, Q7, Q9; D160–169, D235–237; UML; #191 | `loadsAppointmentsInServiceOrder` |
| TC04C-06 | Load | Open with empty list | 0 rows; status `"You have no appointments available for feedback."` in normal colour; both submit buttons disabled. | Plan Q2, Q5; D166, D235; #191 | `showsEmptyListMessage` |
| TC04C-07 | Load | Open with rows, select row 0; next `loadData()` throws `AccessDeniedException` | Clears stale rows and selection; red error `"Access denied: you do not have permission to use the patient portal."`; both submit buttons disabled; *Back* enabled. | Plan Q5; D168, D239 | `clearsStaleRowsOnDeniedLoad` |
| TC04C-08 | Load | Open when `getMyAppointments` throws `ValidationException("No patient record is linked to this user account")` | 0 rows; red error `"No patient record is linked to this user account"`. | Plan Design summary; C2 (`C6-design.md:192`); D167 | `showsValidationErrorOnLoad` |
| TC04C-09 | Load | Open when `getMyAppointments` throws `IllegalStateException("Offline")` | Red error state containing `"Offline"` (exact prefix not asserted per §5). | Plan State for Adam; D167 | `showsUnexpectedErrorOnLoad` |
| TC04C-10 | Load | Rows → denied load → successful load with `A4` → select row 0 | Stale rows replaced by `A4`; selecting row 0 re-enables both submit buttons. | Plan Q5; D165, D168 | `recoversFromDeniedLoadWithAppointments` |
| TC04C-11 | Load | Rows → denied load → successful empty load | 0 rows; empty-list message in normal colour; both submit buttons disabled; *Back* enabled. | Plan Q5; D166, D168, D235 | `recoversFromDeniedLoadWithEmptyList` |
| TC04C-12 | Selection | Open non-empty table with no row selected | Both submit buttons disabled; labels and mnemonics match Plan Q6 (*Submit incident report* Alt+I, *Submit satisfaction survey* Alt+S, *Back* Alt+K); *Back* enabled; clicking disabled submit buttons makes no service call. | Plan Q5–Q6, Q9; D237 | `disablesSubmitButtonsWithoutSelection` |
| TC04C-13 | Selection | Open with `A1` (past `BOOKED`), `A2` (future `RESCHEDULED`), `A3` (future `CANCELLED`); select each row in turn | Both submit buttons enabled for every selected row regardless of status or date. | Plan Q5; #191 | `enablesSubmitButtonsForAnySelectedAppointment` |
| TC04C-14 | Selection | Select row 0, then clear selection | Both submit buttons disabled again; no extra service call. | Plan Q5 | `disablesSubmitButtonsWhenSelectionCleared` |
| TC04C-15 | Back | Open with `AccessDeniedException`, click *Back* | `onBack` callback invoked once; no extra service call. | Plan Q5–Q6; D161, D239 | `runsBackCallbackWhenAccessIsDenied` |
| TC04C-16 | Incident report | Select `A1`, type valid description, click *Submit incident report*; fake returns `INC-0001` and reload succeeds | Calls `submitIncidentReport(patient, "A1", description)`, reloads once, empties description field (`""`), shows green `"Incident report INC-0001 submitted."`. | Plan Q4, Q8; D163, D238; #190, #191 | `submitsIncidentReportClearsFormAndReloads` |
| TC04C-17 | Incident report | Select `A1`, type `"   "`, click *Submit incident report*; fake throws `ValidationException("The incident description is required")` | Forwards `"   "` unchanged (no client-side validation); shows red `"The incident description is required"`; keeps description text; no reload. | Plan Q3–Q4, Q8; D214; #191 | `showsBlankIncidentDescriptionErrorAndKeepsField` |
| TC04C-18 | Incident report | Select `A1`, type 1001 characters, click *Submit incident report*; fake throws `ValidationException("The incident description must be at most 1000 characters")` | Forwards all 1001 characters unchanged (no client length limit); shows red `"The incident description must be at most 1000 characters"`; keeps description; no reload. | Plan Q4, Q8; D214 | `showsOverlongIncidentDescriptionErrorAndKeepsField` |
| TC04C-19 | Incident report | Select `A1`, type description, click *Submit incident report*; fake throws `ValidationException("The appointment A1 was not found for your account")` | Shows red `"The appointment A1 was not found for your account"`; keeps description; no reload. | Plan Q8; `C6-design.md:196` | `showsUnknownAppointmentIncidentErrorAndKeepsField` |
| TC04C-20 | Incident report | Select `A1`, type description, click *Submit incident report*; fake throws `AccessDeniedException` | Red denial message; rows cleared; both submit buttons disabled; *Back* enabled; no reload. | Plan Q5, Q8; D168, D239 | `showsIncidentAccessDenied` |
| TC04C-21 | Incident report | Select `A1`, type description, click *Submit incident report*; submit returns `INC-0001` and reload throws `ValidationException` | Submit called once, reload attempted once, description emptied, red `"Feedback submitted, but the appointment list could not be refreshed."`. | Plan Q8; D239 | `showsIncidentRefreshFailure` |
| TC04C-22 | Incident report | Select `A1`, type description, click *Submit incident report*; fake throws `IllegalStateException("Offline")` | Red error state containing `"Offline"` (exact prefix not asserted per §5); keeps description; no reload. | Plan Q8; Plan State for Adam | `showsUnexpectedIncidentErrorAndKeepsField` |
| TC04C-23 | Satisfaction survey | Select past `A1`, select ratings `5, 4, 3, 2`, type comments, click *Submit satisfaction survey*; fake returns `SRV-0001` and reload succeeds | Calls `submitSatisfactionSurvey(patient, "A1", {CARE_QUALITY=5, WAITING_TIME=4, COMMUNICATION=3, FACILITIES=2}, comments)`, reloads once, empties comments (`""`), resets all 4 combos to `""`, shows green `"Satisfaction survey SRV-0001 submitted. Thank you for your feedback."`. | Plan Q3–Q4, Q8; D164, D238; #190, #191 | `submitsSatisfactionSurveyClearsFormAndReloads` |
| TC04C-24 | Satisfaction survey | Select past `A1`, select ratings `1, 5, 4, 3`, leave comments empty `""`, click *Submit satisfaction survey*; fake returns `SRV-0002` | Forwards empty comments `""`, reloads once, resets combos, shows green `"Satisfaction survey SRV-0002 submitted. Thank you for your feedback."`. | Plan Q3–Q4, Q8; D220, D238; #191 | `submitsSatisfactionSurveyWithEmptyComments` |
| TC04C-25 | Satisfaction survey | Select past `A1`, leave `FACILITIES` empty and select the other 3 ratings, type comments, click *Submit satisfaction survey*; fake throws `ValidationException("A rating for every aspect is required")` | Forwards `FACILITIES -> null` in the ratings map (no client-side validation); shows red `"A rating for every aspect is required"`; keeps combos and comments; no reload. | Plan Q3, Q8; D219; #191 | `sendsNullForUnselectedRatingComboAndKeepsFieldsOnError` |
| TC04C-26 | Satisfaction survey | Select `A3` (`CANCELLED`), select all 4 ratings, click *Submit satisfaction survey*; fake throws `ValidationException("Cancelled appointments cannot receive a satisfaction survey")` | Shows red `"Cancelled appointments cannot receive a satisfaction survey"`; keeps fields; no reload. | Plan Q5, Q8; D216 | `showsCancelledAppointmentSurveyError` |
| TC04C-27 | Satisfaction survey | Select `A2` (upcoming), select all 4 ratings, click *Submit satisfaction survey*; fake throws `ValidationException("Satisfaction surveys can only be submitted for past appointments")` | Shows red `"Satisfaction surveys can only be submitted for past appointments"`; keeps fields; no reload. | Plan Q5, Q8; D217; #191 | `showsNotPastAppointmentSurveyError` |
| TC04C-28 | Satisfaction survey | Select past `A1`, select all 4 ratings, click *Submit satisfaction survey*; fake throws `ValidationException("A satisfaction survey has already been submitted for this appointment")` | Shows red `"A satisfaction survey has already been submitted for this appointment"`; keeps fields; no reload. | Plan Q8; D218; #191 | `showsDuplicateSurveyError` |
| TC04C-29 | Satisfaction survey | Select past `A1`, leave `WAITING_TIME` empty and type 1001-char comments, click *Submit satisfaction survey*; fake throws `ValidationException` with both messages | Forwards `WAITING_TIME -> null` and 1001-char comments; shows both `"A rating for every aspect is required"` and `"Comments must be at most 1000 characters"` together in red; keeps fields; no reload. | Plan Q3–Q4, Q8; D167, D219–220 | `showsMultipleSurveyErrorsTogetherAndKeepsFields` |
| TC04C-30 | Satisfaction survey | Select past `A1`, select all 4 ratings, click *Submit satisfaction survey*; fake throws `AccessDeniedException` | Red denial message; rows cleared; both submit buttons disabled; *Back* enabled; no reload. | Plan Q5, Q8; D168, D239 | `showsSurveyAccessDenied` |
| TC04C-31 | Satisfaction survey | Select past `A1`, select all 4 ratings and comments, click *Submit satisfaction survey*; submit returns `SRV-0001` and reload throws `AccessDeniedException` | Submit called once, reload attempted once, combos reset and comments cleared, red `"Feedback submitted, but the appointment list could not be refreshed."`. | Plan Q8; D239 | `showsSurveyRefreshFailure` |
| TC04C-32 | Satisfaction survey | Select past `A1`, select all 4 ratings and comments, click *Submit satisfaction survey*; fake throws `IllegalStateException("Offline")` | Red error state containing `"Offline"` (exact prefix not asserted per §5); keeps combos and comments; no reload. | Plan Q8; Plan State for Adam | `showsUnexpectedSurveyErrorAndKeepsFields` |

### Welcome navigation cases (`IU_WelcomePatientFeedbackTest`)

| ID | Action | Input and precondition | Expected result | Source | JUnit method |
|---|---|---|---|---|---|
| TC04C-33 | Welcome | Open `IU_Welcome` with `USE_PATIENT_PORTAL`, `onPatientAppointments`, and `onPatientFeedback` | Button `"Incidents & surveys"` is present with mnemonic `Alt+S` (`VK_S`), positioned after `"My appointments"` and before `"Log out"`; clicking invokes `onPatientFeedback` once. | Plan Q1, State for Adam; #191 | `showsPatientFeedbackAndInvokesCallback` |
| TC04C-34 | Welcome | Open `IU_Welcome` without `USE_PATIENT_PORTAL` and with non-null `onPatientFeedback` | Button `"Incidents & surveys"` is absent; callback is not invoked. | Plan Q1, State for Adam | `hidesPatientFeedbackWithoutPermission` |
| TC04C-35 | Welcome | Open `IU_Welcome` with `USE_PATIENT_PORTAL` and `onPatientFeedback == null` | Button `"Incidents & surveys"` is absent. | Plan Q1, State for Adam | `hidesPatientFeedbackWithoutCallback` |
| TC04C-36 | Welcome | Open `IU_Welcome` with the previous 15-parameter constructor and `USE_PATIENT_PORTAL` | Previous constructor still compiles and works; `"Incidents & surveys"` is absent; `"Log out"` invokes its callback. | Plan Risks, State for Adam | `keepsPreviousWelcomeConstructorWorking` |

## 5. Not covered / Not defined

The following open questions from [the UC04 client plan](../../plans/UC04-client.md) and [PR #270](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/270) are not asserted by any test until confirmed by the owning discipline:

- **Q1 (Design – Marcos, Denis · Plan Q7).** What text should the *Status* column display in `IU_PatientFeedback` (enum names or human-readable labels)?
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: the `AppointmentStatus` enum name as it is (`BOOKED`, `RESCHEDULED`, `CANCELLED`, `EXECUTED`).
- **Q2 (Design – Marcos, Denis · Plan Q1).** Confirm that UC04 is opened from a dedicated *Incidents & surveys* (`Alt+S`) button on `IU_Welcome` (and not from `IU_PatientAppointments`).
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: dedicated *Incidents & surveys* (`Alt+S`) button on `IU_Welcome` gated by `USE_PATIENT_PORTAL`, window title `APPLICATION_TITLE + " - Incident Reports & Satisfaction Surveys"`.
- **Q3 (Design – Marcos, Denis · Plan State for Adam).** Confirm the wording shown when an unexpected `RuntimeException` occurs during load or submission (`TC04C-09`, `TC04C-22`, `TC04C-32` assert only the red error state and `"Offline"`).
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: `"The appointments could not be read: " + message`, `"The incident report could not be sent: " + message`, `"The satisfaction survey could not be sent: " + message`.
- **Q4 (Design – Marcos, Denis · PR #270 #1).** Can a satisfaction survey be sent for an `EXECUTED` appointment, or for a past appointment that was never executed?
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: accepted (`status != CANCELLED`).
- **Q5 (Design – Marcos, Denis · PR #270 #2).** Should rejected submissions (validation errors, appointment not found, already surveyed) be registered in the audit log?
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: only successes and `ACCESS_DENIED` attempts are audited.
- **Q6 (Design – Marcos, Denis · PR #270 #3).** Can an incident report be sent about a `CANCELLED` appointment?
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: accepted (any own appointment, regardless of status).
- **Q7 (Design / Implementation – Javier · Plan Status (c)).** Mnemonics `Alt+I` and `Alt+S` only work while their respective tab is visible; proposal to move both submit buttons to the common footer bar under the tabs.
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: each submit button lives inside its own tab.
- **Q8 (Design / Implementation).** Edge cases not specified in the contract: (a) whether a `null` list returned by `getMyAppointments` is treated as empty or a contract error; (b) whether an `AccessDeniedException` during the post-submission reload should also clear the table and disable buttons in addition to showing `REFRESH_FAILED` (`TC04C-31` checks only `REFRESH_FAILED`).
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: (a) treated as an empty list; (b) shows `REFRESH_FAILED` and keeps the existing rows.
- **Q9 (Coordinator – Ignacio · Plan Q10).** Confirm the versions `client-c6-portal` `1.1.0-SNAPSHOT` and `client-c1-access` `1.2.13-SNAPSHOT` (depending on merge order with UC09).
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: `client-c6-portal` `1.1.0-SNAPSHOT` and `client-c1-access` `1.2.13-SNAPSHOT` (a build fact, not a test case).
- **Integration (`Main.showPatientFeedback`).** The headless unit tests fake `IPatientFeedbackService` and test `IU_PatientFeedback` and `IU_Welcome` independently. End-to-end wiring in `Main.java` (opening the window with title `APPLICATION_TITLE + " - Incident Reports & Satisfaction Surveys"` against real `PatientFeedbackService`) belongs to manual/integration testing.
