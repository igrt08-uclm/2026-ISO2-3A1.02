# Plan – Patch of C5 1.2.3 (#350)

| | |
|---|---|
| **Issue** | #350 (patch of C5 *Appointment planning* needed by UC08, UC11, UC16 and, later, UC02 and UC21) · assigned to David on 04/12/2026 · branch `feature/C5-patch-1.2.3` (from `develop` `2233538` and later) |
| **Use case** | none: it is a PATCH of C5 (D-014, D-032). It adds no use case |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner. `server-c5-appointments` `1.2.3`; `common` raises MINOR because a contract is added |
| **Specification** | #350, #72 (UC08), #288 (UC11), #291 (UC16); `doc/analysis/AN-C4-DECISIONS.md` D85, D86; `doc/analysis/AN-C9-DECISIONS.md` D98, D99, D103 |
| **Design** | contract proposed by Design (Marcos) in a comment of #350 on 04/12/2026, from `doc/plans/C4-design-it9.md` (PR #362) and `doc/plans/C9-design.md` (PR #361). Owner of C5 to approve (D-036) |
| **Plan approved by** | David, 04/12/2026 |

## Decisions already taken
- Contract of Design (#350, Marcos, 04/12/2026), kept as written:
  1. `getFreeSlots` also accepts `ORDER_PROCEDURES` (read-only). C2 `getTestType` and `getSchedules` already accept it.
  2. New read-only interface `IAppointmentReadService` in `common.appointments.contracts`, implemented by
     `AppointmentService`:
     - `Optional<Appointment> findActiveAppointmentByNeed(String requester, String needId)` (UC08): permission
       `ORDER_PROCEDURES` or `MANAGE_APPOINTMENTS`; the appointment of the need that is not cancelled (`BOOKED`,
       `RESCHEDULED`, `EXECUTED`), or empty. Earlier `CANCELLED` ones of a rebooked need are ignored (AN-C5 D41).
     - `List<Appointment> findAppointmentsByNeedIds(String requester, Collection<String> needIds)` (UC11): permission
       `CONSULT_OWN_METRICS`; the non-cancelled appointments of those needs.
     - `List<Appointment> findAppointmentsInPeriod(String requester, LocalDate fromDate, LocalDate toDate,
       String testTypeId, String room)` (UC16): permission `GENERATE_REPORTS`; appointments in every state whose
       `start.toLocalDate()` is in `[fromDate, toDate]`, with the optional filters `testTypeId` and `room`.
     - All three throw `AccessDeniedException` and `ValidationException`.
- The reads of UC02 (appointments in a time window) and UC21 (counts by state) are left by Design to Denis, "in this
  same patch".
- Tests: Adam writes and adapts the tests (D-034, rule 17). Nobody in this plan writes, edits or deletes a test. The
  build with tests can be red until Adam finishes, so the pull request is not opened before.
- The permissions `CONSULT_OWN_METRICS` and `GENERATE_REPORTS` are created by the patch of C1 #346 (branch
  `feature/C1-patch-1.2.6`); the tests of this patch need that patch merged first.

## Questions and answers
- **Q1 – `findByNeedId`.** The design says the reads are "backed by `IAppointmentRepository.findByNeedId`", but that
  method does not exist (the repository has `findById`, `findAll`, `findByPatient`, `findByRoomAndDateRange`,
  `findByDate`, `findByDateAndRoom`, `findByDateAndPhysician`). **A (proposed):** add `findByNeedId(String needId)` to
  `IAppointmentRepository` and `InMemoryAppointmentRepository` (and the test doubles that implement the interface,
  which Adam adapts). The period read uses `findAll()` filtered in memory, as the data is in memory (D-030).
- **Q2 – Privacy of `findAppointmentsByNeedIds`.** It checks only `CONSULT_OWN_METRICS`, so a physician could pass the
  need ids of another physician. #349 and #288 say UC11 reads only the own orders. **A (Marcos, #350, 04/12/2026):** filter by the
  physician of the appointment (`ClinicalOrder.requester`, AN-C5 D44): `findAppointmentsByNeedIds` returns only
  appointments whose physician is the requester; `findActiveAppointmentByNeed` does the same unless the requester has
  `MANAGE_APPOINTMENTS`, and a foreign need gives empty. No signature changes (step 7).
- **Q3 – Audit.** The design does not say what the new reads register. **A (confirmed by Marcos, 04/12/2026):** a
  denied attempt is registered as `APPOINTMENT_ACCESS_DENIED` on the resource `appointments`, as the other reads of C5;
  a success registers nothing, because the caller registers its own event (`OWN_ORDERS_ACCESSED`,
  `OWN_METRICS_CONSULTED`, `OPERATIONAL_REPORT_GENERATED`).
- **Q4 – Validation.** **A (proposed):** `needId` null or blank, `needIds` null, and for the period a missing date or
  `toDate` before `fromDate` give `ValidationException` (the same texts as C9: "The period is required." and "The end
  date cannot be before the start date."); the permission is checked first. An empty `needIds` gives an empty list.
  Blank `testTypeId` and `room` mean no filter. The period has no maximum length (unlike `getFreeSlots`).
- **Q5 – Order of the results.** **A (micro-decision, AGENTS rule 1):** by start ascending, then by appointment id, so
  that the result is the same every time.
- **Q6 – Free slots for `ORDER_PROCEDURES`.** `getFreeSlots` calls C2 with the requester. **A:** it works for
  `ORDER_PROCEDURES` because C2 accepts it; no change in C2 for this.
- **Q7 – Reads of Denis (UC02, UC21).** **Open, for Denis:** their signatures are not defined. **A (proposed):** this
  plan implements the three reads above; the ones of Denis are a later step of this branch if they arrive before the
  pull request, or a patch `1.2.4`. Adding a method to the interface does not break the others.
- **Q8 – Versions (rule 9).** **A (proposed, to be confirmed by the Coordinator):** `server-c5-appointments`
  `1.2.2-SNAPSHOT` → `1.2.3-SNAPSHOT`; `common` goes one MINOR over the version on `develop` when this patch is
  merged (it is `1.24.0-SNAPSHOT` on `develop` and the patch of C1 #346 uses `1.25.0-SNAPSHOT`), so the number depends
  on the merge order, decided by the Coordinator (D-036).
- **Q9 – `agents/`.** **A:** not changed here: rule 23 says `agents/*.md` are updated afterwards in one `docs/` pull
  request.

## Files
| File | Action | What | Step |
|---|---|---|---|
| `common/src/main/java/es/uclm/esi/iso2/common/appointments/contracts/IAppointmentReadService.java` | create | the interface with its Javadoc | 1 |
| `server/c5-appointments/src/main/java/es/uclm/esi/iso2/server/appointments/persistence/IAppointmentRepository.java` and `InMemoryAppointmentRepository.java` | change | `findByNeedId` (Q1) | 2 |
| `server/c5-appointments/src/main/java/es/uclm/esi/iso2/server/appointments/service/AppointmentService.java` | change | `getFreeSlots` accepts `ORDER_PROCEDURES`; `implements IAppointmentReadService` with the three reads (Q3 to Q5); class Javadoc | 3 |
| `pom.xml`, `server/c5-appointments/pom.xml`, `common/pom.xml` | change | versions (Q8) — **needs the yes of rule 9** | 4 |
| `server/c5-appointments/src/test/…/AppointmentServiceTest.java`, `TestDoubles.java` | change | **Adam** (rule 17), not this plan | – |

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`, tests aside while Adam adapts them).
- [x] 1. The interface in `common` (`51de60d`).
- [x] 2. `findByNeedId` in the repository (`ce2dc9c`).
- [x] 3. `AppointmentService`: `getFreeSlots` and the three reads (`f16b8a9`).
- [x] 4. Versions of the poms (rule 9, confirmed by the Coordinator on 04/12/2026: server-c5-appointments 1.2.3-SNAPSHOT, 1.28.0-SNAPSHOT) (`635b676`).
- [x] 5. Hand over to Adam: state, notes for the tests and the cases below (*State for Adam*).
- [ ] 6. Reads of Denis (Q7), only if they arrive before the pull request. Denis listed on 04/12/2026 (#346):
  `IReminderAppointmentReader.findAppointmentsStartingBetween` (UC02) and `countAppointmentsByStatus` (UC21); they wait
  for his C8 design (PR #367) and the UC21 design.
- [x] 7. Ownership filters of Q2 (`99e3720`).

## Cases to cover (for Adam's test design)
- `getFreeSlots`: a user with `ORDER_PROCEDURES` only gets the slots; a user with neither permission is denied and
  registered; the existing cases for `MANAGE_APPOINTMENTS` do not change.
- `findActiveAppointmentByNeed`: `BOOKED`, `RESCHEDULED` and `EXECUTED` are returned; a need with only `CANCELLED`
  appointments gives empty; a need rebooked after a cancellation gives the new one; unknown, null and blank ids;
  `ORDER_PROCEDURES` and `MANAGE_APPOINTMENTS` allowed, any other denied and registered.
- Ownership (Q2): `findAppointmentsByNeedIds` never returns appointments of another physician, even with their need
  ids; `findActiveAppointmentByNeed` with only `ORDER_PROCEDURES` gives empty for a foreign need, and with
  `MANAGE_APPOINTMENTS` gives it.
- `findAppointmentsByNeedIds`: only non-cancelled; ids with no appointment are ignored; empty list gives empty;
  `null` gives `ValidationException`; only `CONSULT_OWN_METRICS` allowed.
- `findAppointmentsInPeriod`: every state; both end days included; the filters alone and together; blank filters; a
  period of more than 31 days is allowed; dates missing or reversed; only `GENERATE_REPORTS` allowed; the permission
  is checked before the dates.
- The result order (Q5) and that nothing is registered on success (Q3).

## Extension: reads of UC02 and UC21 (to approve)
Design sources: C8 design, PR #367, and C9 design, PR #368, approved by Requirements on 04/12/2026.

- **E-Q1 – UC02, new interface.** **A:** `IReminderAppointmentReader.findAppointmentsStartingBetween(from, to) :
  List<Appointment>` in `common.appointments.contracts`, realized by `AppointmentService`. Internal reader for the Timer
  of C8 (D93): no requester, no permission, no audit, wired only into C8. It returns the appointments `BOOKED` or
  `RESCHEDULED` with `from <= start < to`; `null` arguments give an empty list. Sorted by start, then id (Q5).
- **E-Q2 – UC21, new method.** **A:** `countAppointmentsByStatus(requester, fromDate, toDate) :
  Map<AppointmentStatus, Integer>` in `IAppointmentReadService`. It needs `GENERATE_STATISTICS`, counts by start date
  (both dates included) and has every status, zero included. Denial as `APPOINTMENT_ACCESS_DENIED`; success registers
  nothing. Period validation as `findAppointmentsInPeriod`.
- **E-Q3 – Order of merge.** The UC21 method needs #346.

- [x] E1. (`fc67659`) Interface `IReminderAppointmentReader` and the method `countAppointmentsByStatus` in `common`.
- [x] E2. (`fc67659`) `AppointmentService` implements both.

**Cases for Adam:** reader: only `BOOKED` and `RESCHEDULED`; lower bound included and upper bound excluded; `null`
gives empty; no permission is asked. Count: every status present with 0; dates included; permission before period;
only `GENERATE_STATISTICS` allowed; reversed or missing period rejected.

## Verification
- [ ] Every acceptance criterion of #350 checked: the reads of UC08, UC11 and UC16 exist and work for the permissions
  of the design; the reads of UC02 and UC21 are either added (Denis) or moved to a later patch; design agreed before
  the code; tests updated (Adam); versions; `agents/components.md` in a later `docs/` pull request (rule 23);
  `mvn -B verify` green; `mvn -B -Pmaintenance clean verify` adds no CPD, PMD or SpotBugs finding (rule 24); pull
  request approved by the owner of C5.

## Status
- **In progress:** nothing.
- **Next step:** the tests are written (see the test design; to be confirmed by Testing, Adam); then `mvn -B verify`, update the branch with `develop` if it is behind, renumber `common`
  if another patch merges before (order: #346, #347, #349, #350, #337, #351) and open the pull request.
- **Open questions:** Design (Marcos): Q2 (ownership in `findAppointmentsByNeedIds`) and Q3 (audit). Denis: Q7.
  Coordinator: Q8 (versions and merge order with #346 and the other patches).
- **Last update:** 04/12/2026, David (steps 1, 2, 3, 5 and 7 done)

## State for Adam
- **Date:** 04/12/2026. **Commits:** step 1 `51de60d`, step 2 `ce2dc9c`, step 3 `f16b8a9`.
- **Build:** `mvn -B -ntp -Pmaintenance clean verify -pl common,server/c5-appointments -am -Djacoco.skip=true`: BUILD
  SUCCESS; `common` 101 and `server/c5-appointments` 254 tests, no failures, errors or skipped; 0 CPD, 0 PMD and 0
  SpotBugs findings in both modules. The new reads have no tests yet.
- **No existing test changes:** `InMemoryAppointmentRepository` is the only implementer of `IAppointmentRepository`, so
  no test double needs the new method. `getFreeSlots` keeps working for `MANAGE_APPOINTMENTS`.
- **Notes for the tests:** the permissions `CONSULT_OWN_METRICS` and `GENERATE_REPORTS` are created by the patch of C1
  #346; the service only compares the code of the permission, so a fake `IRoleManagementService` that says yes to
  those codes is enough. A denied attempt registers `APPOINTMENT_ACCESS_DENIED` on the resource `appointments`; a
  success registers nothing (Q3, proposed). The messages of the new validations are "The scheduling need is
  required", "The scheduling needs are required", "The period is required." and "The end date cannot be before the
  start date.". Cases to cover: see *Cases to cover*.
- **Update 04/12/2026 (step 7 `99e3720`):** the ownership filters are in; `common` 101 and `server/c5-appointments` 254 tests
  pass, 0 findings. The tests of Q2 are new for Adam; no existing test changed.
- **Update 04/12/2026 (extension, `fc67659`):** `IReminderAppointmentReader` and `countAppointmentsByStatus` are in. `common` 101
  and `server/c5-appointments` 254 tests pass, 0 findings. New cases for Adam in the plan; no existing test changed.
- **Update 04/12/2026 (16:01, WhatsApp, Ignacio):** the Coordinator confirmed the numbers and the order of the patches: `common` one MINOR per patch (#346 1.25.0, #347 1.26.0, #349 1.27.0, #350 1.28.0, #337 1.29.0, #351 1.30.0) and merge order #346, #347, #349, #350, #337, #351. This branch now uses `common` 1.28.0-SNAPSHOT. `develop` merged into the branch.
