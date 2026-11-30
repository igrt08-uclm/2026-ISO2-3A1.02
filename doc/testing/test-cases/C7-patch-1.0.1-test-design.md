# Test design · C7 client 1.0.1 · Pre-confirmation validation and error separator (#265)

**Designed by Testing (Adam Gouram) following lesson T.04.** Sources: [#265](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/265) (Design confirmation by Denis Ionescu, 29/11/2026, 20:51), [C7 design error texts](../../plans/C7-design.md#L166-L171), [UC10 client test design](UC10-client-test-design.md), and `IU_RecordExecution` (`client/c7-reports`).

## 1. Parameters and testing values

| Parameter | Equivalence classes and representatives | Limit Val. | Conjeture (error guessing) |
|---|---|---|---|
| Procedure performed | Checked (`true`), unchecked (`false`) | Both Boolean values | Unchecking Performed on a type requiring safety/consent/contrast could still demand clinical checks. |
| Test type `safetyInfo` | Non-blank (`"Check the safety checklist"`), blank (`""`) | Empty string | Blank `safetyInfo` might still require checking *Safety checks completed*. |
| Safety checks completed | Checked (`true`), unchecked (`false`) | Both Boolean values | Unchecked safety could reach the confirmation dialog. |
| Test type `requiresConsent` & consent checkbox | Required/unchecked, required/checked, not required/unchecked | Both Boolean values | Missing required consent could ask confirmation before showing the error. |
| Test type `requiresContrast` & contrast fields | Required/valid (`"Contrast A"`, `"10 mL"`), required/blank substance (`""`, `"   "`), required/blank dose (`""`, `"   "`), not required/blank | Whitespace-only `"   "` | Spaces-only substance or dose could bypass client validation if not trimmed. |
| Incident checkbox & description | Checked/valid (`"Observed reaction"`, `"Patient refused"`), checked/blank (`""`, `"   "`), unchecked/blank | Whitespace-only `"   "` | Unperformed with *Incident* unchecked could spuriously also report missing incident description. |
| Number of errors shown | Single error (1), two errors (2), three or more errors (3, 5) | 1 vs 2 errors | Joining with `" "` instead of `"; "`, or adding a trailing `"; "` for a single error. |

## 2. Combination of values

Create and operate `IU_RecordExecution` on the Swing event dispatch thread in headless mode with the `FakeExecutionService` fixture from `IU_RecordExecutionTest` (`requester = "p1"`, `DAY = 2026-11-30`, appointments `A1` and `A2`, `Test Patient`, `Radiograph`). Extend `FakeExecutionService` with a configurable `safetyInfo` field (defaulting to `"Check the safety checklist"` so existing cases remain unaffected).

- Each missing-field rule is isolated in its own case so that only one client validation error is produced, verifying exact text, preserved draft, enabled *Save execution* button, zero confirmation prompts, and zero `recordExecution` calls.
- Positive control cases flip one requirement or `performed` flag at a time to establish MC/DC pairs and confirm that valid forms still invoke the confirmation predicate and call `recordExecution`.
- Simultaneous missing fields (all five conditions violated at once) and `showErrors` / server `ValidationException` cases verify that multiple errors are joined with `"; "` (`"⚠ error 1; error 2"`) while a single error is shown alone (`"⚠ error 1"`).

## 3. Decision, condition/decision and MC/DC coverage

| Decision | Vectors, outcomes and independent effects |
|---|---|
| Safety check: `performed && !safetyInfo.isBlank() && !safetyChecked` | (T,T,T) → error (`TC7P-01`); (T,T,F) → valid (`TC10C-24`, isolates `!safetyChecked`); (T,F,T) → valid (`TC7P-02`, isolates `!safetyInfo.isBlank()`); (F,T,T) → valid (`TC7P-09`, isolates `performed`). |
| Consent check: `performed && requiresConsent && !consentChecked` | (T,T,T) → error (`TC7P-03`); (T,T,F) → valid (`TC10C-24`, isolates `!consentChecked`); (T,F,T) → valid (`TC7P-06`, isolates `requiresConsent`); (F,T,T) → valid (`TC7P-09`, isolates `performed`). |
| Contrast substance: `performed && requiresContrast && substance.isBlank()` | (T,T,T) → error (`TC7P-04`); (T,T,F) → valid (`TC10C-24`, isolates `substance.isBlank()`); (T,F,T) → valid (`TC7P-06`, isolates `requiresContrast`); (F,T,T) → valid (`TC7P-09`, isolates `performed`). |
| Contrast dose: `performed && requiresContrast && dose.isBlank()` | (T,T,T) → error (`TC7P-05`); (T,T,F) → valid (`TC10C-24`, isolates `dose.isBlank()`); (T,F,T) → valid (`TC7P-06`, isolates `requiresContrast`); (F,T,T) → valid (`TC7P-09`, isolates `performed`). |
| Unperformed requires incident: `!performed && !incident` | (T,T) → error (`TC7P-07`); (T,F) → valid (`TC7P-09`, isolates `!incident`); (F,T) → valid (`TC10C-24`, isolates `!performed`). |
| Incident requires description: `incident && description.isBlank()` | (T,T) → error (`TC7P-10` when performed, `TC7P-08` when unperformed); (T,F) → valid (`TC10C-25` when performed, `TC7P-09` when unperformed, isolates `description.isBlank()`); (F,T) → valid (`TC10C-24`, isolates `incident`). |
| Pre-confirmation gate: `errors.isEmpty()` | `false` (`TC7P-01`, `03`–`05`, `07`–`08`, `10`–`11`) → shows errors, preserves draft, never calls `confirm` or `recordExecution`; `true` (`TC7P-02`, `06`, `09`, `14`, `TC10C-23`–`27`) → asks confirmation as before. |
| Error separator in `showErrors` | 1 error (`TC7P-12`) → `"⚠ error 1"` without `"; "`; 2–5 errors (`TC7P-11`, `TC7P-13`, `TC7P-14`, `TC10C-29`) → joined with `"; "`. |

## 4. Cases, outputs and postconditions

All new methods belong to `IU_RecordExecutionTest` in `client/c7-reports`. Each ID identifies one JUnit 6 method with `@DisplayName` starting with the ID.

| ID | Method | Inputs and operation | Expected output and postconditions |
|---|---|---|---|
| TC7P-01 | `blocksSaveWhenSafetyUncheckedAndRequired` | Performed `A1`, non-blank `safetyInfo`, safety unchecked, consent & contrast valid; click *Save execution*. | No confirm prompt, no `recordExecution` call, status `"⚠ The safety checks must be confirmed"`, draft preserved, *Save execution* enabled. |
| TC7P-02 | `allowsSaveWhenSafetyUncheckedAndSafetyInfoBlank` | Performed `A1`, blank `safetyInfo` (`""`), safety unchecked, consent & contrast valid; click *Save execution*. | Confirm asked once with exact question, `recordExecution` called, saved and refreshed. |
| TC7P-03 | `blocksSaveWhenConsentUncheckedAndRequired` | Performed `A1`, `requiresConsent = true`, consent unchecked, safety & contrast valid; click *Save execution*. | No confirm prompt, no `recordExecution` call, status `"⚠ The patient's consent must be confirmed"`, draft preserved, *Save execution* enabled. |
| TC7P-04 | `blocksSaveWhenContrastSubstanceBlankAndRequired` | Performed `A1`, `requiresContrast = true`, substance `"   "`, dose `"10 mL"`, safety & consent valid; click *Save execution*. | No confirm prompt, no `recordExecution` call, status `"⚠ The contrast substance is required"`, draft preserved, *Save execution* enabled. |
| TC7P-05 | `blocksSaveWhenContrastDoseBlankAndRequired` | Performed `A1`, `requiresContrast = true`, substance `"Contrast A"`, dose `"   "`, safety & consent valid; click *Save execution*. | No confirm prompt, no `recordExecution` call, status `"⚠ The contrast dose is required"`, draft preserved, *Save execution* enabled. |
| TC7P-06 | `allowsSaveWhenOptionalRequirementsAbsent` | Performed `A1`, `requiresConsent = false`, `requiresContrast = false`, safety checked, consent unchecked, contrast blank; click *Save execution*. | Confirm asked once with exact question, `recordExecution` called, saved and refreshed. |
| TC7P-07 | `blocksSaveWhenNotPerformedWithoutIncident` | Unperformed `A1` on a type requiring safety, consent and contrast; safety/consent unchecked, contrast blank, *Incident* unchecked; click *Save execution*. | No confirm prompt, no `recordExecution` call, status `"⚠ A procedure that was not performed needs an incident with the reason"` (no other errors), draft preserved, *Save execution* enabled. |
| TC7P-08 | `blocksSaveWhenNotPerformedWithIncidentAndBlankDescription` | Unperformed `A1` on a type requiring safety, consent and contrast; *Incident* checked, description `"   "`; click *Save execution*. | No confirm prompt, no `recordExecution` call, status `"⚠ The incident description is required"` (no other errors), draft preserved, *Save execution* enabled. |
| TC7P-09 | `allowsSaveWhenNotPerformedWithIncidentAndReasonIgnoringClinicalRequirements` | Unperformed `A1` on a type requiring safety, consent and contrast (all unchecked/blank); *Incident* checked, description `"Patient refused"`; click *Save execution*. | Confirm asked once with exact question, `recordExecution` called, saved and refreshed. |
| TC7P-10 | `blocksSaveWhenPerformedWithIncidentAndBlankDescription` | Performed `A1`, safety/consent/contrast valid, *Incident* checked, description `"   "`; click *Save execution*. | No confirm prompt, no `recordExecution` call, status `"⚠ The incident description is required"`, draft preserved, *Save execution* enabled. |
| TC7P-11 | `blocksSaveAndJoinsAllClientValidationErrorsWithSemicolon` | Performed `A1`, safety/consent/contrast required and all missing, *Incident* checked with blank description; click *Save execution*. | No confirm prompt, no `recordExecution` call, draft preserved, *Save execution* enabled; status starts with `"⚠ "` and contains all 5 exact errors joined with `"; "`. |
| TC7P-12 | `showsSingleErrorWithoutSeparator` | Call `showErrors(List.of("The safety checks must be confirmed"))`. | Status is `"⚠ The safety checks must be confirmed"` (no `"; "`). |
| TC7P-13 | `joinsMultipleErrorsWithSemicolonAndSpace` | Call `showErrors` with 2 errors and with 3 errors. | Status is `"⚠ First error; Second error"` and `"⚠ First error; Second error; Third error"`. |
| TC7P-14 | `joinsMultipleServerValidationErrorsWithSemicolonAfterValidConfirmation` | Valid performed `A1`, user confirms, server throws `ValidationException` with two errors. | Confirm asked once, `recordExecution` called once, status `"⚠ The appointment A1 is cancelled; The appointment A1 has already been executed"`, draft preserved, *Save execution* enabled. |

## 5. Expected values changed by #265

Source for every change below: [#265](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/265) (Denis Ionescu, Design, 29/11/2026, 20:51).

| Existing test | Method | Previous expectation (v1.0.0) → Approved expectation (v1.0.1, #265) |
|---|---|---|
| TC10C-28 | `IU_RecordExecutionTest.keepsDraftOnSafetyValidation` | Asked confirmation and called `recordExecution` with unchecked safety, receiving server `ValidationException` → Client validates safety before confirmation: no confirm prompt, no `recordExecution` call, status `"⚠ The safety checks must be confirmed"`, draft preserved and *Save execution* enabled. |
| TC10C-29 | `IU_RecordExecutionTest.showsAllValidationErrorsAndPreservesDraft` | Asked confirmation, called `recordExecution`, and displayed both errors joined with `" "` → Client validates missing contrast substance and missing incident description before confirmation: no confirm prompt, no `recordExecution` call, status starts with `"⚠ "` and joins `"The contrast substance is required"` and `"The incident description is required"` with `"; "`, draft preserved and *Save execution* enabled. |
| TC10C-40 | `IU_RecordExecutionTest.keepsDraftOnConsentValidation` | Asked confirmation and called `recordExecution` with unchecked required consent, receiving server `ValidationException` → Client validates required consent before confirmation: no confirm prompt, no `recordExecution` call, status `"⚠ The patient's consent must be confirmed"`, draft preserved and *Save execution* enabled. |

## 6. Not defined / Out of scope

- Maximum length limits (100 characters for contrast substance/dose, 1000 characters for incident description) remain validated on the server (`C7-design.md`); #265 specifies client-side checks only for missing required values.
- Ordering among simultaneous client-side validation errors is not fixed by #265, so `TC7P-11` and `TC10C-29` assert the exact set of errors and the `"; "` separator rather than a specific internal order.
- The `; ` error separator on `IU_DiagnosticReports` (UC09, #198) is out of scope of this patch test suite.
