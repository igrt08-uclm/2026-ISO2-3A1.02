# Plan – UC05 – Server (#279)

| | |
|---|---|
| **Sub-issue** | #279 *UC05 – Server (C6 v1.3.0)* · branch `feature/UC05-server` (from `develop`, `1a4efbe`, with #300 merged) |
| **Use case** | #277 *UC05* · FR05 · component C6 1.3.0 (`doc/plans/C6-design.md:332`, #186 §6) |
| **Specification** | #279, #277 (agreed requirements of 30/11/2026), Design's comment on #279 (02/12/2026, answers 1–6), #320 (wiring promise); `doc/plans/C6-context.md`; AN-C6 D69, D70, D73, D74 (`doc/analysis/AN-C6-DECISIONS.md`); D-021, D-030, D-032, D-033 |
| **Design** | `doc/plans/C6-design.md:332-350` · `doc/design/C6-server-design.puml:16-17, 31, 61-64, 127-145, 213-221` · `doc/design/common/C6-common.puml:117-138` |
| **Existing contracts used** | `common/.../orders/contracts/IPatientFollowUpReadService.java:17` (C4 1.1.2, impl. `server/c4-orders/.../service/PatientFollowUpReadService.java:32`) · `common/.../configuration/contracts/IClinicalGuidelineReadService.java:13` (C2 patch #300, impl. `SystemParameterService.java:35, 187`) · `ISystemParameterService.getTestType` · `IRoleManagementService` · `IAuditRecorder` |
| **Plan approved by** | Javier Villanueva Crespo, 2026-12-03 |

## Questions and answers
Answered by Javier on 03/12/2026 (all the recommended answers; Q12 option A). Versions are provisional until Ignacio
confirms them.
- **Q1 – Versions and poms (rule 9)?** **A:** Yes, in a separate first step: `common` from `1.22.0-SNAPSHOT` to
  `1.23.0-SNAPSHOT` (`common/pom.xml:14`, `pom.xml:29`) and `server-c6-portal` from `1.1.0` to `1.3.0-SNAPSHOT`
  (`server/c6-portal/pom.xml:15`, `pom.xml:59`). UC03 (1.2.0) is not built yet, but it does not depend on UC05, so the
  order is free (D-021) and #279 already names 1.3.0. `client-c1-access` is **not** raised although `Main` changes
  (precedent: #282 and #302). Parent stays `0.7.0`. To be confirmed by Ignacio (open question a).
- **Q2 – View classes?** **A:** Two `public class` (not `final`, no `equals`/`hashCode`/`toString`, as
  `PatientAppointmentView`) in `es.uclm.esi.iso2.common.portal.domain`, fields in the order of
  `C6-common.puml:118-131`: `PatientFollowUpView(orderId, testTypeId, testTypeName, recurrenceIntervalMonths,
  openNeeds)` and `PatientFollowUpNeedView(dueDate, booked)`; getters below.
- **Q3 – `openNeeds` copy?** **A:** `this.openNeeds = List.copyOf(openNeeds)` (empty list valid; `null` list or `null`
  element → `NullPointerException`, Design answer 6); the getter returns that unmodifiable list. If SpotBugs reports
  `EI_EXPOSE_REP`/`EI_EXPOSE_REP2` on it, stop and ask Javier for an entry in `spotbugs-exclude.xml` like the one of
  `SatisfactionSurvey` (`spotbugs-exclude.xml:87`, rule 24).
- **Q4 – Null `dueDate`?** **A:** Not checked (the design does not ask for it, rule 5).
- **Q5 – Contract?** **A:** `es.uclm.esi.iso2.common.portal.contracts.IPatientFollowUpService` with the two
  signatures of `C6-common.puml:136-137`.
- **Q6 – Constructor?** **A:** One constructor only: `(IPatientFollowUpReadService followUpReadService,
  IClinicalGuidelineReadService guidelineReadService, ISystemParameterService systemParameterService,
  IRoleManagementService roleManagementService, IAuditRecorder auditRecorder)`. No repositories, no `Clock`, no
  default constructor (it would need concrete C2 and C4 classes, a new dependency of `server-c6-portal`, rule 6).
- **Q7 – Access check?** **A:** Same in both methods: first `roleManagementService.hasPermission(requester,
  "USE_PATIENT_PORTAL")`, then the role `PATIENT` through `roleManagementService.getRoles(requester)` (role id
  `"PATIENT"`), as C4 (`PatientFollowUpReadService.java:85-97`). On failure
  `auditRecorder.register(requester, "ACCESS_DENIED", "USE_PATIENT_PORTAL")` and
  `throw new AccessDeniedException(requester)` (same action and resource as UC01/UC04,
  `PatientFeedbackService.java:210-215`).
- **Q8 – Order of `getMyFollowUps`?** **A:** access check → linked patient (`getLinkedPatientId`; null/blank →
  `ValidationException(List.of("No patient record is linked to this user account"))`) →
  `followUpReadService.getOpenFollowUpSchedules(requester)` → map in C4's order (Design answer 4) →
  `auditRecorder.register(requester, "FOLLOW_UPS_ACCESSED", "PATIENT:" + patientId)`, also for an empty list (Design
  answer 1) → return. If anything fails before the audit, the success is not audited.
- **Q9 – Test type name?** **A:** `systemParameterService.getTestType(requester, order.getTestTypeId()).getName()`;
  only `ValidationException` is caught and gives `""`; `AccessDeniedException` and runtime exceptions propagate
  (Design answer 3; this differs on purpose from UC04). One call per order, no cache.
- **Q10 – `booked`?** **A:** `need.getStatus() == SchedulingNeedStatus.BOOKED` (C4 already applies the D73 filter).
- **Q11 – `getClinicalGuidelines`?** **A:** access check → `return guidelineReadService.getClinicalGuidelines(requester,
  testTypeId)` unchanged (no trim, blank text not turned into empty; the client shows the blank state). No linked
  patient, no C6 success audit: C2 records `GUIDELINES_ACCESSED` (Design answers 2 and 5, `C6-design.md:343`).
- **Q12 – Wiring in `Main` (rule 9)?** **A:** Option A, in its own step: share the C4 repositories between
  `ClinicalOrderService` and `PatientFollowUpReadService` and create `PatientFollowUpService` now (#320). The field
  `patientFollowUpService` stays unused until the client #278; if the maintenance report shows a PMD
  `UnusedPrivateField` on it, it is explained in the pull request (rule 24) and disappears with #278.
- **Q13 – Context and Javadoc?** **A:** Update only the #279 line of `doc/plans/C6-context.md` (line 66, rule 23);
  Javadoc in English on every new class and public method (rule 18).
- **Q14 – Steps and build?** **A:** Seven steps (below); each step is checked with
  `mvn -B -ntp verify -Djacoco.skip=true` (coverage drops until Adam's tests, precedent #189); before the pull
  request, `mvn -B -Pmaintenance clean verify`.
- **Q15 – Seed data?** **A:** None here. `OrderSeedData` only has `DiagnosticOrder`s (`OrderSeedData.java:20-29`), so
  the list is empty until a follow-up is ordered with UC07. C4 is not touched (rule 2); open question b to Adam.
- **Q16 – Plan name?** **A:** `doc/plans/UC05-server.md`.

### Already fixed by Design (no question)
- Both operations require the `PATIENT` role and `USE_PATIENT_PORTAL`; denials audited (`C6-design.md:343`,
  `C6-server-design.puml:213-215`).
- Neither operation accepts a patient id from the client (`C6-design.md:343`).
- Orders with zero open needs are kept (`C6-design.md:343`; `OpenFollowUpSchedule` returns an empty list).
- C2 validates a blank or unknown test-type id in `getClinicalGuidelines` (`IClinicalGuidelineReadService.java:21`).

## Design summary (what the code does)

```mermaid
flowchart LR
  P[Patient client #278] --> S[PatientFollowUpService C6]
  S -->|hasPermission, getRoles, getLinkedPatientId| C1[IRoleManagementService C1]
  S -->|getOpenFollowUpSchedules| C4[IPatientFollowUpReadService C4]
  S -->|getTestType| C2a[ISystemParameterService C2]
  S -->|getClinicalGuidelines| C2b[IClinicalGuidelineReadService C2]
  S -->|ACCESS_DENIED, FOLLOW_UPS_ACCESSED| AU[IAuditRecorder C1]
  C2b -->|GUIDELINES_ACCESSED| AU
```

```mermaid
sequenceDiagram
  participant Client
  participant S as PatientFollowUpService
  participant C1 as IRoleManagementService
  participant C4 as IPatientFollowUpReadService
  participant C2 as ISystemParameterService
  participant A as IAuditRecorder
  Client->>S: getMyFollowUps(requester)
  S->>C1: hasPermission(requester, USE_PATIENT_PORTAL), getRoles(requester)
  alt no permission or no PATIENT role
    S->>A: register(requester, ACCESS_DENIED, USE_PATIENT_PORTAL)
    S-->>Client: AccessDeniedException
  end
  S->>C1: getLinkedPatientId(requester)
  S->>C4: getOpenFollowUpSchedules(requester)
  loop each OpenFollowUpSchedule (C4 order)
    S->>C2: getTestType(requester, testTypeId)
    Note right of S: ValidationException gives name ""
  end
  S->>A: register(requester, FOLLOW_UPS_ACCESSED, PATIENT:patientId)
  S-->>Client: List of PatientFollowUpView
```

## Files
| File | Action | What |
|---|---|---|
| `common/pom.xml` (line 14), `pom.xml` (lines 29 and 59), `server/c6-portal/pom.xml` (line 15) | change | `common` `1.23.0-SNAPSHOT`, `server-c6-portal` `1.3.0-SNAPSHOT` (**rule 9, granted in Q1**, step 1) |
| `common/src/main/java/es/uclm/esi/iso2/common/portal/domain/PatientFollowUpNeedView.java` | create | view of one open need |
| `common/src/main/java/es/uclm/esi/iso2/common/portal/domain/PatientFollowUpView.java` | create | view of one follow-up order |
| `common/src/main/java/es/uclm/esi/iso2/common/portal/contracts/IPatientFollowUpService.java` | create | the UC05 contract |
| `server/c6-portal/src/main/java/es/uclm/esi/iso2/server/portal/service/PatientFollowUpService.java` | create | the control of UC05 |
| `client/c1-access/src/main/java/es/uclm/esi/iso2/client/Main.java` | change | shared C4 repositories, `PatientFollowUpReadService` and `PatientFollowUpService` (**rule 9, granted in Q12**, step 5) |
| `doc/plans/C6-context.md` | change | only the #279 line (line 66, rule 23) |
| `doc/plans/UC05-server.md` | change | ticks, *State for Adam*, *Status* |

Not changed: no `src/test` file (tests are Adam's, rule 17), no `doc/design/` file, `AGENTS.md`, `DECISIONS.md`,
`agents/`, `spotbugs-exclude.xml` (only with a new "yes"), `client/c1-access/pom.xml`, `client/c6-portal`, `server/c4-orders`,
`server/c2-configuration`, `PatientAppointmentService`, `PatientFeedbackService`.

## Detailed specification

### `PatientFollowUpNeedView` (common, package `es.uclm.esi.iso2.common.portal.domain`)
- Imports: `java.time.LocalDate`.
- `public class PatientFollowUpNeedView` with `private final LocalDate dueDate; private final boolean booked;`
- `public PatientFollowUpNeedView(LocalDate dueDate, boolean booked)`: assigns both, no checks (Q4).
- `public LocalDate getDueDate()`, `public boolean isBooked()`.
- Class Javadoc: "An open scheduling need of a follow-up order, as the patient portal shows it (UC05, C6 1.3.0): its
  due date and whether an appointment is already booked for it. It is computed when it is asked for and never saved."

### `PatientFollowUpView` (common, package `es.uclm.esi.iso2.common.portal.domain`)
- Imports: `java.util.List`.
- `public class PatientFollowUpView` with `private final String orderId; private final String testTypeId;
  private final String testTypeName; private final int recurrenceIntervalMonths;
  private final List<PatientFollowUpNeedView> openNeeds;`
- `public PatientFollowUpView(String orderId, String testTypeId, String testTypeName, int recurrenceIntervalMonths,
  List<PatientFollowUpNeedView> openNeeds)`: assigns the first four as given and
  `this.openNeeds = List.copyOf(openNeeds);` (Q3). Javadoc of `openNeeds`: "may be empty; it is copied defensively"
  and `@throws NullPointerException if openNeeds or one of its elements is null`.
- Getters: `public String getOrderId()`, `public String getTestTypeId()`, `public String getTestTypeName()`,
  `public int getRecurrenceIntervalMonths()`, `public List<PatientFollowUpNeedView> getOpenNeeds()` (returns the
  unmodifiable list, in the order given).
- Class Javadoc: "A follow-up order of the patient linked to the requester, as the patient portal shows it (UC05, C6
  1.3.0): the test type, the recurrence interval and the scheduling needs still open (D73). An order with no open
  needs has an empty list. It is computed when it is asked for and never saved. The test type name is empty when the
  catalogue cannot resolve the type."

### `IPatientFollowUpService` (common, package `es.uclm.esi.iso2.common.portal.contracts`)
- Imports: `es.uclm.esi.iso2.common.access.contracts.AccessDeniedException`,
  `es.uclm.esi.iso2.common.portal.domain.PatientFollowUpView`, `es.uclm.esi.iso2.common.shared.ValidationException`,
  `java.util.List`, `java.util.Optional`.
- `List<PatientFollowUpView> getMyFollowUps(String requester) throws AccessDeniedException, ValidationException;`
  Javadoc: returns the follow-up orders of the patient linked to the requester with their open needs, in the order of
  C4; `@throws AccessDeniedException` if the requester is not an active user with the `PATIENT` role and
  `USE_PATIENT_PORTAL`; `@throws ValidationException` if the account is not linked to a patient.
- `Optional<String> getClinicalGuidelines(String requester, String testTypeId) throws AccessDeniedException,
  ValidationException;` Javadoc: returns the general clinical guideline of a test type, or an empty optional if it
  has none (D74); `@throws AccessDeniedException` as above; `@throws ValidationException` if the id is blank or there
  is no test type with that id.
- Interface Javadoc: "Lets a patient consult their follow-up examinations and the clinical guidelines of their test
  types (UC05, C6 1.3.0). Both operations need the `PATIENT` role and `USE_PATIENT_PORTAL`; the patient is always the
  one linked to the requester (D48) and the client never sends a patient id. The consultations and the denied attempts
  are registered in the audit log (UC19)."

### `PatientFollowUpService` (server, `server/c6-portal`, package `es.uclm.esi.iso2.server.portal.service`)
- `public class PatientFollowUpService implements IPatientFollowUpService`.
- Imports: `es.uclm.esi.iso2.common.access.contracts.AccessDeniedException`,
  `es.uclm.esi.iso2.common.access.contracts.IAuditRecorder`,
  `es.uclm.esi.iso2.common.access.contracts.IRoleManagementService`,
  `es.uclm.esi.iso2.common.configuration.contracts.IClinicalGuidelineReadService`,
  `es.uclm.esi.iso2.common.configuration.contracts.ISystemParameterService`,
  `es.uclm.esi.iso2.common.orders.contracts.IPatientFollowUpReadService`,
  `es.uclm.esi.iso2.common.orders.domain.FollowUpOrder`, `es.uclm.esi.iso2.common.orders.domain.OpenFollowUpSchedule`,
  `es.uclm.esi.iso2.common.orders.domain.SchedulingNeed`, `es.uclm.esi.iso2.common.orders.domain.SchedulingNeedStatus`,
  `es.uclm.esi.iso2.common.portal.contracts.IPatientFollowUpService`,
  `es.uclm.esi.iso2.common.portal.domain.PatientFollowUpNeedView`,
  `es.uclm.esi.iso2.common.portal.domain.PatientFollowUpView`, `es.uclm.esi.iso2.common.shared.ValidationException`,
  `java.util.ArrayList`, `java.util.List`, `java.util.Optional`.
- Constants: `PATIENT_ROLE = "PATIENT"`, `USE_PATIENT_PORTAL = "USE_PATIENT_PORTAL"`, `DENIED = "ACCESS_DENIED"`,
  `ACCESSED = "FOLLOW_UPS_ACCESSED"`, `PATIENT = "PATIENT:"`, `NO_LINKED_PATIENT = "No patient record is linked to this
  user account"` (all `private static final String`).
- Fields (`private final`): `followUpReadService`, `guidelineReadService`, `systemParameterService`,
  `roleManagementService`, `auditRecorder`.
- Constructor (Q6): `public PatientFollowUpService(IPatientFollowUpReadService followUpReadService,
  IClinicalGuidelineReadService guidelineReadService, ISystemParameterService systemParameterService,
  IRoleManagementService roleManagementService, IAuditRecorder auditRecorder)`; assigns all five; Javadoc names each
  one with its component (C4, C2, C2, C1, C1).
- `getMyFollowUps(String requester)` (Q8, Q9, Q10):
  1. `checkPortalAccess(requester);`
  2. `String patientId = linkedPatientId(requester);`
  3. `List<OpenFollowUpSchedule> schedules = followUpReadService.getOpenFollowUpSchedules(requester);` (its
     exceptions propagate unchanged).
  4. For each schedule, in order: `FollowUpOrder order = schedule.getOrder();` build the needs with
     `new PatientFollowUpNeedView(need.getDueDate(), need.getStatus() == SchedulingNeedStatus.BOOKED)` for each
     `SchedulingNeed need : schedule.getOpenNeeds()`, then
     `new PatientFollowUpView(order.getOrderId(), order.getTestTypeId(), testTypeName(requester, order.getTestTypeId()),
     order.getRecurrenceIntervalMonths(), needs)`; add it to an `ArrayList`.
  5. `auditRecorder.register(requester, ACCESSED, PATIENT + patientId);`
  6. `return views;`
- `getClinicalGuidelines(String requester, String testTypeId)` (Q11): `checkPortalAccess(requester);` then
  `return guidelineReadService.getClinicalGuidelines(requester, testTypeId);`
- Private helpers (Javadoc one line each):
  - `private void checkPortalAccess(String requester) throws AccessDeniedException`: if
    `!roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL) || !hasPatientRole(requester)` →
    `auditRecorder.register(requester, DENIED, USE_PATIENT_PORTAL); throw new AccessDeniedException(requester);`
  - `private boolean hasPatientRole(String requester)`: `roleManagementService.getRoles(requester).stream()
    .anyMatch(role -> PATIENT_ROLE.equals(role.getId()))`.
  - `private String linkedPatientId(String requester) throws ValidationException`: `getLinkedPatientId(requester)`;
    `null` or `isBlank()` → `throw new ValidationException(List.of(NO_LINKED_PATIENT));`
  - `private String testTypeName(String requester, String testTypeId) throws AccessDeniedException`:
    `try { return systemParameterService.getTestType(requester, testTypeId).getName(); }
    catch (ValidationException e) { return ""; }` with the comment
    `// The follow-up is kept with an empty name when the catalogue cannot resolve the type (Design, #279).`
- Class Javadoc: "Lets a patient consult the follow-up examinations ordered for them, with the scheduling needs still
  open, and the clinical guidelines of a test type (UC05, Control of UC05, C6 1.3.0). Both operations need the
  `PATIENT` role and `USE_PATIENT_PORTAL`; denied attempts are registered as `ACCESS_DENIED`. The follow-up list is
  read from C4 for the patient linked to the requester (D48) and registered as `FOLLOW_UPS_ACCESSED`, even when it is
  empty; the guideline is read from C2, which registers `GUIDELINES_ACCESSED` (D69, D74)."

### `Main` (client/c1-access, package `es.uclm.esi.iso2.client`)
- New imports (keep alphabetical order of the block): `es.uclm.esi.iso2.server.orders.persistence.InMemoryClinicalOrderRepository`,
  `es.uclm.esi.iso2.server.orders.persistence.InMemorySchedulingNeedRepository`,
  `es.uclm.esi.iso2.server.orders.service.PatientFollowUpReadService`,
  `es.uclm.esi.iso2.server.portal.service.PatientFollowUpService`.
- Replace the field at lines 86-88 with:
  ```java
  /** Shared by UC06 and UC07, which create the orders, and UC05, which reads the follow-ups of a patient (#279). */
  private final InMemoryClinicalOrderRepository orderRepository = new InMemoryClinicalOrderRepository();
  private final InMemorySchedulingNeedRepository schedulingNeedRepository = new InMemorySchedulingNeedRepository();
  private final ClinicalOrderService clinicalOrderService = new ClinicalOrderService(orderRepository,
          schedulingNeedRepository, roleManagementService, auditService, systemParameterService,
          patientServiceDelegate, Clock.systemDefaultZone());
  ```
- Right after the `patientFeedbackService` field (line 105) add:
  ```java
  private final PatientFollowUpReadService patientFollowUpReadService = new PatientFollowUpReadService(
          orderRepository, schedulingNeedRepository, roleManagementService, auditService, Clock.systemDefaultZone());
  /** Opened by the follow-ups screen of the patient portal (UC05, client #278). */
  private final PatientFollowUpService patientFollowUpService = new PatientFollowUpService(
          patientFollowUpReadService, systemParameterService, systemParameterService, roleManagementService,
          auditService);
  ```
- Nothing else in `Main` changes (no screen, no button: that is #278). `loadSeedData()` calls stay as they are.

## Steps
Tick each step with the hash of its commit. Each step is checked with the build of the touched modules,
`mvn -B -ntp verify -Djacoco.skip=true -pl <module> -am`, filtered as in `agents/token-efficiency.md`:
`mvn -B -ntp verify -Djacoco.skip=true -pl <module> -am 2>&1 | grep -E "Tests run:|FAIL|ERROR|WARN|BUILD|coverage checks" | grep -v " -- in "`.
No tests: they are Adam's (rule 17). Commits use Javier's identity, with no `Co-Authored-By` or tool signatures (rule 13).
- [x] 1. **Build (rule 9, granted in Q1):** `common/pom.xml:14` → `1.23.0-SNAPSHOT`; `pom.xml:29` → `1.23.0-SNAPSHOT`;
      `pom.xml:59` → `1.3.0-SNAPSHOT`; `server/c6-portal/pom.xml:15` → `1.3.0-SNAPSHOT`. Check: `mvn -B -ntp verify
      -Djacoco.skip=true` (whole reactor). Commit `build(UC05): versions of common and server-c6-portal (#279)` (`7724654`).
- [x] 2. **common – views:** create `PatientFollowUpNeedView` and `PatientFollowUpView`. Check with `-pl common`.
      Commit `feat(UC05): follow-up views of the patient portal (#279)` (`695dc36`).
- [x] 3. **common – contract:** create `IPatientFollowUpService`. Check with `-pl common`. Commit
      `feat(UC05): contract of the follow-ups of the patient portal (#279)` (`e0f31a7`).
- [x] 4. **server – service:** create `PatientFollowUpService` as specified. Check with `-pl server/c6-portal -am`.
      Commit `feat(UC05): read the follow-ups and clinical guidelines of the patient (#279)` (`4c7a39f`).
- [x] 5. **Main wiring (rule 9, granted in Q12):** change `Main.java` as specified. Check with
      `-pl client/c1-access -am`. Commit `feat(UC05): share the order repositories with the follow-up read of the portal (#279)` (`f1621cf`).
- [x] 6. **Context:** in `doc/plans/C6-context.md:66` replace the line by
      `| #279 UC05 – Server (C6 v1.3.0) | \`feature/UC05-server\` | implemented; tests pending (Adam) |`. Then run
      `mvn -B -Pmaintenance clean verify -Djacoco.skip=true` and check `target/pmd.xml`, `target/cpd.xml` and
      `target/spotbugsXml.xml` of `common`, `server/c6-portal` and `client/c1-access`: write any new finding in
      *Risks* (an `UnusedPrivateField` on `patientFollowUpService` is expected, Q12; a SpotBugs finding on
      `PatientFollowUpView` needs Javier's "yes" before touching `spotbugs-exclude.xml`, Q3). Commit
      `docs(UC05): state of the server sub-issue in the C6 context (#279)` (`62b5b18`).
- [x] 7. **Hand over to Adam:** fill *State for Adam* with the commit hashes, update *Status*; no push (rule 8).
      Commit `docs(UC05): state for the tests (#279)` (`e535231`).
- [x] 8. **Testing (Adam):** merged `origin/develop`, added T.04 design `doc/testing/test-cases/UC05-server-test-design.md`
      (33 cases `TC05S-01`–`TC05S-33`) and its catalog row in `doc/testing/test-cases/README.md`, added JUnit 6 tests
      in `common` (`PatientFollowUpViewTest` 5, `PatientFollowUpNeedViewTest` 2) and `server/c6-portal`
      (`PatientFollowUpServiceTest` 26), plus 4 headless tests in `client/c1-access` (`IU_LoginControlsTest` 2,
      `IU_ManageRolesTest` 2) to restore `client-c1-access` above 80 % line coverage after the `Main.java` wiring
      (`f1621cf`). Checked full `mvn -B -ntp clean verify` and `mvn -B -ntp -Pmaintenance clean verify` (green across
      all 15 modules). Commit `test(UC05): add server T.04 test design and JUnit 6 tests (#279)` (`c8257bd`).

If a step does not go as planned (for example, the build fails for a reason outside the step), stop and re-plan with
Javier (cycle step 6).

## Risks
- Versions are provisional (open question a); a collision with another branch only changes step 1.
- `UnusedPrivateField` (PMD) on `Main.patientFollowUpService` until #278 (Q12); explained in the pull request.
- CPD may report the access and linked-patient helpers as duplicated with C4 `PatientFollowUpReadService` or the
  other C6 services; if it does, write it in the pull request (rule 24) and do not refactor other classes (rule 2).
- C4 checks access again and audits its own denial as `ORDER_ACCESS_DENIED`; with C6 checking first, the normal
  denial path leaves only the C6 `ACCESS_DENIED` entry.
- Without a follow-up seed (Q15) the demo list is empty until a follow-up is ordered with UC07.
- Coverage of `common` and `server-c6-portal` (D-033) is below the minimum until Adam's tests exist; full
  `mvn -B verify` is expected to fail on it, not a defect.

## State for Adam
State of 03/12/2026, at the end of step 6. Steps 1 to 6 are committed on `feature/UC05-server` (poms `7724654`, views
`695dc36`, contract `e0f31a7`, service `4c7a39f`, `Main` wiring `f1621cf`, C6 context `62b5b18`); nothing is pushed
(rule 8).
- **Classes:** `common` (1.23.0-SNAPSHOT): `portal/domain/PatientFollowUpNeedView`, `portal/domain/PatientFollowUpView`,
  `portal/contracts/IPatientFollowUpService`; `server-c6-portal` (1.3.0-SNAPSHOT): `portal/service/PatientFollowUpService`
  (one constructor, Q6); `Main` wiring (Q12).
- **To mock or fake:** `IPatientFollowUpReadService` (C4), `IClinicalGuidelineReadService` (C2),
  `ISystemParameterService` (C2), `IRoleManagementService` (C1, `hasPermission`, `getRoles`, `getLinkedPatientId`),
  `IAuditRecorder` (C1). No `Clock`: the date filter is C4's.
- **Build:** `mvn -B -ntp verify -Djacoco.skip=true -pl server/c6-portal -am`; full `mvn -B verify` fails on coverage
  until the tests exist.
- **Tests go in** `server/c6-portal/src/test/java/es/uclm/esi/iso2/server/portal/service/` and
  `common/src/test/java/es/uclm/esi/iso2/common/portal/domain/`. Do not change production code in a test commit.

## Cases to cover
Expected results come only from #277, #279 (Design's comment of 02/12/2026), `C6-design.md:332-350` and Q1–Q16. No
test is written by the implementation agent (rule 17).
- **Access (both operations):** permission and role; permission without `PATIENT` role; role without permission;
  unknown or inactive user; `null` requester. Denial → `AccessDeniedException` and one `ACCESS_DENIED` /
  `USE_PATIENT_PORTAL` entry; C4 and C2 are not called.
- **Linked patient (`getMyFollowUps`):** `null`, blank, valid → validation text of Q8; C4 not called when missing.
- **List:** C4 returns empty list (empty result, `FOLLOW_UPS_ACCESSED` with `PATIENT:<id>`); one order with zero
  needs (kept, empty `openNeeds`); several orders and needs (C4 order kept); need `PENDING` → `booked` false, `BOOKED`
  → true; `recurrenceIntervalMonths`, `orderId`, `testTypeId` copied.
- **Test type name:** known type → its name; `getTestType` throws `ValidationException` → `""` and the order is kept;
  throws `AccessDeniedException` → propagated, no `FOLLOW_UPS_ACCESSED`.
- **C4 failures:** C4 throws `AccessDeniedException` or `ValidationException` → propagated, no success audit.
- **Guidelines:** C2 returns text, empty optional, blank text (returned unchanged); C2 throws `ValidationException`
  (blank or unknown id) → propagated; no C6 success audit and no linked-patient lookup.
- **Views:** `PatientFollowUpView` with empty list, with a list later modified by the caller (copy unchanged),
  `null` list and list with a `null` element (`NullPointerException`), returned list cannot be modified;
  `PatientFollowUpNeedView` getters.

## Verification
- [x] Every acceptance criterion of #279: the server returns the guidelines and the scheduling information of the
      follow-ups of the requesting patient after the permission check (UC18); no permission → rejected and registered
      (UC19); interfaces match #186 §6 and `C6-common.puml:117-138`.
- [x] `mvn -B -ntp clean verify` is green across all 15 modules (D-033: `common` 95.45 % lines / 82.35 % branches,
      `PatientFollowUpView` and `PatientFollowUpNeedView` 100 %; `server-c6-portal` 100 % lines / 100 % branches,
      `PatientFollowUpService` 38/38 lines and 14/14 branches; `client-c1-access` 80.74 % lines / 91.27 % branches).
- [x] `mvn -B -ntp -Pmaintenance clean verify` is green across all 15 modules with 0 CPD duplications, 0 SpotBugs
      findings, and 0 new PMD findings beyond the expected `UnusedPrivateField` on `Main.patientFollowUpService`
      (Q12, *Risks*; the 2 `EmptyCatchBlock` findings in `server/c6-portal` are pre-existing in UC01/UC04).

## Status
- **In progress:** nothing
- **Next step:** Adam pushes `feature/UC05-server` (rule 8) and opens the pull request to `develop` (reviewer
  `igrt08-uclm`), noting `Main.patientFollowUpService` `UnusedPrivateField` (until `#278`) and the provisional
  versions (open question a) in the PR description.
- **Open questions:** (a) to Ignacio: versions `common` 1.23.0-SNAPSHOT and `server-c6-portal` 1.3.0-SNAPSHOT, with
  `client-c1-access` unchanged; also whether to exclude `Main.class` from JaCoCo in `client/c1-access/pom.xml` before
  `#278`/UC03 add more lines to `Main`. (b) to Adam: does he want a follow-up seed for `P-0001` (it would be a C4
  patch, not `#279`)?
- **Last update:** 03/12/2026, Adam
