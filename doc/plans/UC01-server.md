# Plan – UC01 – Server (#189)

| | |
|---|---|
| **Sub-issue** | #189 *UC01 – Server (C6 v1.0.0)* · branch `feature/UC01-server` (from `develop`, `17ea48d`) |
| **Use case** | #187 *UC01* · FR01 · component C6 1.0.0 (`agents/components.md:39`) |
| **Specification** | #189, #187; `doc/plans/C6-context.md`; AN-C6 D46–D53 (`doc/analysis/AN-C6-DECISIONS.md`); D-022, D-032, D-033, D-036 |
| **Design** | `doc/plans/C6-design.md` (sections 1–3 and *Domain rules*, lines 84–211) · `doc/design/C6-server-design.puml` · `doc/design/common/C6-common.puml:4-43` |
| **Plan approved by** | Javier Villanueva Crespo, 29/11/2026 |

## Questions and answers
Answered by Javier on 29/11/2026.
- **Q1 – New module and poms (rule 9)?** **A:** Yes: `server/c6-portal` (`artifactId` `server-c6-portal`), its
  `<module>` in `server/pom.xml` and its entry in the `dependencyManagement` of the parent `pom.xml`, in a separate
  build step (step 1). Permission granted for that step only.
- **Q2 – Versions?** **A:** `server-c6-portal` `1.0.0-SNAPSHOT`; `common` from `1.14.0-SNAPSHOT` to `1.15.0-SNAPSHOT`
  (Meeting 10: UC01 takes the next versions after UC10) (`common/pom.xml:14`, `pom.xml:29`); parent stays `0.5.0` (the product version is the coordinator's).
- **Q3 – Contracts in `common`?** **A:** This sub-issue creates `es.uclm.esi.iso2.common.portal.{domain,contracts}`:
  `PatientAppointmentView`, `RescheduleRequest` (with `handled()`), `RescheduleRequestStatus`,
  `IPatientAppointmentService` (`C6-common.puml:4-43`, `C6-design.md:89-110`).
- **Q4 – Which operations?** **A:** All six of `IPatientAppointmentService`, including `getPendingRescheduleRequests`
  and `markRescheduleRequestHandled` with `MANAGE_APPOINTMENTS` (`C6-design.md:109-110, 180, 210`).
- **Q5 – Seed data?** **A:** None: `InMemoryRescheduleRequestRepository` starts empty (`LinkedHashMap`,
  `C6-design.md:126`). The C5 seed and the users `jfernandez` (P-0001) and `mgarcia` (P-0002) are enough to try it.
- **Q6 – Audit action of a denial?** **A:** The literal `ACCESS_DENIED` of `C6-design.md:179-180`, although other
  components use a prefix (`APPOINTMENT_ACCESS_DENIED`, `AppointmentService.java:46`). Open question to Design.
- **Q7 – Order of the checks?** **A:** As `C6-design.md:190-211`: permission → linked patient → blank id → not found
  for the account → cancelled → past → fields → duplicate `PENDING` request. The field errors of `requestReschedule`
  (preferred dates, reason) go together in one `ValidationException(List)`.
- **Q8 – Request ids?** **A:** `REQ-%04d` with `findAll().size() + 1`.
- **Q9 – Constructors?** **A:** Two, as `AppointmentService.java:78-104`: a full one (repository, `IAppointmentService`,
  `ISystemParameterService`, `IRoleManagementService`, `IAuditRecorder`, `Clock`) and one without repository and clock
  (`new InMemoryRescheduleRequestRepository()`, `Clock.systemDefaultZone()`).
- **Q10 – "Past" rule?** **A:** `!start.isAfter(now(clock))` (`C6-design.md:198-202`), checked by C6 before calling C5.

### Provisional behaviour for the design gaps (Javier, 29/11/2026; open questions to Design)
- **EXECUTED appointments:** only `BOOKED` and `RESCHEDULED` are listed and manageable (`C6-design.md:35`); any other
  status is rejected as not modifiable. The exact text for `EXECUTED` is open (`C6-design.md:201` only gives the one for
  `CANCELLED`): until Design answers, `CANCELLED` uses its text and `EXECUTED` is rejected with a provisional message.
- **Double audit:** C6 registers `APPOINTMENT_CONFIRMED` / `APPOINTMENT_CANCELLED` as the design says
  (`C6-design.md:183-186`) and C5 registers the same actions (`AppointmentService.java:50-51`): two entries.
- **`getPendingRescheduleRequests`:** no audit entry on success (none in `C6-design.md:182-188`).
- **`getTestType` fails in `getMyUpcomingAppointments`:** the exception is propagated.

## Design summary (what the code does)
- **Permission (D46):** patient operations need `USE_PATIENT_PORTAL`; admissions operations need `MANAGE_APPOINTMENTS`.
  On failure: `auditRecorder.register(requester, "ACCESS_DENIED", <permission>)` and `AccessDeniedException(requester)`.
- **Linked patient (D48):** `roleManagementService.getLinkedPatientId(requester)`; null/blank →
  `"No patient record is linked to this user account"`.
- **Lookup:** `appointmentService.getAppointmentsOfPatient(requester, patientId)` and match the id; blank id →
  `"The appointment is required"`; not in the list → `"The appointment " + id + " was not found for your account"`.
- **Manageable:** `CANCELLED` → `"Cancelled appointments cannot be modified"`; `!start.isAfter(now)` →
  `"Past appointments cannot be modified"`; `EXECUTED` → provisional (see above).
- **`getMyUpcomingAppointments`:** `BOOKED`/`RESCHEDULED` and upcoming, sorted by `start` ascending, as
  `PatientAppointmentView` with `TestType` name and preparation (`systemParameterService.getTestType`) and
  `hasPendingRescheduleRequest`; audit `APPOINTMENTS_ACCESSED`, `PATIENT:<patientId>`.
- **`confirmAppointment`:** manageable → `appointmentService.confirmAppointment`; audit `APPOINTMENT_CONFIRMED`.
- **`requestReschedule`:** manageable; preferred dates and reason required and at most 500 characters (texts of
  `C6-design.md:206-207`); no other `PENDING` request (`C6-design.md:208`); saves a `PENDING` request; the appointment
  is not moved; audit `RESCHEDULE_REQUESTED`, `RESCHEDULE_REQUEST:<id>`.
- **`cancelAppointment`:** manageable → `appointmentService.cancelAppointment` (status `CANCELLED`, not deleted,
  D-022); audit `APPOINTMENT_CANCELLED`.
- **`getPendingRescheduleRequests`:** `MANAGE_APPOINTMENTS`; `repository.findPending()`.
- **`markRescheduleRequestHandled`:** `MANAGE_APPOINTMENTS`; texts of `C6-design.md:210`; saves `request.handled()`;
  audit `RESCHEDULE_REQUEST_HANDLED`.

```mermaid
flowchart LR
  P[Patient client] --> S[PatientAppointmentService]
  A[Admissions client] --> S
  S -->|hasPermission / getLinkedPatientId| C1[IRoleManagementService C1]
  S -->|getAppointmentsOfPatient / confirm / cancel| C5[IAppointmentService C5]
  S -->|getTestType| C2[ISystemParameterService C2]
  S -->|findPending / save| R[(InMemoryRescheduleRequestRepository)]
  S -->|register| AU[IAuditRecorder]
```

## Files
| File | Action | What |
|---|---|---|
| `common/pom.xml`, `pom.xml` | change | `common` `1.15.0-SNAPSHOT` (Meeting 10: UC01 takes the next versions after UC10); `server-c6-portal` `1.0.0-SNAPSHOT` in `dependencyManagement` (rule 9, granted) |
| `server/pom.xml` | change | `<module>c6-portal</module>` (rule 9, granted) |
| `server/c6-portal/pom.xml` | create | the module, depends only on `common` (and JUnit in test scope), as `server/c5-appointments/pom.xml` (rule 9, granted) |
| `common/.../common/portal/package-info.java` | create | package Javadoc |
| `common/.../common/portal/domain/RescheduleRequestStatus.java` | create | `PENDING`, `HANDLED` |
| `common/.../common/portal/domain/RescheduleRequest.java` | create | immutable, getters, `handled()` |
| `common/.../common/portal/domain/PatientAppointmentView.java` | create | derived view, not persisted (D50) |
| `common/.../common/portal/contracts/IPatientAppointmentService.java` | create | the six operations |
| `server/c6-portal/.../server/portal/persistence/IRescheduleRequestRepository.java` | create | five methods (`C6-design.md:126-131`) |
| `server/c6-portal/.../server/portal/persistence/InMemoryRescheduleRequestRepository.java` | create | `LinkedHashMap`, nullable returns |
| `server/c6-portal/.../server/portal/service/PatientAppointmentService.java` | create | the control of UC01 |
| `doc/plans/C6-context.md` | change | only the line of #189 (rule 23) |

`agents/architecture.md` and `agents/components.md` are not changed here (rule 23): they go in a later `docs/` pull request.

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`). No tests: they are Adam's (rule 17).
- [x] 1. **Build (rule 9, granted):** `common` `1.14.0-SNAPSHOT`, module `server/c6-portal` `1.0.0-SNAPSHOT`, its
      `<module>` and its `dependencyManagement` entry, with an empty source tree. Commit
      `build(UC01): module server-c6-portal and common 1.14.0-SNAPSHOT (#189)`. Done in 7e28fe6.
- [x] 2. **common – domain:** `package-info`, `RescheduleRequestStatus`, `RescheduleRequest`, `PatientAppointmentView`,
      with Javadoc. Commit `feat(UC01): reschedule request and patient appointment view in common (#189)`. Done in 48899d9.
- [x] 3. **common – contract:** `IPatientAppointmentService` with the six operations and Javadoc. Commit
      `feat(UC01): contract of the patient appointments service (#189)`. Done in c8f47e5.
- [x] 4. **server – persistence:** `IRescheduleRequestRepository` and `InMemoryRescheduleRequestRepository`. Commit
      `feat(UC01): in-memory repository of reschedule requests (#189)`. Done in db58702.
- [x] 5. **server – service:** `PatientAppointmentService` with both constructors, the permission, linked-patient,
      lookup and manageable checks, and the six operations (one class that implements the whole contract, so no stub
      or temporary method is committed, rule 5). Commit
      `feat(UC01): patient appointments service (list, confirm, reschedule request, cancel, admissions) (#189)`. Done in 0909ca1.
- [x] 6. **Context:** update the #189 line of `doc/plans/C6-context.md`. Commit
      `docs(UC01): state of the server sub-issue in the C6 context (#189)`. Done in 65a517f.
- [x] 7. **Hand over to Adam:** fill *State for Adam*, update *Status*; no push.

## State for Adam
State of 29/11/2026, at the end of step 6. Steps 1 to 6 are committed (code in `48899d9`, `c8f47e5`, `db58702` and `0909ca1`); the plan, the context of C6 and the poms are committed too. Nothing is pushed.
- Classes: `common.portal.domain` (`RescheduleRequest` with `handled()`, `RescheduleRequestStatus`, `PatientAppointmentView`), `common.portal.contracts.IPatientAppointmentService` (six operations) and, in `server-c6-portal`, `IRescheduleRequestRepository`, `InMemoryRescheduleRequestRepository` and `PatientAppointmentService`.
- Constructors of `PatientAppointmentService`: the complete one (repository, `IAppointmentService`, `ISystemParameterService`, `IRoleManagementService`, `IAuditRecorder`, `Clock`), to inject a fixed `Clock` and test doubles; and the default one (empty in-memory repository and system clock).
- Provisional behaviours (Design has not answered): a future `EXECUTED` appointment is neither listed nor modifiable (text "Executed appointments cannot be modified"); denials are registered as `ACCESS_DENIED` with the permission as resource; `getPendingRescheduleRequests` does not audit; if `getTestType` fails for an appointment (access denied or invalid), it is still listed with an empty name and preparation. Check the error state, not the text, where the plan says it is open.
- The accessor of `PatientAppointmentView` is `isPendingRescheduleRequest()`.
- A repeated confirmation of an already confirmed appointment delegates to C5 (idempotent) but is not audited again; the texts `preferredDates` and `reason` of a reschedule request are trimmed before validating and the trimmed text is saved.
- The full build with the tests fails on the coverage of `common` (0.79 < 0.80, D-033) until Adam adds the tests of `common`. Run the module with `mvn -B -ntp verify -Djacoco.skip=true -pl server/c6-portal -am`.
- C5 also audits `APPOINTMENT_ACCESSED`, `APPOINTMENT_CONFIRMED` and `APPOINTMENT_CANCELLED` when C6 delegates, so each action leaves extra entries (open question b).

Coverage of common (D-033): decided by Javier on 29/11/2026 to commit the steps with the full build red on coverage until Adam adds his tests; each step is checked with -Djacoco.skip=true.

## Cases to cover
Expected results come only from `C6-design.md` and #189; where they are open, check the error state, not the text.
- Permission: patient with/without `USE_PATIENT_PORTAL`; staff with/without `MANAGE_APPOINTMENTS`; denial registered.
- Linked patient: null, blank, valid.
- Appointment id: null, blank, unknown, of another patient, own.
- Status: `BOOKED`, `RESCHEDULED`, `CANCELLED`, `EXECUTED` (text open).
- Time boundary: start before, equal to and after `now(clock)`.
- List: empty, several (order by start), with and without a pending request; `getTestType` throwing.
- Confirm: not confirmed and already confirmed (idempotent in C5).
- Reschedule: preferred dates / reason null, blank, 500 and 501 characters, both invalid together; second `PENDING`
  request; request after the first is `HANDLED`; appointment not moved; ids `REQ-0001`, `REQ-0002`.
- Cancel: status `CANCELLED`, appointment still in C5.
- Handled: id null/blank, unknown, `PENDING`, already `HANDLED`.
- Audit: every action and resource of `C6-design.md:179-188`.

## Verification
- [ ] Every acceptance criterion of #189: a patient only sees and acts on their appointments; a reschedule request does
      not move the appointment; cancel changes the status and does not delete (D-022); permission checked and audited.
- [ ] `mvn -B verify` is green; `common` keeps 80 % of lines and 70 % of branches (D-033).

## Status
- **In progress:** nothing
- **Next step:** Javier pushes the branch and tells Adam (tests of `common` and of `server-c6-portal`); the pull request only after Adam's tests, so that the build is green. Then the client of UC01 (#188).
- **Open questions:** to Design (Marcos and Denis): (a) text for an `EXECUTED` appointment (provisional: "Executed appointments cannot be modified"); (b) the double
  `APPOINTMENT_CONFIRMED`/`APPOINTMENT_CANCELLED` entries of C5 and C6; (c) `ACCESS_DENIED` or a prefixed action;
  (d) whether `getPendingRescheduleRequests` audits on success; (e) behaviour when `getTestType` fails (provisional: the appointment is listed with an empty name and preparation). To Adam: the
  new classes of `common` may lower its coverage below D-033 until his tests exist.
- **Coverage of common (D-033):** decided by Javier on 29/11/2026 to commit the steps with the full build red on coverage until Adam adds his tests; each step is checked with `-Djacoco.skip=true`.
- **Last update:** 29/11/2026, Javier
