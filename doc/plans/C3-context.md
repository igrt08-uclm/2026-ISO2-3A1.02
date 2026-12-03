# Context – C3 Patients (#47)

> Read first in step 1 of the cycle in [AGENTS.md](../../AGENTS.md) (D-047). Every line cites its source (rule 12); if
> a line disagrees with its source, the source wins (rule 11). Every pull request of C3 updates the lines of its own
> sub-issue. Template: [CONTEXT-TEMPLATE.md](CONTEXT-TEMPLATE.md).

| | |
|---|---|
| **Component** | C3 Patients · module `c3-patients` (server and client) · UC12 register/modify → 1.0.x, UC12 discharge → 1.1.0 ([agents/components.md](../../agents/components.md)) |
| **Iteration** | It3 (register, modify) · It8 · Milestone 5 (discharge) · component issue #47 |
| **Last update** | 02/12/2026, Javier Villanueva Crespo, `feature/UC12-discharge-server` (#282 implementation done; tests pending) |

## Decisions that apply
- D-022 – Nothing is deleted: a patient is deactivated (`active = false`).
- D-024 – Discharging deactivates the patient and cancels their scheduled appointments through C5; no new order or appointment for an inactive patient.
- D-023, D-036 – C3 changes C4 and C5 data only through their interfaces; those changes are patches #301 and #302.
- AN-C2-C3 D16, D26 – `MANAGE_PATIENTS`; every access and change is audited.
- AN-C2-C3 D76–D80 – discharge: order of the cancellations, all or nothing, audit events, patch operations ([C3-design.md](C3-design.md) Q1–Q7).

## Contracts (#47 §6, as designed)
| Operation | In one line |
|---|---|
| `searchPatients`, `getPatient`, `registerPatient`, `modifyPatient` | UC12 register and modify (It3). |
| `dischargePatient(requester, patientId)` | Cancels appointments, waitlist entries and pending needs, then deactivates; all or nothing. |
| Uses `cancelAppointmentsOfPatient`, `restorePatientCancellation` (C5), `cancelPendingNeedsOfPatient` (C4) | Patches #302 and #301. |

## Approved design (`doc/design/`)
| Side | Classes | File |
|---|---|---|
| common | `Patient`, `Sex`, `IPatientService`, `DuplicatePatientException`, `DischargeResult` | `common/C3-common.puml` |
| server | `PatientService`, `IPatientRepository`, `InMemoryPatientRepository`, `PatientSeedData` | `C3-server-design.puml` |
| client | `IU_ManagePatients` | `C3-client-design.puml` |

## Sub-issues
| Issue | Branch | Status |
|---|---|---|
| #281 UC12 – Client (C3 v1.1.0) | `feature/UC12-discharge-client` | implementation and tests done; ready for manual check and PR |
| #282 UC12 – Server (C3 v1.1.0) | `feature/UC12-discharge-server` | implementation done; tests pending (Adam) |
| #280 UC12 discharge – design | `feature/c3-design-it8` | in progress |

## Links
- #280, #301, #302 · analysis: [AN-C2-C3-DECISIONS.md](../AN-C2-C3-DECISIONS.md), `doc/analysis/UC12-manage-patients-sequence.puml` · plan: [C3-design.md](C3-design.md) · plan [UC12-discharge-server.md](UC12-discharge-server.md)

## Discrepancies between sources
- D79: a portal reschedule request whose appointment the discharge cancels does not change (Requirements, 01/12/2026; C3-design Q6).
