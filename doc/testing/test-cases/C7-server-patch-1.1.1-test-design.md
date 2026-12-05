# Test design · C7 server 1.1.1 · Patient read of performed procedures, validated reports and studies (#337)

Written by Requirements (David) at the request of the team, from the plan and the contract and not from the code, following lesson T.04 and rule 17 (the tests are written from this table; the implementer does not change them). To be confirmed by Testing (Adam Gouram). Sources: [#337](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/337), [`doc/plans/C7-server-patch-1.1.1.md`](../../plans/C7-server-patch-1.1.1.md) (Q1–Q5, *Cases to cover*), and `IPatientProcedureReadService` (`common/reports/contracts`).

## 1. Parameters and testing values

| Parameter | Equivalence classes and representatives | Conjecture (error guessing) |
|---|---|---|
| Requester role | `PATIENT`, other role (`STAFF`), no role | A patient without the role but with the permission must still be denied. |
| Requester permission | `USE_PATIENT_PORTAL` granted, not granted | A patient with the role but without the permission must be denied. |
| Linked patient | Linked (`P1`), not linked (`null`) | Unlinked user must not see anything. |
| Execution | Own performed, own unperformed, foreign performed, missing (`"E-missing"`), blank (`""`) | Foreign and missing must give the same message, so the patient cannot learn that another execution exists. |
| Validated report | Validated (with addenda), draft, none | Draft must not be shown as validated. |
| Study (C2) | Found, empty, unavailable (throws `ValidationException`) | RIS/PACS down must not break the portal. |

## 2. Combination of values

Services are built with the three in-memory repositories of C7, a fake `IValidatedReportImagingReader`, a fake `IRoleManagementService` (proxy with roles, permissions and linked patient) and a fake `IAuditRecorder` that stores the calls. Each case changes one parameter from a valid baseline (patient `P1` with `PATIENT` and `USE_PATIENT_PORTAL`, linked to `P1`).

## 3. Decision coverage

| Decision | Outcomes covered by |
|---|---|
| Role/permission check (`!hasPermission \|\| !hasPatientRole`) | Denied by role (`TC-C7P1S-01`), denied by permission (`TC-C7P1S-02`), allowed (all the others). |
| Linked patient check (`null` or blank) | Unlinked (`TC-C7P1S-04`), linked (`TC-C7P1S-05`). |
| Execution check (`null`, `!performed`, not own) | Missing/foreign/unperformed (`TC-C7P1S-08`, `TC-C7P1S-09`, `TC-C7P1S-10`), own performed (`TC-C7P1S-06`). |
| Blank execution id | Blank (`TC-C7P1S-11`), non-blank (all the others). |
| Validated check (`status == VALIDATED`) | Validated (`TC-C7P1S-06`, `TC-C7P1S-13`), draft or none (`TC-C7P1S-07`, `TC-C7P1S-14`). |
| Study try/catch | Study found (`TC-C7P1S-13`), RIS/PACS down (`TC-C7P1S-15`). |

## 4. Cases, outputs and postconditions

All methods belong to `PatientProcedureReadServiceTest` in `server/c7-reports`. Each ID identifies one JUnit 6 method with `@DisplayName` starting with the ID.

| ID | Method | Inputs and operation | Expected output and postconditions |
|---|---|---|---|
| TC-C7P1S-01 | `deniesReadsWithoutPatientRole` | Requester has `USE_PATIENT_PORTAL` but not `PATIENT`; call the three operations. | `AccessDeniedException` in each; one audit entry per call `(requester, ACCESS_DENIED, USE_PATIENT_PORTAL)`; no study read. |
| TC-C7P1S-02 | `deniesReadsWithoutPatientPortalPermission` | Requester has `PATIENT` but not `USE_PATIENT_PORTAL`; call the three operations. | Same as TC-C7P1S-01. |
| TC-C7P1S-03 | `allowsReadsWithPatientRoleAndPermission` | Valid baseline; call `listPerformedProcedures`. | Returns a list (no exception) and registers no audit entry. |
| TC-C7P1S-04 | `failsWhenNoPatientIsLinked` | Requester with `PATIENT` and permission, no linked patient; call `listPerformedProcedures`. | `ValidationException` with `"No patient record is linked to this user account"`. |
| TC-C7P1S-05 | `listsOnlyOwnPerformedProceduresNewestFirst` | Patient `P1` has 2 performed executions (older and newer), 1 unperformed; patient `P2` has 1 performed. | Returns 2 summaries of `P1`, newest first, no unperformed, no `P2`; `validatedReportAvailable` true only for the one with a validated report. |
| TC-C7P1S-06 | `returnsOwnValidatedReportWithAddenda` | Own performed execution, validated report, 2 addenda of that report; call `readValidatedReport`. | Present; report is the validated one; addenda are the 2 of that report, in saved order. |
| TC-C7P1S-07 | `returnsEmptyWhenOwnExecutionHasNoValidatedReport` | Own performed execution with (a) no report, (b) draft report. | Each call returns empty (no exception). |
| TC-C7P1S-08 | `hidesForeignExecutionAsUnavailable` | Execution of `P2` (performed, validated); call `readValidatedReport` and `readProcedureStudy` as `P1`. | `ValidationException` with exactly `["Procedure unavailable."]` in both. |
| TC-C7P1S-09 | `hidesMissingExecutionAsUnavailable` | Execution id `"E-missing"` that does not exist; call `readValidatedReport` and `readProcedureStudy`. | Same message as TC-C7P1S-08. |
| TC-C7P1S-10 | `hidesOwnUnperformedExecutionAsUnavailable` | Own execution with `performed = false`; call `readValidatedReport` and `readProcedureStudy`. | Same message as TC-C7P1S-08. |
| TC-C7P1S-11 | `hidesBlankExecutionIdAsUnavailable` | Execution id `""`, `"   "` and `null`; call `readValidatedReport` and `readProcedureStudy`. | Same message as TC-C7P1S-08 (C6 design, D75: a blank id is also "Procedure unavailable."). |
| TC-C7P1S-12 | `deniesBlankRequester` | Requester `"   "`; call `listPerformedProcedures`. | `AccessDeniedException` (the permission is checked before the validation, as in the other components). |
| TC-C7P1S-13 | `readsStudyOfValidatedReportByAppointment` | Own performed execution with appointment `A1` and validated report; fake C2 returns study `S1`; call `readProcedureStudy`. | Returns study `S1`; C2 called once with requester and `"A1"` (the appointment id). |
| TC-C7P1S-14 | `readsNoStudyWhenReportIsNotValidated` | Own performed execution with draft report (and a second case with no report); call `readProcedureStudy`. | Returns empty; C2 is never called. |
| TC-C7P1S-15 | `returnsEmptyStudyWhenRisPacsIsUnavailable` | Own validated execution; fake C2 throws `ValidationException`. | Returns empty, no exception. |

## 5. Discrepancies with the plan

- **TC-C7P1S-12:** the first version of the plan said a blank requester gives a validation error. The code checks the permission first, so it is denied with `AccessDeniedException`; the plan and the test now say so (review of #375). No test is disabled.
- **TC-C7P1S-11:** a blank execution id now gives "Procedure unavailable.", as the C6 design says (D75); the code was changed to match (review of #375).

## 6. Not defined / Out of scope

- Successful reads registering audit entries: the plan (Q5) says none in C7; not tested here.
- The wiring of the repositories with `DiagnosticReportService`: part of UC03, not of this patch.
- The audit of the study read: done by C2, not tested here.
