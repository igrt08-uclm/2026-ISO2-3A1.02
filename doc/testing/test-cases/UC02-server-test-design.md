# Test design · UC02 – Notifications and reminders (C8 v1.0.0) · #286

Table of cases for `NotificationService`, `NotificationTimer`, `InMemoryNotificationRepository`, `MessagingGatewaySimulator` and `NotificationTexts` (`server/c8-notifications`). Written by Requirements (David) at the request of the team, from `doc/plans/C8-design.md` (rules, texts, Q1–Q7) and `doc/plans/UC02-server.md` (approved answers), not from the code (rule 17). The JUnit tests are written from this table by another session; the implementer does not change them. To be confirmed by Testing (Adam Gouram). Fakes: C1 roles/permissions (`IRoleManagementService`, with `getLinkedPatientId`), audit recorder, `IReminderAppointmentReader`, `IReportNoticeReader`, `IPatientContactReader`, `ITestTypeReader`, `IMessagingGateway` (scripted result: `true`, `false` or throws) and a fixed `Clock`; every fake records its calls.

**Fixtures:** now = 2026-11-10 10:00 (fixed `Clock`). `patient` with `USE_PATIENT_PORTAL`, linked to patient `P1`; `staff` without it; `unlinked` with the permission and no linked patient. Patients: `P1` active with e-mail and phone; `P2` active with phone only (e-mail blank); `P3` active with neither; `P4` inactive. Appointments (as returned by C5, already in the window): `A1` of `P1`, test type `T1` (name "MRI", preparation "Fast for 6 hours"), 2026-11-10 18:30, room R1; `A2` of `P2`, test type `T2` (no preparation), 2026-11-11 09:00, room R2. Validated reports: `RP1` of `P1`, `RP2` of `P2`.

## Parameters and values
| Method | Parameter or state | Classes | Boundaries / error guessing |
|---|---|---|---|
| `checkNotifications` | window | `[now, now+24h)` passed to C5 | exactly `now` and `now + 24 h` as arguments; the reader decides the limits |
| | existing notification | none; `SENT`; `NOT_DELIVERED`; `FAILED` | one per appointment or report; ids unchanged on retry |
| | patient | active; inactive; unknown (`null`) | e-mail blank (`""`, `"   "`) and `null`; phone blank |
| | test type | found; with preparation; without; `null` | blank preparation |
| | gateway | `true`; `false`; throws | an exception in one item and not in the next |
| `getMyNotifications` | requester | with permission; without; `null`/blank | `""`, `"   "` |
| | linked patient | linked; `null`; blank | |
| | notifications | none; several; other patients'; every status | same `date` on two notifications |
| `NotificationTimer` | interval | default 1 h; short (constructor) | `start` twice; `stop` without `start`; `checkNotifications` throws |

## Cases — reminders (step 6)
| ID | Input / precondition | Expected result |
|---|---|---|
| TC02S-01 | `A1` (`P1`, e-mail and phone), gateway `true` | one notification `REMINDER`, `SENT`, channel `EMAIL`, `appointmentId = A1`, `reportId = null`, `date = now`; sent to the e-mail; text as in TC02S-33 with preparation |
| TC02S-02 | `checkNotifications` | C5 is asked once with exactly `now` and `now.plusHours(24)` |
| TC02S-03 | `A2` (`P2`, e-mail blank) | channel `SMS`, sent to the phone; `SENT` |
| TC02S-04 | `P1` with e-mail `null`, and with e-mail `"   "` | SMS in both cases |
| TC02S-05 | `P3` (no e-mail, no phone) | notification `NOT_DELIVERED`, `channel = null`; the gateway is not called; audit `NOTIFICATION_NOT_DELIVERED` |
| TC02S-06 | gateway returns `false` | notification `FAILED`, channel as chosen; audit `NOTIFICATION_FAILED`; no exception |
| TC02S-07 | gateway throws | same as TC02S-06; the check goes on with the next appointment |
| TC02S-08 | existing reminder of `A1` with `SENT` | skipped: the gateway is not called, nothing saved or audited |
| TC02S-09 | existing reminder of `A1` with `NOT_DELIVERED` | skipped as TC02S-08 |
| TC02S-10 | existing reminder of `A1` with `FAILED`, gateway `true` | the same notification (same id) is updated: `SENT`, new `date`, channel; there is still only one for `A1` |
| TC02S-11 | `FAILED` again | still `FAILED`; tried again in the next check |
| TC02S-12 | patient unknown (`getPatientContact` returns `null`) | skipped: nothing saved, nothing audited, gateway not called |
| TC02S-13 | patient `P4` inactive | skipped as TC02S-12 |
| TC02S-14 | `getTestTypeForNotifications` returns `null` | the text is sent without the test name ("an appointment on ...") |
| TC02S-15 | test type without preparation (`T2`, `null` and blank) | the text ends with "No preparation is needed." |
| TC02S-16 | no appointments in the window | nothing saved, nothing audited, gateway not called; no exception |
| TC02S-17 | `A3` of `P4` (skipped) followed by `A1` | `A1` is still processed |
| TC02S-18 | each result | audit user `system`, action `NOTIFICATION_SENT` / `NOTIFICATION_FAILED` / `NOTIFICATION_NOT_DELIVERED`, target `PATIENT:<patientId>`; the audit has no text of the message |
| TC02S-19 | the same check run twice with the gateway always `true` | the second run sends nothing and saves nothing (D91) |
| TC02S-20 | new notification ids | taken from the repository counter: `NOT-0001`, `NOT-0002`, ... |

## Cases — report notices (step 7)
| ID | Input / precondition | Expected result |
|---|---|---|
| TC02S-21 | `RP1` (`P1`), gateway `true` | one notification `REPORT_AVAILABLE`, `SENT`, `reportId = RP1`, `appointmentId = null`, text "A new diagnostic report is available. You can consult it in the patient portal."; audit `NOTIFICATION_SENT` |
| TC02S-22 | the text of the notice | contains no content of the report |
| TC02S-23 | `RP2` (`P2`, phone only) | channel `SMS`, `SENT` |
| TC02S-24 | patient without e-mail and phone | `NOT_DELIVERED`, `channel = null`, audit `NOTIFICATION_NOT_DELIVERED` |
| TC02S-25 | gateway `false`, then throws | `FAILED` in both cases; audit `NOTIFICATION_FAILED` |
| TC02S-26 | existing notice with `SENT` or `NOT_DELIVERED` | skipped |
| TC02S-27 | existing notice with `FAILED` | retried in every check, with no 24 h limit (answer 13); same id, updated in place |
| TC02S-28 | patient inactive or unknown | skipped: nothing saved, nothing audited |
| TC02S-29 | one report fails (gateway throws) | the next report is still processed |
| TC02S-30 | no validated reports | nothing saved; no exception |
| TC02S-31 | one check with reminders and reports | both paths run in the same call; each creates its own notification |
| TC02S-32 | an exception of a reader (C5, C7, C3 or C2) | to be decided (see Doubts) |

## Cases — texts (step 5)
| ID | Input / precondition | Expected result |
|---|---|---|
| TC02S-33 | `reminderText("MRI", 2026-11-10 18:30, "R1", "Fast for 6 hours")` | exactly "Reminder: you have an appointment for MRI on 10/11/2026 at 18:30 in room R1. Preparation: Fast for 6 hours" |
| TC02S-34 | same, preparation `null` and blank | exactly "Reminder: you have an appointment for MRI on 10/11/2026 at 18:30 in room R1. No preparation is needed." |
| TC02S-35 | test type name `null` | exactly "Reminder: you have an appointment on 10/11/2026 at 18:30 in room R1. ..." |
| TC02S-36 | `reportNoticeText()` | exactly the text of TC02S-21 |

## Cases — consulting the notifications (step 8)
| ID | Input / precondition | Expected result |
|---|---|---|
| TC02S-37 | `patient`, three notifications of `P1` (statuses `SENT`, `FAILED`, `NOT_DELIVERED`) and one of `P2` | the three of `P1`, every status, and none of `P2` |
| TC02S-38 | different dates | newest `date` first |
| TC02S-39 | `staff` without permission | `AccessDeniedException`; audit `ACCESS_DENIED` with target `USE_PATIENT_PORTAL`; no notification read; no `NOTIFICATIONS_ACCESSED` |
| TC02S-40 | `null` and blank requester | access denied |
| TC02S-41 | `unlinked` (linked patient `null`, then blank) | `ValidationException` exactly "No patient record is linked to this user account"; no audit entry of access |
| TC02S-42 | success | audit `NOTIFICATIONS_ACCESSED` once with target `PATIENT:P1` and the requester as user |
| TC02S-43 | patient without notifications | empty list; audit `NOTIFICATIONS_ACCESSED` still recorded; no exception |
| TC02S-44 | the client never sends a patient id | the patient comes only from `getLinkedPatientId(requester)` |
| TC02S-45 | the returned list is modified by the caller | the repository is not changed |
| TC02S-61 | two notifications with the same `date` | the one with the higher id comes first (the order is always the same; review of #382) |

## Cases — timer (step 9)
| ID | Input / precondition | Expected result |
|---|---|---|
| TC02S-46 | `start()` | `checkNotifications` runs once at the start, without waiting |
| TC02S-47 | short interval given in the constructor | it runs again after each interval (a test with a few milliseconds, no real hour) |
| TC02S-48 | default interval | exactly 1 hour (checked through the constructor or a getter, not by waiting) |
| TC02S-49 | `stop()` | no more runs after it; the thread ends |
| TC02S-50 | `checkNotifications` throws once | the timer keeps running and the next run happens |
| TC02S-51 | `start()` twice | only one schedule is active |
| TC02S-52 | `stop()` without `start()` | no exception |

## Cases — repository and simulator (steps 3–4)
| ID | Input / precondition | Expected result |
|---|---|---|
| TC02S-53 | `save` then `findById` | the same notification; unknown id gives `null` |
| TC02S-54 | `findReminderOf(A1)`; unknown appointment | the reminder; `null` |
| TC02S-55 | `findReportNoticeOf(RP1)`; unknown report | the notice; `null` |
| TC02S-56 | `findByPatient(P1)`; patient without notifications | only those of `P1`; empty list |
| TC02S-57 | `findAll`; `save` of the same id twice | all of them; one entry (updated in place) |
| TC02S-58 | `nextNotificationId()` three times | `NOT-0001`, `NOT-0002`, `NOT-0003` |
| TC02S-59 | simulator by default | `send(...)` returns `true`; no real message is sent |
| TC02S-60 | `setAvailable(false)`, then `true` | `send(...)` returns `false`, then `true` |

## Doubts (to confirm before writing the tests)
- TC02S-32: what the check does when a reader throws (it is not in the design). Proposal: the check does not stop; the item is skipped and nothing is saved.
- Window limits: the design leaves `from ≤ start < to` to the C5 reader, so the service is only checked on the arguments it passes (TC02S-02).
- Audit user: `system` for the timer. If C1 does not accept it as a role, no `SYSTEM` role is asserted (as in UC21).

## Not covered here
The client `IU_Notifications` (its own table in the client step), the wiring in the client `Main`, and the readers of the patches (their own designs).
