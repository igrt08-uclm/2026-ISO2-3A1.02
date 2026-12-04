# Test design · UC05 – Client (C6 v1.3.0) · #278 – Follow-ups and clinical guidelines

T.04 test design for `IU_PatientFollowUps` (`client/c6-portal/src/test/java/es/uclm/esi/iso2/client/portal/presentation/IU_PatientFollowUpsTest.java`) and the UC05 welcome navigation in `IU_Welcome` (`client/c1-access/src/test/java/es/uclm/esi/iso2/client/access/presentation/IU_WelcomePatientFollowUpsTest.java`). Headless Swing JUnit 6 tests (`org.junit.jupiter`), each `TC05C` row mapping to one method with `@DisplayName` starting with its ID.

**Sources:**
- **Requirements:** `#277` (UC05 parent issue), `#278` (UC05 client sub-issue), `#279` (Marcos's Design answers #1–#13, 02/12/2026), `#300` (C2 v1.1.4 clinical guidelines patch).
- **Analysis:** `doc/analysis/AN-C6-DECISIONS.md` (D68–D70, D73–D75), `doc/analysis/UC05-follow-up-guidelines-sequence.puml`.
- **Design:** `doc/plans/C6-design.md` (shared portal access-denied handling line 234; Iteration 8 Q&A lines 298–300; UC05 client section and display table lines 332–342), `doc/design/C6-client-design.puml` (lines 67–71, 95–99, 125–129), `doc/design/common/C6-common.puml` (lines 117–139).
- **Implementation plan:** `doc/plans/UC05-client.md` (Q1–Q14, *State for Adam*, *Cases to cover*).

**Fixtures:** Construct `IU_PatientFollowUps(service, "patient1", onBack)` on the Swing EDT without showing a window. The hand-written `IPatientFollowUpService` fake records every call (`getMyFollowUps(requester)`, `getClinicalGuidelines(requester, testTypeId)`) and returns scripted lists, `Optional`s, or exceptions. `onBack` counts its invocations.
- **Order F1:** `PatientFollowUpView("ORD-0001", "TT-01", "Chest X-Ray", 6, [Need(2026-12-01, true), Need(2026-12-15, false)])`.
- **Order F2:** `PatientFollowUpView("ORD-0002", "TT-02", "MRI Brain", 12, [])` (zero open needs).
- **Order F3:** `PatientFollowUpView("ORD-0003", "TT-03", "Abdominal Ultrasound", 3, [Need(2026-11-30, false)])`.
- **Order F4 (blank testTypeId):** `PatientFollowUpView("ORD-0004", "", "Unknown Exam", 6, [Need(2026-12-20, true)])`.
- **Order F5 (unknown testTypeId):** `PatientFollowUpView("ORD-0005", "TT-9999", "Retired Exam", 6, [Need(2026-12-22, false)])`.
- **Order F6 (empty testTypeName):** `PatientFollowUpView("ORD-0006", "TT-06", "", 9, [])`.

---

## 1. Parameters and testing values

| Action | Parameter or state | Equivalence classes | Boundary values (Limit Val.) | Error guessing (Conjeture) |
|---|---|---|---|---|
| Load (`loadData`) | `getMyFollowUps` result & prior screen state | Non-empty list; empty list; `null` list; empty `testTypeName`; `AccessDeniedException`; `ValidationException` (1 or multiple errors); unexpected `RuntimeException`; denied → recovered (non-empty or empty) | `null`; 0 rows (`List.of()`); 1 row; 2 rows; empty string `""` for `testTypeName`; 1 vs 2 validation messages; previously selected row before reload/denial | Leaving stale follow-up rows, open-needs rows, or guideline text visible after denial or reload; crashing on `null` list; falling back to `testTypeId` when `testTypeName` is empty; calling `getClinicalGuidelines` automatically before any row is selected. |
| Select (`onSelectFollowUp` / table row) | Selected order's `openNeeds`, `orderId`, & prior selection | Order with mixed `BOOKED` and `PENDING` needs; order with 0 open needs; switching from an order with needs/guidelines to another order; unknown `orderId`; `null` `orderId`; table selection via `ListSelectionListener` | 0 open needs; 1 open need; 2 open needs (`BOOKED` + `PENDING`); `null` and unknown `"ORD-9999"` | Displaying raw boolean `true`/`false` instead of `"Booked"`/`"Pending"`; keeping previous order's open needs or guideline text when switching rows or clearing selection; skipping the guideline lookup when an order has 0 open needs; calling `getClinicalGuidelines` on unknown/`null` `orderId`. |
| Guidelines (`getClinicalGuidelines`) | Service result for selected order's `testTypeId` | Present short text; present long multi-line text; absent (`Optional.empty()`); blank text (`Optional.of("   ")`); `ValidationException` (blank `testTypeId`); `ValidationException` (unknown `testTypeId`); unexpected `RuntimeException`; `AccessDeniedException` | `Optional.empty()`; whitespace-only `Optional.of("   ")`; blank `""` `testTypeId`; unknown `"TT-9999"`; long text exceeding viewport height | Clearing the selected order's open-needs schedule when only the guideline lookup fails (`C6-design.md:334`, `C6-client-design.puml:128`); leaving previous order's guidelines visible on failure; treating `Optional.of("   ")` as valid guidelines instead of `"No clinical guidelines are available for this test type."` (`C6-design.md:340`); leaving caret at end of long guideline text instead of position `0`. |
| Navigation (`Back`) | Screen access state & `onBack` callback | Normal loaded state; access-denied state | Callback invoked once | Disabling **Back** when access is denied (`C6-design.md:234,334`); triggering an extra service call on Back. |
| Welcome (`IU_Welcome`) | Permission `USE_PATIENT_PORTAL`, `onPatientFollowUps` callback, constructor arity | Permission + callback; missing permission; `null` callback; legacy 17-argument constructor | 17-arg vs 18-arg constructor; `Alt+U` mnemonic; button label `"My Follow-ups"` | Showing the button without `USE_PATIENT_PORTAL` or with a `null` callback; breaking the 17-argument constructor; using wrong button text casing (`"My follow-ups"` instead of `"My Follow-ups"`, `#279` #13). |

---

## 2. Combination of values

- **Theoretical maximum (Cartesian product of finite equivalence classes):**
  - `loadData`: 7 service outcomes × 3 prior screen states (initial, rows selected, denied) = **21** combinations.
  - `onSelectFollowUp` + guideline lookup: 2 open-needs states (non-empty, empty) × 8 guideline outcomes × 2 prior selection states (none, previous order shown) = **32** combinations.
  - `Back`: 2 access states (normal, denied) = **2** combinations.
  - `IU_Welcome`: 2 permission states × 2 callback states + 1 legacy constructor = **5** combinations.
  - **Total finite theoretical maximum:** 21 + 32 + 2 + 5 = **60** combinations (order counts, dates, and guideline text domains are unbounded).
- **Reduction strategy:**
  - Every `loadData` outcome (non-empty, empty, `null`, empty `testTypeName`, denied, single/multiple validation errors, unexpected error) and denial-recovery transition (to non-empty and to empty) is isolated in `TC05C-01`–`TC05C-07`, `TC05C-27`, `TC05C-28`, `TC05C-31`.
  - Selection covers mixed `Booked`/`Pending` needs, zero open needs, row switching (to populated and to empty/absent), reload clearing prior selection, unknown `orderId`, `null` `orderId`, and Swing `JTable` row selection in `TC05C-08`–`TC05C-12`, `TC05C-22`, `TC05C-29`, `TC05C-32`.
  - Every guideline outcome (`Optional.empty()`, blank `Optional.of("   ")`, blank-ID `ValidationException`, unknown-ID `ValidationException`, unexpected `RuntimeException`, switch-to-failure clearing previous text, `AccessDeniedException`, and long-text caret position `0`) is isolated in `TC05C-13`–`TC05C-19`, `TC05C-30`, verifying that non-denial failures keep the selected schedule visible.
  - **Back** is verified in both normal and access-denied states (`TC05C-20`–`TC05C-21`).
  - Welcome navigation is isolated in `TC05C-23`–`TC05C-26`.
  - **Selected finite suite:** **32 automated cases** (28 in `IU_PatientFollowUpsTest` + 4 in `IU_WelcomePatientFollowUpsTest`).

---

## 3. Coverage (white box)

Decision targets use the last two digits of `TC05C` IDs.

| Decision | Outcome / cases |
|---|---|
| `loadData` returns rows vs empty list vs `null` | Rows: 01, 06, 12, 28 · Empty: 02, 07 · `null`: 27 |
| `loadData` succeeds vs catches failure | Success: 01, 02, 06, 07, 12, 27, 28 · Denial: 03 · Validation (1 / 2 errors): 04, 31 · Unexpected: 05 |
| Selected order has open needs vs zero open needs | Non-empty: 08, 10, 13–19, 29, 30 · Empty: 09, 11 |
| Open-need `isBooked()` display | Both `true` (`"Booked"`) and `false` (`"Pending"`) in 08 |
| Previous selection details cleared on row change, unknown/`null` id, or reload | Row change: 10, 11, 18 · Unknown/`null`: 22, 32 · Reload: 12 · Denial: 03 · Table clearSelection: 29 |
| Guideline result present (short/long) vs empty/blank | Present: 08, 09, 10, 29, 30 · Empty `Optional`: 11, 13 · Blank text: 14 |
| Guideline lookup catches failure while keeping schedule visible | Blank-ID `ValidationException`: 15 · Unknown-ID `ValidationException`: 16, 18 · Unexpected `RuntimeException`: 17 |
| Guideline lookup catches `AccessDeniedException` | Denial: 19 |
| `Back` enabled in normal and denied states | Normal: 20 · Denied: 21 |
| `IU_Welcome` button gating (`onPatientFollowUps != null && hasPermission(USE_PATIENT_PORTAL)`) | `(T, T)`: 23 · `(T, F)`: 24 · `(F, T)`: 25 · 17-arg constructor: 26 |

**Condition/decision and MC/DC:**
- For `followUps == null || followUps.isEmpty()`: `(T, —)` is isolated by `27`; `(F, T)` by `02` and `07`; `(F, F)` by `01`, `06`, `12`, `28`.
- For guideline empty/blank display `result.isEmpty() || result.get().isBlank()`: `(T, —)` is isolated by `13` (and `11`); `(F, T)` is isolated by `14`; `(F, F)` is covered by `08, 09, 10, 29, 30`.
- For `IU_Welcome` button condition `onPatientFollowUps != null && hasPermission(permissions, USE_PATIENT_PORTAL)`: `(T, T)` in `23`, `(T, F)` in `24`, `(F, T)` in `25`.
- For `loadData` recovery from denied state: `03` verifies entering denied state (clears rows/details, keeps Back enabled), while `06` and `07` verify exiting denied state into populated and empty states respectively.
- For schedule preservation on guideline failure: `15`, `16`, `17`, and `18` isolate each failure type while verifying that the selected order's open needs remain displayed.

---

## 4. Test cases

**Conventions:**
- Status, display, and date assertions check the exact Design wording and `dd/MM/yyyy` format from `C6-design.md:234,334-341` and Marcos's Design answers in `#279` (02/12/2026); undecided colors or icons are not asserted.
- Every row tests **one** input/action.

### `IU_PatientFollowUpsTest` (`es.uclm.esi.iso2.client.portal.presentation`)

| ID | Action | Preconditions | Input | Expected result & postconditions | Source | JUnit method |
|---|---|---|---|---|---|---|
| TC05C-01 | Load | Panel constructed for `"patient1"`; service returns `[F1, F2]`. | Construct panel (calls `loadData()`). | Calls `getMyFollowUps("patient1")` once; does not call `getClinicalGuidelines`. Displays screen title `"My Follow-ups"`, follow-up table columns `"Test type"` and `"Recurrence interval (months)"`, and rows `("Chest X-Ray", 6)` and `("MRI Brain", 12)` in service order with no row selected; cells are read-only and single-selection; Back is enabled. | `C6-design.md:334`; `C6-client-design.puml:67-71`; `#278`, `#279` | `loadsFollowUpsInServiceOrder` |
| TC05C-02 | Load | Panel constructed for `"patient1"`; service returns `List.of()`. | Construct panel (calls `loadData()`). | Calls `getMyFollowUps("patient1")` once; does not call `getClinicalGuidelines`. Follow-up table has 0 rows; displays `"No follow-ups."`; Back is enabled. | `C6-design.md:338`; `UC05-follow-up-guidelines-sequence.puml:31-33`; `#277` | `showsEmptyStateWhenPatientHasNoFollowUps` |
| TC05C-03 | Load | Panel previously loaded `[F1]` and selected `F1` (open needs and guidelines visible); service now throws `AccessDeniedException("patient1")`. | Call `loadData()`. | Displays `"Access denied: you do not have permission to use the patient portal."`; clears follow-up rows, open-needs rows and guideline text; keeps **Back** enabled. | `C6-design.md:234,334`; `UC05-follow-up-guidelines-sequence.puml:34-36`; `#278` | `clearsScreenAndKeepsBackEnabledOnDeniedLoad` |
| TC05C-04 | Load | Panel previously loaded `[F1]` with selection/details; service throws `ValidationException(["No patient record is linked to this user account"])`. | Call `loadData()`. | Displays `"No patient record is linked to this user account"`; clears previous rows, selection, open-needs, and guidelines (0 rows); does not call `getClinicalGuidelines`; Back is enabled. | `C6-design.md:192,334`; `#278`, `#279` | `showsValidationErrorOnLoad` |
| TC05C-05 | Load | Panel previously loaded `[F1]` with selection/details; service throws `RuntimeException("Offline")`. | Call `loadData()`. | Displays `"The follow-ups could not be loaded."`; clears previous rows, selection, open-needs, and guidelines (0 rows); does not call `getClinicalGuidelines`; Back is enabled. | `C6-design.md:334`; `#278`, `#279` | `showsErrorOnUnexpectedLoadFailure` |
| TC05C-06 | Load (recovery) | Panel previously entered denied state (`TC05C-03`); service now returns `[F1]` and guidelines `"Annual protocol"`. | Call `loadData()`, then select `F1`. | Clears denial message, shows `F1` in follow-up table; selecting `F1` displays its open needs and `"Annual protocol"`. | `C6-design.md:234,334` | `recoversFromDeniedLoadWhenSubsequentLoadReturnsFollowUps` |
| TC05C-07 | Load (recovery) | Panel previously entered denied state (`TC05C-03`); service now returns `List.of()`. | Call `loadData()`. | Clears denial message, displays `"No follow-ups."`, follow-up table has 0 rows, Back remains enabled. | `C6-design.md:234,334,338` | `recoversFromDeniedLoadWhenSubsequentLoadIsEmpty` |
| TC05C-08 | Select | Loaded `[F1, F2]`; service returns `Optional.of("Annual chest X-ray protocol.")` for `"TT-01"`. | Call `onSelectFollowUp("ORD-0001")`. | Shows open-needs table with columns `"Due date"` and `"Status"` (read-only) and 2 rows for `F1`: row 1 `("01/12/2026", "Booked")` and row 2 `("15/12/2026", "Pending")`. Calls `getClinicalGuidelines("patient1", "TT-01")` once and displays `"Annual chest X-ray protocol."` under `"Clinical guidelines"`. | `C6-design.md:334`; `C6-client-design.puml:67-71,125-128`; `#277`, `#278`, `#279` | `showsOpenNeedsAndClinicalGuidelinesForSelectedFollowUp` |
| TC05C-09 | Select | Loaded `[F2]` (zero open needs); service returns `Optional.of("Brain MRI follow-up protocol.")` for `"TT-02"`. | Call `onSelectFollowUp("ORD-0002")`. | Open-needs table has 0 rows and displays `"No open scheduling needs."`. Still calls `getClinicalGuidelines("patient1", "TT-02")` once and displays `"Brain MRI follow-up protocol."`. | `C6-design.md:334,339`; `#278` | `showsNoOpenNeedsMessageWhileLoadingGuidelines` |
| TC05C-10 | Select (switch) | Loaded `[F1, F3]`; `F1` already selected with its 2 needs and `"Protocol 1"`; service returns `Optional.of("Protocol 3")` for `"TT-03"`. | Call `onSelectFollowUp("ORD-0003")`. | Clears `F1`'s 2 needs and `"Protocol 1"`; shows only `F3`'s 1 need `("30/11/2026", "Pending")` and `"Protocol 3"`. Calls `getClinicalGuidelines("patient1", "TT-03")` once. | `C6-design.md:334`; `#279` | `replacesPreviousNeedsAndGuidelinesWhenSwitchingSelection` |
| TC05C-11 | Select (switch) | Loaded `[F1, F2]`; `F1` already selected with its 2 needs and `"Protocol 1"`; service returns `Optional.empty()` for `"TT-02"`. | Call `onSelectFollowUp("ORD-0002")`. | Clears `F1`'s needs and `"Protocol 1"`; displays `"No open scheduling needs."` (0 rows) and `"No clinical guidelines are available for this test type."`. | `C6-design.md:334,339-340` | `clearsPreviousDetailsWhenSwitchingToOrderWithoutNeedsOrGuidelines` |
| TC05C-12 | Load (reload) | Loaded `[F1]`; `F1` already selected with its open needs and `"Protocol 1"`; service returns `[F3]` on next load. | Call `loadData()`. | Replaces follow-up table with `[F3]` and clears `F1`'s previous open-needs rows and `"Protocol 1"` guideline text; does not call `getClinicalGuidelines`. | `C6-design.md:334` | `clearsPreviousSelectionDetailsOnReload` |
| TC05C-13 | Guidelines | Loaded `[F1]`; service returns `Optional.empty()` for `"TT-01"`. | Call `onSelectFollowUp("ORD-0001")`. | Displays `"No clinical guidelines are available for this test type."` while keeping `F1`'s 2 open-needs rows (`"Booked"`, `"Pending"`) visible. | `C6-design.md:334,340`; `UC05-follow-up-guidelines-sequence.puml:48-49`; `#277` | `showsNoGuidelinesMessageWhenOptionalIsEmpty` |
| TC05C-14 | Guidelines | Loaded `[F1]`; service returns `Optional.of("   ")` (blank text) for `"TT-01"`. | Call `onSelectFollowUp("ORD-0001")`. | Displays `"No clinical guidelines are available for this test type."` while keeping `F1`'s 2 open-needs rows visible. | `C6-design.md:334,340` | `showsNoGuidelinesMessageWhenGuidelineTextIsBlank` |
| TC05C-15 | Guidelines | Loaded `[F4]` (`testTypeId = ""`); service throws `ValidationException(["The test type is required"])`. | Call `onSelectFollowUp("ORD-0004")`. | Displays `"Test type unavailable."` in guidelines area while keeping `F4`'s open need `("20/12/2026", "Booked")` visible. | `C6-design.md:334,341`; `C6-client-design.puml:128`; `#300` | `showsTestTypeUnavailableAndKeepsScheduleOnBlankTestTypeId` |
| TC05C-16 | Guidelines | Loaded `[F5]` (`testTypeId = "TT-9999"`); service throws `ValidationException(["There is no test type with the id TT-9999"])`. | Call `onSelectFollowUp("ORD-0005")`. | Displays `"Test type unavailable."` in guidelines area while keeping `F5`'s open need `("22/12/2026", "Pending")` visible. | `C6-design.md:334,341`; `C6-client-design.puml:128`; `#300` | `showsTestTypeUnavailableAndKeepsScheduleOnUnknownTestTypeId` |
| TC05C-17 | Guidelines | Loaded `[F1]`; `getClinicalGuidelines` throws `RuntimeException("Offline")`. | Call `onSelectFollowUp("ORD-0001")`. | Displays `"The clinical guidelines could not be loaded."` while keeping `F1`'s 2 open-needs rows visible. | `C6-design.md:334`; `C6-client-design.puml:128`; `#279` | `keepsScheduleVisibleOnUnexpectedGuidelineError` |
| TC05C-18 | Guidelines (switch) | Loaded `[F1, F5]`; `F1` already selected with `"Protocol 1"`; `getClinicalGuidelines("patient1", "TT-9999")` throws `ValidationException(["There is no test type with the id TT-9999"])`. | Call `onSelectFollowUp("ORD-0005")`. | Clears `"Protocol 1"` (no stale guideline text remains), displays `"Test type unavailable."`, and shows `F5`'s open need `("22/12/2026", "Pending")`. | `C6-design.md:334,341`; `C6-client-design.puml:128`; `#279` | `clearsPreviousGuidelinesAndKeepsNewScheduleWhenGuidelineLookupFails` |
| TC05C-19 | Guidelines | Loaded `[F1]`; `getClinicalGuidelines("patient1", "TT-01")` throws `AccessDeniedException("patient1")`. | Call `onSelectFollowUp("ORD-0001")`. | Displays `"Access denied: you do not have permission to use the patient portal."`, clears follow-up rows, open-needs rows and guideline text, and keeps **Back** enabled. | `C6-design.md:234,334`; `UC05-follow-up-guidelines-sequence.puml:53-55`; `#279` | `showsAccessDeniedWhenGuidelineLookupIsDenied` |
| TC05C-20 | Back | Panel loaded `[F1]`. | Click **Back**. | Invokes `onBack` callback once; no extra service calls. | `C6-design.md:334`; `C6-client-design.puml:68` | `runsBackCallbackInNormalState` |
| TC05C-21 | Back | Panel in access-denied state (`TC05C-03`). | Click **Back**. | Invokes `onBack` callback once; no extra service calls. | `C6-design.md:234,334` | `runsBackCallbackWhenAccessIsDenied` |
| TC05C-22 | Select (unknown) | Loaded `[F1]`; `F1` already selected with open needs and `"Protocol 1"`. | Call `onSelectFollowUp("ORD-9999")`. | Clears open-needs rows and guideline text silently without error message and without calling `getClinicalGuidelines`. | `#279` (Design answer #12, 02/12/2026) | `clearsDetailsSilentlyWhenSelectingUnknownFollowUp` |
| TC05C-27 | Load (`null`) | Panel constructed for `"patient1"`; service returns `null`. | Construct panel (calls `loadData()`). | Follow-up table has 0 rows; displays `"No follow-ups."`; does not call `getClinicalGuidelines`; Back is enabled. | `UC05-client.md` *Cases to cover* | `showsEmptyStateWhenServiceReturnsNullList` |
| TC05C-28 | Load (empty name) | Panel constructed for `"patient1"`; service returns `[F6]` (`testTypeName = ""`). | Construct panel (calls `loadData()`). | Row 0 shows `("", 9)` without falling back to `testTypeId` `"TT-06"`. | `UC05-client.md` Q11, *Cases to cover* | `displaysEmptyTestTypeNameWithoutFallback` |
| TC05C-29 | Select (table) | Loaded `[F1, F2]`; service returns `"Protocol 1"` for `"TT-01"`. | Select row 0 in `followUpsTable`, then clear selection. | Selecting row 0 triggers `onSelectFollowUp("ORD-0001")` and shows `F1`'s needs and `"Protocol 1"`; clearing selection empties needs and guidelines without another `getClinicalGuidelines` call. | `UC05-client.md` *Detailed specification* | `selectsFollowUpViaTableSelectionListener` |
| TC05C-30 | Guidelines (long) | Loaded `[F1, F3]`; service returns long multi-line guidelines for `"TT-01"` and `"TT-03"`. | Select `F1`, then select `F3`. | Both selections display the full guideline text with the `JTextArea` caret positioned at `0` (beginning of text). | `UC05-client.md` *Cases to cover* (`db40827`) | `showsLongClinicalGuidelinesFromBeginning` |
| TC05C-31 | Load (multi-error) | Panel previously loaded `[F1]`; service throws `ValidationException(["Error one", "Error two"])`. | Call `loadData()`. | Clears previous rows and details; status displays both `"Error one"` and `"Error two"`. | `C6-design.md:334`; `UC05-client.md` Q9 | `joinsMultipleValidationErrorsOnLoad` |
| TC05C-32 | Select (`null`) | Loaded `[F1]`; `F1` already selected with open needs and `"Protocol 1"`. | Call `onSelectFollowUp(null)`. | Clears open-needs rows and guideline text silently without error message and without calling `getClinicalGuidelines`. | `#279` (Design answer #12); `UC05-client.md` Q12 | `clearsDetailsSilentlyWhenSelectingNullFollowUp` |

### `IU_WelcomePatientFollowUpsTest` (`es.uclm.esi.iso2.client.access.presentation`)

| ID | Action | Preconditions | Input | Expected result & postconditions | Source | JUnit method |
|---|---|---|---|---|---|---|
| TC05C-23 | Welcome | Patient user with `USE_PATIENT_PORTAL` and non-null `onPatientFollowUps` (18-arg constructor). | Construct `IU_Welcome` and click `"My Follow-ups"`. | Button `"My Follow-ups"` is present with mnemonic `Alt+U` (`KeyEvent.VK_U`), placed after `"Incidents & surveys"` and before `"Log out"`, and invokes `onPatientFollowUps` once on click. | `#279` (Design answer #13); `UC05-client.md` Q2–Q3 | `showsMyFollowUpsAndInvokesCallback` |
| TC05C-24 | Welcome | User without `USE_PATIENT_PORTAL` (`MANAGE_APPOINTMENTS` only) and non-null `onPatientFollowUps`. | Construct `IU_Welcome`. | No follow-ups button is shown and `onPatientFollowUps` is never invoked. | `#186` §6; `UC05-client.md` Q2 | `hidesMyFollowUpsWithoutPermission` |
| TC05C-25 | Welcome | Patient user with `USE_PATIENT_PORTAL` and `null` `onPatientFollowUps`. | Construct `IU_Welcome`. | No follow-ups button is shown. | `UC05-client.md` Q2 | `hidesMyFollowUpsWithoutCallback` |
| TC05C-26 | Welcome | Patient user with `USE_PATIENT_PORTAL` using the 17-argument constructor. | Construct `IU_Welcome` and click `"Log out"`. | No follow-ups button is shown and `"Log out"` invokes `onLogout` once. | `UC05-client.md` Q3 | `keepsPreviousWelcomeConstructorWorking` |

---

## 5. Open questions and findings

### Resolved Design questions (`#279`, Marcos, 02/12/2026)
1. **(#279 #7):** Unexpected error in `loadData()` → `"The follow-ups could not be loaded."` (`TC05C-05`); unexpected guideline error → `"The clinical guidelines could not be loaded."` (`TC05C-17`).
2. **(#279 #8):** `AccessDeniedException` during guideline lookup clears patient data and keeps **Back** enabled (`TC05C-19`); non-denial guideline failure keeps the selected schedule visible (`TC05C-15..18`).
3. **(#279 #9):** Display due dates as `dd/MM/yyyy` (`TC05C-08`, `TC05C-10`, `TC05C-18`).
4. **(#279 #10):** Failed list reload clears previous rows, selection, and details, and shows the error (`TC05C-04`, `TC05C-05`, `TC05C-31`).
5. **(#279 #11):** After a successful list load, leave all rows unselected; load guidelines when the user selects a follow-up (`TC05C-01`, `TC05C-12`).
6. **(#279 #12):** Blank or unknown `orderId` in `onSelectFollowUp` clears details silently and skips the guideline call (`TC05C-22`, `TC05C-32`); `"Test type unavailable."` applies when an actual selection leads to a guideline lookup with a blank or unknown `testTypeId` (`TC05C-15`, `TC05C-16`).
7. **(#279 #13):** Use **My Follow-ups** for both the button in `IU_Welcome` and the window title (`TC05C-23`).

### Defect found during testing
- **Defect (button label casing in `IU_Welcome`):** Marcos's Design answer #13 in `#279` specifies `"My Follow-ups"` for both the `IU_Welcome` button and the window title. `IU_Welcome.java:559` currently creates `new JButton("My follow-ups")` (lowercase `f`). Per `AGENTS.md` rule 17 and *Decision ownership*, `TC05C-23` asserts `"My Follow-ups"` and fails until `IU_Welcome.java` is updated by Implementation.
