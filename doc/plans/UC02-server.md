# Plan – UC02 – Server (#286)

| | |
|---|---|
| **Sub-issue** | #286 *UC02 – Server (C8 v1.0.0)* (`Refs #286`) · parent use case #284 · component #283 (C8) |
| **Module** | `server/c8-notifications` (artifactId `server-c8-notifications`), package `es.uclm.esi.iso2.server.notifications.{service,integration,persistence}` · new module, version `1.0.0` |
| **Branch** | `feature/UC02-server` (rule 7: created on GitHub by a member from #286; not created by the agent) |
| **Design sources** | [C8-design.md](C8-design.md) (rules, texts, Q1–Q7), [C8-context.md](C8-context.md), [C8-server-design.puml](../design/C8-server-design.puml), [C8-common.puml](../design/common/C8-common.puml), [AN-C8-DECISIONS.md](../analysis/AN-C8-DECISIONS.md) D88–D95, [UC02-notifications-sequence.puml](../analysis/UC02-notifications-sequence.puml) |
| **Test design** | [UC02-server-test-design.md](../testing/test-cases/UC02-server-test-design.md) (TC02S-01 to 60), written by Requirements, to be confirmed by Testing. The JUnit tests were written from it before the code (rule 17). |

> **Status of this plan: APPROVED by David on 04/12/2026** (in the chat, with the answers below). Steps start one at a time (AGENTS.md, step 4).

---

## Questions and answers (Step 2)

Answers already fixed by the design (C8-design.md, Q1–Q7). They are not changed here.

- **Public contract:** `INotificationService.getMyNotifications(requester)`. `checkNotifications()` is public only on `NotificationService` and is called by the timer (D89, D93).
- **`Notification`:** one entity; `type` REMINDER / REPORT_AVAILABLE; `status` SENT / FAILED / NOT_DELIVERED; `channel` EMAIL / SMS / null. A failed attempt is updated in place (same id), so there is at most one notification per appointment or report (D90, D91).
- **Timer:** `NotificationTimer` runs `checkNotifications()` every hour with a `ScheduledExecutorService`, first run at start. Interval and window (24 h) are constants, not C2 parameters (D89).
- **Messaging:** `IMessagingGateway.send(channel, address, text) : boolean`; `MessagingGatewaySimulator` never sends a real message (D-016), `setAvailable(boolean)` for tests (D92).
- **Timer reads (D93, D94):** internal readers, no `requester`, no permission check. Wired only into `NotificationService` in `Main`; never given to the client.
- **Linked patient:** `IRoleManagementService.getLinkedPatientId(requester)`, as C6 (AN-C6 D48). It already exists in `develop` as a default method.
- **Audit:** `IAuditRecorder` (exists in `develop`). Timer records with user `system`.

---

## D-036 patches this module reads

Contracts are taken from the patch branches. None is merged in `develop` yet. Checked with `git show origin/feature/<branch>:...`; nothing was merged.

| Patch | Issue · PR | Branch | Contract used by C8 | Source file in the branch |
|---|---|---|---|---|
| C2 1.1.6 | #347 · PR 372 | `feature/C2-patch-1.1.6` | `ITestTypeReader.getTestTypeForNotifications(testTypeId) : TestType` | `common/.../configuration/contracts/ITestTypeReader.java` |
| C3 1.1.1 | #348 · PR 377 | `feature/C3-patch-1.1.1` | `IPatientContactReader.getPatientContact(patientId) : PatientContact` (`PatientContact` in `common/.../patients/domain`) | `common/.../patients/contracts/IPatientContactReader.java` |
| C5 1.2.3 | #350 · PR 374 | `feature/C5-patch-1.2.3` | `IReminderAppointmentReader.findAppointmentsStartingBetween(from, to) : List<Appointment>` | `common/.../appointments/contracts/IReminderAppointmentReader.java` |
| C7 1.1.2 | #351 · PR 376 | `feature/C7-patch-1.1.2` | `IReportNoticeReader.findValidatedReports() : List<ValidatedReportRef>` (`ValidatedReportRef` in `common/.../reports/domain`) | `common/.../reports/contracts/IReportNoticeReader.java` |

Other patches in the list, and whether C8 needs them (open question 2 and 3):

| Patch | Issue · PR | Why it is listed | C8 needs it? |
|---|---|---|---|
| C1 1.2.6 | #346 · PR 371 | permissions and audit statistics read "for C8 and C9" | Unclear. C8 uses `getLinkedPatientId` and `IAuditRecorder`, both already in `develop`. |
| C7 1.1.1 | #337 · PR 375 | patient read of validated reports | Unclear. It overlaps with #351 (both touch `DiagnosticReportService` and `common/pom.xml`). |
| C4 1.1.4 | #349 · PR 373 | order statistics "for C9" | No. C8 does not read C4. Only the merge order matters (see below). |

---

## Versions and structure (need David's "yes", rule 9)

- New module `server/c8-notifications`, version `1.0.0`. Needs: a new `<module>` line in `server/pom.xml`, a new `pom.xml` in the module, and the product `0.9.0` (AGENTS.md, rule 9). **The agent does not change these files without a "yes".**
- `common`: the new C8 types (`Notification`, the three enums, `INotificationService`) are in `common`. The patches already change `common/pom.xml` (C2, C3, C5, C7). Whether C8 needs its own `common` version bump is open question 7. **Not changed here.**

---

## Classes and packages

**common** (`es.uclm.esi.iso2.common.notifications.{domain,contracts}`), after the "yes":
- `Notification` (entity), `NotificationType`, `NotificationStatus`, `NotificationChannel`
- `INotificationService`

**server/c8-notifications** (`es.uclm.esi.iso2.server.notifications`):
- `service/NotificationService` (control; implements `INotificationService`; constructor takes the repository, the gateway, the four internal readers, `IRoleManagementService`, `IAuditRecorder`, `Clock`)
- `service/NotificationTimer` (control; `start()`, `stop()`; `ScheduledExecutorService`, every 1 h)
- `integration/IMessagingGateway`, `integration/MessagingGatewaySimulator` (boundary)
- `persistence/INotificationRepository`, `persistence/InMemoryNotificationRepository` (`Map`, D-030)

**Wiring:** `Main` (location to confirm, open question 8) builds the four D-036 readers and passes them to `NotificationService` only. `NotificationTimer` starts when the server starts and stops on exit.

---

## How the C8 timer is built (D93)

1. The timer calls `NotificationService.checkNotifications()`. It has no requester.
2. It uses the internal readers directly. They have no permission check and no audit of their own. The timer records what it sends (`NOTIFICATION_SENT`, `NOTIFICATION_FAILED`, `NOTIFICATION_NOT_DELIVERED`, user `system`).
3. The readers are wired **only** into `NotificationService` in `Main`. No client, and no other service, gets them.
4. Time comes from an injected `Clock`, so tests do not depend on the real time.

---

## Files

| File | Action | Step |
|---|---|---|
| `server/pom.xml` | add `<module>c8-notifications</module>` | 1 (after "yes") |
| `server/c8-notifications/pom.xml` | create | 1 |
| `common/.../notifications/**` | create (types and `INotificationService`) | 2 (after "yes" and stacking, see below) |
| `server/c8-notifications/.../persistence/*` | create | 3 |
| `server/c8-notifications/.../integration/*` | create | 4 |
| `server/c8-notifications/.../service/NotificationService.java` | create | 5–8 |
| `server/c8-notifications/.../service/NotificationTimer.java` | create | 9 |
| `Main` of the **client** (decision of Javier: no server `Main`) | wiring only | 10 |
| `doc/plans/UC02-server.md` | update lines of each step (tick + commit hash) | every step |

---

## Steps

Each step ends with `mvn -B verify` green (rule 5). The test cases of each step come from the Testing table (rule 17). Until that table exists, the step is not started.

- [x] 1. Module skeleton: `server/c8-notifications` with an empty test. **Check:** `mvn -B verify` green for the module. *(needs "yes" on rule 9 files)*
- [x] 2. Common types and `INotificationService`. **Check:** `mvn -B verify` green for `common`; Javadoc in English on every public type.
- [x] 3. `INotificationRepository` and `InMemoryNotificationRepository` (`save`, `findById`, `findReminderOf`, `findReportNoticeOf`, `findByPatient`, `findAll`). **Check:** repository test table green.
- [x] 4. `IMessagingGateway` and `MessagingGatewaySimulator` (`send` returns `true` by default; `setAvailable(false)` returns `false`). **Check:** simulator test table green.
- [x] 5. Notification texts (reminder with and without preparation; report notice). **Check:** exact texts from C8-design.md, tested as strings.
- [x] 6. `checkNotifications()`, reminder path: window of 24 h, skip existing `SENT`/`NOT_DELIVERED`, skip unknown or inactive patient, channel e-mail then SMS, `NOT_DELIVERED`, `FAILED` retried. **Check:** reminder test table green, audit events checked.
- [x] 7. `checkNotifications()`, report-notice path (same rules; one failing item never stops the check). **Check:** report test table green.
- [x] 8. `getMyNotifications(requester)`: `USE_PATIENT_PORTAL` check, `ACCESS_DENIED` audit, linked patient, newest first, `NOTIFICATIONS_ACCESSED` audit, empty list. **Check:** access test table green.
- [x] 9. `NotificationTimer`: start, hourly run, stop. **Check:** test with a short interval or a fake scheduler; no real one-hour wait.
- [x] 10. Wiring in the **client** `Main` (decision of Javier, 05/12/2026: `architecture.md` says only the client `Main` creates the server services; no server `Main`). The readers go only into `NotificationService`. **Check:** the server starts; the timer is started and stopped.
- [ ] 11. Maintenance check on the changed modules: `mvn -B -Pmaintenance clean verify`; no new CPD, PMD or SpotBugs findings (AGENTS.md, rule 24). Coverage ≥ 80 % lines, ≥ 70 % branches (D-033).
- [ ] 12. Stacking clean-up after the patches are merged (see below). **Check:** the module builds on `develop` with no local patch commits left.

---

## Merge order and local stacking

Patches that must be merged **before** C8 server can be merged, in this order: #346, #347, #350, #337 (only if open question 3 says yes), #351, #348. #349 is for C9 and is not needed by C8 (open question 4).

Until they are merged, the work stacks in the local branch `feature/UC02-server` on top of the patch branches, in the same order. Each agent uses its own worktree (rule 15). Patch files that conflict with each other:
- `common/pom.xml`, root `pom.xml` and the `server/c*/pom.xml` version lines: all patches change them.
- `DiagnosticReportService.java`: #337 and #351 both change it.

After the patches are merged, `feature/UC02-server` is updated with a merge of `develop`, not a rebase (rule 10: no rebase of a pushed branch).

---

## Verification

- [ ] Every test case of the Testing table of each step is one JUnit 6 method, `@DisplayName` in English (rule 17).
- [ ] `mvn -B verify` green after each step; `mvn -B -Pmaintenance clean verify` green before the pull request.
- [ ] Every message of UC02 (1–23) and alternatives 4/12, 6a/13a, 8a/15a, 19a, 23a maps to a step above (C8-design.md, Verification).
- [ ] No file of the D-036 patches is changed in this branch except the stacking in the table above.
- [ ] The pull request has `Refs #286` (`Closes #286` only when the last box of #286 is ticked, rule 22).

---

## Risks

- **Patches not merged yet.** The contracts could change in review. Mitigation: each step checks the contract in the merged `develop`, not only in the patch branch.
- **Shared `pom.xml` lines.** Every patch bumps them; merge conflicts are likely. Resolve them in the stack, not in `develop`.
- **Threads.** The timer runs on its own thread while the client reads the repository. The in-memory repository must be thread-safe (for example `ConcurrentHashMap`), and SpotBugs may report it.
- **Time-dependent tests.** Use the injected `Clock`; never wait one real hour.
- **Retry without an end.** A `FAILED` report notice has no 24-hour window, so it is tried in every check (open question 13).
- **Scope creep.** The design has seven questions answered; any new rule (for example a new channel) needs a new "yes" from David, not a change in code.

---

## Open questions for David

1. Do you approve this plan (steps 1–12, the module, and the stacking order)? Nothing starts without your "yes".
2. Does C8 need the C1 patch #346 (PR 371), or is `IRoleManagementService.getLinkedPatientId` and `IAuditRecorder` from `develop` enough?
3. Does C8 need the C7 patch #337 (PR 375, patient read of validated reports), or is #351 (`IReportNoticeReader`) enough?
4. The task list includes #349 (C4 for C9). Can we leave it out of the C8 stack?
5. Module name and package: `server/c8-notifications`, artifactId `server-c8-notifications`, package `es.uclm.esi.iso2.server.notifications`. Correct?
6. Version of the new module (`1.0.0`) and product (`0.9.0`): do you approve the changes to `server/pom.xml` and the root `pom.xml` (rule 9)?
7. Does C8 need its own `common` version bump, or is the bump of the patches enough?
8. Where is `Main` for the server, and who wires the components? (The design says "wired in Main"; the location is not in the design.)
9. Who writes the test table (S.04.01) for each step (Testing)? The plan does not invent expected values.
10. Branch `feature/UC02-server` on GitHub: who creates it, and is #286 assigned to you?
11. If a `NotificationTimer` interval must be shorter in tests, do you accept a constructor parameter for the interval (default 1 h)? The design says the interval is a fixed constant.
12. The design does not say what happens when `getTestTypeForNotifications` returns `null`. Skip the reminder, or send the text without the test name?
13. The design does not say what happens when a `FAILED` report notice never succeeds. Is it tried in every hourly check for ever?
14. Notification ids (`NOT-0001`): do they come from an in-memory counter in the repository?
15. Is `Clock` injected in the `NotificationService` constructor (not a global)?
16. The design says "same text as C6" for the not-linked error. Confirm that the exact text is the one in C8-design.md.

---

## Answers of David (04/12/2026)

2. C8 does not need #346: `getLinkedPatientId` and `IAuditRecorder` from `develop` are enough. 3. It does not need #337; #351 is enough. 4. #349 stays out of the C8 stack. 5. Module name and package as proposed. 6. The `pom.xml` changes of rule 9 (module `1.0.0`, product `0.9.0`) are approved. 7. C8 raises `common` by its own MINOR, the next free one after UC03 and UC08 (1.34.0, tentative). 9. The table of cases of each step is prepared by Requirements; Testing reviews it. 11. The timer interval is a constructor parameter (default 1 h). 12. If `getTestTypeForNotifications` gives `null`, the text is sent without the test name. 13. A `FAILED` notice is retried in every hourly check. 14. Ids from an in-memory counter in the repository. 15. `Clock` is injected in the constructor of `NotificationService`. Questions 1, 8, 10 and 16: plan approved; `Main` is wired by the author of the step; the branch is pushed when the work is ready; the texts are those of C8-design.md.

## Status

- **In progress:** nothing
- **Done:** steps 1 to 10. `NotificationService` (`checkNotifications`, `getMyNotifications`) and `NotificationTimer` with their JUnit tests; `mvn -B verify` and `mvn -B -Pmaintenance verify` green for the module.
- **Step 10 done:** `NotificationService` and `NotificationTimer` are built in the client `Main` (started after the seed data, stopped by a shutdown hook); `client-c1-access` 1.2.16-SNAPSHOT depends on `server-c8-notifications`; `Main` is out of the JaCoCo minimum.
- **Next step:** 11 (maintenance, done for the module and for `client-c1-access`) and 12 (stacking clean-up when the pull requests are merged).
- **Decisions while implementing:** `NotificationTimer(Runnable check)` takes what to run and, optionally, the interval (answer 11); a failing reader skips that item and the check goes on (TC02S-32 proposal).
- **Plan approved by:** David, 04/12/2026
- **Review of Javier on #382 (05/12/2026):** the timer check runs on the event thread (`SwingUtilities.invokeLater` in `Main`); notifications with the same date come back with the higher id first (TC02S-61); the module is `1.0.0-SNAPSHOT` until the release.
- **Last update:** 2026-12-05
