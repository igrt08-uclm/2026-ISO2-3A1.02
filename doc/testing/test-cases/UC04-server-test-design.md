# Test design · UC04 – Server (C6 v1.1.0) · #192 – Submit incident reports and satisfaction surveys

Designed by Testing (Adam Gouram) following lesson T.04.

T.04 test design for `PatientFeedbackService`, its in-memory repositories and the UC04 common domain types (`SurveyAspect`, `IncidentReport`, `SatisfactionSurvey`). Each `TC04S` case has one JUnit method in `server/c6-portal`, and each `TC04C` case has one JUnit method in `common` (the UC04 client will continue the `TC04C` numbering later).
[UC04 #190](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/190) and
[server #192](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/192) define the acceptance criteria.

**Source key.** **Plan Qn** and **State for Adam** refer to the questions and handoff in [the UC04 server plan](../../plans/UC04-server.md).
**C1–C3, C5** are rules 1–3 and 5 under [C6 domain rules, lines 178–221](../../plans/C6-design.md#L178-L221) (plus [line 41](../../plans/C6-design.md#L41)).
**D46–D48, D54–D55** are [AN-C6 decisions](../../analysis/AN-C6-DECISIONS.md).
The [server UML](../../design/C6-server-design.puml#L43-L47) and [common UML](../../design/common/C6-common.puml#L44-L79) define the classes and contract.

**Fixtures.** Fixed clock at `2026-11-29T10:00:00Z` (UTC). `patient` has `USE_PATIENT_PORTAL` and is linked to `P1` unless specified. `staff` does not have `USE_PATIENT_PORTAL`. `A1` is owned by `P1` unless specified. The C5 double stores appointments and filters by the requested patient. The C2 double supplies named test types with preparation instructions (`T1`, `T2`). Use fresh empty in-memory incident-report and satisfaction-survey repositories (Plan Q9) and a recording C6 audit per case.

## 1. Parameters and testing values

| Operations | Parameter/state | Equivalence classes | Testing values |
|---|---|---|---|
| All three | Requester permission | `USE_PATIENT_PORTAL` granted / denied | `patient` versus `staff` without `USE_PATIENT_PORTAL` (Conjeture) |
| All three | Patient linked to account | Valid / missing | `P1`, `null` (Limit Val.), spaces `"   "` (Conjeture) |
| Report, survey | Appointment ID | Own, absent, belongs to another account, blank | `A1`, `AX`, `A2`, `null` (Limit Val.), spaces `"   "` (Conjeture) |
| List | Appointments and C2 lookup | Empty / mixed statuses and times; metadata available / denied / invalid | Empty list (Limit Val.); unsorted mix of past, future, `BOOKED`, `RESCHEDULED`, `CANCELLED`, `EXECUTED` and another patient's appointment; C2 returning `TestType`, throwing `AccessDeniedException` and throwing `ValidationException` (Conjeture) |
| Incident report | Appointment time | Past / upcoming own appointment | `-1` min (`BOOKED`), `+1` min (`RESCHEDULED`) (`CANCELLED` deferred to §5) |
| Incident report | Description | Blank, valid, too long | `null`, `""` (Limit Val.), `"   "` (Conjeture); valid text, surrounding spaces (Conjeture, Plan Q4); 1000 and 1001 characters (Limit Val.) |
| Incident report | Existing reports | Empty / existing report on same appointment | 0 reports (`INC-0001`), 2 reports on `A1` (`INC-0001`, `INC-0002`, Limit Val., Plan Q5) |
| Survey | Appointment status | `BOOKED` or `RESCHEDULED` / `CANCELLED` | Past `BOOKED`, past `RESCHEDULED`, future `CANCELLED` (`EXECUTED` deferred to §5) |
| Survey | Appointment start time | Past / exact now / future | `-1` min, `0` min, `+1` min relative to `now(clock)` (Limit Val., Plan Q3) |
| Survey | Existing survey | None / already submitted for appointment / submitted for another appointment | Empty repo (`SRV-0001`), duplicate on `A1`, second survey on `A3` (`SRV-0002`, Limit Val., Plan Q5) |
| Survey | Ratings map | Null map, missing aspect, null value, out of range, valid | `null` (Limit Val.), 3 of 4 aspects, `null` value for one aspect (Conjeture); `0`, `1`, `5`, `6` (Limit Val.) |
| Survey | Comments | Null, empty, valid, too long | `null` (saved as `""`, Limit Val., Plan Q4), `""` (Limit Val.), surrounding spaces (Conjeture, Plan Q4), 1000 and 1001 characters (Limit Val.) |
| Repositories | Stored reports / surveys | Empty / multiple entries across patients and appointments | Missing ID (`null`), empty list (Limit Val.), 2 entries for `P1`/`A1` and 1 for `P2`/`A2` |
| Common domain | `SurveyAspect`, `IncidentReport`, `SatisfactionSurvey` | Enum literals; all fields; non-null vs `null` ratings/comments | All 4 `SurveyAspect` literals; non-null fields; `null` ratings and `null` comments (Limit Val.); external mutation of input and returned map (Conjeture) |

## 2. Combination of the values

- Pairwise operation × required permission gives 3 × 2 = 6 combinations. Each operation has allowed and denied cases.
- Each-use cases cover the shared linked-patient and appointment-ID checks across operations, with ordered precedence exercised explicitly per Plan Q3: denied permission before validation (`05`, `14`, `29`), missing linked patient before appointment ID (`15`, `30`), blank/unknown/other-patient appointment before description or survey checks (`16`–`19`, `31`–`32`), `CANCELLED` before not-past (`33`), duplicate survey before ratings/comments (`36`), and combined ratings + comments errors in a single `ValidationException` (`43`).
- The mixed listing fixture (`02`) covers all appointment statuses, past and future times, ownership filtering, descending start order, `hasPendingRescheduleRequest = false`, and C2 enrichment. Separate fallback tests (`03`, `04`) cover each declared C2 exception.
- Every boundary value for description length (1000/1001), comments length (1000/1001), rating scale (0/1/5/6), and start time (-1/0/+1 min) has its own isolated case.
- There are 45 server cases (`TC04S-01`..`TC04S-45`, including 2 repository cases for persistence coverage) and 4 common C6 cases (`TC04C-01`..`TC04C-04`). The text and timestamp domains are unbounded.

## 3. Coverage (white box)

The decision table uses the last two digits of `TC04S` IDs. Precedence comes from Plan Q3.

| Decision | True | False |
|---|---|---|
| `USE_PATIENT_PORTAL` granted per operation | 01, 09, 24 | 05, 14, 29 |
| Linked patient missing (`null` or blank) | 06, 07, 15, 30 | 01, 09, 24 |
| Appointment ID `null` or blank | 16, 17, 31 | 09, 24 |
| Match found in linked patient's appointments | 09, 24 | 18, 19, 32 |
| `getMyAppointments` loop has appointments | 02 | 01, 08 |
| C2 `getTestType` succeeds | 02 | 03 (`AccessDeniedException`), 04 (`ValidationException`) |
| Incident description `null` or blank | 20, 21, 22 | 09, 12, 13, 23 |
| Incident description length > 1000 | 23 | 09, 13 |
| Survey appointment status `CANCELLED` | 33 | 24, 25 |
| Survey appointment start before `now(clock)` | 24, 25 | 34 (`== now`), 35 (`> now`) |
| Survey already exists for appointment | 36 | 24, 25 |
| Survey comments `null` | 26 | 24, 25, 27, 28, 42 |
| Survey `ratings == null` | 37 | 24, 38, 39, 40, 41 |
| Aspect rating `null` (missing key or `null` value) | 38, 39, 43 | 24, 40, 41 |
| Aspect rating out of `1..5` (`< 1 \|\| > 5`) | 40, 41, 43 | 24, 25 |
| Survey comments length > 1000 | 42, 43 | 24, 28 |
| Survey validation errors non-empty | 37–43 | 24–28 |

**Condition/decision and MC/DC.**
- `patientId == null || patientId.isBlank()`: `null` short-circuits (06, 30); non-null blank isolates `isBlank()` (07, 15); valid `P1` makes both false (01, 09, 24).
- `appointmentId == null || appointmentId.isBlank()`: `null` short-circuits (16); non-null blank isolates `isBlank()` (17, 31); valid `A1` makes both false (09, 24).
- `text == null || text.isBlank()` (incident description): `null` short-circuits (20); non-null empty/spaces isolates `isBlank()` (21, 22); valid text makes both false (09).
- `rating < 1 || rating > 5`: `0` isolates `rating < 1` (40); `6` isolates `rating > 5` (41); boundary values `1` and `5` make both false (24, 25).
- In `SatisfactionSurvey` (`common`), `ratings == null` and `comments == null` are each evaluated both true (`TC04C-04`) and false (`TC04C-03`).

## 4. Test cases

**VE** means one `ValidationException` with exactly the stated message(s) and no report or survey saved. Per §5 (open question 2), validation-error cases do **not** assert whether an audit entry is emitted for rejected submissions. For multi-error survey cases (`TC04S-43`), the case checks all expected messages without asserting order. **Deny** means `AccessDeniedException` for the requester (message `Access denied to <requester>`) and exactly one C6 `ACCESS_DENIED` event on `USE_PATIENT_PORTAL`. **C6 access audit** is `(patient, APPOINTMENTS_ACCESSED, PATIENT:P1)`.

### Service cases (`PatientFeedbackServiceTest`)

| ID | Operation | Input and precondition | Expected result | Source | JUnit method |
|---|---|---|---|---|---|
| TC04S-01 | `getMyAppointments` | Patient; no own appointments | Empty list; C6 access audit for `P1` | C1/C2/C5, #192 | `listsEmptyAppointments` |
| TC04S-02 | `getMyAppointments` | Patient; own past `EXECUTED` (-3 min), past `BOOKED` (-2 min), past `RESCHEDULED` (-1 min), future `BOOKED` (+1 min), future `CANCELLED` (+2 min) added out of order, plus `P2`'s appointment | All 5 own appointments sorted by start descending (+2, +1, -1, -2, -3); excludes `P2`; verifies C5 args `(patient, P1)`; each view enriched with C2 name/preparation and `hasPendingRescheduleRequest == false`; C6 access audit | C1/C2/C5 (`C6-design.md:213`), D48, #192 | `listsAllOwnAppointmentsDescendingAndEnriched` |
| TC04S-03 | `getMyAppointments` | Patient; `T1` lookup throws `AccessDeniedException`, `T2` lookup succeeds | Both listed in descending start order; `T1` view has empty name and preparation, `T2` view has its metadata; C6 access audit | Plan Q7, C5 | `listsAppointmentWhenTestTypeAccessIsDenied` |
| TC04S-04 | `getMyAppointments` | Patient; `T1` lookup throws `ValidationException` | Listed with empty name and preparation; C6 access audit | Plan Q7, C5 | `listsAppointmentWhenTestTypeIsInvalid` |
| TC04S-05 | `getMyAppointments` | Staff without `USE_PATIENT_PORTAL` | Deny `USE_PATIENT_PORTAL`; no linked-patient or C5 lookup | C1, D46–D47, #192 | `deniesListWithoutPortalPermission` |
| TC04S-06 | `getMyAppointments` | Patient permission with `null` linked patient | VE: `No patient record is linked to this user account`; no C5 lookup | C2, D48 | `requiresLinkedPatientForListWhenNull` |
| TC04S-07 | `getMyAppointments` | Patient permission with spaces-only `"   "` linked patient | VE: `No patient record is linked to this user account`; no C5 lookup | C2, D48 | `requiresLinkedPatientForListWhenBlank` |
| TC04S-08 | `getMyAppointments` | 4-arg convenience constructor; patient with no appointments | Empty list; C6 access audit | Plan Q6, Plan Q9 | `listsAppointmentsWithConvenienceConstructor` |
| TC04S-09 | `submitIncidentReport` | Patient; own past `BOOKED` `A1`; valid description; empty repo | Saved `INC-0001` (`A1`, `P1`, `NOW`, description); stored in repo; audit `(patient, INCIDENT_REPORTED, INCIDENT_REPORT:INC-0001)` | C1–C3/C5, Plan Q5, D54–D55, #192 | `submitsIncidentReportForPastOwnAppointment` |
| TC04S-10 | `submitIncidentReport` | Patient; own upcoming `RESCHEDULED` `A1`; valid description | Saved `INC-0001` (`A1`, `P1`, `NOW`, description); stored in repo; audit `INCIDENT_REPORTED` on `INCIDENT_REPORT:INC-0001` | C5 (`C6-design.md:214`), Plan Q5, #192 | `submitsIncidentReportForUpcomingOwnAppointment` |
| TC04S-11 | `submitIncidentReport` | Patient; own `A1`; submit two incident reports in sequence | First saved as `INC-0001`, second as `INC-0002`, both stored for `A1` and `P1`, both audited (`INC-0001` then `INC-0002`) | C5 (`C6-design.md:41,214`), Plan Q5, D55 | `submitsMultipleIncidentReportsForSameAppointment` |
| TC04S-12 | `submitIncidentReport` | Patient; own `A1`; description `"  Long delay at reception  "` | Saved with trimmed description `"Long delay at reception"`; audited | Plan Q4 | `trimsIncidentDescriptionBeforeSaving` |
| TC04S-13 | `submitIncidentReport` | Patient; own `A1`; description of 1000 characters | Saved with all 1000 characters; audited | C5 (`C6-design.md:214`) | `acceptsIncidentDescriptionAtMaxLength` |
| TC04S-14 | `submitIncidentReport` | Staff without `USE_PATIENT_PORTAL`; `null` ID and `null` description | Deny `USE_PATIENT_PORTAL` before validation; nothing saved | C1, Plan Q3, #192 | `deniesIncidentReportWithoutPortalPermission` |
| TC04S-15 | `submitIncidentReport` | Patient permission with `"   "` linked patient; `null` ID and `null` description | VE: `No patient record is linked to this user account`; no C5 lookup; nothing saved | C2, Plan Q3 | `requiresLinkedPatientBeforeCheckingIncidentInput` |
| TC04S-16 | `submitIncidentReport` | Patient; `null` appointment ID | VE: `The appointment is required`; no C5 lookup; nothing saved | C3, Plan Q3 | `rejectsNullAppointmentIdForIncident` |
| TC04S-17 | `submitIncidentReport` | Patient; `"   "` appointment ID | VE: `The appointment is required`; no C5 lookup; nothing saved | C3, Plan Q3 | `rejectsBlankAppointmentIdForIncident` |
| TC04S-18 | `submitIncidentReport` | Patient; unknown `"AX"`, `null` description | VE: `The appointment AX was not found for your account`; nothing saved | C3, Plan Q3, #192 | `rejectsUnknownAppointmentIdForIncident` |
| TC04S-19 | `submitIncidentReport` | Patient; `A2` owned by `P2`, valid description | VE: `The appointment A2 was not found for your account`; nothing saved | C3, D48, #192 | `rejectsAnotherPatientsAppointmentForIncident` |
| TC04S-20 | `submitIncidentReport` | Patient; own `A1`; `null` description | VE: `The incident description is required`; nothing saved | C5 (`C6-design.md:214`), #192 | `rejectsNullIncidentDescription` |
| TC04S-21 | `submitIncidentReport` | Patient; own `A1`; empty `""` description | VE: `The incident description is required`; nothing saved | C5 (`C6-design.md:214`), #192 | `rejectsEmptyIncidentDescription` |
| TC04S-22 | `submitIncidentReport` | Patient; own `A1`; spaces-only `"   "` description | VE: `The incident description is required`; nothing saved | C5 (`C6-design.md:214`), Plan Q4 | `rejectsSpacesOnlyIncidentDescription` |
| TC04S-23 | `submitIncidentReport` | Patient; own `A1`; description of 1001 characters | VE: `The incident description must be at most 1000 characters`; nothing saved | C5 (`C6-design.md:214`) | `rejectsIncidentDescriptionOverMaxLength` |
| TC04S-24 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1` (-1 min); all 4 aspects rated (including 1 and 5); valid comments | Saved `SRV-0001` (`A1`, `P1`, `NOW`, ratings, comments); returned ratings map unmodifiable; stored in repo; audit `(patient, SURVEY_SUBMITTED, SATISFACTION_SURVEY:SRV-0001)` | C1–C3/C5, Plan Q5, D54–D55, #192 | `submitsSurveyForPastBookedAppointment` |
| TC04S-25 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1` (already has `SRV-0001`) and own past `RESCHEDULED` `A3` (-1 min); boundary ratings 1 and 5; empty `""` comments | Saved `SRV-0002` (`A3`, `P1`, `NOW`, ratings, `""`); `SRV-0001` retained; audit `SURVEY_SUBMITTED` on `SATISFACTION_SURVEY:SRV-0002` | C5 (`C6-design.md:41,215-221`), Plan Q5, #192 | `submitsSurveyForPastRescheduledAppointmentAndIncrementsId` |
| TC04S-26 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1`; valid ratings; `null` comments | Saved with `comments == ""`; audited | C5 (`C6-design.md:220`), Plan Q4 | `normalizesNullCommentsToEmptyString` |
| TC04S-27 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1`; valid ratings; comments `"  Very attentive staff  "` | Saved with trimmed comments `"Very attentive staff"`; audited | Plan Q4 | `trimsSurveyCommentsBeforeSaving` |
| TC04S-28 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1`; valid ratings; comments of 1000 characters | Saved with all 1000 characters; audited | C5 (`C6-design.md:220`) | `acceptsSurveyCommentsAtMaxLength` |
| TC04S-29 | `submitSatisfactionSurvey` | Staff without `USE_PATIENT_PORTAL`; `null` ID, `null` ratings, `null` comments | Deny `USE_PATIENT_PORTAL` before validation; nothing saved | C1, Plan Q3, #192 | `deniesSurveyWithoutPortalPermission` |
| TC04S-30 | `submitSatisfactionSurvey` | Patient permission with `null` linked patient; `null` ID | VE: `No patient record is linked to this user account`; no C5 lookup; nothing saved | C2, Plan Q3 | `requiresLinkedPatientForSurvey` |
| TC04S-31 | `submitSatisfactionSurvey` | Patient; `"   "` appointment ID | VE: `The appointment is required`; no C5 lookup; nothing saved | C3, Plan Q3 | `rejectsBlankAppointmentIdForSurvey` |
| TC04S-32 | `submitSatisfactionSurvey` | Patient; past `BOOKED` `A2` owned by `P2`; valid ratings | VE: `The appointment A2 was not found for your account`; nothing saved | C3, D48, #192 | `rejectsAnotherPatientsAppointmentForSurvey` |
| TC04S-33 | `submitSatisfactionSurvey` | Patient; own future `CANCELLED` `A1` (+1 min); valid ratings | VE: `Cancelled appointments cannot receive a satisfaction survey`; nothing saved | C5 (`C6-design.md:216`), Plan Q3 | `rejectsCancelledAppointmentBeforeTimeCheck` |
| TC04S-34 | `submitSatisfactionSurvey` | Patient; own `BOOKED` `A1` starting at `NOW` (0 min); valid ratings | VE: `Satisfaction surveys can only be submitted for past appointments`; nothing saved | C5 (`C6-design.md:217`), Plan Q3, #192 | `rejectsSurveyAtExactStartTime` |
| TC04S-35 | `submitSatisfactionSurvey` | Patient; own `BOOKED` `A1` starting after `NOW` (+1 min); valid ratings | VE: `Satisfaction surveys can only be submitted for past appointments`; nothing saved | C5 (`C6-design.md:217`), #192 | `rejectsSurveyForFutureAppointment` |
| TC04S-36 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1` that already has `SRV-0001`; `null` ratings and 1001-char comments | VE: `A satisfaction survey has already been submitted for this appointment`; existing survey retained | C5 (`C6-design.md:218`), Plan Q3, #192 | `rejectsDuplicateSurveyBeforeValidatingRatingsAndComments` |
| TC04S-37 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1`; `null` ratings, valid comments | VE: `A rating for every aspect is required`; nothing saved | C5 (`C6-design.md:219`) | `rejectsNullRatingsMap` |
| TC04S-38 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1`; ratings missing `FACILITIES`, valid comments | VE: `A rating for every aspect is required`; nothing saved | C5 (`C6-design.md:219`) | `rejectsMissingSurveyAspect` |
| TC04S-39 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1`; all 4 keys present with `COMMUNICATION = null`, valid comments | VE: `A rating for every aspect is required`; nothing saved | C5 (`C6-design.md:219`) | `rejectsNullRatingValue` |
| TC04S-40 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1`; `WAITING_TIME = 0`, others valid | VE: `Every rating must be between 1 and 5`; nothing saved | C5 (`C6-design.md:219`) | `rejectsRatingBelowMinimum` |
| TC04S-41 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1`; `CARE_QUALITY = 6`, others valid | VE: `Every rating must be between 1 and 5`; nothing saved | C5 (`C6-design.md:219`) | `rejectsRatingAboveMaximum` |
| TC04S-42 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1`; valid ratings; comments of 1001 characters | VE: `Comments must be at most 1000 characters`; nothing saved | C5 (`C6-design.md:220`) | `rejectsSurveyCommentsOverMaxLength` |
| TC04S-43 | `submitSatisfactionSurvey` | Patient; own past `BOOKED` `A1`; ratings missing `FACILITIES` and `WAITING_TIME = 0`, plus comments of 1001 characters | One VE containing `A rating for every aspect is required`, `Every rating must be between 1 and 5` and `Comments must be at most 1000 characters`; nothing saved | C5 (`C6-design.md:219-220`), Plan Q3 | `collectsRatingsAndCommentsErrorsTogether` |

### Repository cases (`InMemoryIncidentReportRepositoryTest`, `InMemorySatisfactionSurveyRepositoryTest`)

| ID | Class | Input and precondition | Expected result | Source | JUnit method |
|---|---|---|---|---|---|
| TC04S-44 | `InMemoryIncidentReportRepository` | Empty repo, then save two reports for `P1`/`A1` and one for `P2`/`A2` | Starts empty; `findById` returns matching report or `null`; `findByPatient`, `findByAppointment` and `findAll` filter accurately in insertion order | `C6-design.md:132-137`, Plan Q9 | `storesAndQueriesIncidentReports` |
| TC04S-45 | `InMemorySatisfactionSurveyRepository` | Empty repo, then save surveys for `P1`/`A1`, `P1`/`A3` and `P2`/`A2` | Starts empty; `findById` and `findByAppointment` return matching survey or `null`; `findByPatient` and `findAll` filter accurately in insertion order | `C6-design.md:138-143`, Plan Q9 | `storesAndQueriesSatisfactionSurveys` |

### Common classes of UC04 (`PatientFeedbackDomainTest`)

| ID | Input | Expected result | Source | JUnit method |
|---|---|---|---|---|
| TC04C-01 | Read `SurveyAspect.values()` | Exactly the four literals `CARE_QUALITY`, `WAITING_TIME`, `COMMUNICATION`, `FACILITIES` | [C6 common UML, lines 44–51](../../design/common/C6-common.puml#L44-L51), `C6-design.md:96`, D54 | `exposesTheFourSurveyAspects` |
| TC04C-02 | Construct `IncidentReport` with all five fields | Every getter exposes its supplied value | [C6 common UML, lines 53–61](../../design/common/C6-common.puml#L53-L61), `C6-design.md:97`, D54–D55 | `incidentReportExposesItsFields` |
| TC04C-03 | Construct `SatisfactionSurvey` with all six fields (non-null ratings map and comments); mutate original map; try mutating returned map | Every getter exposes its supplied value; mutating the caller's map does not affect `getRatings()`; `getRatings()` throws `UnsupportedOperationException` on `put` | [C6 common UML, lines 63–72](../../design/common/C6-common.puml#L63-L72), `C6-design.md:98`, D54–D55 | `satisfactionSurveyExposesFieldsAndProtectsRatings` |
| TC04C-04 | Construct `SatisfactionSurvey` with `null` ratings and `null` comments | `getRatings()` is empty and unmodifiable; `getComments()` returns `""` | `C6-design.md:98,220`, Plan Q4 | `satisfactionSurveyNormalizesNullRatingsAndComments` |

## 5. Not covered / Not defined

The following three open questions from [the UC04 server plan](../../plans/UC04-server.md) are not asserted by any test until Design confirms them:

- **Q1 (Design – Marcos, Denis).** Can a past `EXECUTED` appointment receive a satisfaction survey (`C6-design.md:41` names only `BOOKED`/`RESCHEDULED`, while `C6-design.md:216` checks `status != CANCELLED`)?
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: accepted (`status != CANCELLED`).
- **Q2 (Design).** Should rejected incident-report or satisfaction-survey submissions (validation errors) be recorded in the audit log?
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: only permission denials (`ACCESS_DENIED`) are audited; validation errors leave no audit entry.
- **Q3 (Design).** Can an incident report be submitted about a `CANCELLED` appointment (`C6-design.md:41,214` says any status, while the plan asks Design to confirm)?
  Current behaviour (Javier, 29/11), not asserted until Design confirms it: accepted (any own appointment, regardless of status).
- **Integration.** `server-c6-portal` depends only on `common` and does not link the C1, C2 or C5 implementations. Unit tests use hand-written doubles and a fixed `Clock`; cross-component wiring with real C1/C2/C5 services (including C5's own `APPOINTMENT_ACCESSED` audit) belongs to integration testing.
