# Test design · C4 1.1.4 · Read of orders for metrics and reports (#349)

Written by Requirements (David) at the request of the team, from the plan and the contract and not from the code, following lesson T.04 and rule 17 (the tests are written from this table; the implementer does not change them). To be confirmed by Testing (Adam Gouram). Sources: [#349](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/349), [plan of C4 1.1.4](../../plans/C4-patch-1.1.4.md) (decisions Q1–Q8, extension E-Q1, cases to cover, state for Adam), and [test design of C4 1.1.3](C4-patch-1.1.3-test-design.md) (format).

## 1. Parameters and equivalence classes

| Parameter | Classes and representatives | Limit values | Error guessing |
|---|---|---|---|
| `requester` (every read) | Active with the right permission (`metrics`, `reports`, `statistics`); active with only `ORDER_PROCEDURES` (`mgarcia`); inactive with `CONSULT_OWN_METRICS` (`metricsInactive`); unknown (`nobody`) | inactive account | Using `CONSULT_OWN_METRICS` for the report read, or `GENERATE_REPORTS` for the statistics, would wrongly allow it. |
| `fromDate`, `toDate` | Period inside; orders one day before and one day after; `null`; `toDate` before `fromDate` | creation date on `fromDate` and on `toDate` | Permission must be checked before the dates. |
| `testTypeId` (`getOwnOrdersInPeriod`) | No filter (`null`, `""`, `"   "`); one test type; another test type | blank value | Blank must mean "no filter", not "no results". |
| Orders of the requester | Own diagnostic order; own follow-up order; order of another physician in the same period | none | Another physician's order must never appear. |
| Needs of an order | none; `PENDING`, `BOOKED`, `CANCELLED`; two needs with the same due date | due dates out of order | Result must be sorted by due date, then need id. |
| `needIds` (`getOrdersByNeedIds`) | Known ids; unknown id; empty list; `null`; two ids of the same order | `null`, empty | Unknown ids must be left out, not throw. |

## 2. Cases

Each ID is one JUnit 6 method. Its `@DisplayName` starts with the ID.

| ID | Class · Method | Inputs and preconditions | Expected output and postconditions (source) |
|---|---|---|---|
| TC-C4P4-01 | `OrderStatisticsReadServiceTest` · `deniesOwnOrdersWithoutConsultOwnMetrics` | Audit cleared; `mgarcia` (only `ORDER_PROCEDURES`) calls `getOwnOrdersInPeriod`. | Throws `AccessDeniedException` with requester `mgarcia`; audit is `[(mgarcia, ORDER_ACCESS_DENIED, orders)]` (plan Q3). |
| TC-C4P4-02 | `OrderStatisticsReadServiceTest` · `deniesOwnOrdersForInactiveUser` | Audit cleared; inactive `metricsInactive` (with `CONSULT_OWN_METRICS`) calls `getOwnOrdersInPeriod`. | Throws `AccessDeniedException`; audit has one `ORDER_ACCESS_DENIED` on `orders`. |
| TC-C4P4-03 | `OrderStatisticsReadServiceTest` · `deniesNeedOrdersWithoutGenerateReports` | Audit cleared; `metrics` (only `CONSULT_OWN_METRICS`) calls `getOrdersByNeedIds` with one valid need. | Throws `AccessDeniedException`; audit has one `ORDER_ACCESS_DENIED` on `orders`. |
| TC-C4P4-04 | `OrderStatisticsReadServiceTest` · `deniesCountWithoutGenerateStatistics` | Audit cleared; `reports` (only `GENERATE_REPORTS`) calls `countOrdersInPeriod`. | Throws `AccessDeniedException`; audit has one `ORDER_ACCESS_DENIED` on `orders`. |
| TC-C4P4-05 | `OrderStatisticsReadServiceTest` · `checksPermissionBeforeThePeriod` | Audit cleared; `mgarcia` calls `getOwnOrdersInPeriod` with `null` dates. | Throws `AccessDeniedException` (not `ValidationException`); one audit entry. |
| TC-C4P4-06 | `OrderStatisticsReadServiceTest` · `ownOrdersReadSucceedsWithoutAudit` | `metrics` has one order in the period; audit cleared. | Returns the order; audit is empty (plan Q3). |
| TC-C4P4-07 | `OrderStatisticsReadServiceTest` · `needOrdersReadSucceedsWithoutAudit` | `reports` calls `getOrdersByNeedIds` with a known need; audit cleared. | Returns the map; audit is empty. |
| TC-C4P4-08 | `OrderStatisticsReadServiceTest` · `countSucceedsWithoutAudit` | `statistics` calls `countOrdersInPeriod`; audit cleared. | Returns the count; audit is empty. |
| TC-C4P4-09 | `OrderStatisticsReadServiceTest` · `ownOrdersOnlyOfTheRequester` | `ORD-0001` by `metrics` and `ORD-0002` by `mgarcia`, same date. | `metrics` gets only `ORD-0001`; `mgarcia`'s order never appears (Q6). |
| TC-C4P4-10 | `OrderStatisticsReadServiceTest` · `ownOrdersIncludeBothEndDaysOnly` | `metrics` has orders on `from - 1`, `from`, `to`, `to + 1`. | Returns the orders on `from` and `to` only (Q4). |
| TC-C4P4-11 | `OrderStatisticsReadServiceTest` · `ownOrdersFilterByTestTypeOrNoFilter` | `metrics` has `TT-01` and `TT-02` orders. Calls with `TT-02`, and with `null`, `""` and `"   "`. | `TT-02` gives one order; each blank value gives both orders (Q4). |
| TC-C4P4-12 | `OrderStatisticsReadServiceTest` · `physicianWithoutOrdersGetsEmptyList` | `metrics` has no orders. | Returns `[]`. |
| TC-C4P4-13 | `OrderStatisticsReadServiceTest` · `ownOrdersKeepDiagnosticAndFollowUpWithNeedsInAnyState` | `metrics` has a diagnostic order with a `PENDING` need and a follow-up order with `BOOKED` and `CANCELLED` needs. | Both orders are returned; each has all its needs in any state (plan cases). |
| TC-C4P4-14 | `OrderStatisticsReadServiceTest` · `ordersSortedByDateThenIdAndNeedsByDueDateThenId` | Two orders with the same date (`ORD-0002`, `ORD-0001`) and one earlier date (`ORD-0003`); needs with due dates out of order. | Order `ORD-0003`, `ORD-0001`, `ORD-0002`; needs sorted by due date, then by need id (Q5). |
| TC-C4P4-15 | `OrderStatisticsReadServiceTest` · `missingDatesAreRejected` | `metrics` calls `getOwnOrdersInPeriod` with `null` from, then `null` to. | Both throw `ValidationException` with `["The period is required."]`. |
| TC-C4P4-16 | `OrderStatisticsReadServiceTest` · `endDateBeforeStartDateIsRejected` | `reports` calls `countOrdersInPeriod` and `metrics` calls `getOwnOrdersInPeriod` with `to` before `from`. | Both throw `ValidationException` with `["The end date cannot be before the start date."]`. |
| TC-C4P4-17 | `OrderStatisticsReadServiceTest` · `needIdsMapToTheirOrderAndUnknownAreLeftOut` | `ORD-0001` has `NEED-0001`; call with `NEED-0001` and `NEED-9999`. | Map is `{NEED-0001 → ORD-0001}`; no exception. |
| TC-C4P4-18 | `OrderStatisticsReadServiceTest` · `emptyNeedIdsGiveEmptyMap` | `reports` calls `getOrdersByNeedIds` with an empty list. | Returns an empty map. |
| TC-C4P4-19 | `OrderStatisticsReadServiceTest` · `nullNeedIdsAreRejected` | `reports` calls `getOrdersByNeedIds` with `null`. | Throws `ValidationException` with `["The scheduling needs are required"]`. |
| TC-C4P4-20 | `OrderStatisticsReadServiceTest` · `twoNeedsOfTheSameOrderGiveTheOrderTwice` | `ORD-0001` has `NEED-0001` and `NEED-0002`. | Map has two keys, both pointing to `ORD-0001`. |
| TC-C4P4-21 | `OrderStatisticsReadServiceTest` · `countIncludesEveryRequesterAndBothEndDays` | Orders by `mgarcia` and `metrics`, on `from - 1`, `from`, `to`, `to + 1`. | Count is 3 (the two on the edges and the one inside). |
| TC-C4P4-22 | `OrderStatisticsReadServiceTest` · `countIsZeroWhenNoOrdersInPeriod` | No orders in the period. | Returns `0`. |
| TC-C4P4-25 | `OrderStatisticsReadServiceTest` · `needWhoseOrderDoesNotExistIsLeftOut` | `NEED-0003` points to `ORD-GHOST`, which is not saved; call with `NEED-0003`. | Empty map; no exception. |
| TC-C4P4-26 | `OrderStatisticsReadServiceTest` · `unknownUserIsDenied` | Requester `nobody`, who is not an account. | `AccessDeniedException`; one `ORDER_ACCESS_DENIED` registered. |
| TC-C4P4-23 | `InMemoryClinicalOrderRepositoryTest` · `findByRequesterReturnsOnlyThatRequesterInOrder` | Saves `ORD-0001` (`mgarcia`), `ORD-0002` (`metrics`), `ORD-0003` (`mgarcia`). | `findByRequester("mgarcia")` returns `[ORD-0001, ORD-0003]`; unknown requester returns `[]`. |
| TC-C4P4-24 | `InMemoryClinicalOrderRepositoryTest` · `findAllReturnsEveryOrder` | Saves two orders of two requesters; empty repository too. | `findAll()` returns both; empty repository returns `[]`. |

## 3. Decision coverage of the new code

| Decision | Outcomes covered |
|---|---|
| `checkSpecificPermission`: `!hasPermission(requester, permission)` | true → TC-C4P4-01 to 05; false → TC-C4P4-06 to 08. |
| `checkPeriod`: `from == null \|\| to == null`, then `to.isBefore(from)` | (T) → TC-C4P4-15; (F, T) → TC-C4P4-16; (F, F) → TC-C4P4-06, 10, 22. |
| `blank(testTypeId) \|\| equals` filter | blank → TC-C4P4-11 (three blank values); equal → TC-C4P4-11; different → TC-C4P4-09, 11. |
| `needIds == null` | true → TC-C4P4-19; false → TC-C4P4-17, 18, 20. |
| `found` lookup: `need == null`, `order == null` | need missing → TC-C4P4-17; order missing → TC-C4P4-25; both present → TC-C4P4-17, 20. |

## 4. Notes

- The fake `FakeRoleManagementService` gets four users: `metrics` (CONSULT_OWN_METRICS), `metricsInactive` (same, inactive), `reports` (GENERATE_REPORTS), `statistics` (GENERATE_STATISTICS). No existing user changes.
- Orders are seeded straight into the in-memory repositories, so these tests do not depend on the order creation code.
- The cases of the existing `ClinicalOrderServiceTest` do not change.
