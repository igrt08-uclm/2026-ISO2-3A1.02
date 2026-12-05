# Plan – UC02 – Client (#285)

| | |
|---|---|
| **Sub-issue** | #285 *UC02 – Client (C8 v1.0.0)* (`Refs #285`) · parent use case #284 · component #283 (C8) |
| **Module** | `client/c8-notifications` (artifactId `client-c8-notifications`), package `es.uclm.esi.iso2.client.notifications.presentation` · new module, version `1.0.0` |
| **Branch** | `feature/UC02-client`, on top of `feature/UC02-server` (PR #382); the pull request is opened when #382 is merged |
| **Design sources** | [C8-design.md](C8-design.md) (`IU_Notifications`, texts), [C8-client-design.puml](../design/C8-client-design.puml), [UC02-server.md](UC02-server.md), [UC05-client.md](UC05-client.md) (style of a read-only list and of the welcome button) |
| **Test design** | [UC02-client-test-design.md](../testing/test-cases/UC02-client-test-design.md), written by Requirements, to be confirmed by Testing. The tests are written from it before the code (rule 17). |

> **Status of this plan: APPROVED by David on 05/12/2026** (question 1). The poms of step 1 were approved by him the same day (rule 9). One step at a time (AGENTS.md).

---

## Decisions already taken (not changed here)

- Screen `IU_Notifications(notificationService, requester, onBack)` with `loadNotifications()`, `showNotifications`, `showEmpty`, `showErrors`, `showAccessDenied` (C8-design.md, Q7).
- Table columns `Date` (`dd/MM/yyyy HH:mm`), `Type` (`Reminder`, `Report available`), `Status` (`Sent`, `Failed`, `Not delivered`), `Message`; read-only, newest first (the server sorts; the client keeps the order).
- Texts: empty `"You have no notifications."`; access denied `"You do not have permission to consult notifications."` (table empty, only `Back` enabled); not linked: the text of the `ValidationException`; unexpected error `"The notifications could not be loaded."`.
- Window title `Radiodiagnostics System - My notifications`; welcome button `My notifications`, only with `USE_PATIENT_PORTAL`.
- The wiring (`showNotifications`) goes in the client `Main` (decision of Javier).

## Versions and structure (need David's "yes", rule 9)

- New module `client/c8-notifications` `1.0.0`: a `<module>` line in `client/pom.xml`, a new `pom.xml` (depends on `common`), and an entry in the root `dependencyManagement`.
- `client-c1-access`: new dependency on `client-c8-notifications` and the next free version after UC03, UC08 and C8 server (they take `1.2.16-SNAPSHOT` in their own pull requests; the number is fixed when this one is opened), because `IU_Welcome` and `Main` change.
- No change of `common` (the contract and the types exist since #382).

## Files

| File | Action | Step |
|---|---|---|
| `client/pom.xml`, `client/c8-notifications/pom.xml`, root `pom.xml`, `client/c1-access/pom.xml` | module and dependency | 1 (after "yes") |
| `client/c8-notifications/.../presentation/IU_Notifications.java` | create | 3 |
| `client/c8-notifications/.../presentation/IU_NotificationsTest.java` | create (from the table) | 2 |
| `client/c1-access/.../IU_Welcome.java` | new constructor with one more `Runnable` (the previous constructor delegates with `null`); `COLUMNS` +1; logout in the last column | 4 |
| `client/c1-access/.../IU_WelcomeNotificationsTest.java` | create (from the table) | 4 |
| `client/c1-access/.../Main.java` | `showNotifications` and the new constructor | 5 |
| `doc/plans/UC02-client.md` | tick each step with the commit | every step |

## Steps

- [x] 1. Module skeleton and poms (`client-c8-notifications 1.0.0`; `client-c1-access` `1.2.17-SNAPSHOT`, the next free after the three pull requests that take `1.2.16`). **Check:** `mvn -B verify` green. *(rule 9: "yes" of David, 05/12/2026)*
- [x] 2. JUnit tests of `IU_Notifications` and of the welcome button, written from the table before the code (rule 17).
- [x] 3. `IU_Notifications`. **Check:** TC02C-01 to 12 green.
- [x] 4. Button `My notifications` in `IU_Welcome` (mnemonic `N`, free in the class). **Check:** TC02C-13 to 16 green; the existing `IU_Welcome*Test` classes compile unchanged.
- [x] 5. Wiring in `Main`. **Check:** the screen opens from the welcome screen; title as above.
- [x] 6. Maintenance: `mvn -B -Pmaintenance verify`, 0 new findings; coverage 80 % lines and 70 % branches (the module and `client-c1-access`).

## Questions for David

1. Do you approve this plan (steps 1-6)? Nothing starts without your "yes".
2. Rule 9: do you approve the new module `client-c8-notifications 1.0.0` and the changes in `client/pom.xml`, the root `pom.xml` and `client/c1-access/pom.xml`?
3. #285 is assigned to Adam and Javier. Do you take it while Javier is not available (as with UC03 client), and who writes the tests (rule 17)?
4. Does `IU_Notifications` load the list when it is opened (in the constructor) or only when `loadNotifications()` is called? The design only lists the method; the table assumes the second and `Main` calls it.

## Status
- **In progress:** nothing
- **Done:** steps 1 to 6; `mvn -B verify` and `mvn -B -Pmaintenance verify` green for the module and `client-c1-access`.
- **Next step:** open the pull request (`Refs #285`) when #382 is merged; then merge `develop` into the branch (versions of `client-c1-access` and `IU_Welcome`).
- **Plan approved by:** David, 05/12/2026
- **Last update:** 2026-12-05
