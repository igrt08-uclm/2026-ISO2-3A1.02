# Plan – C7 client – Duplicated code (#325)

| | |
|---|---|
| **Issue** | #325 (preventive maintenance, T.05), step of C7 · branch `bugfix/C7-duplicated-code` (from `develop` `4c8ef91`) |
| **Use case** | none: refactor of the screens of UC09 and UC10, without behaviour changes |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner |
| **Plan approved by** | David Calzado Olmo, 01/12/2026 (including the new files of rule 9) |

## Questions and answers
- **Q:** One package-private class for `IU_DiagnosticReports` and `IU_RecordExecution`? **A:** yes (David, 01/12/2026).
- **Q:** Version of the client of C7? **A:** it stays at `1.1.1` until the Coordinator confirms it.

## Baseline (`mvn -B clean verify -Pmaintenance`, `develop` `4c8ef91`)
Green build, 88 tests in the module. `client/c7-reports`: 1 duplicated block (lines 185-205 of both screens),
0 PMD violations, 0 SpotBugs findings.

## Files (all Java files in `client/c7-reports/.../client/reports/presentation/`)
| File | Action | What |
|---|---|---|
| `ReportScreenSupport.java` | create | package-private `final` class, private constructor, static methods with Javadoc: `constraints(column, row)`, `addField(form, row, text, component, target)`, `buildFooter(status, onBack, buttons...)` |
| `IU_DiagnosticReports.java`, `IU_RecordExecution.java` | change | use it; each screen keeps its buttons, mnemonics and listeners; same constructors and public methods |
| `doc/design/README.md` | change | row in *Differences from the design*: the diagram omits the internal helper |
| `doc/plans/C7-context.md` | change | line of #325 |
| `doc/plans/C7-duplicated-code.md` | create | this plan |

Not changed: tests, user texts, `common`, `pom.xml`, versions, `.puml`, `spotbugs-exclude.xml`.

`showErrors`, `showAccessDenied` and `showInformation` stay in each screen: the `denied` guard works differently.

`buildFooter` keeps the order: status in the centre, action buttons, then `Back` (`K`). Mnemonics `S`, `V`, `A`
(reports) and `A` (execution) do not change.

## Steps
- [x] 1. Common class and the two screens, with the README row and the context line. — `200d8d3`

## Verification
- [x] `mvn -B clean verify` is green without changing any test; C7 client coverage: 99.6 % lines, 95.2 % branches (01/12/2026).
- [x] `-Pmaintenance`: C7 client goes from 1 duplicated block to 0, with 0 PMD and 0 SpotBugs findings.
- [x] Quoted texts and mnemonics compared before and after; existing Javadoc kept.

## Status
- **In progress:** nothing.
- **Next step:** push the branch, open the pull request (`Refs #325`) and ask the owner of C7 to approve it (D-036).
- **Open questions:** version (Coordinator).
- **Last update:** 01/12/2026, David.
