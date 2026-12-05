# C2 1.1.5 — internal imaging reader for validated reports of UC03 (#338)

Designed by Testing (Adam Gouram) following lesson T.04.

The [approved patch plan](../../plans/C2-patch-1.1.5.md) (Q1–Q10), the [issue #338](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/338), and the [C6 design](../../plans/C6-design.md) (Iteration 8, D70 and UC03 C2 dependency contract) supply the expected results for `IValidatedReportImagingReader.readStudyForValidatedReport` in `IntegrationManagementService`. Implementation references for structural coverage are `8f352c3` and `b4f2ee0`.

## 1. Parameter classes

| Parameter | Equivalence classes and representatives | Limit Val. | Conjecture (error guessing) |
|---|---|---|---|
| `requester` | Active patient without `WRITE_REPORTS` (`patient`); unknown user with no permissions (`nobody`) | Zero `WRITE_REPORTS` grants | `readStudyForValidatedReport` accidentally reuses the `WRITE_REPORTS` check from `getStudy` or audits `INTEGRATION_ACCESS_DENIED` |
| `studyId` | `null`; empty string `""`; whitespace only `"   "`; non-blank study id (`"S-100"`) | Length 0, spaces only, non-blank id | Null dereference, blank id reaches RIS/PACS, or blank id returns `Optional.empty()` instead of `ValidationException` when RIS/PACS is unavailable |
| RIS/PACS configuration | Missing (no seed); present with `INACTIVE`; present with `ERROR`; present with `ACTIVE` | Absent vs. present, `ACTIVE` vs. non-`ACTIVE` | Missing configuration throws `NullPointerException`, or any stored configuration is treated as `ACTIVE` |
| RIS/PACS gateway outcome | Returns a valid `ImagingStudy`; throws a `RuntimeException` (`IllegalStateException`); returns `null` | Present study vs. `null` vs. runtime failure | Runtime exception propagates instead of returning `Optional.empty()`, or `null` study is audited or wrapped in `Optional.of(null)` |
| Service wiring | 7-arg constructor with fake `IRisPacsGateway`; 3-arg constructor with `loadSeedData()` and default `RisPacsGatewaySimulator` | Default simulator vs. injected double | 3-arg constructor fails to seed `ACTIVE` RIS/PACS or fails to expose `IValidatedReportImagingReader` |
| Existing `getStudy` | Active patient without `WRITE_REPORTS` (`patient`), `ACTIVE` RIS/PACS, valid `studyId` | — | Patch weakens `getStudy` by removing its `WRITE_REPORTS` check or denial audit |

## 2. Combinations and fixtures

Each test method starts with fresh state (`@BeforeEach`) and exercises a single input/scenario. Audit assertions verify deltas against the audit size recorded before the Act step. A triple denotes `(author, action, targetResource)`.

- **`IntegrationManagementServiceTest.ValidatedReportImagingReaderTests` (`@Nested`)**:
  - Uses the existing `IntegrationManagementService` fixture (7-arg constructor with `InMemoryConfigurationRepository`, `FakeRoleManagementService`, `RecordingAuditRecorder`, and `FakeHospitalSystem` doubles), invoked through the `IValidatedReportImagingReader` contract reference.
  - Reuses `patient` (active, `PATIENT` role and `USE_PATIENT_PORTAL`, no `WRITE_REPORTS`) and `nobody` (unknown, no permissions) from `FakeRoleManagementService`.
  - For gateway failure and `null`-return cases, constructs `IntegrationManagementService` with a local `FakeHospitalSystem` subclass whose `getStudy(String)` records the requested ID and either throws `IllegalStateException` or returns `null`.
  - For the default wiring case (`TC20S-71`), constructs `IntegrationManagementService` with the 3-arg constructor and calls `loadSeedData()` so RIS/PACS is `ACTIVE` with `RisPacsGatewaySimulator`.

## 3. Decision, condition/decision and MC/DC coverage

| Changed decision | Witnesses and independently decisive pairs |
|---|---|
| `studyId == null \|\| studyId.isBlank()` | `TC20S-72` (`null`, masked) vs. `TC20S-69` (`"S-100"`, F, F → pass) isolates `studyId == null` under short-circuit masking. `TC20S-74` (`"   "`, F, T → error) vs. `TC20S-69` (`"S-100"`, F, F → pass) isolates `studyId.isBlank()`. `TC20S-73` (`""`) covers the length-zero boundary; `TC20S-75` verifies Q6 precedence over missing RIS/PACS. |
| `configuration == null \|\| configuration.getStatus() != IntegrationStatus.ACTIVE` | `TC20S-76` (`null`, masked) vs. `TC20S-69` (`ACTIVE`, F, F → proceed) isolates `configuration == null` under short-circuit masking. `TC20S-77` (`INACTIVE`, F, T → empty) vs. `TC20S-69` (`ACTIVE`, F, F → proceed) isolates `status != ACTIVE`. `TC20S-78` (`ERROR`) covers the remaining enum value. |
| `try { risPacs.getStudy(studyId) } catch (RuntimeException e)` | `TC20S-69` (normal return) vs. `TC20S-79` (`IllegalStateException` caught → `Optional.empty()`, no audit). |
| `study == null` | `TC20S-69` (non-null study → audit and `Optional.of(study)`) vs. `TC20S-80` (`null` study → `Optional.empty()`, no audit). |

## 4. Test cases

One JUnit 6 (`org.junit.jupiter`) `@Test` method per ID, one input per case, with `@DisplayName` starting with the case ID. All reads leave the integration repository unchanged.

| ID | Class and method | Fixture and input | Expected result, audit and postcondition |
|---|---|---|---|
| TC20S-69 | `IntegrationManagementServiceTest.patientReadsStudyForValidatedReportAndAuditsAccess` | `IValidatedReportImagingReader` reference; RIS/PACS `ACTIVE`; requester `patient` (no `WRITE_REPORTS`), `studyId = "S-100"` | Returns `Optional` with gateway study (`S-100`, `CT`, `2026-11-29`, `[A, B, C]`); gateway called once with `"S-100"`; adds exactly one `(patient, STUDY_ACCESSED, STUDY:S-100)`; no `INTEGRATION_ACCESS_DENIED`; repository unchanged. |
| TC20S-70 | `IntegrationManagementServiceTest.requesterWithoutPermissionsReadsStudyForValidatedReport` | RIS/PACS `ACTIVE`; requester `nobody` (unknown, no permissions), `studyId = "S-100"` | No permission check in C2: returns `Optional` with study `S-100`; gateway called once with `"S-100"`; adds exactly one `(nobody, STUDY_ACCESSED, STUDY:S-100)`; no `INTEGRATION_ACCESS_DENIED`. |
| TC20S-71 | `IntegrationManagementServiceTest.threeArgConstructorWithSeedDataReadsSimulatedStudy` | 3-arg `IntegrationManagementService` + `loadSeedData()`; requester `patient`, `studyId = "S-100"` | Returns `Optional` with simulated study (`S-100`, `SIMULATED`, references `[S-100-IMG-1, S-100-IMG-2, S-100-IMG-3]`); adds exactly one `(patient, STUDY_ACCESSED, STUDY:S-100)`. |
| TC20S-72 | `IntegrationManagementServiceTest.readStudyForValidatedReportRejectsNullStudyId` | RIS/PACS `ACTIVE`; requester `patient`, `studyId = null` | Throws `ValidationException` with `["The study is required"]`; zero gateway calls; zero audit entries added. |
| TC20S-73 | `IntegrationManagementServiceTest.readStudyForValidatedReportRejectsEmptyStudyId` | RIS/PACS `ACTIVE`; requester `patient`, `studyId = ""` | Throws `ValidationException` with `["The study is required"]`; zero gateway calls; zero audit entries added. |
| TC20S-74 | `IntegrationManagementServiceTest.readStudyForValidatedReportRejectsBlankStudyId` | RIS/PACS `ACTIVE`; requester `patient`, `studyId = "   "` | Throws `ValidationException` with `["The study is required"]`; zero gateway calls; zero audit entries added. |
| TC20S-75 | `IntegrationManagementServiceTest.readStudyForValidatedReportValidatesBlankIdBeforeAvailability` | RIS/PACS missing (no seed); requester `patient`, `studyId = "   "` | Follows Q6 order: throws `ValidationException` with `["The study is required"]` (not `Optional.empty()`); zero gateway calls; zero audit entries added. |
| TC20S-76 | `IntegrationManagementServiceTest.readStudyForValidatedReportReturnsEmptyWhenRisPacsMissing` | RIS/PACS missing (no seed); requester `patient`, `studyId = "S-100"` | Returns `Optional.empty()`; zero gateway calls; zero audit entries added. |
| TC20S-77 | `IntegrationManagementServiceTest.readStudyForValidatedReportReturnsEmptyWhenRisPacsInactive` | RIS/PACS saved as `INACTIVE` (disabled); requester `patient`, `studyId = "S-100"` | Returns `Optional.empty()`; zero gateway calls; zero audit entries added. |
| TC20S-78 | `IntegrationManagementServiceTest.readStudyForValidatedReportReturnsEmptyWhenRisPacsInError` | RIS/PACS saved with status `ERROR`; requester `patient`, `studyId = "S-100"` | Returns `Optional.empty()`; zero gateway calls; zero audit entries added. |
| TC20S-79 | `IntegrationManagementServiceTest.readStudyForValidatedReportReturnsEmptyWhenGatewayThrows` | RIS/PACS `ACTIVE`; gateway throws `IllegalStateException("RIS/PACS down")`; requester `patient`, `studyId = "S-100"` | Returns `Optional.empty()`; gateway called once with `"S-100"`; zero audit entries added. |
| TC20S-80 | `IntegrationManagementServiceTest.readStudyForValidatedReportReturnsEmptyWhenGatewayReturnsNull` | RIS/PACS `ACTIVE`; gateway returns `null`; requester `patient`, `studyId = "S-100"` | Returns `Optional.empty()`; gateway called once with `"S-100"`; zero audit entries added. |
| TC20S-81 | `IntegrationManagementServiceTest.getStudyStillRequiresWriteReportsForPatient` | RIS/PACS `ACTIVE`; call `getStudy("patient", "S-100")` | Regression check (Q8): throws `AccessDeniedException`; adds exactly one `(patient, INTEGRATION_ACCESS_DENIED, INTEGRATION)`; zero gateway calls. |

## 5. Undefined cases and open questions

- **Provisional decisions awaiting owner/coordinator confirmation:** in `doc/plans/C2-patch-1.1.5.md`, answers Q1 and Q3–Q7 (package, signature, no C2 permission check, audit action/resource, check order, and empty result on gateway failure/`null`) are marked *(provisional)* pending Design confirmation by Marcos (owner of C2, D-036) in the pull request, and Q10 versions (`common` `1.24.0-SNAPSHOT`, `server-c2-configuration` `1.1.5-SNAPSHOT`) await Coordinator confirmation by Ignacio. If Design changes any of Q3–Q7, the corresponding expectations above will be updated before the code.
- **Unspecified inputs (not asserted):** neither #338 nor `doc/plans/C2-patch-1.1.5.md` specifies behaviour for a `null` or blank `requester`, whitespace normalization around a non-blank `studyId`, or a non-`RuntimeException` `Throwable` from the gateway. No expectation is asserted for those inputs.
- **No changes to earlier expectations:** `TC20S-01`–`TC20S-68` and all existing `common` and `server-c2-configuration` tests remain unchanged. `IValidatedReportImagingReader` in `common` is a pure interface with no default methods or new domain types, so no new test class is added to `common`.
