# Test design · UC09 – Client (C7 v1.1.0) · #198 – Write, edit and review diagnostic reports

Designed by Testing (Adam Gouram) following lesson T.04 (Testing Management) and D-034. The client IDs start at
**TC09C-09**. [TC09C-01 through TC09C-08](UC09-server-test-design.md#common-classes-of-uc09) belong to the common
classes, and **TC09C-80 through TC09C-84** are reserved by #267. The T.04 suite covers `IU_DiagnosticReports` in
`client/c7-reports` and the `Diagnostic reports` button in `IU_Welcome` in `client/c1-access`, as requested in the
plan. The test classes are `IU_DiagnosticReportsTest` and `IU_WelcomeDiagnosticReportsTest` in their production
packages. [UC09 #197](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/197) and
[client #198](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/198) define the requirements.

**Source key.** **Plan Q1–Q11** and **Plan Behaviour / `IU_Welcome`** refer to the
[UC09 client plan](../../plans/UC09-client.md) (David Calzado Olmo, 29/11/2026; Q3–Q10 awaiting Design confirmation,
Q10 tracked in #265). **V194–200** means the corresponding
[C7 UI design lines](../../plans/C7-design.md#L194-L200). **C7 rules R1–R8** are the
[diagnostic report rules](../../plans/C7-design.md#L174-L182). **U** is the
[client UML](../../design/C7-client-design.puml#L47-L60) and
[its note N2](../../design/C7-client-design.puml#L101-L111). **W** is commit `00258ac` (`IU_Welcome`) and **M** is
commit `d1de6c2` (`Main`). **D57, D64–D67** refer to [AN-C7](../../analysis/AN-C7-DECISIONS.md).

**Fixtures.** Create and operate the panel on the Swing event dispatch thread (EDT) without displaying a window. A
hand-written fake of `IDiagnosticReportService` scripts returns and exceptions for all six operations and records
arguments and calls. The requester is `p1`; another physician is `p2`. Unless overridden, `My procedures` returns
three performed executions of `p1`: `E1` (29/11/2026 08:00, no report), `E2` (29/11/2026 09:00, `DRAFT` `REP-0002`
by `p1` with linked images `A2-IMG-1` and `A2-IMG-3`), and `E3` (29/11/2026 10:00, `VALIDATED` `REP-0003` by `p1`
with addendum `ADD-0001`). `Reports to validate` returns `E5` (`DRAFT` `REP-0009` authored by `p2`, created
29/11/2026 09:30). Study images for an appointment `A` are `A-IMG-1`, `A-IMG-2`, `A-IMG-3`. The confirmation predicate
returns a configured boolean and records every prompt. All test data are synthetic.

## 1. Parameters and testing values

| Action | Input / state | Equivalence classes | Testing values (Limit Val. / Conjeture) |
|---|---|---|---|
| Opening / Load | `getMyReportableExecutions` & `getReportsToValidate` replies | Both populated (no report, `DRAFT`, `VALIDATED`); both empty; denied on first or second list; unexpected error | 3 own executions (`—`, `Draft`, `Validated`) + 1 review draft; zero rows in both lists (Limit Val.); `AccessDeniedException` on first or second call; `Offline` (Conjeture) |
| Open report | Selected tab & row, workspace mode and study | Author mode (no report, `DRAFT`, `VALIDATED` with addenda); review mode (`DRAFT` of `p2`); non-author non-draft; study available / `study == null`; validation, denied, unexpected | `E1` (none), `E2` (`DRAFT`, 2 of 3 images linked), `E3` (`VALIDATED`, 2 addenda), `E5` (`p2`'s `DRAFT`), non-author `null`/`VALIDATED` (Conjeture), `study == null` with linked images (Conjeture), validation/denied/`Offline` |
| Save draft | Workspace text, checked images and service reply | Valid with checked/unchecked images & surrounding spaces; RIS/PACS down with all images unchecked; single validation error; multiple validation errors; denied; unexpected | `"  Normal chest  "`, `"  No acute findings  "`, `["A1-IMG-1", "A1-IMG-3"]`; `[]` when `study == null` (Limit Val.); 1 error; 2 errors joined with `"; "` (Conjeture, Plan Q10, #265); denied; `Offline` |
| Validate report | Confirmation answer & service reply | Declined; accepted + success; validation; denied; unexpected | `false` / `true`; `"The report REP-0009 is already validated"`; denied; `Offline` |
| Add addendum | Addendum text & service reply | Valid with surrounding spaces; validation; denied; unexpected | `"  Follow-up in 3 months  "`; `"The addendum text is required"`; denied; `Offline` |
| Reload after action | Follow-up `readLists` / `openReport` after save, validate or addendum | Success (keep open on save/addendum, close on validate); validation failure; unexpected failure; denied | Updated lists & workspace; `ValidationException` on re-open (Conjeture); `Offline` on list read (Conjeture); `AccessDeniedException` on reload (Conjeture) |
| Access denied guard / Back | Subsequent UI updates & `Back` click | `showWorkspace` / `showErrors` / `showConfirmation` after denial; `Back` clicked after denial | Guard preserves denied state (Conjeture); `onBack` invoked once |
| Welcome | `WRITE_REPORTS` permission, `onDiagnosticReports` callback, constructor overload | Granted + callback; missing permission + callback; granted + `null` callback; previous 15-arg constructor | All 4 combinations; button order between `Record execution` and `My appointments` / `Log out` |

## 2. Combination of the values

- Each of the five service-driven flows (load, open, save draft, validate report, add addendum) exercises success,
  validation (where declared), access denial and an unexpected `RuntimeException`.
- Workspace enablement uses all four specified combinations (author × no report / `DRAFT` / `VALIDATED`, plus
  reviewer × `DRAFT`), and adds two conjecture checks for non-author non-draft workspaces (`null` and `VALIDATED`).
- Post-action reload covers success (re-opening on save/addendum, closing on validate) and all three failure classes
  (`ValidationException`, `RuntimeException`, `AccessDeniedException`).
- Save draft isolates surrounding-space trimming, partial image selection, RIS/PACS-unavailable saving with zero
  images, single vs. multiple validation errors, and draft preservation.
- Welcome holds the callback or permission fixed while varying the other, and checks the previous 15-argument
  constructor.
- The finite set here is **38 automated cases** (34 in `IU_DiagnosticReportsTest` and 4 in
  `IU_WelcomeDiagnosticReportsTest`). Free-text domains (`findings`, `impression`, `addendum`) remain unbounded.

## 3. Coverage (white box)

The numbers refer to the two-digit suffix of `TC09C-xx` IDs.

| Decision | Outcomes / cases |
|---|---|
| Initial `loadData()` succeeds / denied (1st or 2nd call) / unexpected error | 09, 10 / 11, 12 / 13 |
| `showExecutions` / `showReportsToValidate` populated vs. empty | 09 / 10 |
| `reportState`: `null` / `DRAFT` / `VALIDATED` | 09 (all three rows) |
| Table selection opens report from `My procedures` / `Reports to validate` (clearing the other table) | 14, 15, 16 / 17 |
| `onOpenReport` succeeds / validation / denied / unexpected | 14–18 / 19 / 20 / 21 |
| `showWorkspace`: `denied` guard true / false | 23 / 14–18, 22 |
| `showWorkspace`: `author`, `validated`, `canEdit`, `btnValidate` enablement | 14 (author, none), 15 (author, draft), 16 (author, validated), 17 (reviewer, draft), 22 (non-author, none & validated) |
| `showWorkspace` / `showImages`: `study != null` vs. `study == null` | 14–17 / 18, 25 |
| `onSavePressed`: image checkbox checked vs. unchecked | 24 (2 checked, 1 unchecked), 25 (unchecked) |
| `onSaveDraft` succeeds / validation (1 & 2 errors) / denied / unexpected | 24, 25 / 26, 27 / 28 / 29 |
| `onValidateReport`: `confirm` declined / accepted | 31 / 32–37 |
| `onValidateReport` succeeds / validation / denied / unexpected | 32 / 33 / 34 / 35 |
| `onAddAddendum` succeeds / validation / denied / unexpected | 38 / 39 / 40 / 41 |
| `reload`: `executionId != null` vs. `null`; succeeds / validation or runtime failure / denied | 24, 38 vs. 32; 24, 32, 38 / 30, 36 / 37 |
| `showErrors` / `showInformation`: `!denied` true vs. false | 19, 24 / 23 |
| `IU_Welcome`: `onDiagnosticReports != null && hasPermission(WRITE_REPORTS)` | 43 / 44, 45, 46 |

**Condition/decision and MC/DC.**
- For `IU_Welcome` (`onDiagnosticReports != null && hasPermission(WRITE_REPORTS)`): 43 vs. 44 holds callback non-null
  and flips permission; 43 vs. 45 holds permission granted and flips callback.
- For `btnValidate` (`!author && report != null && !validated`): 17 vs. 15 flips `author` (with `DRAFT`); 17 vs. 22
  (null report) flips `report != null`; 17 vs. 22 (`VALIDATED`) flips `validated`.
- For `canEdit` (`author && !validated`): 15 vs. 17 flips `author` (with `!validated`); 15 vs. 16 flips `validated`
  (with `author`).
- For `btnAddendum` (`author && validated`): 16 vs. 15 flips `validated`; 16 vs. 22 (`VALIDATED`) flips `author`.

## 4. Test cases

A rejected service call is an attempt without saving, validating or adding an addendum. Assertions compare source text
and ignore visual decoration such as the warning glyph. The fake does not validate domain rules (those have their own
server tests in `UC09-server-test-design.md`). Screen assertions check service arguments, call sequence, confirmation
prompts and visible Swing state.

| ID | Action | Input and precondition | Expected result | Source | JUnit method |
|---|---|---|---|---|---|
| TC09C-09 | Opening / Load | Create panel on EDT; fake returns 3 own executions (`E1` none, `E2` `DRAFT`, `E3` `VALIDATED`) and 1 review draft (`REP-0009` by `p2`) | Calls both list operations for `p1`. Header `Diagnostic Reports`, tabs `My procedures` (Alt+M) and `Reports to validate` (Alt+R) with design columns (read-only), rows formatted `dd/MM/yyyy HH:mm` and states `—`, `Draft`, `Validated`. Workspace empty and disabled; `Back` enabled; all labels and mnemonics match the plan. | V194–196, U, Plan Q4/Q6/Behaviour | `opensAndLoadsBothListsWithColumnsAndMnemonics` |
| TC09C-10 | Load | Both service list methods return empty lists | Both tables have 0 rows. Shows `You have no performed procedures to report.` and `There are no reports waiting for validation.`. Workspace empty and disabled. | V194, Plan Behaviour | `showsEmptyMessagesWhenBothListsAreEmpty` |
| TC09C-11 | Load | `getMyReportableExecutions` throws `AccessDeniedException` | `getReportsToValidate` not called. Lists and workspace empty and disabled; `Back` enabled. Shows `Access denied: you do not have permission to write diagnostic reports.`. | V200, U, Plan Behaviour | `showsAccessDeniedOnInitialLoad` |
| TC09C-12 | Load | `getMyReportableExecutions` succeeds; `getReportsToValidate` throws `AccessDeniedException` | Both lists and workspace cleared and disabled; `Back` enabled. Shows denial message. | V200, U, Plan Behaviour | `showsAccessDeniedWhenReportsToValidateLoadDenied` |
| TC09C-13 | Load | `getMyReportableExecutions` throws `IllegalStateException("Offline")` | Lists and workspace empty and disabled. Shows `The reports could not be read: Offline`. | Plan Q5, Behaviour | `showsUnexpectedErrorOnLoadData` |
| TC09C-14 | Open | Select `E1` (own, no report, study with 3 images) in `My procedures` | Calls `openReport(p1, "E1")`. Shows 3 unchecked, enabled image checkboxes; `Findings` and `Impression` blank, enabled and editable; `Addenda` enabled and empty; `New addendum` disabled; `Save draft` enabled; `Validate report` and `Add addendum` disabled. | V196–197, U, Plan Q6/Behaviour | `opensOwnExecutionWithoutReportInAuthorMode` |
| TC09C-15 | Open | Select `E2` (own `DRAFT`, `A2-IMG-1` and `A2-IMG-3` linked) in `My procedures` | Shows draft `Findings` and `Impression` editable; `A2-IMG-1` and `A2-IMG-3` checked, `A2-IMG-2` unchecked, all enabled; `Save draft` enabled; `Validate report`, `New addendum` and `Add addendum` disabled. | V196–197, U, Plan Q6/Behaviour | `opensOwnDraftInAuthorModeWithLinkedImages` |
| TC09C-16 | Open | Select `E3` (own `VALIDATED`, 2 addenda) in `My procedures` | Shows `Findings` and `Impression` read-only and image checkboxes disabled; `Addenda` lists both formatted as `ADD-0001 - p1 - dd/MM/yyyy HH:mm: text`; `New addendum` and `Add addendum` enabled; `Save draft` and `Validate report` disabled. | V196–197, U, Plan Q4/Q6/Behaviour | `opensOwnValidatedReportInAddendumMode` |
| TC09C-17 | Open | Select a row in `My procedures`, then select `REP-0009` (`E5`, `p2`'s `DRAFT`) in `Reports to validate` | Clears `My procedures` selection and calls `openReport(p1, "E5")`. Shows `Findings`, `Impression` and images read-only/disabled; `New addendum`, `Save draft` and `Add addendum` disabled; only `Validate report` and `Back` enabled. | V197, U, Plan Q6/Behaviour, D65 | `opensOtherPhysiciansDraftFromReportsTabInReviewMode` |
| TC09C-18 | Open | `openReport` returns own `DRAFT` with `study == null` and linked `["A2-IMG-1", "A2-IMG-2"]` | Shows `The images of this study could not be loaded from RIS/PACS.`. Shows only the 2 linked images checked and enabled so they can be unchecked; `Findings`, `Impression` and `Save draft` remain editable/enabled. | V200, Plan Q8, C7 rule R4 | `opensReportWhenRisPacsUnavailableShowingLinkedImages` |
| TC09C-19 | Open | Start with an open edited draft; select another row whose `openReport` throws `ValidationException` | Clears and disables workspace; shows the validation error. | Plan Behaviour, U | `showsValidationErrorOnOpenReportAndClearsWorkspace` |
| TC09C-20 | Open | `openReport` throws `AccessDeniedException` | Clears and disables lists and workspace; `Back` enabled; shows denial message. | V200, U, Plan Behaviour | `showsAccessDeniedOnOpenReport` |
| TC09C-21 | Open | `openReport` throws `IllegalStateException("Offline")` | Workspace empty and disabled; shows `The report could not be opened: Offline`. | Plan Q5, Behaviour | `showsUnexpectedErrorOnOpenReport` |
| TC09C-22 | Workspace | Call `showWorkspace` directly with a non-author execution (`p2`) having (a) no report and (b) a `VALIDATED` report | In both cases `Save draft`, `Validate report`, `New addendum` and `Add addendum` are disabled. | V197, U, Plan Q6 | `disablesValidateWhenNonAuthorWorkspaceHasNoDraft` |
| TC09C-23 | Denied guard | After `showAccessDenied()`, invoke `showWorkspace`, `showErrors` and `showConfirmation` | Workspace stays empty and disabled, lists disabled, `Back` enabled, denial message unchanged. | V200, Plan Behaviour | `ignoresShowWorkspaceAndStatusAfterAccessDenied` |
| TC09C-24 | Save draft | Open `E1`, check `A1-IMG-1` and `A1-IMG-3`, type `"  Normal chest  "` and `"  No acute findings  "`, click `Save draft` | No confirmation prompt. Calls `saveDraft(p1, "E1", "Normal chest", "No acute findings", ["A1-IMG-1", "A1-IMG-3"])`, reloads both lists, re-opens `E1` and shows `Report REP-0001 saved as draft.`. | V199, U, Plan Q7/Q9/Behaviour, #198 | `savesDraftWithSelectedImagesTrimmingSpacesAndReloads` |
| TC09C-25 | Save draft | Open `E2` with `study == null` and linked `["A2-IMG-1"]`, uncheck `A2-IMG-1`, click `Save draft` | Calls `saveDraft` with empty `imageReferences` (`[]`), reloads both lists, re-opens `E2` and shows draft saved confirmation. | V199, Plan Q7/Q8 | `savesDraftWithoutImagesWhenRisPacsUnavailable` |
| TC09C-26 | Save draft | Edit draft on `E1`; `saveDraft` throws `ValidationException("The findings are required")` | Shows `The findings are required`, no reload, keeps typed text and enabled `Save draft`. | Plan Q7/Behaviour, C7 rule R5, #198 | `keepsTypedDraftOnSingleValidationError` |
| TC09C-27 | Save draft | Edit draft on `E1`; `saveDraft` throws `ValidationException(["The findings are required", "The impression is required"])` | Shows `The findings are required; The impression is required`, no reload, keeps typed text. | Plan Q7, Plan Q10, confirmed by Design in #265, C7 rule R5, #198 | `joinsMultipleValidationErrorsWithSemicolonAndPreservesDraft` |
| TC09C-28 | Save draft | `saveDraft` throws `AccessDeniedException` | Clears and disables lists and workspace, `Back` enabled, shows denial message; no reload. | V200, U, Plan Behaviour | `showsAccessDeniedOnSaveDraft` |
| TC09C-29 | Save draft | `saveDraft` throws `IllegalStateException("Offline")` | Shows `The report could not be saved: Offline`; no reload. | Plan Q5, Behaviour | `showsUnexpectedErrorOnSaveDraft` |
| TC09C-30 | Reload | `saveDraft` succeeds; post-save `openReport` throws `ValidationException` | `saveDraft` and reload called; workspace empty and disabled; shows `Action completed, but the lists could not be refreshed.`. | V200, Plan Behaviour | `reportsReloadFailureAfterSaveDraft` |
| TC09C-31 | Validate | Open `REP-0009` in review mode; decline confirmation; click `Validate report` | Asks exact question `Validate report REP-0009? A validated report cannot be edited.`. No `validateReport` or reload call; workspace stays open with `Validate report` enabled. | V198, U, Plan Q11/Behaviour, D64 | `decliningValidationLeavesReportOpenAndMakesNoServiceCall` |
| TC09C-32 | Validate | Open `REP-0009` in review mode; accept confirmation; click `Validate report` | Asks exact question, calls `validateReport(p1, "REP-0009")`, reloads both lists without re-opening report, empties and disables workspace, shows `Report REP-0009 validated.`. | V198–199, U, Plan Q7/Behaviour, #198 | `validatesReportAfterConfirmationClosesWorkspaceAndReloads` |
| TC09C-33 | Validate | Accept confirmation; `validateReport` throws `ValidationException("The report REP-0009 is already validated")` | Shows error, no reload, keeps review workspace open. | Plan Q7/Behaviour, C7 rule R7 | `keepsWorkspaceOnValidationErrorDuringValidate` |
| TC09C-34 | Validate | Accept confirmation; `validateReport` throws `AccessDeniedException` | Clears and disables lists and workspace, `Back` enabled, shows denial message; no reload. | V200, U, Plan Behaviour | `showsAccessDeniedOnValidateReport` |
| TC09C-35 | Validate | Accept confirmation; `validateReport` throws `IllegalStateException("Offline")` | Shows `The report could not be validated: Offline`; no reload. | Plan Q5, Behaviour | `showsUnexpectedErrorOnValidateReport` |
| TC09C-36 | Reload | `validateReport` succeeds; post-validation `getMyReportableExecutions` throws `IllegalStateException("Offline")` | `validateReport` and reload called; lists and workspace empty; shows `Action completed, but the lists could not be refreshed.`. | V200, Plan Behaviour | `reportsUnexpectedReloadFailureAfterValidateReport` |
| TC09C-37 | Reload | `validateReport` succeeds; post-validation `getMyReportableExecutions` throws `AccessDeniedException` | `validateReport` and reload called; lists and workspace cleared and all inputs disabled except `Back`. Combined message left to §5 Q1. | V200, U, Plan Behaviour | `disablesInputsWhenReloadAfterValidateIsDenied` |
| TC09C-38 | Addendum | Open own `VALIDATED` `E3` (`REP-0003`), type `"  Follow-up in 3 months  "`, click `Add addendum` | No confirmation prompt. Calls `addAddendum(p1, "REP-0003", "Follow-up in 3 months")`, reloads both lists, re-opens `E3` with new addendum shown and `New addendum` cleared, shows `Addendum ADD-0002 added to report REP-0003.`. | V199, U, Plan Q4/Q7/Q9/Behaviour, #198 | `addsAddendumTrimmingSpacesAndReloadsReport` |
| TC09C-39 | Addendum | Open `E3`, type text in `New addendum`; `addAddendum` throws `ValidationException("The addendum text is required")` | Shows error, no reload, keeps typed addendum text and enabled `Add addendum`. | Plan Q7/Behaviour, C7 rule R8, #198 | `keepsAddendumTextOnValidationError` |
| TC09C-40 | Addendum | `addAddendum` throws `AccessDeniedException` | Clears and disables lists and workspace, `Back` enabled, shows denial message; no reload. | V200, U, Plan Behaviour | `showsAccessDeniedOnAddAddendum` |
| TC09C-41 | Addendum | `addAddendum` throws `IllegalStateException("Offline")` | Shows `The addendum could not be added: Offline`; no reload. | Plan Q5, Behaviour | `showsUnexpectedErrorOnAddAddendum` |
| TC09C-42 | Back | Deny initial load, then click `Back` | Invokes `onBack` once with no extra service calls or confirmation prompts. | V200, U, Plan Behaviour | `runsBackCallbackAfterAccessDenied` |
| TC09C-43 | Welcome | `WRITE_REPORTS` granted (with `RECORD_EXECUTIONS` and `USE_PATIENT_PORTAL`), callback non-null | `Diagnostic reports` (Alt+G) appears after `Record execution` and before `My appointments` and `Log out`. Clicking invokes callback once. | Plan Q3, Plan `IU_Welcome`, W, D57 | `showsDiagnosticReportsAndInvokesCallback` |
| TC09C-44 | Welcome | Callback non-null, `WRITE_REPORTS` absent (`RECORD_EXECUTIONS` only) | `Diagnostic reports` button is absent; callback not invoked. | Plan Q3, W, D57 | `hidesDiagnosticReportsWithoutPermission` |
| TC09C-45 | Welcome | `WRITE_REPORTS` granted, `onDiagnosticReports` is `null` | `Diagnostic reports` button is absent. | Plan `IU_Welcome`, W | `hidesDiagnosticReportsWithoutCallback` |
| TC09C-46 | Welcome | `WRITE_REPORTS` granted, previous 15-argument constructor | `Diagnostic reports` button is absent; `Log out` remains usable. | Plan `IU_Welcome`, W | `keepsPreviousWelcomeConstructorWorking` |

## 5. Not covered / Not defined

- **Q1 (Design).** Which message takes precedence when `AccessDeniedException` is thrown during the post-action reload
  after a successful save, validation or addendum? V200 defines both `"Action completed, but the lists could not be
  refreshed."` and `"Access denied: you do not have permission to write diagnostic reports."`. `TC09C-37` verifies the
  completed validation, reload attempt and disabled controls without asserting which message wins.
  Current behaviour (David, 29/11), not asserted until Design confirms it: if the reload is denied, the denial message
  replaces the confirmation message, both lists and the workspace are emptied and everything is disabled except `Back`,
  while the write remains completed.
- **Q2 (Design).** Plan answers **Q3–Q9** (Welcome button label/mnemonic/window title, date and addendum formats,
  unexpected error prefixes, loading both lists on open and author/review mode rule, post-action state, RIS/PACS
  unavailable linked-images handling, and trimming of findings/impression/addendum) were filled in by Implementation
  (David, 29/11) and are pending Design confirmation in the pull request. Note in particular that Plan Q9 trims
  findings, impression and addendum on the client; `DiagnosticReportService` does not trim; confirmed by Design (P4,
  Q11 of `doc/plans/UC09-server.md`, #266).
- **Q3 (Design).** When `saveDraft` or `addAddendum` succeeds while RIS/PACS is unavailable (`study == null`), should
  the RIS/PACS warning be shown alongside the confirmation message or be replaced by it? Neither V199–200 nor Plan
  Q7–Q8 specifies the combination.
  Current behaviour (David, 29/11), not asserted until Design confirms it: `showConfirmation` runs after
  `showWorkspace`, so the confirmation message replaces `"The images of this study could not be loaded from RIS/PACS."`.
- **Q4 (Design).** When `getReportsToValidate` throws an unexpected `RuntimeException` after `getMyReportableExecutions`
  has already populated `My procedures`, should `My procedures` be cleared or retained? Plan Q5 defines only the error
  prefix.
  Current behaviour (David, 29/11), not asserted until Design confirms it: `loadData()` catches `RuntimeException`,
  clears both lists and displays `"The reports could not be read: " + message`.
- **Q5 (Design).** After an unexpected `RuntimeException` in `onSaveDraft`, `onValidateReport` or `onAddAddendum`,
  should the workspace keep what was written/opened as it does on `ValidationException`? Plan Q7 states that errors
  keep what was written without explicitly confirming unexpected failures in review mode.
  Current behaviour (David, 29/11), not asserted until Design confirms it: on an unexpected `RuntimeException` in any
  of the three write actions, the workspace is not cleared and retains its content and enabled state.
- **Q6 (Design).** What should happen if the public method `onAddAddendum(reportId, text)` is invoked directly when no
  workspace is open (`currentWorkspace == null`)? Neither the design nor the plan specifies this path.
  Current behaviour (David, 29/11), not asserted until Design confirms it: `executionId` is `null`, so `reload`
  refreshes both lists, keeps the workspace closed and displays the addendum confirmation.
- **Graphical integration, planned.** Log in as `mgarcia`, open `Diagnostic reports` from `Welcome`, verify the window
  title `"Radiodiagnostics System - Diagnostic reports"` (Plan Q3, M), write and save a draft, grant `PHYSICIAN` to a
  second account in `Manage roles` to validate the report through the real confirmation dialog, return as `mgarcia` to
  add an addendum, and verify `Back` returns to `Welcome`
  ([manual verification in the plan](../../plans/UC09-client.md#verification)). Automated tests exercise the panels and
  their callbacks headless on the EDT without constructing `Main`'s frame.
