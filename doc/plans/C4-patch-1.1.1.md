# Plan – Patch of C4 1.1.1 (#248)

| | |
|---|---|
| **Issue** | #248 (patch of C4 *Clinical orders* needed by C6 and C7, agreed in Meeting 9) · assigned to Javier · branch `feature/C4-patch-1.1.1` (from `develop` `2ce27d2`) |
| **Use case** | none: it is a PATCH of C4 (D-014, D-032). It adds no use case and does not change the signatures of `IClinicalOrderService` |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner. `server-c4-orders` `1.1.1`; `common` does not change |
| **Specification** | #248; `doc/plans/C6-design.md` (section *Required D-036 follow-up patches*, row C4; D53); `doc/plans/C7-design.md` |
| **Plan approved by** | Javier Villanueva Crespo, 28/11/2026 (including the yes of rule 9 for the pom of step 2) |

## Decisions already taken
- Agreed in Meeting 9 (22/11/2026) and in #248. Criterion of David: touch as little as possible.
- **`USE_PATIENT_PORTAL` is accepted only in `markSchedulingNeedPending`.** `getPendingSchedulingNeeds`, `markSchedulingNeedBooked` and `getOrder` keep `checkSchedulingPermission` (`ORDER_PROCEDURES` or `MANAGE_APPOINTMENTS`), so a patient cannot read other patients' orders (D53).
- **Tests: Adam writes and adapts them** (as in the patches of C1 and C3; Javier, 28/11/2026). Nobody in this plan writes, edits or deletes a test.
- `USE_PATIENT_PORTAL` is created by the patch of C1 (#244). This patch checks it by its code with `hasPermission`, so it compiles and is tested without that patch.
- The issue says not to start until the pull request of the C1 patch is merged. The work is done locally on the branch; **no pull request is opened before that merge**.

## Questions and answers
- **Q1 – How is it separated?** **A:** a new private method `checkPendingPermission` accepts the two permissions of `checkSchedulingPermission` plus `USE_PATIENT_PORTAL`, and is used only by `markSchedulingNeedPending`. A denial is registered as `ORDER_ACCESS_DENIED` with the resource, as today.
- **Q2 – Javadoc.** **A:** the class Javadoc and the one of the new method name the portal permission (D53).
- **Q3 – Versions (rule 9).** **A:** `server-c4-orders` `1.1.0` → `1.1.1-SNAPSHOT` (`server/c4-orders/pom.xml:15` and the managed version in `pom.xml:49`), as in C3. Not `common`, not the client of C4. Own commit.
- **Q4 – `agents/`.** **A:** not changed here: rule 23. The line of #248 about `agents/` is wrong for that reason; the owner is told in the pull request.
- **Q5 – Tests and build.** **A:** the existing tests are not affected. Full build green with the coverage of D-033 (28/11/2026).

## Files
| File | Action | What | Step |
|---|---|---|---|
| `server/c4-orders/src/main/java/es/uclm/esi/iso2/server/orders/service/ClinicalOrderService.java` | change | `checkPendingPermission` and its use in `markSchedulingNeedPending`; Javadoc (Q1, Q2) | 1 |
| `server/c4-orders/pom.xml`, `pom.xml` | change | version (Q3) | 2 |
| `doc/plans/C4-patch-1.1.1.md` | create | this plan | 3 |

## How the pieces fit
```mermaid
flowchart LR
    M["markSchedulingNeedPending"] -->|"ORDER_PROCEDURES, MANAGE_APPOINTMENTS, USE_PATIENT_PORTAL"| N["checkPendingPermission (new)"]
    P["getPendingSchedulingNeeds, markSchedulingNeedBooked, getOrder"] -->|"ORDER_PROCEDURES, MANAGE_APPOINTMENTS"| C["checkSchedulingPermission (unchanged)"]
    N --> H["IRoleManagementService.hasPermission"]
    C --> H
```

## Steps
- [x] **1. `ClinicalOrderService`: `markSchedulingNeedPending` accepts `USE_PATIENT_PORTAL`** (Q1, Q2). Full build green. — `8e08c2b`
- [x] **2. Version of `server-c4-orders`** (Q3). Full build green. — `cbd9144`
- [x] **3. Hand over to Adam.** This plan and *State for Adam*. No push: Javier pushes and tells Adam.

## State for Adam
State of 28/11/2026, at the end of step 3. The code is in `8e08c2b` and the version in `cbd9144`. The full build with the tests is green (nothing existing is affected) with the coverage of D-033. Nothing has to be adapted: only new cases are needed.
- Note (Q4): `agents/` is not changed here (rule 23); #248 says the opposite.
- Note: the test double of roles of C4 (`FakeRoleManagementService`) has no user with only `USE_PATIENT_PORTAL`; Adam adds one with the cases.

## Cases to cover
Adam designs the table (rule 17); these are the cases that the decisions of this plan define:
- `markSchedulingNeedPending` with a user that has only `USE_PATIENT_PORTAL`: the need goes back to `PENDING`.
- `markSchedulingNeedPending` with an inactive user with `USE_PATIENT_PORTAL`, and with a user without any permission: access denied and `ORDER_ACCESS_DENIED` registered with the resource.
- `getPendingSchedulingNeeds`, `markSchedulingNeedBooked` and `getOrder` with a user that has only `USE_PATIENT_PORTAL`: access denied (they do not accept it).
- `orderDiagnosticProcedure`, `orderFollowUp` and `getOrdersOfPatient` still require `ORDER_PROCEDURES`.

## Status
- In progress: nothing.
- Next step: Javier pushes the branch, tells Adam, and opens the pull request only after the C1 patch (#244) is merged; tell the owner of C4 (approval, D-036) and that the `agents/` line of #248 is wrong (rule 23).
