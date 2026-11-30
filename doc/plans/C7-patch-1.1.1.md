# Plan – Patch of C7 client 1.1.1 (#265)

| | |
|---|---|
| **Sub-issue** | #265 · branch `feature/C7-patch-1.1.1` |
| **Use case** | #194 UC10 · component version C7 client 1.1.0 → 1.1.1 |
| **Specification** | #265 and the comment of Design (Denis Ionescu) in it |
| **Design** | error texts in [C7-design.md](C7-design.md) · tests in [C7-patch-1.1.1-test-design.md](../testing/test-cases/C7-patch-1.1.1-test-design.md) |
| **Plan approved by** | David Calzado, 30/11/2026 |

## Questions and answers
- **Q:** What does the screen check before asking for the confirmation? **A:** (Design, #265) safety checks, consent and
  contrast substance and dose when the test type needs them; the incident description when *Incident* is checked or
  *Procedure performed* is not; if not performed, *Incident* must be checked. The server still validates everything.
- **Q:** How are several errors joined? **A:** (Design, #265) with `"; "`; a single error is shown alone.
- **Micro-decision (Implementation):** the errors are listed in the order of the server (safety, consent, substance,
  dose, incident); the tests do not fix an order.
- Checked: `IU_DiagnosticReports` (UC09) already joins its errors with `"; "`, so it does not change.
- The maximum lengths are still checked only by the server (test design, section 6).

## Files
| File | Action | What |
|---|---|---|
| `client/c7-reports/src/main/java/es/uclm/esi/iso2/client/reports/presentation/IU_RecordExecution.java` | change | new private method `findFormErrors`, called by `onSaveExecution` before the confirmation; `showErrors` joins with `"; "`; Javadoc |
| `client/c7-reports/pom.xml` | change | version `1.1.1-SNAPSHOT` |
| `pom.xml` | change | `client-c7-reports` `1.1.1-SNAPSHOT` in `dependencyManagement` |
| `doc/plans/C7-context.md` | change | line of #265 |
| `doc/plans/C7-patch-1.1.1.md` | create | this plan |

The tests (`IU_RecordExecutionTest`) are already in the branch and do not change.

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`).
- [x] 1. (d574650) `IU_RecordExecution`: `findFormErrors` before the confirmation and separator `"; "` (turns the 13 red tests
  green).
- [x] 2. (a58e395) Version `1.1.1-SNAPSHOT` in both poms.
- [x] 3. (the commit of this update) Line of #265 in `C7-context.md` and final state of this plan.

## Verification
- [x] The client validates what it knows before the confirmation: TC7P-01 to 11, TC10C-28, 29 and 40.
- [x] Several errors are joined with `"; "`: TC7P-11 to 14.
- [x] `mvn -B clean verify` is green (30/11/2026, 2010 tests, 0 failures).

Baseline (30/11/2026, `f49027a`): 13 failures, all in `IU_RecordExecutionTest`, the ones announced by Testing.

Out of this branch: the versions in `agents/` go in a `docs/` pull request (rule 23).

## Status
- **In progress:** nothing
- **Next step:** push the branch and open the pull request to `develop`, when David asks for it.
- **Open questions:** none
- **Last update:** 30/11/2026, David Calzado
