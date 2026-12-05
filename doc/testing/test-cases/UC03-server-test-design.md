# Test design · UC03 – Server (C6 v1.4.0) · #276 – Procedure history

Table of cases for `PatientProcedureHistoryService` (`server/c6-portal`) with the contract `IPatientProcedureHistoryService` and the views `PatientProcedureSummary` and `PatientProcedureDetail` (`common`). Written by Requirements from the plan `doc/plans/UC03-server.md` (rules D69–D75) and the criteria of #276; the JUnit tests are written by Testing (rule 17). Fakes: roles/permissions (C1), audit recorder (C2), `IPatientProcedureReadService` (#337, scripted lists/reports/exceptions), patient link of the requester.

**Fixtures:** patient `patient1` linked to `PAT-1`, with role `PATIENT` and permission `USE_PATIENT_PORTAL`. Executions E1 (2026-11-20 10:00, validated report with 1 addendum and 2 image references), E2 (2026-11-25 09:00, report not validated) and E3 (2026-10-02 08:30, no report yet).

## Parameters and values
| Method | Parameter or state | Classes | Boundaries / error guessing |
|---|---|---|---|
| both | requester | role `PATIENT` + permission; no permission; role other than `PATIENT`; `null` or blank | blank `""`; user with permission but no `PATIENT` role |
| both | link to a patient | linked; not linked | requester without patient link |
| `getCompletedProcedureHistory` | performed procedures | none; 1; several | 0, 1, 3 rows; same date and time on two rows |
| `openProcedure` | `executionId` | own performed; blank/`null`; foreign; non-existent; not performed | `""`; `"   "`; id of another patient |
| `openProcedure` | report state | validated; draft/pending; no report | validated with 0 addenda and with 1 |
| `openProcedure` | RIS/PACS | available; down (exception) | down with a validated report: report still visible |

## Cases
| ID | Method | Input / precondition | Expected result |
|---|---|---|---|
| TC03S-01 | history | `patient1`, E1, E2, E3 performed | 3 entries, newest first (E2, E1, E3); each with date/time, test-type name, physician, report flag (E1 available, E2 and E3 not) |
| TC03S-02 | history | no performed procedures | empty list; audit `PROCEDURE_HISTORY_ACCESSED` is still recorded |
| TC03S-03 | history | success with 3 rows | audit `PROCEDURE_HISTORY_ACCESSED` once; the entry carries no report content |
| TC03S-04 | history | user without `USE_PATIENT_PORTAL` | access denied; audit `ACCESS_DENIED`; no read of C7 |
| TC03S-05 | history | user with permission but without role `PATIENT` | access denied; audit `ACCESS_DENIED` |
| TC03S-06 | history | `null` and blank requester | access denied (the permission check comes before the validation, as in the other components); no read of C7 |
| TC03S-07 | history | user not linked to a patient | validation error; no audit of access |
| TC03S-08 | history | C7 read fails with an unexpected exception | the exception is not hidden as an empty list |
| TC03S-09 | detail | E1 (validated) | findings, impression, 1 addendum (with its date, author and text, as `PatientReportAddendum`) and 2 image references; `imagesUnavailable = false`; audit `PROCEDURE_ACCESSED` with target `E1` |
| TC03S-10 | detail | E1 validated with 0 addenda | addenda list is empty, not `null` |
| TC03S-11 | detail | E2 (report not validated) | `Optional.empty()` (no report to show); no image request to C7; audit `PROCEDURE_ACCESSED` |
| TC03S-12 | detail | E3 (no report yet) | same as TC03S-11 |
| TC03S-13 | detail | E1 with RIS/PACS down | report visible, `imagesUnavailable = true`; audit `PROCEDURE_ACCESSED` |
| TC03S-14 | detail | blank and `null` `executionId` | "Procedure unavailable." (C6 design, D75; C7 gives the same text as for a missing id); nothing is shown |
| TC03S-15 | detail | execution of another patient | "Procedure unavailable."; same text as TC03S-16 |
| TC03S-16 | detail | non-existent id | "Procedure unavailable." |
| TC03S-17 | detail | procedure not performed yet | "Procedure unavailable." |
| TC03S-18 | detail | user without permission or without role `PATIENT` | access denied; audit `ACCESS_DENIED`; no read of C7 |
| TC03S-19 | detail | audit content | audit entry never contains report text or image data |
| TC03S-20 | detail | opening the same procedure twice | two `PROCEDURE_ACCESSED` entries |

## Not covered here
Behaviour of #337 itself (its own tests), the client screen (`UC03-client-test-design.md`) and persistence (data is in memory, D-030).
