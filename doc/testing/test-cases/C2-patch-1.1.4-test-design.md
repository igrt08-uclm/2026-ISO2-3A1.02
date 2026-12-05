# C2 1.1.4 — clinical guidelines of each test type (#300)

Designed by Testing (Adam Gouram) following lesson T.04.

The [Design specification in #300](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/300) (Marcos, 01/12/2026) and the [approved patch plan](../../plans/C2-patch-1.1.4.md) (Q1–Q12) supply all expected results: contracts `IClinicalGuidelineReadService` and `IClinicalGuidelineAdminService` in `common`, `SystemParameterService` and `ConfigurationSeedData.clinicalGuidelines()` in `server-c2-configuration`, and `IU_ConfigureParameters` / `TestTypePanel` in `client-c2-configuration`. Implementation references for structural coverage are `4f2b559`, `8e11fbc`, `a487225`, `455dde4` and `c829426`.

## 1. Parameter classes

| Parameter | Equivalence classes and representatives | Limit Val. | Conjecture (error guessing) |
|---|---|---|---|
| Portal requester (`getClinicalGuidelines`) | Active user with `PATIENT` role and `USE_PATIENT_PORTAL` (`patient`); active with `USE_PATIENT_PORTAL` only (`portal`); active with `PATIENT` role only (`patientNoPortal`); inactive with both (`patientOff`); unknown (`nobody`); `null` | Both requirements met vs. one missing | Role check omitted, permission check omitted, or inactive user allowed |
| Admin requester (`getClinicalGuidelineForAdmin`, `saveClinicalGuideline`) | Active with `CONFIGURE_SYSTEM` (`admin`); active without it (`patient`, `mgarcia`); inactive or unknown | Zero vs. one effective `CONFIGURE_SYSTEM` grant | Portal permission mistaken for admin permission |
| `testTypeId` | `null`; empty `""`; whitespace `"   "`; existing active (`CT-HEAD`, `XRAY-CHEST`, `DEXA-SPINE`); existing deactivated (`CT-HEAD` after deactivation); unknown (`NOPE`) | Length 0, spaces only, existing id | Blank id triggers "There is no test type..." instead of "The test type is required", or deactivated type is rejected on server |
| `guideline` text (`saveClinicalGuideline`) | `null`; empty `""`; whitespace `"   "`; non-blank with surrounding spaces (`"  Repeat in 6 months.  "`); same text saved twice | Empty vs. 1+ non-blank char | Leading/trailing spaces not stripped, blank text stored instead of removed, or second identical save skips `PARAMETER_UPDATED` audit |
| Guideline store map (constructor) | Supplied `Map<String, String>` (8-arg constructor, including a blank value); default empty map (7-arg / 2-arg constructors) | Empty map vs. pre-populated map | Constructor copies map instead of keeping reference (D-030), or blank value in map is returned as present |
| Initial data state (`loadSeedData`) | Empty repositories vs. at least one existing entry | 0 entries vs. 1 entry | Seed guidelines loaded even when data already exists, or `DEXA-SPINE`/`CT-HEAD` accidentally seeded |
| Client guideline service | `null` (6-arg `TestTypePanel` or 4-arg `IU_ConfigureParameters` with non-admin service); non-null `IClinicalGuidelineAdminService` (via `instanceof` in 4-arg or explicit in 5-arg/7-arg) | Absent vs. present service | `NullPointerException` when service is `null`, or field left enabled without service |
| Client selection & edit state | Active test type with/without guideline; new test type; deactivated test type; edited text vs. unchanged (or only outer-space) text; cleared text | Changed vs. unchanged after strip | Unchanged text triggers extra `saveClinicalGuideline` (duplicate audit), or deactivated type allows editing guideline |
| Client service exceptions | `ValidationException` on guideline read or save; `AccessDeniedException` on guideline read or save | First failure | Failed guideline save discards error or forgets to reload; `AccessDeniedException` leaves guideline area enabled |

## 2. Combinations and fixtures

Each test method starts with fresh state (`@BeforeEach`) and exercises a single input/scenario. Audit assertions verify deltas against the audit size recorded before the Act step. A triple denotes `(author, action, targetResource)`.

- **Server (`FakeRoleManagementService`)**: implements `getRoles(String)` and adds three accounts for the portal check:
  - `patient`: active, role `PATIENT`, permission `USE_PATIENT_PORTAL`.
  - `patientNoPortal`: active, role `PATIENT`, no permissions.
  - `patientOff`: inactive, role `PATIENT`, permission `USE_PATIENT_PORTAL`.
  - Reuses existing `portal` (active, `USE_PATIENT_PORTAL`, no `PATIENT` role), `admin` (`CONFIGURE_SYSTEM`), `mgarcia` (active, no permissions) and `nobody` (unknown).
- **Client (`FakeClinicalGuidelineService`)**: extends `FakeSystemParameterService` and implements `IClinicalGuidelineAdminService`, keeping an in-memory `Map<String, String>` of guidelines, counting reads and saves, and allowing tests to inject `ValidationException` or `AccessDeniedException` on guideline read or save independently of `ISystemParameterService`.

## 3. Decision, condition/decision and MC/DC coverage

| Changed decision | Witnesses and independently decisive pairs |
|---|---|
| `checkPortalPermission`: `!hasPermission(req, USE_PATIENT_PORTAL) \|\| !hasPatientRole(req)` | `TC17S-47` (`patient`: F, F → allow) vs. `TC17S-50` (`portal`: F, T → deny) isolates `!hasPatientRole`. `TC17S-47` vs. `TC17S-51` (`patientNoPortal`: T, masked → deny) isolates `!hasPermission`. `TC17S-52`–`54` cover inactive, unknown and `null` requesters. |
| `requireTestType`: `testTypeId == null \|\| testTypeId.isBlank()` | `TC17S-55`/`70` (`null`, masked), `TC17S-56`/`62` (blank/empty, F, T → error), `TC17S-47`/`58` (existing id, F, F → pass). |
| `saveClinicalGuideline`: `guideline == null` and `text.isEmpty()` | `TC17S-65` (`null` → remove/empty), `TC17S-66` (`"   "` → non-null, empty after strip → remove/empty), `TC17S-64` (non-blank → store/present). |
| `storedGuideline`: `Optional.ofNullable(map.get(id)).filter(t -> !t.isBlank())` | `TC17S-47` (present non-blank), `TC17S-48` (absent `null`), `TC17S-73` (present blank string in supplied map → filtered to empty). |
| `TestTypePanel.showGuideline`: `guidelineService != null && selected != null && !denied` | `TC17C-28` (T, T, T → calls service), `TC17C-41` (F, T, T → skips), `TC17C-30` (T, F, T → skips), `TC17C-38` (T, T, F after denial → skips). |
| `TestTypePanel.updateControls`: `editable && guidelineService != null` | `TC17C-28` (T, T → enabled), `TC17C-31` (F, T → disabled on deactivated), `TC17C-41` (T, F → disabled without service). |
| `TestTypePanel.save`: `guidelineService != null && !guideline.equals(loadedGuideline)` | `TC17C-33` (T, T → calls save), `TC17C-34` (T, F → skips save), `TC17C-41` (F, T → skips save). |
| `IU_ConfigureParameters` 4-arg constructor: `service instanceof IClinicalGuidelineAdminService` | `TC17C-42` (true → wires service) vs. `TC17C-41` (false → `null`). |

## 4. Test cases

One JUnit 6 (`org.junit.jupiter`) `@Test` method per ID, one input per case, with `@DisplayName` starting with the case ID.

### 4.1 Server (`SystemParameterServiceTest` and `SeedDataTest`)

| ID | Class and method | Fixture and input | Expected result, audit and postcondition |
|---|---|---|---|
| TC17S-47 | `SystemParameterServiceTest.patientReadsStoredClinicalGuidelineAndAudits` | `CT-HEAD` with guideline `"Follow-up in 6 months."`; requester `patient` | Returns `Optional.of("Follow-up in 6 months.")`; adds `(patient, GUIDELINES_ACCESSED, TEST_TYPE:CT-HEAD)`. |
| TC17S-48 | `SystemParameterServiceTest.patientReadsAbsentClinicalGuidelineAndAudits` | `CT-HEAD` with no guideline; requester `patient` | Returns `Optional.empty()`; adds `(patient, GUIDELINES_ACCESSED, TEST_TYPE:CT-HEAD)`. |
| TC17S-49 | `SystemParameterServiceTest.patientReadsClinicalGuidelineOfDeactivatedTestType` | Deactivated `CT-HEAD` with guideline `"Deactivated guideline"`; requester `patient` | Returns `Optional.of("Deactivated guideline")`; adds `(patient, GUIDELINES_ACCESSED, TEST_TYPE:CT-HEAD)`. |
| TC17S-50 | `SystemParameterServiceTest.portalPermissionWithoutPatientRoleIsDeniedGuidelines` | `CT-HEAD` with guideline; requester `portal` (`USE_PATIENT_PORTAL`, no `PATIENT` role) | Throws `AccessDeniedException`; adds `(portal, PARAMETER_ACCESS_DENIED, TEST_TYPE)`. |
| TC17S-51 | `SystemParameterServiceTest.patientRoleWithoutPortalPermissionIsDeniedGuidelines` | `CT-HEAD` with guideline; requester `patientNoPortal` (`PATIENT`, no `USE_PATIENT_PORTAL`) | Throws `AccessDeniedException`; adds `(patientNoPortal, PARAMETER_ACCESS_DENIED, TEST_TYPE)`. |
| TC17S-52 | `SystemParameterServiceTest.inactivePatientIsDeniedGuidelines` | `CT-HEAD` with guideline; requester `patientOff` (inactive, `PATIENT` + `USE_PATIENT_PORTAL`) | Throws `AccessDeniedException`; adds `(patientOff, PARAMETER_ACCESS_DENIED, TEST_TYPE)`. |
| TC17S-53 | `SystemParameterServiceTest.unknownRequesterIsDeniedGuidelines` | `CT-HEAD` with guideline; requester `nobody` | Throws `AccessDeniedException`; adds `(nobody, PARAMETER_ACCESS_DENIED, TEST_TYPE)`. |
| TC17S-54 | `SystemParameterServiceTest.nullRequesterIsDeniedGuidelinesBeforeValidation` | Blank id `""`; requester `null` | Throws `AccessDeniedException` (permission precedes validation); adds `(null, PARAMETER_ACCESS_DENIED, TEST_TYPE)`. |
| TC17S-55 | `SystemParameterServiceTest.patientGuidelineReadRejectsNullTestTypeId` | Requester `patient`, id `null` | Throws `ValidationException` with `["The test type is required"]`; zero audit entries added. |
| TC17S-56 | `SystemParameterServiceTest.patientGuidelineReadRejectsBlankTestTypeId` | Requester `patient`, id `"   "` | Throws `ValidationException` with `["The test type is required"]`; zero audit entries added. |
| TC17S-57 | `SystemParameterServiceTest.patientGuidelineReadRejectsUnknownTestTypeId` | Requester `patient`, id `"NOPE"` | Throws `ValidationException` with `["There is no test type with the id NOPE"]`; zero audit entries added. |
| TC17S-58 | `SystemParameterServiceTest.adminReadsStoredClinicalGuidelineWithoutAudit` | `CT-HEAD` with guideline `"Admin text"`; requester `admin` | Returns `Optional.of("Admin text")`; zero audit entries added. |
| TC17S-59 | `SystemParameterServiceTest.adminReadsAbsentClinicalGuidelineWithoutAudit` | `CT-HEAD` with no guideline; requester `admin` | Returns `Optional.empty()`; zero audit entries added. |
| TC17S-60 | `SystemParameterServiceTest.adminReadsClinicalGuidelineOfDeactivatedTestType` | Deactivated `CT-HEAD` with guideline `"Still readable"`; requester `admin` | Returns `Optional.of("Still readable")`; zero audit entries added. |
| TC17S-61 | `SystemParameterServiceTest.nonAdminIsDeniedAdminGuidelineRead` | `CT-HEAD` with guideline; requester `patient` | Throws `AccessDeniedException`; adds `(patient, PARAMETER_ACCESS_DENIED, TEST_TYPE)`. |
| TC17S-62 | `SystemParameterServiceTest.adminGuidelineReadRejectsBlankTestTypeId` | Requester `admin`, id `""` | Throws `ValidationException` with `["The test type is required"]`; zero audit entries added. |
| TC17S-63 | `SystemParameterServiceTest.adminGuidelineReadRejectsUnknownTestTypeId` | Requester `admin`, id `"NOPE"` | Throws `ValidationException` with `["There is no test type with the id NOPE"]`; zero audit entries added. |
| TC17S-64 | `SystemParameterServiceTest.adminSavesClinicalGuidelineStrippedAndAudited` | `CT-HEAD`; requester `admin`, text `"  Repeat in 6 months.  "` | Returns `Optional.of("Repeat in 6 months.")`; stored value is stripped; adds `(admin, PARAMETER_UPDATED, TEST_TYPE:CT-HEAD)`. |
| TC17S-65 | `SystemParameterServiceTest.adminClearsClinicalGuidelineWithNull` | `CT-HEAD` with guideline; requester `admin`, text `null` | Returns `Optional.empty()`; subsequent read is empty; adds `(admin, PARAMETER_UPDATED, TEST_TYPE:CT-HEAD)`. |
| TC17S-66 | `SystemParameterServiceTest.adminClearsClinicalGuidelineWithBlankText` | `CT-HEAD` with guideline; requester `admin`, text `"   "` | Returns `Optional.empty()`; subsequent read is empty; adds `(admin, PARAMETER_UPDATED, TEST_TYPE:CT-HEAD)`. |
| TC17S-67 | `SystemParameterServiceTest.adminSavingSameClinicalGuidelineTwiceAuditsBoth` | `CT-HEAD`; requester `admin` saves `"Same text"` twice | Both calls return `Optional.of("Same text")` and add two `(admin, PARAMETER_UPDATED, TEST_TYPE:CT-HEAD)` entries. |
| TC17S-68 | `SystemParameterServiceTest.adminSavesClinicalGuidelineOnDeactivatedTestType` | Deactivated `CT-HEAD`; requester `admin`, text `"Updated while inactive"` | Returns `Optional.of("Updated while inactive")`; adds `(admin, PARAMETER_UPDATED, TEST_TYPE:CT-HEAD)`. |
| TC17S-69 | `SystemParameterServiceTest.nonAdminIsDeniedSavingClinicalGuideline` | `CT-HEAD` with `"Original"`; requester `mgarcia`, text `"Changed"` | Throws `AccessDeniedException`; adds `(mgarcia, PARAMETER_ACCESS_DENIED, TEST_TYPE)`; guideline stays `"Original"`. |
| TC17S-70 | `SystemParameterServiceTest.adminGuidelineSaveRejectsNullTestTypeId` | Requester `admin`, id `null`, text `"Text"` | Throws `ValidationException` with `["The test type is required"]`; zero audit entries added. |
| TC17S-71 | `SystemParameterServiceTest.adminGuidelineSaveRejectsUnknownTestTypeId` | Requester `admin`, id `"NOPE"`, text `"Text"` | Throws `ValidationException` with `["There is no test type with the id NOPE"]`; zero audit entries added. |
| TC17S-72 | `SystemParameterServiceTest.updatingAndDeactivatingTestTypeKeepClinicalGuideline` | `CT-HEAD` with `"Keep me"`; `updateTestType` then `deactivateTestType` | `getTestType` and `getTestTypes` return the updated/deactivated `TestType`; stored guideline remains `"Keep me"`. |
| TC17S-73 | `SystemParameterServiceTest.eightArgumentConstructorUsesGivenGuidelineMapDirectly` | 8-arg constructor with mutable map containing `CT-HEAD -> "Initial"` and `MR-KNEE -> "   "` | Reads `CT-HEAD` as `"Initial"`, filters blank `MR-KNEE` to empty, and `saveClinicalGuideline` mutates the passed map directly. |
| TC17S-74 | `SeedDataTest.seedDataLoadsFourClinicalGuidelinesAndLeavesTwoEmpty` | Empty service; `loadSeedData()` | `XRAY-CHEST`, `MRI-KNEE`, `US-ABDOMEN`, `MAMMO-BILATERAL` have non-blank guidelines; `DEXA-SPINE` and `CT-HEAD` are empty; zero audit entries. |
| TC17S-75 | `SeedDataTest.seedDataDoesNotLoadClinicalGuidelinesWhenDataExists` | Service with one pre-existing `CT-HEAD` (no guideline); `loadSeedData()` | `CT-HEAD` still has no guideline and `XRAY-CHEST` is not created. |

### 4.2 Client (`TestTypePanelTest` and `IU_ConfigureParametersTest`)

| ID | Class and method | Fixture and input | Expected result and postcondition |
|---|---|---|---|
| TC17C-28 | `TestTypePanelTest.selectingActiveTestTypeShowsItsClinicalGuideline` | `FakeClinicalGuidelineService` with `CT-HEAD` guideline `"Follow-up in 6 months."`; select `CT-HEAD` | `"Clinical guidelines"` shows `"Follow-up in 6 months."` and is enabled. |
| TC17C-29 | `TestTypePanelTest.selectingActiveTestTypeWithoutGuidelineShowsEmptyArea` | `FakeClinicalGuidelineService` with no guideline for `MR-KNEE`; select `MR-KNEE` | `"Clinical guidelines"` is empty and enabled. |
| TC17C-30 | `TestTypePanelTest.clickingNewClearsAndEnablesClinicalGuidelines` | Select `CT-HEAD` (with guideline), then click *New* | `"Clinical guidelines"` becomes empty and stays enabled. |
| TC17C-31 | `TestTypePanelTest.selectingDeactivatedTestTypeDisablesClinicalGuidelines` | `XR-HAND` (inactive) with guideline `"Archived text"`; select `XR-HAND` | `"Clinical guidelines"` shows `"Archived text"` and is disabled. |
| TC17C-32 | `TestTypePanelTest.creatingTestTypeWithClinicalGuidelineSavesBoth` | Click *New*, fill valid `CT-CHEST`, enter `"  Repeat in 3 months.  "` in `"Clinical guidelines"`, click *Save* | `createTestType` and `saveClinicalGuideline` called with `"Repeat in 3 months."`; status `"✔ Test type CT-CHEST saved."`; reloaded area shows `"Repeat in 3 months."`. |
| TC17C-33 | `TestTypePanelTest.updatingTestTypeWithChangedGuidelineSavesGuideline` | Select `CT-HEAD` (`"Old"`), change `"Clinical guidelines"` to `"  New text  "`, click *Save* | `saveClinicalGuideline` called once with `"New text"`; status `"✔ Test type CT-HEAD saved."`. |
| TC17C-34 | `TestTypePanelTest.updatingTestTypeWithUnchangedGuidelineSkipsGuidelineSave` | Select `CT-HEAD` (`"Old"`), set `"Clinical guidelines"` to `"  Old  "`, change Name, click *Save* | `updateTestType` called; `saveClinicalGuideline` called **0** times; status `"✔ Test type CT-HEAD saved."`. |
| TC17C-35 | `TestTypePanelTest.clearingClinicalGuidelineSavesEmptyText` | Select `CT-HEAD` (`"Old"`), clear `"Clinical guidelines"` to `"   "`, click *Save* | `saveClinicalGuideline` called once with `""`; status `"✔ Test type CT-HEAD saved."`; reloaded area is empty. |
| TC17C-36 | `TestTypePanelTest.validationErrorOnGuidelineSaveShowsErrorAndKeepsTestTypeSaved` | Select `CT-HEAD`, change Name and `"Clinical guidelines"`, configure `rejectNextGuidelineSave("The test type is required")`, click *Save* | Status `"⚠ The test type is required."`; `updateTestType` succeeded and the updated Name remains after reload. |
| TC17C-37 | `TestTypePanelTest.validationErrorOnGuidelineLoadShowsErrorAndClearsArea` | Configure `rejectNextGuidelineRead("There is no test type with the id CT-HEAD")`; select `CT-HEAD` | Status `"⚠ There is no test type with the id CT-HEAD."`; `"Clinical guidelines"` is empty. |
| TC17C-38 | `TestTypePanelTest.accessDeniedOnGuidelineLoadDisablesScreen` | Configure `denyGuidelineRead()`; select `CT-HEAD` | Status `"⚠ You do not have permission to configure the system."`; `"Clinical guidelines"` and all buttons except *Back* are disabled. |
| TC17C-39 | `TestTypePanelTest.accessDeniedOnGuidelineSaveDisablesScreen` | Select `CT-HEAD`, edit `"Clinical guidelines"`, configure `denyGuidelineSave()`, click *Save* | Status `"⚠ You do not have permission to configure the system."`; `"Clinical guidelines"` and all buttons except *Back* are disabled. |
| TC17C-40 | `TestTypePanelTest.clinicalGuidelinesMnemonicAndTabTraversalAreConfigured` | Open screen with `FakeClinicalGuidelineService` | Label `"Clinical guidelines"` has mnemonic `KeyEvent.VK_G` linked to `txtGuidelines`; `txtGuidelines` delegates `FORWARD_TRAVERSAL_KEYS` and `BACKWARD_TRAVERSAL_KEYS` (`areFocusTraversalKeysSet` is false for both, per `c829426`). |
| TC17C-41 | `IU_ConfigureParametersTest.fourArgConstructorWithoutGuidelineServiceDisablesField` | 4-arg constructor with plain `FakeSystemParameterService`; select `CT-HEAD`, click *Save* | `"Clinical guidelines"` is empty and disabled; `updateTestType` succeeds with no guideline error. |
| TC17C-42 | `IU_ConfigureParametersTest.fourArgConstructorDetectsGuidelineServiceViaInstanceof` | 4-arg constructor with `FakeClinicalGuidelineService` (`CT-HEAD` → `"Via instanceof"`); select `CT-HEAD` | `"Clinical guidelines"` shows `"Via instanceof"` and is enabled. |
| TC17C-43 | `IU_ConfigureParametersTest.fiveArgConstructorUsesExplicitGuidelineService` | 5-arg constructor with plain `FakeSystemParameterService` and separate `FakeClinicalGuidelineService` (`CT-HEAD` → `"Explicit"`); select `CT-HEAD` | `"Clinical guidelines"` shows `"Explicit"` and is enabled. |

## 5. Undefined cases and notes

- `common` adds only the two interfaces (`IClinicalGuidelineReadService`, `IClinicalGuidelineAdminService`) with no executable code; no standalone `common` unit tests are required.
- Maximum length of a clinical guideline text is not specified in #300 or AN-C6 D74, so no length-rejection expectation is asserted.
- The seed texts in `ConfigurationSeedData.clinicalGuidelines()` are illustrative examples proposed to Marcos and Adam in the PR (plan Q7); `TC17S-74` verifies which four test types have non-blank guidelines and which two are empty without coupling to exact phrasing.
- Manual visual verification (E-27) of the Swing form (`TestTypePanel` inside `IU_ConfigureParameters`) is performed after automated tests pass to check layout, scroll pane, `Alt+G`, `Tab` traversal, and capture screenshots for the PR.
