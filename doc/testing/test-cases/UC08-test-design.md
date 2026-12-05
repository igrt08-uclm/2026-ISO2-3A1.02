# Test design · UC08 – Track own orders and execution schedules (C4 server and client)

Table of cases for `OrderTrackingService` (`server/c4-orders`) and `IU_TrackOrders` (`client/c4-orders`). Written by Requirements from `doc/plans/UC08.md` and #72; the JUnit tests are written by Testing (rule 17). Fakes: C1 roles/permissions, C2 audit and `getTestType`, `IAppointmentReadService` (#350), `IExecutionStatusReadService` (#351), `IAppointmentService.getFreeSlots`, order repository (`findByRequester`, #349). Clock fixed.

**Fixtures:** physician `doc1` with `ORDER_PROCEDURES`; physician `doc2` with orders of their own. Orders of `doc1`: O1 (created 2026-12-01, need PENDING), O2 (2026-11-20, need BOOKED, active appointment), O3 (2026-11-10, appointment EXECUTED, report VALIDATED), O4 (2026-11-05, appointment EXECUTED, report DRAFT or none), O5 (2026-10-20, need cancelled, discharged patient, D-024).

## Parameters and values
| Method | Parameter or state | Classes | Boundaries / error guessing |
|---|---|---|---|
| both | requester | with `ORDER_PROCEDURES`; without; `null`/blank | blank `""` |
| `getOwnOrders` | orders of the requester | none; several | 0, 1, 5 rows; same creation date |
| `getOwnOrders` | status of each order | `PENDING_SCHEDULING`; `BOOKED` (with / without active appointment); `EXECUTED` (report none/DRAFT); `REPORT_VALIDATED`; `CANCELLED` | booked need whose appointment was cancelled; orders of another physician |
| `getExecutionSchedules` | `orderId` | own; `null`/blank; missing; foreign | `""`, `"   "`; id of `doc2` |
| `getExecutionSchedules` | test type of the order | active; deactivated | free slots: none, 1, several |
| `getExecutionSchedules` | window | today to today + 30 days | slot on day 0, day 30, day 31 |

## Server cases
| ID | Method | Input / precondition | Expected result |
|---|---|---|---|
| TC08S-01 | `getOwnOrders` | `doc1` with O1–O5 | only the 5 orders of `doc1`, newest first (O1 first) |
| TC08S-02 | `getOwnOrders` | `doc1` without orders | empty list; audit `OWN_ORDERS_ACCESSED` still recorded |
| TC08S-03 | `getOwnOrders` | orders of `doc2` exist | never returned to `doc1` |
| TC08S-04 | `getOwnOrders` | O1 (need PENDING) | status `PENDING_SCHEDULING` |
| TC08S-05 | `getOwnOrders` | O2 (BOOKED with active appointment) | status `BOOKED` |
| TC08S-06 | `getOwnOrders` | need BOOKED but no active appointment | status `PENDING_SCHEDULING` |
| TC08S-07 | `getOwnOrders` | appointment EXECUTED, report DRAFT or none | status `EXECUTED` |
| TC08S-08 | `getOwnOrders` | appointment EXECUTED, report VALIDATED (O3) | status `REPORT_VALIDATED` |
| TC08S-09 | `getOwnOrders` | O5 cancelled | status `CANCELLED` |
| TC08S-10 | `getOwnOrders` | `doc1` without `ORDER_PROCEDURES` | access denied; audit `ORDER_ACCESS_DENIED`; no repository read |
| TC08S-11 | `getOwnOrders` | `null` and blank requester | access denied (the permission check comes before the validation); audit `ORDER_ACCESS_DENIED` |
| TC08S-12 | `getOwnOrders` | success | audit `OWN_ORDERS_ACCESSED` once with target `USER:<requester>`; the entry does not hold clinical text |
| TC08S-13 | `getExecutionSchedules` | own order O1, 3 free slots | the 3 slots; call to `getFreeSlots` with `testTypeId` of O1, from today to today + 30 days |
| TC08S-14 | `getExecutionSchedules` | own order, no free slots | empty list; audit `EXECUTION_SCHEDULES_ACCESSED` |
| TC08S-15 | `getExecutionSchedules` | `null`, blank, missing `orderId` | "Order not found." |
| TC08S-16 | `getExecutionSchedules` | order of `doc2` | "Order not found." (same text as TC08S-15) |
| TC08S-17 | `getExecutionSchedules` | deactivated test type | the message of the deactivated type; no slots |
| TC08S-18 | `getExecutionSchedules` | user without `ORDER_PROCEDURES` | access denied; audit `ORDER_ACCESS_DENIED`; no call to C5 |
| TC08S-19 | `getExecutionSchedules` | success | audit `EXECUTION_SCHEDULES_ACCESSED` with target `ORDER:<orderId>` |
| TC08S-20 | `getExecutionSchedules` | C5 denies the free slots read | access denied is not shown as an empty list |
| TC08S-21 | `getOwnOrders` | two entries with the same creation date and different due dates | the nearest due date first (the design sorts by creation date descending, then due date ascending; review of #380) |

## Client cases (`IU_TrackOrders`, headless Swing)
| ID | Action | Precondition / input | Expected result |
|---|---|---|---|
| TC08C-01 | load | 5 orders | table with the 5 rows and the status text of each |
| TC08C-02 | load | no orders | "You have no clinical orders." |
| TC08C-03 | load | access denied | "You do not have permission to track orders."; table and slots empty |
| TC08C-04 | load | unexpected error | "The orders could not be loaded." |
| TC08C-05 | select | order with free slots | slots shown for that order |
| TC08C-06 | select | order without free slots | "No free execution slots are available in the next 30 days." |
| TC08C-07 | select | access denied while loading slots | "You do not have permission to track orders." |
| TC08C-08 | select | error while loading slots | "The execution schedules could not be loaded."; order list kept |
| TC08C-09 | select | another order after one with slots | slots of the first order are cleared |
| TC08C-10 | refresh | button pressed | orders reloaded from the service; selection and slots cleared |
| TC08C-11 | read only | screen | no control to book, move, cancel or edit (D-039) |
| TC08C-12 | back | button pressed | `onBack` called once |
| TC08C-14 | message | after "No free execution slots..." another order is selected, or Refresh is pressed | the old message is cleared (review of #380) |
| TC08C-15 | load | access denied | the two tables and Refresh are disabled; Back stays enabled |
| TC08C-16 | titles | screen | the tables are titled "Own orders" and "Available execution schedules \u2013 next 30 days" |
| TC08C-17 | columns | screen | each column of the two tables has room for its text and the viewport is as wide as the columns, so no name, state or date is cut (defect of E-27) |
| TC08C-13 | welcome | physician with `ORDER_PROCEDURES` | button *My Orders & Schedules* (mnemonic E) opens the screen; absent without the permission or with a `null` callback |

## Not covered here
The wiring in `Main` (a plain composition, not unit-testable) and the internals of #349, #350 and #351 (their own test designs).
