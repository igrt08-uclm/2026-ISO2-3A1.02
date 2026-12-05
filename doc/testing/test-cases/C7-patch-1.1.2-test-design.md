# Test design · C7 server 1.1.2 · Reads for UC08, UC21 and UC02 (#351)

Written by Requirements (David) at the request of the team, from the plan and the contract and not from the code, following lesson T.04 and rule 17 (the tests are written from this table; the implementer does not change them). To be confirmed by Testing (Adam Gouram). Sources: [#351](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/351), [C7 patch plan](../../plans/C7-patch-1.1.2.md) (sections *Contract of Design*, *Cases to cover* and *Extension*), [C7 1.1.1 test design](C7-patch-1.1.1-test-design.md) (format), and `DiagnosticReportService` (`server/c7-reports`).

## 1. Parameters and testing values

| Parameter | Equivalence classes and representatives | Limit Val. | Conjeture (error guessing) |
|---|---|---|---|
| Permission of the requester | `ORDER_PROCEDURES` (allowed), `WRITE_REPORTS` only (denied), unknown user (denied), `GENERATE_STATISTICS` (allowed for statistics) | Requester without any of the two | A user with `WRITE_REPORTS` could pass the status read by mistake. |
| Appointment id | Existing with execution (`A1`), no execution (`A9`), `null`, `""`, `"   "` | Blank and `null` | Blank id could pass the check and reach the repository. |
| Execution and report | Report `DRAFT`, report `VALIDATED`, execution without report | No report vs report | A report of another physician could be shown. |
| Physician of the execution | Owner (`p1`), another user with `ORDER_PROCEDURES` (`p2`) | Owner vs not owner | Any user with the permission could read any appointment. |
| Period of statistics | Inside period, before period, after period, unperformed execution | Both limits included (day of first and last date) | Off-by-one on the last day; counting unperformed procedures. |
| Period dates | Valid (start ≤ end), `null`, end before start | Start equal to end | Missing period accepted as a count of everything. |
| Validated reports | None, one, several with different `validatedAt`, drafts mixed in | Same `validatedAt` for two reports | Drafts or wrong order appear in the notice reader. |

## 2. Combination of values

Create `DiagnosticReportService` with the in-memory repositories and fakes already used in `DiagnosticReportServiceTest` (clock fixed at `2026-11-29T10:15:30Z`). The fake C1 role service gives `ORDER_PROCEDURES` to `p1` and `p2`, `GENERATE_STATISTICS` to `p1`, and `WRITE_REPORTS` to `staff`. The fake audit recorder keeps every entry. Each case checks the returned value, the thrown exception, and the list of audit entries.

- Each denial case is alone, so only the permission check runs before the error.
- Each owner / not owner pair changes only the requester.
- Statistics cases use one set of executions and reports with known dates, so the expected counts can be read by hand.

## 3. Decision, condition/decision and MC/DC coverage

| Decision | Vectors, outcomes and independent effects |
|---|---|
| Status permission: `!hasPermission(requester, ORDER_PROCEDURES)` | true → denied, audit `ACCESS_DENIED` (`TC-C7P2-01`, `02`); false → continues (`TC-C7P2-07`). |
| Blank appointment: `blank(appointmentId)` | true → `ValidationException` (`TC-C7P2-03`, `04`, `05`); false → continues (`TC-C7P2-07`). Permission denial with blank id gives denial, not validation (`TC-C7P2-06`). |
| Ownership: `execution == null \|\| !requester.equals(physician)` | true → empty (`TC-C7P2-10`, `11`); false → reads report (`TC-C7P2-07`, `08`, `09`). |
| Report exists: `Optional.ofNullable(report)` | null → empty (`TC-C7P2-09`); not null → status (`TC-C7P2-07`, `08`). |
| Statistics permission: `!hasPermission(requester, GENERATE_STATISTICS)` | true → denied (`TC-C7P2-13`); false → counts (`TC-C7P2-14`). |
| Period null: `fromDate == null \|\| toDate == null` | true → validation (`TC-C7P2-15`); false → continues (`TC-C7P2-21`: missing end date). |
| Period order: `toDate.isBefore(fromDate)` | true → validation (`TC-C7P2-16`); false → counts. |
| Day in period: `!day.isBefore(from) && !day.isAfter(to)` | Before (excluded), inside (counted), after (excluded), equal to a limit (counted) (`TC-C7P2-14`). |

## 4. Cases, outputs and postconditions

All new methods belong to `DiagnosticReportReadsServiceTest` in `server/c7-reports` (same package as `DiagnosticReportServiceTest`). Each ID identifies one JUnit 6 method with `@DisplayName` starting with the ID.

| ID | Method | Inputs and operation | Expected output and postconditions |
|---|---|---|---|
| TC-C7P2-01 | `deniesStatusReadToUserWithOnlyWriteReports` | Requester `staff` (`WRITE_REPORTS` only); `getReportStatusByAppointment("staff", "A1")`. | `AccessDeniedException` with requester `staff`; audit is exactly `ACCESS_DENIED` on `ORDER_PROCEDURES`. |
| TC-C7P2-02 | `deniesStatusReadToUnknownUser` | Requester `nobody`, appointment `A1` with a DRAFT report of `p1`. | `AccessDeniedException`; audit is exactly one `ACCESS_DENIED` on `ORDER_PROCEDURES`; no report data returned. |
| TC-C7P2-03 | `rejectsStatusReadWithNullAppointment` | Requester `p1`, appointment `null`. | `ValidationException` with exactly `"The appointment is required"`; no audit entry. |
| TC-C7P2-04 | `rejectsStatusReadWithEmptyAppointment` | Requester `p1`, appointment `""`. | `ValidationException` with exactly `"The appointment is required"`; no audit entry. |
| TC-C7P2-05 | `rejectsStatusReadWithBlankAppointment` | Requester `p1`, appointment `"   "`. | `ValidationException` with exactly `"The appointment is required"`; no audit entry. |
| TC-C7P2-06 | `checksPermissionBeforeAppointmentValidation` | Requester `staff` (no `ORDER_PROCEDURES`), appointment `null`. | `AccessDeniedException` (not `ValidationException`); audit is one `ACCESS_DENIED`. |
| TC-C7P2-07 | `returnsDraftStatusForPhysicianOfExecution` | Execution `E1` of `A1` by `p1`, DRAFT report; requester `p1`. | `Optional` with `DRAFT`; no audit entry. |
| TC-C7P2-08 | `returnsValidatedStatusForPhysicianOfExecution` | Execution `E1` of `A1` by `p1`, VALIDATED report; requester `p1`. | `Optional` with `VALIDATED`; no audit entry. |
| TC-C7P2-09 | `returnsEmptyWhenExecutionHasNoReport` | Execution `E1` of `A1` by `p1`, no report; requester `p1`. | Empty `Optional`. |
| TC-C7P2-10 | `returnsEmptyWhenNoExecutionForAppointment` | No execution for `A9`; requester `p1`. | Empty `Optional`. |
| TC-C7P2-11 | `returnsEmptyWhenRequesterIsNotPhysicianOfExecution` | Execution `E1` of `A1` by `p1` with DRAFT report; requester `p2` (has `ORDER_PROCEDURES`). | Empty `Optional` (status not revealed). |
| TC-C7P2-12 | `statusReadRegistersNothingOnSuccess` | Same as TC-C7P2-07 (success path). | Audit list is empty after the call. |
| TC-C7P2-13 | `deniesStatisticsWithoutGenerateStatistics` | Requester `staff`; `getExecutionStatistics("staff", from, to)`. | `AccessDeniedException`; audit is one `ACCESS_DENIED` on `GENERATE_STATISTICS`. |
| TC-C7P2-14 | `countsPerformedAndValidatedWithBothLimitsIncluded` | Requester `p1`; period 2026-11-01 to 2026-11-30. Executions: 2 performed inside (one on 11-01, one on 11-30), 1 performed on 12-01, 1 not performed inside. Reports: VALIDATED inside on 11-15, on 11-01 00:00 and on 11-30 23:59 (both limits); VALIDATED on 10-31 and on 12-01 00:00 (outside); 1 DRAFT inside. | `ExecutionStatistics` with `performedProcedures = 2`, `validatedReports = 3`; no audit entry. |
| TC-C7P2-15 | `rejectsStatisticsWithMissingPeriod` | Requester `p1`, `fromDate = null`. | `ValidationException` with exactly `"The period is required."`; no audit entry. |
| TC-C7P2-16 | `rejectsStatisticsWhenEndBeforeStart` | Requester `p1`, `fromDate` 2026-11-30, `toDate` 2026-11-01. | `ValidationException` with exactly `"The end date cannot be before the start date."`; no audit entry. |
| TC-C7P2-17 | `statisticsRegistersNothingOnSuccess` | Same as TC-C7P2-14. | Audit list is empty after the call. |
| TC-C7P2-18 | `noticeReaderReturnsOnlyValidatedReportsOldestFirst` | Reports: `REP-2` validated 11-20, `REP-1` validated 11-10, `REP-3` DRAFT, `REP-4` validated 11-10 with a later id. Call `findValidatedReports()` (`IReportNoticeReader`). | List of `ValidatedReportRef` in order `REP-1`, `REP-4`, `REP-2`; each has `reportId`, `patientId`, `validatedAt`; `REP-3` absent. |
| TC-C7P2-19 | `noticeReaderHasNoPermissionCheckOrAudit` | One VALIDATED report; call `findValidatedReports()` with no requester. | One result; no permission check and no audit entry. |
| TC-C7P2-20 | `noticeReaderReturnsEmptyListWhenNoValidatedReports` | Only DRAFT reports. | Empty list. |
| TC-C7P2-21 | `rejectsStatisticsWithMissingEndDate` | Requester `p1`, `fromDate` 2026-11-01, `toDate = null`. | `ValidationException` with exactly `"The period is required."`; no audit entry. |
| TC-C7P2-22 | `checksStatisticsPermissionBeforePeriod` | Requester `staff` without `GENERATE_STATISTICS`, both dates `null`. | `AccessDeniedException` (the permission comes before the validation); one `ACCESS_DENIED` on `GENERATE_STATISTICS`. |

## 5. Expected values changed by #351

None. This patch adds reads; no existing test changes its expected value. The existing cases of `DiagnosticReportService` (`WRITE_REPORTS`) keep their expectations.

## 6. Not defined / Out of scope

- The ownership check (Q4 in the plan) is tested only as the rule "only the physician of the execution". Calls from C4 (UC08) are out of scope of this suite.
- `ExecutionStatistics` and `ValidatedReportRef` are plain views; their constructors are not tested alone.
- Concurrency and the timer of C8 (D93) are out of scope.
