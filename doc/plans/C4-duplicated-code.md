# Plan – C4 client – Duplicated code (#325)

| | |
|---|---|
| **Issue** | #325 (preventive maintenance, T.05), step of C4 · branch `bugfix/C4-duplicated-code` (from `develop` `4c8ef91`) |
| **Use case** | none: refactor of the screens of UC06 and UC07, without behaviour changes |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner |
| **Plan approved by** | David Calzado Olmo, 01/12/2026 (including the new file of rule 9) |

## Questions and answers
- **Q:** One common class for `IU_OrderProcedure` and `IU_OrderFollowUp`, with each screen keeping its form, validation and submit? **A:** yes (David, 01/12/2026).
- **Q:** Version of the client of C4? **A:** it stays at `1.1.0` until the Coordinator confirms it.

## Files
| File | Action | What |
|---|---|---|
| `client/c4-orders/src/main/java/es/uclm/esi/iso2/client/orders/presentation/OrderScreenSupport.java` | create | package-private `final` class: patient search and selection, layout of the screen, read-only table, status messages, access denied, `Option` |
| `…/presentation/IU_OrderProcedure.java`, `IU_OrderFollowUp.java` | change | use it; same constructors and public methods |
| `doc/design/README.md` | change | row in *Differences from the design*: the diagram omits the internal helper |
| `doc/plans/C4-context.md` | change | line of #325 |
| `spotbugs-exclude.xml` | not changed | no new SpotBugs finding |

No test, user text, `common`, `pom.xml` or version changes.

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`).
- [x] 1. Common class and the two screens, with the README row and the context line. — `5c5ed4f`

## Verification
- [x] `mvn -B clean verify` is green without changing any test (01/12/2026).
- [x] `mvn -B -Pmaintenance clean verify`: C4 goes from 6 duplicated blocks to 0, with no SpotBugs finding; `spotbugs-exclude.xml` did not need changes.

## Status
- **In progress:** nothing.
- **Next step:** push the branch, open the pull request (`Refs #325`) and ask the owner of C4 to approve it (D-036).
- **Open questions:** version (Coordinator).
- **Last update:** 01/12/2026, David.
