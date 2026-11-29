# Plan – UC10 – Server (#196)

| | |
|---|---|
| **Sub-issue** | #196 · branch `feature/UC10-server` |
| **Use case** | #194 · FR10 · C7 `1.0.0` |
| **Specification** | #194, #196, [AN-C7-DECISIONS.md](../analysis/AN-C7-DECISIONS.md) (D57, D58, D60–D63) and [UC10-record-execution-sequence.puml](../analysis/UC10-record-execution-sequence.puml) |
| **Design** | [C7-server-design.puml](../design/C7-server-design.puml), [common/C7-common.puml](../design/common/C7-common.puml), [C7-design.md](C7-design.md) (*UC10 – ProcedureExecutionService*); contracts: section 6 of #193 as designed (Q4) |
| **Plan approved by** | David Calzado Olmo, 29/11/2026 (steps 1 to 5) |

## Questions and answers

- **Q1 – Where do the tests go, with a new module that must reach 80 % of lines (D-033)?** **A:** In this branch, with the table of cases of Testing (rule 17). Until the table arrives, each step is checked with `mvn -B -ntp verify -Djacoco.skip=true`; the pull request waits for the tests, as in UC14 (David Calzado Olmo, 29/11/2026).
- **Q2 – Versions and new module?** **A:** `common` goes from `1.13.0-SNAPSHOT` to `1.14.0-SNAPSHOT` (new contracts, D-036); new module `server-c7-reports` `1.0.0-SNAPSHOT`; the `pom.xml` files of the table below may be changed (David Calzado Olmo, 29/11/2026).
- **Q3 – An appointment that fails several checks (another physician and cancelled)?** **A:** Every error that applies is returned in one `ValidationException`, as the first line of the domain rules of C7-design.md says (David Calzado Olmo, 29/11/2026).
- **Q4 – Section 6 of #193 names `recordExecution(appointmentId, physicianId, …)` and `getExecutionDetails`; the approved design has `getMyWorklist`, `startExecution` and `recordExecution(requester, execution)`. Which one?** **A:** The approved design (#225). The difference stays recorded here (David Calzado Olmo, 29/11/2026).
- **Q5 – Which message does an appointment without a physician give (Q9 of the test design)?** **A:** The one of the design for an appointment whose physician is not the requester: `"The appointment " + appointmentId + " is not in your worklist"` ([C7-design.md](C7-design.md), appointment checks) (David Calzado Olmo, 29/11/2026).

## Files

Only the UC10 part of the design: nothing of UC09 is created (rule 2). The wiring in `Main` (module `client/c1-access`) belongs to the client, #195.

| File | Action | What |
|---|---|---|
| `common/src/main/java/…/common/reports/package-info.java` | create | package of C7 |
| `common/src/main/java/…/common/reports/domain/ProcedureExecution.java` | create | immutable entity with the 13 attributes of the design |
| `common/src/main/java/…/common/reports/domain/ExecutionFormView.java` | create | appointment, patient and test type |
| `common/src/main/java/…/common/reports/contracts/IProcedureExecutionService.java` | create | the three operations of the design |
| `common/pom.xml`, `pom.xml` | change | `common` `1.14.0-SNAPSHOT` |
| `server/c7-reports/pom.xml` | create | `server-c7-reports` `1.0.0-SNAPSHOT`, depends on `common` and JUnit, like C5 |
| `server/pom.xml`, `pom.xml` | change | module `c7-reports` and its managed version |
| `server/c7-reports/src/main/java/…/server/reports/persistence/IProcedureExecutionRepository.java` | create | `findById`, `findByAppointment`, `findByPhysician`, `findAll`, `save` |
| `server/c7-reports/src/main/java/…/server/reports/persistence/InMemoryProcedureExecutionRepository.java` | create | `LinkedHashMap`, `findById` returns `null` when there is none (D-030) |
| `server/c7-reports/src/main/java/…/server/reports/service/ProcedureExecutionService.java` | create | `Control_RecordExecution` |
| `server/c7-reports/src/test/java/…`, `common/src/test/java/…/reports/…` | create (step 4) | one method per case of the table of Testing |
| `doc/testing/test-cases/UC10-server-test-design.md`, `doc/testing/test-cases/README.md` | create, change (step 4) | design of those cases, as given by Testing |
| `doc/plans/C7-context.md` | change (step 5) | only the line of #196 |

## Behaviour of `ProcedureExecutionService`

From C7-design.md, *UC10 – ProcedureExecutionService*; the texts of the errors are copied from there.

- Constructors: one with every dependency (repository and `Clock` included) and one with the in-memory repository and `Clock.systemDefaultZone()`.
- Every operation first checks `RECORD_EXECUTIONS`; if missing, registers `ACCESS_DENIED` and throws `AccessDeniedException`.
- `getMyWorklist`: date required; own worklist of C5, only `BOOKED`/`RESCHEDULED`, sorted by start; registers `WORKLIST_ACCESSED`.
- Appointment checks: a blank id or an appointment that does not exist stops with that single error; otherwise "not in your worklist", "cancelled" and "already executed" are collected (Q3). `AppointmentService` already throws the "no appointment" error; a `null` result is checked too, as the design says.
- `startExecution`: after the checks, returns the appointment, the patient and the test type.
- `recordExecution`: `null` data stops with its error; the appointment errors and the errors of the performed, not performed and incident rules go together in one exception (Q3). Nothing is stored or marked if there is any error.
- If valid: `markAppointmentExecuted`, then save with `EXE-0001`…, patient and test type of the appointment, `physician = requester` and `executedAt` of the `Clock`; registers `EXECUTION_RECORDED` and, with incident, `INCIDENT_RECORDED`.

## Steps

Tick each step with the hash of its commit. Steps 1 to 3 are checked with `mvn -B -ntp verify -Djacoco.skip=true` (Q1).

- [x] 1. `common`: `ProcedureExecution`, `ExecutionFormView`, `IProcedureExecutionService`, package; `common` `1.14.0-SNAPSHOT`. (2bc1eb9)
- [x] 2. `server`: module `c7-reports` with the repository interface and the in-memory repository. (80907b9)
- [x] 3. `server`: `ProcedureExecutionService`. (30e1ae7, 77313e3)
- [x] 4. Tests and their design, from the table of cases of Testing; `mvn -B -ntp clean verify` with coverage. (f7bdaa0, d15befa, Adam Gouram)
- [x] 5. Verification, line of #196 in `C7-context.md` and close of the plan. (815e3a8)

## Verification

- [x] An execution is only recorded once for a booked appointment, with the safety and consent requirements of its test type checked (TC10S-15, 16, 22 to 29 and 44).
- [x] Every execution and incident recorded is registered in the audit log (TC10S-15, 39 and 42).
- [x] Interfaces match the contracts of the approved design (Q4): the three operations of `IProcedureExecutionService` are those of `common/C7-common.puml`.
- [x] `mvn -B -ntp clean verify` is green on 29/11/2026 (`d15befa`): `server-c7-reports` 49 tests, 93.8 % of lines and 97.2 % of branches; `common` 68 tests, 88.0 % and 83.3 %.
- [ ] Outside the agent: links in the wiki, human review of the code and review of the tests.

## Status

- **In progress:** nothing
- **Next step:** push and pull request to `develop` when the member asks, and review by another member
- **Open questions:** Design is asked to confirm the current behaviour that the test design does not assert (Q1 and Q4 to Q8 of the test design)
- **Last update:** 29/11/2026, David Calzado Olmo
