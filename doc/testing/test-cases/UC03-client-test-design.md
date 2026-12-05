# Test design · UC03 – Client (C6 v1.4.0) · #275 – Procedure history screen

Table of cases for `IU_PatientProcedureHistory` (`client/c6-portal`). Written by Requirements from `doc/plans/UC03-client.md` and the criteria of #275; the JUnit tests (headless Swing, as in `UC05-client-test-design.md`) are written by Testing (rule 17). Hand-written fake of `IPatientProcedureHistoryService` that records every call and returns scripted lists, details or exceptions; `onBack` counts calls.

**Fixtures:** entry H1 (2026-11-20, "Chest X-Ray", Dr. A, report available), H2 (2026-11-25, "MRI Brain", Dr. B, report not available). Detail D1 (findings, impression, 1 addendum, 2 image references), D2 (empty report, no addenda).

## Parameters and values
| Action | Parameter or state | Classes | Boundaries / error guessing |
|---|---|---|---|
| Load | result of `getCompletedProcedureHistory` | several rows; empty; access denied; validation error; unexpected error | 0, 1, 2 rows; rows left from a previous load |
| Select | row and detail | validated; not available; unavailable id; images down; access denied | switching rows must clear the previous detail; deselecting |
| Back | access state | loaded; denied | Back must work when access is denied |

## Cases
| ID | Action | Precondition / input | Expected result |
|---|---|---|---|
| TC03C-01 | load | H1 and H2 | table with columns Date, Test type, Physician, Report; H2 first as given; report column "Available" / "Not yet available" |
| TC03C-02 | load | empty list | message "No completed procedures." and no rows |
| TC03C-03 | load | access denied | portal access-denied text (shared with UC01/UC04/UC05); table and detail empty; Back enabled |
| TC03C-04 | load | validation error (one or several messages) | all messages shown; table empty |
| TC03C-05 | load | unexpected exception | generic error text; no stack trace on screen |
| TC03C-06 | load | reload after rows and a selected detail | previous rows and detail are cleared |
| TC03C-07 | load | denied after a successful load | rows and detail disappear |
| TC03C-08 | select | H1 (validated) | detail shows findings, impression, the addendum with its author and date (as "Addendum: text (author, dd/MM/yyyy HH:mm)") and the 2 image references |
| TC03C-09 | select | H2 (report not available) | detail shows "The report is not available yet." |
| TC03C-10 | select | service answers "Procedure unavailable." | that text is shown; detail fields empty |
| TC03C-11 | select | validated report, images unavailable | report visible plus "Images are currently unavailable." |
| TC03C-12 | select | H1, then H2 | the detail of H1 is cleared before the one of H2 appears |
| TC03C-13 | select | H1, then a failing H2 | H1 detail is cleared; the error is shown |
| TC03C-14 | select | access denied while opening | access-denied text; detail and table emptied (shared portal handling `showAccessDenied`); Back enabled |
| TC03C-15 | select | validated report with 0 addenda | addenda area is empty, no error |
| TC03C-16 | select | no row selected on start | no call to `openProcedure` |
| TC03C-17 | select | clicking the same row twice | detail remains; no duplicated text |
| TC03C-18 | back | loaded state | `onBack` called once; no extra service call |
| TC03C-19 | back | access-denied state | Back enabled; `onBack` called once |
| TC03C-20 | welcome | patient with `USE_PATIENT_PORTAL` (after UC05 client is merged) | button opens the screen; absent without permission or with `null` callback |

TC03C-20 is written in `IU_WelcomeProcedureHistoryTest` (button shown with `USE_PATIENT_PORTAL` and a callback, hidden without the permission or with a `null` callback).

## Not covered here
The service logic (`UC03-server-test-design.md`) and manual checks with a real patient user.
