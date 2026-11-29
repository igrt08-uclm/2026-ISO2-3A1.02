# Plan – Patch of C5 1.2.1 (#245)

| | |
|---|---|
| **Issue** | #245 (patch of C5 *Appointment planning* needed by C6 and C7, agreed in Meeting 9) · assigned to Javier · branch `feature/C5-patch-1.2.1` (from `develop` `d31d15f`) |
| **Use case** | none: it is a PATCH of C5 (D-014, D-032). It adds no use case and changes nothing a current user can do |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner. `server-c5-appointments` `1.2.1`; `common` goes to `1.12.0` because new operations and fields are added to the contracts |
| **Specification** | #245; `doc/plans/C6-design.md` (section *Required D-036 follow-up patches*, row C5; D48, D50–D53); `doc/plans/C7-design.md` (section *Required D-036 follow-up patches*, row C5; D62) |
| **Design** | `doc/design/common/C5-common.puml` and `doc/design/C5-server-design.puml` (already updated by the design pull requests #224 and #225) |
| **Plan approved by** | Javier Villanueva Crespo, 29/11/2026 (including the yes of rule 9 for the poms of step 3) |

## Decisions already taken
- Agreed in Meeting 9 (22/11/2026) and in #245. Criterion of David: touch as little as possible.
- **Tests (Javier, 29/11/2026):** Adam writes and adapts the tests (D-034, rule 17). Nobody in this plan writes, edits or deletes a test.
- **New operations of `IAppointmentService` (Javier, 29/11/2026):** `confirmAppointment`, `getAppointment` and `markAppointmentExecuted` are abstract methods, matching `C5-common.puml`. `FakeAppointmentService` in `client/c5-appointments/src/test` will need stubs from Adam before the full test build turns green.
- The patch of C1 (#244, PR #249), C3 (#247, PR #250) and C4 (#248, PR #251) are already merged in `develop` (`d31d15f`).

## Questions and answers
- **Q1 – `Appointment` and `AppointmentStatus`.** **A:** `AppointmentStatus` adds `EXECUTED` at the end (D62). `Appointment` adds `confirmedByPatient` (`boolean`) with `isConfirmedByPatient()`; the 9-argument constructor stays and delegates with `false`; a new 10-argument constructor takes `confirmedByPatient` last (D51).
- **Q2 – `rescheduleAppointment`.** **A:** still requires `MANAGE_APPOINTMENTS`; rejects `EXECUTED` with `"The appointment " + appointmentId + " has already been executed"`; resets `confirmedByPatient` to `false` (D51).
- **Q3 – `confirmAppointment(requester, appointmentId)`.** **A:** accepts `MANAGE_APPOINTMENTS` or `USE_PATIENT_PORTAL` (when relying on `USE_PATIENT_PORTAL`, enforces patient ownership via `IRoleManagementService.getLinkedPatientId(requester)`). Rejects blank id, unknown appointment, `CANCELLED` (`"The appointment " + appointmentId + " is cancelled"`), `EXECUTED` (`"The appointment " + appointmentId + " has already been executed"`), and past appointments (`"The appointment " + appointmentId + " is in the past"`). Idempotent when already `confirmedByPatient == true` (returns the appointment unchanged). Otherwise saves with `confirmedByPatient = true` and audits `APPOINTMENT_CONFIRMED` on `APPOINTMENT:<id>`.
- **Q4 – `cancelAppointment` with `USE_PATIENT_PORTAL` and `EXECUTED`.** **A:** accepts `MANAGE_APPOINTMENTS` or `USE_PATIENT_PORTAL` (with patient ownership check when relying on `USE_PATIENT_PORTAL`). Rejects `EXECUTED` (`"The appointment " + appointmentId + " has already been executed"`). In `releaseNeed`, `orderService.getPendingSchedulingNeeds(requester)` is only called when the requester has `MANAGE_APPOINTMENTS`; a patient relying on `USE_PATIENT_PORTAL` calls `orderService.markSchedulingNeedPending(requester, needId)` directly because C4 1.1.1 only accepts `USE_PATIENT_PORTAL` on `markSchedulingNeedPending` (D53).
- **Q5 – `getAppointmentsOfPatient` with `USE_PATIENT_PORTAL`.** **A:** accepts `MANAGE_APPOINTMENTS` or `USE_PATIENT_PORTAL`. When relying on `USE_PATIENT_PORTAL`, enforces `patientId.equals(roleManagementService.getLinkedPatientId(requester))`; otherwise registers `APPOINTMENT_ACCESS_DENIED` on `PATIENT:<patientId>` and throws `AccessDeniedException`.
- **Q6 – `getAppointment` and `markAppointmentExecuted`.** **A:** both accept `MANAGE_APPOINTMENTS` or `RECORD_EXECUTIONS`. `getAppointment` audits `APPOINTMENT_ACCESSED` on `APPOINTMENT:<id>`. `markAppointmentExecuted` rejects `CANCELLED` and `EXECUTED`, saves `AppointmentStatus.EXECUTED` keeping `confirmedByPatient`, and audits `APPOINTMENT_EXECUTED` on `APPOINTMENT:<id>`. `isFree` already checks `status != CANCELLED`, so `EXECUTED` keeps its slot automatically.
- **Q7 – `DailyScheduleService.getPhysicianWorklist`.** **A:** accepts `MANAGE_APPOINTMENTS`, or `RECORD_EXECUTIONS` only when `requester.equals(physician)` (otherwise registers `SCHEDULE_ACCESS_DENIED` and throws `AccessDeniedException`). `getDailySchedule` and `getRoomWorklist` keep `MANAGE_APPOINTMENTS`.
- **Q8 – Past seed appointment.** **A:** `AppointmentSeedData` adds `APT-0004` (`NEED-0005`, `P-0001`, `CT-HEAD`, `Room CT-1`, `mgarcia`, `day.minusDays(7)` 09:00–09:20, `BOOKED`) so UC04 can be exercised out of the box.
- **Q9 – Versions (rule 9).** **A:** `server-c5-appointments` `1.2.0` → `1.2.1-SNAPSHOT` (`server/c5-appointments/pom.xml:15`, `pom.xml:54`); `common` `1.11.0-SNAPSHOT` → `1.12.0-SNAPSHOT` (`common/pom.xml:14`, `pom.xml:29`). `client-c5-appointments` does not change. Own commit.
- **Q10 – `agents/`.** **A:** not changed here: rule 23 says `agents/*.md` are updated afterwards in one `docs/` pull request. The line of #245 about `agents/` is wrong for the same reason; the owner is told in the pull request.

## Files
| File | Action | What | Step |
|---|---|---|---|
| `common/src/main/java/es/uclm/esi/iso2/common/appointments/domain/AppointmentStatus.java` | change | add `EXECUTED` (Q1) | 1 |
| `common/src/main/java/es/uclm/esi/iso2/common/appointments/domain/Appointment.java` | change | `confirmedByPatient`, 10-arg constructor, `isConfirmedByPatient()` (Q1) | 1 |
| `common/src/main/java/es/uclm/esi/iso2/common/appointments/contracts/IAppointmentService.java` | change | `confirmAppointment`, `getAppointment`, `markAppointmentExecuted`, Javadoc (Q3–Q6) | 1 |
| `common/src/main/java/es/uclm/esi/iso2/common/appointments/contracts/IDailyScheduleService.java` | change | Javadoc of `getPhysicianWorklist` (Q7) | 1 |
| `server/c5-appointments/src/main/java/es/uclm/esi/iso2/server/appointments/service/AppointmentService.java` | change | confirmation, ownership, `EXECUTED`, `getAppointment`, `markAppointmentExecuted`, `releaseNeed` (Q2–Q6) | 2 |
| `server/c5-appointments/src/main/java/es/uclm/esi/iso2/server/appointments/service/DailyScheduleService.java` | change | `RECORD_EXECUTIONS` for own `getPhysicianWorklist` (Q7) | 2 |
| `server/c5-appointments/src/main/java/es/uclm/esi/iso2/server/appointments/service/AppointmentSeedData.java` | change | past `BOOKED` appointment `APT-0004` of `P-0001` (Q8) | 2 |
| `common/pom.xml`, `server/c5-appointments/pom.xml`, `pom.xml` | change | versions (Q9) — **approved by Javier (rule 9)** | 3 |
| `doc/plans/C5-patch-1.2.1.md` | create/update | this plan | 4 |

No test, no file of `agents/`, `DECISIONS.md`, `doc/AN-*`, other components or `client/c5-appointments` changes.

## How the pieces fit
```mermaid
flowchart LR
    A["Appointment (+confirmedByPatient)<br/>AppointmentStatus (+EXECUTED)"] --> IA["IAppointmentService<br/>+confirmAppointment, +getAppointment, +markAppointmentExecuted"]
    SVC["AppointmentService"] --> IA
    SVC -->|"USE_PATIENT_PORTAL + getLinkedPatientId"| C1["IRoleManagementService"]
    SVC -->|"patient cancel → markSchedulingNeedPending directly"| C4["IClinicalOrderService"]
    DS["DailyScheduleService.getPhysicianWorklist"] -->|"MANAGE_APPOINTMENTS or RECORD_EXECUTIONS (own)"| C1
    SD["AppointmentSeedData (+APT-0004 past BOOKED P-0001)"] --> SVC
```

## How to work (read before step 1)
- Run every command from the root of the repository. One step = one commit.
- Code, comments and Javadoc in English; every public member you create has Javadoc. Lines under 120 characters, 4-space indentation.
- Never edit, create or delete a file under `src/test`. Never `git push`, `--no-verify`, `reset --hard`, `clean` or `rebase`. Commits use the Git identity already configured, with no co-author line and no tool signature (rule 13).
- Checks:
  - **A (main code compiles):** `mvn -o -B -ntp -Dmaven.test.skip=true -Djacoco.skip=true verify`
  - **B (common + server-c5-appointments tests):** `mvn -o -B -ntp -pl common,server/c5-appointments verify`

## Steps
- [x] **1. `common`: `AppointmentStatus.EXECUTED`, `Appointment.confirmedByPatient`, `IAppointmentService`, `IDailyScheduleService` Javadoc** (Q1, Q3–Q7). — `b7c557b`
- [x] **2. `server-c5-appointments`: `AppointmentService`, `DailyScheduleService`, `AppointmentSeedData`** (Q2–Q8). — `c4da14d`
- [x] **3. Versions** (Q9). — `3f0d3e2`
- [x] **4. Hand over to Adam.** Tick steps 1 to 3, fill in *State for Adam* and **Status**. No push until Javier says so.

## State for Adam
State of 29/11/2026, at the end of step 3. The code of the patch is in `b7c557b` (`common`), `c4da14d` (`server-c5-appointments`) and `3f0d3e2` (versions). The main code of all 14 modules compiles (`mvn -B -ntp -Dmaven.test.skip=true -Djacoco.skip=true verify` → `BUILD SUCCESS`). Tests to adapt in this branch (nothing else fails in `common` or `server-c5-appointments`):
- `common` (`Tests run: 61, Failures: 1, Errors: 0`):
  - `AppointmentModelTest.appointmentStatus`: now 4 values (`BOOKED`, `RESCHEDULED`, `CANCELLED`, `EXECUTED`).
- `server-c5-appointments` (`Tests run: 168, Failures: 5, Errors: 0`), all due to the new past seed appointment `APT-0004` (`NEED-0005`, `P-0001`, `BOOKED`, `day.minusDays(7)` 09:00–09:20):
  - `AppointmentServiceTest.seedIsLoadedInAnEmptySystem`: now 4 appointments (`APT-0001..APT-0004`, needs `NEED-0001, NEED-0002, NEED-0003, NEED-0005`, statuses `BOOKED, CANCELLED, RESCHEDULED, BOOKED`).
  - `AppointmentServiceTest.seedIsLoadedOnlyOnceAndNotAudited`: expected 3, now 4.
  - `AppointmentServiceTest.idsContinueAfterTheSeed`: next id after seed is now `APT-0005`.
  - `AppointmentServiceTest.seedOfAMondayIsOnTuesday` and `seedOfAFridayIsOnMonday`: the three upcoming appointments are on `nextWorkingDay`; `APT-0004` is on `nextWorkingDay.minusDays(7)`.
- `client-c5-appointments` (`src/test`):
  - `FakeAppointmentService` implements `IAppointmentService` and needs stubs for `confirmAppointment`, `getAppointment` and `markAppointmentExecuted`.
- Note (Q10): `agents/` is not changed here (rule 23); #245 says the opposite.
- Note (Q4): when a patient relying on `USE_PATIENT_PORTAL` cancels an appointment, `AppointmentService.releaseNeed` calls `orderService.markSchedulingNeedPending(requester, needId)` directly (without calling `getPendingSchedulingNeeds`), matching C4 1.1.1 (D53).

## Cases to cover
Adam designs the table (rule 17); these are the cases that the decisions of this plan define:
- `Appointment`: 9-arg constructor gives `isConfirmedByPatient() == false`; 10-arg constructor returns what it was given.
- `AppointmentStatus`: includes `EXECUTED`.
- `confirmAppointment`: patient with `USE_PATIENT_PORTAL` confirms own future `BOOKED`/`RESCHEDULED` appointment (and staff with `MANAGE_APPOINTMENTS` can too); idempotent when already confirmed; rejects other patient's appointment or unlinked user (`AccessDeniedException`), rejects past, `CANCELLED`, `EXECUTED`, blank id and unknown id (`ValidationException`); audits `APPOINTMENT_CONFIRMED`.
- `rescheduleAppointment`: resets `confirmedByPatient` to `false`; rejects `EXECUTED` (`"The appointment <id> has already been executed"`).
- `cancelAppointment`: patient with `USE_PATIENT_PORTAL` cancels own appointment (calling `markSchedulingNeedPending` directly without `getPendingSchedulingNeeds`); rejects other patient's appointment or unlinked user (`AccessDeniedException`); rejects `EXECUTED` (`"The appointment <id> has already been executed"`).
- `getAppointmentsOfPatient`: patient with `USE_PATIENT_PORTAL` reads own appointments; rejects another `patientId` or unlinked user (`AccessDeniedException`).
- `getAppointment`: accepts `MANAGE_APPOINTMENTS` and `RECORD_EXECUTIONS`, rejects others, rejects blank/unknown id, audits `APPOINTMENT_ACCESSED`.
- `markAppointmentExecuted`: accepts `MANAGE_APPOINTMENTS` and `RECORD_EXECUTIONS`, rejects `CANCELLED` and `EXECUTED`, keeps `confirmedByPatient`, keeps slot occupied in `getFreeSlots`/`bookAppointment`, audits `APPOINTMENT_EXECUTED`.
- `DailyScheduleService.getPhysicianWorklist`: accepts `RECORD_EXECUTIONS` only when `physician.equals(requester)`; rejects another physician with `AccessDeniedException`; `getDailySchedule` and `getRoomWorklist` still reject `RECORD_EXECUTIONS`.
- `AppointmentSeedData`: includes past `BOOKED` appointment `APT-0004` of `P-0001`.
- `client/c5-appointments`: add stubs for the three new methods of `IAppointmentService` in `FakeAppointmentService`.

## Verification
- [ ] Every item of #245 is done, except the line about `agents/` (Q10).
- [ ] No test file, no file of `agents/` or of other components changed (`git diff --stat develop...HEAD`).
- [ ] With Adam's tests, `mvn -B verify` is green, coverage included.
- [ ] The pull request is approved by the owner of C5 (D-036).

## Status
- **In progress:** nothing
- **Next step:** Javier pushes `feature/C5-patch-1.2.1` and tells Adam, who adapts the tests of *State for Adam* and adds the cases of *Cases to cover* in this branch. Then `mvn -B verify` must be green (coverage included) and the pull request (`Closes #245`) is opened and approved by the owner of C5 (D-036). The patch of C2 (#246, `common` 1.13.0) follows after.
- **Open questions:**
  1. Owner of C5: approval of the patch and of `common` 1.12.0-SNAPSHOT (D-036).
- **Last update:** 29/11/2026, Javier Villanueva Crespo — steps 1-4 done; main code compiles across all 14 modules; only the expected failures of *State for Adam* in `common` (1), `server-c5-appointments` (5) and `FakeAppointmentService` in `client-c5-appointments`.
