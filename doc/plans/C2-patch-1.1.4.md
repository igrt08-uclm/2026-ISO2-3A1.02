# Plan – Patch of C2 1.1.4: clinical guidelines of the test types (#300)

| | |
|---|---|
| **Issue** | #300 (patch of C2 *Configuration and integrations* needed by UC05, #277) · assigned to Javier · branch `feature/C2-patch-1.1.4` (from `develop` `1b64774`) |
| **Use case** | none: it is a PATCH of C2 (D-014, D-032). UC17 (catalogue) gains one optional text per test type; UC05 (C6) will read it |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by the owner of C2 (Marcos). `server-c2-configuration` `1.1.4-SNAPSHOT` (from `1.1.3`), `client-c2-configuration` `1.1.3-SNAPSHOT` (from `1.1.2`), `common` `1.22.0-SNAPSHOT` (from `1.20.0-SNAPSHOT` on `develop`; provisional: the branch of UC12 uses `1.21.0-SNAPSHOT`; the Coordinator confirms it) |
| **Specification** | #300 (body and comment of the Coordinator, 30/11); [AN-C6 D74](../analysis/AN-C6-DECISIONS.md) (one optional guideline text per test type); [C6 design](C6-design.md) D69, D74 |
| **Design** | Comment of the owner of C2 (Marcos) in #300, 01/12/2026: contracts, server and screen. `doc/design/C6-server-design.puml:128` and `doc/design/common/C6-common.puml:137` already name `IClinicalGuidelineReadService` and `getClinicalGuidelines`. The C2 diagrams do not show the guidelines yet: **Design (Marcos) updates them**, asked in the pull request; this plan does not touch `doc/design/` |
| **Plan approved by** | Javier Villanueva Crespo, 2026-12-03 |

## Decisions already taken
- **Contracts are additive** (design of Marcos): `TestType` and `ISystemParameterService` do **not** change, so no
  caller and no test double of C4, C5, C6 or C7 breaks. `getTestTypes` and `getTestType` keep returning no guideline
  text, and `updateTestType` keeps the stored guideline, because the guideline is stored apart from the test type.
- Two new interfaces in `common` (`es.uclm.esi.iso2.common.configuration.contracts`):
  `IClinicalGuidelineReadService` (UC05, patient portal) and `IClinicalGuidelineAdminService` (UC17, administrator).
  `SystemParameterService` implements both.
- The client keeps the 4-argument constructor of `IU_ConfigureParameters`, so `client/c1-access` (`Main.java:155`)
  does **not** change. `Main.java:69` declares the field as `SystemParameterService`, so the `instanceof` of Q11 is true
  in the running program.
- The UC03 imaging contract (`IValidatedReportImagingReader`) is **not** part of this patch: it goes to #338.
- **Tests: Adam writes and adapts them** (rule 17). Nobody in this plan writes, edits or deletes a file under `src/test`.
- `agents/components.md` is not changed here (rule 23), although #300 asks for it: it is updated later in a `docs/`
  pull request. This is told to the owner in the pull request.
- `doc/design/` is not changed here (Javier, 03/12/2026): the pull request asks Marcos to update
  `doc/design/common/C2-common.puml`, `doc/design/C2-server-design.puml`, `doc/design/C2-client-design.puml` and the
  PNG previews.

## Questions and answers
All answered by Javier on 03/12/2026 (the recommended option in every case).
- **Q1 – Permission of the portal read.** **A:** as `PatientFollowUpReadService.java:86-97` (C4): the requester must
  have `USE_PATIENT_PORTAL` (`roleManagementService.hasPermission`, which also checks that the user exists and is
  active) **and** a role whose id is `PATIENT` (`roleManagementService.getRoles`). A denial registers
  `PARAMETER_ACCESS_DENIED` on the resource `TEST_TYPE` (as `SystemParameterService.java:310`) and throws
  `AccessDeniedException(requester)`.
- **Q2 – Order of the checks** (the three new methods): (1) permission; (2) `testTypeId` `null` or blank →
  `ValidationException` with the single error `"The test type is required"`; (3) unknown id →
  `ValidationException` with `"There is no test type with the id " + testTypeId` (the existing private method
  `existing`); (4) the operation.
- **Q3 – Deactivated test types.** **A:** the server reads and saves their guideline as for an active one. In the
  client the field is disabled for a deactivated test type, like the other fields.
- **Q4 – Audit of the admin read.** **A:** `getClinicalGuidelineForAdmin` registers nothing when it succeeds; only a
  denial is registered (`checkPermission`).
- **Q5 – Save.** **A:** `saveClinicalGuideline` strips the text; `null` or blank removes the entry and returns
  `Optional.empty()`; otherwise it stores the stripped text and returns `Optional.of(text)`. Every call that passes the
  checks registers `PARAMETER_UPDATED` on `"TEST_TYPE:" + testTypeId`, even if the text did not change.
- **Q6 – Store.** **A:** a `Map<String, String>` keyed by the test type id (D-030). New 8-argument constructor (the
  7 arguments of today + the map), which keeps the map it receives (no copy). The 7-argument constructor delegates with
  `new HashMap<>()`; the 2-argument constructor does not change (it already delegates to the 7-argument one). The seed
  guidelines come from `ConfigurationSeedData.clinicalGuidelines()` and are loaded inside the same `if (noData)` of
  `loadSeedData`.
- **Q7 – Seed.** **A:** an English text for `XRAY-CHEST`, `MRI-KNEE`, `US-ABDOMEN` and `MAMMO-BILATERAL`; `DEXA-SPINE`
  (follow-up eligible) and `CT-HEAD` (not eligible) have none, so the empty state of UC05 can be tested. Texts in step 2;
  they are invented examples (as the whole seed), proposed to Marcos and Adam in the pull request. Note:
  `OrderSeedData` of C4 seeds no `FollowUpOrder`.
- **Q8 – Screen.** **A:** a `JTextArea` of 4 rows and 20 columns, with line wrap by words, inside a `JScrollPane`, with
  the label `"Clinical guidelines"` in column 1, row 7 (the area in row 8): under the three check boxes and above the
  buttons (row 10). Mnemonic `Alt+G` (free: the screen uses N, S, D, I, M, L, O, U, Y, E, F, C, Q, W, B, T, P, H, A, R),
  with `setLabelFor` on the text area.
- **Q9 – No admin service.** **A:** if the screen gets no `IClinicalGuidelineAdminService` (`null`), the field is shown
  but always disabled and empty, and no guideline call is made.
- **Q10 – Load and save in the client.** **A:** when a test type is selected, the panel calls
  `getClinicalGuidelineForAdmin`; `AccessDeniedException` → `onAccessDenied`; `ValidationException` → `onError` with the
  joined errors and the field empty. On *Save*, after `createTestType` or `updateTestType` succeeds, the panel calls
  `saveClinicalGuideline` **only if** the stripped text differs from the one loaded (so `PARAMETER_UPDATED` is not
  registered twice for nothing), and then shows `"Test type <id> saved."` as today. If the guideline save fails with a
  `ValidationException`, the panel shows the error and reloads the list: the test type stays saved (the two calls are
  not atomic; accepted risk).
- **Q11 – Constructors.** **A:** keep `IU_ConfigureParameters(ISystemParameterService, String, Predicate<String>,
  Runnable)`, which delegates to a new 5-argument one with `service instanceof IClinicalGuidelineAdminService
  guidelines ? guidelines : null`; keep `TestTypePanel` with 6 arguments (used by `TestTypePanelTest.java:409`), which
  delegates to a new 7-argument one with `null`.
- **Q12 – Steps and checks.** **A:** commons first, then server, then client, then the poms in their own step with
  Javier's yes (rule 9), then the hand-over. Every step is checked without compiling the tests.

## Files
Root of the code: `R = C:\Universidad\Tercero\Primer cuatri\ISO II\Lab\Proyecto\2026-ISO2-3A1.02`.

| File (from `R`) | Action | What | Step |
|---|---|---|---|
| `doc/plans/C2-patch-1.1.4.md` | create | this plan | 0 |
| `common/src/main/java/es/uclm/esi/iso2/common/configuration/contracts/IClinicalGuidelineReadService.java` | create | read contract (UC05) | 1 |
| `common/src/main/java/es/uclm/esi/iso2/common/configuration/contracts/IClinicalGuidelineAdminService.java` | create | admin contract (UC17) | 1 |
| `server/c2-configuration/src/main/java/es/uclm/esi/iso2/server/configuration/service/SystemParameterService.java` | change | implements both contracts; map; constructors; seed load | 2 |
| `server/c2-configuration/src/main/java/es/uclm/esi/iso2/server/configuration/service/ConfigurationSeedData.java` | change | `clinicalGuidelines()` | 2 |
| `client/c2-configuration/src/main/java/es/uclm/esi/iso2/client/configuration/presentation/TestTypePanel.java` | change | field, constructors, load, save | 3 |
| `client/c2-configuration/src/main/java/es/uclm/esi/iso2/client/configuration/presentation/IU_ConfigureParameters.java` | change | 5-argument constructor | 3 |
| `pom.xml` (lines 29, 39, 94), `common/pom.xml` (14), `server/c2-configuration/pom.xml` (15), `client/c2-configuration/pom.xml` (15) | change | versions — **needs Javier's yes (rule 9)** | 4 |

Nothing under `src/test`, `agents/`, `doc/design/` or `client/c1-access` changes.

## How the pieces fit
```mermaid
flowchart LR
    subgraph common["common 1.22.0-SNAPSHOT (new contracts)"]
        R["IClinicalGuidelineReadService<br/>getClinicalGuidelines"]
        A["IClinicalGuidelineAdminService<br/>getClinicalGuidelineForAdmin<br/>saveClinicalGuideline"]
    end
    subgraph server["server-c2-configuration 1.1.4-SNAPSHOT"]
        S["SystemParameterService<br/>+ Map testTypeId → guideline"]
        SD["ConfigurationSeedData.clinicalGuidelines()"]
    end
    subgraph client["client-c2-configuration 1.1.3-SNAPSHOT"]
        IU["IU_ConfigureParameters<br/>(4 args → 5 args, instanceof)"]
        TP["TestTypePanel<br/>'Clinical guidelines' Alt+G"]
    end
    C6["C6 PatientFollowUpService (#277, later)"] -->|"PATIENT + USE_PATIENT_PORTAL<br/>audit GUIDELINES_ACCESSED"| R
    TP -->|"CONFIGURE_SYSTEM<br/>audit PARAMETER_UPDATED"| A
    IU --> TP
    S -. implements .-> R
    S -. implements .-> A
    SD -->|"loadSeedData"| S
```

## How to work (read before step 0)
- Run every command from `R` in **Git Bash**. One step = one commit. Before a step, write it as *In progress* in
  **Status**; after the commit, tick it here with the short hash and set *In progress* back to nothing.
- Code, comments and Javadoc in English; lines under 120 characters; 4-space indentation; imports in alphabetical
  order, as in the files around.
- Never edit, create or delete a file under `src/test`, `agents/`, `doc/design/` or `client/c1-access`. Never
  `git push`, create a branch, `--no-verify`, `reset --hard`, `clean` or `rebase`. Commits use the Git identity
  already configured, with no co-author line and no tool signature (rule 13).
- **Check of a step** (`<module>` given in each step):
  `mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true -pl <module> -am 2>&1 | grep -E "ERROR|BUILD|SKIPPED"`.
  It must end in `BUILD SUCCESS`. The test classes are not compiled (`maven.test.skip`): they are Adam's.
- If a check fails twice, or a step needs something that is not written here, stop and write it in **Open questions**.

## Steps
- [x] **0. Commit this plan** once Javier approves it. (`b424ad5`)
  `git add doc/plans/C2-patch-1.1.4.md && git commit -m "docs(C2): plan of the patch 1.1.4 (#300)"`.

- [x] **1. `common`: the two contracts** (Q1, Q2, Q4, Q5). (`4f2b559`) Module `common`. Commit
  `feat(C2): contracts of the clinical guidelines in common (#300)`.
  Create `IClinicalGuidelineReadService.java`:
  ```java
  package es.uclm.esi.iso2.common.configuration.contracts;

  import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
  import es.uclm.esi.iso2.common.shared.ValidationException;
  import java.util.Optional;

  /**
   * Reads the clinical guideline of a test type for the patient portal (UC05, AN-C6 D74). The guideline is a general,
   * optional text, separate from the preparation instructions. The requester must be an active user with the role
   * {@code PATIENT} and the permission {@code USE_PATIENT_PORTAL}; no linked patient or follow-up order is needed.
   * Every consultation of a known test type and every denied attempt are registered in the audit log (UC19).
   */
  public interface IClinicalGuidelineReadService {
      /**
       * Returns the clinical guideline of a test type and registers the consultation ({@code GUIDELINES_ACCESSED}).
       *
       * @param requester the username of the patient who asks
       * @param testTypeId the id of the test type
       * @return the guideline, or an empty optional if the test type has none
       * @throws AccessDeniedException if the requester is not an active patient with {@code USE_PATIENT_PORTAL}
       * @throws ValidationException if the id is blank or there is no test type with that id
       */
      Optional<String> getClinicalGuidelines(String requester, String testTypeId)
              throws AccessDeniedException, ValidationException;
  }
  ```
  Create `IClinicalGuidelineAdminService.java` (same package and imports):
  ```java
  /**
   * Reads and changes the clinical guideline of a test type from the examination catalogue (UC17). The requester must be
   * an active user with the permission {@code CONFIGURE_SYSTEM}; the denied attempts and every change are registered in
   * the audit log.
   */
  public interface IClinicalGuidelineAdminService {
      /**
       * Returns the clinical guideline of a test type, active or deactivated. The read is not registered.
       *
       * @param requester the username of the administrator who asks
       * @param testTypeId the id of the test type
       * @return the guideline, or an empty optional if the test type has none
       * @throws AccessDeniedException if the requester does not have {@code CONFIGURE_SYSTEM}
       * @throws ValidationException if the id is blank or there is no test type with that id
       */
      Optional<String> getClinicalGuidelineForAdmin(String requester, String testTypeId)
              throws AccessDeniedException, ValidationException;

      /**
       * Stores the clinical guideline of a test type without leading or trailing spaces; a {@code null} or blank text
       * removes it. The change is registered as {@code PARAMETER_UPDATED} on {@code TEST_TYPE:<testTypeId>}.
       *
       * @param requester the username of the administrator who changes it
       * @param testTypeId the id of the test type
       * @param guideline the new text; {@code null} or blank removes the guideline
       * @return the stored guideline, or an empty optional if it was removed
       * @throws AccessDeniedException if the requester does not have {@code CONFIGURE_SYSTEM}
       * @throws ValidationException if the id is blank or there is no test type with that id
       */
      Optional<String> saveClinicalGuideline(String requester, String testTypeId, String guideline)
              throws AccessDeniedException, ValidationException;
  }
  ```
  Check with `<module>` = `common`.

- [x] **2. `server-c2-configuration`: guidelines in `SystemParameterService` and the seed** (Q1–Q7). (`8e11fbc`) Module
  `server/c2-configuration`. Commit `feat(C2): store and read the clinical guidelines of the test types (#300)`.
  1. `ConfigurationSeedData.java`: add `import java.util.Map;` and, after `testTypes()`:
     ```java
     /**
      * The clinical guidelines of four follow-up eligible test types (AN-C6 D74). DEXA-SPINE and CT-HEAD have none, so
      * that the patient portal can show a test type without guidelines.
      */
     static Map<String, String> clinicalGuidelines() {
         return Map.of(
                 "XRAY-CHEST", "A follow-up chest X-ray is usually repeated 6 to 12 weeks after the first one, or when"
                         + " your doctor says so. Bring your previous images if they were taken in another hospital.",
                 "MRI-KNEE", "A follow-up knee MRI is usually done 3 to 6 months after the treatment, or when your"
                         + " doctor says so. Tell the staff about any new implant before the study.",
                 "US-ABDOMEN", "A follow-up abdominal ultrasound is usually done every 6 to 12 months, or when your"
                         + " doctor says so. Keep the same fasting as in the first study.",
                 "MAMMO-BILATERAL", "A follow-up mammography is usually done every 1 to 2 years, or after 6 months"
                         + " when your doctor asks for a short-term control.");
     }
     ```
  2. `SystemParameterService.java`:
     - Imports to add: `es.uclm.esi.iso2.common.configuration.contracts.IClinicalGuidelineAdminService`,
       `es.uclm.esi.iso2.common.configuration.contracts.IClinicalGuidelineReadService`, `java.util.HashMap`,
       `java.util.Map`, `java.util.Optional`.
     - Declaration: `public class SystemParameterService implements ISystemParameterService,
       IClinicalGuidelineReadService, IClinicalGuidelineAdminService {`.
     - Class Javadoc: add at the end the sentence `It also keeps one optional clinical guideline per test type, apart
       from the test type (AN-C6 D74, #300): the administrator reads and changes it with {@code CONFIGURE_SYSTEM}
       (UC17), and an active patient with {@code USE_PATIENT_PORTAL} reads it (UC05).`
     - Constants (with the others): `private static final String PATIENT_ROLE = "PATIENT";` and
       `private static final String GUIDELINES_ACCESSED = "GUIDELINES_ACCESSED";`.
     - Field after `auditRecorder`: `private final Map<String, String> clinicalGuidelines;`.
     - The current 7-argument constructor (`:64-75`) becomes a delegation, with its Javadoc unchanged:
       `this(testTypes, protocols, schedules, policies, priorities, roleManagementService, auditRecorder,
       new HashMap<>());` and **nothing else** in its body.
     - New 8-argument constructor right after it, with the old body plus `this.clinicalGuidelines = clinicalGuidelines;`
       and the Javadoc of the 7-argument one plus
       `@param clinicalGuidelines where the clinical guidelines are kept, by the id of the test type; it is used as it is,
       not copied (D-030)`. Signature: `public SystemParameterService(IConfigurationRepository<TestType> testTypes,
       IConfigurationRepository<Protocol> protocols, IConfigurationRepository<Schedule> schedules,
       IConfigurationRepository<AppointmentPolicy> policies, IConfigurationRepository<Priority> priorities,
       IRoleManagementService roleManagementService, IAuditRecorder auditRecorder,
       Map<String, String> clinicalGuidelines)`.
     - The 2-argument constructor (`:83-89`) does not change.
     - `loadSeedData()`: inside the `if (noData)`, after `ConfigurationSeedData.policies().forEach(policies::save);`, add
       `clinicalGuidelines.putAll(ConfigurationSeedData.clinicalGuidelines());`. In its Javadoc change "the examination
       catalogue and the other initial data" to "the examination catalogue, its clinical guidelines and the other
       initial data".
     - Public methods, after `deactivateTestType` (`:143-149`):
       ```java
       @Override
       public Optional<String> getClinicalGuidelines(String requester, String testTypeId)
               throws AccessDeniedException, ValidationException {
           checkPortalPermission(requester);
           requireTestType(testTypeId);
           auditRecorder.register(requester, GUIDELINES_ACCESSED, TEST_TYPE + ":" + testTypeId);
           return storedGuideline(testTypeId);
       }

       @Override
       public Optional<String> getClinicalGuidelineForAdmin(String requester, String testTypeId)
               throws AccessDeniedException, ValidationException {
           checkPermission(requester, TEST_TYPE);
           requireTestType(testTypeId);
           return storedGuideline(testTypeId);
       }

       @Override
       public Optional<String> saveClinicalGuideline(String requester, String testTypeId, String guideline)
               throws AccessDeniedException, ValidationException {
           checkPermission(requester, TEST_TYPE);
           requireTestType(testTypeId);
           String text = guideline == null ? "" : guideline.strip();
           if (text.isEmpty()) {
               clinicalGuidelines.remove(testTypeId);
           } else {
               clinicalGuidelines.put(testTypeId, text);
           }
           auditRecorder.register(requester, UPDATED, TEST_TYPE + ":" + testTypeId);
           return text.isEmpty() ? Optional.empty() : Optional.of(text);
       }
       ```
     - Private methods, after `checkTestTypeReadPermission` (`:303-313`), each with a one-line Javadoc comment:
       ```java
       /** The requester must have USE_PATIENT_PORTAL and the PATIENT role; if not, it is registered and denied. */
       private void checkPortalPermission(String requester) throws AccessDeniedException {
           if (!roleManagementService.hasPermission(requester, USE_PATIENT_PORTAL) || !hasPatientRole(requester)) {
               auditRecorder.register(requester, ACCESS_DENIED, TEST_TYPE);
               throw new AccessDeniedException(requester);
           }
       }

       /** Tells whether the requester has the PATIENT role, by the role id used in C1. */
       private boolean hasPatientRole(String requester) {
           return roleManagementService.getRoles(requester).stream()
                   .anyMatch(role -> PATIENT_ROLE.equals(role.getId()));
       }

       /** The id is required and must be the id of a test type, active or deactivated. */
       private void requireTestType(String testTypeId) throws ValidationException {
           if (blank(testTypeId)) {
               throw new ValidationException(List.of("The test type is required"));
           }
           existing(testTypes, testTypeId, "test type");
       }

       /** The stored guideline of the test type, or an empty optional if there is none. */
       private Optional<String> storedGuideline(String testTypeId) {
           return Optional.ofNullable(clinicalGuidelines.get(testTypeId)).filter(text -> !text.isBlank());
       }
       ```
     - Nothing else changes (`getTestTypes`, `getTestType`, `createTestType`, `updateTestType`, `deactivateTestType`).
  Check with `<module>` = `server/c2-configuration`.

- [x] **3. `client-c2-configuration`: the field "Clinical guidelines"** (Q3, Q8–Q11). (`a487225`) Module `client/c2-configuration`.
  Commit `feat(C2): edit the clinical guideline of a test type in the catalogue (#300)`.
  1. `TestTypePanel.java`:
     - Imports to add: `es.uclm.esi.iso2.common.configuration.contracts.IClinicalGuidelineAdminService` and
       `javax.swing.JTextArea`.
     - Class Javadoc: add `When the screen has the service of the clinical guidelines, the form also reads and changes
       the guideline of the selected test type (#300).`
     - Fields: `private final transient IClinicalGuidelineAdminService guidelineService;` (after `service`);
       `private final JTextArea txtGuidelines = new JTextArea(4, 20);` (after `txtSafetyInfo`);
       `private String loadedGuideline = "";` (after `denied`).
     - The current 6-argument constructor keeps its signature and Javadoc and its body becomes only
       `this(service, null, requester, confirm, onSuccess, onError, onAccessDenied);`.
     - New 7-argument constructor `TestTypePanel(ISystemParameterService service,
       IClinicalGuidelineAdminService guidelineService, String requester, Predicate<String> confirm,
       Consumer<String> onSuccess, Consumer<String> onError, Runnable onAccessDenied)` (package-private, as the other)
       with the old body, plus `this.guidelineService = guidelineService;` after `this.service = service;` and, before
       `add(buildList(), ...)`, `txtGuidelines.setLineWrap(true);` and `txtGuidelines.setWrapStyleWord(true);`. Javadoc
       = the 6-argument one plus `@param guidelineService reads and changes the clinical guidelines; {@code null} leaves
       the field disabled`.
     - `showSelected()`: after `chkFollowUp.setSelected(...)` add `showGuideline(selected);`. New method after it:
       ```java
       /** Reads the clinical guideline of the selected test type; the field is empty when there is none. */
       private void showGuideline(TestType selected) {
           loadedGuideline = "";
           if (guidelineService != null && selected != null && !denied) {
               try {
                   loadedGuideline = guidelineService.getClinicalGuidelineForAdmin(requester, selected.getId())
                           .orElse("");
               } catch (AccessDeniedException exception) {
                   onAccessDenied.run();
               } catch (ValidationException exception) {
                   onError.accept(joined(exception));
               }
           }
           txtGuidelines.setText(loadedGuideline);
       }
       ```
     - `updateControls()`: after the `for` loop add `txtGuidelines.setEnabled(editable && guidelineService != null);`.
     - `save()`: inside the `try`, between the `if/else` of create/update and `onSuccess.accept(...)`, add:
       ```java
       String guideline = txtGuidelines.getText().strip();
       if (guidelineService != null && !guideline.equals(loadedGuideline)) {
           try {
               guidelineService.saveClinicalGuideline(requester, id, guideline);
           } catch (ValidationException exception) {
               onError.accept(joined(exception));
               load(id);
               return;
           }
       }
       ```
       (`AccessDeniedException` goes to the existing `catch`.)
     - `buildForm()`: after `addCheck(panel, chkFollowUp, 6);` add:
       ```java
       JLabel lblGuidelines = new JLabel("Clinical guidelines");
       lblGuidelines.setDisplayedMnemonic('G');
       lblGuidelines.setLabelFor(txtGuidelines);
       GridBagConstraints guidelineConstraints = new GridBagConstraints();
       guidelineConstraints.gridx = 1;
       guidelineConstraints.gridy = 7;
       guidelineConstraints.anchor = GridBagConstraints.FIRST_LINE_START;
       guidelineConstraints.insets = new Insets(12, 24, 0, 0);
       panel.add(lblGuidelines, guidelineConstraints);
       guidelineConstraints = new GridBagConstraints();
       guidelineConstraints.gridx = 1;
       guidelineConstraints.gridy = 8;
       guidelineConstraints.fill = GridBagConstraints.HORIZONTAL;
       guidelineConstraints.insets = new Insets(4, 24, 0, 0);
       panel.add(new JScrollPane(txtGuidelines), guidelineConstraints);
       ```
       Do not use `addField` here: it would link the label to the scroll pane, which cannot take the focus.
  2. `IU_ConfigureParameters.java`:
     - Import `es.uclm.esi.iso2.common.configuration.contracts.IClinicalGuidelineAdminService`.
     - The current 4-argument constructor keeps its signature and Javadoc (add the sentence `The clinical guidelines
       are read and changed through the same service when it also implements {@link IClinicalGuidelineAdminService}.`)
       and its body becomes only:
       `this(service, service instanceof IClinicalGuidelineAdminService guidelines ? guidelines : null, requester,
       confirm, onBack);`
     - New public 5-argument constructor `public IU_ConfigureParameters(ISystemParameterService service,
       IClinicalGuidelineAdminService guidelineService, String requester, Predicate<String> confirm, Runnable onBack)`
       with the old body, where the panel is created as `new TestTypePanel(service, guidelineService, requester,
       confirm, this::showOperationResultSuccess, this::showOperationResultError, this::accessDenied)`. Javadoc = the
       4-argument one plus `@param guidelineService reads and changes the clinical guidelines of the test types;
       {@code null} leaves the field disabled`.
  Check with `<module>` = `client/c2-configuration`.

- [x] **4. Versions** (rule 9). (`455dde4`) Javier approved the pom changes on 03/12/2026 with the plan. Commit
  `build(C2): versions of the patch 1.1.4 (#300)`.
  - `common/pom.xml:14` and `pom.xml:29`: `1.20.0-SNAPSHOT` → `1.22.0-SNAPSHOT`.
  - `server/c2-configuration/pom.xml:15` and `pom.xml:39`: `1.1.3` → `1.1.4-SNAPSHOT`.
  - `client/c2-configuration/pom.xml:15` and `pom.xml:94`: `1.1.2` → `1.1.3-SNAPSHOT`.
  - After the change, `grep -rn "1.20.0-SNAPSHOT" --include=pom.xml .` must return nothing.
  Check of the whole reactor (no `-pl`):
  `mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true 2>&1 | grep -E "ERROR|BUILD|SKIPPED"`.

- [x] **5. Hand over to Adam.** (`b059696`) Tick the steps with their hashes, fill in *State for Adam* (date and hashes) and
  **Status**, and commit `docs(C2): state of the patch 1.1.4 for the tests (#300)`. No push until Javier says so.

## Verification
- [x] Every acceptance criterion of #300 checked: guideline separate from preparation (step 2); edited with the
  catalogue (step 3); read with `USE_PATIENT_PORTAL`, audited consultation and denials (step 2); design agreed before
  the code (comment of Marcos, 01/12); tests (Adam: `doc/testing/test-cases/C2-patch-1.1.4-test-design.md`,
  `TC17S-47..75`, `TC17C-28..43`); versions (step 4); `agents/components.md` in a later `docs/` pull request (rule 23).
- [x] After Adam's tests are committed: `mvn -B -ntp clean verify` is green across the whole reactor (`common` 94,
  `server-c2-configuration` 237, `client-c2-configuration` 140; all JaCoCo checks pass).
- [ ] Before the pull request: `mvn -B -ntp -Pmaintenance clean verify` ran green with 0 CPD and 0 PMD findings in
  `common`, `server-c2-configuration` and `client-c2-configuration`, and 0 SpotBugs findings in `common`. SpotBugs
  reports 1 finding in `server-c2-configuration` (`EI_EXPOSE_REP2` on `SystemParameterService`'s 8-arg constructor, as
  anticipated in Q6) and 2 findings in `client-c2-configuration` (`CT_CONSTRUCTOR_THROW` on `TestTypePanel`'s 6-arg
  and 7-arg constructors). Javier decides whether to add `spotbugs-exclude.xml` entries or document the exceptions in
  the pull request (rule 24).
- [ ] Manual visual verification (E-27) of the C2 client screen (`IU_ConfigureParameters` / `TestTypePanel`) with
  screenshots for the pull request.
- [ ] The pull request asks Marcos (owner of C2, D-036) to approve it and to update `C2-common.puml`,
  `C2-server-design.puml`, `C2-client-design.puml` and their PNG; it proposes the seed texts of Q7 to Marcos and Adam;
  and it says that `agents/components.md` is updated later (rule 23).

## State for Adam
- **Date:** 03/12/2026 (branch `feature/C2-patch-1.1.4`).
- **Commits:** step 0 plan (`b424ad5`), step 1 `common` contracts (`4f2b559`), step 2 `server-c2-configuration`
  service and seed (`8e11fbc`), step 3 `client-c2-configuration` UI (`a487225`), step 4 versions (`455dde4`).
- **Verification:** steps 1 to 4 are implemented and existing tests pass (`mvn -B -ntp verify -Djacoco.skip=true -pl
  common,server/c2-configuration,client/c2-configuration -am`: `common` 92, `server-c2-configuration` 208,
  `client-c2-configuration` 124; `BUILD SUCCESS`).
- **Notes for the tests:** the interfaces of `ISystemParameterService` and `TestType` did not change, so no existing
  test double needs a stub; the constructors of 6 arguments (`TestTypePanel`) and 4 arguments
  (`IU_ConfigureParameters`) still exist. For the new tests, the test double of roles needs a user with the role
  `PATIENT` and `USE_PATIENT_PORTAL`, and a client test double that implements both `ISystemParameterService` and
  `IClinicalGuidelineAdminService` (or the 5-argument constructor).

## Cases to cover
Adam designs the table (rule 17); the cases that the decisions of this plan define:
- `getClinicalGuidelines`: active patient (role `PATIENT` + `USE_PATIENT_PORTAL`) and a test type with guideline →
  the text and one `GUIDELINES_ACCESSED` on `TEST_TYPE:<id>`; test type without guideline (`DEXA-SPINE`) → empty and
  the access registered once; deactivated test type → read as an active one. Denied: no `USE_PATIENT_PORTAL`, no
  `PATIENT` role, inactive user, unknown or `null` requester → `PARAMETER_ACCESS_DENIED` on `TEST_TYPE`. Blank or
  `null` id → "The test type is required"; unknown id → "There is no test type with the id <id>"; nothing registered
  in these two.
- `getClinicalGuidelineForAdmin`: with `CONFIGURE_SYSTEM` → text or empty, nothing registered; without it → denied
  and registered; the same two validation errors.
- `saveClinicalGuideline`: text with spaces → stored stripped and returned; `null`, `""` and `"   "` → removed and
  empty; same text twice → `PARAMETER_UPDATED` both times; deactivated test type → saved; without `CONFIGURE_SYSTEM` →
  denied; the two validation errors.
- `updateTestType` and `deactivateTestType` keep the stored guideline; `getTestTypes` and `getTestType` do not change.
- `loadSeedData`: the four seed guidelines are loaded only when there is no data; `DEXA-SPINE` and `CT-HEAD` have none.
- Constructors: 8-argument one uses the given map; 7- and 2-argument ones start with no guidelines.
- Client: the field shows the guideline of the selected test type; empty for a new one; disabled for a deactivated
  one, after a denial and when the screen has no guideline service (4-argument constructor with a service that is not
  an `IClinicalGuidelineAdminService`); *Save* calls `saveClinicalGuideline` only when the text changed; a
  `ValidationException` of the guideline shows the error and keeps the test type saved; `AccessDeniedException` while
  loading or saving disables the screen; `Alt+G` moves the focus to the text area.

## Status
- **In progress:** nothing.
- **Next step:** Manual visual check (E-27) of `IU_ConfigureParameters` / `TestTypePanel` with screenshots, Javier's
  decision on the 3 SpotBugs findings (`EI_EXPOSE_REP2` in `SystemParameterService` 8-arg constructor,
  `CT_CONSTRUCTOR_THROW` in `TestTypePanel`), then open the pull request to `develop`.
- **Open questions:** none for the tests. For the pull request: Marcos updates the C2 diagrams and approves the patch;
  Marcos and Adam review the seed texts of Q7; the Coordinator confirms `common` `1.22.0-SNAPSHOT`; Javier confirms
  handling of the 3 SpotBugs findings (rule 24).
- **Last update:** 03/12/2026, Adam (T.04 test design `C2-patch-1.1.4-test-design.md`, 29 server + 16 client JUnit 6
  tests, reactor `clean verify` and `-Pmaintenance clean verify` green).
