# Test design of the use cases

One file per use case and side, designed by Testing as in lesson T.04 (Testing Management) and D-034: the parameters
of each method with their equivalence classes, boundary values and error guessing; how the values are combined (each
use or pairwise) and the maximum number of test cases; the coverage of the code (decision, condition/decision and
MC/DC); and the test cases, each with its input, precondition, expected result and the JUnit test that checks it.
Each file ends with what is not covered yet and the findings found while designing (see also
`doc/testing/defects-C1-C3.md`).

| Component | Use case | Files |
|---|---|---|
| C1 Access and security | UC18 Manage roles and permissions | `UC18-test-design.md` (manual cases and the automated tests that cover them) |
| | UC19 Audit system activity | `UC19-test-design.md` (manual cases and the automated tests that cover them) |
| | Patch 1.2.3 (#172), permission `CONSULT_AUDIT` | `C1-patch-1.2.3-test-design.md` |
| | Patch 1.2.4 (#173), permissions `ORDER_PROCEDURES` and `MANAGE_APPOINTMENTS` | `C1-patch-1.2.4-test-design.md` (added by #180) |
| | Patch 1.2.5 (#244), permissions and patient links | `C1-patch-1.2.5-test-design.md` |
| C2 Configuration and integrations | UC17 Configure system parameters | `UC17-server-test-design.md`, `UC17-client-test-design.md` |
| | UC20 Configure integrations | `UC20-server-test-design.md`, `UC20-client-test-design.md` |
| | Patch 1.1.2 server (#174), reads for `ORDER_PROCEDURES` and `MANAGE_APPOINTMENTS` | `C2-server-patch-1.1.2-test-design.md` |
| | Patch 1.1.3 (#246), single test-type reads and RIS/PACS study access | `C2-patch-1.1.3-test-design.md` |
| | Patch 1.1.4 (#300), clinical guidelines of each test type | `C2-patch-1.1.4-test-design.md` |
| | Patch 1.1.5 (#338), internal imaging reader for validated reports of UC03 | `C2-patch-1.1.5-test-design.md` |
| C3 Patients | UC12 Manage patient demographic data | `UC12-server-test-design.md`, `UC12-client-test-design.md` |
| | Patch 1.0.1 (#175), reads of the patients for `ORDER_PROCEDURES` and `MANAGE_APPOINTMENTS` | `C3-patch-1.0.1-test-design.md` |
| | Patch 1.0.2 (#247), reading one patient with a clinical permission | `C3-patch-1.0.2-test-design.md` |
| | UC12 Manage patient demographic data (discharge) (#282, #281) | `UC12-discharge-server-test-design.md`, `UC12-discharge-client-test-design.md` |
| C4 Clinical orders | UC06 Order a diagnostic procedure | `UC06-server-test-design.md`, `UC06-client-test-design.md` |
| | UC07 Order periodic follow-up procedures | `UC07-server-test-design.md`, `UC07-client-test-design.md` |
| | Patch 1.1.1 (#248), portal permission for patient cancellation | `C4-patch-1.1.1-test-design.md` |
| | Patch 1.1.2 (#320), patient follow-up reads for UC05 | `C4-patch-1.1.2-test-design.md` |
| | Patch 1.1.3 (#301), cancel pending scheduling needs of a discharged patient | `C4-patch-1.1.3-test-design.md` |
| C5 Appointment planning | UC13 Manage the appointment schedule | `UC13-server-test-design.md`, `UC13-client-test-design.md` |
| | UC15 Manage waitlists | `UC15-server-test-design.md`, `UC15-client-test-design.md` |
| | UC14 Prepare the daily schedule and worklists | `UC14-server-test-design.md`, `UC14-client-test-design.md` |
| | Patch 1.2.1 (#245), patient confirmation, ownership and execution | `C5-patch-1.2.1-test-design.md` |
| | Patch 1.2.2 (#302), cancel and restore appointments and waitlist entries of a discharged patient | `C5-patch-1.2.2-test-design.md` |
| C6 Patient portal | UC01 Manage diagnostic appointments | `UC01-server-test-design.md`, `UC01-client-test-design.md` |
| | UC04 Submit incident reports and satisfaction surveys | `UC04-server-test-design.md`, `UC04-client-test-design.md` |
| | UC05 Consult follow-up examinations and clinical guidelines | `UC05-server-test-design.md`, `UC05-client-test-design.md` |
| C7 Execution and reports | UC10 Record procedure execution details and document incidents | `UC10-server-test-design.md`, `UC10-client-test-design.md` |
| | UC09 Write, edit and review diagnostic reports | `UC09-server-test-design.md`, `UC09-client-test-design.md` |
| | Patch 1.1.1 (#265), client validation before confirmation and error separator | `C7-patch-1.1.1-test-design.md` |

The test design of each new patch or use case is added here with its pull request.
