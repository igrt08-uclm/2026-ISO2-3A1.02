# Context – C6 Patient portal (#186)

> Read first in step 1 of the cycle in [AGENTS.md](../../AGENTS.md) (D-047). Every line cites its source (rule 12); if
> a line disagrees with its source, the source wins (rule 11): tell the member. Every pull request of C6 updates the
> lines of its own sub-issue, and the member who merges it checks that it did. Template: [CONTEXT-TEMPLATE.md](CONTEXT-TEMPLATE.md).

| | |
|---|---|
| **Component** | C6 Patient portal · module `c6-portal` · UC01 → 1.0.0, UC04 → 1.1.0, UC03 → 1.2.0 and UC05 → 1.3.0 in It8 ([agents/components.md](../../agents/components.md)) |
| **Iteration** | It6 · Milestone 4 (UC01 and UC04); It8 · Milestone 5 (UC03 and UC05, AN-C6 D68) · component issue #186 |
| **Last update** | 30/11/2026, Iteration 8 UC03 and UC05 design ([C6-design.md](C6-design.md), #274 and #277) |

## Decisions that apply
- D-011, AN-C6 D45 – It6 covers UC01 and UC04 only; UC03 and UC05 are deferred to It8 (#186).
- D-014, D-021, D-032 – One submodule per component (`server/c6-portal`, `client/c6-portal`); `common` package `es.uclm.esi.iso2.common.portal`.
- D-022 – Appointments and reschedule requests are never deleted; status changes only.
- D-023, D-036 – C6 owns `RescheduleRequest`, `IncidentReport` and `SatisfactionSurvey`; changes in finished C1, C2, C4 and C5 go in separate D-036 PATCH PRs (listed in [C6-design.md](C6-design.md)).
- AN-C6 D46, D47 – Permission `USE_PATIENT_PORTAL` for `PATIENT` (C1 patch); every denied check (`ACCESS_DENIED`), access (`APPOINTMENTS_ACCESSED`) and action is audited (UC19).
- AN-C6 D48 – Server resolves the linked patient from `requester` via `IRoleManagementService.getLinkedPatientId(requester)` (`UserAccount.patientId`, C1 patch); client never supplies `patientId`.
- AN-C6 D50, D51 – UC01 lists upcoming non-cancelled appointments (`PatientAppointmentView`); confirmation is `Appointment.confirmedByPatient` (C5 patch, reset on reschedule).
- AN-C6 D52, D53 – `RescheduleRequest` (`PENDING`/`HANDLED`) does not move the appointment; C6 exposes pending-request methods for C5's future patch (`MANAGE_APPOINTMENTS`). Cancellation delegates to C5 and reverts `SchedulingNeed` to `PENDING` (C4/C5 patches).
- AN-C6 D54, D55 – `IncidentReport` (any own appointment) and `SatisfactionSurvey` (past non-cancelled own appointment, one per appointment, 4 `SurveyAspect` ratings 1..5, optional comments) are immutable once sent.

## Contracts (section 6 of #186, refined in [C6-design.md](C6-design.md))
| Operation | In one line |
|---|---|
| `getMyUpcomingAppointments(requester)` | UC01: upcoming non-cancelled own appointments as `PatientAppointmentView`; `USE_PATIENT_PORTAL`; audited. |
| `confirmAppointment(requester, appointmentId)` | UC01: delegates confirmation to C5 (`confirmedByPatient=true`, idempotent); `USE_PATIENT_PORTAL`; audited. |
| `requestReschedule(requester, appointmentId, preferredDates, reason)` | UC01: validates & stores `PENDING` `RescheduleRequest` (no duplicate pending); `USE_PATIENT_PORTAL`; audited. |
| `cancelAppointment(requester, appointmentId)` | UC01: delegates cancellation to C5 (status `CANCELLED`, reverts need to `PENDING`); `USE_PATIENT_PORTAL`; audited. |
| `getPendingRescheduleRequests(requester)`, `markRescheduleRequestHandled(requester, requestId)` | UC01/C5 handoff (#186 §9): admissions staff (`MANAGE_APPOINTMENTS`) read & handle reschedule requests. |
| `getMyAppointments(requester)` | UC04: all own appointments (past, upcoming, cancelled) as `PatientAppointmentView`; `USE_PATIENT_PORTAL`; audited. |
| `submitIncidentReport(requester, appointmentId, description)` | UC04: validates & stores immutable `IncidentReport` for any own appointment; `USE_PATIENT_PORTAL`; audited. |
| `submitSatisfactionSurvey(requester, appointmentId, ratings, comments)` | UC04: validates & stores immutable `SatisfactionSurvey` (past non-cancelled own appointment, 1 per appointment, 4 `SurveyAspect` ratings 1..5); `USE_PATIENT_PORTAL`; audited. |
| `getCompletedProcedureHistory(requester)`, `openProcedure(requester, executionId)` | UC03: own performed procedures newest first; validated report and addenda; image references when RIS/PACS is available. See D69–D72 and [C6 design](C6-design.md). |
| `getMyFollowUps(requester)`, `getClinicalGuidelines(requester, testTypeId)` | UC05: own follow-up orders, with due dates on or after today or overdue needs still pending (D73); general, optional clinical guideline text (D74, #277, #300). See [C6 design](C6-design.md). |
| Uses `IRoleManagementService`, `IAuditRecorder`, `ISystemParameterService`, `IAppointmentService` | Provided by C1, C2 and C5 (D-023; D-036 patches tracked in [C6-design.md](C6-design.md)). |

## Approved design (`doc/design/`)
| Side | Classes | File |
|---|---|---|
| common | `PatientAppointmentView`, `RescheduleRequest`, `RescheduleRequestStatus`, `SurveyAspect`, `IncidentReport`, `SatisfactionSurvey`, `IPatientAppointmentService`, `IPatientFeedbackService` | `common/C6-common.puml` |
| server | `PatientAppointmentService`, `PatientFeedbackService`, `IRescheduleRequestRepository`, `InMemoryRescheduleRequestRepository`, `IIncidentReportRepository`, `InMemoryIncidentReportRepository`, `ISatisfactionSurveyRepository`, `InMemorySatisfactionSurveyRepository` | `C6-server-design.puml` |
| client | `IU_PatientAppointments`, `IU_PatientFeedback` | `C6-client-design.puml` |

## Sub-issues

Iteration 8 design (pending review):

| Use case | common | server | client | D-036 dependencies |
|---|---|---|---|---|
| UC03 #274 (D70–D72) | `IPatientProcedureHistoryService` and its views | `PatientProcedureHistoryService` | `IU_PatientProcedureHistory` | C7 patient reads and C2 server-side imaging |
| UC05 #277 (D70, D73–D74) | `IPatientFollowUpService` and its views | `PatientFollowUpService` | `IU_PatientFollowUps` | C4 follow-up reads and C2 guidelines (#300) |

The types are defined in `common/C6-common.puml`, `C6-server-design.puml`, and `C6-client-design.puml`. Both UC03 and UC05 require the PATIENT role and USE_PATIENT_PORTAL (#186 §6). C2 audits guideline consultations through the dedicated UC05 read; shared catalogue responses omit guideline text. The proposed external contracts await owner review in PR #317. See [C6 design](C6-design.md).
Status: *open* · *PR #n open* · *merged in #n* · *deferred (Itn)*.
| Issue | Branch | Status |
|---|---|---|
| #189 UC01 – Server (C6 v1.0.0) | `feature/UC01-server` | merged in #257 |
| #188 UC01 – Client (C6 v1.0.0) | `feature/UC01-client` | merged in #264 |
| #192 UC04 – Server (C6 v1.1.0) | `feature/UC04-server` | merged in #270 |
| #191 UC04 – Client (C6 v1.1.0) | `feature/UC04-client` | merged in #271 |
| #275 UC03 – Client (C6 v1.2.0) | — | open in It8; design under #274 |
| #276 UC03 – Server (C6 v1.2.0) | — | open in It8; design under #274 |
| #278 UC05 – Client (C6 v1.3.0) | `feature/UC05-client` | implemented and tested; 1 defect in `IU_Welcome` button label pending fix |
| #279 UC05 – Server (C6 v1.3.0) | `feature/UC05-server` | implemented and tested; ready for PR |

v0.6.0 was tagged on 30/11/2026 from `b7ef516` ([PR #303](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/303));
it publishes C6 1.1.0. C7 is in progress in the same branch (UC10 and the UC09 server).

## Links
- Use case issues: #187 (UC01), #190 (UC04) · analysis: [AN-C6-DECISIONS.md](../analysis/AN-C6-DECISIONS.md), `doc/analysis/UC01-patient-appointments-sequence.puml`, `UC04-patient-feedback-sequence.puml` · design plan: [C6-design.md](C6-design.md) · use cases: `doc/use-cases/C6-use-cases.puml`

## Discrepancies between sources
- `#186` §6 drafts `getPatientAppointments(patientId)` and `submitIncidentReport(patientId, ...)`, whereas `#189` and AN-C6 D48 require resolving the patient from the authenticated `requester` (no client-supplied `patientId`). Design follows `#189` / D48 (`requester` first).
- `UC04-patient-feedback-sequence.puml` checks `belongsTo`, `isPast`, and `existsFor` on satisfaction surveys without mentioning cancelled appointments; Design additionally requires `status != CANCELLED` (`C6-design.md`, UC04 rule 5).
