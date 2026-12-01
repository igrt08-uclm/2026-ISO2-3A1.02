# Plan – Patch of C5 1.2.2: cancel the appointments and waitlist entries of a discharged patient (#302)

| | |
|---|---|
| **Issue** | #302 · branch `feature/C5-patch-1.2.2` (from `develop` `0f0c916`) · assigned to Javier and Adam |
| **Use case** | none: it is a PATCH of C5 *Appointment planning* (D-036) needed by the discharge of UC12 (#280, sub-issues #281 and #282) |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by the owner of C5. `server-c5-appointments` `1.2.2-SNAPSHOT` (from `1.2.1`); `common` `1.20.0-SNAPSHOT` (from `1.18.0-SNAPSHOT` on `develop`; provisional until the Coordinator confirms it, because the C4 patch #301 uses `1.19.0-SNAPSHOT`) |
| **Specification** | #302; [C3 design](C3-design.md) lines 22-56 (Q1-Q5), 63-68 (D-036 patches), 106-110 and 135-138 (types and contracts), 166-172 (rules of `AppointmentService`); `doc/AN-C2-C3-DECISIONS.md` D76-D80 |
| **Design** | `doc/design/common/C5-common.puml` lines 91-92 (contract) and 116-120 (`PatientCancellation`); `doc/design/C5-server-design.puml` lines 50-51. Already merged. Missing in the diagram: `AppointmentService ..> IWaitlistRepository : <<use>>` (Q3), reported to Design |
| **Plan approved by** | Javier Villanueva Crespo, 2026-12-01 |

## Decisions already taken

- Contract (C3-design.md:135-138), added to `IAppointmentService`:
  `PatientCancellation cancelAppointmentsOfPatient(String requester, String patientId) throws AccessDeniedException, ValidationException`
  and `void restorePatientCancellation(String requester, PatientCancellation cancellation) throws AccessDeniedException, ValidationException`.
  The name is the one of the design and the diagrams, not `cancelAppointments` of D80.
- New entity `PatientCancellation` in the `common` of C5 (C5-common.puml:116-120): `patientId`, the appointments
  **as they were before** being cancelled and the waitlist entries **as they were before** being removed (C3 Q2).
- Only `BOOKED` and `RESCHEDULED` appointments of the patient become `CANCELLED`; `EXECUTED` and `CANCELLED` do not
  change (D78, C3-design.md:167). Only `WAITING` entries of the patient become `REMOVED`; `BOOKED` and `REMOVED`
  entries do not change. Nothing is deleted (D-022, D-024). No enum changes.
- Each cancelled appointment frees its slot (a `CANCELLED` appointment never occupies a slot, `isFree`) and sends its
  need back to `PENDING` in C4 through the existing private `releaseNeed`, as `cancelAppointment` does (UC13, AN-C5 D41).
- The discharge calls C5 first and C4 #301 last (C3 Q3), so a need sent back to `PENDING` here is cancelled by C4
  afterwards. Patients are never booked while inactive (`bookAppointment` rejects them), so C5 never meets a
  `CANCELLED` need.
- The success is not registered by C5: C3 writes `APPOINTMENT_CANCELLED` (`"APPOINTMENTS:" + ids`) and
  `WAITLIST_REMOVED` (`"WAITLIST:" + ids`) after the whole discharge (C3-design.md:45-50, D77). `restorePatientCancellation`
  registers nothing either: an undone discharge leaves no record (C3 Q3).
- No client screen, C3, C4, C6 or C7 code changes. `Main` changes only to share one waitlist repository (Q4).
- Tests: Adam designs and writes them (rule 17). Implementation does not edit or add any file under `src/test`.
- The commits use the git identity of the member and have no `Co-Authored-By` line or tool signature (rule 13).
  No push and no pull request until the member asks for that exact action (rule 8).

## Questions and answers

- **Q1 – Who may call the two operations?** **A:** only a user with `MANAGE_PATIENTS` (the admissions staff member who
  discharges, C3 Q5), through a new private `checkDischargePermission`. `MANAGE_APPOINTMENTS`, `USE_PATIENT_PORTAL`
  and `RECORD_EXECUTIONS` alone are **not** accepted. A denied attempt registers `APPOINTMENT_ACCESS_DENIED` with
  resource `"PATIENT:" + patientId` (for restore, the `patientId` of the cancellation, or `"appointments"` if the
  cancellation is `null`). The existing operations keep their permissions. (Javier, 01/12/2026)
- **Q2 – C4 asks for another permission.** **A:** `releaseNeed`, `markSchedulingNeedPending` and
  `markSchedulingNeedBooked` of C4 need `ORDER_PROCEDURES` or `MANAGE_APPOINTMENTS` (`ClinicalOrderService.java`
  lines 213-230). The role `ADMISSIONS_STAFF` has `MANAGE_PATIENTS` and `MANAGE_APPOINTMENTS`
  (`InMemoryRoleRepository.java` lines 18-20), so the discharge works. No extra check is added; the mismatch is sent
  to Design (Denis) as an open question. (Javier, 01/12/2026)
- **Q3 – How does `AppointmentService` reach the waitlist without a cycle?** **A:** `WaitlistService` already uses
  `IAppointmentService`, so the operation stays in `AppointmentService`, which gets an `IWaitlistRepository` through a
  new 8-argument constructor. The 7-argument constructor stays and creates its own empty `InMemoryWaitlistRepository`;
  the 5-argument one does not change. The entries of the patient are found by filtering `findAll()` by `patientId`
  and `WAITING`; `IWaitlistRepository` does not change. (Javier, 01/12/2026)
- **Q4 – Wiring.** **A:** in this patch, as a separate step (rule 9, approved by Javier to touch `client/c1-access`):
  `Main` creates one `InMemoryWaitlistRepository` and gives it to `AppointmentService` (8 arguments) and to
  `WaitlistService` (its existing 8-argument constructor). Without it the discharge would not see any entry.
  (Javier, 01/12/2026)
- **Q5 – All or nothing inside C5.** **A:** every appointment and entry is collected first. Then, for each appointment,
  first `releaseNeed` in C4 and then the `CANCELLED` copy is saved. If C4 throws, the appointments already cancelled
  are put back (their original copy is saved and their need is marked `BOOKED`) and the same exception is thrown again.
  The entries are saved last (an in-memory save does not fail, D-030). (Javier, 01/12/2026)
- **Q6 – `releaseNeed` or `markSchedulingNeedPending`?** **A:** the existing `releaseNeed(requester, needId, true)`:
  it does nothing if C4 already lists the need as pending. (Javier, 01/12/2026)
- **Q7 – The cancelled copy.** **A:** built with the 9-argument constructor, like `cancelAppointment` (so
  `confirmedByPatient` becomes `false`); the original is kept in `PatientCancellation`. (Javier, 01/12/2026)
- **Q8 – What does restore do?** **A:** permission (Q1); `null` cancellation → `"The cancellation is required"`; save
  every original appointment and then mark its need `BOOKED` with `markSchedulingNeedBooked`; save every original
  entry. No status checks, no audit; an exception of C4 is thrown as it comes. Only the discharge calls it.
  (Javier, 01/12/2026)
- **Q9 – Edge cases of the cancellation.** **A:** permission first; then `null` or blank id → `"The patient is required"`.
  An unknown patient, or one with nothing to cancel, → a `PatientCancellation` with empty lists, without calling
  `IPatientService` (C3 has already checked the patient). (Javier, 01/12/2026)
- **Q10 – `PatientCancellation`.** **A:** immutable class in `common/.../appointments/domain`, one constructor with the
  three fields, getters that return unmodifiable copies; no `equals`. (Javier, 01/12/2026)
- **Q11 – Versions and `agents/`.** **A:** `common` `1.20.0-SNAPSHOT` (provisional, MINOR: a type and two methods are
  added, D-036) and `server-c5-appointments` `1.2.2-SNAPSHOT`. `agents/components.md` is **not** changed in this branch
  although #302 asks for it (rule 23): it goes in a separate `docs/` pull request. (Javier, 01/12/2026)
- **Q12 – Context file.** **A:** there is no `doc/plans/C5-context.md`; none is created. The last step fills
  *State for Adam* and *Cases to cover* of this plan. (Javier, 01/12/2026)

## Files

All paths are relative to the root of the repository.

| File | Action | What | Step |
|---|---|---|---|
| `doc/plans/C5-patch-1.2.2.md` | create | this plan | 1 |
| `common/pom.xml` | change | version `1.20.0-SNAPSHOT` | 1 |
| `pom.xml` | change | managed versions: `common` `1.20.0-SNAPSHOT`, `server-c5-appointments` `1.2.2-SNAPSHOT` | 1 |
| `server/c5-appointments/pom.xml` | change | version `1.2.2-SNAPSHOT` | 1 |
| `common/src/main/java/es/uclm/esi/iso2/common/appointments/domain/PatientCancellation.java` | create | the entity | 1 |
| `common/src/main/java/es/uclm/esi/iso2/common/appointments/contracts/IAppointmentService.java` | change | two methods (step 2); class Javadoc (step 4) | 2, 4 |
| `server/c5-appointments/src/main/java/es/uclm/esi/iso2/server/appointments/service/AppointmentService.java` | change | field, 8-argument constructor, the two operations, private helpers (step 2); class Javadoc (step 4) | 2, 4 |
| `client/c1-access/src/main/java/es/uclm/esi/iso2/client/Main.java` | change | one shared `InMemoryWaitlistRepository` (rule 9) | 3 |

`agents/` is **not** changed (rule 23). No new module, package or dependency. `IWaitlistRepository`,
`InMemoryWaitlistRepository`, `WaitlistService`, the enums and every diagram stay as they are.
Not touched (they belong to Adam): `client/c5-appointments/src/test/java/es/uclm/esi/iso2/client/appointments/presentation/FakeAppointmentService.java`
and every other file under `src/test`.

## How the pieces fit

```mermaid
flowchart TD
    C3["C3 PatientService.dischargePatient (#281)"] -->|"1. cancelAppointmentsOfPatient(requester, patientId)"| S["C5 AppointmentService"]
    S -->|"hasPermission(MANAGE_PATIENTS); if not: APPOINTMENT_ACCESS_DENIED PATIENT:id"| R["IRoleManagementService / IAuditRecorder"]
    S -->|"findByPatient: BOOKED, RESCHEDULED -> CANCELLED"| AR["IAppointmentRepository"]
    S -->|"findAll filtered: WAITING of the patient -> REMOVED"| WR["IWaitlistRepository (shared with WaitlistService in Main)"]
    S -->|"releaseNeed: markSchedulingNeedPending; on failure undo with markSchedulingNeedBooked"| C4["C4 IClinicalOrderService"]
    S -->|"PatientCancellation (originals)"| C3
    C3 -->|"2. cancelPendingNeedsOfPatient (C4 #301)"| C4
    C3 -.->|"if 2 fails: restorePatientCancellation(requester, cancellation)"| S
    C3 -->|"after the whole discharge: APPOINTMENT_CANCELLED, WAITLIST_REMOVED"| A["IAuditRecorder (written by C3)"]
```

## Checks

- **Check A (module):** `mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true -pl <module> -am`, run from the
  root. It compiles production code only; it must end with `BUILD SUCCESS`. The module of each step is written in it.
- **Check B (whole build):** `mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true` from the root, then
  `git diff --check` (no output). The full `mvn -B verify` with tests is red until Adam's commit (the test fake no
  longer implements the interface); it is run after it.

## Steps

Tick each step with the hash of its commit. One commit per step, with exactly the message given.

- [x] **1. Versions, plan and `PatientCancellation` (rule 9).** (`20a611f`)
  - `common/pom.xml` line 14: `<version>1.18.0-SNAPSHOT</version>` → `<version>1.20.0-SNAPSHOT</version>`.
  - `pom.xml` line 29 (managed `common`, inside its `<dependency>`): `1.18.0-SNAPSHOT` → `1.20.0-SNAPSHOT`.
  - `pom.xml` line 54 (managed `server-c5-appointments`): `1.2.1` → `1.2.2-SNAPSHOT`.
  - `server/c5-appointments/pom.xml` line 15: `<version>1.2.1</version>` → `<version>1.2.2-SNAPSHOT</version>`.
  - Nothing else: not the parent version `0.7.0`, not `client-c5-appointments` (`1.2.0`), not the other versions.
  - Create `common/src/main/java/es/uclm/esi/iso2/common/appointments/domain/PatientCancellation.java`:
    ```java
    package es.uclm.esi.iso2.common.appointments.domain;

    import java.util.List;

    /**
     * What C5 cancelled when a patient is discharged (UC12, D78): the appointments and the waitlist entries of the
     * patient as they were before the change, so that the discharge can put them back if a later step fails
     * (restorePatientCancellation). It is never saved.
     */
    public class PatientCancellation {
        private final String patientId;
        private final List<Appointment> cancelledAppointments;
        private final List<WaitlistEntry> removedEntries;

        /**
         * Creates the result of the cancellation.
         *
         * @param patientId the internal id of the patient (C3)
         * @param cancelledAppointments the appointments that were cancelled, as they were before (BOOKED or RESCHEDULED)
         * @param removedEntries the waitlist entries that were removed, as they were before (WAITING)
         */
        public PatientCancellation(String patientId, List<Appointment> cancelledAppointments,
                List<WaitlistEntry> removedEntries) {
            this.patientId = patientId;
            this.cancelledAppointments = List.copyOf(cancelledAppointments);
            this.removedEntries = List.copyOf(removedEntries);
        }

        /** Returns the internal id of the patient. */
        public String getPatientId() {
            return patientId;
        }

        /** Returns the cancelled appointments as they were before; it cannot be modified. */
        public List<Appointment> getCancelledAppointments() {
            return cancelledAppointments;
        }

        /** Returns the removed waitlist entries as they were before; it cannot be modified. */
        public List<WaitlistEntry> getRemovedEntries() {
            return removedEntries;
        }
    }
    ```
  - Add this plan file to the same commit.
  - Check: B (every module reads the managed `common`).
  - Commit: `build(C5): raise server-c5-appointments to 1.2.2-SNAPSHOT and common to 1.20.0-SNAPSHOT (#302)`
- [x] **2. Contract, constructor and implementation of the two operations.** (`63008c8`)
  - `IAppointmentService.java`:
    - Import, in alphabetical order after `Appointment`: `import es.uclm.esi.iso2.common.appointments.domain.PatientCancellation;`
    - Add at the end of the interface, after `markAppointmentExecuted` (before the closing `}` of line 148):
      ```java
      /**
       * Cancels the scheduled appointments and removes the waitlist entries of a patient who is being discharged
       * (UC12, D78). Each {@code BOOKED} or {@code RESCHEDULED} appointment becomes {@code CANCELLED}, frees its slot
       * and sends its scheduling need back to {@code PENDING} in C4; each {@code WAITING} entry becomes
       * {@code REMOVED}. Executed and cancelled appointments do not change and nothing is deleted (D-022). If C4
       * rejects a need, the appointments already cancelled are put back and nothing changes (all or nothing). The
       * changes are not registered here: C3 registers them after the whole discharge (D77).
       *
       * @param requester the username of the admissions staff member who discharges the patient
       * @param patientId the internal id of the patient
       * @return the appointments and entries as they were before the change; empty lists if the patient has nothing
       *         to cancel or is unknown
       * @throws AccessDeniedException if the requester does not have {@code MANAGE_PATIENTS}, or C4 denies the
       *         change of a need
       * @throws ValidationException if the patient id is not given, or C4 rejects the change of a need
       */
      PatientCancellation cancelAppointmentsOfPatient(String requester, String patientId)
              throws AccessDeniedException, ValidationException;

      /**
       * Undoes {@link #cancelAppointmentsOfPatient(String, String)} when a later step of the discharge fails (UC12,
       * D78): each appointment is saved again as it was, its scheduling need is marked {@code BOOKED} in C4, and each
       * entry is saved again as it was ({@code WAITING}). Only the discharge calls it; nothing is registered.
       *
       * @param requester the username of the admissions staff member who discharges the patient
       * @param cancellation the result of the cancellation to undo
       * @throws AccessDeniedException if the requester does not have {@code MANAGE_PATIENTS}, or C4 denies the
       *         change of a need
       * @throws ValidationException if the cancellation is not given, or C4 rejects the change of a need
       */
      void restorePatientCancellation(String requester, PatientCancellation cancellation)
              throws AccessDeniedException, ValidationException;
      ```
  - `AppointmentService.java`:
    - Imports (keep the alphabetical order of the file):
      `es.uclm.esi.iso2.common.appointments.domain.PatientCancellation`,
      `es.uclm.esi.iso2.common.appointments.domain.WaitlistEntry`,
      `es.uclm.esi.iso2.common.appointments.domain.WaitlistStatus`,
      `es.uclm.esi.iso2.server.appointments.persistence.IWaitlistRepository`,
      `es.uclm.esi.iso2.server.appointments.persistence.InMemoryWaitlistRepository`.
    - Constants, after `RECORD_EXECUTIONS` (line 45) and after `APPOINTMENT` (line 54):
      `private static final String MANAGE_PATIENTS = "MANAGE_PATIENTS";` and
      `private static final String PATIENT = "PATIENT:";`
    - Field, right after `private final IAppointmentRepository appointments;` (line 58):
      `private final IWaitlistRepository waitlist;`
    - Constructors (lines 67-102). The **new** full constructor takes the place of the current 7-argument body; the
      7-argument constructor delegates to it; the 5-argument constructor does not change (it still calls the
      7-argument one):
      ```java
      /**
       * Creates the service with the given repositories and clock. The waitlist repository must be the same one that
       * {@code WaitlistService} uses, so that the discharge of a patient removes their entries (UC12).
       *
       * @param appointments where the appointments are kept
       * @param waitlist where the waitlist entries are kept (shared with WaitlistService)
       * @param orderService the contract of C4, to read the needs and their orders and to mark them
       * @param patientService the contract of C3, to read the patient
       * @param systemParameterService the contract of C2, to read the test types and the schedules
       * @param roleManagementService used to know the permissions of the requester (contract of C1)
       * @param auditRecorder where the accesses, the bookings and the denied attempts are registered (contract of C1)
       * @param clock gives the current moment, to reject the slots of the past
       */
      public AppointmentService(IAppointmentRepository appointments, IWaitlistRepository waitlist,
              IClinicalOrderService orderService, IPatientService patientService,
              ISystemParameterService systemParameterService, IRoleManagementService roleManagementService,
              IAuditRecorder auditRecorder, Clock clock) {
          this.appointments = appointments;
          this.waitlist = waitlist;
          this.orderService = orderService;
          this.patientService = patientService;
          this.systemParameterService = systemParameterService;
          this.roleManagementService = roleManagementService;
          this.auditRecorder = auditRecorder;
          this.clock = clock;
      }

      /**
       * Creates the service with the given repository and clock and its own empty in-memory waitlist (D-030).
       *
       * @param appointments where the appointments are kept
       * @param orderService the contract of C4, to read the needs and their orders and to mark them
       * @param patientService the contract of C3, to read the patient
       * @param systemParameterService the contract of C2, to read the test types and the schedules
       * @param roleManagementService used to know the permissions of the requester (contract of C1)
       * @param auditRecorder where the accesses, the bookings and the denied attempts are registered (contract of C1)
       * @param clock gives the current moment, to reject the slots of the past
       */
      public AppointmentService(IAppointmentRepository appointments, IClinicalOrderService orderService,
              IPatientService patientService, ISystemParameterService systemParameterService,
              IRoleManagementService roleManagementService, IAuditRecorder auditRecorder, Clock clock) {
          this(appointments, new InMemoryWaitlistRepository(), orderService, patientService, systemParameterService,
                  roleManagementService, auditRecorder, clock);
      }
      ```
    - Public methods, placed right after `markAppointmentExecuted` (after line 360, before `checkPermission`):
      ```java
      @Override
      public PatientCancellation cancelAppointmentsOfPatient(String requester, String patientId)
              throws AccessDeniedException, ValidationException {
          checkDischargePermission(requester, PATIENT + patientId);
          if (blank(patientId)) {
              throw new ValidationException(List.of("The patient is required"));
          }
          List<Appointment> scheduled = new ArrayList<>();
          for (Appointment appointment : appointments.findByPatient(patientId)) {
              if (appointment.getStatus() == AppointmentStatus.BOOKED
                      || appointment.getStatus() == AppointmentStatus.RESCHEDULED) {
                  scheduled.add(appointment);
              }
          }
          List<WaitlistEntry> waiting = new ArrayList<>();
          for (WaitlistEntry entry : waitlist.findAll()) {
              if (patientId.equals(entry.getPatientId()) && entry.getStatus() == WaitlistStatus.WAITING) {
                  waiting.add(entry);
              }
          }
          List<Appointment> done = new ArrayList<>();
          try {
              for (Appointment current : scheduled) {
                  releaseNeed(requester, current.getNeedId(), true);
                  appointments.save(new Appointment(current.getAppointmentId(), current.getNeedId(),
                          current.getPatientId(), current.getTestTypeId(), current.getRoom(), current.getPhysician(),
                          current.getStart(), current.getEnd(), AppointmentStatus.CANCELLED));
                  done.add(current);
              }
          } catch (AccessDeniedException | ValidationException e) {
              putBack(requester, done);
              throw e;
          }
          for (WaitlistEntry entry : waiting) {
              waitlist.save(new WaitlistEntry(entry.getEntryId(), entry.getNeedId(), entry.getPatientId(),
                      entry.getTestTypeId(), entry.getPriorityId(), entry.getAddedAt(), WaitlistStatus.REMOVED));
          }
          return new PatientCancellation(patientId, scheduled, waiting);
      }

      @Override
      public void restorePatientCancellation(String requester, PatientCancellation cancellation)
              throws AccessDeniedException, ValidationException {
          checkDischargePermission(requester, cancellation == null ? APPOINTMENTS
                  : PATIENT + cancellation.getPatientId());
          if (cancellation == null) {
              throw new ValidationException(List.of("The cancellation is required"));
          }
          putBack(requester, cancellation.getCancelledAppointments());
          for (WaitlistEntry entry : cancellation.getRemovedEntries()) {
              waitlist.save(entry);
          }
      }
      ```
      Order of the checks in both: permission first, then the missing argument (same order as
      `getAppointmentsOfPatient`). No call to `patientService` and no `auditRecorder.register` on success.
      `scheduled` and `waiting` hold the original (unchanged) objects, which is what `PatientCancellation` keeps.
    - Private methods, placed after `checkExecutionOrStaffPermission` (after line 389, before `checkPatientOwnership`):
      ```java
      /**
       * Checks the discharge of a patient (UC12): the requester must have MANAGE_PATIENTS, the admissions staff (D77).
       * MANAGE_APPOINTMENTS, USE_PATIENT_PORTAL and RECORD_EXECUTIONS are not enough. If not, it is registered and
       * denied.
       */
      private void checkDischargePermission(String requester, String resource) throws AccessDeniedException {
          if (!roleManagementService.hasPermission(requester, MANAGE_PATIENTS)) {
              auditRecorder.register(requester, DENIED, resource);
              throw new AccessDeniedException(requester);
          }
      }
      ```
      and, right before `releaseNeed` (its Javadoc starts at line 529):
      ```java
      /**
       * Saves each appointment again as it was before being cancelled and marks its need as booked in C4 (UC12, D78).
       * First every appointment is saved, then every need is marked, in the same order.
       *
       * @param requester the admissions staff member who discharges the patient
       * @param originals the appointments as they were before the cancellation
       * @throws AccessDeniedException when C4 denies the requester
       * @throws ValidationException when C4 rejects the change of a need
       */
      private void putBack(String requester, List<Appointment> originals)
              throws AccessDeniedException, ValidationException {
          for (Appointment original : originals) {
              appointments.save(original);
          }
          for (Appointment original : originals) {
              orderService.markSchedulingNeedBooked(requester, original.getNeedId());
          }
      }
      ```
    - Nothing else changes: `cancelAppointment`, `releaseNeed` and the other operations stay as they are.
  - Check: A with `-pl server/c5-appointments` (builds `common` too), then B (outside the tests only
    `AppointmentService` implements the interface; `Main` still uses the 7-argument constructor).
  - Commit: `feat(C5): cancel the appointments and waitlist entries of a discharged patient (#302)`
- [x] **3. Share the waitlist repository in `Main` (rule 9, approved by Javier).** (`199eb4b`)
  - `client/c1-access/src/main/java/es/uclm/esi/iso2/client/Main.java`:
    - Import after line 32: `import es.uclm.esi.iso2.server.appointments.persistence.InMemoryWaitlistRepository;`
    - After line 75 (`private final InMemoryAppointmentRepository appointmentRepository = ...;`) add:
      ```java
      /** Shared by UC13, which cancels the entries of a discharged patient (UC12), and UC15, which manages them. */
      private final InMemoryWaitlistRepository waitlistRepository = new InMemoryWaitlistRepository();
      ```
    - Lines 76-80 become:
      ```java
      private final AppointmentService appointmentService = new AppointmentService(appointmentRepository,
              waitlistRepository, clinicalOrderService, patientService, systemParameterService, roleManagementService,
              auditService, Clock.systemDefaultZone());
      private final WaitlistService waitlistService = new WaitlistService(waitlistRepository, appointmentService,
              clinicalOrderService, patientService, systemParameterService, roleManagementService, auditService,
              Clock.systemDefaultZone());
      ```
    - The field must be declared before both services (fields are initialised in order). Nothing else changes;
      `waitlistService.loadSeedData()` (line 111) now fills the shared repository.
  - Check: A with `-pl client/c1-access`.
  - Commit: `feat(C5): share the waitlist repository between the appointment and waitlist services (#302)`
- [x] **4. Javadoc of the rules.** (`150c2a4`)
  - `IAppointmentService.java`, class Javadoc (lines 11-17): after `...mark it as {@code EXECUTED} (D62).` add
    `Cancelling and restoring the appointments and waitlist entries of a discharged patient accept only
    {@code MANAGE_PATIENTS} (UC12, D77, D78).`; replace `Every denied attempt and every state change is registered in
    the audit log (UC19).` with `Every denied attempt and every state change is registered in the audit log (UC19),
    except the cancellations of a discharge, which C3 registers (D77).`
  - `AppointmentService.java`, class Javadoc (lines 32-41): after `...mark it as {@code EXECUTED} (D62).` add
    `The discharge of a patient (UC12) accepts only {@code MANAGE_PATIENTS}: it cancels the {@code BOOKED} and
    {@code RESCHEDULED} appointments and removes the {@code WAITING} entries of the shared waitlist, all or nothing,
    and can be undone; its success is registered by C3, not here (D77, D78).`
  - Only comments change. Check: A with `-pl server/c5-appointments`.
  - Commit: `docs(C5): document the cancellation of the appointments of a discharged patient (#302)`
- [x] **5. Plan status and handoff to Adam.** (`2c30d6e`)
  - This plan: tick steps 1-4 with their hashes, fill *Status*. Do not touch `agents/`. No `C5-context.md` (Q12).
  - Check: B, then `git diff --check`. No push.
  - Commit: `docs(C5): hand over #302 to Adam`

## State for Adam

- Production code is done on `feature/C5-patch-1.2.2` (local, not pushed). With tests skipped the build is green; the
  full `mvn -B verify` does **not** compile until this file is updated:
  - `client/c5-appointments/src/test/java/es/uclm/esi/iso2/client/appointments/presentation/FakeAppointmentService.java`
    line 25: it must implement
    `PatientCancellation cancelAppointmentsOfPatient(String requester, String patientId)` and
    `void restorePatientCancellation(String requester, PatientCancellation cancellation)`.
- The test doubles of C6 and C7 are dynamic proxies and still compile. `AppointmentServiceTest` and
  `WaitlistServiceTest` use the 7-argument constructor, which still exists (its waitlist is empty and private); the
  new cases need the 8-argument constructor with a waitlist repository shared with a `WaitlistService` or filled by hand.
- The fake of C4 used by the C5 server tests (`TestDoubles.FakeClinicalOrderService`) must let a case make
  `markSchedulingNeedPending` throw, to cover the undo (Q5).
- After Adam's commit: `mvn -B -ntp verify` (with tests) must be green before the pull request.

## Cases to cover

Results below come from the design (C3-design.md Q2-Q5, 166-172) and the answers above; nothing else is assumed.

- Permission of both operations: a user with `MANAGE_PATIENTS` is allowed; a user with only `MANAGE_APPOINTMENTS`,
  only `USE_PATIENT_PORTAL`, only `RECORD_EXECUTIONS` and an unknown user are denied with `AccessDeniedException`,
  `APPOINTMENT_ACCESS_DENIED` is registered with `"PATIENT:" + patientId` (restore with `null`: `"appointments"`);
  nothing changes.
- Patient id `null`, `""` and `"  "` → `ValidationException` `"The patient is required"` (after the permission check).
- Unknown patient, and a patient with no appointments and no entries → empty lists; nothing changes.
- A patient with appointments `BOOKED`, `RESCHEDULED`, `EXECUTED` and `CANCELLED`: only the first two become
  `CANCELLED`; the result holds them as they were before (status and `confirmedByPatient`); their slots are free again
  (`getFreeSlots`); their needs are back to `PENDING` in C4; `EXECUTED` and `CANCELLED` do not change.
- Waitlist entries `WAITING`, `BOOKED` and `REMOVED` of the patient: only `WAITING` ones become `REMOVED` and are in the
  result as they were; the entries and appointments of other patients do not change; nothing is deleted.
- A need already pending in C4 for a `BOOKED` appointment: no call to `markSchedulingNeedPending` (it is skipped).
- C4 fails on the second appointment (denied or rejected): the same exception is thrown; the first appointment is
  saved again as it was and its need marked `BOOKED`; no entry is removed.
- A successful call registers nothing in the audit log; calling it twice → the second result has empty lists.
- Restore: `null` → `"The cancellation is required"` (after the permission check); a cancellation from the operation
  puts every appointment back as it was, every need `BOOKED` and every entry `WAITING`; registers nothing; an empty
  cancellation changes nothing.
- `PatientCancellation`: the getters return what was given; the lists cannot be modified and do not change if the
  given lists change.
- With the 8-argument constructor, an entry added through `WaitlistService` is removed by the discharge.

## Verification

- [x] Every acceptance criterion of #302 is covered by the implementation or by the handoff to Adam (criterion 7:
  `agents/components.md` goes in a separate `docs/` pull request, rule 23).
- [x] Check A green after steps 2-4; check B green after steps 1, 2 and 5.
- [x] No file under `src/test` and no file in `agents/` is edited by Implementation.
- [x] No `Co-Authored-By` line or tool signature in any commit; `git diff --check` is clean.
- [ ] After Adam's commit: `mvn -B -ntp verify` (with tests) is green.
- [ ] Before the pull request (rule 24): `mvn -B -Pmaintenance clean verify` from the root, and no new duplicated code
  (`target/cpd.xml`), PMD violation (`target/pmd.xml`) or SpotBugs finding (`target/spotbugsXml.xml`) in `common`,
  `server/c5-appointments` or `client/c1-access`. Any exception is explained in the pull request; a new entry in
  `spotbugs-exclude.xml` needs the member's "yes".

## Status

- **In progress:** nothing.
- **Next step:** handoff to Adam: update `FakeAppointmentService.java`, add the tests for `cancelAppointmentsOfPatient`,
  `restorePatientCancellation` and `PatientCancellation` (8-argument `AppointmentService` constructor and C4 fake
  failure), then run `mvn -B -ntp verify` and `mvn -B -Pmaintenance clean verify` before the pull request.
- **Open questions:** the Coordinator confirms `common` `1.20.0-SNAPSHOT` and the merge order with the C4 patch #301
  (`1.19.0-SNAPSHOT`); Design (Denis) says whether the C4 permissions used inside the discharge (`MANAGE_APPOINTMENTS`)
  are fine (Q2); Design adds `AppointmentService ..> IWaitlistRepository : <<use>>` to `C5-server-design.puml` (Q3);
  the C5 owner approves the contract in the pull request (D-036); `agents/components.md` is updated in a separate
  `docs/` pull request (rule 23).
- **Last update:** 01/12/2026, Javier.
