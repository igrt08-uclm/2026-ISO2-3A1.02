# Test design · UC12 – Client (C3 v1.1.0) · #281 – Discharge a patient

Designed by Testing following lesson T.04 (Testing Management): parameters of each action/method, equivalence classes,
boundary values and error guessing, combination of the values, and white-box coverage. Every expected result and
user-facing text comes strictly from the approved design and issues; anything not yet decided by Design is listed in
section 5 and not asserted (`AGENTS.md`, *Cross-agent handoff* #3).

**Sources:**
- `#280` (*UC12 – Manage patient demographic data (discharge) (C3 v1.1.0)*, agreed requirements 30/11/2026) and `#281` (*UC12 – Client (C3 v1.1.0)*).
- `doc/plans/C3-design.md` (Q1, Q7 lines 22–25, 57–59; contracts line 106; Presentation line 117; server error texts lines 124–132; `IU_ManagePatients` section lines 151–160).
- `doc/design/C3-client-design.puml` (class `IU_ManagePatients` lines 23–32, note `N2` lines 53–58).
- `doc/testing/test-cases/UC12-client-test-design.md` (structure model, existing screen behaviour, existing mnemonics line 204, access-denied text line 260, `✔`/`⚠` icons line 254).
- `doc/testing/test-cases/UC12-discharge-server-test-design.md` (reference only for the exact server error messages the screen displays).

**Code under test (`client-c3-patients` 1.1.0):** `IU_ManagePatients` (the *Discharge* button, its enabling/disabling rules, the new public method `onDischarge(String patientId)`, confirmation dialog via `confirm`, call to `IPatientService.dischargePatient`, success/error display, table refresh with current filters, and `AccessDeniedException` lock).
**JUnit 6 test class:** `IU_ManagePatientsTest` (`@Nested class DischargeTests`).

**Test data (precondition of every case).** Each test builds a fresh `IU_ManagePatients(service, "lmartin", confirm, onBack)` in memory (no window) with a fake `IPatientService` containing the three invented seed patients in server order:
- `P-0001` `HC-0000001` Lucía Ejemplo Prueba (`14/03/1980`, female, `active = true`)
- `P-0002` `HC-0000002` Mario Demo Simulado (`02/11/1975`, male, national ID `12345678Z`, `active = true`)
- `P-0003` `HC-0000003` Elena Muestra Ficticia (`25/07/2001`, unspecified, `active = true` by default; `active = false` in inactive-patient cases)

The fake `IPatientService` records every `searchPatients(requester, filters)` and `dischargePatient(requester, patientId)` call in order, can be configured to:
- return a `DischargeResult` with configured lists of cancelled appointment ids, removed waitlist entry ids and cancelled scheduling need ids (and mark the patient `active = false` in its in-memory list so subsequent `searchPatients` reflects the updated state),
- throw `AccessDeniedException` on `searchPatients` (`denyAll()`) or on `dischargePatient`, or
- throw `ValidationException` with one or more configured error messages on `dischargePatient`.

The `confirm` predicate records every question asked and returns the test-configured boolean (`true` = accept, `false` = decline). The `onBack` runnable counts invocations.

---

## 1. Parameters and testing values

| Action / Method | Parameter / Input | Equivalence classes | Testing values |
|---|---|---|---|
| *Discharge* button state (`updateControls` / selection) | Table selection & patient state | No row selected | Screen just opened (0 selected); after *New patient*; after *Search* |
| | | One active patient selected | `P-0001` (`active = true`), `P-0002` (`active = true`) |
| | | One inactive patient selected | `P-0003` (`active = false`) |
| | | Transition between active and inactive (EG) | `P-0001` (active) → `P-0003` (inactive); `P-0003` (inactive) → `P-0002` (active) |
| | | Screen locked by `AccessDeniedException` | `denyAll()` on opening; `AccessDeniedException` on discharge |
| *Discharge* button / `onDischarge(patientId)` | Invocation entry point | Button click on selected active patient | Click *Discharge* with `P-0001` or `P-0002` selected |
| | | Direct public method call (`C3-client-design.puml:26`) | `onDischarge("P-0001")` |
| Confirmation (`confirm`) | User answer | Decline (`false`) | `confirm` returns `false` |
| | | Accept (`true`) | `confirm` returns `true` |
| `IPatientService.dischargePatient` | Server outcome | Success with 0 cancelled appointments (Limit Val.) | `DischargeResult(P-0001[inactive], [], [], [])` |
| | | Success with 1 cancelled appointment (Limit Val.) | `DischargeResult(P-0001[inactive], ["APT-0001"], [], [])` |
| | | Success with multiple cancelled appointments | `DischargeResult(P-0001[inactive], ["APT-0001", "APT-0002"], ["WL-0001"], ["NEED-0001"])` |
| | | `AccessDeniedException` | Fake throws `AccessDeniedException("lmartin")` |
| | | `ValidationException` — failed cancellation (msg 25a) | `["The patient P-0001 could not be discharged because their appointments could not be cancelled: C5 failure reason"]` |
| | | `ValidationException` — already discharged (msg 18a) | `["The patient P-0001 is already discharged"]` |
| | | `ValidationException` — not found (msg 18b) | `["There is no patient with the id P-0001"]` |
| | | `ValidationException` — blank id (msg 18) | `["The patient is required"]` |
| | | `ValidationException` — multiple errors (Limit Val.: 2) | `["First server error", "Second server error"]` |
| Post-discharge refresh | Active search filter | Empty filter (Limit Val.) | `""` |
| | | Non-empty filter | `"lucía"` |
| Constructor (keyboard) | Mnemonics on screen | Existing mnemonics preserved, `Discharge` uses `Alt+C`, no collision (EG) | All buttons and labels of `IU_ManagePatients` |

**Outputs and side effects (`C3-design.md:155-159`, `C3-client-design.puml:53-58`):**
- *Discharge* button enabled state (`true` only when one active patient is selected and the screen is not locked).
- Confirmation prompt passed to `confirm`: `"Discharge patient " + fullName + " (" + patientId + ")? Their scheduled appointments, waitlist entries and pending scheduling needs will be cancelled. This cannot be undone."`.
- Service calls recorded by the fake: `dischargePatient("lmartin", patientId)` (0 or 1 call) and `searchPatients("lmartin", currentFilter)` (reloaded on success).
- Message area:
  - Success (green, `✔`): `"Patient " + patientId + " discharged. Cancelled appointments: " + ids + "."` or `"Patient " + patientId + " discharged. They had no scheduled appointments."`.
  - Validation error (red, `⚠`): server error texts joined with `"; "`.
  - Access denied (red, `⚠`): `"You do not have permission to manage patients."`; all inputs and buttons (including *Discharge*) disabled, *Back* enabled.
- No exception escapes the screen.

---

## 2. Combination of the values

- **Strategy:** The discharge flow combines four dimensions: button enabling state (5 selection/lock states), invocation & confirmation (2 entry points × 2 answers), server outcome (9 classes: 3 success cardinalities, 1 `AccessDeniedException`, 5 `ValidationException` variants), and active search filter on reload (2 classes: empty vs non-empty).
- **Each-use & targeted pairwise:**
  - Button enabling/disabling isolates every selection and lock state with **each use** plus two active↔inactive state transitions (`TC12E-01`–`TC12E-08`).
  - Invocation × confirmation covers the full **2 × 2 pairwise** matrix `{button click, onDischarge(patientId)} × {decline, accept}` (`TC12E-09`–`TC12E-12`), using two distinct patients (`P-0001` and `P-0002`) so the confirmation text interpolation of `fullName` and `patientId` is verified on more than one record.
  - Server outcomes use **each use** against an accepted discharge of `P-0001`: 0, 1 and 2 cancelled appointments (`TC12E-13`–`TC12E-15`), reload with non-empty filter (`TC12E-16`), `AccessDeniedException` (`TC12E-17`), and every server `ValidationException` message (`TC12E-18`–`TC12E-22`).
  - Keyboard mnemonics are checked once on the constructed screen (`TC12E-23`).
- **Theoretical maximum number of test cases:**
  - Over the raw input domain (arbitrary patient names, filter strings, error texts and unbounded cancelled-appointment lists), the theoretical maximum is **unbounded (infinite)**.
  - Over the equivalence classes of section 1 for an executable discharge (entry point 2 × confirm answer 2 × server outcome 9 × filter 2 = **72** combinations, plus 5 button-state classes and 1 mnemonic check = **78** combinations; note that when `confirm = false`, server outcome and filter are not reached, reducing reachable combinations to 2 × 1 + 2 × 9 × 2 = **38**).
  - **Each-use minimum:** 9 cases (the largest number of classes in one parameter, server outcome), expanded to **23 cases** (`TC12E-01`–`TC12E-23`, one input per case) to cover all enabling/disabling transitions, the 2 × 2 entry × confirm matrix, all success/filter boundaries, every server error text, and mnemonic non-collision.

---

## 3. Planned coverage (white box, derived from specification)

Derived from the designed behaviour of `IU_ManagePatients` (`C3-design.md:58, 117, 155-159`, `C3-client-design.puml:26, 53-58`). T = true, F = false.

| Decision / branch (planned) | T / F vectors and mapped cases |
|---|---|
| `btnDischarge.setEnabled(enabled && selected != null && selected.isActive())` (3 conditions) | (F, –, –): `TC12E-08`, `TC12E-17`; (T, F, –): `TC12E-01`, `TC12E-06`, `TC12E-07`; (T, T, F): `TC12E-03`, `TC12E-04`; (T, T, T): `TC12E-02`, `TC12E-05`. (**MC/DC: 4 = n + 1 cases.**) |
| `!confirm.test(confirmationMessage)` | T (declined): `TC12E-09`, `TC12E-11`; F (accepted): `TC12E-10`, `TC12E-12`–`TC12E-22`. |
| `service.dischargePatient` outcome: normal return vs `AccessDeniedException` vs `ValidationException` | Normal: `TC12E-10`, `TC12E-12`–`TC12E-16`; `AccessDeniedException`: `TC12E-17`; `ValidationException`: `TC12E-18`–`TC12E-22`. |
| `result.getCancelledAppointmentIds().isEmpty()` | T (0 appointments): `TC12E-13`; F (≥1 appointments): `TC12E-14` (1 id), `TC12E-15` (2 ids), `TC12E-16` (1 id with filter). |
| Post-discharge reload `onSearch(currentFilter)` | Empty filter `""`: `TC12E-13`–`TC12E-15`; non-empty filter `"lucía"`: `TC12E-16`. |

---

## 4. Test cases

All cases belong to `IU_ManagePatientsTest` inside `@Nested class DischargeTests`. Each case tests one input on a fresh screen and fake `IPatientService`.

### 4.1 Enabling and disabling of the *Discharge* button (Usability, Functional suitability)

| ID | Input | Preconditions | Expected result (with source) | Postconditions | JUnit test |
|---|---|---|---|---|---|
| TC12E-01 | Construct `IU_ManagePatients` | EC valid: 3 active seed patients; no row selected on open | Button with exact text `"Discharge"` is present and **disabled** (`C3-design.md:58, 155`; `C3-client-design.puml:54-55`) | `dischargePatient` not called; no confirmation asked; message area empty | `IU_ManagePatientsTest.DischargeTests.dischargeButtonIsDisabledWhenNoPatientSelected` |
| TC12E-02 | Select row of `P-0001` | EC valid: `P-0001` has `active = true` | *Discharge* button is **enabled** (`C3-design.md:155`; `C3-client-design.puml:54-55`; `#280`) | `dischargePatient` not called; no confirmation asked | `IU_ManagePatientsTest.DischargeTests.dischargeButtonIsEnabledWhenActivePatientSelected` |
| TC12E-03 | Select row of `P-0003` | EC invalid: `P-0003` pre-stored with `active = false` | *Discharge* button is **disabled** (`C3-design.md:155`; `C3-client-design.puml:54-55`; `#280`) | `dischargePatient` not called; no confirmation asked | `IU_ManagePatientsTest.DischargeTests.dischargeButtonIsDisabledWhenInactivePatientSelected` |
| TC12E-04 | Select row of `P-0003` (`active = false`) | EG: `P-0001` (`active = true`) is currently selected (*Discharge* enabled); `P-0003` has `active = false` | *Discharge* button changes to **disabled** (`C3-design.md:155`; `C3-client-design.puml:54-55`) | `dischargePatient` not called; no confirmation asked | `IU_ManagePatientsTest.DischargeTests.switchingFromActiveToInactiveDisablesDischargeButton` |
| TC12E-05 | Select row of `P-0002` (`active = true`) | EG: `P-0003` (`active = false`) is currently selected (*Discharge* disabled); `P-0002` has `active = true` | *Discharge* button changes to **enabled** (`C3-design.md:155`; `C3-client-design.puml:54-55`) | `dischargePatient` not called; no confirmation asked | `IU_ManagePatientsTest.DischargeTests.switchingFromInactiveToActiveEnablesDischargeButton` |
| TC12E-06 | Click *New patient* | EC valid: `P-0001` (`active = true`) is selected (*Discharge* enabled) | Selection is cleared and *Discharge* button becomes **disabled** (`C3-design.md:155`; `C3-client-design.puml:54-55`; `UC12-client-test-design.md:212`) | `dischargePatient` not called; form is empty | `IU_ManagePatientsTest.DischargeTests.newPatientClearsSelectionAndDisablesDischargeButton` |
| TC12E-07 | Click *Search* with `"mario"` | EC valid: `P-0001` (`active = true`) is selected (*Discharge* enabled) | Selection is cleared and *Discharge* button becomes **disabled** (`C3-design.md:155`; `C3-client-design.puml:54-55`; `UC12-client-test-design.md:218`) | `dischargePatient` not called; table shows matching row with no selection | `IU_ManagePatientsTest.DischargeTests.searchClearsSelectionAndDisablesDischargeButton` |
| TC12E-08 | Construct `IU_ManagePatients` with `denyAll()` | EC invalid: fake throws `AccessDeniedException` on `searchPatients` | Red message `"⚠ You do not have permission to manage patients."`; *Discharge* button is **disabled** (with all other inputs); *Back* stays enabled (`C3-design.md:159`; `UC12-client-test-design.md:260`) | `dischargePatient` not called; *Back* runs its action when clicked | `IU_ManagePatientsTest.DischargeTests.dischargeButtonIsDisabledWhenAccessDeniedOnOpen` |

### 4.2 Confirmation dialog and service invocation (Usability, Functional suitability)

| ID | Input | Preconditions | Expected result (with source) | Postconditions | JUnit test |
|---|---|---|---|---|---|
| TC12E-09 | Click *Discharge* (`confirm` returns `false`) | EC valid: `P-0001` (`Lucía Ejemplo Prueba`, `active = true`) is selected; `confirm` configured to decline | `confirm` is called once with exact text `"Discharge patient Lucía Ejemplo Prueba (P-0001)? Their scheduled appointments, waitlist entries and pending scheduling needs will be cancelled. This cannot be undone."` (`C3-design.md:156`; `C3-client-design.puml:55-56`; `#280`) | `dischargePatient` NOT called (`C3-design.md:156`); no reload `searchPatients` call; `P-0001` stays `active = true` and selected; *Discharge* stays enabled; message area empty | `IU_ManagePatientsTest.DischargeTests.decliningConfirmationSendsNothingAndKeepsState` |
| TC12E-10 | Click *Discharge* (`confirm` returns `true`) | EC valid: `P-0002` (`Mario Demo Simulado`, `active = true`) is selected; `confirm` configured to accept; fake returns empty `DischargeResult` for `P-0002` | `confirm` is called once with exact text `"Discharge patient Mario Demo Simulado (P-0002)? Their scheduled appointments, waitlist entries and pending scheduling needs will be cancelled. This cannot be undone."`; `service.dischargePatient("lmartin", "P-0002")` is called once (`C3-design.md:23, 106, 156`; `C3-client-design.puml:55-56`; `#280`) | `P-0002` marked `active = false` in fake; table reloaded | `IU_ManagePatientsTest.DischargeTests.acceptingConfirmationCallsServiceWithRequesterAndPatientId` |
| TC12E-11 | `onDischarge("P-0001")` (`confirm` returns `false`) | EC valid: `P-0001` (`Lucía Ejemplo Prueba`, `active = true`) loaded; `confirm` configured to decline | `confirm` is called once with exact text `"Discharge patient Lucía Ejemplo Prueba (P-0001)? Their scheduled appointments, waitlist entries and pending scheduling needs will be cancelled. This cannot be undone."` (`C3-design.md:58, 117, 156`; `C3-client-design.puml:26, 55-56`) | `dischargePatient` NOT called; no reload `searchPatients` call; `P-0001` stays `active = true` | `IU_ManagePatientsTest.DischargeTests.onDischargeDeclinedSendsNothing` |
| TC12E-12 | `onDischarge("P-0001")` (`confirm` returns `true`) | EC valid: `P-0001` (`Lucía Ejemplo Prueba`, `active = true`) loaded; `confirm` configured to accept; fake returns empty `DischargeResult` for `P-0001` | `confirm` is called once with exact text for `P-0001`; `service.dischargePatient("lmartin", "P-0001")` is called once; green message `"✔ Patient P-0001 discharged. They had no scheduled appointments."` (`C3-design.md:58, 117, 156-157`; `C3-client-design.puml:26, 55-56`) | `P-0001` marked `active = false` in fake; `searchPatients("lmartin", "")` called to reload table; *Discharge* button disabled | `IU_ManagePatientsTest.DischargeTests.onDischargeAcceptedCallsServiceAndRefreshes` |

### 4.3 Success messages and table refresh (Functional suitability)

| ID | Input | Preconditions | Expected result (with source) | Postconditions | JUnit test |
|---|---|---|---|---|---|
| TC12E-13 | Click *Discharge* (`confirm` returns `true`) | BV: `P-0001` active selected; empty search filter `""`; fake returns `DischargeResult` with 0 cancelled appointments (`[]`, `[]`, `[]`) | Green success message `"✔ Patient P-0001 discharged. They had no scheduled appointments."` (`C3-design.md:157`; `UC12-client-test-design.md:254`) | `dischargePatient("lmartin", "P-0001")` called once; `searchPatients("lmartin", "")` called to reload table (`C3-design.md:157`); `P-0001` is inactive in reloaded data; *Discharge* button disabled | `IU_ManagePatientsTest.DischargeTests.successWithNoAppointmentsShowsNoAppointmentsMessageAndReloads` |
| TC12E-14 | Click *Discharge* (`confirm` returns `true`) | BV: `P-0001` active selected; empty search filter `""`; fake returns `DischargeResult` with 1 cancelled appointment (`["APT-0001"]`, `[]`, `[]`) | Green success message `"✔ Patient P-0001 discharged. Cancelled appointments: APT-0001."` (`C3-design.md:157`; `C3-client-design.puml:55-56`; `UC12-client-test-design.md:254`) | `dischargePatient("lmartin", "P-0001")` called once; `searchPatients("lmartin", "")` called to reload table (`C3-design.md:157`); *Discharge* button disabled | `IU_ManagePatientsTest.DischargeTests.successWithOneAppointmentShowsAppointmentIdAndReloads` |
| TC12E-15 | Click *Discharge* (`confirm` returns `true`) | EC valid: `P-0001` active selected; empty search filter `""`; fake returns `DischargeResult` with 2 cancelled appointments (`["APT-0001", "APT-0002"]`, `["WL-0001"]`, `["NEED-0001"]`) | Green success message starting with `"✔ Patient P-0001 discharged. Cancelled appointments: "`, ending with `"."`, and containing both `"APT-0001"` and `"APT-0002"` (`C3-design.md:157`; see §5 #2) | `dischargePatient("lmartin", "P-0001")` called once; `searchPatients("lmartin", "")` called to reload table (`C3-design.md:157`); *Discharge* button disabled | `IU_ManagePatientsTest.DischargeTests.successWithMultipleAppointmentsShowsAllIdsAndReloads` |
| TC12E-16 | Click *Discharge* (`confirm` returns `true`) | EC valid / EG: user searched `"lucía"` first (search box holds `"lucía"`, 1 row `P-0001` shown), selected `P-0001`; fake returns `DischargeResult` with `["APT-0001"]` | Green success message `"✔ Patient P-0001 discharged. Cancelled appointments: APT-0001."`; table is searched again with the **same filter** `searchPatients("lmartin", "lucía")` (not `""`) (`C3-design.md:157`) | Search box keeps `"lucía"`; *Discharge* button disabled | `IU_ManagePatientsTest.DischargeTests.successReloadsTableWithSameActiveFilter` |

### 4.4 Server errors on discharge (Reliability, Security, Usability)

| ID | Input | Preconditions | Expected result (with source) | Postconditions | JUnit test |
|---|---|---|---|---|---|
| TC12E-17 | Click *Discharge* (`confirm` returns `true`) | EC invalid / EG: `P-0001` active selected; fake throws `AccessDeniedException("lmartin")` on `dischargePatient` | Red error message `"⚠ You do not have permission to manage patients."` (`C3-design.md:124, 159`; `#280`; `UC12-client-test-design.md:260-261`) | *Discharge*, *Search*, *New patient*, *Save*, table and all form fields are **disabled**; *Back* stays **enabled** and runs its action (`C3-design.md:159`); `P-0001` stays `active = true` in fake; no reload search sent | `IU_ManagePatientsTest.DischargeTests.accessDeniedOnDischargeLocksScreenAndKeepsBackEnabled` |
| TC12E-18 | Click *Discharge* (`confirm` returns `true`) | EC invalid: `P-0001` active selected; fake throws `ValidationException("The patient P-0001 could not be discharged because their appointments could not be cancelled: C5 failure reason")` (msg 25a) | Red error message starting with `"⚠ "` and containing `"The patient P-0001 could not be discharged because their appointments could not be cancelled: C5 failure reason"` (`C3-design.md:129-132, 158`; `#280`; `UC12-discharge-server-test-design.md:171`; see §5 #3) | `P-0001` stays `active = true` in fake; screen inputs remain enabled (not locked); *Back* enabled | `IU_ManagePatientsTest.DischargeTests.cancellationFailureMsg25aShowsServerError` |
| TC12E-19 | Click *Discharge* (`confirm` returns `true`) | EC invalid: `P-0001` active selected; fake throws `ValidationException("The patient P-0001 is already discharged")` (msg 18a) | Red error message starting with `"⚠ "` and containing `"The patient P-0001 is already discharged"` (`C3-design.md:128, 158`; `#280`; `UC12-discharge-server-test-design.md:151`; see §5 #3) | Screen inputs remain enabled (not locked); *Back* enabled | `IU_ManagePatientsTest.DischargeTests.alreadyDischargedValidationErrorShowsServerError` |
| TC12E-20 | Click *Discharge* (`confirm` returns `true`) | EC invalid: `P-0001` active selected; fake throws `ValidationException("There is no patient with the id P-0001")` (msg 18b) | Red error message starting with `"⚠ "` and containing `"There is no patient with the id P-0001"` (`C3-design.md:127, 158`; `#280`; `UC12-discharge-server-test-design.md:149`; see §5 #3) | Screen inputs remain enabled (not locked); *Back* enabled | `IU_ManagePatientsTest.DischargeTests.unknownPatientValidationErrorShowsServerError` |
| TC12E-21 | Click *Discharge* (`confirm` returns `true`) | EC invalid: `P-0001` active selected; fake throws `ValidationException("The patient is required")` (msg 18) | Red error message starting with `"⚠ "` and containing `"The patient is required"` (`C3-design.md:126, 158`; `#280`; `UC12-discharge-server-test-design.md:145`; see §5 #3) | Screen inputs remain enabled (not locked); *Back* enabled | `IU_ManagePatientsTest.DischargeTests.blankPatientValidationErrorShowsServerError` |
| TC12E-22 | Click *Discharge* (`confirm` returns `true`) | BV: `P-0001` active selected; fake throws `ValidationException` with 2 errors `["First server error", "Second server error"]` | Red error message `"⚠ First server error; Second server error"` (`C3-design.md:158`; see §5 #3) | Screen inputs remain enabled (not locked); *Back* enabled | `IU_ManagePatientsTest.DischargeTests.multipleValidationErrorsAreJoinedWithSemicolon` |

### 4.5 Keyboard mnemonics (Usability)

| ID | Input | Preconditions | Expected result (with source) | Postconditions | JUnit test |
|---|---|---|---|---|---|
| TC12E-23 | Inspect mnemonics of all buttons and labels on constructed `IU_ManagePatients` | EC valid / EG: screen constructed with 3 seed patients | Existing mnemonics (*Search* `Alt+H`, *New patient* `Alt+N`, *Save* `Alt+S`, *Back* `Alt+B`; labels `Alt+I, A, F, D, X, R, O, E`) are preserved, and *Discharge* uses `Alt+C` (Implementation micro-decision) with no collision across the screen (`UC12-client-test-design.md:204, 292`; `AGENTS.md` rule 1; see §5 #8) | None | `IU_ManagePatientsTest.DischargeTests.dischargeButtonDoesNotCollideWithExistingMnemonics` |

---

## 5. Open questions for Design (not asserted)

1. **How inactive patients are shown as inactive (`C3-design.md:155` vs `C3-design.md:117`):**
   `C3-design.md:155` states `(inactive patients are shown as inactive and cannot be discharged again)`, while `C3-design.md:117` states `the rest of the screen does not change`. The design does not specify *how* inactivity is displayed (e.g., a new `Status` column in the table with `"Active"` / `"Inactive"`, a suffix in the name, a status label in the form, or styling), nor whether an inactive patient's form fields and *Save* button remain editable or become disabled. Not asserted in `DischargeTests` (note: `TC12C-01` was updated to 4 columns with `Status` to match the implemented table header).
2. **Separator of multiple appointment ids and reporting of waitlist/needs in the success message (`C3-design.md:157`):**
   `C3-design.md:157` specifies `"Patient " + patientId + " discharged. Cancelled appointments: " + ids + "."` or `"Patient " + patientId + " discharged. They had no scheduled appointments."`, without specifying:
   - whether multiple appointment ids are joined with `", "` (comma + space) or `","` (as in audit Q4, `C3-design.md:48`); `TC12E-15` checks prefix, trailing period and presence of both ids without fixing the separator;
   - whether cancelled waitlist entries or pending scheduling needs from `DischargeResult` (`C3-design.md:23-25`) are mentioned in the success message (especially when `cancelledAppointmentIds` is empty but waitlist entries or needs were cancelled). Not asserted.
3. **Formatting of `ValidationException` errors (`C3-design.md:158` vs existing `IU_ManagePatients.showValidationErrors`):**
   `C3-design.md:158` specifies `⚠` + errors joined with `"; "` (as in C7), whereas the existing `IU_ManagePatients.showValidationErrors` (`UC12-client-test-design.md:254`) joins errors with spaces and appends a full stop to each (`"⚠ <err1>. <err2>."`). Design should confirm whether `onDischarge` uses `showOperationResultError(String.join("; ", e.getErrors()))` (no added full stop, `"; "` separator, as in `C3-design.md:158`) or `showValidationErrors`. For single-error cases (`TC12E-18`–`TC12E-21`), a trailing period is not asserted; `TC12E-22` follows `C3-design.md:158` literally.
4. **Selection and form state after the post-discharge table reload (`C3-design.md:157`):**
   `C3-design.md:157` specifies that `the list is searched again with the same filters`, without stating whether the discharged patient remains selected (now inactive, with *Discharge* disabled) or selection is cleared and the form emptied (as in `onSearch`, `UC12-client-test-design.md:218`). Only the reload call with the same filter and *Discharge* being disabled are asserted; row selection after reload is not asserted.
5. **Failure of the post-discharge reload (`C3-design.md:157, 159`):**
   The design does not specify what message is shown if `dischargePatient` succeeds and the subsequent `searchPatients` reload throws `AccessDeniedException` (compare `AGENTS.md` *Decision ownership*, #67). Not asserted.
6. **Interaction between *Discharge* and unsaved form changes:**
   `IU_ManagePatients` asks `"Discard the unsaved changes?"` before row change, *New patient*, *Search* and *Back* (`UC12-client-test-design.md:267-272, 288-290`). `C3-design.md:155-156` does not specify whether clicking *Discharge* with unsaved edits in the form asks `"Discard the unsaved changes?"` first or goes straight to the discharge confirmation. Not asserted.
7. **Direct call to `onDischarge(patientId)` with blank, unknown or inactive `patientId` (`C3-client-design.puml:26`):**
   `onDischarge(patientId)` is `public`, and the confirmation text (`C3-design.md:156`) interpolates `fullName` and `patientId`. The design does not specify what `onDischarge(patientId)` does if invoked directly with a `null`/blank `patientId`, an id not present in the currently loaded list (where `fullName` is unknown), or an already-inactive patient: whether it skips confirmation, uses a fallback text, returns without calling the service, or delegates directly to `service.dischargePatient`. Not asserted.
8. **Keyboard mnemonic for the *Discharge* button (`C3-design.md:155`):**
   The design does not fix a mnemonic for *Discharge* (`Alt+D` is already taken by the *Date of birth* label, `UC12-client-test-design.md:204`). Per `AGENTS.md` rule 1 (*micro-decision threshold*), Implementation chose `Alt+C`, which does not collide with any existing mnemonic (`TC12E-23`).
9. **Table reload / selection behaviour on `ValidationException` (`C3-design.md:158`):**
   `C3-design.md:158` does not explicitly state whether the table stays as-is without reloading on `ValidationException` (as in `UC12-client-test-design.md:254`, `TC12C-24`) or reloads when the server reports `"already discharged"` / `"no patient"`. Not asserted.
