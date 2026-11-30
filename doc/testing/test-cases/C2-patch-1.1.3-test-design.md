# C2 1.1.3 — single test-type reads and RIS/PACS study access (#246)

Designed by Testing (Adam Gouram) following lesson T.04.

The [approved patch plan](../../plans/C2-patch-1.1.3.md) supplies the expected results (Q1–Q4) and the two test-double contracts (Q7). The [C6 design](../../plans/C6-design.md) identifies the patient portal lookup. The [C7 design](../../plans/C7-design.md) identifies the single test-type lookup and specifies the study contract (D67). Implementation references for structural coverage are `16b3fd0`, `a002060` and `67c4c5d`.

## 1. Parameter classes

| Parameter | Equivalence classes and representatives | Limit Val. | Conjeture (error guessing) |
|---|---|---|---|
| Test-type requester | Active with one effective grant, active with none, inactive with one assigned grant | Zero versus one effective grant | A later grant in the six-way check is ignored, or an inactive account keeps access |
| Lookup operation | One existing test type (`CT-HEAD`), or one of the four collection reads in section 2 | — | A broad helper also opens the collections |
| Study requester | Active report writer, active with no grant, active integration administrator without report writing, inactive with report writing assigned | Zero versus one effective report-writing grant | Integration administration is mistaken for report writing |
| Study ID | Null, empty string, whitespace only, nonblank | Length zero, one space, one nonblank character (`S`) | Null dereference or a blank value reaches RIS/PACS |
| RIS/PACS configuration | Missing, present with status `INACTIVE` or `ERROR`, present with `ACTIVE` | — | Missing configuration bypasses the guard, or any existing configuration counts as active |
| Simulator clock | Fixed instant `2026-11-29T23:30:00Z` in `Europe/Madrid` | UTC and local calendar dates differ by one day | A system-clock or UTC date leaks into the result |
| Image references | Mutable constructor input and list obtained from the getter | Three ordered references for the simulator (Q3) | An unmodifiable view still reflects source-list mutations |

## 2. Combinations and fixtures

Each parameterized invocation starts with fresh state. Record the audit size after setup. For the six singleton grants, use the following ordering throughout.

| Position | Permission | Active requester | Inactive counterpart for the patch |
|---|---|---|---|
| 1 | CONFIGURE_SYSTEM | lmartin | — |
| 2 | ORDER_PROCEDURES | druiz | — |
| 3 | MANAGE_APPOINTMENTS | aortega | — |
| 4 | USE_PATIENT_PORTAL | portal | portalOff |
| 5 | RECORD_EXECUTIONS | executor | executorOff |
| 6 | WRITE_REPORTS | writer | writerOff |

Extend the role fake with the six accounts in positions 4–6. Give each only its indicated permission. Reuse `mgarcia` for no grant and `admin` for integration administration without report writing. Seed the existing test type as in TC17S-36. Cross each of the three new active singleton users with each collection read: `getTestTypes → TEST_TYPE`, `getSchedules → SCHEDULE`, `getAppointmentPolicies → APPOINTMENT_POLICY`, `getPriorities → PRIORITY`. Check each of the twelve calls independently.

For study-service tests use the actual service, the test integration repository, the recording audit and a recording RIS/PACS fake. Seed the stated configuration directly. Its `getStudy(String)` records each requested ID and returns a known study with that ID, modality `CT`, date `2026-11-29` and references `[A, B, C]`. The distinct payload makes accidental reconstruction in the service observable. Use the production simulator directly for its own contract.

## 3. Decision, condition/decision and MC/DC coverage

| Changed decision | Witnesses and independently decisive pairs |
|---|---|
| Deny a single lookup when all six effective grants are false | TC17S-45 supplies vector 000000 (deny). TC17S-44 supplies 100000, 010000, 001000, 000100, 000010 and 000001 (allow). Pair each singleton with 000000 to change only its own grant. Both outcomes and both values of each evaluated condition are exercised. |
| Deny study access without WRITE_REPORTS | TC20S-63 versus TC20S-64 with ID `S` and active RIS/PACS isolates permission. The other TC20S-64 input also makes both later guards fail to check permission precedence. |
| ID is null OR blank | For an authorised user and active RIS/PACS, TC20S-65 with null versus TC20S-63 with `S` isolates the null guard under short-circuit masking. With one space versus `S`, null is false in both and blank changes the result. An empty string covers the length boundary. |
| Configuration is missing OR its status differs from ACTIVE | With writer and `S`, TC20S-66 with missing configuration versus TC20S-63 with ACTIVE isolates absence under masking. INACTIVE versus ACTIVE holds presence fixed and isolates status. ERROR covers the remaining enum value. |

For the two null-safe OR decisions the second operand is undefined on a null receiver. The null cases exercise short-circuit evaluation and supply masking MC/DC witnesses, rather than claiming an independently evaluated value there.

## 4. Test cases

One JUnit Jupiter method per ID. Parameterize the listed alternatives within their row. All service reads leave the repository unchanged. Audit expectations below are deltas per invocation. A triple denotes requester, event and resource in that order.

| ID | Class and method | Fixture and input | Expected result, audit and postcondition |
|---|---|---|---|
| TC17S-44 | `SystemParameterServiceTest.singleGrantReadsOneTestType` | Six active singleton accounts, existing `CT-HEAD` | Each returns the seeded test type, zero new audit entries. |
| TC17S-45 | `SystemParameterServiceTest.noEffectiveGrantDeniesOneTestType` | `mgarcia`, portalOff, executorOff, writerOff. Request `CT-HEAD`. | Each throws `AccessDeniedException` and adds exactly one (requester, PARAMETER_ACCESS_DENIED, TEST_TYPE). |
| TC17S-46 | `SystemParameterServiceTest.newGrantCannotReadParameterCollections` | Twelve user/operation pairs from section 2 | Each throws `AccessDeniedException` and adds exactly one (requester, PARAMETER_ACCESS_DENIED, operation's group). |
| TC20S-63 | `IntegrationManagementServiceTest.writerReadsStudyAndAuditsAccess` | writer, `S`, ACTIVE | Gateway receives exactly `[S]`. Return its study with ID `S`, modality CT, date 2026-11-29 and ordered references A, B, C. Add exactly one (writer, STUDY_ACCESSED, STUDY:S). |
| TC20S-64 | `IntegrationManagementServiceTest.studyPermissionPrecedesValidation` | Each of mgarcia, admin, writerOff with (S, ACTIVE) and (empty ID, missing configuration) | Each throws `AccessDeniedException`, adds exactly one (requester, INTEGRATION_ACCESS_DENIED, INTEGRATION) and makes zero gateway calls. |
| TC20S-65 | `IntegrationManagementServiceTest.blankStudyIdPrecedesAvailability` | writer with null, empty string or one space and ACTIVE. Also one space with missing configuration. | `ValidationException.getErrors()` equals the singleton list containing “The study is required”. Zero gateway calls and zero audit entries added. |
| TC20S-66 | `IntegrationManagementServiceTest.unavailableRisPacsPreventsStudyRead` | writer, `S`, configuration missing or present with INACTIVE or ERROR | `ValidationException.getErrors()` equals the singleton list containing “RIS/PACS is not available”. Zero gateway calls and zero audit entries added. |
| TC20S-67 | `GatewaySimulatorsTest.studyUsesClockAndNamesThreeImages` | Production `RisPacsGatewaySimulator` with the fixed clock from section 1. Call `getStudy("S")`. | Getters return `S`, `SIMULATED`, `2026-11-30` and exactly `[S-IMG-1, S-IMG-2, S-IMG-3]` in order. No service or audit fixture involved. |
| TC20S-68 | `ImagingStudyTest.studyCopiesReferencesAndExposesReadOnlyList` | Construct with ID `S`, modality CT, date 2026-11-29 and mutable list [A, B]. Replace A with X in the source. Attempt to add C through the getter. | Getters retain S, CT, 2026-11-29 and [A, B] after the source edit. Getter mutation throws `UnsupportedOperationException`, and a fresh read still yields [A, B]. No audit. |

**Test-double compilation checks (Q7).** Add `ImagingStudy getStudy(String studyId)` to server `FakeHospitalSystem` as specified in section 2, with study-call recording independent of ping counts. Add `ImagingStudy getStudy(String requester, String studyId)` to client `FakeIntegrationManagementService` as an unused stub following the existing fake's conventions. The reactor must compile both test source sets and pass the pre-existing UC20 client tests. The client stub introduces no new screen behaviour or standalone case.

## 5. Undefined cases and changes to earlier expectations

The [issue body](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/246) also mentions “the other reads”, and the C6 row names the shared helper. Javier's clarification on #246 and approved Q1 option B restrict the new grants to `getTestType`, consistent with the C7 row. TC17S-46 records the resulting collection denials.

Q2 does not specify null constructor arguments or null image elements. Q3–Q4 do not define a gateway failure, a missing study response or ID normalization. No new behavioural expectations are assigned to those inputs. Q5–Q6 concern versions and shared documentation. No earlier expected result changes. TC17S-36–43 remain applicable, and the two Q7 stubs restore compatibility with the new abstract methods.
