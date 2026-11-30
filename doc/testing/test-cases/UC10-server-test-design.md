# Test design · UC10 – Server (C7 v1.0.0) · #196 – Record procedure execution details and document incidents

Designed for lesson T.04 (Testing Management) and D-034 before implementation. The cases exercise the three operations
of `ProcedureExecutionService` through `IProcedureExecutionService`. JUnit methods are planned in
`ProcedureExecutionServiceTest` under `server/c7-reports/src/test/java/es/uclm/esi/iso2/server/reports/service/`.

**Sources.** [#193 §§6, 9, 10](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/193),
[#194](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/194) and
[#196](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/196) establish the requirements.
**U1–U5** refer to the five numbered rules under
[UC10 – ProcedureExecutionService](../../plans/C7-design.md#uc10--procedureexecutionservice), including the shared
validation rule immediately above them. **D56–D67** refer to [AN-C7](../../analysis/AN-C7-DECISIONS.md).
**Common** refers to [C7-common.puml, lines 4–36](../../design/common/C7-common.puml#L4-L36),
**Server** to [C7-server-design.puml, lines 114–130](../../design/C7-server-design.puml#L114-L130) and
[notes at lines 155–179](../../design/C7-server-design.puml#L155-L179),
and **Seq** to the message numbers in [the UC10 sequence](../../analysis/UC10-record-execution-sequence.puml).
C7 design Q2 gives the concrete service interface for #193 §6. C7 design Q3 uses the existing appointment physician
for D59–D60 ([discrepancy recorded in C7-context](../../plans/C7-context.md#discrepancies-between-sources)).
D56 places UC10 before UC09. D64–D67 and the report eligibility rule in D62 belong to UC09's design.
References to **David Q1–Q3** point to the design answers of 29/11/2026 recorded in section 5.
References to **Marcos PR #256 (S-Q6)** point to [Marcos's Design comment in PR #256](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/256) (29/11/2026), confirming spaces-only text as empty, no server trimming and length limits applied to the text as received.

**Fixtures.** Reset the execution repository and audit recorder per case. Use an injected clock fixed at
`2026-11-29T10:15:30Z` in UTC, giving `executedAt = 2026-11-29T10:15:30` (U5).
Use synthetic fixtures: `p1` and `p2` have `RECORD_EXECUTIONS`, and `staff` has `MANAGE_APPOINTMENTS` only.
Unless specified, the requester is `p1`. For appointment cases `A1` belongs to `p1`, has patient `P1` and
test type `T1`, is booked, and has no execution. `T1` has nonblank safety information and requires consent and
contrast. Variants switch individual requirements on or off. `V` is a performed execution input for `A1` with both
confirmations true, substance `Contrast A`, dose `10 mL`, incident false and description `""`. The five server-filled
input fields are empty.
A fixture name identifies test data independently of production seed data.

## 1. Parameters and testing values

| Operation | Parameter or state | Equivalence classes | Testing values |
|---|---|---|---|
| All | Requester / permission | Granted / denied | `p1`, `p2` / `staff` (Conjeture: a C5 permission alone) |
| Worklist | Date and schedule | Date given / absent, matching entries / none | 2026-11-29, `null` (Limit Val.), same day / adjacent day, zero entries (Limit Val.) |
| Worklist / appointment checks | Physician | Own / another / unassigned | `p1` / `p2` / `null`; different physicians for the same patient (Conjeture) |
| Worklist / appointment checks | Appointment status | Eligible / ineligible | `BOOKED`, `RESCHEDULED` / `CANCELLED`, `EXECUTED` |
| Start / record | Appointment ID and lookup | Existing / unknown / blank | `A1`, `AX`, `null`, `""`, `"   "` (Limit Val.) |
| Start / record | Existing execution | Absent / present | 0 / 1 for `A1` (Limit Val.); pre-existing execution with a booked appointment (Conjeture) |
| Record | Execution input | Present / absent | `V` / `null` (Limit Val.) |
| Record | `performed` | Performed / not performed | true / false, including values sent for checks and contrast when false (Conjeture) |
| Record | Safety and consent | Required / optional, confirmed / unchecked | Nonblank / empty safety information, consent required true / false, both check flags true / false |
| Record | Contrast | Required / optional; each field blank / valid (including surrounding spaces) / too long | Required true / false; `null`, `""`, `"   "`, lengths 1, 100, 101, `" " + 99×x + " "` (Limit Val.), `"  Contrast A  "`, `"  10 mL  "`, optional text supplied (Conjeture) |
| Record | Incident and description | Incident present / absent; description blank / valid (including surrounding spaces) / too long | true / false; `null`, `""`, `"   "`, lengths 1, 1000, 1001, `" " + 999×i + " "` (Limit Val.), `"  Mild nausea  "`, description with flag false (Conjeture) |
| Record | Generated fields | First / next identifier, data from appointment and clock, empty / conflicting client values | `EXE-0001` / `EXE-0002` (Limit Val.), two distinct appointments, patient/type/physician/clock fixtures, five pre-filled fields (Conjeture) |

## 2. Combination of the values

- **Pairwise, operation × permission:** 3 × 2 = 6 combinations. Worklist TC10S-01/03, start TC10S-05/07,
  record TC10S-15/17. Verify that each call checks `hasPermission(requester, "RECORD_EXECUTIONS")` in C1 (U1,
  D57, Seq 3/11/18). Denial uses an invalid input as well to check that permission takes precedence.
- **Each use, worklist:** one mixed schedule covers all four statuses, both physicians, two dates and reversed start
  order from the C5 test double. The double returns only the requested physician/date, so the test also verifies the
  three arguments passed to C5. An empty schedule and a missing date are exercised separately.
- **Each use, appointment checks:** repeat the rejection classes for start and record. Isolate each failure before
  combining another physician with a cancelled appointment. The executed status and a stored execution are tested
  independently. TC10S-48 combines an appointment error with a clinical error.
- **Each use, record fields:** vary one requirement, confirmation flag, or text field against a valid baseline.
  Exercise each required text at 1 and at its inclusive maximum and reject one character above it. Blank variants
  denote separate inputs to the same planned case. Include a submission with five independent errors and a second
  submission for an already recorded appointment. TC10S-47 pairs valid clinical data with conflicting values for all
  five server-filled fields. TC10S-50–TC10S-55 exercise whitespace handling confirmed by Design (Marcos PR #256, S-Q6):
  spaces-only identifiers and clinical fields rejected as required, surrounding spaces preserved on non-blank text, and
  maximum length counted on the un-trimmed text.
- **Totals:** 55 service cases (4 worklist, 11 start, 40 record) cover 60 input combinations after expanding the five
  rows with two blank inputs. Three common-domain cases are listed below. The full string domain has no finite case count.

## 3. Coverage (white box planned from the design)

These are coverage targets for the planned JUnit cases. Coverage will be measured once those tests are implemented.

**Decision coverage.** T = true, F = false. All IDs below have the prefix `TC10S-`.

| Decision | T | F |
|---|---|---|
| Permission granted, per operation | 01, 05, 15 | 03, 07, 17 |
| Worklist date present | 01 | 04 |
| Worklist status eligible | 01 (booked and rescheduled) | 01 (cancelled and executed) |
| Record payload present | 15 | 18 |
| Appointment ID blank, start / record | 08, 50 / 19, 51 | 05 / 15 |
| Appointment exists, start / record | 05 / 15 | 09 / 20 |
| Appointment belongs to requester, start / record | 05 / 15 | 10 / 21, 49 |
| Appointment cancelled, start / record | 11 / 22 | 05 / 15 |
| Appointment already executed, start / record | 12, 13 / 23, 24 | 05 / 15 |
| Performed | 15 | 39 |
| Safety confirmation missing when required | 26 | 15, 27 |
| Consent confirmation missing when required | 28 | 15, 29 |
| Contrast required when performed | 15 | 30 |
| Required substance blank / dose blank | 31, 52 / 34, 52 | 15, 53 |
| Required substance >100 / dose >100 | 33, 54 / 36, 54 | 32, 53 / 35, 53 |
| Not performed without incident | 40 | 39 |
| Incident present | 39 | 15 |
| Incident description blank / >1000 | 41, 52 / 43, 55 | 42, 53 for both |
| Collected validation errors present | 14, 25, 38, 48 | 05, 15 |

**Condition/decision and MC/DC.** The planned pairs below hold the other condition fixed at the design level.
For the worklist, the same mixed fixture provides the three relevant status assignments. Short-circuit evaluation
and the implementation of blank checks will be checked when the tests are run.

| Compound rule | Conditions | Cases showing independent effects |
|---|---|---|
| Eligible status | Booked OR rescheduled | 01: booked vs cancelled, rescheduled vs cancelled |
| Already executed | Executed status OR stored execution | Start: 05 vs 12, 05 vs 13. Record: 15 vs 23, 15 vs 24 |
| Safety error | Safety information present AND unchecked | 26 vs 27 (requirement), 26 vs 15 (confirmation) |
| Consent error | Consent required AND unchecked | 28 vs 29 (requirement), 28 vs 15 (confirmation) |
| Required contrast | Performed AND requires contrast | 15 vs 30 (requirement), 45 vs 46 (performed) |
| Incident required for not performed | Not performed AND no incident | 40 vs 37 (performed), 40 vs 39 (incident) |

All single-condition outcomes are in the decision table. TC10S-14 and TC10S-25 exercise two independent appointment
failures in one call. TC10S-38 exercises aggregation across fields and TC10S-44 checks that a rejected repeat
preserves the original execution. TC10S-48 exercises aggregation across appointment and clinical checks.

## 4. Test cases

`Deny` means `AccessDeniedException(staff)`, `getRequester() = staff`, message "Access denied to staff",
no return or state change, and C7 registers `(staff, ACCESS_DENIED, RECORD_EXECUTIONS)` before throwing.
The message is from the [shared AccessDeniedException constructor](../../../common/src/main/java/es/uclm/esi/iso2/common/access/contracts/AccessDeniedException.java).
`VE` means one `ValidationException` whose `getErrors()` contains exactly the listed messages, with no order
asserted for multiple messages (David Q1). The [shared ValidationException](../../../common/src/main/java/es/uclm/esi/iso2/common/shared/ValidationException.java)
also exposes the messages joined by `"; "` in list order. A `VE` produces no return, no execution write, no C5
status change and no C7 audit event. In integration, C5 and C3 audit events are kept alongside C7's events.
`startExecution` has no C7 audit event of its own on success. An unknown appointment leaves neither a C5 nor a
C7 event (David Q3).

`Saved(id, appointment, performed, safety, consent, substance, dose, incident, description)` means C5 is called as
`markAppointmentExecuted(p1, appointmentId)` and marks that appointment `EXECUTED` before the execution repository saves (U5).
The returned execution and the one read by
`findByAppointment` have matching values for all fields: the stated `executionId`, fixture `appointmentId`,
`patientId` and `testTypeId` from that appointment, `physician = p1`, the fixed-clock `executedAt` and the seven
stated clinical fields. C7 audits `(p1, EXECUTION_RECORDED, EXECUTION:<id>)`, followed, when incident is true,
by `(p1, INCIDENT_RECORDED, EXECUTION:<id>)`. A record with incident false has only the execution audit (U5, D58,
D61, D62, Common, Server; Seq 24–26 for audit and return). In the table, `F`, `T` and `""` mean false, true and empty string.
`n×x` denotes a string of exactly `n` repetitions of `x`.

| ID | Operation | Inputs and precondition | Expected result | Source | Planned JUnit method |
|---|---|---|---|---|---|
| TC10S-01 | `getMyWorklist` | `p1`, 2026-11-29. Own `A1` BOOKED 11:00, `A2` RESCHEDULED 09:00, `A3` CANCELLED, `A4` EXECUTED. `p2` has a same-day BOOKED appointment for P1. `p1` has a BOOKED appointment on 2026-11-30. C5 returns own same-day entries with A1 before A2 | Calls C5 with `(p1, 2026-11-29, p1)`; returns the original schedule entries for A2 then A1 only; audits `(p1, WORKLIST_ACCESSED, WORKLIST:2026-11-29)`; no execution write | U1–U2, C7 design Q3, D59–D60/D63, #194, Seq 3–8 | `returnsOwnEligibleEntriesInStartOrder` |
| TC10S-02 | `getMyWorklist` | `p1`, 2026-11-29; no entries on that date | Empty list; same audit as TC10S-01; no execution write | U2, D58/D60, Common | `returnsEmptyWorklist` |
| TC10S-03 | `getMyWorklist` | `staff`, null date | Deny | U1, D57–D58, #196, Seq 3a | `deniesWorklistBeforeDateValidation` |
| TC10S-04 | `getMyWorklist` | `p1`, null date | VE: "The date is required" | U2 | `requiresWorklistDate` |
| TC10S-05 | `startExecution` | `p1`, A1 BOOKED, no execution; C3 has P1 and C2 has T1 | View contains A1, P1 and T1, including T1 safety, consent and contrast requirements. Reads P1 and T1 as p1. No execution write or C7 audit. In integration, the C5 appointment access and C3 `PATIENT_ACCESSED` events are kept | U3–U4, Common, Server, D58/D63, Seq 12–15, David Q3 | `opensBookedAppointmentForm` |
| TC10S-06 | `startExecution` | TC10S-05 with A1 RESCHEDULED | Same view and audit rules, appointment RESCHEDULED | U2–U4, D60, Common | `opensRescheduledAppointmentForm` |
| TC10S-07 | `startExecution` | `staff`, null appointment ID | Deny | U1, D57–D58, #196, Seq 11a | `deniesStartBeforeAppointmentValidation` |
| TC10S-08 | `startExecution` | `p1`, appointment ID null or empty | VE: "The appointment is required" | U3–U4 | `requiresAppointmentIdToStart` |
| TC10S-09 | `startExecution` | `p1`, AX missing. C5 double throws `ValidationException` with the single message "There is no appointment with the id AX" and records no event | Propagates that VE with the same message. No C5 or C7 audit event | U3–U4, #196, David Q1/Q3 | `rejectsUnknownAppointmentOnStart` |
| TC10S-10 | `startExecution` | `p1`, A1 BOOKED of p2 | VE: "The appointment A1 is not in your worklist" | U3–U4, D59–D60, C7 design Q3 | `rejectsOtherPhysiciansAppointmentOnStart` |
| TC10S-11 | `startExecution` | `p1`, own A1 CANCELLED | VE: "The appointment A1 is cancelled" | U3–U4 | `rejectsCancelledAppointmentOnStart` |
| TC10S-12 | `startExecution` | `p1`, own A1 EXECUTED; repository empty | VE: "The appointment A1 has already been executed" | U3–U4, D62 | `rejectsExecutedStatusOnStart` |
| TC10S-13 | `startExecution` | `p1`, own A1 BOOKED; one execution for A1 | VE: "The appointment A1 has already been executed"; stored execution unchanged | U3–U4, D61, Server | `rejectsStoredExecutionOnStart` |
| TC10S-14 | `startExecution` | `p1`, A1 CANCELLED of p2 | VE: "The appointment A1 is not in your worklist" and "The appointment A1 is cancelled" | Shared validation rule, U3–U4 | `collectsAppointmentErrorsOnStart` |
| TC10S-15 | `recordExecution` | `p1`, V for A1 BOOKED, empty repository | Saved(EXE-0001, A1, T, T, T, Contrast A, 10 mL, F, "") | U5, D61–D63, #196, Common, Server, Seq 20–26 | `recordsFirstExecutionWithServerFields` |
| TC10S-16 | `recordExecution` | `p1`, V for own A2 RESCHEDULED, with distinct P2 and test type T2 with T1 requirements. The same service has already recorded EXE-0001 for A1 | Reads T2 via `getTestType(p1, T2)`. Saved(EXE-0002, A2, T, T, T, Contrast A, 10 mL, F, ""); retains A1's execution | U2–U3/U5, D61–D63, Common | `recordsRescheduledAppointmentWithNextId` |
| TC10S-17 | `recordExecution` | `staff`, null execution | Deny | U1, D57–D58, #196, Seq 18a | `deniesRecordBeforePayloadValidation` |
| TC10S-18 | `recordExecution` | `p1`, null execution | VE: "The execution data is required" | U5, #196 | `requiresExecutionData` |
| TC10S-19 | `recordExecution` | V with appointment ID null or empty | VE: "The appointment is required" | U3/U5 | `requiresAppointmentIdToRecord` |
| TC10S-20 | `recordExecution` | V targeting AX. C5 double throws `ValidationException` with the single message "There is no appointment with the id AX" and records no event | Propagates that VE with the same message. No C5 or C7 audit event | U3/U5, #196, Seq 26a, David Q1/Q3 | `rejectsUnknownAppointmentOnRecord` |
| TC10S-21 | `recordExecution` | V for A1 BOOKED of p2 | VE: "The appointment A1 is not in your worklist" | U3/U5, C7 design Q3, #194 | `rejectsOtherPhysiciansAppointmentOnRecord` |
| TC10S-22 | `recordExecution` | V for own A1 CANCELLED | VE: "The appointment A1 is cancelled" | U3/U5, #196, Seq 26a | `rejectsCancelledAppointmentOnRecord` |
| TC10S-23 | `recordExecution` | V for own A1 EXECUTED; repository empty | VE: "The appointment A1 has already been executed" | U3/U5, D62, #196 | `rejectsExecutedStatusOnRecord` |
| TC10S-24 | `recordExecution` | V for own A1 BOOKED with one execution already stored | VE: "The appointment A1 has already been executed"; existing execution unchanged | U3/U5, D61, Server, #196 | `rejectsStoredExecutionOnRecord` |
| TC10S-25 | `recordExecution` | V for A1 CANCELLED of p2 | VE: "The appointment A1 is not in your worklist" and "The appointment A1 is cancelled" | Shared validation rule, U3/U5 | `collectsAppointmentErrorsOnRecord` |
| TC10S-26 | `recordExecution` | V with safety unchecked | VE: "The safety checks must be confirmed" | U5, D61, #196, Seq 21/26b | `requiresSafetyConfirmation` |
| TC10S-27 | `recordExecution` | TC10S-26 with empty safety information on T1 | Saved(EXE-0001, A1, T, F, T, Contrast A, 10 mL, F, "") | U5, D61 | `acceptsUncheckedSafetyWithoutRequirement` |
| TC10S-28 | `recordExecution` | V with consent unchecked | VE: "The patient's consent must be confirmed" | U5, D61, #196 | `requiresConsentConfirmation` |
| TC10S-29 | `recordExecution` | TC10S-28 with consent optional on T1 | Saved(EXE-0001, A1, T, T, F, Contrast A, 10 mL, F, "") | U5, D61 | `acceptsUncheckedConsentWithoutRequirement` |
| TC10S-30 | `recordExecution` | V with contrast optional on T1 and both contrast fields populated | Saved(EXE-0001, A1, T, T, T, "", "", F, "") | U5, D61 | `clearsContrastForTestWithoutContrast` |
| TC10S-31 | `recordExecution` | V with substance null or empty | VE: "The contrast substance is required" | U5, D61 | `requiresContrastSubstance` |
| TC10S-32 | `recordExecution` | V with substance 100×s and dose `d` | Saved(EXE-0001, A1, T, T, T, 100×s, d, F, "") | U5 | `acceptsMaximumContrastSubstance` |
| TC10S-33 | `recordExecution` | V with substance 101×s | VE: "The contrast substance must be at most 100 characters" | U5 | `rejectsLongContrastSubstance` |
| TC10S-34 | `recordExecution` | V with dose null or empty | VE: "The contrast dose is required" | U5, D61 | `requiresContrastDose` |
| TC10S-35 | `recordExecution` | V with substance `s` and dose 100×d | Saved(EXE-0001, A1, T, T, T, s, 100×d, F, "") | U5 | `acceptsMaximumContrastDose` |
| TC10S-36 | `recordExecution` | V with dose 101×d | VE: "The contrast dose must be at most 100 characters" | U5 | `rejectsLongContrastDose` |
| TC10S-37 | `recordExecution` | V with flag incident false and description `Patient did not attend` | Saved(EXE-0001, A1, T, T, T, Contrast A, 10 mL, F, "") | U5, D58/D61, Seq 24–25 | `clearsDescriptionWithoutIncident` |
| TC10S-38 | `recordExecution` | V with checks false, blank substance and dose, incident true and blank description | VE: "The safety checks must be confirmed", "The patient's consent must be confirmed", "The contrast substance is required", "The contrast dose is required" and "The incident description is required" | Shared validation rule, U5, D61, Seq 26b | `collectsAllClinicalFieldErrors` |
| TC10S-39 | `recordExecution` | V with performed false, incident true, description `Patient did not attend`; both checks and contrast sent as in V | Saved(EXE-0001, A1, F, F, F, "", "", T, Patient did not attend) | U5, C7 design Q4, D58/D62, #194, Seq 22–26 | `closesUnperformedAppointmentWithIncident` |
| TC10S-40 | `recordExecution` | TC10S-39 with incident false | VE: "A procedure that was not performed needs an incident with the reason" | U5, C7 design Q4, D62 | `requiresIncidentWhenNotPerformed` |
| TC10S-41 | `recordExecution` | TC10S-39 with description null or empty | VE: "The incident description is required" | U5, C7 design Q4, D62 | `requiresReasonWhenNotPerformed` |
| TC10S-42 | `recordExecution` | V with incident true and description 1000×i | Saved(EXE-0001, A1, T, T, T, Contrast A, 10 mL, T, 1000×i) | U5, D58/D61, #194, Seq 24–26 | `recordsPerformedIncidentAtMaximumLength` |
| TC10S-43 | `recordExecution` | TC10S-42 with description 1001×i | VE: "The incident description must be at most 1000 characters" | U5, D61 | `rejectsLongIncidentDescription` |
| TC10S-44 | `recordExecution` | TC10S-15 already succeeded; own A1 EXECUTED with EXE-0001. Submit V again with incident true and description `i` | VE: exactly one "The appointment A1 has already been executed"; A1 stays EXECUTED, one execution remains, and all its fields still match the first result | Shared validation rule, U3/U5, D61–D62, D-022, Server, #196 | `rejectsSecondRecordAndKeepsOriginalImmutable` |
| TC10S-45 | `recordExecution` | V with both checks false, both contrast fields empty, incident true and description `i` | VE: "The safety checks must be confirmed", "The patient's consent must be confirmed", "The contrast substance is required" and "The contrast dose is required" | Shared validation rule, U5, D61 | `checksPerformedRequirementsWithAnIncident` |
| TC10S-46 | `recordExecution` | TC10S-45 with performed false | Saved(EXE-0001, A1, F, F, F, "", "", T, i) | U5, C7 design Q4, D58/D62, Seq 22–26 | `acceptsUnperformedWithOnlyIncidentReason` |
| TC10S-47 | `recordExecution` | V with `executionId = EXE-0099`, `patientId = P9`, `testTypeId = T9`, `physician = p2`, `executedAt = 2000-01-01T09:00:00` | Saved(EXE-0001, A1, T, T, T, Contrast A, 10 mL, F, "") as in TC10S-15. Returned and persisted fields use EXE-0001, P1, T1, p1 and 2026-11-29T10:15:30 | U5, Common, David Q2 | `overwritesClientSuppliedServerFields` |
| TC10S-48 | `recordExecution` | V with safety unchecked for own A1 CANCELLED | One VE: "The appointment A1 is cancelled" and "The safety checks must be confirmed". No order asserted | Shared validation rule, U3/U5, David Q1 | `collectsAppointmentAndClinicalErrors` |
| TC10S-49 | `recordExecution` | `p1`, valid V for BOOKED A1 with `physician = null` | VE: "The appointment A1 is not in your worklist". No execution write, C5 status change or C7 audit | [UC10 server plan, lines 45–47](../../plans/UC10-server.md#L45-L47), [UC10 server plan Q5](../../plans/UC10-server.md), U3/U5, [David's fix](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/commit/77313e3d51662f8148955ab3e911d52ce44e937f) | `rejectsAppointmentWithoutPhysician` |
| TC10S-50 | `startExecution` | `p1`, appointment ID `"   "` (spaces only) | VE: "The appointment is required". No C5 lookup or C7 audit | Marcos PR #256 (S-Q6), U3–U4 | `rejectsSpacesOnlyAppointmentIdOnStart` |
| TC10S-51 | `recordExecution` | V with appointment ID `"   "` (spaces only) | VE: "The appointment is required". No C5 lookup, execution write or C7 audit | Marcos PR #256 (S-Q6), U3/U5 | `rejectsSpacesOnlyAppointmentIdOnRecord` |
| TC10S-52 | `recordExecution` | V with substance `"   "`, dose `"   "`, incident true and description `"   "` | VE: "The contrast substance is required", "The contrast dose is required" and "The incident description is required" | Marcos PR #256 (S-Q6), U5 | `rejectsSpacesOnlyClinicalFields` |
| TC10S-53 | `recordExecution` | V with substance `"  Contrast A  "`, dose `"  10 mL  "`, incident true and description `"  Mild nausea  "` | Saved(EXE-0001, A1, T, T, T, "  Contrast A  ", "  10 mL  ", T, "  Mild nausea  ") — surrounding spaces kept as received | Marcos PR #256 (S-Q6), U5 | `keepsSurroundingSpacesInClinicalFields` |
| TC10S-54 | `recordExecution` | V with substance `" " + 99×s + " "` (101 chars) and dose `" " + 99×d + " "` (101 chars) | VE: "The contrast substance must be at most 100 characters" and "The contrast dose must be at most 100 characters" | Marcos PR #256 (S-Q6), U5 | `countsSurroundingSpacesTowardContrastLimits` |
| TC10S-55 | `recordExecution` | V with incident true and description `" " + 999×i + " "` (1001 chars) | VE: "The incident description must be at most 1000 characters" | Marcos PR #256 (S-Q6), U5 | `countsSurroundingSpacesTowardIncidentLimit` |

### Common classes of UC10

The DTOs hold data. The service applies the validation rules in U3 and U5. The shared interface declares
operations and exceptions. The service cases exercise that contract.

| ID | Class and input | Expected result | Source | JUnit method |
|---|---|---|---|---|
| TC10C-01 | Construct recorded `ProcedureExecution` with all 13 fields | Getters expose all supplied fields. A recorded execution has no public state-changing operation | [C7 common UML, lines 4–20](../../design/common/C7-common.puml#L4-L20), [C7 design, line 107](../../plans/C7-design.md#L107), D61 | `exposesRecordedFieldsAndHasNoMutators` |
| TC10C-02 | Construct `ProcedureExecution` request with five server fields unset and clinical data supplied | The request can be constructed with unset server fields. Getters expose those fields as unset and retain the supplied clinical data | [C7 common UML, lines 4–20](../../design/common/C7-common.puml#L4-L20), [C7 design, line 107](../../plans/C7-design.md#L107) | `acceptsInputWithoutServerFields` |
| TC10C-03 | Construct `ExecutionFormView` from an appointment, patient and test type | The three getters expose the corresponding objects in the derived view | [C7 common UML, lines 22–28](../../design/common/C7-common.puml#L22-L28), [C7 design, lines 108 and 164](../../plans/C7-design.md#L108) | `exposesAppointmentPatientAndTestType` |

## 5. Not covered / Not defined

- **Q1. Validation aggregation and ordering.** Design answer (David, 29/11). A blank appointment ID or an unknown appointment returns only that error. For an existing appointment, `recordExecution` collects appointment and clinical errors in one list when the test type is available (TC10S-48). If reading the test type fails, only that error is returned. *Current behaviour (David, 29/11), not asserted until Design confirms it*: appointment errors precede clinical errors, with each group in check order.
- **Q2. Pre-filled server fields.** Design answer (David, 29/11). The server ignores and overwrites client-supplied `executionId`, `patientId`, `testTypeId`, `physician` and `executedAt` with the server values (TC10S-47).
- **Q3. C5 lookup and integration audit.** Design answer (David, 29/11). C7 propagates the [C5 lookup exception](../../../common/src/main/java/es/uclm/esi/iso2/common/appointments/contracts/IAppointmentService.java#L122-L133) for an unknown appointment with the same message. Neither C5 nor C7 records an event for that call (TC10S-09/20). Integration retains C5 and C3 events alongside C7 events. Successful `startExecution` has no C7 event of its own.
- **Q4. Dependency failures and competing calls.** *Current behaviour (David, 29/11), not asserted until Design confirms it*: C7 lets dependency exceptions propagate, with the test-type rule already confirmed in Q1. A save failure after C5 marks an appointment leaves it marked. Validation, marking and saving are separate calls without concurrency protection across them.
- **Q5. Worklist ties.** *Current behaviour (David, 29/11), not asserted until Design confirms it*: C7 sorts by start alone and preserves the order supplied by C5 for entries with the same start.
- **Q7. ID counter edge cases.** *Current behaviour (David, 29/11), not asserted until Design confirms it*: the counter is per service instance. It starts from zero on construction and skips IDs already in the repository, so a reconstructed service can fill a gap. The four-digit format sets a minimum width, so EXE-10000 follows EXE-9999 if available.
- **Q8. Active patient precondition.** *Current behaviour (David, 29/11), not asserted until Design confirms it*: C7 applies no additional active-patient check. `startExecution` reads the linked patient through C3, and `recordExecution` takes the patient ID from the appointment.
- **Q9. Missing physician message.** Closed (doc/plans/UC10-server.md Q5, David Calzado Olmo, 29/11/2026). Answer: same message as an appointment of another physician, `"The appointment A1 is not in your worklist"`. TC10S-49 asserts it.
- **Q10. DTO validation and copies.** Should either common constructor reject malformed data or should `ExecutionFormView` return defensive copies? The common UML and C7 design define the fields and service validation without specifying either DTO behaviour.
