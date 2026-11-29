# Test design · UC09 – Server (C7 v1.1.0) · #199 – Write, edit and review diagnostic reports

Designed by Testing (Adam Gouram) following lesson T.04 (Testing Management) and D-034. The cases exercise the six
operations of `DiagnosticReportService` through `IDiagnosticReportService` and the UC09 classes in `common`. Planned
JUnit 6 test classes: `DiagnosticReportServiceTest` under
`server/c7-reports/src/test/java/es/uclm/esi/iso2/server/reports/service/` and common domain tests under
`common/src/test/java/es/uclm/esi/iso2/common/reports/domain/`.

**Sources.** [#193 §§6, 9, 10](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/193),
[#197](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/197) and
[#199](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/199) establish the requirements.
**R1–R8** refer to the eight numbered rules under
[UC09 – DiagnosticReportService](../../plans/C7-design.md#uc09--diagnosticreportservice), including the shared
validation rule immediately above them. **Plan Q2, Q3, Q6, Q7, Q8, Q9** refer to the answers recorded in
[UC09 server plan](../../plans/UC09-server.md#questions-and-answers) (David Calzado Olmo and Denis Ionescu, 29/11/2026;
Q9 implemented in commit `a602fca`) and the handoff
comment on [#199](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/199). **D57–D67** refer to
[AN-C7](../../analysis/AN-C7-DECISIONS.md). **Common** refers to
[C7-common.puml, lines 38–99](../../design/common/C7-common.puml#L38-L99), **Server** to
[C7-server-design.puml, lines 48–55, 77–107, 131–152, 181–206](../../design/C7-server-design.puml#L48-L55), and **Seq**
to the message numbers in [the UC09 sequence](../../analysis/UC09-diagnostic-reports-sequence.puml). C7 design Q2, Q3,
Q5, Q6 and Q8 give the concrete contract, assignment rule (`execution.physician == requester`), reviewer list, simulated
RIS/PACS study lookup and `WRITE_REPORTS` permission.

**Fixtures.** Reset the execution, report and addendum repositories and the audit recorder per case. Use an injected
clock fixed at `2026-11-29T10:15:30Z` in UTC, giving `NOW = 2026-11-29T10:15:30` (R5, R7, R8). Use synthetic fixtures:
`p1`, `p2` and `p3` have `WRITE_REPORTS`; `staff` has `RECORD_EXECUTIONS` only. Unless specified, `E1` is a performed
execution of `p1` (`appointmentId = A1`, `patientId = P1`, `testTypeId = T1`, `executedAt = 2026-11-29T08:00:00`), `E2`
is a performed execution of `p1` (`A2`, `P2`, `T2`, `09:00:00`), `E3` is a performed execution of `p1` (`A3`, `P1`,
`T1`, `10:00:00`), `E4` is an unperformed execution of `p1` (`performed = false`), and `E5` is a performed execution of
`p2`. Patients `P1` (`"Patient One"`), `P2` (`"Patient Two"`) and test types `T1` (`"CT Chest"`), `T2` (`"MRI Brain"`)
are returned by C3 and C2 doubles. When RIS/PACS is active, `getStudy(requester, A1)` returns `S1 = ImagingStudy("A1",
"SIMULATED", 2026-11-29, ["A1-IMG-1", "A1-IMG-2", "A1-IMG-3"])`.

## 1. Parameters and testing values

### `DiagnosticReportService`

| Method | Parameter | Equivalence classes | Testing values (Limit Val./Conjeture) |
|---|---|---|---|
| All 6 operations | `requester` / permission | Granted (`WRITE_REPORTS`) / denied | `p1`, `p2` / `staff` (Conjeture: `RECORD_EXECUTIONS` alone without `WRITE_REPORTS`; paired with invalid input to check precedence) |
| `getMyReportableExecutions` | Stored executions (physician, `performed`, `executedAt`, `patientId`, report) | Own performed (0, 1, multiple; duplicate patients; with no report, `DRAFT`, `VALIDATED`) / own not performed / other physician's | 0 executions (Limit Val.), 3 own performed (`E1` oldest, `E2` middle, `E3` newest; `P1` repeated) + own unperformed `E4` + `p2`'s `E5` |
| `getMyReportableExecutions` | C3 `getPatient` / C2 `getTestType` lookup | Found / throws `ValidationException` | Existing `P1`, `T1` / missing patient or test type (Conjeture: turned into `IllegalStateException`, Plan Q3) |
| `openReport` | `executionId` | Existing / unknown / blank | `E1`, `E4` / `"EXE-9999"` / `null`, `""` (Limit Val.) |
| `openReport` | Execution `performed` & access mode (`authorMode`, `reviewMode`) | Performed + author (no report, `DRAFT`, `VALIDATED` with addenda) / performed + reviewer (`DRAFT` of another author) / performed + unauthorized (no report, `VALIDATED` of another author, `DRAFT` whose author equals requester on another physician's execution) / not performed | `p1` on `E1` (none, `DRAFT`, `VALIDATED` + 2 addenda), `p2` on `E1` with `p1`'s `DRAFT`, `p2` on `E1` (none, `VALIDATED`, synthetic `DRAFT` authored by `p2`), `p1`/`p2` on `E4` |
| `openReport` | RIS/PACS `getStudy` | Active (returns `ImagingStudy`) / unavailable (`ValidationException`) | `S1` / `ValidationException("RIS/PACS is not available")` (Conjeture: workspace opens with `study = null`) |
| `saveDraft` | `executionId` | Existing / unknown / blank | `E1`, `E2`, `E4` / `"EXE-9999"` / `null`, `""` (Limit Val.; paired with invalid fields to check stop-early, Plan Q7) |
| `saveDraft` | Execution `performed`, physician & existing report status | Performed + own + (no report / `DRAFT`) / not performed / other physician / existing `VALIDATED` | `E1` (`p1`, none or `DRAFT`), `E4` (`performed = false`), `E1` (`p2`), `E1` (`p1`, `VALIDATED`) |
| `saveDraft` | `findings` | Valid (1..4000 chars) / blank / too long (>4000 chars) | `"Normal chest"`, `4000×f` (Limit Val.) / `null`, `""` (Limit Val.) / `4001×f` (Limit Val.) |
| `saveDraft` | `impression` | Valid (1..4000 chars) / blank / too long (>4000 chars) | `"No acute findings"`, `4000×i` (Limit Val.) / `null`, `""` (Limit Val.) / `4001×i` (Limit Val.) |
| `saveDraft` | `imageReferences` & RIS/PACS | `null` / empty / non-empty all in study / non-empty with unknown image / non-empty with RIS/PACS unavailable | `null`, `[]` (Limit Val., `getStudy` not called even if RIS/PACS down), `["A1-IMG-1", "A1-IMG-2"]`, `["A1-IMG-1", "OTHER-IMG-9"]`, `["A1-IMG-1"]` with `getStudy` failing |
| `saveDraft` | Generated / preserved fields | First draft / second draft / update of existing draft | `REP-0001` / `REP-0002` (Limit Val.) / update `REP-0001` preserving `reportId`, `author`, `createdAt` (Plan Q8) |
| `getReportsToValidate` | Stored reports (status, author, `createdAt`) | `DRAFT` of another author (0, multiple) / own `DRAFT` / `VALIDATED` | 0 eligible (Limit Val.), `REP-0002` (later) + `REP-0001` (earlier) of `p1` + `REP-0003` (`p2` own draft) + `REP-0004` (`VALIDATED`) |
| `getReportsToValidate` | C3 `getPatient` / C2 `getTestType` lookup | Found / throws `ValidationException` | Existing `P1`, `T1` / missing patient or test type (Conjeture: `IllegalStateException`, Plan Q3) |
| `validateReport` | `reportId` | Existing / unknown / blank | `REP-0001` / `"REP-9999"` / `null`, `""` (Limit Val.) |
| `validateReport` | Report status & author | `DRAFT` of another author / already `VALIDATED` / own `DRAFT` / own already `VALIDATED` | `p2` on `p1`'s `DRAFT`, `p2` on `VALIDATED`, `p1` on own `DRAFT`, `p1` on own `VALIDATED` (Conjeture: combined error) |
| `addAddendum` | `reportId` | Existing / unknown / blank | `REP-0001` / `"REP-9999"` / `null`, `""` (Limit Val.; paired with blank text to check stop-early, Plan Q7) |
| `addAddendum` | Report status & execution physician | `VALIDATED` + own execution / `DRAFT` / other physician's execution / `DRAFT` + other physician | `p1` on `VALIDATED` `REP-0001`, `p1` on `DRAFT`, `p2` on `VALIDATED`, `p2` on `DRAFT` |
| `addAddendum` | `text` | Valid (1..2000 chars) / blank / too long (>2000 chars) | `"Follow-up CT recommended"`, `2000×a` (Limit Val.) / `null`, `""` (Limit Val.) / `2001×a` (Limit Val.) |
| `addAddendum` | Generated ID | First / second addendum | `ADD-0001` / `ADD-0002` (Limit Val.) |

### Common classes of UC09

| Method | Parameter | Equivalence classes | Testing values (Limit Val./Conjeture) |
|---|---|---|---|
| `ReportStatus.values()` | — | Enum constants | `DRAFT`, `VALIDATED` |
| `DiagnosticReport(...)` | 11 fields (`imageReferences` non-null / `null`) | Non-null image list / `null` image list | All 11 fields with `["A1-IMG-1"]` (Conjeture: mutating caller list afterwards) / `imageReferences = null` (Limit Val.) |
| `DiagnosticReport.validated(validator, validatedAt)` | `validator`, `validatedAt` on a `DRAFT` | Valid validator & timestamp | `("p2", 2026-11-29T10:15:30)` on `DRAFT`; verify immutability of original instance |
| `Addendum(...)` | 5 fields | All fields supplied | `("ADD-0001", "REP-0001", "p1", NOW, "Follow-up CT recommended")` |
| `ReportableExecutionView(...)` | `execution`, `patientName`, `testTypeName`, `report` | `report` present / `report` `null` | `(E1, "Patient One", "CT Chest", R1)` / `(E1, "Patient One", "CT Chest", null)` (Limit Val.) |
| `ReportWorkspaceView(...)` | `execution`, `study`, `report`, `addenda` | All present (`addenda` non-null) / nullable fields `null` (`study`, `report`, `addenda` `null`) | `(E1, S1, R1, [ADD-0001])` / `(E1, null, null, null)` (Limit Val.) |

## 2. Combination of values

- **Pairwise, operation × permission:** 6 × 2 = 12 combinations (`TC09S-01/03`, `06/11`, `19/24`, `38/40`, `43/44`,
  `50/52`). Each denial pairs `staff` with invalid/null arguments to verify permission precedence over input validation
  (R1, D57, D58, Seq 3a/11a/19a/29a/35/42a).
- **Each use, list operations (`getMyReportableExecutions`, `getReportsToValidate`):** one mixed repository fixture per
  operation exercises filtering, sorting, report/status variants and distinct patient IDs; empty lists and C3/C2
  `ValidationException` → `IllegalStateException` conversions (Plan Q3) are exercised separately.
- **Each use, `openReport`:** author mode (no report, draft, validated with addenda), review mode (another physician's
  draft), RIS/PACS failure (`study = null`), each rejection class isolated, plus a combined rejection (`not performed` +
  `not assigned`).
- **Each use, `saveDraft`:** creation (`REP-0001`, `REP-0002`), draft update preserving identity/author/creation date
  (Plan Q8), `null`/empty/valid/invalid/RIS-down images, length boundaries (`4000` vs `4001`) for findings and
  impression, stop-early on blank/unknown `executionId` (Plan Q7), multi-error aggregation across non-image checks, and
  skipping `getStudy` when any earlier check fails (Plan Q9, `TC09S-60`–`TC09S-62`).
- **Each use, `validateReport` and `addAddendum`:** valid transitions, boundaries (`2000` vs `2001`), stop-early on
  blank/unknown `reportId` (Plan Q7), every isolated rejection, and combined multi-error rejections (`TC09S-49`,
  `TC09S-59`).
- **Totals:** 62 service cases (`TC09S-01` to `TC09S-62`: 5 reportable executions, 13 open report, 22 save draft, 5
  reports to validate, 7 validate report, 10 add addendum) and 8 common-domain cases (`TC09C-01` to `TC09C-08`). Blank
  inputs cover both `null` and `""` (7 cases with two blank inputs each → 69 service input combinations).

## 3. Coverage (white box planned from the design)

These are coverage targets for the planned JUnit cases on `DiagnosticReportService`.

**Decision coverage.** T = true, F = false. All IDs below have the prefix `TC09S-`.

| Decision | T | F |
|---|---|---|
| Permission granted (`WRITE_REPORTS`), per operation | 01, 06, 19, 38, 43, 50 | 03, 11, 24, 40, 44, 52 |
| `getMyReportableExecutions`: `execution.isPerformed()` | 01 | 01, 02 |
| `getMyReportableExecutions`: `row` catches `ValidationException` (C3 / C2) | 04, 05 | 01 |
| `findExecution`: `executionId` blank (`openReport` / `saveDraft`) | 12 / 25 | 06 / 19 |
| `findExecution`: `execution == null` (`openReport` / `saveDraft`) | 13 / 26 | 06 / 19 |
| `performedErrors`: `!execution.isPerformed()` (`openReport` / `saveDraft`) | 14, 18 / 27, 36 | 06 / 19 |
| `openReport`: `!authorMode && !reviewMode` | 15, 16, 17, 18 | 06, 09 |
| `openReport`: `report == null` (addenda list) | 06 | 07, 08 |
| `loadStudy`: `getStudy` throws `ValidationException` (`openReport` / `saveDraft`) | 10 / 34 | 06 / 21 |
| `saveDraft`: `imageReferences == null` | 20 | 19, 21 |
| `saveDraft`: `!Objects.equals(execution.getPhysician(), requester)` | 28, 36, 60 | 19 |
| `saveDraft`: `existing != null && existing.getStatus() == VALIDATED` | 29, 37, 62 | 19, 22 |
| `saveDraft`: `findings` blank / `findings.length() > 4000` | 30, 61 / 31 | 19 / 23 |
| `saveDraft`: `impression` blank / `impression.length() > 4000` | 32 / 33 | 19 / 23 |
| `saveDraft`: `throwIfAny(errors)` before image check (Plan Q9) | 27, 36, 60, 61, 62 | 19, 21, 34, 35 |
| `imageErrors`: `images.isEmpty()` | 19, 20 | 21, 34, 35 |
| `imageErrors`: `study == null` | 34 | 21, 35 |
| `imageErrors`: image not in study | 35 | 21 |
| `saveDraft`: `throwIfAny(imageErrors)` after pre-checks pass (Plan Q9) | 34, 35 | 19, 20, 21 |
| `saveDraft`: `existing == null` (new draft vs update) | 19, 20 | 22 |
| `getReportsToValidate`: `!Objects.equals(report.getAuthor(), requester)` | 38 | 38, 39 |
| `getReportsToValidate`: `row` catches `ValidationException` (C3 / C2) | 41, 42 | 38 |
| `findReport`: `reportId` blank (`validateReport` / `addAddendum`) | 45 / 53 | 43 / 50 |
| `findReport`: `report == null` (`validateReport` / `addAddendum`) | 46 / 54 | 43 / 50 |
| `validateReport`: `report.getStatus() == VALIDATED` | 47, 49 | 43, 48 |
| `validateReport`: `Objects.equals(report.getAuthor(), requester)` | 48, 49 | 43, 47 |
| `addAddendum`: `report.getStatus() == DRAFT` | 55, 59 | 50, 56 |
| `addAddendum`: `!Objects.equals(execution.getPhysician(), requester)` | 56, 59 | 50, 55 |
| `addAddendum`: `text` blank / `text.length() > 2000` | 57, 59 / 58 | 50 / 51 |
| `throwIfAny`: `!errors.isEmpty()` (`openReport` / `saveDraft` / `validateReport` / `addAddendum`) | 14, 18 / 27, 36 / 47, 49 / 55, 59 | 06 / 19 / 43 / 50 |

**Condition/decision and MC/DC.** Each row holds the other conditions fixed to show independent effect.

| Compound rule | Conditions | Cases showing independent effects |
|---|---|---|
| `openReport`: `reviewMode` | `C1: report != null` AND `C2: status == DRAFT` AND `C3: author != requester` | `09` vs `15` (`C1`), `09` vs `16` (`C2`), `09` vs `17` (`C3`) |
| `openReport`: access denied | `C1: !authorMode` AND `C2: !reviewMode` | `15` vs `06` (`C1`: author flips outcome), `15` vs `09` (`C2`: review flips outcome) |
| `saveDraft`: already validated | `C1: existing != null` AND `C2: existing.status == VALIDATED` | `29` vs `19` (`C1`: no report vs validated), `29` vs `22` (`C2`: draft vs validated) |
| `saveDraft`: image check invokes `getStudy` (Plan Q9) | `C1: pre-image checks pass` AND `C2: !images.isEmpty()` | `21` vs `60, 61, 62` (`C1`: pre-image rejection skips `getStudy`), `21` vs `19, 20` (`C2`: empty/null images skips `getStudy`) |
| `blank(text)` | `C1: text == null` OR `C2: text.isBlank()` | `12/25/30/32/45/53/57` (`null` vs valid for `C1`; `""` vs valid for `C2`) |

*(Note: in `imageErrors`, `image == null || !study.getImageReferences().contains(image)` has a `null`-element branch whose
expected message is not specified by Design; see section 5.)*

## 4. Test cases

`Deny` means `AccessDeniedException(staff)` (`getRequester() = staff`, message `"Access denied to staff"` from
[AccessDeniedException](../../../common/src/main/java/es/uclm/esi/iso2/common/access/contracts/AccessDeniedException.java)),
no return, no repository write, and C7 registers `(staff, ACCESS_DENIED, WRITE_REPORTS)` before throwing (R1, D58).
`VE` means one `ValidationException` whose `getErrors()` contains exactly the listed messages, with no order asserted
for multiple messages (Plan Q7). A `VE` produces no return, no report or addendum write, and no C7 audit event.
`SavedDraft(id, execId, patId, author, createdAt, findings, impression, images)` means the returned `DiagnosticReport`
and `reports.findById(id)` / `reports.findByExecution(execId)` match all fields with `status = DRAFT`,
`validator = null`, `validatedAt = null`, and C7 audits `(requester, REPORT_SAVED, REPORT:<id>)`. `n×x` denotes a
string of exactly `n` repetitions of `x`.

| ID | Operation | Inputs and precondition | Expected result and postcondition | Source | Planned JUnit method |
|---|---|---|---|---|---|
| TC09S-01 | `getMyReportableExecutions` | `p1`. Own performed `E1` (`08:00`, `P1`, `T1`, no report), `E2` (`09:00`, `P2`, `T2`, `R2` DRAFT), `E3` (`10:00`, `P1`, `T1`, `R3` VALIDATED); own unperformed `E4`; `p2`'s performed `E5` | Returns `[E3, E2, E1]` newest-first with full patient names, test type names and reports (`R3`, `R2`, `null`); excludes `E4` and `E5`. Audits `(p1, REPORTS_ACCESSED, PATIENTS:P1,P2)` (distinct patient ids in the order of the returned list, joined by `,`). No write | R1, R2, Plan Q9, D57, D58, D62, Common, Seq 3–8 | `returnsOwnPerformedExecutionsNewestFirst` |
| TC09S-02 | `getMyReportableExecutions` | `p1`. Only unperformed `E4` and `p2`'s `E5` in repository | Returns empty list. Audits `(p1, REPORTS_ACCESSED, PATIENTS:)` (see section 5). No write | R1, R2, D58, Common | `returnsEmptyReportableExecutionsList` |
| TC09S-03 | `getMyReportableExecutions` | `staff` | Deny | R1, D57, D58, #199, Seq 3a | `deniesReportableExecutionsWithoutPermission` |
| TC09S-04 | `getMyReportableExecutions` | `p1`. Own performed `E1`; C3 `getPatient(p1, P1)` throws `ValidationException` | Throws `IllegalStateException` wrapping the `ValidationException`. No C7 audit or write | Plan Q3, #199 comment | `wrapsMissingPatientInReportableExecutions` |
| TC09S-05 | `getMyReportableExecutions` | `p1`. Own performed `E1`; C2 `getTestType(p1, T1)` throws `ValidationException` | Throws `IllegalStateException` wrapping the `ValidationException`. No C7 audit or write | Plan Q3, #199 comment | `wrapsMissingTestTypeInReportableExecutions` |
| TC09S-06 | `openReport` | `p1`, `E1` (own performed, no report); RIS/PACS returns `S1` | Returns `ReportWorkspaceView(E1, S1, null, [])`. Calls `getStudy(p1, A1)`. No C7 audit or write | R1, R3, R4, D67, Common, Seq 10–16 | `opensOwnExecutionWithoutReport` |
| TC09S-07 | `openReport` | `p1`, `E1` (own performed, `R1` DRAFT); RIS/PACS returns `S1` | Returns `ReportWorkspaceView(E1, S1, R1, [])`. No C7 audit or write | R4, D64, Common, Seq 10–16 | `opensOwnExecutionWithDraft` |
| TC09S-08 | `openReport` | `p1`, `E1` (own performed, `R1` VALIDATED, addenda `ADD-0001` then `ADD-0002`); RIS/PACS returns `S1` | Returns `ReportWorkspaceView(E1, S1, R1, [ADD-0001, ADD-0002])` (oldest first). No C7 audit or write | R4, D66, Common | `opensOwnValidatedReportWithAddenda` |
| TC09S-09 | `openReport` | `p2`, `E1` (`p1`'s performed execution with `R1` DRAFT authored by `p1`); RIS/PACS returns `S1` | Returns `ReportWorkspaceView(E1, S1, R1, [])` (review mode). Calls `getStudy(p2, A1)`. No C7 audit or write | R4, D65, C7 design Q5, Server N6 | `opensOtherPhysiciansDraftInReviewMode` |
| TC09S-10 | `openReport` | `p1`, `E1` (own performed, no report); `getStudy` throws `ValidationException("RIS/PACS is not available")` | Returns `ReportWorkspaceView(E1, null, null, [])` without throwing. No C7 audit or write | R4, D67, Common | `opensWorkspaceWithNullStudyWhenRisPacsUnavailable` |
| TC09S-11 | `openReport` | `staff`, `null` executionId | Deny | R1, D57, D58, #199, Seq 11a | `deniesOpenReportBeforeValidation` |
| TC09S-12 | `openReport` | `p1`, executionId `null` or `""` | VE: `"The procedure is required"`. `getStudy` not called | R3, R4, Plan Q7 | `requiresExecutionIdToOpenReport` |
| TC09S-13 | `openReport` | `p1`, executionId `"EXE-9999"` (not in repository) | VE: `"There is no procedure execution with the id EXE-9999"`. `getStudy` not called | R3, R4, Plan Q7 | `rejectsUnknownExecutionOnOpenReport` |
| TC09S-14 | `openReport` | `p1`, own unperformed `E4` | VE: `"The procedure E4 was not performed, so it cannot have a report"`. `getStudy` not called | R3, R4, D62, #199 | `rejectsUnperformedExecutionOnOpenReport` |
| TC09S-15 | `openReport` | `p2`, `p1`'s performed `E1` with no report | VE: `"The patient of procedure E1 is not assigned to you"`. `getStudy` not called | R3, R4, C7 design Q3, #199 | `rejectsUnassignedExecutionWithoutReportOnOpen` |
| TC09S-16 | `openReport` | `p2`, `p1`'s performed `E1` with `R1` VALIDATED (authored by `p1`) | VE: `"The patient of procedure E1 is not assigned to you"`. `getStudy` not called | R4, D65, Server N6 | `rejectsOtherPhysiciansValidatedReportOnOpen` |
| TC09S-17 | `openReport` | `p2`, `p1`'s performed `E1` with a synthetic `DRAFT` report whose `author` is `p2` | VE: `"The patient of procedure E1 is not assigned to you"`. `getStudy` not called | R4, Server N6 | `rejectsOwnDraftOnOtherPhysiciansExecutionOnOpen` |
| TC09S-18 | `openReport` | `p2`, `p1`'s unperformed `E4` with no report | One VE: `"The procedure E4 was not performed, so it cannot have a report"` and `"The patient of procedure E4 is not assigned to you"`. `getStudy` not called | Shared rule, R3, R4, Plan Q7 | `collectsUnperformedAndUnassignedErrorsOnOpen` |
| TC09S-19 | `saveDraft` | `p1`, `E1`, `"Normal chest"`, `"No acute findings"`, `[]`; RIS/PACS unavailable | `SavedDraft(REP-0001, E1, P1, p1, NOW, "Normal chest", "No acute findings", [])`. `getStudy` not called | R1, R5, D58, D64, #199, Seq 18–26 | `createsFirstDraftWithoutImages` |
| TC09S-20 | `saveDraft` | `p1`, `E2`, `"Clear"`, `"Normal"`, `null`; `REP-0001` already stored for `E1` | `SavedDraft(REP-0002, E2, P2, p1, NOW, "Clear", "Normal", [])`. `getStudy` not called. `REP-0001` retained | R5, D64, #199 | `createsSecondDraftWithNullImages` |
| TC09S-21 | `saveDraft` | `p1`, `E1`, `"Normal chest"`, `"No acute findings"`, `["A1-IMG-1", "A1-IMG-2"]`; RIS/PACS returns `S1` | Calls `getStudy(p1, A1)`. `SavedDraft(REP-0001, E1, P1, p1, NOW, "Normal chest", "No acute findings", ["A1-IMG-1", "A1-IMG-2"])` | R5, D67, #199, Seq 23–26 | `createsDraftWithValidStudyImages` |
| TC09S-22 | `saveDraft` | `p1`, `E1` already has `DRAFT` `REP-0001` (authored by `p1` at `T0 = 2026-11-28T09:00:00`); save `"Updated findings"`, `"Updated impression"`, `["A1-IMG-3"]` at `NOW` | `SavedDraft(REP-0001, E1, P1, p1, T0, "Updated findings", "Updated impression", ["A1-IMG-3"])`. Preserves `reportId`, `author` and `createdAt`; replaces findings, impression and images; repository still has 1 report | R5, Plan Q8, D64, Seq 24–26 | `updatesExistingDraftPreservingIdentity` |
| TC09S-23 | `saveDraft` | `p1`, `E1`, `4000×f`, `4000×i`, `[]` | `SavedDraft(REP-0001, E1, P1, p1, NOW, 4000×f, 4000×i, [])` | R5 | `acceptsFindingsAndImpressionAtMaximumLength` |
| TC09S-24 | `saveDraft` | `staff`, `null`, `null`, `null`, `null` | Deny | R1, D57, D58, #199, Seq 19a | `deniesSaveDraftBeforeValidation` |
| TC09S-25 | `saveDraft` | `p1`, executionId `null` or `""`, `""`, `""`, `[]` | VE with single message `"The procedure is required"` (stops early). Nothing stored, no audit | R3, R5, Plan Q7 | `requiresExecutionIdToSaveDraft` |
| TC09S-26 | `saveDraft` | `p1`, `"EXE-9999"`, `""`, `""`, `[]` | VE with single message `"There is no procedure execution with the id EXE-9999"` (stops early). Nothing stored, no audit | R3, R5, Plan Q7 | `rejectsUnknownExecutionOnSaveDraft` |
| TC09S-27 | `saveDraft` | `p1`, own unperformed `E4`, `"Findings"`, `"Impression"`, `[]` | VE: `"The procedure E4 was not performed, so it cannot have a report"`. Nothing stored, no audit | R3, R5, D62, #199, Seq 26a | `rejectsUnperformedExecutionOnSaveDraft` |
| TC09S-28 | `saveDraft` | `p2`, `p1`'s performed `E1`, `"Findings"`, `"Impression"`, `[]` | VE: `"The patient of procedure E1 is not assigned to you"`. Nothing stored, no audit | R3, R5, C7 design Q3, #199, Seq 26a | `rejectsUnassignedPatientOnSaveDraft` |
| TC09S-29 | `saveDraft` | `p1`, own `E1` with `VALIDATED` `REP-0001`, `"New"`, `"New"`, `[]` | VE: `"The report is validated and cannot be edited; add an addendum instead"`. `REP-0001` unchanged, no audit | R5, D64, #199, Seq 26b | `rejectsEditingValidatedReport` |
| TC09S-30 | `saveDraft` | `p1`, `E1`, findings `null` or `""`, `"Impression"`, `[]` | VE: `"The findings are required"`. Nothing stored, no audit | R5, #199, Seq 26c | `requiresFindingsToSaveDraft` |
| TC09S-31 | `saveDraft` | `p1`, `E1`, `4001×f`, `"Impression"`, `[]` | VE: `"The findings must be at most 4000 characters"`. Nothing stored, no audit | R5 | `rejectsLongFindings` |
| TC09S-32 | `saveDraft` | `p1`, `E1`, `"Findings"`, impression `null` or `""`, `[]` | VE: `"The impression is required"`. Nothing stored, no audit | R5, #199, Seq 26c | `requiresImpressionToSaveDraft` |
| TC09S-33 | `saveDraft` | `p1`, `E1`, `"Findings"`, `4001×i`, `[]` | VE: `"The impression must be at most 4000 characters"`. Nothing stored, no audit | R5 | `rejectsLongImpression` |
| TC09S-34 | `saveDraft` | `p1`, `E1`, `"Findings"`, `"Impression"`, `["A1-IMG-1"]`; `getStudy` throws `ValidationException` | VE: `"The images could not be checked because RIS/PACS is not available; save the draft without images or try again later"`. Nothing stored, no audit | R5, D67 | `rejectsImagesWhenRisPacsUnavailable` |
| TC09S-35 | `saveDraft` | `p1`, `E1`, `"Findings"`, `"Impression"`, `["A1-IMG-1", "OTHER-IMG-9"]`; RIS/PACS returns `S1` | VE: `"The image OTHER-IMG-9 does not belong to the study of this procedure"`. Nothing stored, no audit | R5, D67 | `rejectsImageNotBelongingToStudy` |
| TC09S-36 | `saveDraft` | `p2`, `p1`'s unperformed `E4`, `""`, `4001×i`, `[]` | One VE: `"The procedure E4 was not performed, so it cannot have a report"`, `"The patient of procedure E4 is not assigned to you"`, `"The findings are required"` and `"The impression must be at most 4000 characters"`. Nothing stored, no audit | Shared rule, R3, R5, Plan Q7 | `collectsExecutionAssignmentAndFieldErrorsOnSaveDraft` |
| TC09S-37 | `saveDraft` | `p1`, own `E1` with `VALIDATED` `REP-0001`, `""`, `""`, `[]` | One VE: `"The report is validated and cannot be edited; add an addendum instead"`, `"The findings are required"` and `"The impression is required"`. `REP-0001` unchanged, no audit | Shared rule, R5, Plan Q7 | `collectsValidatedAndMissingFieldErrorsOnSaveDraft` |
| TC09S-38 | `getReportsToValidate` | `p2`. Repository has `REP-0002` (DRAFT by `p1`, `09:00`), `REP-0001` (DRAFT by `p1`, `08:00`), `REP-0003` (DRAFT by `p2`, `07:00`), `REP-0004` (VALIDATED, `p1`/`p3`, `06:00`) | Returns `[REP-0001, REP-0002]` oldest-first, each with execution, patient full name, test type name and report; excludes own draft and validated report. Audits `(p2, REPORTS_ACCESSED, REPORTS:REP-0001,REP-0002)`. No write | R1, R6, D58, D65, C7 design Q5, Seq 29–32 | `returnsOtherPhysiciansDraftsOldestFirst` |
| TC09S-39 | `getReportsToValidate` | `p2`. Repository has only `p2`'s own draft and a validated report | Returns empty list. Audits `(p2, REPORTS_ACCESSED, REPORTS:)` (see section 5). No write | R1, R6, D58, D65 | `returnsEmptyReportsToValidateList` |
| TC09S-40 | `getReportsToValidate` | `staff` | Deny | R1, D57, D58, #199, Seq 29a | `deniesReportsToValidateWithoutPermission` |
| TC09S-41 | `getReportsToValidate` | `p2`. `REP-0001` (DRAFT by `p1`); C3 `getPatient` throws `ValidationException` | Throws `IllegalStateException` wrapping the `ValidationException`. No C7 audit or write | Plan Q3, #199 comment | `wrapsMissingPatientInReportsToValidate` |
| TC09S-42 | `getReportsToValidate` | `p2`. `REP-0001` (DRAFT by `p1`); C2 `getTestType` throws `ValidationException` | Throws `IllegalStateException` wrapping the `ValidationException`. No C7 audit or write | Plan Q3, #199 comment | `wrapsMissingTestTypeInReportsToValidate` |
| TC09S-43 | `validateReport` | `p2`, `REP-0001` (`DRAFT` authored by `p1`) | Returns and persists `DiagnosticReport` with `status = VALIDATED`, `validator = p2`, `validatedAt = NOW`, preserving all other 8 fields. Audits `(p2, REPORT_VALIDATED, REPORT:REP-0001)` | R1, R7, D58, D64, D65, #199, Seq 34–39 | `validatesOtherPhysiciansDraft` |
| TC09S-44 | `validateReport` | `staff`, `null` reportId | Deny | R1, D57, D58, #199, Seq 35 | `deniesValidateReportBeforeValidation` |
| TC09S-45 | `validateReport` | `p2`, reportId `null` or `""` | VE: `"The report is required"`. No write, no audit | R7, Plan Q7 | `requiresReportIdToValidate` |
| TC09S-46 | `validateReport` | `p2`, `"REP-9999"` (not in repository) | VE: `"There is no report with the id REP-9999"`. No write, no audit | R7, Plan Q7 | `rejectsUnknownReportOnValidate` |
| TC09S-47 | `validateReport` | `p2`, `REP-0001` already `VALIDATED` (authored by `p1`, validated by `p3`) | VE: `"The report REP-0001 is already validated"`. `REP-0001` unchanged (keeps `p3` and original `validatedAt`), no audit | R7, D64, #199, Seq 39b | `rejectsAlreadyValidatedReport` |
| TC09S-48 | `validateReport` | `p1`, own `DRAFT` `REP-0001` | VE: `"You cannot validate your own report; another physician must review it"`. `REP-0001` stays `DRAFT`, no audit | R7, D65, #199, Seq 39a | `rejectsValidatingOwnReport` |
| TC09S-49 | `validateReport` | `p1`, own already-`VALIDATED` `REP-0001` | One VE: `"The report REP-0001 is already validated"` and `"You cannot validate your own report; another physician must review it"`. `REP-0001` unchanged, no audit | Shared rule, R7, Plan Q7 | `collectsAlreadyValidatedAndOwnReportErrors` |
| TC09S-50 | `addAddendum` | `p1`, `REP-0001` (`VALIDATED`, execution `E1` of `p1`), `"Follow-up CT recommended"` | Returns and persists `Addendum(ADD-0001, REP-0001, p1, NOW, "Follow-up CT recommended")`. Audits `(p1, ADDENDUM_ADDED, REPORT:REP-0001)`. `REP-0001` unchanged | R1, R8, D58, D66, #199, Seq 41–48 | `addsFirstAddendumToValidatedReport` |
| TC09S-51 | `addAddendum` | `p1`, `REP-0001` (`VALIDATED`, `ADD-0001` already exists), `2000×a` | Returns and persists `Addendum(ADD-0002, REP-0001, p1, NOW, 2000×a)`. Retains `ADD-0001`. Audits `(p1, ADDENDUM_ADDED, REPORT:REP-0001)`. `REP-0001` unchanged | R8, D66 | `addsSecondAddendumAtMaximumLength` |
| TC09S-52 | `addAddendum` | `staff`, `null`, `null` | Deny | R1, D57, D58, #199, Seq 42a | `deniesAddAddendumBeforeValidation` |
| TC09S-53 | `addAddendum` | `p1`, reportId `null` or `""`, `""` | VE with single message `"The report is required"` (stops early). No write, no audit | R7, R8, Plan Q7 | `requiresReportIdToAddAddendum` |
| TC09S-54 | `addAddendum` | `p1`, `"REP-9999"`, `""` | VE with single message `"There is no report with the id REP-9999"` (stops early). No write, no audit | R7, R8, Plan Q7 | `rejectsUnknownReportOnAddAddendum` |
| TC09S-55 | `addAddendum` | `p1`, own `DRAFT` `REP-0001`, `"Note"` | VE: `"The report is still a draft; edit the draft instead"`. No addendum stored, no audit | R8, D66, #199, Seq 48a | `rejectsAddendumOnDraftReport` |
| TC09S-56 | `addAddendum` | `p2`, `VALIDATED` `REP-0001` (execution `E1` belongs to `p1`), `"Note"` | VE: `"The patient of report REP-0001 is not assigned to you"`. No addendum stored, no audit | R8, D66, C7 design Q3, #199, Seq 48b | `rejectsAddendumByUnassignedPhysician` |
| TC09S-57 | `addAddendum` | `p1`, own `VALIDATED` `REP-0001`, text `null` or `""` | VE: `"The addendum text is required"`. No addendum stored, no audit | R8, #199, Seq 48c | `requiresAddendumText` |
| TC09S-58 | `addAddendum` | `p1`, own `VALIDATED` `REP-0001`, `2001×a` | VE: `"The addendum must be at most 2000 characters"`. No addendum stored, no audit | R8 | `rejectsLongAddendumText` |
| TC09S-59 | `addAddendum` | `p2`, `DRAFT` `REP-0001` (execution `E1` belongs to `p1`), `""` | One VE: `"The report is still a draft; edit the draft instead"`, `"The patient of report REP-0001 is not assigned to you"` and `"The addendum text is required"`. No addendum stored, no audit | Shared rule, R8, Plan Q7 | `collectsDraftUnassignedAndBlankTextErrorsOnAddendum` |
| TC09S-60 | `saveDraft` | `p2`, `p1`'s performed `E1`, `"Normal chest"`, `"No acute findings"`, `["A1-IMG-1"]` | VE with only `"The patient of procedure E1 is not assigned to you"`; `getStudy` NOT called (no `STUDY_ACCESSED`); nothing stored, no audit | Plan Q9, R3, R5, D58 | `skipsGetStudyWhenUnassignedOnSaveDraft` |
| TC09S-61 | `saveDraft` | `p1`, `E1`, `""`, `"No acute findings"`, `["OTHER-IMG-9"]` | VE with only `"The findings are required"` (image errors are not reported when another check fails); `getStudy` NOT called; nothing stored, no audit | Plan Q9, R5, D58 | `skipsGetStudyWhenFindingsInvalidOnSaveDraft` |
| TC09S-62 | `saveDraft` | `p1`, own `E1` with `VALIDATED` `REP-0001`, `"New findings"`, `"New impression"`, `["A1-IMG-1"]` | VE with only `"The report is validated and cannot be edited; add an addendum instead"`; `getStudy` NOT called; `REP-0001` unchanged, no audit | Plan Q9, R5, D58 | `skipsGetStudyWhenReportAlreadyValidatedOnSaveDraft` |

### Common classes of UC09

The DTOs hold data; the service enforces the domain rules in R1–R8. `IDiagnosticReportService` declares the six
operations and exceptions, exercised by `TC09S-01` to `TC09S-62`.

| ID | Class and input | Expected result and postcondition | Source | Planned JUnit method |
|---|---|---|---|---|
| TC09C-01 | `ReportStatus.values()` | Contains exactly `DRAFT` and `VALIDATED` | [C7 common UML, lines 38–43](../../design/common/C7-common.puml#L38-L43), [C7 design, line 109](../../plans/C7-design.md#L109), D64 | `definesDraftAndValidatedStatuses` |
| TC09C-02 | Construct `DiagnosticReport` with all 11 fields (`DRAFT`, `imageReferences = ["A1-IMG-1"]`, `validator = null`, `validatedAt = null`) | Getters expose all 11 fields; no public mutator methods | [C7 common UML, lines 45–60](../../design/common/C7-common.puml#L45-L60), [C7 design, line 110](../../plans/C7-design.md#L110), D64 | `exposesDiagnosticReportFieldsAndHasNoMutators` |
| TC09C-03 | Construct `DiagnosticReport` with `imageReferences = null` | `getImageReferences()` returns `null`; other getters expose their values | [C7 common UML, lines 45–60](../../design/common/C7-common.puml#L45-L60), `DiagnosticReport` Javadoc | `keepsNullImageReferencesInDiagnosticReport` |
| TC09C-04 | Call `validated("p2", NOW)` on a `DRAFT` `DiagnosticReport` | Returns a new `DiagnosticReport` with `status = VALIDATED`, `validator = "p2"`, `validatedAt = NOW` and all other 8 fields preserved; the original `DRAFT` instance stays unchanged (`DRAFT`, `null`, `null`) | [C7 common UML, line 58](../../design/common/C7-common.puml#L58), [C7 design, line 110](../../plans/C7-design.md#L110), D64 | `returnsValidatedCopyWithoutChangingOriginal` |
| TC09C-05 | Construct `Addendum` with all 5 fields | Getters expose all 5 fields; no public mutator methods | [C7 common UML, lines 62–70](../../design/common/C7-common.puml#L62-L70), [C7 design, line 111](../../plans/C7-design.md#L111), D66 | `exposesAddendumFieldsAndHasNoMutators` |
| TC09C-06 | Construct `ReportableExecutionView` with a report and with `report = null` | Getters expose `execution`, `patientName`, `testTypeName` and `report` (both present and `null`) | [C7 common UML, lines 72–79](../../design/common/C7-common.puml#L72-L79), [C7 design, line 112](../../plans/C7-design.md#L112) | `exposesReportableExecutionViewWithAndWithoutReport` |
| TC09C-07 | Construct `ReportWorkspaceView` with `execution`, `study`, `report` and `[ADD-0001]` | Getters expose all 4 fields | [C7 common UML, lines 81–88](../../design/common/C7-common.puml#L81-L88), [C7 design, line 113](../../plans/C7-design.md#L113) | `exposesReportWorkspaceViewFields` |
| TC09C-08 | Construct `ReportWorkspaceView` with `study = null`, `report = null`, `addenda = null` | Getters expose `execution` and `null` for `study`, `report` and `addenda` | [C7 common UML, lines 81–88](../../design/common/C7-common.puml#L81-L88), [C7 design, line 113](../../plans/C7-design.md#L113), `ReportWorkspaceView` Javadoc | `allowsNullStudyReportAndAddendaInWorkspaceView` |

## 5. Not covered / Not defined

The following points are not fixed by `doc/plans/C7-design.md`, `doc/plans/UC09-server.md` or `#197`/`#199`. None of
their current behaviours are asserted in the test cases above until Design confirms them.

- **P3. Error message ordering in multi-error `ValidationException`.** Current behaviour (David, 29/11), not asserted
  until Design confirms it: errors are collected in check order (not performed → not assigned → validated → findings →
  impression → images in `saveDraft`; already validated → own report in `validateReport`; draft → not assigned → text in
  `addAddendum`). Multi-error cases assert exact membership without asserting list order.
- **P4. Text normalization (whitespace-only input and surrounding spaces).** Current behaviour (David, 29/11), not
  asserted until Design confirms it: spaces-only strings (`"   "`) count as blank (`String.isBlank()`), non-blank text
  keeps surrounding spaces, and the 4000 / 2000 length limits apply to the un-trimmed text. Blank cases assert `null`
  and `""`.
- **P5. `null` elements and duplicate entries in `imageReferences`.** Current behaviour (David, 29/11), not asserted
  until Design confirms it: a `null` element inside a non-null `imageReferences` list is rejected with
  `"The image null does not belong to the study of this procedure"`, duplicate invalid references produce duplicate
  error messages, and duplicate valid references are stored as supplied.
- **P6. Addenda ordering when pre-seeded out of chronological order.** Current behaviour (David, 29/11), not asserted
  until Design confirms it: `openReport` returns `addenda.findByReport(...)` in repository insertion order
  (`LinkedHashMap`), without sorting by `addedAt`. When addenda are created sequentially via `addAddendum`, insertion
  order matches oldest-first (`R4`).
- **P7. Timestamp ties in `getMyReportableExecutions` and `getReportsToValidate`.** Current behaviour (David, 29/11),
  not asserted until Design confirms it: sorting is stable and preserves repository insertion order when two executions
  share `executedAt` or two drafts share `createdAt`.
- **P8. Empty audit targets (`"PATIENTS:"` and `"REPORTS:"`).** Current behaviour (David, 29/11), not asserted until
  Design confirms it: when `getMyReportableExecutions` or `getReportsToValidate` returns an empty list,
  `REPORTS_ACCESSED` is still registered with `"PATIENTS:"` or `"REPORTS:"` respectively.
- **P9. ID counter edge cases (`REP-0001`, `ADD-0001`).** Current behaviour (David, 29/11), not asserted until Design
  confirms it: each counter is per service instance, starts at 0 and skips IDs already present in the repository; the
  four-digit format is a minimum width (`REP-10000` follows `REP-9999`).
- **P10. DTO defensive copies and constructor validation (`common`).** Current behaviour (David, 29/11), not asserted
  until Design confirms it: constructors accept any values without validation; `DiagnosticReport` copies non-null
  `imageReferences` with `List.copyOf` (keeping `null` as `null`), and `ReportWorkspaceView` copies non-null `addenda`
  with `List.copyOf` (keeping `null` as `null`).
