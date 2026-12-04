# Plan – Patch of C7 1.1.2 (#351)

| | |
|---|---|
| **Issue** | #351 (patch of C7 *Execution and reports* needed by UC08 and, later, UC02 and UC21) · assigned to David on 04/12/2026 · branch `feature/C7-patch-1.1.2` (from `develop`) |
| **Use case** | none: it is a PATCH of C7 (D-014, D-032). It adds no use case |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner. `server-c7-reports` `1.1.2`; `common` raises MINOR because a contract is added |
| **Specification** | #351, #72 (UC08); `doc/analysis/AN-C4-DECISIONS.md` D83, D85, D86 |
| **Design** | contract proposed by Design (Marcos) in a comment of #351 on 04/12/2026, from `doc/plans/C4-design-it9.md` (PR #362). Owner of C7 to approve (D-036) |
| **Plan approved by** | David, 04/12/2026 |

## Decisions already taken
- Contract of Design (#351, Marcos, 04/12/2026), kept as written: a new read-only interface `IExecutionStatusReadService`
  in `common.reports.contracts`, implemented in `server-c7-reports` with the existing
  `IProcedureExecutionRepository.findByAppointment` and `IDiagnosticReportRepository.findByExecution`:
  `Optional<ReportStatus> getReportStatusByAppointment(String requester, String appointmentId)
  throws AccessDeniedException, ValidationException`.
  - It needs an active user with `ORDER_PROCEDURES`; a denial is registered as `ACCESS_DENIED` with the target
    `"ORDER_PROCEDURES"`.
  - A `null` or blank `appointmentId` gives `ValidationException`.
  - It returns `Optional.of(report.getStatus())` when the execution and its report both exist, and empty otherwise.
- The reads of UC02 (the validated reports, without content) and UC21 (counts of executions and validated reports) are
  left by Design to Denis, "in this same patch".
- Tests: Adam writes and adapts the tests (D-034, rule 17). Nobody in this plan writes, edits or deletes a test. The
  build with tests can be red until Adam finishes, so the pull request is not opened before.
- Both repository methods already exist, so the repositories do not change.
- The patch of C7 #337 (patient read service) also changes `server-c7-reports`. They touch different classes.

## Questions and answers
- **Q1 – Which class implements it?** **A (proposed):** `DiagnosticReportService` implements both
  `IDiagnosticReportService` and `IExecutionStatusReadService`. It already holds `reports`, `executions`,
  `roleManagementService` and `auditRecorder` and the constant `ACCESS_DENIED`, so its constructors do not change.
  Its class Javadoc says "every operation needs `WRITE_REPORTS`": it is updated for the new read.
- **Q2 – Audit.** The design only says that a denial is registered. **A (proposed, as in #350, confirmed by Marcos on 04/12/2026; was: to be confirmed by
  Design):** a success registers nothing, because the caller (UC08 in C4) registers its own event
  (`OWN_ORDERS_ACCESSED`).
- **Q3 – Order of the checks.** **A (proposed):** (1) permission, with the denial registered; (2) `appointmentId` null
  or blank gives `ValidationException` with the single error `"The appointment is required"`; (3) the reads. The
  permission goes first, as in the other reads of C5 and C7.
- **Q4 – Ownership.** The contract does not check that the appointment belongs to an order of the requester: any user
  with `ORDER_PROCEDURES` can ask the status of any appointment. **A:** UC08 in C4 reads only the appointments of the
  own orders before it calls this (AN-C4 D85, D86; `doc/plans/C4-design-it9.md`), and the answer is only a state
  (draft or validated), with no patient data. **Marcos (#351, 04/12/2026): add the check as
  defence in depth.** The service returns empty if `requester` is not `execution.getPhysician()` (step 6). This
  works because UC10 only lets the physician of the appointment, who is the one that ordered it (D44), record the
  execution (`ProcedureExecutionService`); if that rule changes, this check has to be reviewed.
- **Q5 – Execution without a report, or a report of a procedure not performed.** **A:** an execution with no report
  gives empty; a report gives its state. The `performed = false` case follows the same rule: if there is a report
  its state is given (AN-C4 D83 shows it as *executed*).
- **Q6 – Reads of Denis (UC02, UC21).** **Open, for Denis:** their signatures are not defined. **A (proposed):** this
  plan implements the read above; the ones of Denis are a later step of this branch if they arrive before the pull
  request, or a later patch of C7.
- **Q7 – Versions (rule 9).** **A (proposed, to be confirmed by the Coordinator):** `server-c7-reports` `1.1.0` →
  `1.1.2-SNAPSHOT` (the title of #351 says v1.1.2; #337 uses `1.1.1-SNAPSHOT`); `common` goes one MINOR over the
  version on `develop` when this patch is merged, so its number depends on the merge order with #337, #346, #350 and
  the other patches (D-036).
- **Q8 – `agents/`.** **A:** not changed here: rule 23 says `agents/*.md` are updated afterwards in one `docs/` pull
  request.

## Files
| File | Action | What | Step |
|---|---|---|---|
| `common/src/main/java/es/uclm/esi/iso2/common/reports/contracts/IExecutionStatusReadService.java` | create | the interface with its Javadoc | 1 |
| `server/c7-reports/src/main/java/es/uclm/esi/iso2/server/reports/service/DiagnosticReportService.java` | change | `implements` the interface; `getReportStatusByAppointment` (Q1 to Q5); class Javadoc | 2 |
| `pom.xml`, `server/c7-reports/pom.xml`, `common/pom.xml` | change | versions (Q7) — **needs the yes of rule 9** | 3 |
| `server/c7-reports/src/test/…/DiagnosticReportServiceTest.java` (new cases) | change | **Adam** (rule 17), not this plan | – |

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`, tests aside while Adam adapts them).
- [x] 1. The interface in `common` (`3567689`).
- [x] 2. `DiagnosticReportService` implements it (`544edcc`).
- [x] 3. Versions of the poms (rule 9, confirmed by the Coordinator on 04/12/2026: server-c7-reports 1.1.2-SNAPSHOT, 1.30.0-SNAPSHOT) (`95c468e`).
- [x] 4. Hand over to Adam: state, notes for the tests and the cases below (*State for Adam*).
- [ ] 5. Reads of Denis (Q6), only if they arrive before the pull request. Denis listed on 04/12/2026 (#346):
  `IReportNoticeReader.findValidatedReports` (UC02) and `getExecutionStatistics` (UC21); they wait for his C8 design
  (PR #367) and the UC21 design.
- [x] 6. Ownership check of Q4 (`d6fc037`).

## Cases to cover (for Adam's test design)
- Allowed: `ORDER_PROCEDURES` only; a user with `WRITE_REPORTS` but not `ORDER_PROCEDURES` is denied.
- Denied: any other user (or an unknown or inactive one): `AccessDeniedException` and one `ACCESS_DENIED` on
  `ORDER_PROCEDURES`; nothing is registered on success.
- `appointmentId` null, `""` and `"   "`: `ValidationException` "The appointment is required"; the permission is
  checked before.
- Execution and a report in `DRAFT`: `Optional.of(DRAFT)`. Execution and a `VALIDATED` report: `Optional.of(VALIDATED)`.
- Execution with no report: empty. No execution for that appointment: empty.
- The existing cases of `DiagnosticReportService` do not change (it still needs `WRITE_REPORTS` for the rest).

## Extension: reads of UC02 and UC21 (to approve)
Design sources: C8 design, PR #367, and C9 design, PR #368, approved by Requirements on 04/12/2026.

- **E-Q1 – UC02, new interface and view.** **A:** `IReportNoticeReader.findValidatedReports() :
  List<ValidatedReportRef>` and the view `ValidatedReportRef` (`reportId`, `patientId`, `validatedAt`, never the
  content) in `common.reports`, realized by `DiagnosticReportService`. Internal reader for the Timer of C8 (D93): no
  requester, no permission, no audit, wired only into C8. Every `VALIDATED` report, oldest validation first.
- **E-Q2 – UC21, new method and view.** **A:** `getExecutionStatistics(requester, fromDate, toDate) :
  ExecutionStatistics` in `IExecutionStatusReadService` and the view `ExecutionStatistics` (`performedProcedures`,
  `validatedReports`). It needs `GENERATE_STATISTICS`; `performedProcedures` counts executions with `performed = true`
  by execution date, and `validatedReports` counts by `validatedAt`; both dates included. Denial as `ACCESS_DENIED`;
  success registers nothing. Period validation as the other reads.
- **E-Q3 – Order of merge.** The UC21 method needs the permission of #346, so **#351 is no longer independent of
  #346**.

- [x] E1. (`76a4682`) Interface, method and the two views in `common`.
- [x] E2. (`76a4682`) `DiagnosticReportService` implements both.

**Cases for Adam:** reader: only validated reports, oldest first, no content, none gives empty list. Statistics:
unperformed executions not counted; boundary dates; no activity gives zeros; denied without `GENERATE_STATISTICS`
(registered); permission before period; reversed or missing period rejected.

## Verification
- [ ] Every acceptance criterion of #351 checked: the read of UC08 exists and works for `ORDER_PROCEDURES`; the reads
  of UC02 and UC21 are either added (Denis) or moved to a later patch; design agreed before the code; tests updated
  (Adam); versions; `agents/components.md` in a later `docs/` pull request (rule 23); `mvn -B verify` green;
  `mvn -B -Pmaintenance clean verify` adds no CPD, PMD or SpotBugs finding (rule 24); pull request approved by the
  owner of C7.

## Status
- **In progress:** nothing.
- **Next step:** the tests are written (see the test design; to be confirmed by Testing, Adam); then `mvn -B verify`, update the branch with `develop` if it is behind, renumber `common`
  if another patch merges before (order: #346, #347, #349, #350, #337, #351) and open the pull request.
- **Open questions:** Design (Marcos): Q2 (audit) and Q4 (ownership). Denis: Q6. Coordinator: Q7 (versions and merge
  order).
- **Last update:** 04/12/2026, David (steps 1, 2, 4 and 6 done)

## State for Adam
- **Date:** 04/12/2026. **Commits:** step 1 `3567689`, step 2 `544edcc`.
- **Build:** `mvn -B -ntp -Pmaintenance clean verify -pl common,server/c7-reports -am -Djacoco.skip=true`: BUILD
  SUCCESS; `common` 101 and `server/c7-reports` 138 tests, no failures, errors or skipped; 0 CPD, 0 PMD and 0
  SpotBugs findings in both modules. The new read has no tests yet.
- **No existing test changes:** the constructors of `DiagnosticReportService` do not change and no repository
  interface changes, so no test double needs a new method.
- **Notes for the tests:** the service only compares the code `ORDER_PROCEDURES`, so a fake
  `IRoleManagementService` that says yes to it is enough. A denial registers `ACCESS_DENIED` on the target
  `ORDER_PROCEDURES`; a success registers nothing (Q2, proposed). The message of the validation is "The appointment
  is required". To make a report, save a draft or validate with the existing operations; to make an execution, use
  the repository of executions that the tests of UC09 already use. Cases to cover: see *Cases to cover*.
- **Update 04/12/2026 (step 6 `d6fc037`):** `getReportStatusByAppointment` gives empty for an execution recorded by another
  physician. `common` 101 and `server/c7-reports` 138 tests pass, 0 findings. New case for Adam: own appointment gives
  the state; the appointment of another physician gives empty. No existing test changed.
- **Update 04/12/2026 (extension, `76a4682`):** `IReportNoticeReader`, `getExecutionStatistics` and the views `ValidatedReportRef` and
  `ExecutionStatistics` are in. `common` 101 and `server/c7-reports` 138 tests pass, 0 findings. New cases for Adam in the
  plan; no existing test changed.
- **Update 04/12/2026 (16:01, WhatsApp, Ignacio):** the Coordinator confirmed the numbers and the order of the patches: `common` one MINOR per patch (#346 1.25.0, #347 1.26.0, #349 1.27.0, #350 1.28.0, #337 1.29.0, #351 1.30.0) and merge order #346, #347, #349, #350, #337, #351. This branch now uses `common` 1.30.0-SNAPSHOT. `develop` merged into the branch.
