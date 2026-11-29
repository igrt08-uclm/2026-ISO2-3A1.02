# Plan – UC04 – Client (#191)

| | |
|---|---|
| **Sub-issue** | #191 *UC04 – Client (C6 v1.1.0)* · branch `feature/UC04-client` (from `feature/UC04-server`, `26b529b`) |
| **Use case** | #190 *UC04* · component C6 1.1.0 (`agents/components.md:39`) · `client-c6-portal` `1.1.0-SNAPSHOT` |
| **Specification** | #191, #190; `doc/plans/C6-context.md`; `doc/plans/UC04-server.md`; `doc/plans/UC01-client.md` |
| **Design** | `doc/design/C6-client-design.puml:42-52, 82-88` (note N2) · `doc/plans/C6-design.md` (lines 160-169, rules 212-221, *User-facing texts* 235-239) · contract `IPatientFeedbackService` (`common.portal.contracts`) · `doc/analysis/UC04-patient-feedback-sequence.puml` |
| **Plan approved by** | Javier Villanueva Crespo, 2026-11-29 |

## Questions and answers
Every answer below was given by Javier on 29/11/2026 (he accepted the recommended option of each question).
- **Q1 – Where is the screen opened?** **A:** A new button *Incidents & surveys* (Alt+S) on `IU_Welcome`, shown only
  with `USE_PATIENT_PORTAL` and a non-null action (as UC01, `IU_Welcome.java:413-415`); column 13, *Log out* moves to
  column 14 and `COLUMNS` (`IU_Welcome.java:32`) goes from 13 to 14. Window title
  `APPLICATION_TITLE + " - Incident Reports & Satisfaction Surveys"`. Not from `IU_PatientAppointments`, which lists only
  upcoming appointments (`C6-design.md:202`) while surveys are for past ones. S is free (L, V, M, C, I, P, O, F, A, W,
  D, R and Y are taken).
- **Q2 – Layout of the two forms?** **A:** One screen, as `IU_PatientAppointments`: `JPanel` with `BorderLayout`; header
  label with the title `Incident Reports & Satisfaction Surveys`; the table in the centre; below it a `JTabbedPane` with
  the tabs *Incident report* and *Satisfaction survey* (`C6-design.md:237`, "tab/section"); under the tabs a common bar
  with *Back* and the status label (green for success, red for errors). No dialogs; `loadData` stays `void`.
- **Q3 – Rating controls?** **A:** One `JComboBox` per `SurveyAspect` with the options empty, 1, 2, 3, 4, 5, starting
  empty; an empty choice is sent as `null` in the map, so the server answers "A rating for every aspect is required"
  (`C6-design.md:217`). No client-side validation (as UC01 Q6).
- **Q4 – Description and Comments?** **A:** A `JTextArea` inside a `JScrollPane` each, no length limit in the client
  (the server checks 1000 characters, `C6-design.md:213, 219`).
- **Q5 – When are the submit buttons enabled?** **A:** Only with a row selected; never disabled by the status or the
  date of the appointment (the server decides). After an access denial both are disabled and *Back* stays enabled (as
  UC01 Q5, `C6-design.md:239`).
- **Q6 – Mnemonics?** **A:** *Submit incident report* Alt+I, *Submit satisfaction survey* Alt+S, *Back* Alt+K (as C5 and
  UC01).
- **Q7 – Values of the column Status?** **A:** The name of the enum as it is (`BOOKED`, `RESCHEDULED`, `CANCELLED`,
  `EXECUTED`); open question to Design.
- **Q8 – After a submission?** **A:** On success the submitted form is emptied (text cleared, combos back to empty), the
  list is reloaded and the confirmation of `C6-design.md:238` is shown; if the reload fails, the text of
  `C6-design.md:239` is shown. On failure the fields are kept and the errors of the server are shown in red as they are.
- **Q9 – Accessors for the tests?** **A:** `getAppointmentsTable()`, `getStatusMessage()`, `getIncidentButton()` and
  `getSurveyButton()` (as UC01 Q9).
- **Q10 – Steps and versions?** **A:** Five steps (below): `client-c6-portal` `1.1.0-SNAPSHOT` and `client-c1-access`
  `1.2.13-SNAPSHOT` (1.2.12 is taken by the client of UC09); the dependencies of `client-c1-access` on `server-c6-portal`
  and `client-c6-portal` already exist (`client/c1-access/pom.xml:64`). Versions to confirm with Ignacio.

## Design summary (what the code does)
- `loadData()`: `getMyAppointments(requester)` → `showAppointments` (columns `ID`, `Date & Time` as `dd/MM/yyyy HH:mm`,
  `Test Type`, `Room`, `Status`, in the order the server gives) or `showNoAppointments`
  (`"You have no appointments available for feedback."`); `AccessDeniedException` → `showAccessDenied`;
  `ValidationException` → `showErrors(getErrors())` (for example no linked patient).
- `onSubmitIncidentReport(id, description)`: `submitIncidentReport` → empty the incident form → reload →
  `"Incident report " + reportId + " submitted."`.
- `onSubmitSatisfactionSurvey(id, ratings, comments)`: `submitSatisfactionSurvey` → empty the survey form → reload →
  `"Satisfaction survey " + surveyId + " submitted. Thank you for your feedback."`.
- Any submission: if the reload fails, `"Feedback submitted, but the appointment list could not be refreshed."`;
  `ValidationException` → its errors in red, fields kept; `AccessDeniedException` → `showAccessDenied`
  (`"Access denied: you do not have permission to use the patient portal."`).
- The buttons read the selected row id, the text areas and the combos, and call the two public `onSubmit…` methods.

```mermaid
flowchart LR
  W[IU_Welcome: Incidents & surveys, Alt+S, USE_PATIENT_PORTAL] --> M[Main.showPatientFeedback]
  M --> U[IU_PatientFeedback]
  U --> T[Table of all own appointments]
  U --> I[Tab Incident report: Description]
  U --> V[Tab Satisfaction survey: 4 combos + Comments]
  U -->|getMyAppointments / submitIncidentReport / submitSatisfactionSurvey| S[IPatientFeedbackService]
  S -.implemented by.-> P[PatientFeedbackService, server-c6-portal]
  U -->|onBack| W
```

## Files
| File | Action | What |
|---|---|---|
| `pom.xml` | change | `client-c6-portal` `1.1.0-SNAPSHOT` in `dependencyManagement` (`pom.xml:73-74`) (rule 9, Q10) |
| `client/c6-portal/pom.xml` | change | version `1.1.0-SNAPSHOT` (rule 9, Q10) |
| `client/c1-access/pom.xml` | change | version `1.2.13-SNAPSHOT` (rule 9, Q10) |
| `client/c6-portal/.../client/portal/presentation/IU_PatientFeedback.java` | create | the screen, with Javadoc (Q2-Q9) |
| `client/c1-access/.../access/presentation/IU_Welcome.java` | change | 15-parameter constructor with `onPatientFeedback`, button *Incidents & surveys* (Q1); the 14-parameter one delegates with `null` |
| `client/c1-access/.../client/Main.java` | change | `PatientFeedbackService` with its short constructor (`PatientFeedbackService.java:87`), `showPatientFeedback` and the new `IU_Welcome` call |
| `doc/plans/C6-context.md` | change | only the line of #191 (`C6-context.md:52`, rule 23) |

## Steps
Tick each step with the hash of its commit. No tests: they are Adam's (rule 17). Check each step with
`mvn -B -ntp verify -Djacoco.skip=true -pl client/c1-access -am` (the coverage of `common` is red until Adam's tests,
`doc/plans/UC04-server.md`, *State for Adam*).

| Step | What | Module | Type | Files |
|---|---|---|---|---|
| 1 | Versions (rule 9, Q10) | root, client | build | `pom.xml`, `client/c6-portal/pom.xml`, `client/c1-access/pom.xml` |
| 2 | Screen `IU_PatientFeedback` | client-c6-portal | feat | `IU_PatientFeedback.java` |
| 3 | Navigation from the welcome screen | client-c1-access | feat | `IU_Welcome.java`, `Main.java` |
| 4 | Context line of #191 | doc | docs | `doc/plans/C6-context.md` |
| 5 | Hand over to Adam (no push) | doc | docs | this plan |

- [x] 1. **Build (rule 9, Q10):** `client-c6-portal` `1.1.0-SNAPSHOT` (its pom and the root `dependencyManagement`) and
      `client-c1-access` `1.2.13-SNAPSHOT`. Commit `build(UC04): versions of the patient feedback client (#191)`. (`46cae09`)
- [x] 2. **client – screen:** `IU_PatientFeedback` in `es.uclm.esi.iso2.client.portal.presentation` with the
      constructor and the eight public methods of the design (`C6-client-design.puml:43-51`), the tabs of Q2, the
      controls of Q3-Q4, the enabled states of Q5, the mnemonics of Q6, the column of Q7, the behaviour of Q8 and the
      accessors of Q9, with Javadoc in English (rule 18). Commit `feat(UC04): screen of the incident reports and surveys (#191)`. (`f4400b3`)
- [x] 3. **client – navigation:** the new `IU_Welcome` constructor and button (Q1), and in `Main` the
      `PatientFeedbackService`, `showPatientFeedback` and the call. Commit
      `feat(UC04): open the incident reports and surveys from the welcome screen (#191)`. (`738a730`)
- [x] 4. **Context:** the #191 line of `doc/plans/C6-context.md`. Commit
      `docs(UC04): state of the client sub-issue in the C6 context (#191)`. (`c4cc0ca`)
- [x] 5. **Hand over to Adam:** fill *State for Adam*, update *Status*; no push. Commit
      `docs(UC04): state for the tests (#191)` (the one that ticks this step).

## Risks
- `IU_Welcome` gets a 15th constructor: the existing tests keep compiling only if the 14-parameter one delegates with
  `null`.
- The 1.2.12 / 1.2.13 numbering of `client-c1-access` depends on the order in which UC09 and UC04 reach `develop`; a
  conflict in `client/c1-access/pom.xml` and `IU_Welcome` (`COLUMNS`, columns) is likely when merging.
- The coverage of `common` stays at 0.79 < 0.80 (D-033) until Adam's tests; the full build with JaCoCo is red.

## State for Adam
**Done (steps 1-4, no tests, push done by the orchestrator):** on `feature/UC04-client` the client of UC04 is
implemented. Code commits: `46cae09` (versions), `f4400b3` (screen), `738a730` (navigation), `c4cc0ca` (C6 context) and
the Javadoc tags of the accessors. Open the pull request when the tests are in.

**Modules and classes**
- `client/c6-portal` (`client-c6-portal` 1.1.0-SNAPSHOT), package `es.uclm.esi.iso2.client.portal.presentation`:
  `IU_PatientFeedback extends JPanel`. Constructor `IU_PatientFeedback(IPatientFeedbackService, String requester,
  Runnable onBack)`; it calls `loadData()` itself. Public methods: `loadData`, `onSubmitIncidentReport(String,
  String)`, `onSubmitSatisfactionSurvey(String, Map<SurveyAspect, Integer>, String)`, `showAppointments`,
  `showNoAppointments`, `showErrors`, `showAccessDenied`, `showConfirmation`.
- Getters for the tests (Q9): `getAppointmentsTable()` (columns `ID`, `Date & Time` as `dd/MM/yyyy HH:mm`,
  `Test Type`, `Room`, `Status`; not editable), `getStatusMessage()` (text of the status label: green for success, red
  for errors), `getIncidentButton()`, `getSurveyButton()`. The text areas, the combos, the tabs and *Back* have no
  getter: reach them through the component tree if needed.
- `client/c1-access` (`client-c1-access` 1.2.13-SNAPSHOT): `IU_Welcome` has a new constructor with 15 parameters (the
  last one is `Runnable onPatientFeedback`); the 14-parameter one delegates with `null`. Button *Incidents & surveys*
  (Alt+S), shown only with `USE_PATIENT_PORTAL` and a non-null action; `COLUMNS` is now 14. `Main` has the
  `PatientFeedbackService` and `showPatientFeedback`.

**Behaviour (Q1-Q10)**
- Buttons: *Submit incident report* (Alt+I) and *Submit satisfaction survey* (Alt+S) are enabled only with a row selected
  and after no access denial; the status or the date of the appointment never disables them. After
  `showAccessDenied` both are disabled and *Back* (Alt+K) stays enabled. Alt+I and Alt+S work only while their tab is
  visible (open question c).
- Combos: one per `SurveyAspect`, options empty, 1-5, starting empty; an empty choice goes to the map as `null`.
  No client-side validation.
- After a submission: on success the submitted form is emptied (text cleared, combos back to empty), the list is
  reloaded and `"Incident report " + id + " submitted."` or `"Satisfaction survey " + id + " submitted. Thank you for
  your feedback."` is shown; if the reload fails, `"Feedback submitted, but the appointment list could not be
  refreshed."`. On `ValidationException` the fields are kept and every error is shown in red as it comes;
  `AccessDeniedException` shows `"Access denied: you do not have permission to use the patient portal."`.
- `loadData`: the list is shown in the order the server gives, `"You have no appointments available for feedback."`
  when empty, `ValidationException` shows its errors, any other `RuntimeException` shows `"The appointments could not
  be read: " + message` (not in the design; check the error state only).
- Dependency to fake: `IPatientFeedbackService` (a stub or a lambda-like fake that returns `PatientAppointmentView`
  lists and throws `AccessDeniedException` / `ValidationException`). Build the objects of `common` as the UC01 tests do.

**Build**
- Per module while tests are missing: `mvn -B -ntp verify -Djacoco.skip=true -pl client/c1-access -am` filtered as in
  `agents/token-efficiency.md`. Last run on `client/c6-portal`: `BUILD SUCCESS` (84 tests of the existing modules, none
  for UC04).
- Full `mvn -B verify` stays red on the coverage of `common` (D-033) until the tests of UC04-server exist
  (`doc/plans/UC04-server.md`, *State for Adam*); the full coverage of this sub-issue depends on them too.
- Versions `client-c6-portal` 1.1.0-SNAPSHOT and `client-c1-access` 1.2.13-SNAPSHOT: to be confirmed by Ignacio.

**Do not touch:** production code, poms, `AGENTS.md`, `DECISIONS.md`, `agents/`, `doc/design/`. Put the tests in
`client/c6-portal/src/test/java` (same package as the class) and, for `IU_Welcome`, in
`client/c1-access/src/test/java`. If a test finds a defect, report it in the pull request; do not fix the code in a
test commit.

## Cases to cover
Expected texts come only from `C6-design.md:160-169` (contract of the screen), `:212-221` (rules of the server) and
`:235-239` (user-facing texts); where Q7 marks a value as open, check the state, not the text.
- Load: several appointments (rows, column values, order as the server gives, every status), empty list,
  `AccessDeniedException`, `ValidationException` (no linked patient).
- Enabled state: no selection (both submit buttons disabled), a row selected (both enabled), after an access denial
  (both disabled, *Back* enabled).
- Incident report: success with the report id and the form emptied; errors of the server (blank description, more than
  1000 characters, appointment not of the patient) with the fields kept; access denied; reload failure.
- Satisfaction survey: success with the survey id and the form emptied; one or more empty combos (sent as `null`);
  `comments` empty; errors of the server (cancelled, not past, already surveyed, comments over 1000 characters) shown
  together; access denied; reload failure.
- *Back* runs `onBack`; `IU_Welcome` shows *Incidents & surveys* only with `USE_PATIENT_PORTAL` and a non-null action.

## Verification
- [ ] Every acceptance criterion of #191: the screen matches the contract; the alternative scenarios of #190 (empty
      list, missing field shows the error and nothing is saved, one survey per appointment, survey only for past ones).
- [ ] `mvn -B verify` is green (after Adam's tests).

## Status
- **In progress:** nothing
- **Next step:** Adam writes the tests (*Cases to cover*); then the full `mvn -B verify` and the PR to `develop`, opened
  by Adam (the push is already done).
- **Open questions:** To Design (Marcos and Denis): (a) the values of the column *Status* (Q7, the enum name for now)
  and the entry point of the screen (Q1, button on the welcome screen). To Ignacio: (b) the versions
  `client-c6-portal` 1.1.0-SNAPSHOT and `client-c1-access` 1.2.13-SNAPSHOT. To Javier: (c) the mnemonics Alt+I and
  Alt+S only work while their tab is visible; proposal: move the two submit buttons to the common bar under the tabs.
  Minor notes of the review: (d) `loadData()` is called from the constructor (as UC01), and `IU_Welcome` keeps growing
  constructors; a conflict with UC09 is likely in `COLUMNS`, the button columns and the pom of `client-c1-access`.
- **Last update:** 29/11/2026
