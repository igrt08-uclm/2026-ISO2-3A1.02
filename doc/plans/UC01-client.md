# Plan – UC01 – Client (#188)

| | |
|---|---|
| **Sub-issue** | #188 *UC01 – Client (C6 v1.0.0)* · branch `feature/UC01-client` (from `feature/UC01-server`, `acd75de`) |
| **Use case** | #187 *UC01* · FR01 · component C6 1.0.0 (`agents/components.md:39`) · `client-c6-portal` `1.0.0-SNAPSHOT` |
| **Specification** | #188, #187; `doc/plans/C6-context.md`; `doc/plans/UC01-server.md`; D-022, D-030 |
| **Design** | `doc/design/C6-client-design.puml:28-40, 73-79` · `doc/plans/C6-design.md` (section 4, lines 145-159, and *User-facing texts*, lines 223-234) · contract `IPatientAppointmentService` (`common.portal.contracts`, server plan Q3) |
| **Plan approved by** | Javier Villanueva Crespo, 29/11/2026 (by his order, the recommended options were chosen without asking him; to be reviewed by him) |

## Questions and answers
Javier ordered on 29/11/2026, for this plan only, that no question be asked to him: every answer below is the
recommended one, written for him to review. Each one is marked *(recommended answer, chosen without asking, Javier's
order of 29/11/2026)*.
- **Q1 – New module and poms (rule 9)?** **A:** Yes: `client/c6-portal` (`artifactId` `client-c6-portal`,
  `1.0.0-SNAPSHOT`, depends only on `common` and JUnit in test scope, as `client/c5-appointments/pom.xml`), its
  `<module>` in `client/pom.xml:16-22` and its entry in the `dependencyManagement` of `pom.xml` (next to
  `server-c6-portal`, `pom.xml:56-59`), in a separate build step (step 1). *(recommended answer, chosen without asking,
  Javier's order of 29/11/2026)*
- **Q2 – Wiring in the application?** **A:** As UC13 (`doc/plans/UC13-client.md`, *Files*): `client-c1-access` goes
  from `1.2.10-SNAPSHOT` to `1.2.11-SNAPSHOT` (Meeting 10: UC01 takes the next versions after UC10) and depends on `server-c6-portal` and `client-c6-portal`; `Main` creates
  `PatientAppointmentService` with its short constructor (`PatientAppointmentService.java:82-84`) and opens the screen;
  `IU_Welcome` gets one more constructor with `onPatientAppointments`, shown only with `USE_PATIENT_PORTAL`
  (`InMemoryRoleRepository.java:22` grants it to `PATIENT`). No fake service: the design does not ask for one.
  *(recommended answer, chosen without asking, Javier's order of 29/11/2026)* The version number is the coordinator's:
  open question to Ignacio.
- **Q3 – Welcome button?** **A:** Text *My appointments*, Alt+Y (L, V, M, C, I, P, O, F, A, W and D are taken,
  `IU_Welcome.java:271-335`), column 10, *Log out* moves to column 11 and `COLUMNS` (`IU_Welcome.java:30`) goes from 11
  to 12; window title `APPLICATION_TITLE + " - My appointments"`, as `Main.java:153`. *(recommended answer, chosen
  without asking, Javier's order of 29/11/2026)*
- **Q4 – Layout of the screen?** **A:** As `IU_ManageAppointments`: `JPanel` with `BorderLayout`; header label with
  the title `My Appointments` (`C6-design.md:227`); in the centre the table with the columns of `C6-design.md:228`; below,
  the buttons *Confirm appointment* (Alt+O), *Request reschedule* (Alt+R), *Cancel appointment* (Alt+C) and *Back*
  (Alt+K, as C5), and the status label (green for success, red for errors, as C5). Dates as `dd/MM/yyyy HH:mm` (C5
  `MOMENT`). The table is not editable and allows one row. *(recommended answer, chosen without asking, Javier's order
  of 29/11/2026)*
- **Q5 – Which buttons are enabled?** **A:** The three actions only with a row selected; *Confirm appointment* also
  disabled when the selected appointment is already confirmed (`C6-client-design.puml:77`); after an access denial the
  three are disabled and *Back* stays enabled (`C6-design.md:234`). *(recommended answer, chosen without asking,
  Javier's order of 29/11/2026)*
- **Q6 – Reschedule dialog?** **A:** *Request reschedule* opens a modal `JOptionPane.showOptionDialog` titled
  `Request Reschedule` with a panel with `Preferred dates` and `Reason` and the options `Submit request` and `Cancel`
  (`C6-design.md:230`); on *Submit request* it calls `onRequestReschedule(id, dates, reason)`; on *Cancel* nothing is
  sent. No client-side validation: the server checks the fields and its errors are shown (`C6-design.md:205-208`), so
  "nothing is sent" of #188 means nothing is saved. *(recommended answer, chosen without asking, Javier's order of
  29/11/2026)*
- **Q7 – `loadData` returns?** **A:** `void`, as the design (`C6-client-design.puml:31`), not `boolean` as C5; a private
  `reload()` returns whether it worked so that an action can show `C6-design.md:233` after a failed reload.
  *(recommended answer, chosen without asking, Javier's order of 29/11/2026)*
- **Q8 – Texts not fixed by Design?** **A:** column *Confirmed* `Yes` / `No`; empty list shown in the status label in
  the normal colour with the table emptied; an unexpected `RuntimeException` of the service shown with its message as
  an error, as C5. Open questions to Design. *(recommended answer, chosen without asking, Javier's order of 29/11/2026)*
- **Q9 – Accessors for the tests?** **A:** `getAppointmentsTable()`, `getStatusMessage()` (as C5),
  `getConfirmButton()`, `getRescheduleButton()` and `getCancelButton()`, so that Adam can check the enabled state
  without searching the component tree. *(recommended answer, chosen without asking, Javier's order of 29/11/2026)*

## Design summary (what the code does)
- `loadData()`: `getMyUpcomingAppointments(requester)` → `showAppointments` or `showNoAppointments`
  (`"You have no upcoming scheduled appointments."`); `AccessDeniedException` → `showAccessDenied`;
  `ValidationException` → `showErrors(getErrors())` (for example no linked patient).
- `onConfirmAppointment(id)`: `confirmAppointment` → reload → `"Appointment " + id + " confirmed."`.
- `onRequestReschedule(id, dates, reason)`: `requestReschedule` → reload →
  `"Reschedule request " + requestId + " submitted to admissions staff."`.
- `onCancelAppointment(id)`: asks `"Cancel appointment " + id + "? This action cannot be undone."` with `confirm`; if
  declined nothing is sent; else `cancelAppointment` → reload → `"Appointment " + id + " cancelled."`.
- Any action: if the reload fails, `"Action completed, but the appointment list could not be refreshed."`;
  `ValidationException` → its errors in red; `AccessDeniedException` → `showAccessDenied`.

```mermaid
flowchart LR
  W[IU_Welcome: My appointments, USE_PATIENT_PORTAL] --> M[Main.showPatientAppointments]
  M --> U[IU_PatientAppointments]
  U -->|getMyUpcomingAppointments / confirm / requestReschedule / cancel| S[IPatientAppointmentService]
  S -.implemented by.-> P[PatientAppointmentService, server-c6-portal]
  U -->|confirm Predicate| D[JOptionPane in Main]
  U -->|onBack| W
```

## Files
| File | Action | What |
|---|---|---|
| `client/c6-portal/pom.xml` | create | the module (rule 9, Q1) |
| `client/pom.xml`, `pom.xml` | change | `<module>c6-portal</module>`; `client-c6-portal` `1.0.0-SNAPSHOT` in `dependencyManagement` (rule 9, Q1) |
| `client/c6-portal/.../client/portal/presentation/IU_PatientAppointments.java` | create | the screen, with Javadoc |
| `client/c1-access/pom.xml` | change | `1.2.11-SNAPSHOT` (Meeting 10: UC01 takes the next versions after UC10), dependencies `server-c6-portal` and `client-c6-portal` (rule 9, Q2) |
| `client/c1-access/.../access/presentation/IU_Welcome.java` | change | constructor with `onPatientAppointments`, button *My appointments* (Q3) |
| `client/c1-access/.../client/Main.java` | change | the service, `showPatientAppointments` and the new `IU_Welcome` call |
| `doc/plans/C6-context.md` | change | only the line of #188 (rule 23) |

## Steps
Tick each step with the hash of its commit. No tests: they are Adam's (rule 17). Check each step with
`mvn -B -ntp verify -Djacoco.skip=true -pl client/c1-access -am` (the coverage of `common` is red until Adam's tests,
`doc/plans/UC01-server.md`, *State for Adam*).
- [x] 1. (64228a4) **Build (rule 9, Q1):** module `client/c6-portal` `1.0.0-SNAPSHOT` with an empty source tree, its `<module>`
      and its `dependencyManagement` entry. Commit `build(UC01): module client-c6-portal (#188)`.
- [x] 2. (17dad21) **client – screen:** `IU_PatientAppointments` in `es.uclm.esi.iso2.client.portal.presentation` with the
      constructor and the nine public methods of the design, the dialog of Q6, the enabled states of Q5 and the
      accessors of Q9, with Javadoc. Commit `feat(UC01): screen of the patient appointments (#188)`.
- [x] 3. (b956e5f) **Build (rule 9, Q2):** `client-c1-access` `1.2.10-SNAPSHOT` with `server-c6-portal` and `client-c6-portal`.
      Commit `build(UC01): client-c1-access depends on the patient portal (#188)`.
- [x] 4. (db8413d) **client – navigation:** the new `IU_Welcome` constructor and button (Q3), and in `Main` the
      `PatientAppointmentService`, `showPatientAppointments` and the call. Commit
      `feat(UC01): open my appointments from the welcome screen (#188)`.
- [x] 5. (ca2f989) **Context:** the #188 line of `doc/plans/C6-context.md`. Commit
      `docs(UC01): state of the client sub-issue in the C6 context (#188)`.
- [x] 6. **Hand over to Adam:** fill *State for Adam*, update *Status*; no push.

## State for Adam
State of 29/11/2026, at the end of step 5. Steps 1 to 5 are committed (screen in `17dad21`, navigation in `db8413d`, the poms in `64228a4` and `b956e5f`); nothing is pushed yet.
- Screen: `IU_PatientAppointments` in `client/c6-portal`, built with the contract `IPatientAppointmentService`; the constructor takes the service, the username, a `Predicate<String>` to confirm (pass a fake in tests) and the action of *Back*. Getters for the tests: the table, the status message and the three action buttons.
- Navigation: `IU_Welcome` has a new 14-parameter constructor (the 13-parameter one delegates to it with `null`), so the existing tests still compile; the button *My appointments* (Alt+Y) appears only with `USE_PATIENT_PORTAL` and a non-null action.
- The full build with JaCoCo fails only on the coverage of `common` (0.79 < 0.80, D-033) until Adam adds the tests of `common`; every module builds with `mvn -B -ntp verify -Djacoco.skip=true -pl client/c6-portal -am`. The dialog of the reschedule request cannot be reached by a headless test, so its lines may lower the coverage of `client-c6-portal`.
- Texts and decisions chosen without asking Javier (his order of 29/11/2026) are Q1-Q9 above; the open texts (Q8) are checked by state, not by text.

## Cases to cover
Expected texts come only from `C6-design.md:227-234`; where Q8 marks a text as open, check the state, not the text.
- Load: several appointments (rows and column values, order as the server gives), empty list, `AccessDeniedException`,
  `ValidationException` (no linked patient), pending request (`Pending` / `—`).
- Enabled state: no selection, selected not confirmed, selected confirmed (*Confirm* disabled), after an access denial
  (*Back* enabled).
- Confirm: success with message, `ValidationException` (cancelled, past), access denied, reload failure.
- Reschedule: success with the request id, errors of the server (blank, more than 500 characters, both, duplicate
  `PENDING`), access denied, reload failure.
- Cancel: question text, declined (service not called), accepted (message), `ValidationException`, reload failure.
- *Back* runs `onBack`; `IU_Welcome` shows *My appointments* only with `USE_PATIENT_PORTAL` and with a non-null action.

## Verification
- [ ] Every acceptance criterion of #188: the interfaces match the contract; the alternative scenarios of #187 (empty
      list, only upcoming, reschedule does not move, missing field shows the error, cancel asks and is not a delete).
- [ ] `mvn -B verify` is green (after Adam's tests).

## Status
- **In progress:** nothing
- **Next step:** Javier reviews Q1-Q9 and pushes; Adam adds the tests of `common`, `server-c6-portal` and `client-c6-portal`; the pull requests only with a green build. Then UC04 (#190, #192, #191).
- **Open questions:** to Javier, all of Q1-Q9 (chosen without asking, to review). To Design (Marcos and Denis):
  (a) the values of *Confirmed* (`Yes` / `No`); (b) where and how the empty list is shown; (c) the text of an
  unexpected error. To Ignacio: (d) the version `1.2.11-SNAPSHOT` of `client-c1-access` (Meeting 10: UC01 takes the next versions after UC10). Implementation: the dialog of Q6
  cannot be reached by a headless test, so its few lines may lower the coverage of `client-c6-portal`.
- Review of 29/11/2026: the denied state is reset and the old rows are cleared on denial; the texts of the screen, the constructors of IU_Welcome and the public loadData stay as they are (Design / later).
- **Last update:** 29/11/2026, Javier
