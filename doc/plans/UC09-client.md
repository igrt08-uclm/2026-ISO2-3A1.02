# Plan – UC09 – Client (#198)

| | |
|---|---|
| **Sub-issue** | #198 · branch `feature/UC09-client` |
| **Use case** | #197 · FR09 · C7 `1.1.0` |
| **Specification** | #197, #198, [AN-C7-DECISIONS.md](../analysis/AN-C7-DECISIONS.md) (D57, D64–D67) and [UC09-diagnostic-reports-sequence.puml](../analysis/UC09-diagnostic-reports-sequence.puml) |
| **Design** | [C7-client-design.puml](../design/C7-client-design.puml) (`IU_DiagnosticReports`, note N2) and [C7-design.md](C7-design.md) (*Presentation* and *User-facing texts & UI flows*) |
| **Plan approved by** | David Calzado Olmo, 29/11/2026 (steps 0 to 5) |

## Questions and answers

Answered by David Calzado Olmo, 29/11/2026. The answers to Q3 to Q10 cover what the design does not define; Design is
asked to confirm them in the pull request.

- **Q1 – Versions and `pom.xml` files?** **A:** `client-c7-reports` from `1.0.0` to `1.1.0-SNAPSHOT`; `client-c1-access` from `1.2.11` to `1.2.12-SNAPSHOT`. `pom.xml`, `client/c1-access/pom.xml` and `client/c7-reports/pom.xml` may be changed.
- **Q2 – Tests and coverage (D-033)?** **A:** The tests wait for the table of cases of Testing (rule 17); `TC09C-01` to `08` are already used in `common`, so the client continues from `TC09C-09`. Until then each step is checked with `mvn -B -ntp verify -Djacoco.skip=true`, and the pull request waits for the tests.
- **Q3 – How is the screen reached?** **A:** A button <em>Diagnostic reports</em> (Alt+G) in `IU_Welcome`, shown only with `WRITE_REPORTS`. Window title `Radiodiagnostics System - Diagnostic reports`.
- **Q4 – Formats?** **A:** Dates `dd/MM/yyyy HH:mm`; each addendum `ADD-0001 - mgarcia - dd/MM/yyyy HH:mm: text`.
- **Q5 – Unexpected failures?** **A:** `The reports could not be read: …`, `The report could not be opened: …`, `The report could not be saved: …`, `The report could not be validated: …` and `The addendum could not be added: …`, followed by the message of the exception.
- **Q6 – Navigation and mode?** **A:** Both lists are loaded when the screen opens; selecting a row opens its report; there is one <em>Back</em>. Author mode if the physician of the execution is the requester, review mode otherwise.
- **Q7 – After an action?** **A:** After saving or adding an addendum the report stays open and up to date; after validating it is closed. With errors the screen keeps what was written.
- **Q8 – RIS/PACS unavailable?** **A:** The screen shows `The images of this study could not be loaded from RIS/PACS.`, the report can be saved without images, and the images already linked are shown checked and can be unchecked.
- **Q9 – Spaces?** **A:** The screen trims findings, impression and addendum, as in UC10.
- **Q10 – Several errors?** **A:** Joined with `; `. Confirmed by Design (Denis Ionescu, 29/11/2026, comment on #265).
- **Q11 – Validation before the confirmation (#265)?** **A:** It does not apply: the only confirmation is <em>Validate report</em>, where the screen only has the report id.

## Files

| File | Action | What |
|---|---|---|
| `client/c7-reports/src/main/java/es/uclm/esi/iso2/client/reports/presentation/IU_DiagnosticReports.java` | create | screen of the design |
| `client/c7-reports/pom.xml`, `pom.xml` | change | `client-c7-reports` `1.1.0-SNAPSHOT` and its managed version |
| `client/c1-access/src/main/java/es/uclm/esi/iso2/client/access/presentation/IU_Welcome.java` | change | button <em>Diagnostic reports</em> |
| `client/c1-access/src/main/java/es/uclm/esi/iso2/client/Main.java` | change | shared execution repository, `DiagnosticReportService` and the screen |
| `client/c1-access/pom.xml`, `pom.xml` | change | `client-c1-access` `1.2.12-SNAPSHOT` (and its managed version, if there is one) |
| `client/c7-reports/src/test/java/…`, `client/c1-access/src/test/java/…` | create (step 4) | one method per case of the table of Testing |
| `doc/testing/test-cases/UC09-client-test-design.md`, `doc/testing/test-cases/README.md` | create, change (step 4) | design of those cases, as given by Testing |
| `doc/plans/C7-context.md` | change (step 5) | only the line of #198 |

## Behaviour of `IU_DiagnosticReports`

A `JPanel` with the constructor and the public methods of the design, in the style of `IU_RecordExecution`. It only
uses `IDiagnosticReportService`. It does not repeat the domain rules: it shows the errors of the server. The texts not
listed in the questions are copied from C7-design.md. Getters for the tests.

- **Layout:** title `Diagnostic Reports`; tabs `My procedures` and `Reports to validate` with the columns of the design; below, the workspace (`Study images` with check boxes, `Findings`, `Impression`, read-only `Addenda`, `New addendum`) and the buttons `Save draft`, `Validate report`, `Add addendum`, `Back`. The workspace is empty and disabled until a report is opened.
- **`loadData()`:** reads both lists; `showExecutions` and `showReportsToValidate`; an empty list shows its text of the design.
- **`onOpenReport(executionId)`:** `openReport` and `showWorkspace(workspace)`. If it fails, the workspace stays empty and disabled.
- **`showWorkspace(workspace)`:** enablement of the design. Author mode without report or with a draft: images, findings, impression and `Save draft`. Author mode with a validated report: only `New addendum` and `Add addendum`. Review mode: everything read-only, only `Validate report` (and `Back`).
- **`onSaveDraft(...)`:** no confirmation. On success: reload the lists, open the report again and `showConfirmation`.
- **`onValidateReport(reportId)`:** asks through `confirm`; if declined, nothing is sent. On success: reload the lists, empty the workspace and `showConfirmation`.
- **`onAddAddendum(reportId, text)`:** on success: reload the lists, open the report again (`New addendum` empty) and `showConfirmation`.
- **Reload failure after an action:** `Action completed, but the lists could not be refreshed.`
- **`showAccessDenied()`:** empties the lists and the workspace, disables every input and keeps <em>Back</em> enabled.
- **Mnemonics (Implementation):** My procedures M, Reports to validate R, Study images U, Findings F, Impression I, Addenda D, New addendum N, Save draft S, Validate report V, Add addendum A, Back K.

## `IU_Welcome` and `Main`

- `IU_Welcome`: a new constructor with `onDiagnosticReports`; the current one calls it with `null`, so no existing test changes. The button goes after <em>Record execution</em> and <em>Log out</em> moves one column (`COLUMNS` from 13 to 14).
- `Main`: one `InMemoryProcedureExecutionRepository`, given to `ProcedureExecutionService` (constructor with every dependency and `Clock.systemDefaultZone()`) and to `DiagnosticReportService` (Q2 of the server plan), with `patientService`, `systemParameterService`, `integrationManagementService`, `roleManagementService` and `auditService`. No change in the server and no new seed data.

## Steps

Tick each step with the hash of its commit. Steps 1 to 3 are checked with `mvn -B -ntp verify -Djacoco.skip=true` (Q2).

- [x] 0. Fast-forward the branch to `origin/develop` (one merge commit behind, same files) and commit this plan. (dae1825)
- [x] 1. `IU_DiagnosticReports`; `client-c7-reports` `1.1.0-SNAPSHOT`. (5601f28, 9aa07c7)
- [x] 2. `IU_Welcome`: <em>Diagnostic reports</em>. (00258ac)
- [x] 3. `Main`: shared repository, service and screen; version of `client-c1-access`. (d1de6c2)
- [x] 4. Tests and their design, from the table of cases of Testing; `mvn -B -ntp clean verify` with coverage. (729129f, d2aa8d9, by Testing)
- [ ] 5. Verification, line of #198 in `C7-context.md` and close of the plan.

## Verification

- [x] The screen has the operations and texts of the design and the button of the welcome screen; the interfaces match the contracts.
- [x] If a mandatory field is missing, the screen shows the error and nothing is saved (#198): TC09C-26, 27 and 39, with the rules of the server.
- [ ] Manual check: `mgarcia` writes and saves a report; a second physician (role given to another account in <em>Manage roles</em>) validates it; `mgarcia` adds an addendum.
- [x] `mvn -B -ntp clean verify` is green (29/11, at d2aa8d9). Lines / branches: `client-c7-reports` 99.6 % / 94.0 %, `client-c1-access` 81.8 % / 87.7 %. Also green merged with `develop` (13fdc75).
- [ ] Outside the agent: links in the wiki, human review of the code and review of the tests.

## Status

- **In progress:** step 5
- **Next step:** bring `develop` (`b7ef516`, after #271) into the branch. It conflicts in `client-c1-access/pom.xml`, `Main` and `IU_Welcome`; the resolution takes `client-c1-access` `1.2.14-SNAPSHOT` and adds a 16th callback after the one of UC04, so Testing has to add one `null` in TC09C-43 to 45 first (rule 17). Then the line of #198 in `C7-context.md`, the manual check of David and close the plan
- **Open questions:** Design is asked to confirm Q3 to Q9 and to answer Q1 and Q3 to Q6 of section 5 of the [test design](../testing/test-cases/UC09-client-test-design.md)
- **Last update:** 30/11/2026, David Calzado Olmo
