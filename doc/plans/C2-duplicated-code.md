# Plan – C2 client – Duplicated code (#325)

| | |
|---|---|
| **Issue** | #325 (preventive maintenance, T.05), step of C2 · branch `bugfix/C2-duplicated-code` (from `develop` `4c8ef91`) |
| **Use case** | none: refactor of two tabs of the screen of UC17, without behaviour changes |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by its owner |
| **Plan approved by** | David Calzado Olmo, 01/12/2026 (including the new file of rule 9) |

## Questions and answers
- **Q:** One package-private class with two static methods (no state, no inheritance) for the shared code? **A:** yes (David, 01/12/2026).
- **Q:** Version of the client of C2? **A:** it stays at `1.1.2` until the Coordinator confirms it. The design of #300
  already reserves `1.1.3` for its screen: if this refactor takes it, #300 has to move to the next patch.
- **Patch #300:** no branch or pull request on 01/12/2026; its design changes `IU_ConfigureParameters` and
  `TestTypePanel`, not the two panels of this plan.

## Files
| File | Action | What |
|---|---|---|
| `client/c2-configuration/src/main/java/es/uclm/esi/iso2/client/configuration/presentation/ParameterTabSupport.java` | create | package-private `final` class with a private constructor: `wireControls(...)` and `buildList(...)` |
| `…/presentation/ParameterGroupPanel.java`, `SchedulePanel.java` | change | use it; same constructors, texts, mnemonics and layout |
| `doc/design/README.md` | change | row in *Differences from the design*, right after the one of `C2-client-design.png`: the diagram omits the internal helper |

No test, user text, `common`, `pom.xml` or version changes. `TestTypePanel` and `InactiveGreyRenderer` stay as they
are.

## Classes and methods
```java
final class ParameterTabSupport {
    /** Single selection, grey inactive rows, selection listener, mnemonics N, S, D and the three button actions. */
    static void wireControls(JTable table, JButton btnNew, JButton btnSave, JButton btnDeactivate,
            Runnable onSelect, Runnable onNew, Runnable onSave, Runnable onDeactivate)

    /** The table in a scroll pane, with the button New below. */
    static JPanel buildList(JTable table, JButton btnNew)
}
```

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`).
- [x] 1. Common class and the two panels, with the README row. — `d567692`

## Verification
- [x] `mvn -B clean verify` is green without changing any test (01/12/2026).
- [x] `mvn -B -Pmaintenance clean verify`: the client of C2 goes from 2 duplicated blocks to 0 in total, with no new
  SpotBugs finding (0 today).
- [x] The quoted texts and mnemonics are the same before and after (each mnemonic is now written once).

## Status
- **In progress:** nothing.
- **Next step:** push the branch, open the pull request (`Refs #325`) and ask the owner of C2 to approve it (D-036).
- **Open questions:** version (Coordinator).
- **Last update:** 01/12/2026, David.
