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
- [x] 1. **Build (rule 9, granted):** `common` `1.17.0-SNAPSHOT` and `server-c6-portal` `1.1.0-SNAPSHOT` in the three
      poms. Commit `21c8894`.
- [x] 2. **common – domain:** `SurveyAspect`, `IncidentReport`, `SatisfactionSurvey`. Commit `89830a0`.
- [x] 3. **common – contract:** `IPatientFeedbackService`. Commit `ef247d2`.
- [x] 4. **server – persistence:** both repository interfaces and their in-memory implementations. Commit `774acc2`.
- [x] 5. **server – service:** `PatientFeedbackService` with both constructors, the copied helpers and the three
      operations (one class implementing the whole contract, no stub, rule 5). Commit `dcb658f`.
- [x] 6. **Context:** update the #192 line of `doc/plans/C6-context.md`. Commit
      `docs(UC04): state of the server sub-issue in the C6 context (#192)`. Commit `c0f5b4f`.
- [x] 7. **Hand over to Adam:** fill *State for Adam*, update *Status*; no push. Commit
      `docs(UC04): state for the tests (#192)` (the one that ticks this step).

## Risks
- Versions may collide with another branch that takes `common` 1.17.0 (open question b): only step 1 would change.
- If Design rejects `EXECUTED` surveys (open question a), one condition and one message change in step 5.
- Coverage of `common` (D-033) may be below 80 % until Adam's tests exist (Q8).
- C5 also audits `APPOINTMENT_ACCESSED` when C6 calls `getAppointmentsOfPatient`, so each operation leaves extra
  entries (same as UC01).

## State for Adam
**Done (steps 1-6, no tests, no push):** on `feature/UC04-server` the server of UC04 is implemented. Last code
commits: `21c8894` (poms), `89830a0` (domain), `ef247d2` (contract), `774acc2` (repositories), `dcb658f` (service),
`14cebca` (Javadoc tags), `c0f5b4f` (C6 context).

**Modules and classes**
- `common` (1.17.0-SNAPSHOT), package `es.uclm.esi.iso2.common.portal`: `domain/SurveyAspect`, `domain/IncidentReport`,
  `domain/SatisfactionSurvey` (immutable, unmodifiable `ratings`, `comments` never null) and
  `contracts/IPatientFeedbackService` (`getMyAppointments`, `submitIncidentReport`, `submitSatisfactionSurvey`).
- `server/c6-portal` (`server-c6-portal` 1.1.0-SNAPSHOT), package `es.uclm.esi.iso2.server.portal`:
  `persistence/IIncidentReportRepository` + `InMemoryIncidentReportRepository`,
  `persistence/ISatisfactionSurveyRepository` + `InMemorySatisfactionSurveyRepository` (both start empty),
  `service/PatientFeedbackService` (two constructors: full, with repositories and `Clock`; and the short one with
  in-memory repositories and `Clock.systemDefaultZone()`).
- Dependencies to mock or fake: `IRoleManagementService` (C1), `IAuditRecorder` (C1), `IAppointmentService` (C5),
  `ISystemParameterService` (C2); use a fixed `Clock` for the time cases.

**Build**
- Per module while tests are missing: `mvn -B -ntp verify -Djacoco.skip=true -pl server/c6-portal -am` filtered as in
  `agents/token-efficiency.md`. Last run: `BUILD SUCCESS` (84 tests of the existing modules, none for UC04).
- Full `mvn -B verify` will fail on the coverage check of `server-c6-portal` (and possibly of `common`) until Adam's
  tests exist (Q8, D-033). This is expected, not a defect.

**Do not touch:** production code, poms, `AGENTS.md`, `DECISIONS.md`, `agents/`, `doc/design/`; `PatientAppointmentService`
(UC01) is untouched on purpose. Put the tests in `server/c6-portal/src/test/java` (same package as the class) and, if
you test the domain classes, in `common/src/test/java`. If a test finds a defect in the code, report it in the pull
request; do not fix the code in a test commit.

**Decisions that fix the expected behaviour:** Q2 (survey for `EXECUTED` accepted provisionally), Q3 (order of the checks:
permission, linked patient, blank id, not found, then for the survey cancelled, not past, already has survey, ratings,
comments; ratings and comments errors come together in one `ValidationException`), Q4 (texts are trimmed; null
comments saved as `""`), Q5 (ids `INC-%04d` / `SRV-%04d` from `findAll().size() + 1`), Q9 (no seed data).

**Open questions that affect the tests (do not fix them in an assertion; check the error state or the keyword)**
1. Survey for a past `EXECUTED` appointment: accepted today; `C6-design.md:41` vs `:216`. Open to Design (Marcos, Denis).
2. Audit of rejected submissions: today only the permission denial (`ACCESS_DENIED`) is audited; a rejected report or
   survey (validation error) leaves no audit entry. Not specified by Design; do not assert either way until decided.
3. Incident report about a `CANCELLED` appointment: accepted today (any status, `C6-design.md:213`); confirm with Design.
4. Versions `common` 1.17.0-SNAPSHOT and `server-c6-portal` 1.1.0-SNAPSHOT: to be confirmed by Ignacio.
5. Coverage: `server-c6-portal` stays below the D-033 minimum (80 % lines, 70 % branches) until Adam's tests are in.

## Cases to cover
Expected results come only from `C6-design.md:178-221` and #192, and the decisions Q1-Q9 above; where a point is open (see
*State for Adam*), check the error state, not the text. No test is written by the implementation agent (rule 17).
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
- **Next step:** Adam writes the JUnit tests from *Cases to cover* (rule 17). Nothing is pushed until Javier orders it; the pull request is opened by Adam.
- **Open questions:** (a) to Design (Marcos and Denis): can a past `EXECUTED` appointment receive a survey
  (`C6-design.md:41` vs `:216`)? Provisional: yes. (b) to Ignacio: versions `common` 1.17.0-SNAPSHOT and
  `server-c6-portal` 1.1.0-SNAPSHOT. (c) to Design: audit of rejected submissions and incident about a `CANCELLED`
  appointment (see *State for Adam*).
- **Last update:** 29/11/2026, Javier
