# Plan – UC10 – Client (#195)

| | |
|---|---|
| **Sub-issue** | #195 · branch `feature/UC10-client` (branched from `feature/UC10-server`, because the screen needs its contract) |
| **Use case** | #194 · FR10 · C7 `1.0.0` |
| **Specification** | #194, #195, [AN-C7-DECISIONS.md](../analysis/AN-C7-DECISIONS.md) and [UC10-record-execution-sequence.puml](../analysis/UC10-record-execution-sequence.puml) |
| **Design** | [C7-client-design.puml](../design/C7-client-design.puml) (`IU_RecordExecution`, note N1) and [C7-design.md](C7-design.md) (*Presentation* and *User-facing texts & UI flows*) |
| **Plan approved by** | David Calzado Olmo, 29/11/2026 (steps 1 to 5) |

## Questions and answers

Answered by David Calzado Olmo, 29/11/2026. The answers to Q4 to Q9 cover what the design does not define; Design is
asked to confirm them in the pull request.

- **Q1 – Versions?** **A:** New module `client-c7-reports` `1.0.0-SNAPSHOT`; `client-c1-access` from `1.2.9` to `1.2.10-SNAPSHOT`, because `IU_Welcome` and `Main` change.
- **Q2 – Which `pom.xml` files may be changed?** **A:** `pom.xml`, `client/pom.xml`, `client/c1-access/pom.xml` and the new `client/c7-reports/pom.xml`.
- **Q3 – Tests and coverage (D-033)?** **A:** The tests wait for the table of cases of Testing (rule 17). Until then each step is checked with `mvn -B -ntp verify -Djacoco.skip=true`, and the pull request waits for the tests.
- **Q4 – How is the screen reached?** **A:** A button <em>Record execution</em> (Alt+R) in `IU_Welcome`, shown only with `RECORD_EXECUTIONS`. Window title `Radiodiagnostics System - Procedure execution`.
- **Q5 – Format of the date?** **A:** `dd/MM/yyyy`; if badly written, `The date must be written as dd/MM/yyyy`.
- **Q6 – Unexpected failures?** **A:** `The worklist could not be read: …`, `The form could not be opened: …` and `The execution could not be recorded: …`, followed by the message of the exception.
- **Q7 – Navigation?** **A:** The worklist is read when <em>Load worklist</em> is pressed; the form opens when a row is selected; there is one <em>Back</em>, which runs `onBack` (welcome screen).
- **Q8 – Enabled fields?** **A:** <em>Safety checks completed</em> is always enabled in the form. Consent and contrast depend only on the test type, even if <em>Procedure performed</em> is unchecked.
- **Q9 – After saving?** **A:** With validation errors the form keeps what was written; after a success it is emptied.
- **Q10 – Which day does `Date` show when the worklist is read again after saving (Q2 of the test design)?** **A:** The day of the loaded worklist, even if the field was edited (David Calzado Olmo, 29/11/2026).

## Files

| File | Action | What |
|---|---|---|
| `client/c7-reports/pom.xml` | create | `client-c7-reports` `1.0.0-SNAPSHOT`, depends on `common` and JUnit, like C5 |
| `client/pom.xml`, `pom.xml` | change | module `c7-reports` and its managed version |
| `client/c7-reports/src/main/java/es/uclm/esi/iso2/client/reports/presentation/IU_RecordExecution.java` | create | screen of the design |
| `client/c1-access/src/main/java/…/access/presentation/IU_Welcome.java` | change | button <em>Record execution</em> |
| `client/c1-access/src/main/java/es/uclm/esi/iso2/client/Main.java` | change | `ProcedureExecutionService` and the screen |
| `client/c1-access/pom.xml` | change | dependencies on `server-c7-reports` and `client-c7-reports`; `client-c1-access` `1.2.10-SNAPSHOT` |
| `client/c7-reports/src/test/java/…`, `client/c1-access/src/test/java/…` | create (step 4) | one method per case of the table of Testing |
| `doc/testing/test-cases/UC10-client-test-design.md`, `doc/testing/test-cases/README.md` | create, change (step 4) | design of those cases, as given by Testing |
| `doc/plans/C7-context.md` | change (step 5) | only the line of #195 |

## Behaviour of `IU_RecordExecution`

A `JPanel` with the constructor and the public methods of the design. It only uses `IProcedureExecutionService`. It
does not repeat the domain rules: it shows the errors of the server. The texts not listed in Q5 and Q6 are copied from
C7-design.md. Getters for the tests, as in `IU_DailySchedule`.

- **Opening:** title `Procedure Execution`, `Date` with today, empty table, form empty and disabled.
- **`loadWorklist(date)`:** writes the day in `Date`, empties the table and the form; `showWorklist(entries)` fills the columns `Time` (`HH:mm`), `Appointment`, `Patient`, `Test type`, `Room`; with no entries, `showEmptyWorklist()`.
- **`onSelectProcedure(appointmentId)`:** `startExecution` and `showExecutionForm(form)`: read-only patient (full name), test type and safety information; <em>Procedure performed</em> checked, the other fields empty. Consent and contrast enabled as in Q8; <em>Incident description</em> only with <em>Incident</em>. If it fails, the form stays empty and disabled.
- **`onSaveExecution()`:** asks through `confirm`; if declined, nothing is sent. Sends a `ProcedureExecution` with the appointment id and the data of the form (disabled fields as `false` or `""`; identifiers, physician and time are set by the server). On success, `showConfirmation` with the text of the design, empties the form and reloads the worklist of the same day, written again in `Date`; if the reload fails, `Execution recorded, but the worklist could not be refreshed.`
- **`showAccessDenied()`:** empties the table and the form, disables every input and keeps <em>Back</em> enabled.
- **Mnemonics (Implementation):** Date D, Load worklist L, Procedure performed P, Safety checks completed S, Patient consent confirmed C, Contrast substance U, Contrast dose O, Incident I, Incident description E, Save execution A, Back K.

## `IU_Welcome` and `Main`

- `IU_Welcome`: a new constructor with `onRecordExecution`; the current one calls it with `null`, so no existing test changes. The button goes after <em>Daily schedule</em> and <em>Log out</em> moves one column (`COLUMNS` 12).
- `Main`: `ProcedureExecutionService` built with the same `dailyScheduleService` and `appointmentService` as the other screens (and so the same appointment repository), `patientService`, `systemParameterService`, `roleManagementService` and `auditService`. No new seed data.

## Steps

Tick each step with the hash of its commit. Steps 1 to 3 are checked with `mvn -B -ntp verify -Djacoco.skip=true` (Q3).

- [x] 1. Module `client/c7-reports` and `IU_RecordExecution`. (fe80088)
- [x] 2. `IU_Welcome`: <em>Record execution</em>. (557a052)
- [x] 3. `Main`: service and screen; dependencies and version of `client-c1-access`. (3157135)
- [x] 4. Tests and their design, from the table of cases of Testing; `mvn -B -ntp clean verify` with coverage. (1881af6, Adam Gouram)
- [x] 5. Verification, line of #195 in `C7-context.md` and close of the plan. (07d1a4d)

## Verification

- [x] The screen has the operations and texts of the design (TC10C-04 to 35 and 40) and the button of the welcome screen (TC10C-36 to 39); the interfaces match the contracts. The other criteria of #195 are outside the agent.
- [ ] Manual check: `mgarcia`, worklist of the first working day after the start (day of the seed appointments), record one execution with an incident.
- [x] `mvn -B -ntp clean verify` is green on 29/11/2026 (`f852f2c`): `client-c7-reports` 99.2 % of lines and 88.5 % of branches, `client-c1-access` 83.1 % and 86.8 %.
- [ ] Outside the agent: links in the wiki, human review of the code and review of the tests.

The pull request is merged after the one of the server (#196).

## Status

- **In progress:** nothing
- **Next step:** manual check, and review of the pull request by another member; it is merged after the one of the server
- **Open questions:** Design is asked to confirm Q4 to Q10 and the current behaviour of Q1 and Q3 to Q6 of the test design
- **Last update:** 29/11/2026, David Calzado Olmo
