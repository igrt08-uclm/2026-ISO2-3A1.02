# Test design · UC03 – Views of `common` · #276

Table of cases for the plain views of the history of procedures (`common/portal/domain`): `PatientProcedureSummary`, `PatientReportAddendum` and `PatientProcedureDetail`. The server service of UC03 builds them and the client shows them. The tests are in `common` so that the module keeps its coverage minimum (D-033).

**Fixtures:** an execution `EX-1` on 2026-11-20 at 10:00, the test type `Chest X-ray`, the physician `mgarcia`, and one addendum of `mgarcia` with the text `Control in 6 months`.

## Parameters and values
| Class | Parameter or state | Classes | Boundaries / error guessing |
|---|---|---|---|
| `PatientProcedureSummary` | report available | `true`; `false` | both values |
| `PatientReportAddendum` | text, author, date | all given | the date is kept as it is |
| `PatientProcedureDetail` | list of addenda and list of image references | empty; with elements | list changed after the call; `null` list |
| `PatientProcedureDetail` | images unavailable | `true`; `false` | both values |

## Cases
| ID | Class | Description | Expected |
|---|---|---|---|
| TC03V-01 | `PatientProcedureSummary` | Create a summary with execution, date, test type, physician and report available | Each getter returns the value that was given |
| TC03V-02 | `PatientReportAddendum` | Create an addendum with date, author and text | Each getter returns the value that was given |
| TC03V-03 | `PatientProcedureDetail` | Create a detail with findings, impression, one addendum, two image references and images unavailable `false` | Each getter returns the value that was given |
| TC03V-04 | `PatientProcedureDetail` | Change the original lists after creating the detail | The detail keeps its own copy and does not change |
| TC03V-05 | `PatientProcedureDetail` | Try to add an element to the lists that the detail returns | `UnsupportedOperationException`: the lists cannot be changed |
| TC03V-06 | `PatientProcedureDetail` | Create a detail with a `null` list of addenda | `NullPointerException`: the lists are required |
