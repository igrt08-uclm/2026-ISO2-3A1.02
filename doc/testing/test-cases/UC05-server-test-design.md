# Test design · UC05 – Server (C6 v1.3.0) · #279 – Follow-ups and clinical guidelines

T.04 test design for `PatientFollowUpService` (`server/c6-portal/src/test/java/es/uclm/esi/iso2/server/portal/service/PatientFollowUpServiceTest.java`) and the UC05 common views `PatientFollowUpView` and `PatientFollowUpNeedView` (`common/src/test/java/es/uclm/esi/iso2/common/portal/domain/`). Each `TC05S` row maps to one JUnit 6 method (`org.junit.jupiter`) with `@DisplayName` starting with its ID and a single input per case.

**Sources:**
- **Requirements:** `#277` (UC05 parent issue), `#279` (UC05 server sub-issue, including Design's comment of 02/12/2026), `#300` (C2 v1.1.4 clinical guidelines patch, including Design's specification comment).
- **Analysis:** `doc/analysis/AN-C6-DECISIONS.md` (D46–D48, D68–D70, D73–D75), `doc/analysis/UC05-follow-up-guidelines-sequence.puml`.
- **Design:** `doc/plans/C6-design.md` (general domain rules lines 178–193; Iteration 8 Q&A lines 294–300; UC05 section lines 332–350), `doc/design/common/C6-common.puml` (lines 117–139), `doc/design/C6-server-design.puml` (lines 61–64, 127–128, 138–145, 213–221).
- **Server plan:** `doc/plans/UC05-server.md` (Q1–Q16 and *Cases to cover*).
- **C4 dependency contract & precedent:** `doc/testing/test-cases/C4-patch-1.1.2-test-design.md` (`IPatientFollowUpReadService`, `#320`).

**Fixtures:** Unit tests use hand-written doubles for `IPatientFollowUpReadService` (C4), `IClinicalGuidelineReadService` (C2 `#300`), `ISystemParameterService` (C2), `IRoleManagementService` (C1), and a recording `IAuditRecorder` (C6 audit). Default authorized user: `patient1` (active, `PATIENT` role, `USE_PATIENT_PORTAL` permission, linked to `P-0001`). Additional C1 users: `physician1` (active, `PHYSICIAN` role, no `USE_PATIENT_PORTAL`), `portalStaff` (active, `PHYSICIAN` role + `USE_PATIENT_PORTAL`, no `PATIENT` role), `inactivePatient` (inactive, `PATIENT` role + `USE_PATIENT_PORTAL`, linked to `P-0001`), `unlinkedPatient` (active, `PATIENT` role + `USE_PATIENT_PORTAL`, `linkedPatientId = null`), `blankLinkedPatient` (active, `PATIENT` role + `USE_PATIENT_PORTAL`, `linkedPatientId = "   "`). Fixed reference date for sample C4 schedules: `2026-12-01`. C4's internal date/status filtering (`today - 1` / `today` / `today + 1` for `PENDING` and `BOOKED`) is already verified in `C4-patch-1.1.2-test-design.md` (`TC4P-08`–`TC4P-16`); here C6 verifies its own authorization, linked-patient resolution, delegation, mapping, enrichment, and auditing.

---

## 1. Parameters and testing values

| Operation / Class | Parameter or state | Equivalence classes | Boundary values (Limit Val.) | Error guessing (Conjeture) |
|---|---|---|---|---|
| Both operations (`getMyFollowUps`, `getClinicalGuidelines`) | `requester` permission & account status (`IRoleManagementService`) | Active with `PATIENT` + `USE_PATIENT_PORTAL`; active without `USE_PATIENT_PORTAL`; active with `USE_PATIENT_PORTAL` without `PATIENT` role; inactive with both; `null` requester | `null` requester; inactive account; role list without `PATIENT` | Checking only `USE_PATIENT_PORTAL` without checking `PATIENT` role; skipping `ACCESS_DENIED` audit on `null`/inactive requester; validating `testTypeId` before checking authorization on `getClinicalGuidelines`. |
| `getMyFollowUps` | Linked patient ID (`getLinkedPatientId`) | Valid non-blank ID (`"P-0001"`); `null`; whitespace-only (`"   "`) | `null`; whitespace-only `"   "` | Whitespace-only ID bypassing a `null`-only check; auditing `FOLLOW_UPS_ACCESSED` when linked-patient validation fails; calling C4 before checking linked patient. |
| `getMyFollowUps` | C4 `getOpenFollowUpSchedules` result | Empty list; 1 follow-up order with 0 open needs; 1 follow-up order with mixed `PENDING` and `BOOKED` needs; multiple orders across test types; C4 throws `AccessDeniedException` or `ValidationException` | 0 orders; 0 open needs on an order; `recurrenceIntervalMonths = 1`; multiple orders | Dropping a follow-up order whose `openNeeds` list is empty; skipping `FOLLOW_UPS_ACCESSED` when the follow-up list is empty; mapping `PENDING` as `booked = true` or `BOOKED` as `booked = false`; recording `FOLLOW_UPS_ACCESSED` when C4 throws. |
| `getMyFollowUps` | C2 `ISystemParameterService.getTestType` | Known test type returning name; unknown test type (`ValidationException` → `""`); denied catalogue read (`AccessDeniedException` propagated) | 1 test type; multiple distinct test types; missing test type | Passing wrong `testTypeId` to C2; dropping the order or failing on `ValidationException`; swallowing `AccessDeniedException` from C2; auditing `FOLLOW_UPS_ACCESSED` when C2 denies access. |
| `getClinicalGuidelines` | Linked patient & follow-up ownership (D74) | Linked patient with follow-ups; unlinked patient (`linkedPatientId = null`) with no follow-ups; linked patient requesting a test type not in their follow-ups | No linked patient (`null`); 0 follow-up orders | Requiring a linked patient or an own follow-up order to read general clinical guidelines (contradicting D74 and `C6-design.md:343`). |
| `getClinicalGuidelines` | `testTypeId` and C2 `IClinicalGuidelineReadService` result | Known type with guidelines (`Optional.of(text)`); known type without guidelines (`Optional.empty()`); known type with blank text (`Optional.of("   ")` returned unchanged); `null`; blank (`"   "`); unknown (`"TT-9999"`) | `null`; whitespace-only `"   "`; unknown ID; `Optional.empty()`; blank guideline `"   "` | Emitting a duplicate `GUIDELINES_ACCESSED` audit in C6 when C2 already records it once (`C6-design.md:348`, `#300`); trimming or converting blank guideline text to `Optional.empty()`; converting `Optional.empty()` into a `ValidationException`. |
| `PatientFollowUpView` | Constructor arguments (`orderId`, `testTypeId`, `testTypeName`, `recurrenceIntervalMonths`, `openNeeds`) | Non-empty `openNeeds`; empty `openNeeds`; mutated caller list; `null` list; list with `null` element | `List.of()` (0 open needs); `recurrenceIntervalMonths = 1`; `null` list; `[null]` | Swapping `orderId` and `testTypeId` or `testTypeName` in accessors; exposing mutable backing list; accepting `null` list or `null` element. |
| `PatientFollowUpNeedView` | Constructor arguments (`dueDate`, `booked`) | `booked = true`; `booked = false` | Boolean boundaries `true` and `false` | Inverting `isBooked()`. |

---

## 2. Combination of values

- **Theoretical maximum (Cartesian product of finite equivalence classes):**
  - `getMyFollowUps`: 5 requester/auth states × 3 linked-patient states × 6 C4 schedule outcomes × 3 C2 catalogue outcomes = **270** combinations (input strings, dates, and schedule counts are unbounded).
  - `getClinicalGuidelines`: 5 requester/auth states × 3 linked-patient/ownership states × 6 `testTypeId`/C2 outcomes = **90** combinations (strings unbounded).
  - Common views: `PatientFollowUpView` (5 `openNeeds` states) + `PatientFollowUpNeedView` (2 `booked` states) = **7** combinations.
  - **Total finite theoretical maximum:** 270 + 90 + 7 = **367** combinations (excluding unbounded string/date domains).
- **Reduction strategy (each-use + pairwise operation × auth + ordered precedence):**
  - **Pairwise operation × authorization** covers every denial reason (`no permission`, `no PATIENT role`, `inactive`) on both operations (`TC05S-01`–`TC05S-04`, `TC05S-13`–`TC05S-16`), plus precedence of authorization over `testTypeId` validation (`TC05S-16`).
  - **Each-use isolation** covers linked-patient guards (`null` and `"   "` in `TC05S-05`–`TC05S-06`), empty list (`TC05S-07`), zero open needs (`TC05S-08`), mixed `PENDING`/`BOOKED` mapping (`TC05S-09`), multiple orders (`TC05S-10`), C4 exception propagation (`TC05S-11`–`TC05S-12`), C2 catalogue enrichment fallback and access denial (`TC05S-28`–`TC05S-29`), C2 guideline present/absent/blank (`TC05S-17`–`TC05S-18`, `TC05S-33`), D74 no-linked-patient / non-owned test type (`TC05S-19`–`TC05S-20`), and `testTypeId` validation (`null`, `"   "`, unknown in `TC05S-21`–`TC05S-23`).
  - **Common DTO views** are tested directly in `TC05S-24`–`TC05S-27` and `TC05S-30`–`TC05S-32`.
  - **Selected finite suite:** **33 automated cases** (26 service cases + 7 common view cases).

---

## 3. Coverage (white box)

Decision targets use the last two digits of `TC05S` IDs.

| Decision | True | False |
|---|---|---|
| `getMyFollowUps`: `hasPermission(requester, USE_PATIENT_PORTAL)` | 02, 05–12, 28–29 | 01, 03, 04 |
| `getMyFollowUps`: `hasPatientRole(requester)` | 05–12, 28–29 | 02 |
| `getMyFollowUps`: `patientId == null \|\| patientId.isBlank()` | 05 (`null`), 06 (`"   "`) | 07–12, 28–29 |
| `getMyFollowUps`: C4 returns empty schedule list | 07 | 08–10, 28–29 |
| `getMyFollowUps`: Order has zero open needs | 08, 10, 28 | 09, 10 |
| `getMyFollowUps`: `need.getStatus() == SchedulingNeedStatus.BOOKED` | 09, 10 | 09 |
| `getMyFollowUps`: C4 throws exception | 11 (`AccessDeniedException`), 12 (`ValidationException`) | 07–10, 28–29 |
| `getMyFollowUps`: C2 `getTestType` throws exception | 28 (`ValidationException` → `""`), 29 (`AccessDeniedException` propagated) | 08–10 |
| `getClinicalGuidelines`: `hasPermission(requester, USE_PATIENT_PORTAL)` | 14, 17–23, 33 | 13, 15, 16 |
| `getClinicalGuidelines`: `hasPatientRole(requester)` | 17–23, 33 | 14 |
| `getClinicalGuidelines`: C2 returns present vs empty `Optional` | 17, 19, 20, 33 (blank unchanged) | 18 |
| `getClinicalGuidelines`: `testTypeId` blank or unknown (`ValidationException`) | 21 (`null`), 22 (`"   "`), 23 (`"TT-9999"`) | 17–20, 33 |
| `PatientFollowUpView`: `List.copyOf(openNeeds)` rejects `null` list or `null` element | 31 (`null` list), 32 (`null` element) | 24, 25, 30 |

**Condition/decision and MC/DC:**
- For portal access `!hasPermission(requester, USE_PATIENT_PORTAL) || !hasPatientRole(requester)`: `(T, —)` is isolated by `01, 03, 04, 13, 15, 16`; `(F, T)` is isolated by `02, 14`; `(F, F)` is covered by `05–12, 17–23, 28–29, 33`.
- For linked-patient check `patientId == null || patientId.isBlank()`: `(T, —)` is isolated by `05`; `(F, T)` is isolated by `06`; `(F, F)` is covered by `07–12, 28–29`.
- For `testTypeId` validation (`null`, blank, unknown): each branch is isolated individually in `21`, `22`, and `23`.

---

## 4. Test cases

**Conventions:**
- **Deny** means throwing `AccessDeniedException` for the given `requester`, recording exactly one C6 audit entry `(requester, "ACCESS_DENIED", "USE_PATIENT_PORTAL")`, and making **no** downstream C4 or C2 calls.
- **VE** means throwing `ValidationException` containing the exact stated message, with **no** C6 audit entry.
- **Follow-up access audit** means recording one C6 `FOLLOW_UPS_ACCESSED` event for `requester` with exact target `"PATIENT:P-0001"` (Design decision in `#279`, 02/12/2026).
- Every row tests **one** input/trigger.

### `PatientFollowUpServiceTest` (`es.uclm.esi.iso2.server.portal.service`)

| ID | Operation | Preconditions | Input | Expected result & postconditions | Source | JUnit method |
|---|---|---|---|---|---|---|
| TC05S-01 | `getMyFollowUps` | `physician1` is active without `USE_PATIENT_PORTAL`. | `requester = "physician1"` | **Deny** (`AccessDeniedException` for `"physician1"`; 1 C6 audit `("physician1", "ACCESS_DENIED", "USE_PATIENT_PORTAL")`). `getLinkedPatientId`, C4 and C2 are not called. | `C6-design.md:179,296,343`; `C6-server-design.puml:214-215`; `AN-C6-DECISIONS.md:195-198` (D69); `#279` | `deniesFollowUpsWithoutPortalPermission` |
| TC05S-02 | `getMyFollowUps` | `portalStaff` is active with `USE_PATIENT_PORTAL` and only `PHYSICIAN` role (no `PATIENT` role). | `requester = "portalStaff"` | **Deny** (`AccessDeniedException` for `"portalStaff"`; 1 C6 audit `("portalStaff", "ACCESS_DENIED", "USE_PATIENT_PORTAL")`). `getLinkedPatientId`, C4 and C2 are not called. | `C6-design.md:343,350`; `C6-server-design.puml:214-215`; `C4-patch-1.1.2-test-design.md:49` | `deniesFollowUpsWithoutPatientRole` |
| TC05S-03 | `getMyFollowUps` | `inactivePatient` is inactive, has `PATIENT` role and `USE_PATIENT_PORTAL`, linked to `P-0001`. | `requester = "inactivePatient"` | **Deny** (`AccessDeniedException` for `"inactivePatient"`; 1 C6 audit `("inactivePatient", "ACCESS_DENIED", "USE_PATIENT_PORTAL")`). `getLinkedPatientId`, C4 and C2 are not called. | `C6-design.md:179,343`; `C4-patch-1.1.2-test-design.md:46` | `deniesFollowUpsForInactivePatient` |
| TC05S-04 | `getMyFollowUps` | Standard C1 double. | `requester = null` | **Deny** (`AccessDeniedException` for `null`; 1 C6 audit `(null, "ACCESS_DENIED", "USE_PATIENT_PORTAL")`). `getLinkedPatientId`, C4 and C2 are not called. | `C6-design.md:179,343`; `C4-patch-1.1.2-test-design.md:48` | `deniesFollowUpsForNullRequester` |
| TC05S-05 | `getMyFollowUps` | `unlinkedPatient` has `PATIENT` + `USE_PATIENT_PORTAL`, `getLinkedPatientId` returns `null`. | `requester = "unlinkedPatient"` | **VE:** `"No patient record is linked to this user account"`. No C6 audit; C4 and C2 are not called. | `C6-design.md:190-192,343`; `AN-C6-DECISIONS.md:155` (D48) | `rejectsFollowUpsWhenLinkedPatientIsNull` |
| TC05S-06 | `getMyFollowUps` | `blankLinkedPatient` has `PATIENT` + `USE_PATIENT_PORTAL`, `getLinkedPatientId` returns `"   "`. | `requester = "blankLinkedPatient"` | **VE:** `"No patient record is linked to this user account"`. No C6 audit; C4 and C2 are not called. | `C6-design.md:190-192,343`; `C4-patch-1.1.2-test-design.md:51` | `rejectsFollowUpsWhenLinkedPatientIsBlank` |
| TC05S-07 | `getMyFollowUps` | `patient1` linked to `P-0001`; C4 returns `List.of()`. | `requester = "patient1"` | Returns empty list `[]`. Calls C4 `getOpenFollowUpSchedules("patient1")` once; does not call C2; records 1 **Follow-up access audit** (`FOLLOW_UPS_ACCESSED`) for `patient1` / `P-0001`. | `C6-design.md:343,350`; `UC05-follow-up-guidelines-sequence.puml:27,31-33`; `#277`; `#279` (#1) | `returnsEmptyListAndAuditsWhenPatientHasNoFollowUps` |
| TC05S-08 | `getMyFollowUps` | `patient1` (`P-0001`); C4 returns 1 `OpenFollowUpSchedule` (`ORD-0001`, `TT-01`, `recurrenceIntervalMonths = 6`, `openNeeds = []`); C2 `getTestType` returns `TestType("TT-01", "Chest X-Ray", ...)`. | `requester = "patient1"` | Returns 1 `PatientFollowUpView` with `orderId = "ORD-0001"`, `testTypeId = "TT-01"`, `testTypeName = "Chest X-Ray"`, `recurrenceIntervalMonths = 6`, `openNeeds = []`. Records 1 **Follow-up access audit**. | `C6-design.md:343,350`; `C6-common.puml:117-125`; `C6-server-design.puml:139,141` | `retainsFollowUpOrderWithNoOpenNeeds` |
| TC05S-09 | `getMyFollowUps` | `patient1` (`P-0001`); C4 returns `ORD-0001` (`TT-01`, interval `3`) with 3 open needs: `2026-11-30` (`PENDING`), `2026-12-01` (`BOOKED`), `2026-12-15` (`PENDING`); C2 returns `"Chest X-Ray"`. | `requester = "patient1"` | Returns 1 `PatientFollowUpView` (`ORD-0001`, `TT-01`, `"Chest X-Ray"`, `3`) whose `openNeeds` has 3 `PatientFollowUpNeedView` items in C4 order: `(2026-11-30, booked=false)`, `(2026-12-01, booked=true)`, `(2026-12-15, booked=false)`. Calls C2 `getTestType("patient1", "TT-01")`. Records 1 **Follow-up access audit**. | `C6-design.md:298,343,347`; `C6-common.puml:117-132`; `AN-C6-DECISIONS.md:217-221` (D73); `#279` (#4) | `mapsFollowUpOrderAndOpenNeedsWithBookedState` |
| TC05S-10 | `getMyFollowUps` | `patient1` (`P-0001`); C4 returns 2 schedules: `ORD-0001` (`TT-01`, interval `1`, 1 `BOOKED` need `2026-12-10`) and `ORD-0002` (`TT-02`, interval `12`, 0 open needs); C2 maps `TT-01` → `"Chest X-Ray"`, `TT-02` → `"MRI Brain"`. | `requester = "patient1"` | Returns 2 `PatientFollowUpView` items in C4 order matching each order's `orderId`, `testTypeId`, enriched `testTypeName`, `recurrenceIntervalMonths` (`1` and `12`), and `openNeeds` (1 booked need vs empty). Records exactly 1 **Follow-up access audit**. | `C6-design.md:343`; `C6-common.puml:117-132`; `UC05-follow-up-guidelines-sequence.puml:24-27`; `#279` (#4) | `mapsMultipleFollowUpOrdersAndEnrichesEachTestTypeName` |
| TC05S-11 | `getMyFollowUps` | `patient1` (`P-0001`); C4 `getOpenFollowUpSchedules` throws `AccessDeniedException("patient1")`. | `requester = "patient1"` | Propagates `AccessDeniedException`; C2 is not called; no C6 `FOLLOW_UPS_ACCESSED` audit is recorded. | `C6-design.md:343,347`; `C6-server-design.puml:139` | `propagatesAccessDeniedFromFollowUpReadServiceWithoutAuditingAccess` |
| TC05S-12 | `getMyFollowUps` | `patient1` (`P-0001`); C4 `getOpenFollowUpSchedules` throws `ValidationException("No patient record is linked to this user account")`. | `requester = "patient1"` | Propagates `ValidationException`; C2 is not called; no C6 `FOLLOW_UPS_ACCESSED` audit is recorded. | `C6-design.md:343,347`; `C6-server-design.puml:139` | `propagatesValidationExceptionFromFollowUpReadServiceWithoutAuditingAccess` |
| TC05S-13 | `getClinicalGuidelines` | `physician1` is active without `USE_PATIENT_PORTAL`; C2 has guidelines for `"TT-01"`. | `requester = "physician1"`, `testTypeId = "TT-01"` | **Deny** (`AccessDeniedException` for `"physician1"`; 1 C6 audit `("physician1", "ACCESS_DENIED", "USE_PATIENT_PORTAL")`). C2 `IClinicalGuidelineReadService` is not called. | `C6-design.md:179,296,343`; `C6-server-design.puml:214-215`; `AN-C6-DECISIONS.md:195-198` (D69); `#279` | `deniesGuidelinesWithoutPortalPermission` |
| TC05S-14 | `getClinicalGuidelines` | `portalStaff` is active with `USE_PATIENT_PORTAL` and only `PHYSICIAN` role; C2 has guidelines for `"TT-01"`. | `requester = "portalStaff"`, `testTypeId = "TT-01"` | **Deny** (`AccessDeniedException` for `"portalStaff"`; 1 C6 audit `("portalStaff", "ACCESS_DENIED", "USE_PATIENT_PORTAL")`). C2 `IClinicalGuidelineReadService` is not called. | `C6-design.md:343,350`; `C6-server-design.puml:214-215` | `deniesGuidelinesWithoutPatientRole` |
| TC05S-15 | `getClinicalGuidelines` | `inactivePatient` is inactive with `PATIENT` + `USE_PATIENT_PORTAL`. | `requester = "inactivePatient"`, `testTypeId = "TT-01"` | **Deny** (`AccessDeniedException` for `"inactivePatient"`; 1 C6 audit `("inactivePatient", "ACCESS_DENIED", "USE_PATIENT_PORTAL")`). C2 is not called. | `C6-design.md:179,343`; `C4-patch-1.1.2-test-design.md:46` | `deniesGuidelinesForInactivePatient` |
| TC05S-16 | `getClinicalGuidelines` | `physician1` lacks `USE_PATIENT_PORTAL` (precedence: authorization before `testTypeId` validation). | `requester = "physician1"`, `testTypeId = null` | **Deny** (`AccessDeniedException` for `"physician1"`; 1 C6 audit `("physician1", "ACCESS_DENIED", "USE_PATIENT_PORTAL")`). C2 is not called. | `C6-design.md:343`; `UC05-follow-up-guidelines-sequence.puml:42,53-55`; `#279` (#5) | `deniesGuidelinesBeforeValidatingTestTypeId` |
| TC05S-17 | `getClinicalGuidelines` | `patient1` (`P-0001`); C2 `getClinicalGuidelines("patient1", "TT-01")` returns `Optional.of("Annual follow-up per SESCAM protocol.")`. | `requester = "patient1"`, `testTypeId = "TT-01"` | Calls C2 `getClinicalGuidelines("patient1", "TT-01")` once; returns `Optional.of("Annual follow-up per SESCAM protocol.")`. No duplicate C6 audit (C2 audits `GUIDELINES_ACCESSED` once). | `C6-design.md:343,348`; `C6-server-design.puml:140,219`; `#300`; `#279` (#2) | `returnsClinicalGuidelinesForKnownTestType` |
| TC05S-18 | `getClinicalGuidelines` | `patient1` (`P-0001`); C2 `getClinicalGuidelines("patient1", "TT-02")` returns `Optional.empty()`. | `requester = "patient1"`, `testTypeId = "TT-02"` | Calls C2 `getClinicalGuidelines("patient1", "TT-02")` once; returns `Optional.empty()`. No duplicate C6 audit. | `C6-design.md:343,348,350`; `#277`; `#300`; `#279` (#2) | `returnsEmptyOptionalWhenTestTypeHasNoGuidelines` |
| TC05S-19 | `getClinicalGuidelines` | `unlinkedPatient` (`PATIENT` + `USE_PATIENT_PORTAL`, `linkedPatientId = null`, 0 follow-ups); C2 returns `Optional.of("General protocol")`. | `requester = "unlinkedPatient"`, `testTypeId = "TT-01"` | Returns `Optional.of("General protocol")`. `getLinkedPatientId` and C4 `getOpenFollowUpSchedules` are not called. | `C6-design.md:299,343`; `C6-server-design.puml:216`; `AN-C6-DECISIONS.md:225` (D74); `#300` | `allowsGuidelinesWithoutLinkedPatientOrFollowUps` |
| TC05S-20 | `getClinicalGuidelines` | `patient1` (`P-0001`) has follow-up only for `"TT-01"`, not `"TT-03"`; C2 returns `Optional.of("Protocol for TT-03")`. | `requester = "patient1"`, `testTypeId = "TT-03"` | Returns `Optional.of("Protocol for TT-03")`. C4 is not called. | `C6-design.md:299,343`; `AN-C6-DECISIONS.md:225` (D74) | `allowsGuidelinesForTestTypeNotInPatientsFollowUps` |
| TC05S-21 | `getClinicalGuidelines` | `patient1` (`P-0001`); C2 rejects blank `testTypeId` per `#300`. | `requester = "patient1"`, `testTypeId = null` | **VE:** `"The test type is required"`. No C6 audit. | `C6-design.md:348`; `#300` (Marcos's Design spec §1); `#279` (#5) | `rejectsNullTestTypeIdForGuidelines` |
| TC05S-22 | `getClinicalGuidelines` | `patient1` (`P-0001`); C2 rejects blank `testTypeId` per `#300`. | `requester = "patient1"`, `testTypeId = "   "` | **VE:** `"The test type is required"`. No C6 audit. | `C6-design.md:348`; `#300` (Marcos's Design spec §1); `#279` (#5) | `rejectsBlankTestTypeIdForGuidelines` |
| TC05S-23 | `getClinicalGuidelines` | `patient1` (`P-0001`); C2 rejects unknown `"TT-9999"` per `#300`. | `requester = "patient1"`, `testTypeId = "TT-9999"` | **VE:** `"There is no test type with the id TT-9999"`. No C6 audit. | `C6-design.md:348,350`; `#300` (Marcos's Design spec §1); `UC05-follow-up-guidelines-sequence.puml:50-52` | `rejectsUnknownTestTypeIdForGuidelines` |
| TC05S-28 | `getMyFollowUps` | `patient1` (`P-0001`); C4 returns 1 schedule (`ORD-0001`, `TT-MISSING`); C2 `getTestType` throws `ValidationException`. | `requester = "patient1"` | Retains the follow-up with `testTypeName = ""` (empty display name). Records 1 **Follow-up access audit** (`PATIENT:P-0001`). | `#279` (Design answer #3, 02/12/2026) | `usesEmptyTestTypeNameWhenCatalogueCannotResolveType` |
| TC05S-29 | `getMyFollowUps` | `patient1` (`P-0001`); C4 returns 1 schedule (`ORD-0001`, `TT-01`); C2 `getTestType` throws `AccessDeniedException`. | `requester = "patient1"` | Propagates `AccessDeniedException`. No C6 `FOLLOW_UPS_ACCESSED` audit is recorded. | `#279` (Design answer #3, 02/12/2026) | `propagatesAccessDeniedFromCatalogueDuringFollowUpEnrichment` |
| TC05S-33 | `getClinicalGuidelines` | `patient1` (`P-0001`); C2 `getClinicalGuidelines("patient1", "TT-BLANK")` returns `Optional.of("   ")`. | `requester = "patient1"`, `testTypeId = "TT-BLANK"` | Calls C2 `getClinicalGuidelines("patient1", "TT-BLANK")` once; returns `Optional.of("   ")` unchanged (not trimmed or converted to empty). No duplicate C6 audit. | `doc/plans/UC05-server.md` (Q11, *Cases to cover*); `#279` (#2, #5) | `returnsBlankClinicalGuidelinesUnchanged` |

### Common classes of UC05 (`es.uclm.esi.iso2.common.portal.domain`)

| ID | Class | Preconditions | Input | Expected result & postconditions | Source | JUnit method |
|---|---|---|---|---|---|---|
| TC05S-24 | `PatientFollowUpViewTest` | One `PatientFollowUpNeedView(2026-12-10, true)`. | `new PatientFollowUpView("ORD-0001", "TT-01", "Chest X-Ray", 6, List.of(need))` | `getOrderId()` → `"ORD-0001"`, `getTestTypeId()` → `"TT-01"`, `getTestTypeName()` → `"Chest X-Ray"`, `getRecurrenceIntervalMonths()` → `6`, `getOpenNeeds()` → `[need]`. | `C6-common.puml:117-125` | `exposesSuppliedFollowUpViewFields` |
| TC05S-25 | `PatientFollowUpViewTest` | None. | `new PatientFollowUpView("ORD-0002", "TT-02", "MRI Brain", 12, List.of())` | `getOpenNeeds()` returns empty list `[]`; all other accessors return their supplied values. | `C6-common.puml:117-125`; `C6-design.md:343` | `exposesEmptyOpenNeedsList` |
| TC05S-26 | `PatientFollowUpNeedViewTest` | None. | `new PatientFollowUpNeedView(LocalDate.of(2026, 12, 10), true)` | `getDueDate()` → `2026-12-10`, `isBooked()` → `true`. | `C6-common.puml:127-132` | `exposesBookedNeedFields` |
| TC05S-27 | `PatientFollowUpNeedViewTest` | None. | `new PatientFollowUpNeedView(LocalDate.of(2026, 11, 30), false)` | `getDueDate()` → `2026-11-30`, `isBooked()` → `false`. | `C6-common.puml:127-132` | `exposesPendingNeedFields` |
| TC05S-30 | `PatientFollowUpViewTest` | Mutable list `[need]` passed to constructor. | Mutate original list after constructing `PatientFollowUpView` | `getOpenNeeds()` is a defensive copy (unaffected by external mutation and unmodifiable). | `#279` (Design answer #6, 02/12/2026) | `defensivelyCopiesOpenNeedsList` |
| TC05S-31 | `PatientFollowUpViewTest` | None. | `openNeeds = null` | Throws `NullPointerException`. | `#279` (Design answer #6, 02/12/2026) | `rejectsNullOpenNeedsList` |
| TC05S-32 | `PatientFollowUpViewTest` | Mutable list containing a single `null` element. | `openNeeds = [null]` | Throws `NullPointerException`. | `#279` (Design answer #6, 02/12/2026) | `rejectsOpenNeedsListWithNullElement` |

---

## 5. Resolved questions and remaining scope notes

All 6 Design questions (1–6) were answered by Marcos in `#279` (02/12/2026) and applied above:
1. **(Resolved, #279 #1):** `FOLLOW_UPS_ACCESSED` records target `"PATIENT:" + linkedPatientId`, including when the list is empty (`TC05S-07`–`TC05S-10`, `TC05S-28`).
2. **(Resolved, #279 #2):** C2 records `GUIDELINES_ACCESSED` once per successful read of a known type (including empty guidelines); C6 adds no second success event (`TC05S-17`, `TC05S-18`, `TC05S-33`).
3. **(Resolved, #279 #3):** If C2 `getTestType` cannot resolve a test type (`ValidationException`), retain the follow-up with `""` (`TC05S-28`); propagate `AccessDeniedException` (`TC05S-29`) and unexpected failures.
4. **(Resolved, #279 #4):** Preserve C4's order for both the follow-ups and each follow-up's open needs (`TC05S-09`, `TC05S-10`).
5. **(Resolved, #279 #5):** C6 checks portal access first, then passes `testTypeId` to C2; C2 validates blank and unknown IDs (`TC05S-16`, `TC05S-21`–`TC05S-23`).
6. **(Resolved, #279 #6):** `PatientFollowUpView` makes a defensive copy of `openNeeds`, accepts an empty list, and rejects a `null` list (`TC05S-31`) or a `null` element (`TC05S-32`) with `NullPointerException` (`TC05S-30`–`TC05S-32`).
7. **Cross-component integration scope:** Both C4 `#320` (`#332`) and C2 `#300` (`#342`) are merged on `develop` and verified by their own server suites (`C4-patch-1.1.2-test-design.md` and `C2-patch-1.1.4-test-design.md`). Because `server/c6-portal` depends only on `common` (no direct dependency on `server/c1-access`, `server/c2-configuration`, or `server/c4-orders`, D-023), `PatientFollowUpServiceTest` uses hand-written contract doubles; end-to-end wiring of C1 + C2 + C4 + C6 happens in `client/c1-access` (`Main`) and will be exercised visually in `#278` (UC05 client).

### Implementation micro-decisions (resolved in `doc/plans/UC05-server.md`)

1. **Constructor signature (Q6):** Single constructor `(IPatientFollowUpReadService, IClinicalGuidelineReadService, ISystemParameterService, IRoleManagementService, IAuditRecorder)`; no null-dependency checks in the constructor.
2. **Short-circuiting `getRoles` (Q7):** `checkPortalAccess` checks `hasPermission(requester, "USE_PATIENT_PORTAL")` before `getRoles(requester)`.
3. **Catalogue lookups (Q9):** `getTestType` is called once per follow-up order without per-call caching.
