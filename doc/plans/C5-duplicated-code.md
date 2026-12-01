# Plan – C5 client – Duplicated code (#325)

| | |
|---|---|
| **Issue** | #325 (preventive maintenance, T.05), step of C5 · branch `bugfix/C5-duplicated-code` (from `develop` `4c8ef91`) |
| **Use case** | none: refactor of the screens of UC13 and UC15, without behaviour changes |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner |
| **Plan approved by** | David Calzado Olmo, 01/12/2026 (including the two new files of rule 9) |

## Questions and answers
- **Q:** One common class for `IU_ManageAppointments` and `IU_ManageWaitlist` with the footer and the status line, with each screen keeping its tables, loading and actions? **A:** yes (David, 01/12/2026).
- **Q:** Version of the client of C5? **A:** it stays at `1.2.0` until the Coordinator confirms it.

## Files
| File | Action | What |
|---|---|---|
| `client/c5-appointments/src/main/java/es/uclm/esi/iso2/client/appointments/presentation/AppointmentScreenSupport.java` | create | package-private `final` class: footer with *Back*, status line (information, errors, confirmation), access denied |
| `…/presentation/IU_ManageAppointments.java`, `IU_ManageWaitlist.java` | change | use it (`transient` field); same constructors and public methods |
| `doc/design/README.md` | change | row in *Differences from the design*: the diagram omits the internal helper |
| `spotbugs-exclude.xml` | not changed | no new SpotBugs finding expected |

No test, user text, `common`, `pom.xml`, `IU_DailySchedule` or version changes.

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`).
- [x] 1. Common class and the two screens, with the README row. — `ab412e9`

## Verification
- [x] `mvn -B clean verify` is green without changing any test (01/12/2026).
- [x] `mvn -B -Pmaintenance clean verify`: the C5 client goes from 1 duplicated block to 0, with no SpotBugs finding; `spotbugs-exclude.xml` did not need changes.

## Status
- **In progress:** nothing.
- **Next step:** push the branch, open the pull request (`Refs #325`) and ask the owner of C5 to approve it (D-036).
- **Open questions:** version (Coordinator).
- **Last update:** 01/12/2026, David.
