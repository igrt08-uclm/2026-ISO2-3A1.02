# Context – C8 Notifications (#284)

> Read first in step 1 of the cycle in [AGENTS.md](../../AGENTS.md) (D-047). Every line cites its source (rule 12); if
> a line disagrees with its source, the source wins (rule 11). Every pull request of C8 updates the lines of its own
> sub-issue. Template: [CONTEXT-TEMPLATE.md](CONTEXT-TEMPLATE.md).

| | |
|---|---|
| **Component** | C8 Notifications · module `c8-notifications` (server and client) · UC02 → 1.0.0 ([agents/components.md](../../agents/components.md)) |
| **Iteration** | It9 · Milestone 6 · use case issue #284 |
| **Last update** | 04/12/2026, Denis Ionescu, `feature/c8-design-it9` (design) |

## Decisions that apply
- D-016 – The messaging service is simulated: no real message leaves the system.
- D-022 – Nothing is deleted; a failed notification is updated, not replaced.
- D-023, D-036 – C8 reads C2, C3, C5 and C7 only through the readers of patches #347, #348, #350 and #351.
- D-024 – Inactive (discharged) patients get no notifications.
- AN-C8 D89–D95 – hourly check, `Notification`, once per appointment/report, retries, channel, audit ([C8-design.md](C8-design.md) Q1–Q7).
- AN-C6 D46–D48 – `USE_PATIENT_PORTAL`, every portal access audited, linked patient resolved on the server.

## Contracts (as designed in [C8-design.md](C8-design.md))
| Operation | In one line |
|---|---|
| `getMyNotifications(requester)` | Notifications of the linked patient, newest first, every status. |
| `checkNotifications()` (server only) | Hourly: reminders for the next 24 hours and notices of validated reports. |
| Uses `findAppointmentsStartingBetween`, `findValidatedReports`, `getPatientContact`, `getTestTypeForNotifications` | Internal readers of C5, C7, C3 and C2. |

## Approved design (`doc/design/`)
| Side | Classes | File |
|---|---|---|
| common | `Notification`, `NotificationType`, `NotificationStatus`, `NotificationChannel`, `INotificationService` | `common/C8-common.puml` |
| server | `NotificationService`, `NotificationTimer`, `IMessagingGateway`, `MessagingGatewaySimulator`, `INotificationRepository`, `InMemoryNotificationRepository` | `C8-server-design.puml` |
| client | `IU_Notifications` | `C8-client-design.puml` |

## Sub-issues
| Issue | Branch | Status |
|---|---|---|
| #284 UC02 – design | `feature/c8-design-it9` | in progress |

## Links
- #284, #356, #347, #348, #350, #351 · analysis: [AN-C8-DECISIONS.md](../analysis/AN-C8-DECISIONS.md), `doc/analysis/UC02-notifications-sequence.puml` · plan: [C8-design.md](C8-design.md)

## Discrepancies between sources
- None known.
