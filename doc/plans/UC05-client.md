# Plan – UC05 – Client (#278)

| | |
|---|---|
| **Sub-issue** | #278 *UC05 – Client (C6 v1.3.0)* · branch `feature/UC05-client` (from `feature/UC05-server`, `bdfe303`) |
| **Use case** | #277 *UC05* · FR05 · component C6 1.3.0 · `client-c6-portal` `1.3.0-SNAPSHOT` |
| **Specification** | #278, #277 (agreed requirements of 30/11/2026); `doc/plans/C6-context.md`; `doc/plans/UC05-server.md`; `doc/plans/UC04-client.md` (style) |
| **Design** | `doc/design/C6-client-design.puml:67-71, 125-129` · `doc/plans/C6-design.md:332-337` (client, display table) · contract `common/.../portal/contracts/IPatientFollowUpService.java:26, 38` |
| **Plan approved by** | Javier Villanueva Crespo, 2026-12-03 |

## Questions and answers
Every answer below was given by Javier on 03/12/2026 (he accepted the recommended option of each question).
- **Q1 – Versions (rule 9)?** **A:** In a separate first step: `client-c6-portal` from `1.1.0` to `1.3.0-SNAPSHOT`
  (`client/c6-portal/pom.xml:15` and root `dependencyManagement`, `pom.xml:73-74`) and `client-c1-access` from `1.2.14`
  to `1.2.15-SNAPSHOT` (`client/c1-access/pom.xml:15`), because `IU_Welcome` changes (precedent `UC04-client.md:40`).
  1.2.0 is left for UC03. To be confirmed by Ignacio (open question a).
- **Q2 – Button on the welcome screen?** **A:** *My follow-ups*, Alt+U, shown only with `USE_PATIENT_PORTAL` and a
  non-null action, in column 14; *Log out* moves to column 15 and `COLUMNS` (`IU_Welcome.java:33`) goes from 15 to 16.
  U is the only free letter of the label (L, V, M, C, I, P, O, F, A, W, D, R, G, Y and S are taken,
  `IU_Welcome.java:421-509`).
- **Q3 – How is `IU_Welcome` extended?** **A:** A new 18-argument constructor with `Runnable onPatientFollowUps` last;
  the 17-argument one (`IU_Welcome.java:408`) delegates to it with `null`, as UC04 did (`IU_Welcome.java:367`). The
  existing `IU_Welcome*Test` classes keep compiling unchanged.
- **Q4 – Window title and header?** **A:** `APPLICATION_TITLE + " - My Follow-ups"` and header label `My Follow-ups`
  (`C6-design.md:334`).
- **Q5 – Layout?** **A:** `JPanel` with `BorderLayout`, as `IU_PatientFeedback`: header in the north; follow-ups table
  (*Test type*, *Recurrence interval (months)*) in the centre; in the south a panel with two columns (needs table
  *Due date*, *Status* on the left; read-only `JTextArea` *Clinical guidelines* in a `JScrollPane` on the right) and
  below them the footer with *Back* (Alt+K) and the status label.
- **Q6 – Where do messages go?** **A:** "No follow-ups.", access denial and list errors in the status label (red for
  errors, as `IU_PatientFeedback.java:298-313`). "No open scheduling needs." in a label above the needs table. The
  guideline messages ("No clinical guidelines are available for this test type.", "Test type unavailable." and the
  unexpected error) inside the guidelines text area.
- **Q7 – Date format?** **A:** `dd/MM/yyyy` for `LocalDate` due dates.
- **Q8 – Texts of unexpected errors?** **A:** `loadData()`: "The follow-ups could not be loaded."; guideline lookup:
  "The clinical guidelines could not be loaded."; no `exception.getMessage()` appended (as Design's answer 8 for UC03, #276).
- **Q9 – `loadData()` fails without a denial?** **A:** Clear rows, selection, needs and guidelines, then show the error;
  a `ValidationException` (no linked patient) shows its own texts (as Design's answer 11 for UC03, #276).
- **Q10 – Access denial?** **A:** In `loadData()` or in the guideline lookup: clear everything and show the portal
  denial message ("Access denied: you do not have permission to use the patient portal.",
  `IU_PatientAppointments.java:36`); *Back* stays enabled (`C6-design.md:334`, "Reuse the portal access-denied
  handling"). Only non-denial guideline failures keep the schedule visible.
- **Q11 – Empty test type name?** **A:** Shown as returned (empty), no fallback to the id (`UC05-server.md` Q9, rule 5).
- **Q12 – `onSelectFollowUp` with `null` or an id not in the list?** **A:** Clear needs and guidelines, no server call.
  Guidelines are requested on every selection, no cache (each consultation is audited by C2).
- **Q13 – Public methods?** **A:** Only the three of the diagram (constructor, `loadData()`, `onSelectFollowUp(String)`)
  plus test accessors `getFollowUpsTable()`, `getNeedsTable()`, `getGuidelinesText()` and `getStatusMessage()`; every
  `show…` method is private (rule 4; accessors as `IU_PatientFeedback.java:343-374`).
- **Q14 – Steps?** **A:** Five steps (below), each checked with `-Djacoco.skip=true`; plan `doc/plans/UC05-client.md`.

### Already fixed by Design (no question)
- Screen *My Follow-ups*; selecting an order shows *Due date* and *Status* (**Booked** / **Pending**) and loads the
  guideline of its test type; changing rows clears the previous details; *Back* returns to the portal menu
  (`C6-design.md:334`).
- Display table (`C6-design.md:336-341`): empty list → "No follow-ups."; order with no open needs → "No open scheduling
  needs."; absent or blank guideline → "No clinical guidelines are available for this test type."; blank or unknown
  type id (`ValidationException` of the lookup) → "Test type unavailable.".
- Keep the selected schedule visible when only the guideline lookup fails (`C6-client-design.puml:125-129`).

## Design summary

```mermaid
sequenceDiagram
  participant P as Patient
  participant W as IU_Welcome
  participant U as IU_PatientFollowUps
  participant S as IPatientFollowUpService
  P->>W: My follow-ups (Alt+U)
  W->>U: new IU_PatientFollowUps(service, requester, onBack)
  U->>S: getMyFollowUps(requester)
  alt denied
    U-->>P: denial message, everything empty
  else empty
    U-->>P: No follow-ups.
  else list
    U-->>P: table Test type / Recurrence interval (months)
    P->>U: select row → onSelectFollowUp(orderId)
    U-->>P: needs Due date / Status (or No open scheduling needs.)
    U->>S: getClinicalGuidelines(requester, testTypeId)
    U-->>P: guideline text, or its empty / unavailable / error message (needs stay visible)
  end
```

## Files
| File | Action | What |
|---|---|---|
| `client/c6-portal/pom.xml` (line 15), `pom.xml` (lines 73-74), `client/c1-access/pom.xml` (line 15) | change | versions of Q1 (**rule 9, granted in Q1**, step 1) |
| `client/c6-portal/src/main/java/es/uclm/esi/iso2/client/portal/presentation/IU_PatientFollowUps.java` | create | the UC05 screen |
| `client/c1-access/src/main/java/es/uclm/esi/iso2/client/access/presentation/IU_Welcome.java` | change | 18-argument constructor, button *My follow-ups*, `COLUMNS` 16 |
| `client/c1-access/src/main/java/es/uclm/esi/iso2/client/Main.java` | change | `showPatientFollowUps(UserAccount)` and its action in `showWelcome` |
| `doc/plans/C6-context.md` | change | only the #278 line (line 65, rule 23) |
| `doc/plans/UC05-client.md` | change | ticks, *State for Adam*, *Status* |

Not changed: no `src/test` file (tests are Adam's, rule 17), no `doc/design/` file, `AGENTS.md`, `DECISIONS.md`,
`agents/`, `common`, `server/*`, `IU_PatientAppointments`, `IU_PatientFeedback`.

## Detailed specification

### `IU_PatientFollowUps` (`client/c6-portal`, package `es.uclm.esi.iso2.client.portal.presentation`)
- `public final class IU_PatientFollowUps extends JPanel` (as `IU_PatientFeedback.java:36`), `serialVersionUID`.
- Constants (`private static final`): `DUE_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")`, `ERROR_COLOR`
  `new Color(180, 0, 0)`, `TITLE = "My Follow-ups"`, `DENIED_MESSAGE` (Q10), `NO_FOLLOW_UPS = "No follow-ups."`,
  `NO_NEEDS = "No open scheduling needs."`, `NO_GUIDELINES = "No clinical guidelines are available for this test
  type."`, `TYPE_UNAVAILABLE = "Test type unavailable."`, `LOAD_FAILED = "The follow-ups could not be loaded."`,
  `GUIDELINES_FAILED = "The clinical guidelines could not be loaded."`, `BOOKED = "Booked"`, `PENDING = "Pending"`.
- Fields: `service`, `requester`, `onBack`; a `List<PatientFollowUpView>` of the shown rows; two non-editable table
  models (as `IU_PatientFeedback.java:52-56`) and `JTable`s; `lblNeeds`, `lblStatus`; `txtGuidelines` (not editable,
  line wrap).
- Constructor `IU_PatientFollowUps(IPatientFollowUpService service, String requester, Runnable onBack)`: builds the
  layout of Q5, single selection on the follow-ups table with a listener that (when not adjusting) calls
  `onSelectFollowUp` with the `orderId` of the selected row (or `null`), *Back* Alt+K runs `onBack`; ends with `loadData()`.
- `public void loadData()`: clears details; `getMyFollowUps(requester)` → empty or `null` → private `showNoFollowUps()`
  (status `NO_FOLLOW_UPS`); otherwise fill the rows (test type name as returned, Q11; interval as integer).
  `AccessDeniedException` → private `showAccessDenied()` (Q10); `ValidationException` → clear rows and private
  `showErrors(e.getErrors())`; `RuntimeException` → clear rows and `showErrors(List.of(LOAD_FAILED))` (Q8, Q9).
- `public void onSelectFollowUp(String orderId)`: clear needs, `lblNeeds` and guidelines; find the view with that id in
  the shown list; not found or `null` → return (Q12). Fill the needs table (`DUE_DATE.format(dueDate)`, `BOOKED` /
  `PENDING`) or set `lblNeeds` to `NO_NEEDS`. Then `getClinicalGuidelines(requester, view.getTestTypeId())`: present
  and not blank → text; empty or blank → `NO_GUIDELINES`; `AccessDeniedException` → `showAccessDenied()`;
  `ValidationException` → `TYPE_UNAVAILABLE`; `RuntimeException` → `GUIDELINES_FAILED`. Needs stay visible except on
  denial.
- Private `showAccessDenied()`: clear rows, list, needs, guidelines; status `"⚠ " + DENIED_MESSAGE` in red.
- Private `showErrors(List<String>)`: as `IU_PatientFeedback.java:298-301`.
- Accessors (Q13): `public JTable getFollowUpsTable()`, `public JTable getNeedsTable()`, `public String
  getGuidelinesText()`, `public String getStatusMessage()`.
- Javadoc in English on the class and every public member (rule 18). Class Javadoc: "Screen where a patient consults
  the follow-up examinations ordered for them, the scheduling needs still open of each one and the clinical guidelines
  of its test type (UC05, C6 1.3.0). It keeps the schedule visible when only the guidelines cannot be read."

### `IU_Welcome` (`client/c1-access`)
- `COLUMNS` 15 → 16. New public constructor with the 17 current arguments plus `Runnable onPatientFollowUps`, which
  holds the body now at line 408; the 17-argument constructor delegates with `null` and its Javadoc says so.
- After the *Incidents & surveys* block: if `onPatientFollowUps != null && hasPermission(permissions,
  USE_PATIENT_PORTAL)`, `JButton("My follow-ups")`, mnemonic `'U'`, `addButton(…, 14)`; `addButton(btnLogout, 15)`.

### `Main` (`client/c1-access`)
- Import `es.uclm.esi.iso2.client.portal.presentation.IU_PatientFollowUps`.
- In `showWelcome` (line 171) pass `() -> showPatientFollowUps(user)` as the last argument.
- After `showPatientFeedback` (line 244): `private void showPatientFollowUps(UserAccount user)` with
  `window.setTitle(APPLICATION_TITLE + " - My Follow-ups")` and `show(new IU_PatientFollowUps(patientFollowUpService,
  user.getUsername(), () -> showWelcome(userAccountRepository.findByUsername(user.getUsername()))))`. This uses the
  field of line 116, which was unused since #279.

## Steps
Tick each step with the hash of its commit. Each step is checked with
`mvn -B -ntp verify -Djacoco.skip=true -pl <module> -am 2>&1 | grep -E "Tests run:|FAIL|ERROR|WARN|BUILD|coverage checks" | grep -v " -- in "`.
No tests: they are Adam's (rule 17). Commits use Javier's identity, with no `Co-Authored-By` or tool signatures (rule 13).

| Step | What | Module | Type | Files |
|---|---|---|---|---|
| 1 | Versions | root, client-c6-portal, client-c1-access | build | 3 poms |
| 2 | Screen `IU_PatientFollowUps` | client-c6-portal | feat | `IU_PatientFollowUps.java` |
| 3 | Navigation from the welcome screen | client-c1-access | feat | `IU_Welcome.java`, `Main.java` |
| 4 | Context and maintenance report | doc | docs | `C6-context.md` |
| 5 | Hand over to Adam | doc | docs | `UC05-client.md` |

- [x] 1. (`3a04bc3`) **Build (rule 9, granted in Q1):** versions of Q1. Check: `mvn -B -ntp verify -Djacoco.skip=true` (whole
      reactor). Commit `build(UC05): versions of the follow-ups client (#278)`.
- [x] 2. (`b96a2ab`) **Screen:** create `IU_PatientFollowUps` as specified. Check with `-pl client/c6-portal -am`. Commit
      `feat(UC05): follow-ups screen of the patient portal (#278)`.
- [x] 3. (`be3000d`) **Navigation:** change `IU_Welcome` and `Main` as specified. Check with `-pl client/c1-access -am` (the
      existing `IU_Welcome*Test` must pass unchanged). Commit `feat(UC05): open the follow-ups from the welcome screen (#278)`.
- [x] 4. (`897e781`) **Context:** `doc/plans/C6-context.md:65` →
      `| #278 UC05 – Client (C6 v1.3.0) | \`feature/UC05-client\` | implemented; tests pending (Adam) |`. Then run
      `mvn -B -Pmaintenance clean verify -Djacoco.skip=true` and check `target/pmd.xml`, `target/cpd.xml` and
      `target/spotbugsXml.xml` of `client/c6-portal` and `client/c1-access`; write any new finding in *Risks* (the
      `UnusedPrivateField` on `Main.patientFollowUpService` should be gone). Commit
      `docs(UC05): state of the client sub-issue in the C6 context (#278)`.
- [x] 5. **Hand over to Adam:** fill *State for Adam* with the hashes and update *Status*; no push (rule 8). Commit
      `docs(UC05): state for the client tests (#278)`.

If a step does not go as planned, stop and re-plan with Javier (cycle step 6).

## Risks
- Versions are provisional (open question a); `client-c1-access` 1.2.15 may collide with another client branch that
  touches `IU_Welcome` (UC03 client #275); only step 1 would change.
- `IU_Welcome` gets an 18th constructor argument; UC03 client will add another one, so the two branches conflict in
  `IU_Welcome` and `Main.showWelcome` (simple merge).
- CPD may report the table/status code as duplicated with `IU_PatientFeedback`/`IU_PatientAppointments`; write it in
  the pull request (rule 24), do not refactor other classes (rule 2).
- Without a follow-up seed (`UC05-server.md` Q15) the manual demo shows "No follow-ups." until a follow-up is ordered
  with UC07.
- Coverage of `client-c6-portal` and `client-c1-access` (D-033) drops until Adam's tests exist; full `mvn -B verify`
  is expected to fail on it.
- Maintenance report of step 4 (`mvn -B -Pmaintenance clean verify -Djacoco.skip=true`, green, 03/12/2026), modules
  `client-c6-portal` and `client-c1-access`: PMD no violations (the `UnusedPrivateField` on
  `Main.patientFollowUpService` is gone); SpotBugs two `EI_EXPOSE_REP` in `IU_PatientFollowUps`
  (`getFollowUpsTable()` line 249, `getNeedsTable()` line 258, the test accessors of Q13), none in `client-c1-access`;
  CPD one block of 54 lines between `IU_PatientAppointments:264-317` and `IU_PatientFeedback:278-331`, none involving
  `IU_PatientFollowUps` or `client-c1-access`.

## State for Adam
**Done (steps 1-5, no tests, nothing pushed):** the client of UC05 is implemented on `feature/UC05-client`. Commits:
`3a04bc3` (versions in the poms), `b96a2ab` (screen), `be3000d` (navigation), `897e781` (C6 context), `db40827` (fix:
long guidelines open at the beginning). `develop` is merged into the branch (`80c8c9c`).

**Modules and classes**
- `client/c6-portal` (`client-c6-portal` 1.3.0-SNAPSHOT): `IU_PatientFollowUps extends JPanel`. Constructor
  `(IPatientFollowUpService, String requester, Runnable onBack)`, which calls `loadData()` itself; public methods
  `loadData()` and `onSelectFollowUp(String orderId)`.
- Accessors: `getFollowUpsTable()` (*Test type*, *Recurrence interval (months)*), `getNeedsTable()` (*Due date*,
  *Status*), `getGuidelinesText()`, `getStatusMessage()` (errors start with "⚠ "). The "No open scheduling needs."
  label, the guidelines text area and *Back* have no accessor: reach them through the component tree.
- `client/c1-access` (`client-c1-access` 1.2.15-SNAPSHOT): 18-argument `IU_Welcome` constructor with
  `Runnable onPatientFollowUps` last; `Main.showPatientFollowUps` opens the screen.

**Build:** the full `mvn verify` fails only on the coverage of `client-c6-portal` (lines 0.70 of 0.80, branches 0.56 of
0.70) until the tests exist; the modules after it in the reactor were not reached.

## Cases to cover
Expected results come only from #277, `C6-design.md:332-341`, `C6-client-design.puml:125-129` and Q1–Q14. No test is
written by the implementation agent (rule 17). Use a fake `IPatientFollowUpService`.
- **loadData:** list with several orders (rows in the given order, name and interval shown; empty name shown empty);
  empty list and `null` → "No follow-ups."; `AccessDeniedException` → denial message, tables empty;
  `ValidationException` → its texts, tables empty; `RuntimeException` → "The follow-ups could not be loaded.", previous
  rows cleared.
- **Selection:** order with needs (`dd/MM/yyyy`, *Booked* / *Pending*); order with no needs → "No open scheduling
  needs."; `null` or unknown id → details cleared and no guideline call; changing rows clears the previous needs and
  guideline.
- **Guidelines:** text shown; empty optional and blank text → "No clinical guidelines are available for this test
  type."; `ValidationException` → "Test type unavailable." with needs kept; `RuntimeException` → "The clinical
  guidelines could not be loaded." with needs kept; `AccessDeniedException` → denial message, everything cleared.
- **Long guidelines:** a text longer than the visible area is shown from its beginning (caret position 0 of the
  text area), also after selecting another row.
- **Welcome:** *My follow-ups* (Alt+U) shown with `USE_PATIENT_PORTAL` and non-null action; hidden without the
  permission or with `null`; the 17-argument constructor shows no such button; the action runs on click.

## Verification
- [x] Every acceptance criterion of #278 covered by `doc/testing/test-cases/UC05-client-test-design.md` (32 cases: 28 in
      `IU_PatientFollowUpsTest` + 4 in `IU_WelcomePatientFollowUpsTest`).
- [ ] `mvn -B -ntp clean verify` is green across the whole reactor: `client-c6-portal` passes 90/90 (28/28 in
      `IU_PatientFollowUpsTest`; JaCoCo 97.1% lines / 79.8% branches); `client-c1-access` passes 141/142 (JaCoCo 80.4%
      lines / 91.5% branches) with 1 defect in `IU_Welcome.java:559` (`"My follow-ups"` instead of `"My Follow-ups"`,
      Design #279 #13, failing `TC05C-23`).
- [x] `mvn -B -ntp -Pmaintenance verify` shows no new finding in `client-c6-portal` (0 PMD, 1 pre-existing CPD, 2
      pre-existing SpotBugs `EI_EXPOSE_REP`) or `client-c1-access` (0 PMD, 0 CPD, 0 SpotBugs).
- [ ] Manual check in the application with a patient user (button, empty list, follow-up selection, denial — E-27).

## Status
- **In progress:** nothing
- **Next step:** Javier fixes `IU_Welcome.java:559` (`"My follow-ups"` → `"My Follow-ups"`, Design #279 #13), then re-run
  full `mvn -B -ntp clean verify` and run the E-27 visual manual verification before opening the PR.
- **Open questions:** (a) to Ignacio: versions `client-c6-portal` 1.3.0-SNAPSHOT and `client-c1-access`
  1.2.15-SNAPSHOT.
- **Last update:** 04/12/2026, Adam (tests written; 1 defect pending in `IU_Welcome.java:559`)
