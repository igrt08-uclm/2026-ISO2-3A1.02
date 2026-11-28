# Test design · C4 1.1.1 · Portal permission for patient cancellation (#248)

**Designed by Testing (Adam Gouram) following lesson T.04.** The unit under test is the server implementation of the seven operations of `IClinicalOrderService`. D53 permits a portal user to return a booked need to pending. The other six operations retain their existing permission gates. Sources: [#248](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/248), [patch plan, Q1 and Cases to cover](../../plans/C4-patch-1.1.1.md), [C6 design, Required D-036 follow-up patches](../../plans/C6-design.md), [UC06 Q7, Q12–Q14](../../plans/UC06-server.md) and [UC07 Q6](../../plans/UC07-server.md).

## 1. Parameters and testing values

| Parameter | Equivalence classes and representatives | Limit Val. | Conjeture (error guessing) |
|---|---|---|---|
| Requester and permissions assigned in the C1 fake | Active `mgarcia` (ORDER_PROCEDURES only), `lmartin` (MANAGE_APPOINTMENTS only), `portalActive` (USE_PATIENT_PORTAL only), `jfernandez` (none). Inactive `portalInactive` has the same assigned grant as `portalActive`. Add the two portal accounts as test fixtures. | Zero or one relevant grant isolates each alternative. | Checking assigned grants without account activity would admit the inactive patient. |
| Operation | Return to pending, list pending, book, fetch order, list patient's orders, create diagnostic order, create follow-up order | All seven contract operations | A shared scheduling check could accidentally expose orders or allow a booking. |
| Existing order and scheduling need | One diagnostic order for P-0001 and its need, initially BOOKED or PENDING as specified below | One existing target for each read or transition | A missing ID or an invalid transition could hide an incorrect grant. |
| Creation request | Valid diagnostic order (P-0001, TT-01, URGENT) or valid follow-up (P-0001, TT-02, six months), using the respective suite's `validOrder()` | No numeric boundary changes in this patch | Invalid clinical data could mask an authorization defect. |

## 2. Combination of the values

Use a fresh service, repositories, recording audit double and fixed clock (2026-11-23) per case. For **P**, create the valid diagnostic order as `mgarcia`, yielding ORD-0001 and NEED-0001 (due 2026-11-23, PENDING). For **B**, also book NEED-0001 as `lmartin`. For **E**, leave both repositories empty. P and B each start the act with exactly one audit entry, `(mgarcia, ORDER_CREATED, ORDER:ORD-0001)`. E starts with an empty audit log.

Use B for all five pending-transition cases to vary only authorization. Use P for the other scheduling operations and patient-history read so that the target exists, booking could succeed, and both list reads have a record to disclose. Use E for the two creations. In each case, invoke the service once after setup and inspect the repositories and recorded audit directly.

## 3. Decision, condition/decision and MC/DC coverage

For returning a need to PENDING, let O, M and P denote effective grants for ORDER_PROCEDURES, MANAGE_APPOINTMENTS and USE_PATIENT_PORTAL. Grant access when O or M or P is true. These are logical grant values, independent of short-circuit evaluation. Account inactivity makes all three effective grants false under C1's `hasPermission` contract.

| TC06S | O | M | P | Grant access |
|---|---|---|---|---|
| 56 | T | F | F | T |
| 57 | F | T | F | T |
| 58 | F | F | T | T |
| 59 | F | F | F | F |
| 60 (inactive) | F | F | F | F |

Cases 56–59 cover both decision outcomes and both values of each condition. For MC/DC, 56/59 isolates O, 57/59 isolates M and 58/59 isolates P. Cases 58/60 exercise the effect of account activity with identical assigned grants. The remaining cases exercise the denial outcome of each unchanged operation for a portal-only requester. Existing UC06/UC07 suites cover their ordinary grants. The implementation delta at `8e08c2b` locates the changed decision in `checkPendingPermission`. The expected outcomes come from the approved plans above.

## 4. Cases, outputs and postconditions

**Granted** means normal void return with exactly the setup audit log. The sole need becomes PENDING, retaining its need ID, order ID and due date, and the order remains intact. **Denied(resource)** means `AccessDeniedException` with `getRequester()` equal to the acting username. The complete audit list must equal the setup list followed by exactly one entry `(acting username, ORDER_ACCESS_DENIED, resource)`. The repositories retain the stated fixture, including need status, and a denied read returns no data. For a denied creation the repositories remain empty and C2 and C3 receive no calls. Each row identifies one JUnit method. TC06S rows belong to `ClinicalOrderServiceTest` and TC07S to `OrderFollowUpTest`.

| ID | Fixture and requester | Call after setup | Expected output and postcondition | Test method |
|---|---|---|---|---|
| TC06S-56 | B, mgarcia | markSchedulingNeedPending(requester, NEED-0001) | Granted | `orderPermissionAloneReturnsBookedNeedToPending` |
| TC06S-57 | B, lmartin | markSchedulingNeedPending(requester, NEED-0001) | Granted | `appointmentPermissionAloneReturnsBookedNeedToPending` |
| TC06S-58 | B, portalActive | markSchedulingNeedPending(requester, NEED-0001) | Granted | `portalPermissionAloneReturnsBookedNeedToPending` |
| TC06S-59 | B, jfernandez | markSchedulingNeedPending(requester, NEED-0001) | Denied(SCHEDULING_NEED:NEED-0001), still BOOKED | `noPermissionCannotReturnBookedNeedToPending` |
| TC06S-60 | B, portalInactive | markSchedulingNeedPending(requester, NEED-0001) | Denied(SCHEDULING_NEED:NEED-0001), still BOOKED | `inactivePortalUserCannotReturnBookedNeedToPending` |
| TC06S-61 | P, portalActive | getPendingSchedulingNeeds(requester) | Denied(orders), still PENDING | `portalUserCannotListPendingNeeds` |
| TC06S-62 | P, portalActive | markSchedulingNeedBooked(requester, NEED-0001) | Denied(SCHEDULING_NEED:NEED-0001), still PENDING | `portalUserCannotBookPendingNeed` |
| TC06S-63 | P, portalActive | getOrder(requester, ORD-0001) | Denied(ORDER:ORD-0001), P retained | `portalUserCannotReadOrder` |
| TC06S-64 | P, portalActive | getOrdersOfPatient(requester, P-0001) | Denied(orders), P retained | `portalUserCannotReadPatientOrders` |
| TC06S-65 | E, portalActive | orderDiagnosticProcedure(requester, validOrder()) | Denied(orders), E retained | `portalUserCannotCreateDiagnosticOrder` |
| TC07S-37 | E, portalActive | orderFollowUp(requester, validOrder()) | Denied(orders), E retained | `portalUserCannotCreateFollowUpOrder` |

## 5. Not defined and changed expected values

The patch introduces a new authorized class for the pending transition. It requires no change to an existing expected value or account fixture. The previous IDs end at TC06S-55 and TC07S-36. [UC06 design](UC06-server-test-design.md) and [UC07 design](UC07-server-test-design.md).

The common interface Javadoc for `markSchedulingNeedPending` still lists the two older grants. The approved patch explicitly leaves `common` untouched and D53 governs the portal result in TC06S-58. Appointment ownership and manageability are checked in the cancellation flow outside this C4 unit. No authorization exception message text or internal permission-query order is specified for assertion. [Patch plan](../../plans/C4-patch-1.1.1.md) and [C6 design, UC01](../../plans/C6-design.md).
