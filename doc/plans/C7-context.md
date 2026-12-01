# Context – C7 Execution and reports (#193)

> Read first in step 1 of the cycle in [AGENTS.md](../../AGENTS.md) (D-047). Every line cites its source (rule 12); if
> a line disagrees with its source, the source wins (rule 11): tell the member. Every pull request of C7 updates the
> lines of its own sub-issue, and the member who merges it checks that it did. Template: [CONTEXT-TEMPLATE.md](CONTEXT-TEMPLATE.md).

| | |
|---|---|
| **Component** | C7 Execution and reports · module `c7-reports` · UC10 → 1.0.0, UC09 → 1.1.0, client patch #265 → 1.1.1 ([agents/components.md](../../agents/components.md)) |
| **Iteration** | It7 · Milestone 4 · component issue #193 |
| **Last update** | 30/11/2026, v0.7.0 released with the C7 1.1.1 client patch (#265) |

## Decisions that apply
- D-011 – Only UC10 and UC09 are modelled in It7 (AN-C7 D56).
- D-016, D-027 – RIS/PACS is simulated; no DICOM viewer.
- D-022 – Nothing is deleted: executions, reports and addenda are never removed.
- D-023 – C7 writes only its own data; it uses C2, C3 and C5 through their interfaces (AN-C7 D63).
- D-030 – Data in memory (`Map` repositories).
- D-036 – Changes in C1, C2, C3 and C5 are patches of those components ([C7-design.md](C7-design.md)).
- AN-C7 D57 – Permissions `RECORD_EXECUTIONS` (UC10) and `WRITE_REPORTS` (UC09) for the Physician.
- AN-C7 D58 – `ACCESS_DENIED` and every access and action are audited.
- AN-C7 D59/D60 – Worklist of the physician; in design, from `Appointment.physician` (C7-design Q3).
- AN-C7 D61, D62 – `ProcedureExecution` once per appointment; the appointment becomes `EXECUTED`.
- AN-C7 D64–D67 – `DiagnosticReport` DRAFT/VALIDATED, second opinion, `Addendum`, images through RIS/PACS.

## Contracts (section 6 of #193, as designed in [C7-design.md](C7-design.md))
| Operation | In one line |
|---|---|
| `getMyWorklist(requester, date)` | Booked/rescheduled appointments of the day whose physician is the requester. |
| `startExecution(requester, appointmentId)` | Appointment, patient and test type requirements for the form. |
| `recordExecution(requester, execution)` | Validates against the test type, stores once, marks the appointment `EXECUTED`. |
| `getMyReportableExecutions`, `openReport` | UC09: performed executions of the requester, with study images and report. |
| `saveDraft`, `getReportsToValidate`, `validateReport`, `addAddendum` | UC09: draft, second opinion by another physician, addenda. |
| Uses `getPhysicianWorklist`, `getAppointment`, `markAppointmentExecuted`, `getPatient`, `getTestType`, `getStudy` | Provided by C5, C3 and C2 (patches listed in C7-design.md). |

## Approved design (`doc/design/`)
| Side | Classes | File |
|---|---|---|
| common | `ProcedureExecution`, `ExecutionFormView`, `IProcedureExecutionService` (UC10); `DiagnosticReport`, `ReportStatus`, `Addendum`, `ReportableExecutionView`, `ReportWorkspaceView`, `IDiagnosticReportService` (UC09); `ImagingStudy` in `common/C2-common.puml` | `common/C7-common.puml` |
| server | `ProcedureExecutionService`, `DiagnosticReportService`, `IProcedureExecutionRepository`, `IDiagnosticReportRepository`, `IAddendumRepository` and their `InMemory*` classes | `C7-server-design.puml` |
| client | `IU_RecordExecution`, `IU_DiagnosticReports` | `C7-client-design.puml` |

## Sub-issues
| Issue | Branch | Status |
|---|---|---|
| #195 UC10 – Client (C7 v1.0.0) | `feature/UC10-client` | merged in #256, manual check passed (comment in #256); tests TC10C-04 to 47 (the last ones in #268) |
| #196 UC10 – Server (C7 v1.0.0) | `feature/UC10-server` | merged in #255; tests TC10S-01 to 55 (the last ones in #268) and TC10C-01 to 03 |
| #198 UC09 – Client (C7 v1.1.0) | `feature/UC09-client` | merged in #273; tests TC09C-09 to 46, manual check passed |
| #199 UC09 – Server (C7 v1.1.0) | `feature/UC09-server` | merged in #266; tests TC09S-01 to 83 and TC09C-01 to 08 and 80 to 84 (the last ones in #268) |
| #265 Patch of C7 client (C7 v1.1.1) | `feature/C7-patch-1.1.1` | merged in #306, manual check passed (comment in #306); tests in 7390fd8, code in d574650 ([plan](C7-patch-1.1.1.md)); validation before the confirmation and errors joined with `; ` |
| #325 Duplicated code of the client, shared `ReportScreenSupport` ([plan](C7-duplicated-code.md)) | `bugfix/C7-duplicated-code` | pull request pending |
| #193 C7 design (UC10, UC09) | `feature/c7-design` | merged in #225 |

v0.6.0 publishes C7 server 1.1.0 and client 1.0.0 (UC10 and the UC09 server; C7 in progress).
v0.7.0 publishes C7 server 1.1.0 and client 1.1.1 (UC10, UC09 and the #265 patch).

## Links
- Use case issues: #194 (UC10), #197 (UC09) · analysis: [AN-C7-DECISIONS.md](../analysis/AN-C7-DECISIONS.md),
  `doc/analysis/UC10-record-execution-sequence.puml`, `UC09-diagnostic-reports-sequence.puml` · plan: [C7-design.md](C7-design.md)

## Discrepancies between sources
- AN-C7 D59 proposes a new association `Patient * — 1 UserAccount`; the design uses the existing
  `Appointment.physician` instead (C7-design Q3). AN-C7 D59 stays *To confirm* until the team approves the design.
- UC10 depends on UC14 (`getPhysicianWorklist`, merged in #238 and #239); its access for `RECORD_EXECUTIONS` comes in the patch of C5 (#245).
