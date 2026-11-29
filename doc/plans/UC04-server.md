# Plan – UC04 – Server (#192)

| | |
|---|---|
| **Sub-issue** | #192 *UC04 – Server (C6 v1.1.0)* · branch `feature/UC04-server` (from `develop`, `e9ee53b`) |
| **Use case** | #190 *UC04* · FR04 · component C6 1.1.0 (`doc/plans/C6-design.md:11`) |
| **Specification** | #192, #190; `doc/plans/C6-context.md`; AN-C6 D46–D48, D54, D55 (`doc/analysis/AN-C6-DECISIONS.md`); D-022, D-032, D-033 |
| **Design** | `doc/plans/C6-design.md` (lines 96–98, 111–114, 122–124, 132–143, 178–196, 212–221) · `doc/design/C6-server-design.puml:43-46, 154-163` · `doc/design/common/C6-common.puml` |
| **Plan approved by** | Javier Villanueva Crespo, 2026-11-29 |

## Questions and answers
Answered by Javier on 29/11/2026.
- **Q1 – Versions and poms (rule 9)?** **A:** Yes, in a separate first step: `common` from `1.16.0-SNAPSHOT` to
  `1.17.0-SNAPSHOT` (`common/pom.xml:14`, `pom.xml:29`) and `server-c6-portal` from `1.0.0-SNAPSHOT` to
  `1.1.0-SNAPSHOT` (`server/c6-portal/pom.xml:15`, `pom.xml:59`); parent stays `0.5.0`. To be confirmed by Ignacio
  (open question b).
- **Q2 – Survey for a past `EXECUTED` appointment?** **A:** Accepted, provisionally: the rule applied is
  `status != CANCELLED` (`C6-design.md:216`), although `C6-design.md:41` only names `BOOKED`/`RESCHEDULED` (written
  before `EXECUTED` existed, C5 patch D62). Open question to Design (a).
- **Q3 – Order of the checks?** **A:** permission → linked patient → blank appointment id → not found for the account
  → (survey only) `CANCELLED` → not past (`start.isBefore(now(clock))`; equal to now is not past) → already has a
  survey → ratings → comments. Ratings and comments errors go together in one `ValidationException(List)`; the
  incident description is a single error.
- **Q4 – Trimming?** **A:** `description` and `comments` are trimmed before validating and the trimmed text is saved
  (as UC01, `98626a1`); `comments == null` is saved as `""` (`C6-design.md:220`).
- **Q5 – Ids?** **A:** `INC-%04d` and `SRV-%04d` with `findAll().size() + 1` (`C6-design.md:97-98`).
- **Q6 – Constructors?** **A:** Two: a full one (`IIncidentReportRepository`, `ISatisfactionSurveyRepository`,
  `IAppointmentService`, `ISystemParameterService`, `IRoleManagementService`, `IAuditRecorder`, `Clock`) and one without
  repositories and clock (`new InMemory…Repository()`, `Clock.systemDefaultZone()`) (`C6-design.md:123`,
  `PatientAppointmentService.java:63-82`).
- **Q7 – Reuse of UC01 code?** **A:** The private helpers (`checkPermission`, `linkedPatientId`, the lookup of an own
  appointment, the view with empty name and preparation when `getTestType` fails) are copied into
  `PatientFeedbackService`; `PatientAppointmentService` is not touched (rule 2).
- **Q8 – Coverage of `common` (D-033)?** **A:** As in UC01: steps are committed with the full build possibly red on
  the coverage of `common` until Adam adds his tests; each step is checked with `-Djacoco.skip=true`.
- **Q9 – Seed data?** **A:** None: both repositories start empty (`LinkedHashMap`, `C6-design.md:132-143`). The C5 seed
  (patch 1.2.1) already has a past appointment of `P-0001`.

### Already fixed by Design (no question)
- Limits: description and comments at most 1000 characters (`C6-design.md:214, 220`); the 500 of UC01 is only for
  reschedule requests.
- `CANCELLED` appointments never receive a survey (`C6-design.md:216`); AN D55 is silent, the design wins
  (`C6-context.md`, *Discrepancies*).
- `getMyAppointments`: all statuses, sorted by `start` descending, `hasPendingRescheduleRequest = false`, audited as
  `APPOINTMENTS_ACCESSED` / `PATIENT:<patientId>` (`C6-design.md:182, 213`); `getTestType` failure gives an empty name
  and preparation, as UC01 (confirmed by Marcos for UC01).
- Denials audited as `ACCESS_DENIED` with the permission as resource (`C6-design.md:179`, confirmed by Marcos).

## Design summary (what the code does)
- **Permission (D46):** every operation needs `USE_PATIENT_PORTAL`; on failure
  `auditRecorder.register(requester, "ACCESS_DENIED", "USE_PATIENT_PORTAL")` and `AccessDeniedException(requester)`.
- **Linked patient (D48):** `getLinkedPatientId(requester)`; null/blank → `"No patient record is linked to this user account"`.
- **Lookup:** `appointmentService.getAppointmentsOfPatient(requester, patientId)`; blank id → `"The appointment is
  required"`; not in the list → `"The appointment " + id + " was not found for your account"`.
- **`getMyAppointments`:** see above.
- **`submitIncidentReport`:** any own appointment (any status, past or upcoming); description blank →
  `"The incident description is required"`, longer than 1000 → `"The incident description must be at most 1000
  characters"`; saves `IncidentReport` (`INC-0001`, `submittedAt = now(clock)`); audit `INCIDENT_REPORTED`,
  `INCIDENT_REPORT:<reportId>`.
- **`submitSatisfactionSurvey`:** texts of `C6-design.md:216-220` (cancelled, not past, already submitted, missing
  rating, rating out of 1..5, comments longer than 1000); saves `SatisfactionSurvey` (`SRV-0001`, unmodifiable copy of
  `ratings`); audit `SURVEY_SUBMITTED`, `SATISFACTION_SURVEY:<surveyId>`.
- Reports and surveys are immutable and never deleted (D55, D-022).

```mermaid
flowchart LR
  P[Patient client] --> S[PatientFeedbackService]
  S -->|hasPermission / getLinkedPatientId| C1[IRoleManagementService C1]
  S -->|getAppointmentsOfPatient| C5[IAppointmentService C5]
  S -->|getTestType| C2[ISystemParameterService C2]
  S -->|save / findAll| RI[(InMemoryIncidentReportRepository)]
  S -->|findByAppointment / save / findAll| RS[(InMemorySatisfactionSurveyRepository)]
  S -->|register| AU[IAuditRecorder]
```

## Files
| File | Action | What |
|---|---|---|
| `common/pom.xml`, `pom.xml`, `server/c6-portal/pom.xml` | change | `common` `1.17.0-SNAPSHOT`, `server-c6-portal` `1.1.0-SNAPSHOT` (rule 9, granted in Q1) |
| `common/.../common/portal/domain/SurveyAspect.java` | create | `CARE_QUALITY`, `WAITING_TIME`, `COMMUNICATION`, `FACILITIES` |
| `common/.../common/portal/domain/IncidentReport.java` | create | immutable, getters |
| `common/.../common/portal/domain/SatisfactionSurvey.java` | create | immutable, unmodifiable `ratings`, `comments` never null |
| `common/.../common/portal/contracts/IPatientFeedbackService.java` | create | the three operations |
| `server/c6-portal/.../server/portal/persistence/IIncidentReportRepository.java`, `InMemoryIncidentReportRepository.java` | create | five methods (`C6-design.md:132-137`), `LinkedHashMap`, nullable `findById` |
| `server/c6-portal/.../server/portal/persistence/ISatisfactionSurveyRepository.java`, `InMemorySatisfactionSurveyRepository.java` | create | five methods (`C6-design.md:138-143`), `LinkedHashMap`, nullable returns |
| `server/c6-portal/.../server/portal/service/PatientFeedbackService.java` | create | the control of UC04 |
| `doc/plans/C6-context.md` | change | only the line of #192 (rule 23) |

`agents/architecture.md` and `agents/components.md` are not changed here (rule 23). Every new class and public method
has its Javadoc in English (rule 18).

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`, `-Djacoco.skip=true` per Q8). No tests: they are
Adam's (rule 17).
- [ ] 1. **Build (rule 9, granted):** `common` `1.17.0-SNAPSHOT` and `server-c6-portal` `1.1.0-SNAPSHOT` in the three
      poms. Commit `build(UC04): server-c6-portal 1.1.0 and common 1.17.0 (#192)`.
- [ ] 2. **common – domain:** `SurveyAspect`, `IncidentReport`, `SatisfactionSurvey`. Commit
      `feat(UC04): incident report and satisfaction survey in common (#192)`.
- [ ] 3. **common – contract:** `IPatientFeedbackService`. Commit `feat(UC04): contract of the patient feedback service (#192)`.
- [ ] 4. **server – persistence:** both repository interfaces and their in-memory implementations. Commit
      `feat(UC04): in-memory repositories of incident reports and surveys (#192)`.
- [ ] 5. **server – service:** `PatientFeedbackService` with both constructors, the copied helpers and the three
      operations (one class implementing the whole contract, no stub, rule 5). Commit
      `feat(UC04): patient feedback service (list, incident report, satisfaction survey) (#192)`.
- [ ] 6. **Context:** update the #192 line of `doc/plans/C6-context.md`. Commit
      `docs(UC04): state of the server sub-issue in the C6 context (#192)`.
- [ ] 7. **Hand over to Adam:** fill *State for Adam*, update *Status*; no push.

## Risks
- Versions may collide with another branch that takes `common` 1.17.0 (open question b): only step 1 would change.
- If Design rejects `EXECUTED` surveys (open question a), one condition and one message change in step 5.
- Coverage of `common` (D-033) may be below 80 % until Adam's tests exist (Q8).
- C5 also audits `APPOINTMENT_ACCESSED` when C6 calls `getAppointmentsOfPatient`, so each operation leaves extra
  entries (same as UC01).

## State for Adam
To be filled at step 7.

## Cases to cover
Expected results come only from `C6-design.md` and #192; where a point is open, check the error state, not the text.
- Permission: with/without `USE_PATIENT_PORTAL` in each operation; denial registered as `ACCESS_DENIED`.
- Linked patient: null, blank, valid.
- Appointment id: null, blank, unknown, of another patient, own.
- List: empty; several with mixed statuses (order by start descending); `getTestType` throwing; access audited.
- Incident: own appointment past, upcoming and cancelled; description null, blank, spaces only, 1000 and 1001
  characters (after trim); two reports for one appointment; ids `INC-0001`, `INC-0002`; audit entry.
- Survey status: `BOOKED`, `RESCHEDULED`, `EXECUTED` (provisional), `CANCELLED`.
- Survey time: start before, equal to and after `now(clock)`.
- Survey duplicate: second survey for the same appointment.
- Ratings: null map, missing aspect, null value, 0, 1, 5, 6; ratings and comments invalid together.
- Comments: null (saved as `""`), empty, 1000 and 1001 characters; returned ratings cannot be modified.
- Ids `SRV-0001`, `SRV-0002`; audit entry; report and survey stored for the requester's linked patient only.

## Verification
- [ ] Every acceptance criterion of #192: interfaces as the contracts; stored only for the sending patient and one of
      their appointments; every report and survey in the audit (UC19).
- [ ] `mvn -B verify` is green; `common` keeps 80 % of lines and 70 % of branches (D-033) once Adam's tests exist.

## Status
- **In progress:** nothing
- **Next step:** Javier approves the plan; then step 1 (poms).
- **Open questions:** (a) to Design (Marcos and Denis): can a past `EXECUTED` appointment receive a survey
  (`C6-design.md:41` vs `:216`)? Provisional: yes. (b) to Ignacio: versions `common` 1.17.0-SNAPSHOT and
  `server-c6-portal` 1.1.0-SNAPSHOT.
- **Last update:** 29/11/2026, Javier
