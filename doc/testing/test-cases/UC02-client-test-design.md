# Test design · UC02 – My notifications screen (C8 v1.0.0) · #285

Table of cases for `IU_Notifications` (`client/c8-notifications`) and for the button *My notifications* of `IU_Welcome` (`client/c1-access`). Written by Requirements (David) from `doc/plans/C8-design.md` (table `IU_Notifications`) and `doc/plans/UC02-client.md`, not from the code (rule 17). The JUnit tests are written from this table before the screen; the implementer does not change them. To be confirmed by Testing (Adam Gouram). Fake: `INotificationService` with a scripted answer (list, `AccessDeniedException`, `ValidationException` or a `RuntimeException`) that records the requester of every call. The tests read the screen through getters (table, status message, buttons), without showing a window.

**Fixtures:** `requester = "patient"`. N1: reminder, `SENT`, channel `EMAIL`, 2026-11-10 10:00, text "Reminder: ..."; N2: report notice, `FAILED`, channel `SMS`, 2026-11-09 09:30; N3: reminder, `NOT_DELIVERED`, channel `null`, 2026-11-08 08:05. The fake returns them newest first.

## Parameters and values
| Parameter or state | Classes | Boundaries / error guessing |
|---|---|---|
| answer of the service | list with notifications; empty list; `AccessDeniedException`; `ValidationException`; `RuntimeException` | one single notification; every status and type; channel `null` |
| calls | first load; second load | the second replaces the rows |
| welcome button | permission `USE_PATIENT_PORTAL` yes/no; action `null`/given | click |

## Cases - screen
| ID | Input / precondition | Expected result |
|---|---|---|
| TC02C-01 | `loadNotifications()` with N1, N2, N3 | three rows; columns in this order: `Date`, `Type`, `Status`, `Message` |
| TC02C-02 | the same | dates as `10/11/2026 10:00`, `09/11/2026 09:30`, `08/11/2026 08:05` |
| TC02C-03 | the same | types `Reminder`, `Report available`, `Reminder`; statuses `Sent`, `Failed`, `Not delivered`; the message is the text of each notification |
| TC02C-04 | the same | the rows keep the order received (newest first); the client does not sort again |
| TC02C-05 | a cell is edited | no cell is editable |
| TC02C-06 | empty list | table empty; status message exactly "You have no notifications." |
| TC02C-07 | `AccessDeniedException` | table empty; message exactly "You do not have permission to consult notifications."; only `Back` is enabled |
| TC02C-08 | `ValidationException` with "No patient record is linked to this user account" | table empty; that exact text is shown |
| TC02C-09 | `RuntimeException` | table empty; message exactly "The notifications could not be loaded."; the exception does not reach the user |
| TC02C-10 | `Back` | the `onBack` action runs once; `Back` is enabled in every state (list, empty, denied, error) |
| TC02C-11 | the service is called | once per `loadNotifications()`, with the requester exactly as given |
| TC02C-12 | `loadNotifications()` twice | the rows of the second call replace the first ones (they are not added) |

## Cases - welcome button
| ID | Input / precondition | Expected result |
|---|---|---|
| TC02C-13 | permission `USE_PATIENT_PORTAL` and an action | the button `My notifications` exists; a click runs the action once |
| TC02C-14 | without the permission | no such button |
| TC02C-15 | with the permission and a `null` action | no such button |
| TC02C-16 | the other buttons | they keep their text and action; `Log out` is still the last one; the previous constructors still work (the existing `IU_Welcome*Test` classes pass unchanged) |

## Doubts (to confirm before writing the tests)
- Whether the screen loads by itself when it is created (plan, question 4). The table assumes it does not.
- Order of the message column when the text is very long: not specified; not tested.

## Not covered here
The server (`UC02-server-test-design.md`), the choice of the mnemonic of the button, the window title (set by `Main`, which cannot be tested without a screen) and the wiring.
