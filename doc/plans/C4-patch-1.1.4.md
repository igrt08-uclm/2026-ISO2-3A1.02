# Plan – Patch of C4 1.1.4 (#349)

| | |
|---|---|
| **Issue** | #349 (patch of C4 *Clinical orders* needed by UC11, UC16 and, later, UC21) · assigned to David on 04/12/2026 · branch `feature/C4-patch-1.1.4` (from `develop`) |
| **Use case** | none: it is a PATCH of C4 (D-014, D-032). UC08 is not this patch: it takes C4 to `1.2.0` (#72) |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner. `server-c4-orders` `1.1.4`; `common` raises MINOR because a contract is added |
| **Specification** | #349, #288 (UC11), #291 (UC16); `doc/analysis/AN-C9-DECISIONS.md` D98, D99, D103 |
| **Design** | contract proposed by Design (Marcos) in a comment of #349 on 04/12/2026, from `doc/plans/C9-design.md` (PR #361). Owner of C4 to approve (D-036) |
| **Plan approved by** | David, 04/12/2026 |

## Decisions already taken
- Contract of Design (#349, Marcos, 04/12/2026), kept as written:
  - View `OrderWithNeeds(ClinicalOrder order, List<SchedulingNeed> needs)` in `common.orders.domain`, not stored.
  - Read-only interface `IOrderStatisticsReadService` in `common.orders.contracts`, realised in `server-c4-orders`:
    - `List<OrderWithNeeds> getOwnOrdersInPeriod(String requester, LocalDate fromDate, LocalDate toDate,
      String testTypeId)` (UC11): an active user with `CONSULT_OWN_METRICS`; only the orders **of the requester**
      created in `[fromDate, toDate]` (both included), optionally of one test type.
    - `Map<String, ClinicalOrder> getOrdersByNeedIds(String requester, Collection<String> needIds)` (UC16): an active
      user with `GENERATE_REPORTS`; each need id that exists mapped to its order.
    - Both throw `AccessDeniedException` and `ValidationException`.
- `countOrdersInPeriod(requester, fromDate, toDate)` of UC21 (`GENERATE_STATISTICS`) is left by Design to Denis, "in
  this same patch".
- Tests: Adam writes and adapts the tests (D-034, rule 17). Nobody in this plan writes, edits or deletes a test. The
  build with tests can be red until Adam finishes, so the pull request is not opened before.
- The permissions `CONSULT_OWN_METRICS` and `GENERATE_REPORTS` are created by the patch of C1 #346; the tests of this
  patch need it merged first.

## Questions and answers
- **Q1 – `findByRequester`.** The design says the read uses `IClinicalOrderRepository.findByRequester`, but it does
  not exist on `develop` (the repository has `findById`, `findByPatient` and `save`). The design of UC08 (PR #362,
  `doc/plans/C4-design-it9.md`) also adds it, for C4 `1.2.0`. **A (proposed):** this patch adds
  `findByRequester(String requester)` to `IClinicalOrderRepository` and `InMemoryClinicalOrderRepository` (orders whose
  requester equals it, in insertion order, or an empty list), and UC08 reuses it, because this patch comes first.
  The test doubles that implement the interface are adapted by Adam.
- **Q2 – Which class implements it?** **A (proposed):** `ClinicalOrderService` implements both `IClinicalOrderService`
  and `IOrderStatisticsReadService`. It already holds `orders`, `needs`, `roleManagementService` and `auditRecorder`,
  so its constructors do not change. Its class Javadoc is updated.
- **Q3 – Audit.** The design does not say what the reads register. **A (proposed, as in #350 and #351, to be confirmed
  by Design):** a denied attempt is registered as `ORDER_ACCESS_DENIED` on the resource `orders`; a success registers
  nothing, because the caller registers its own event (`OWN_METRICS_CONSULTED`, `OPERATIONAL_REPORT_GENERATED`).
- **Q4 – Validation.** **A (proposed):** the permission is checked first. Missing dates or `toDate` before `fromDate`
  give `ValidationException` ("The period is required." and "The end date cannot be before the start date.", the same
  texts as C5 and C9); `needIds` null gives "The scheduling needs are required". An empty `needIds` gives an empty map.
  A blank `testTypeId` means no filter. A need id that does not exist is left out of the map.
- **Q5 – Order.** **A (micro-decision, AGENTS rule 1):** the orders by creation date and then by order id; the needs of
  an order by due date and then by need id, so that the result is the same every time.
- **Q6 – UC11 reads only the own orders.** `getOwnOrdersInPeriod` uses the requester as the owner; there is no way to
  ask for another physician's orders. This is the guarantee that #288 asks for. (`getOrdersByNeedIds` is for the
  admissions staff, who see every order, as UC13 does.)
- **Q7 – Reads of Denis (UC21).** **Open, for Denis:** the signature of `countOrdersInPeriod`. **A (proposed):** if it
  arrives before the pull request it goes in this patch; if not, in a later one. Adding a method to the interface does
  not break the others.
- **Q8 – Versions (rule 9).** **A (proposed, to be confirmed by the Coordinator):** `server-c4-orders`
  `1.1.3-SNAPSHOT` → `1.1.4-SNAPSHOT`; `common` goes one MINOR over the version on `develop` when this patch is
  merged, so its number depends on the merge order with #346, #350, #351 and the other patches (D-036).
- **Q9 – `agents/`.** **A:** not changed here: rule 23 says `agents/*.md` are updated afterwards in one `docs/` pull
  request.

## Files
| File | Action | What | Step |
|---|---|---|---|
| `common/src/main/java/es/uclm/esi/iso2/common/orders/domain/OrderWithNeeds.java` | create | the view | 1 |
| `common/src/main/java/es/uclm/esi/iso2/common/orders/contracts/IOrderStatisticsReadService.java` | create | the interface with its Javadoc | 1 |
| `server/c4-orders/src/main/java/es/uclm/esi/iso2/server/orders/persistence/IClinicalOrderRepository.java` and `InMemoryClinicalOrderRepository.java` | change | `findByRequester` (Q1) | 2 |
| `server/c4-orders/src/main/java/es/uclm/esi/iso2/server/orders/service/ClinicalOrderService.java` | change | `implements` the interface; the two reads (Q2 to Q6); class Javadoc | 3 |
| `pom.xml`, `server/c4-orders/pom.xml`, `common/pom.xml` | change | versions (Q8) — **needs the yes of rule 9** | 4 |
| `server/c4-orders/src/test/…/ClinicalOrderServiceTest.java`, test doubles | change | **Adam** (rule 17), not this plan | – |

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`, tests aside while Adam adapts them).
- [x] 1. The view and the interface in `common` (`5145e50`).
- [x] 2. `findByRequester` in the repository (`818971b`).
- [x] 3. `ClinicalOrderService`: the two reads (`91bb1c2`).
- [x] 4. Versions of the poms (rule 9, confirmed by the Coordinator on 04/12/2026: server-c4-orders 1.1.4-SNAPSHOT, 1.27.0-SNAPSHOT) (`f84b10b`).
- [x] 5. Hand over to Adam: state, notes for the tests and the cases below (*State for Adam*).
- [ ] 6. Read of Denis (Q7), only if it arrives before the pull request.

## Cases to cover (for Adam's test design)
- `getOwnOrdersInPeriod`: only the orders of the requester (another physician's orders never appear); both end days
  included; one day before and after left out; the filter by test type, blank filter; diagnostic and follow-up orders,
  with their needs in any state; a physician with no orders gives an empty list; only `CONSULT_OWN_METRICS` allowed.
- `getOrdersByNeedIds`: each found need maps to its order; unknown ids are left out; empty list gives an empty map;
  `null` gives `ValidationException`; two needs of the same order give the same order twice; only `GENERATE_REPORTS`
  allowed.
- Denied: `AccessDeniedException` and one `ORDER_ACCESS_DENIED` on `orders`; nothing registered on success.
- Dates missing or reversed; the permission is checked before the dates.
- The order of the results (Q5). The existing cases of `ClinicalOrderService` do not change.

## Extension: reads of UC02 and UC21 (to approve)
Design source: C9 design, PR #368 (`doc/plans/C9-design.md`, UC21), approved by Requirements on 04/12/2026.

- **E-Q1 – What is added?** **A:** `countOrdersInPeriod(requester, fromDate, toDate) : int` in
  `IOrderStatisticsReadService` (the interface of this patch), realized by `ClinicalOrderService`. It needs
  `GENERATE_STATISTICS` (new permission of #346) and counts all the orders by `creationDate`, both dates included.
  A denied attempt is registered as `ORDER_ACCESS_DENIED`; a success registers nothing (C9 registers
  `GLOBAL_STATISTICS_GENERATED`). Period validation as in the other reads of this patch.
- **E-Q2 – Order of merge.** This extension needs #346, as the other reads of this patch. `common` does not change
  beyond the number already planned.

- [x] E1. (`cb1122d`) Method in the interface (`common`).
- [x] E2. (`cb1122d`) `ClinicalOrderService.countOrdersInPeriod` (reuse `checkSpecificPermission` and `checkPeriod`).

**Cases for Adam:** orders of every requester are counted; boundary dates included; none gives 0; a user without
`GENERATE_STATISTICS` (also with `GENERATE_REPORTS` or `CONSULT_OWN_METRICS`) is denied and registered; reversed or
missing period is rejected; the permission is checked before the period.

## Verification
- [ ] Every acceptance criterion of #349 checked: the reads of UC11 (own orders) and UC16 exist and work for the
  permissions of the design; the read of UC21 is either added (Denis) or moved to a later patch; design agreed before
  the code; tests updated (Adam); versions; `agents/components.md` in a later `docs/` pull request (rule 23);
  `mvn -B verify` green; `mvn -B -Pmaintenance clean verify` adds no CPD, PMD or SpotBugs finding (rule 24); pull
  request approved by the owner of C4.

## Status
- **In progress:** nothing.
- **Next step:** the tests are written (see the test design; to be confirmed by Testing, Adam); then `mvn -B verify`, update the branch with `develop` if it is behind, renumber `common`
  if another patch merges before (order: #346, #347, #349, #350, #337, #351) and open the pull request.
- **Open questions:** Design (Marcos): Q3 (audit). Denis: Q7. Coordinator: Q8 (versions and merge order).
- **Last update:** 04/12/2026, David (steps 1, 2, 3 and 5 done)

## State for Adam
- **Date:** 04/12/2026. **Commits:** step 1 `5145e50`, step 2 `818971b`, step 3 `91bb1c2`.
- **Build:** `mvn -B -ntp -Pmaintenance clean verify -pl common,server/c4-orders -am -Djacoco.skip=true`: BUILD
  SUCCESS; `common` 101 and `server/c4-orders` 206 tests, no failures, errors or skipped; 0 CPD, 0 PMD and 0 SpotBugs
  findings in both modules. The new reads have no tests yet.
- **No existing test changes:** `InMemoryClinicalOrderRepository` is the only implementer of
  `IClinicalOrderRepository`, so no test double needs the new method; the constructors of `ClinicalOrderService` do
  not change.
- **Notes for the tests:** the permissions `CONSULT_OWN_METRICS` and `GENERATE_REPORTS` are created by the patch of C1
  #346; the service only compares the code, so a fake `IRoleManagementService` that says yes to it is enough. A denial
  registers `ORDER_ACCESS_DENIED` on `orders`; a success registers nothing (Q3, proposed). The messages are "The
  period is required.", "The end date cannot be before the start date." and "The scheduling needs are required".
  Cases to cover: see *Cases to cover*.
- **Update 04/12/2026 (extension, `cb1122d`):** `countOrdersInPeriod` is in. It needed `IClinicalOrderRepository.findAll()` (new
  method, in memory too), which the plan did not list. `common` 101 and `server/c4-orders` 206 tests pass, 0 findings.
  New cases for Adam in the plan; no existing test changed.
- **Update 04/12/2026 (16:01, WhatsApp, Ignacio):** the Coordinator confirmed the numbers and the order of the patches: `common` one MINOR per patch (#346 1.25.0, #347 1.26.0, #349 1.27.0, #350 1.28.0, #337 1.29.0, #351 1.30.0) and merge order #346, #347, #349, #350, #337, #351. This branch now uses `common` 1.27.0-SNAPSHOT. `develop` merged into the branch.
