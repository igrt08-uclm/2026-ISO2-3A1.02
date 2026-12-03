# Plan – UC12 discharge – Client (#281)

> Self-contained plan: it names every file, public signature, user-facing text and command. Nothing is left to deduce.
> No tests: they are Adam's (rule 17). Do not touch `agents/`, `client/c1-access`, `src/test`, `doc/design/` or
> `doc/plans/UC12-client.md` (an older iteration).

| | |
|---|---|
| **Sub-issue** | #281 *UC12 – Client (C3 v1.1.0)* · branch `feature/UC12-discharge-client` (from `feature/UC12-discharge-server`, `36ed928`) |
| **Use case** | #280 *UC12 – Manage patient demographic data (discharge)* · component C3 1.1.0 · `client-c3-patients` `1.1.0-SNAPSHOT` |
| **Specification** | #280, #281; `doc/plans/C3-context.md`; `doc/plans/UC12-discharge-server.md` (server texts, lines 123-135) |
| **Design** | `doc/plans/C3-design.md:117` and `:151-159` (table `IU_ManagePatients (C3 client 1.1.0)`) · `doc/design/C3-client-design.puml:26` (`onDischarge`) and note N2 (`:53-58`) · `doc/analysis/UC12-manage-patients-sequence.puml:54-98` (msgs 15, 15a, 15b, 17b, 18a, 18b, 25a, 30) · contract `IPatientService.dischargePatient(String requester, String patientId) : DischargeResult throws AccessDeniedException, ValidationException` (`common.patients.contracts`) |
| **Plan approved by** | Javier Villanueva Crespo, 2026-12-03 |

## Questions and answers
Every answer below was given by Javier on 03/12/2026 (he accepted the recommended option of each question).
- **Q1 – How is an inactive patient shown?** **A:** A 4th table column `Status` with the values `Active` or `Inactive`
  (`Patient.isActive()`). The table goes from 3 to 4 columns (`IU_ManagePatients.java:69-70`); `C3-design.md:155`.
- **Q2 – Where is the button?** **A:** `Discharge`, in the button panel of the form, to the left of `Save`
  (`IU_ManagePatients.java:476-477`).
- **Q3 – Mnemonic?** **A:** Alt+C (`btnDischarge.setMnemonic('C')`). Taken: H, B, N, S and, in labels, I, A, F, D, X,
  R, O, E.
- **Q4 – When is the button enabled?** **A:** Only when the screen is not denied, a patient is selected and that patient
  is active; computed in `updateControls()` (`IU_ManagePatients.java:418-430`).
- **Q5 – Unsaved changes in the form?** **A:** `onDischarge` first calls the existing `confirmDiscard()` (question
  `"Discard the unsaved changes?"`); if the user cancels, nothing else happens. Then it asks the discharge confirmation.
- **Q6 – How are the server errors joined?** **A:** As the design (`C3-design.md:158`, C7 precedent
  `IU_RecordExecution.java:381`): `ERROR_ICON` + `String.join("; ", errors)`, through `showOperationResultError`. A new
  private helper is used only by the discharge; `showValidationErrors` (`:198-200`) does not change.
- **Q7 – Format of the ids in the success text?** **A:** Joined with `", "`.
- **Q8 – After a successful discharge?** **A:** `onSearch(txtSearch.getText())`, then `select(patientId)` (the patient
  shows `Inactive` and the button is disabled), then the success text in green.
- **Q9 – `onDischarge(id)` with an id that is not in the shown list?** **A:** It is sent anyway; the confirmation text
  uses the id in place of the full name. The server answers `"There is no patient with the id " + id`, shown as it is.
- **Q10 – Is the form (Save) locked for an inactive patient?** **A:** No. `C3-design.md:117`: the rest of the screen
  does not change; the server keeps `active` when it modifies (`PatientService.java:195`).

Settled from the files (no question): `Main.java:95-96` already builds `PatientService` with C4 and C5 (#282), so
`client/c1-access` is not touched and its version does not change. The access-denied path reuses `accessDenied()`
(`IU_ManagePatients.java:394-398`, text `"You do not have permission to manage patients."`), as
`C3-design.md:159` says. The search already returns inactive patients (`InMemoryPatientRepository.java:31-34`).

## Design summary (what the code does)

```mermaid
flowchart TD
  B[Button Discharge, Alt+C<br/>enabled: not denied + selected + active] --> O[onDischarge patientId]
  O --> D{confirmDiscard<br/>unsaved changes?}
  D -- cancelled --> X[nothing happens]
  D -- ok --> C{confirm.test<br/>Discharge patient ...?}
  C -- declined, msg 15b --> X
  C -- accepted --> S[service.dischargePatient requester, patientId]
  S -- DischargeResult, msg 30 --> R[onSearch txtSearch text<br/>select patientId<br/>green success text]
  S -- AccessDeniedException, msg 17b --> A[accessDenied: everything disabled, Back enabled]
  S -- ValidationException, msgs 18a 18b 25a --> E[red: ⚠ errors joined with '; ']
```

## Files
| File | Action | What |
|---|---|---|
| `pom.xml` | change | `client-c3-patients` `1.0.0` → `1.1.0-SNAPSHOT` in `dependencyManagement` (`pom.xml:83-84`) (rule 9) |
| `client/c3-patients/pom.xml` | change | own `<version>` `1.0.0` → `1.1.0-SNAPSHOT` (`client/c3-patients/pom.xml:15`) (rule 9) |
| `client/c3-patients/src/main/java/es/uclm/esi/iso2/client/patients/presentation/IU_ManagePatients.java` | change | column `Status` (Q1); button `Discharge` and `onDischarge` (Q2-Q9); Javadoc |
| `doc/plans/C3-context.md` | change | only the line of #281 (`C3-context.md:37`, rule 23) |
| `doc/plans/UC12-discharge-client.md` | change | this plan: ticks, *State for Adam*, *Status* |

## Steps
Tick each step with the hash of its commit. Each step is one commit and must compile. No tests (rule 17); no push.
Check of every code step (test compilation is skipped because the five `FakePatientService` under `src/test` do not
implement `dischargePatient` yet):

```
mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true -pl client/c3-patients -am
```

It must end with `BUILD SUCCESS`. If it fails twice, stop and report; do not change the plan.

| Step | What | Module | Type | Files |
|---|---|---|---|---|
| 1 | Versions (rule 9) | root, client-c3-patients | build | `pom.xml`, `client/c3-patients/pom.xml` |
| 2 | Column `Status` | client-c3-patients | feat | `IU_ManagePatients.java` |
| 3 | Button `Discharge` and `onDischarge` | client-c3-patients | feat | `IU_ManagePatients.java` |
| 4 | Context line of #281 | doc | docs | `doc/plans/C3-context.md` |
| 5 | Hand over to Adam (no push) | doc | docs | this plan |

- [x] 1. **Build (rule 9).** (`d58a171`)
  - `pom.xml`, inside `<dependencyManagement>`, the dependency with `<artifactId>client-c3-patients</artifactId>`
    (line 83): change `<version>1.0.0</version>` (line 84) to `<version>1.1.0-SNAPSHOT</version>`.
  - `client/c3-patients/pom.xml` line 15: change `<version>1.0.0</version>` to `<version>1.1.0-SNAPSHOT</version>`.
    Do not change the parent version (`0.7.0`, line 10) nor any other pom.
  - Check: the command above.
  - Commit: `build(UC12): version of the patients client for the discharge (#281)`

- [x] 2. **client – column `Status` (Q1).** (`2b47139`) In `IU_ManagePatients.java`:
  - Add two constants after `SUCCESS_ICON` (line 57):
    ```java
    private static final String ACTIVE = "Active";
    private static final String INACTIVE = "Inactive";
    ```
  - Table model (line 70): the header array becomes
    `new String[] {"Identifier", "Full name", "Date of birth", "Status"}`.
  - `displayPatients` (lines 181-195): the row added for each patient becomes
    ```java
    tableModel.addRow(new Object[] {patient.getIdentifier(), patient.getFullName(),
            patient.getDateOfBirth().format(DATE_FORMAT), patient.isActive() ? ACTIVE : INACTIVE});
    ```
    Update its Javadoc to: `/** Shows the patients in the table, in the order they come, with whether each one is active, and none selected. */`
  - Nothing else changes in this step.
  - Check: the command above.
  - Commit: `feat(UC12): show whether each patient is active (#281)`

- [x] 3. **client – button `Discharge` and `onDischarge` (Q2-Q9).** (`266228b`) In `IU_ManagePatients.java`:
  - Imports, in alphabetical order with the existing ones: `es.uclm.esi.iso2.common.patients.domain.DischargeResult`
    (right after the `IPatientService` import, before `...domain.Patient`) and `javax.swing.Box` (right after
    `javax.swing.BorderFactory`).
  - Class Javadoc (lines 47-52): replace with
    ```java
    /**
     * Screen of UC12: the Admissions staff search for patients, register a new patient, modify the demographic data of
     * the one that is selected, or discharge it. The search and the table are at the left (the table shows whether each
     * patient is active) and the form at the right. A discharge asks for confirmation; the server deactivates the
     * patient and cancels its scheduled appointments, waitlist entries and pending scheduling needs. Every operation
     * goes to the server with the username of the requester, and the server checks the permission
     * {@code MANAGE_PATIENTS}.
     */
    ```
  - Field, right after `btnSave` (line 90): `private final JButton btnDischarge = new JButton("Discharge");`
  - Constructor, right after `btnSave.addActionListener(...)` (line 129):
    ```java
    btnDischarge.setMnemonic('C');
    btnDischarge.addActionListener(event -> {
        Patient selected = selectedPatient();
        if (selected != null) {
            onDischarge(selected.getPatientId());
        }
    });
    ```
  - `buildForm` (lines 476-477): the button panel becomes, in this order,
    ```java
    JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0));
    buttons.add(btnDischarge);
    buttons.add(Box.createHorizontalStrut(8));
    buttons.add(btnSave);
    ```
  - New public method, placed right after `onSavePatient` (ends at line 314):
    ```java
    /**
     * Discharges a patient (UC12): if the form has unsaved changes, it first asks whether to discard them; then it asks
     * for confirmation and, only if the user accepts, asks the server to discharge the patient. On success the list is
     * searched again with the same text, the patient is selected and the cancelled appointments are shown in green; if
     * the server rejects it, its errors are shown in red as they come. If the user declines, nothing is sent.
     *
     * @param patientId the id of the patient to discharge; if it is not in the list that is shown, the confirmation
     *        uses the id in place of the full name and the server decides
     */
    public void onDischarge(String patientId) {
        if (!confirmDiscard()) {
            return;
        }
        Patient shown = patients.stream().filter(patient -> patient.getPatientId().equals(patientId)).findFirst()
                .orElse(null);
        String name = shown == null ? patientId : shown.getFullName();
        if (!confirm.test("Discharge patient " + name + " (" + patientId + ")? Their scheduled appointments, waitlist"
                + " entries and pending scheduling needs will be cancelled. This cannot be undone.")) {
            return;
        }
        try {
            DischargeResult result = service.dischargePatient(requester, patientId);
            onSearch(txtSearch.getText());
            select(patientId);
            showOperationResultSuccess(dischargeMessage(patientId, result.getCancelledAppointmentIds()));
        } catch (AccessDeniedException exception) {
            accessDenied();
        } catch (ValidationException exception) {
            showDischargeErrors(exception.getErrors());
        }
    }
    ```
  - Two new private helpers, right after `onDischarge`:
    ```java
    /** The success text of a discharge, with the cancelled appointments joined with commas, or none. */
    private static String dischargeMessage(String patientId, List<String> cancelledAppointmentIds) {
        return cancelledAppointmentIds.isEmpty()
                ? "Patient " + patientId + " discharged. They had no scheduled appointments."
                : "Patient " + patientId + " discharged. Cancelled appointments: "
                        + String.join(", ", cancelledAppointmentIds) + ".";
    }

    /** Shows the errors of a rejected discharge in red, as the server gives them, joined with semicolons. */
    private void showDischargeErrors(List<String> errors) {
        showOperationResultError(String.join("; ", errors));
    }
    ```
  - `updateControls` (lines 418-430): replace the body with the same lines plus the discharge button:
    ```java
    boolean enabled = !denied;
    Patient selected = selectedPatient();
    txtSearch.setEnabled(enabled);
    btnSearch.setEnabled(enabled);
    btnNew.setEnabled(enabled);
    btnSave.setEnabled(enabled);
    btnDischarge.setEnabled(enabled && selected != null && selected.isActive());
    table.setEnabled(enabled);
    txtIdentifier.setEnabled(enabled && selected == null);
    ```
    followed by the existing `for` loop unchanged. Update its Javadoc to:
    `/** The identifier can only be written for a new patient; only an active selected patient can be discharged; everything stops if the permission is denied. */`
  - Texts must be exactly the ones above (they come from `C3-design.md:156-158`). Do not catch other exceptions (as
    `onSavePatient`). Do not change `showValidationErrors`, `accessDenied`, `Main` or any other class.
  - Check: the command above.
  - Commit: `feat(UC12): discharge the selected patient (#281)`

- [x] 4. **Context (rule 23).** (`5936e3b`) `doc/plans/C3-context.md` line 37 becomes
  `| #281 UC12 – Client (C3 v1.1.0) | `feature/UC12-discharge-client` | implementation done; tests pending (Adam) |`.
  No other line changes.
  - Commit: `docs(UC12): state of the discharge client in the C3 context (#281)`

- [x] 5. **Hand over to Adam (no push).** (`7340280`) Tick steps 1-4 with their hashes, update *State for Adam* (commits, last build
  result) and *Status*. Do not push.
  - Commit: `docs(UC12): state for the tests of the discharge client (#281)`

## Risks
- `IU_ManagePatientsTest` TC12C-01 (`IU_ManagePatientsTest.java:173`) expects three columns; it fails until Adam updates
  it to four.
- The test sources of `client/c3-patients`, `client/c4-orders` (two), `server/c4` and `server/c5` do not compile until
  Adam adds `dischargePatient` to their `FakePatientService`; the full build is red until then.
- `pom.xml` `dependencyManagement` is also changed by other Iteration 8 branches (`common`, `server-c3-patients`):
  likely conflict on merge. Versions to be confirmed by Ignacio.

## State for Adam
- **Branch & status:** `feature/UC12-discharge-client` (local, not pushed; branched from `feature/UC12-discharge-server`, `36ed928`). Production implementation of `IU_ManagePatients` (`Status` column, `Discharge` button, `onDischarge`) and `doc/plans/C3-context.md` (#281 line) are complete; no files under `src/test`, `client/c1-access`, `agents/`, or `doc/design/` were touched (rules 17 and 23).
- **Implementation commits:**
  - `d58a171` — `build(UC12): version of the patients client for the discharge (#281)`
  - `2b47139` — `feat(UC12): show whether each patient is active (#281)`
  - `266228b` — `feat(UC12): discharge the selected patient (#281)`
  - `5936e3b` — `docs(UC12): state of the discharge client in the C3 context (#281)`
- **Last build result:** `mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true -pl client/c3-patients -am` → **BUILD SUCCESS** (`radiodiagnostics` 0.7.0, `common` 1.21.0-SNAPSHOT, `client-c3-patients` 1.1.0-SNAPSHOT). Test compilation is skipped until the five `FakePatientService` test doubles implement `dischargePatient`.

**Modules and classes**
- `client/c3-patients` (`client-c3-patients` 1.1.0-SNAPSHOT), package `es.uclm.esi.iso2.client.patients.presentation`,
  `IU_ManagePatients extends JPanel`. Constructor unchanged: `IU_ManagePatients(IPatientService, String requester,
  Predicate<String> confirm, Runnable onBack)`. New public method `onDischarge(String patientId)`.
- The table now has **4 columns**: `Identifier`, `Full name`, `Date of birth`, `Status` (`Active` / `Inactive`).
  TC12C-01 must be updated.
- New button `Discharge` (Alt+C), left of `Save`; it calls `onDischarge` with the selected patient's id.
- Test doubles: the five `FakePatientService` (client c3, client c4-orders x2, server c4, server c5) do not implement
  `dischargePatient`; the test sources do not compile until it is added (it must return a `DischargeResult` or throw
  `AccessDeniedException` / `ValidationException`). `DischargeResult(Patient, List<String> appointments,
  List<String> waitlistEntries, List<String> needs)` accepts `null` lists.

**Behaviour (Q1-Q10)**
- Button enabled only when not denied, a patient is selected and it is active; disabled with no selection, with an
  inactive patient and after an access denial.
- `onDischarge`: unsaved changes → `"Discard the unsaved changes?"` first (cancel → nothing); then the confirmation of
  `C3-design.md:156` (with the id in place of the name if the id is not in the list); declined → no call to the
  service, nothing changes.
- Success: list searched again with the search text, the patient selected (now `Inactive`, button disabled), green
  `"✔ Patient <id> discharged. Cancelled appointments: <id1>, <id2>."` or
  `"✔ Patient <id> discharged. They had no scheduled appointments."` (only appointments are listed; waitlist entries
  and needs are not shown).
- `ValidationException` → red `"⚠ "` + errors joined with `"; "`, as the server gives them; `AccessDeniedException` →
  `"⚠ You do not have permission to manage patients."`, every input disabled, `Back` enabled.

**Build**
- Per module while tests are missing: `mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true -pl client/c3-patients -am`.
- After Adam's commit: full `mvn -B -ntp verify` (D-033 coverage). Before the PR: `mvn -B -Pmaintenance clean verify`
  (rule 24) with no new findings in `target/cpd.xml`, `target/pmd.xml`, `target/spotbugsXml.xml`.

**Do not touch:** production code, poms, `AGENTS.md`, `DECISIONS.md`, `agents/`, `doc/design/`. If a test finds a
defect, report it in the pull request.

## Cases to cover
Expected texts come only from `C3-design.md:151-159` and the server texts of `doc/plans/UC12-discharge-server.md:123-135`.
- Table: active and inactive patients (column `Status`), empty list.
- Enabled state of `Discharge`: no selection, active selected, inactive selected, after access denial, after a
  successful discharge.
- Confirmation: accepted / declined (service never called); unsaved changes with discard cancelled (no confirmation of
  discharge, no call) and accepted; id not in the list (text uses the id).
- Success: with zero, one and several cancelled appointments (separator `", "`); patient reselected and shown
  `Inactive`; search text kept.
- Server rejections: patient not found, already discharged, blank id, cancellation failed (text with reason), several
  errors joined with `"; "`; access denied (inputs disabled, `Back` enabled).
- Mnemonic Alt+C on `Discharge`; existing behaviour of search, save and back unchanged.

## Verification
- [x] Every acceptance criterion of #281 and the alternatives of #280: confirmation required, declined changes nothing,
      not found / already inactive / no permission / cancellation failed rejected with their reason, nothing deleted,
      no reactivation.
- [x] `client/c1-access` and `agents/` untouched; only the #281 line of `C3-context.md` changed (rule 23).
- [x] Check of each code step green; full `mvn -B -ntp clean verify` green after Adam's commit (135 tests in
      `client-c3-patients`, 0 failures; `IU_ManagePatients` coverage: 99.4% lines, 94.7% branches).
- [x] `mvn -B -ntp -Pmaintenance clean verify` before the pull request (rule 24): 0 CPD duplications, 0 PMD
      violations and 0 SpotBugs findings in `client/c3-patients`.

## Status
- **In progress:** nothing.
- **Next step:** Manual verification in the running app with screenshots (E-27), push `feature/UC12-discharge-client` and open the pull request to `develop`.
- **Open questions:** (1) Ignacio: `client-c3-patients` `1.1.0-SNAPSHOT` and `client-c1-access` unchanged (1.2.14);
  (2) Design (Denis): 8 open questions on #281 (kept unasserted in `doc/testing/test-cases/UC12-discharge-client-test-design.md` §5);
  (3) Design (Denis and Marcos): Q5 of the server plan (`PATIENT_ACCESS_DENIED` vs `ACCESS_DENIED`), no effect on the
  client.
- **Last update:** 03/12/2026, Adam (tests, test design, verify and `-Pmaintenance` green)
