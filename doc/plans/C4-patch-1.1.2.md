# Plan – Patch of C4 1.1.2: follow-up reads for UC05 (#320)

| | |
|---|---|
| **Issue** | #320 · branch `feature/C4-patch-1.1.2` (from `develop` `b0b0e01`) |
| **Use case** | none: it is a PATCH of C4 *Clinical orders* (D-014, D-032) that provides the read needed by UC05 (#277) |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by the owner of C4. `server-c4-orders` `1.1.2`; `common` `1.18.0` |
| **Specification** | #320; UC05 #277; [C6 design](../plans/C6-design.md) (UC05, proposed C4 dependency); AN-C6 D69, D70 and D73; [PR #317](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/317) |
| **Plan approved by** | Ignacio Romero Torres (Coordinator), 01/12/2026 |

## Decisions already taken

- This is **not** the discharge patch #301. #301 changes the status of the needs; this patch only reads the follow-ups of the patient linked to the requester.
- The contract is the one proposed in the C6 design and reviewed in #317:
  `IPatientFollowUpReadService.getOpenFollowUpSchedules(requester : String) : List<OpenFollowUpSchedule>`.
- `OpenFollowUpSchedule` is a computed view, never persisted. It combines one own `FollowUpOrder` with its open
  `SchedulingNeed`s; the list may be empty because an order with no open needs is still returned.
- The C4 service applies the filter of D73 once, with `LocalDate.now(clock)` read a single time:
  - `PENDING` needs are included at every date, including overdue ones;
  - `BOOKED` needs are included only when their due date is today or later;
  - an overdue `BOOKED` need is excluded;
  - a `CANCELLED` need is excluded at every date. The status does not exist on `develop` yet (#301 adds it), so the
    filter includes only `PENDING` and `BOOKED`; it will exclude `CANCELLED` without another change.
- No appointment is read: the booked state comes from `SchedulingNeed.status` (D73). C4 does not depend on C5 for
  this operation.
- The requester must be an active user with the `PATIENT` role and `USE_PATIENT_PORTAL`. The patient is resolved
  from `IRoleManagementService.getLinkedPatientId(requester)`; the client never sends a patient id. A missing or
  blank linked patient is a `ValidationException` with the existing portal text
  `"No patient record is linked to this user account"`.
- A denied permission is registered as `ORDER_ACCESS_DENIED` with `USE_PATIENT_PORTAL`, following the existing C4
  service (D30 and its code). C6 registers its own `ACCESS_DENIED` before calling C4; C4 does not register a
  successful read because C6 registers `FOLLOW_UPS_ACCESSED`.
- Versions confirmed by the Coordinator on 01/12/2026: `server-c4-orders` `1.1.2-SNAPSHOT` (from `1.1.1`) and
  `common` `1.18.0-SNAPSHOT` (from `1.17.0`). #301 is renumbered to C4 `1.1.3` so that this patch is merged first.
  `agents/components.md` is updated in a later `docs/` pull request (rule 23).
- Tests: Adam designs and writes the new cases (rule 17). This plan does not edit any test; the existing suite and
  the full build must stay green. The handoff lists the cases to cover.
- The commits use the identity of Ignacio and have no `Co-Authored-By` lines or tool signatures (rule 13).

## Questions and answers

- **Q1 – Exact contract and view.** **A:** add
  `IPatientFollowUpReadService` in `common.orders.contracts` and `OpenFollowUpSchedule` in
  `common.orders.domain`, with `FollowUpOrder order` and `List<SchedulingNeed> openNeeds`. The list is copied
  defensively and is never `null`.
- **Q2 – How are the needs of an order found?** **A:** add `findByOrderId(String orderId)` to
  `ISchedulingNeedRepository` and its in-memory implementation. It returns every need of the order in insertion
  order; the service applies the D73 filter. This avoids adding a C5 dependency or scanning every pending need.
- **Q3 – Role check.** **A:** call `getRoles(requester)` only after `hasPermission(requester, USE_PATIENT_PORTAL)`
  succeeds, and accept the role whose id is `PATIENT` (the id used by C1). This keeps an unknown or inactive user
  denied by `hasPermission`, which never throws.
- **Q4 – Ordering and empty results.** **A:** keep the repository order (creation order) for orders and needs.
  Return an empty list when the linked patient has no follow-up orders; do not throw.
- **Q5 – Design documentation.** **A:** update the C4 common and server PlantUML sources with the new contract,
  view and repository method, and regenerate their PNG previews (D-046). The C4 design is the official source for
  the new classes; C6 only depends on it.
- **Q6 – `common` version.** **A:** raise it to `1.18.0-SNAPSHOT` because a contract and a view are added without
  breaking an existing one (D-036). This patch must be merged before #301, which will raise C4 to `1.1.3`.
- **Q7 – Tests.** **A:** Adam owns the table and the JUnit tests. Implementation only adds production code and
  leaves the branch ready for his commit; no expected value is invented here.
- **Q8 – Push and pull request.** **A:** commit locally after every green step. Push and open the pull request only
  after the member asks for that exact action (rule 8).

## Files

| File | Action | What | Step |
|---|---|---|---|
| `doc/design/common/C4-common.puml` | change | `OpenFollowUpSchedule` and `IPatientFollowUpReadService` | 1 |
| `doc/design/C4-server-design.puml` | change | `PatientFollowUpReadService`, `findByOrderId` and their relationships | 1 |
| `doc/design/C4-server-design.png` | change | regenerated preview | 1 |
| `doc/design/C4-client-design.png` | no change | C4 client does not change | — |
| `common/src/main/java/es/uclm/esi/iso2/common/orders/domain/OpenFollowUpSchedule.java` | create | computed view | 2 |
| `common/src/main/java/es/uclm/esi/iso2/common/orders/contracts/IPatientFollowUpReadService.java` | create | read contract | 2 |
| `server/c4-orders/src/main/java/es/uclm/esi/iso2/server/orders/persistence/ISchedulingNeedRepository.java` | change | `findByOrderId` | 3 |
| `server/c4-orders/src/main/java/es/uclm/esi/iso2/server/orders/persistence/InMemorySchedulingNeedRepository.java` | change | `findByOrderId` implementation | 3 |
| `server/c4-orders/src/main/java/es/uclm/esi/iso2/server/orders/service/PatientFollowUpReadService.java` | create | permission, linked patient, filter and view mapping | 3 |
| `common/pom.xml`, `pom.xml`, `server/c4-orders/pom.xml` | change | `common` `1.18.0-SNAPSHOT`; `server-c4-orders` `1.1.2-SNAPSHOT` | 4 |
| `doc/plans/C4-context.md` | change | last update and the line of this patch | 5 |
| `doc/plans/C4-patch-1.1.2.md` | change | status, step hashes and handoff | 1–5 |

No change in `client/c4-orders`, `client/c6-portal`, `server/c6-portal`, `agents/` or `DECISIONS.md`.

## How the pieces fit

```mermaid
flowchart LR
    C6["C6 PatientFollowUpService"] -->|"getOpenFollowUpSchedules(requester)"| S["PatientFollowUpReadService"]
    S -->|"hasPermission(USE_PATIENT_PORTAL) and PATIENT role"| R["IRoleManagementService"]
    S -->|"getLinkedPatientId(requester)"| R
    S -->|"findByPatient(patientId)"| O["IClinicalOrderRepository"]
    S -->|"findByOrderId(orderId)"| N["ISchedulingNeedRepository"]
    S -->|"ORDER_ACCESS_DENIED"| A["IAuditRecorder"]
    S --> V["OpenFollowUpSchedule: FollowUpOrder + open SchedulingNeed list"]
```

## Cases for Adam (handoff, not written here)

- A patient with `USE_PATIENT_PORTAL` and the `PATIENT` role sees only their own follow-up orders.
- A user without the permission, an inactive user, an unknown user and a user without the `PATIENT` role are denied
  and the attempt is registered as `ORDER_ACCESS_DENIED` with `USE_PATIENT_PORTAL`.
- A requester with no linked patient gets the portal validation message and no repository read.
- A patient with no follow-up orders gets an empty list.
- A follow-up order with no open needs is returned with an empty `openNeeds` list.
- A `PENDING` need due today, one due in the future and one overdue are all included.
- A `BOOKED` need due today and one due in the future are included; an overdue `BOOKED` need is excluded.
- A `CANCELLED` need, when #301 adds the status, is excluded at every date.
- The service reads today once from its `Clock`; it does not call C5 or read an appointment.
- A successful read does not write `FOLLOW_UPS_ACCESSED` in C4; C6 owns that audit entry.

## Steps

Tick each step with the hash of its commit (green `mvn -B verify`).

- [x] **1. C4 design sources and previews.** Add the contract, view, service and `findByOrderId` to the C4 PlantUML
  sources; regenerate the C4 server PNG. Build green. Commit. — `7c82c77`
- [x] **2. Common contract and view.** Create `OpenFollowUpSchedule` and `IPatientFollowUpReadService` with Javadoc.
  Build green. Commit. — `40e7152`
- [x] **3. C4 repository and service.** Add `findByOrderId`; implement the permission/role check, linked-patient
  resolution, D73 filter and mapping to `OpenFollowUpSchedule`. Build green. Commit. — `8b8af19`
- [x] **4. Versions.** `common` `1.18.0-SNAPSHOT`; `server-c4-orders` `1.1.2-SNAPSHOT`; update the managed versions
  in the parent pom. Build green. Commit. — `f19f876`; the `-SNAPSHOT` suffix was added in `2769ddb`
- [x] **5. Context, plan status and handoff to Adam.** Update `C4-context.md`, tick the steps and write the handoff.
  Build green. Commit. — `e167f5b`

## Verification

- [x] Every acceptance criterion of #320 is covered by the implementation or by the handoff to Adam.
- [x] `mvn -B verify` is green after every code step (JDK 21, Maven 3.9.9); step 5 only changes documentation.
- [x] No test is edited by Implementation.
- [x] No `Co-Authored-By` line or tool signature in any commit.
- [x] `git diff --check` is clean.

## Status

- **Status:** implemented and documented; tests pending (Adam); local branch, not pushed.
- **In progress:** nothing.
- **Next step:** Adam designs and adds the tests; then push the branch and open the pull request to `develop` only when the member asks (rule 8).
- **Open questions:** none. The C4 owner approves the contract in the pull request (D-036).
- **Last update:** 01/12/2026, Ignacio.
