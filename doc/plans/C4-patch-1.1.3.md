# Plan – Patch of C4 1.1.3: cancel the pending scheduling needs of a discharged patient (#301)

| | |
|---|---|
| **Issue** | #301 · branch `feature/C4-patch-1.1.3` (from `develop` `0f0c916`) · assigned to Javier and Adam |
| **Use case** | none: it is a PATCH of C4 *Clinical orders* (D-014, D-032, D-036) needed by the discharge of UC12 (#280, sub-issues #281 and #282) |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by the owner of C4. `server-c4-orders` `1.1.3-SNAPSHOT` (from `1.1.2-SNAPSHOT`); `common` `1.19.0-SNAPSHOT` (from `1.18.0-SNAPSHOT`, provisional until the Coordinator confirms it) |
| **Specification** | #301; [C3 design](C3-design.md) lines 22-56 (Q1-Q5), 63-68 (D-036 patches), 105-110 (contracts), 146-149 (rules of `ClinicalOrderService`); `doc/AN-C2-C3-DECISIONS.md` D76-D79 |
| **Design** | `doc/design/common/C4-common.puml` lines 41 (`CANCELLED`) and 61 (`cancelPendingNeedsOfPatient`); `doc/design/C4-server-design.puml` line 40. Already merged: no design change in this patch |
| **Plan approved by** | Javier Villanueva Crespo, 2026-12-01 |

## Decisions already taken

- Contract (C3-design.md:108), added to `IClinicalOrderService`:
  `List<SchedulingNeed> cancelPendingNeedsOfPatient(String requester, String patientId) throws AccessDeniedException, ValidationException`.
- New value `CANCELLED` in `SchedulingNeedStatus`, after `BOOKED` (D79). Nothing is deleted (D-022, D-024): a cancelled
  need is saved again with the new status, like `changeStatus` does today.
- Only `PENDING` needs of the patient become `CANCELLED`. `BOOKED` needs are not touched: when the discharge calls this
  operation, C5 has already cancelled the appointments, so their needs are back in `PENDING` (D53, D78,
  C3-design.md:146-149). Orders never change (D-039).
- All or nothing inside C4 (D78): first every need to cancel is collected, then they are saved. The data is in memory
  (D-030), so saving cannot fail.
- The success is not registered by C4: C3 writes `SCHEDULING_NEED_CANCELLED` (`"NEEDS:" + ids`) after the whole
  discharge (C3-design.md:45-50, D77). This avoids two records of one change.
- `getPendingSchedulingNeeds` already returns only `PENDING` needs (`InMemorySchedulingNeedRepository` line 22), so it
  never returns a `CANCELLED` one. `PatientFollowUpReadService` already excludes any status that is not `PENDING` or
  `BOOKED`. Neither file changes.
- `markSchedulingNeedBooked` and `markSchedulingNeedPending` reject a `CANCELLED` need with
  `"The scheduling need " + needId + " is cancelled"` (C3-design.md:67).
- No client, screen, C3, C5 or C6 code changes. The C5 patch is #302; the discharge itself is #281/#282.
- Tests: Adam designs and writes them (rule 17). Implementation does not edit or add any file under `src/test`.
- The commits use the git identity of the member and have no `Co-Authored-By` line or tool signature (rule 13).
  No push and no pull request until the member asks for that exact action (rule 8).

## Questions and answers

- **Q1 – Who may call the operation?** **A:** only an active user with `MANAGE_PATIENTS` (the admissions staff member
  who discharges, C3-design.md Q5). A new private method `checkDischargePermission`; `ORDER_PROCEDURES` and
  `MANAGE_APPOINTMENTS` are **not** accepted. The existing operations keep their permissions. (Javier, 01/12/2026)
- **Q2 – Is a denied attempt registered inside C4?** **A:** yes, with the existing `deny(requester, resource)`:
  event `ORDER_ACCESS_DENIED`, resource `"PATIENT:" + patientId` (AN-C4 D30, like every other C4 operation). In the
  normal flow C3 has already denied a user without `MANAGE_PATIENTS`, so there is no double record. (Javier, 01/12/2026)
- **Q3 – Unknown patient?** **A:** an empty list, without calling `IPatientService`; C3 has already checked the patient.
  Only a `null` or blank id is an error: `"The patient is required"`. (Javier, 01/12/2026)
- **Q4 – Existing tests and fakes that break.** **A:** the method is abstract, as in the design. Adding `CANCELLED`
  breaks `OrdersDomainTest` (lines 61-62) and adding the method stops three test fakes from compiling. Nobody but Adam
  touches them. Every step is checked with tests skipped (check A below); the full `mvn -B verify` runs after Adam's
  commit. (Javier, 01/12/2026)
- **Q5 – Version of `common`.** **A:** `1.19.0-SNAPSHOT`, provisional: a value and a method are added without breaking
  any signature (MINOR, D-036). The Coordinator confirms it, also against the C5 patch #302. (Javier, 01/12/2026)
- **Q6 – `agents/components.md`.** **A:** not changed in this branch (rule 23). It is updated afterwards in a separate
  `docs/` pull request, together with the versions of #320 (`common` 1.18.0, C4 1.1.2) and of #301. (Javier, 01/12/2026)
- **Q7 – Javadoc.** **A:** the class Javadoc of `IClinicalOrderService` and of `ClinicalOrderService`, and the
  `@throws` of `markSchedulingNeedBooked` / `markSchedulingNeedPending`, describe the new rules (rule 18). (Javier, 01/12/2026)

## Files

All paths are relative to the root of the repository.

| File | Action | What | Step |
|---|---|---|---|
| `doc/plans/C4-patch-1.1.3.md` | create | this plan | 1 |
| `common/pom.xml` | change | version `1.19.0-SNAPSHOT` | 1 |
| `pom.xml` | change | managed versions: `common` `1.19.0-SNAPSHOT`, `server-c4-orders` `1.1.3-SNAPSHOT` | 1 |
| `server/c4-orders/pom.xml` | change | version `1.1.3-SNAPSHOT` | 1 |
| `common/src/main/java/es/uclm/esi/iso2/common/orders/domain/SchedulingNeedStatus.java` | change | value `CANCELLED` | 2 |
| `server/c4-orders/src/main/java/es/uclm/esi/iso2/server/orders/service/ClinicalOrderService.java` | change | reject `CANCELLED` in `changeStatus` (step 2); `cancelPendingNeedsOfPatient` and `checkDischargePermission` (step 3); class Javadoc (step 4) | 2, 3, 4 |
| `common/src/main/java/es/uclm/esi/iso2/common/orders/contracts/IClinicalOrderService.java` | change | new method (step 3); Javadoc (step 4) | 3, 4 |
| `doc/plans/C4-context.md` | change | contracts, sub-issues, links, discrepancy and last update | 5 |

`agents/components.md` and every other file in `agents/` are **not** changed in this branch (rule 23).
No repository change: `IClinicalOrderRepository.findByPatient(String)` and
`ISchedulingNeedRepository.findByOrderId(String)` already exist. No new module, package or dependency.
Not touched (they belong to Adam): `common/src/test/.../OrdersDomainTest.java`,
`client/c4-orders/src/test/java/es/uclm/esi/iso2/client/orders/presentation/FakeClinicalOrderService.java`,
`client/c4-orders/src/test/java/es/uclm/esi/iso2/client/orders/presentation/FollowUpOrderServiceFake.java`,
`server/c5-appointments/src/test/java/es/uclm/esi/iso2/server/appointments/service/TestDoubles.java`.

## How the pieces fit

```mermaid
flowchart TD
    C3["C3 PatientService.dischargePatient (#281)"] -->|"1. cancelAppointmentsOfPatient (C5, #302): needs back to PENDING"| C5["C5 AppointmentService"]
    C3 -->|"2. cancelPendingNeedsOfPatient(requester, patientId)"| S["C4 ClinicalOrderService"]
    S -->|"hasPermission(MANAGE_PATIENTS); if not: ORDER_ACCESS_DENIED PATIENT:id"| R["IRoleManagementService / IAuditRecorder"]
    S -->|"findByPatient(patientId)"| O["IClinicalOrderRepository"]
    S -->|"findByOrderId(orderId); save(need CANCELLED)"| N["ISchedulingNeedRepository"]
    S -->|"List of cancelled needs"| C3
    C3 -->|"after every change: SCHEDULING_NEED_CANCELLED NEEDS:ids"| A["IAuditRecorder (written by C3)"]
```

## Checks

- **Check A (module):** `mvn -B -ntp verify -Dmaven.test.skip=true -pl <module> -am`, run from the root. It compiles
  production code only; it must end with `BUILD SUCCESS`. The module of each step is written in the step.
- **Check B (whole build, final):** `mvn -B -ntp verify -Dmaven.test.skip=true` from the root, then
  `git diff --check` (no output). The full `mvn -B verify` with tests is red until Adam's commit (Q4); it is run after it.

## Steps

Tick each step with the hash of its commit. One commit per step, with exactly the message given.

- [x] **1. Versions and plan (rule 9).** (`93ab9e7`)
  - `common/pom.xml` line 14: `<version>1.18.0-SNAPSHOT</version>` → `<version>1.19.0-SNAPSHOT</version>`.
  - `pom.xml` line 29 (managed `common`, inside the `<dependency>` of lines 26-30): `1.18.0-SNAPSHOT` → `1.19.0-SNAPSHOT`.
  - `pom.xml` line 49 (managed `server-c4-orders`, lines 46-50): `1.1.2-SNAPSHOT` → `1.1.3-SNAPSHOT`.
  - `server/c4-orders/pom.xml` line 15: `<version>1.1.2-SNAPSHOT</version>` → `<version>1.1.3-SNAPSHOT</version>`.
  - Nothing else: not the parent version `0.7.0`, not any client pom, not the other managed versions.
  - Add this plan file to the same commit.
  - Check: B (the whole reactor, because every module reads the managed `common`).
  - Commit: `build(C4): raise server-c4-orders to 1.1.3-SNAPSHOT and common to 1.19.0-SNAPSHOT (#301)`
- [x] **2. Status `CANCELLED` and its rejection.** (`2b2629a`)
  - `SchedulingNeedStatus.java`: change the enum Javadoc to
    `/** The state of a scheduling need (UC06, D33, D79): waiting to be booked in C5, already booked, or cancelled because its patient was discharged. */`
    and add after `BOOKED` (put a comma after `BOOKED`):
    ```java
    /** Cancelled because its patient was discharged (UC12, D79); it is never booked or pending again. */
    CANCELLED
    ```
  - `ClinicalOrderService.java`, private method `changeStatus(String needId, SchedulingNeedStatus status)`
    (lines 386-396). Keep the order of the checks: (1) no need → `"There is no scheduling need with the id " + needId`;
    (2) **new**: status `CANCELLED` → `"The scheduling need " + needId + " is cancelled"`; (3) same status →
    the existing `"... is already <status>"`. Insert, right after the `need == null` block:
    ```java
    if (need.getStatus() == SchedulingNeedStatus.CANCELLED) {
        throw new ValidationException(List.of("The scheduling need " + needId + " is cancelled"));
    }
    ```
    and change its Javadoc to: `Saves the need with the new status, replacing the old one (the need has no setters).
    The need must exist, must not be cancelled (D79) and must not have that status already.`
    `changeStatus` is only called by `markSchedulingNeedBooked` (line 181) and `markSchedulingNeedPending` (line 199),
    so both reject a cancelled need. The permission checks still run first; nothing else changes in those methods.
  - Check: A with `-pl server/c4-orders` (builds `common` too).
  - Commit: `feat(C4): add the CANCELLED scheduling need status and reject booking a cancelled need (#301)`
- [x] **3. Contract and implementation of `cancelPendingNeedsOfPatient`.** (`4ce3d8b`)
  - `IClinicalOrderService.java`: add at the end of the interface, after `markSchedulingNeedPending`:
    ```java
    /**
     * Cancels every pending scheduling need of a patient who is being discharged (UC12, D78, D79). Each need of the
     * patient's orders in {@code PENDING} is saved again as {@code CANCELLED}; nothing is deleted, booked needs and
     * the orders do not change. Every need is found before any is saved (all or nothing). The cancellations are not
     * registered here: C3 registers them after the whole discharge (D77).
     *
     * @param requester the username of the admissions staff member who discharges the patient
     * @param patientId the internal id of the patient
     * @return the cancelled needs, with status {@code CANCELLED}, in the order of the orders and then of the needs;
     *         empty if the patient has no pending need or is unknown
     * @throws AccessDeniedException if the requester does not have {@code MANAGE_PATIENTS}
     * @throws ValidationException if the patient id is not given
     */
    List<SchedulingNeed> cancelPendingNeedsOfPatient(String requester, String patientId)
            throws AccessDeniedException, ValidationException;
    ```
  - `ClinicalOrderService.java`:
    - Constants, next to `USE_PATIENT_PORTAL` (line 45) and `ORDER` (line 50):
      `private static final String MANAGE_PATIENTS = "MANAGE_PATIENTS";` and
      `private static final String PATIENT = "PATIENT:";`
    - Public method, placed right after `markSchedulingNeedPending` (after line 200):
      ```java
      @Override
      public List<SchedulingNeed> cancelPendingNeedsOfPatient(String requester, String patientId)
              throws AccessDeniedException, ValidationException {
          checkDischargePermission(requester, PATIENT + patientId);
          if (blank(patientId)) {
              throw new ValidationException(List.of("The patient is required"));
          }
          List<SchedulingNeed> pending = new ArrayList<>();
          for (ClinicalOrder order : orders.findByPatient(patientId)) {
              for (SchedulingNeed need : needs.findByOrderId(order.getOrderId())) {
                  if (need.getStatus() == SchedulingNeedStatus.PENDING) {
                      pending.add(need);
                  }
              }
          }
          List<SchedulingNeed> cancelled = new ArrayList<>();
          for (SchedulingNeed need : pending) {
              SchedulingNeed changed = new SchedulingNeed(need.getNeedId(), need.getOrderId(), need.getDueDate(),
                      SchedulingNeedStatus.CANCELLED);
              needs.save(changed);
              cancelled.add(changed);
          }
          return List.copyOf(cancelled);
      }
      ```
      Order of the checks: permission first, then the blank id (same order as `getOrdersOfPatient`). No call to
      `patientService` and no `auditRecorder.register` on success.
    - Private method, placed after `checkPendingPermission` (before `deny`):
      ```java
      /**
       * Checks the discharge of a patient (UC12): the requester must be an active user with MANAGE_PATIENTS, the
       * admissions staff (D77). ORDER_PROCEDURES and MANAGE_APPOINTMENTS are not enough. If not, it is registered
       * and denied.
       */
      private void checkDischargePermission(String requester, String resource) throws AccessDeniedException {
          if (!roleManagementService.hasPermission(requester, MANAGE_PATIENTS)) {
              deny(requester, resource);
          }
      }
      ```
    - No new import is needed (`ArrayList`, `List`, `ClinicalOrder`, `SchedulingNeed`, `SchedulingNeedStatus` are
      already imported).
  - Check: A with `-pl server/c4-orders`, then B (nothing outside the tests implements the interface).
  - Commit: `feat(C4): cancel the pending scheduling needs of a discharged patient (#301)`
- [x] **4. Javadoc of the rules.** (`3299258`)
  - `IClinicalOrderService.java`, class Javadoc (lines 11-17): after the sentence about `USE_PATIENT_PORTAL`, add
    `{@link #cancelPendingNeedsOfPatient(String, String)} accepts only {@code MANAGE_PATIENTS} (UC12, D77). A cancelled
    scheduling need is never booked or pending again (D79).`; replace `Every denied attempt and every created order is
    registered in the audit log.` with `Every denied attempt and every created order is registered in the audit log;
    the cancelled needs are registered by C3 (D77).`
  - `IClinicalOrderService.java`: `@throws ValidationException` of `markSchedulingNeedBooked` →
    `if there is no such need, it is cancelled or it is already booked`; of `markSchedulingNeedPending` →
    `if there is no such need, it is cancelled or it is already pending`.
  - `ClinicalOrderService.java`, class Javadoc (lines 29-40): after `...so that a patient can cancel an appointment (D53).`
    add `Cancelling the pending needs of a discharged patient accepts only {@code MANAGE_PATIENTS} (UC12, D77); the
    needs become {@code CANCELLED}, are never deleted, and the success is registered by C3, not here (D78, D79).`
  - Only comments change. Check: A with `-pl server/c4-orders`.
  - Commit: `docs(C4): document the cancellation of the needs of a discharged patient (#301)`
- [x] **5. Context, plan status and handoff to Adam.** (`5c12096`)
  - `doc/plans/C4-context.md`:
    - line 11 (*Last update*): `01/12/2026, C4 1.1.3 patch #301 (cancel the pending needs of a discharged patient); implementation done, tests pending`.
    - Contracts table, new row after the `getOpenFollowUpSchedules` row (line 30):
      `| \`cancelPendingNeedsOfPatient\` | C4 1.1.3, for the discharge of UC12: PENDING needs of the patient → CANCELLED; only \`MANAGE_PATIENTS\`; success audited by C3 (D77-D79). |`
    - Sub-issue table, new row after the `#320` row (line 50):
      `| #301 Patch C4 1.1.3 – cancel the pending needs of a discharged patient | \`feature/C4-patch-1.1.3\` | implementation done; tests pending (Adam) |`
    - Links (line 54): append ` · patch #301 · plan [C4-patch-1.1.3.md](C4-patch-1.1.3.md)`.
    - Discrepancies, line 63: replace it with
      `- #301 adds \`CANCELLED\` to the Java enum (C4 1.1.3); the #320 filter excludes it without another change.`
  - This plan: tick steps 1-4 with their hashes, fill *Status*. Do not touch `agents/`.
  - Check: B, then `git diff --check`. No push.
  - Commit: `docs(C4): update the context and hand over #301 to Adam`

## State for Adam

- Production code is done on `feature/C4-patch-1.1.3` (local, not pushed). With tests skipped the build is green; the
  full `mvn -B verify` does **not** compile or pass until these test files are updated (Q4):
  - `common/src/test/java/.../orders/domain/OrdersDomainTest.java` lines 61-62: `SchedulingNeedStatus.values()` is
    now `[PENDING, BOOKED, CANCELLED]`.
  - `client/c4-orders/src/test/java/es/uclm/esi/iso2/client/orders/presentation/FakeClinicalOrderService.java` line 23,
  - `client/c4-orders/src/test/java/es/uclm/esi/iso2/client/orders/presentation/FollowUpOrderServiceFake.java` line 24,
  - `server/c5-appointments/src/test/java/es/uclm/esi/iso2/server/appointments/service/TestDoubles.java` line 393
    (`FakeClinicalOrderService`): each must implement
    `List<SchedulingNeed> cancelPendingNeedsOfPatient(String requester, String patientId)`.
- After Adam's commit: `mvn -B -ntp verify` (with tests) must be green before the pull request.

## Cases to cover

Results below come from the design (C3-design.md:67, 146-149, Q4, Q5) and the answers above; nothing else is assumed.

- Permission: a user with `MANAGE_PATIENTS` is allowed; a user with only `ORDER_PROCEDURES`, only
  `MANAGE_APPOINTMENTS`, only `USE_PATIENT_PORTAL`, an inactive user and an unknown user are denied with
  `AccessDeniedException`, and `ORDER_ACCESS_DENIED` is registered with resource `"PATIENT:" + patientId`; nothing changes.
- Patient id `null`, `""` and `"  "` → `ValidationException` with `"The patient is required"` (after the permission check).
- Unknown patient, and a patient with no orders → empty list; no need changes.
- A patient with `PENDING` and `BOOKED` needs over several orders (diagnostic and follow-up): only the `PENDING` ones
  become `CANCELLED`, the returned list holds exactly them, with status `CANCELLED`, in order of orders then needs.
- `BOOKED` and already `CANCELLED` needs are not returned and do not change; the needs of other patients do not change.
- The orders of the patient do not change; no need is deleted (`findById` still finds each one).
- A successful call registers nothing in the audit log.
- Calling it twice: the second call returns an empty list.
- After the call, `getPendingSchedulingNeeds` no longer returns the cancelled needs.
- `markSchedulingNeedBooked` and `markSchedulingNeedPending` on a `CANCELLED` need → `ValidationException`
  `"The scheduling need <id> is cancelled"`; the need stays `CANCELLED`. An unknown id still gives
  `"There is no scheduling need with the id <id>"`, and the existing `"... is already booked/pending"` cases still hold.
- `PatientFollowUpReadService.getOpenFollowUpSchedules` excludes a `CANCELLED` need at every date.
- `SchedulingNeedStatus.values()` is `[PENDING, BOOKED, CANCELLED]`.

## Verification

- [x] Every acceptance criterion of #301 is covered by the implementation or by the handoff to Adam.
- [x] Check A green after steps 2-4; check B green after steps 1, 3 and 5.
- [x] No file under `src/test` and no file in `agents/` is edited by Implementation.
- [x] No `Co-Authored-By` line or tool signature in any commit; `git diff --check` is clean.
- [ ] After Adam's commit: `mvn -B -ntp verify` (with tests) is green.
- [ ] Before the pull request (rule 24): `mvn -B -Pmaintenance clean verify` from the root, and no new duplicated code
  (`target/cpd.xml`), PMD violation (`target/pmd.xml`) or SpotBugs finding (`target/spotbugsXml.xml`) in `common` or
  `server/c4-orders`. Any exception is explained in the pull request; a new entry in `spotbugs-exclude.xml` needs the
  member's "yes".

## Status

- **In progress:** nothing.
- **Next step:** handoff to Adam for tests (see *State for Adam* and *Cases to cover*), then full `mvn -B -ntp verify` and maintenance check before the pull request.
- **Open questions:** the Coordinator confirms `common` `1.19.0-SNAPSHOT` and the merge order with the C5 patch #302;
  the C4 owner approves the contract in the pull request (D-036); `agents/components.md` is updated in a separate
  `docs/` pull request with the versions of #320 (`common` 1.18.0, C4 1.1.2) and #301 (`common` 1.19.0, C4 1.1.3)
  (rule 23).
- **Last update:** 01/12/2026, Javier.
