# Plan – UC09 – Server (#199)

| | |
|---|---|
| **Sub-issue** | #199 · branch `feature/UC09-server` |
| **Use case** | #197 · FR09 · C7 `1.1.0` |
| **Specification** | #197, #199, [AN-C7-DECISIONS.md](../analysis/AN-C7-DECISIONS.md) (D57, D58, D64–D67) and [UC09-diagnostic-reports-sequence.puml](../analysis/UC09-diagnostic-reports-sequence.puml) |
| **Design** | [C7-server-design.puml](../design/C7-server-design.puml), [common/C7-common.puml](../design/common/C7-common.puml), [C7-design.md](C7-design.md) (*UC09 – DiagnosticReportService*); contracts: section 6 of #193 as designed (Q6) |
| **Plan approved by** | David Calzado Olmo, 29/11/2026 (steps 1 to 5) |

## Questions and answers

- **Q1 – The branch was 2 commits behind `develop` with no commits of its own.** **A:** Fast-forward it to `develop` (`1c9c312`) (David Calzado Olmo, 29/11/2026).
- **Q2 – `DiagnosticReportService` reads the executions that UC10 stores, and `Main` builds the service of UC10 with a private repository.** **A:** Both constructors of `DiagnosticReportService` receive the `IProcedureExecutionRepository`; no default one is created for it. `Main` gives the same instance to both services in the client, #198 (David Calzado Olmo, 29/11/2026).
- **Q3 – `getMyReportableExecutions` and `getReportsToValidate` only declare `AccessDeniedException`, but `getPatient` and `getTestType` also throw `ValidationException`.** **A:** It is turned into an `IllegalStateException`: patients and test types are never deleted (D-022), so it can only be a programming error (David Calzado Olmo, 29/11/2026).
- **Q4 – Versions?** **A:** `common` from `1.14.0-SNAPSHOT` to `1.15.0-SNAPSHOT` (new contracts, D-036); `server-c7-reports` from `1.0.0-SNAPSHOT` to `1.1.0-SNAPSHOT`; the `pom.xml` files of the table below may be changed (David Calzado Olmo, 29/11/2026). Changed the same day: #264 (UC01 client) reached `develop` first with `1.15.0-SNAPSHOT`, so UC09 takes `common` `1.16.0-SNAPSHOT` (Meeting 10: the one merged later takes the next version) (David Calzado Olmo, 29/11/2026).
- **Q5 – Tests and coverage (D-033), with no test design of UC09 yet?** **A:** As in UC10: the tests go in this branch, with the table of cases of Testing (rule 17). Until it arrives, each step is checked with `mvn -B -ntp verify -Djacoco.skip=true`; the pull request waits for the tests (David Calzado Olmo, 29/11/2026).
- **Q6 – Section 6 of #193 names `createReport`, `updateReport`, `validateReport`, `getReport` and `getReportByPatient`; the approved design has six other operations. Which one?** **A:** The approved design (#225). The difference stays recorded here (David Calzado Olmo, 29/11/2026).
- **Q7 – Several errors in one call?** **A:** A blank id, or a report or execution that does not exist, stops with that single error; every other error that applies is returned in one `ValidationException` (David Calzado Olmo, 29/11/2026).
- **Q8 – What does `saveDraft` keep of an existing draft?** **A:** `reportId`, `author` and `createdAt`; `findings`, `impression` and `imageReferences` are replaced (David Calzado Olmo, 29/11/2026).
- **Q9 – When does `saveDraft` call `getStudy`?** **A:** Only after every other check passes (execution, assignment, validated report, findings and impression) and with `imageReferences` not empty: a rejected call must not read clinical data or leave a `STUDY_ACCESSED` event in C2 (D58). Image errors are therefore reported only when the rest is valid, an exception to Q7. The patient ids of the `PATIENTS:` target stay distinct, in the order of the list, joined by `,`, and tests may assert it (Denis Ionescu, Design, comment on #199, 29/11/2026). Change approved by David Calzado Olmo, 29/11/2026.
- **Q10 – Order of the addenda, ties of dates and numbering of the ids (P6, P7 and P9 of the test design)?** **A:** The current behaviour stays, decided by Implementation as internal behaviour: addenda and entries with the same date keep the order in which they were stored; each service counts the ids from 1, skips the stored ones and uses at least four digits (David Calzado Olmo, 29/11/2026, comment on #266).
- **Q11 – Order of errors, spaces, `null` and repeated images, empty audit targets and constructors of `common` (P3, P4, P5, P8 and P10 of the test design)?** **A:** The current behaviour is confirmed, with no code changes (Marcos, Design, team chat, 29/11/2026, recorded in a comment on #266).

## Files

Only the UC09 part of the design. The wiring in `Main` (module `client/c1-access`) belongs to the client, #198 (Q2).

| File | Action | What |
|---|---|---|
| `common/src/main/java/…/common/reports/domain/ReportStatus.java` | create | `DRAFT`, `VALIDATED` |
| `common/src/main/java/…/common/reports/domain/DiagnosticReport.java` | create | immutable entity with the 11 attributes of the design and `validated(validator, validatedAt)` |
| `common/src/main/java/…/common/reports/domain/Addendum.java` | create | immutable entity |
| `common/src/main/java/…/common/reports/domain/ReportableExecutionView.java` | create | execution, patient name, test type name and report |
| `common/src/main/java/…/common/reports/domain/ReportWorkspaceView.java` | create | execution, study, report and addenda |
| `common/src/main/java/…/common/reports/contracts/IDiagnosticReportService.java` | create | the six operations of the design |
| `common/pom.xml`, `pom.xml` | change | `common` `1.16.0-SNAPSHOT` (Q4) |
| `server/c7-reports/pom.xml`, `pom.xml` | change | `server-c7-reports` `1.1.0-SNAPSHOT` and its managed version |
| `server/c7-reports/src/main/java/…/server/reports/persistence/IDiagnosticReportRepository.java` | create | `findById`, `findByExecution`, `findByStatus`, `findAll`, `save` |
| `server/c7-reports/src/main/java/…/server/reports/persistence/InMemoryDiagnosticReportRepository.java` | create | `LinkedHashMap`, `findById` and `findByExecution` return `null` when there is none (D-030) |
| `server/c7-reports/src/main/java/…/server/reports/persistence/IAddendumRepository.java` | create | `findById`, `findByReport`, `findAll`, `save` |
| `server/c7-reports/src/main/java/…/server/reports/persistence/InMemoryAddendumRepository.java` | create | `LinkedHashMap`, `findById` returns `null` when there is none |
| `server/c7-reports/src/main/java/…/server/reports/service/DiagnosticReportService.java` | create | `Control_DiagnosticReports` |
| `server/c7-reports/src/test/java/…`, `common/src/test/java/…/reports/…` | create (step 4) | one method per case of the table of Testing |
| `doc/testing/test-cases/UC09-server-test-design.md`, `doc/testing/test-cases/README.md` | create, change (step 4) | design of those cases, as given by Testing |
| `doc/plans/C7-context.md` | change (step 5) | only the line of #199 |

## Behaviour of `DiagnosticReportService`

From C7-design.md, *UC09 – DiagnosticReportService*; the texts of the errors are copied from there.

- Constructors: one with every dependency (the three repositories and `Clock` included) and one with the in-memory report and addendum repositories and `Clock.systemDefaultZone()`, which still receives the execution repository (Q2).
- Every operation first checks `WRITE_REPORTS`; if missing, registers `ACCESS_DENIED` and throws `AccessDeniedException`.
- `getMyReportableExecutions`: performed executions of the requester, newest first, with patient name, test type name and report; registers `REPORTS_ACCESSED` with `PATIENTS:` and the distinct patient ids.
- `openReport`: execution checks; author mode (physician of the execution) or review mode (draft of another author), otherwise "not assigned". Returns report, addenda (oldest first) and study; the study is `null` if `getStudy` throws `ValidationException`.
- `saveDraft`: execution checks, assignment, validated report, findings and impression (required, at most 4000 characters) and images (Q7). `getStudy` is only called with images and when every other check passes (Q9). Creates `REP-0001`… or updates the draft (Q8); registers `REPORT_SAVED`.
- `getReportsToValidate`: drafts of other authors, oldest first; registers `REPORTS_ACCESSED` with `REPORTS:` and the report ids.
- `validateReport`: report checks, not already validated and not the own report; saves the validated copy and registers `REPORT_VALIDATED`.
- `addAddendum`: report checks, not a draft, requester is the physician of the execution, text required (at most 2000 characters). Saves `ADD-0001`… and registers `ADDENDUM_ADDED`; the report does not change.
- Nothing is stored when there is any error.

## Steps

Tick each step with the hash of its commit. Steps 1 to 3 are checked with `mvn -B -ntp verify -Djacoco.skip=true` (Q5).

- [x] 1. `common`: `ReportStatus`, `DiagnosticReport`, `Addendum`, the two views, `IDiagnosticReportService`; `common` `1.15.0-SNAPSHOT`. (798d3ac) Raised to `1.16.0-SNAPSHOT` after merging `develop` (Q4).
- [x] 2. `server`: report and addendum repositories; `server-c7-reports` `1.1.0-SNAPSHOT`. (8439888)
- [x] 3. `server`: `DiagnosticReportService`. (b6bb4d1)
- [x] 4. Tests and their design, from the table of cases of Testing; `mvn -B -ntp clean verify` with coverage. (4c61b25, fac262f, by Adam Gouram, Testing)
- [x] 5. Verification, line of #199 in `C7-context.md` and close of the plan.

## Verification

- [x] A report is only created for an executed procedure of a patient assigned to the physician (TC09S-27, 28 and 36).
- [x] A report is validated by a physician who is not its author; a validated report is never edited, only completed with addenda (TC09S-29, 43, 48, 50, 55 and 62).
- [x] Every report action is registered in the audit log (UC19): saved, validated, addendum, lists and denied access (TC09S-01, 03, 19, 38, 43 and 50). `openReport` registers nothing in C7, as designed; C2 registers `STUDY_ACCESSED` when the study is read.
- [x] Interfaces match the contracts of the approved design (Q6): the six operations of `IDiagnosticReportService` are those of `common/C7-common.puml`.
- [x] `mvn -B -ntp clean verify` is green on 29/11/2026 (`fac262f`): `DiagnosticReportServiceTest` 62 tests; `server-c7-reports` 98.6 % of lines and 98.1 % of branches; `common` 90.3 % and 86.4 %.
- [ ] Outside the agent: links in the wiki, human review of the code and review of the tests.

## Status

- **In progress:** nothing
- **Next step:** pull request to `develop` when the member asks, and review by another member
- **Open questions:** none (P3 to P10 of the test design are answered in Q10 and Q11)
- **Coverage:** met in every module; the only branch of `DiagnosticReportService` not covered is the `null` image (P5)
- **Last update:** 29/11/2026, David Calzado Olmo
