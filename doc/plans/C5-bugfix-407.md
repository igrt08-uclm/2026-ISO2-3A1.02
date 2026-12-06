# Plan – Bugfix C5 seed `APT-0004` (#407)

| | |
|---|---|
| **Issue** | #407 *Bug (C5 seed): discharging seed patient P-0001 fails because NEED-0005 does not exist* · branch `bugfix/C5-seed-apt0004` (from `develop` `7cd5e4ee`) |
| **Use case** | Bugfix on `develop` (D-015, D-034, D-036) affecting UC12 discharge of seed patient `P-0001` |
| **Rule** | D-036: `server-c5-appointments` PATCH `1.2.3` → `1.2.4-SNAPSHOT`; `common` does not change |
| **Specification** | #407; UC12 (#280) and UC04 (`PatientFeedbackService.java:173-176` accepts `EXECUTED` past appointments) |
| **Plan approved by** | Javier Villanueva Crespo, 06/12/2026 (including branch creation, rule 9 for poms, and updating the single seed test assertion as requested by the team) |

## Decisions already taken
- **Fix in C5 seed (`AppointmentSeedData`):** change `APT-0004` (past appointment of `P-0001`, 7 days earlier) from `AppointmentStatus.BOOKED` / `"NEED-0005"` to `AppointmentStatus.EXECUTED` / `"NEED-0000"`.
  - Why: `OrderSeedData` (C4) only seeds `NEED-0001..NEED-0004`, so cancelling `APT-0004` during `dischargePatient("P-0001")` fails in C4 with `"There is no scheduling need with the id NEED-0005"`. Marking `APT-0004` as `EXECUTED` matches its clinical meaning (past appointment), keeps UC04 satisfaction surveys and incident reports working (`PatientFeedbackService.java:173-176`), and makes `cancelAppointmentsOfPatient` leave it untouched so discharging `P-0001` succeeds. Changing its `needId` from `"NEED-0005"` to `"NEED-0000"` also prevents colliding with the first new order created in a session (`ClinicalOrderService.nextNeedId()` starts at `NEED-0005` after the seed, which would otherwise collide in UC08 and UC11).
- **Versions (rule 9):** raise `server-c5-appointments` `1.2.3` → `1.2.4-SNAPSHOT` (`pom.xml:54`, `server/c5-appointments/pom.xml:15`). `common` and other modules stay unchanged.
- **Test update (approved by Javier, 06/12/2026):** update the single expected status in `AppointmentServiceTest.seedIsLoadedInAnEmptySystem` (`AppointmentServiceTest.java:1063`) from `BOOKED` to `EXECUTED` (team asked Javier to complete the full bugfix).

## Files
| File | Action | What | Step |
|---|---|---|---|
| `doc/plans/C5-bugfix-407.md` | create/update | this plan | plan |
| `server/c5-appointments/src/main/java/es/uclm/esi/iso2/server/appointments/service/AppointmentSeedData.java` | change | `APT-0004` status `BOOKED` → `EXECUTED` and Javadoc | 1 |
| `pom.xml`, `server/c5-appointments/pom.xml` | change | `server-c5-appointments` `1.2.3` → `1.2.4-SNAPSHOT` (rule 9) | 2 |
| `server/c5-appointments/src/test/java/es/uclm/esi/iso2/server/appointments/service/AppointmentServiceTest.java` | change | expect `EXECUTED` for `APT-0004` in `seedIsLoadedInAnEmptySystem` | 3 |

## How the pieces fit
```mermaid
flowchart LR
    D["lmartin: Discharge P-0001 (UC12)"] --> C5["C5 cancelAppointmentsOfPatient"]
    C5 -->|"APT-0001 (BOOKED) → CANCELLED<br/>NEED-0001 exists in C4"| C4["C4 cancelPendingNeedsOfPatient"]
    C5 -->|"APT-0004 (EXECUTED, past)<br/>left untouched"| KEEP["No call for missing NEED-0005<br/>UC04 surveys still allowed"]
    C4 --> OK["P-0001 discharged cleanly"]
```

## Steps
- [x] **1. `AppointmentSeedData`: set past seed appointment `APT-0004` to `EXECUTED`.** — `70d8df5d`
- [x] **2. Versions: `server-c5-appointments` `1.2.3` → `1.2.4-SNAPSHOT` (rule 9).** — `e5eeee51`
- [x] **3. Test & full verification: update `AppointmentServiceTest.seedIsLoadedInAnEmptySystem`, run `mvn -B -ntp -Pmaintenance clean verify`, and verify discharging `P-0001` in the rebuilt JAR.** — `c7be6323`

## Verification
- [x] `mvn -B -ntp -Pmaintenance verify` green across all 22 modules (tests, JaCoCo >= 80 % / 70 %, PMD, CPD, SpotBugs; `server-c5-appointments` 300 tests).
- [x] Rebuilt `radiodiagnostics-1.0.0-SNAPSHOT.jar`: discharging `P-0001` as `lmartin` succeeds (`Patient P-0001 discharged. Cancelled appointments: APT-0001.`, status `Inactive`), and `jfernandez` can still submit a UC04 satisfaction survey (`SRV-0001`) on `APT-0004`.
- [x] No files under `agents/` or `doc/design/` modified (rule 23).

## Status
- **In progress:** nothing.
- **Next step:** Javier pushes `bugfix/C5-seed-apt0004` and opens the pull request (`Closes #407`) for D-036 review and merge by the C5 owner (David).
- **Last update:** 06/12/2026, Javier Villanueva Crespo — steps 1–3 done and verified across all 22 modules and the rebuilt JAR.
