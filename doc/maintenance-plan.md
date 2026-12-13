# Maintenance plan

This plan covers `v1.0.0` (6 December 2026, #308). Sections marked *Proposed* remain recommendations from Testing and Coordination. The team held no further meeting to approve them.
Source of the concepts: lesson T.05 *Maintenance Management*. Standards of the lesson: ISO/IEC 12207 (life cycle),
ISO/IEC 14764 (maintenance process) and ISO/IEC 25000 (quality).

## 1. Scope
The server, client and `common` modules and their documents, after each component is finished and after v1.0.0.

## 2. Types and possible actions
| Type | Possible actions in this project |
|---|---|
| Corrective | Fix the defects found by tests or reviews (for example, those logged in `doc/testing/defects-C1-C3.md`) |
| Adaptive | *Proposed:* update the Java, Maven and plugin versions; replace the data in memory by a database if the environment requires it (D-030) |
| Perfective | Patches that add behaviour needed by later use cases: #300, #301, #302, #320, #337, #346, #347, #349, #350 and #351 |
| Preventive | Remove the duplicated code (#325) and simplify the methods of section 9 |

## 3. Roles (*Proposed*)
| Role (T.05, slide 29) | Who |
|---|---|
| Customer | SESCAM |
| Requester | Any member, through an issue |
| Claim manager (accepts or rejects, sets the type) | Coordinator, with Requirements |
| Planner | Coordinator |
| Maintenance team | Implementation and Testing, with the owner of the component |
| Maintenance manager (method and rules) | Coordinator |

## 4. Process
| Activity | How we do it |
|---|---|
| Request | Issue |
| Impact and cost/benefit analysis | *Proposed:* written in the issue: affected components, contracts, requirements and estimated hours |
| Understanding and design | Plan in `doc/plans/`; design agreed before the code |
| Approval of a finished component | Owner of the component (D-036) |
| Coding and unit tests | Own branch; **tests first**, from the table of cases (D-034): the new or changed tests are written before the fix |
| Inspection | `mvn -Pmaintenance clean verify` without new findings (rule 24 of `AGENTS.md`) and pull request reviewed by another member (D-001) |
| Integration and regression | `mvn -B verify` in CI, with the coverage minimum (D-033) |
| Acceptance | *Proposed:* manual check of the acceptance criteria of the issue |
| Documentation | Javadoc, context file, traceability matrix (D-044) and user manual (not written yet) |
| Release | Version by D-014; tag on `main` for product releases |

The order is: issue → branch → tests first → change (PATCH for a fix) → review → release.

### Regression
- After every change, all the tests of every module are run with `mvn -B clean verify`; CI runs it on each pull
  request, and a red build is not merged.
- A fixed defect keeps a test that reproduces it, so that it is detected if it comes back.
- A change in `common` is checked in all the components that use it.

## 5. Change record (*Proposed*)
A comment in the issue or pull request when the change is merged:

```
Type: corrective | adaptive | perfective | preventive
Location: modules and classes; affected inputs and outputs
Size: lines added / removed; classes changed
Effort: estimated h / real h
Problem and root cause:
Difficulty and lessons learned:
```

## 6. Versioning and configuration
- Versions follow D-014 and D-032: each module and component submodule has its own SemVer version. A change in a
  finished component is a PATCH in its own branch and pull request, approved by its owner (D-036).
- Git Flow: non-urgent defects are fixed in a branch from `develop`; a serious defect of a release is fixed in a
  `hotfix` branch merged into `main` and `develop`.
- Configuration items: code, `pom.xml` files, documents and diagrams in the repository, and the wiki.

## 7. Backlog

| Item | Type | Position at v1.0.0 |
|---|---|---|
| Follow-up and discharge changes (#300, #301, #302, #320) | Perfective | Released in `v0.10.0` with UC05 and UC12. |
| Reads for UC03 (#337, #338), notifications, tracking and statistics (#346–#351) | Perfective | Released in `v0.10.0`. See the [traceability matrix](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Requirements-traceability-matrix). |
| Duplicate C6 code (#325) | Preventive | Resolved in #396, #398 and #401. |
| Long and complex methods (#364) | Preventive | #404 split the methods listed in section 9. Similar methods across components still merit review. |
| Screen behaviour and secondary sort order | Preventive | [Testing plan, section 13, group C](testing/testing-plan.md#13-open-questions-for-design-still-not-asserted). Agree the expected behaviour before adding assertions. |
| [User manual](user-manual.md) | Documentation | Check each affected workflow when a release changes the interface. |

## 8. Maintainability
| ISO/IEC 25010 | What helps us today |
|---|---|
| Modularity | One Maven submodule per component (D-032) |
| Reusability | Shared contracts in `common` |
| Analysability | Javadoc, design diagrams, traceability matrix |
| Modifiability | Components only share contracts through `common` |
| Testability | JUnit tests and coverage minimum (D-033) |

## 9. Indicators
Measured on the main code with a simple text script, so the numbers are approximate. Before: `develop` `b0b0e01`.
After: `develop` `6d547a4`, with the preventive changes merged (1 December 2026).

| Indicator | Before | After |
|---|---:|---:|
| Classes (files) / lines | 148 / about 17,600 | 152 / about 17,600 |
| Groups of identical methods of 8 lines or more | 12 | 3 |
| Methods with cyclomatic complexity over 10 | 11 | 10 |
| Methods over 50 lines | 4 | 3 |
| Largest file, in lines | 678 | 637 |

Cyclic dependencies between modules: none (Maven rejects them); between packages and classes they are not measured.
Javadoc is published by CI; missing comments are not counted.

Measure of 5 December 2026 on `develop`, with another approximate script (it counts the decision points of each method: `if`, `for`, `while`, `case`, `catch`, `&&`, `||` and `?:`), so it is not comparable with the table above: 1,128 methods; 8 over complexity 10 and 2 over 15 (the largest is `IU_ManagePatients.isDirty`, 18); 8 over 50 lines. The full build `mvn -Pmaintenance clean verify` of `develop` ends green with the coverage minimum met.

The following findings came from the review before [#404](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/404). The method lengths and complexity estimates below describe the code before that change.

| Finding | Where | Principle |
|---|---|---|
| `showAccessDenied` repeated | [#398](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/398) moved the shared behaviour of `IU_PatientAppointments` and `IU_PatientFeedback` to `AppointmentListScreen`. | DRY |
| `readOnlyModel` repeated in two components | `OrderScreenSupport` (client C4), `IU_DiagnosticReports` (client C7); sharing it needs `common`. In client C9 the three screens share it in `ScreenSupport` (#394) | DRY |
| `hasHost` in client and server (both sides validate, D-029; Design decides if it moves to `common`) | `IU_ManageIntegrations`, `IntegrationManagementService` (C2) | DRY |
| Long method `buildBody` (75, 67 and 51 lines) | `IU_ManageWaitlist`, `IU_ManageAppointments`, `IU_DailySchedule` (client C5) | Unit size |
| Complexity about 18, 17 and 15 | `IU_ManagePatients.isDirty` (C3), `IntegrationManagementService.validate` and `IU_ManageIntegrations.onSaveConfiguration` (C2) | KISS |

## 10. Automatic report and Clean Code corrections
The report is generated with Maven by the profile `maintenance`:

```bash
mvn -Pmaintenance clean verify
```

| Tool | What it reports | Report of each module | Before (`b0b0e01`) | After (`5ab8ec7`, 4 December 2026) |
|---|---|---|---:|---:|
| PMD | Rule violations (default rules) | `target/pmd.xml` | 4 | 3 |
| CPD (part of PMD) | Duplicated blocks | `target/cpd.xml` | 11 | 1 |
| SpotBugs (successor of FindBugs) | Possible bugs in the compiled code | `target/spotbugsXml.xml` | 50 | 0 |

The findings are advisory. The workflow `.github/workflows/maintenance.yml` runs it on every pull request,
shows the number of findings in the summary of the run and uploads the reports as an artifact. The numbers of
section 9 come from a different script.

| Finding | Action | Status at `v1.0.0` |
|---|---|---|
| 8 `SE_BAD_FIELD` and 13 `CT_CONSTRUCTOR_THROW` (SpotBugs) | Fields `transient` and classes `final` | Merged (#326) |
| 29 `EI_EXPOSE_REP`/`REP2` (SpotBugs) | Accepted and justified in `spotbugs-exclude.xml` | Merged (#323) |
| 10 duplicated blocks of C4, C2, C5 and C7 (CPD) | Shared package classes `OrderScreenSupport`, `ParameterTabSupport`, `AppointmentScreenSupport` and `ReportScreenSupport` | Merged (#327, #328, #329, #330) |
| 1 duplicated block in the C6 client | #396 extracted `StatusLine`. #398 moved the remaining shared methods to `AppointmentListScreen`. The CPD count fell to 0. | Merged (#396, #398) |
| Unused field and unused import (PMD) | Removed | Merged (#324) |
| 2 empty `catch` in `PatientAppointmentService` and `PatientFeedbackService` (PMD) | One method, `PatientAppointmentViews.of`, builds the view and returns it with empty data inside the `catch` | Merged (#396) |
| 1 unused private field `patientFollowUpService` in `Main` of the client C1 (PMD), added with UC05 (#279) | The field is used when the screen of UC05 is opened | Closed |
| 2 duplicated blocks of CPD between the C9 screens, and 3 `EI_EXPOSE_REP` in `GlobalStatisticsReport` (the maps are already unmodifiable) | `ScreenSupport` shares the period fields, the footer and the read-only table (#394); the three getters are accepted in `spotbugs-exclude.xml` (#395) | Merged (#394, #395) |

The versions of the changed modules were raised after the last refactors ([#404](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/404)): C2 server 1.1.7, and the clients of C3 1.1.1, C4 1.2.1 and C5 1.2.1 (D-014, D-036). On 5 December 2026 the full build with the maintenance profile on that change reported 0 findings of PMD, CPD and SpotBugs in the 22 modules, with 2,743 tests and 0 failures; the maintenance report of the release pull request ([#411](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/411)) passed.

## 11. Known limitations
- The desktop client uses simulated hospital services and keeps data in memory. Web and mobile clients and a DICOM viewer are outside the team’s scope for this version (D-016, D-027, D-030).
- The user manual ([`user-manual.md`](user-manual.md)) covers the use cases of `v1.0.0`; it must be revised in each later release.

## 12. Costs and reengineering (T.05)
- Maintenance is 65-85 % of the total cost of a system, and it grows over the years. For that reason the cheapest
  change is the one that is not needed: the preventive rounds (#325, #364) and the tests first reduce future cost.
- A defect is cheaper to fix in the phase where it was introduced. We keep requirements, design and plans updated
  in the same pull request as the code, because documents are easier to change than code.
- The project has no legacy code: the system was built in 2026 and the data is in memory (D-030). If the real
  environment requires a database, that is adaptive maintenance, and it would follow the three stages of
  reengineering: reverse engineering (recover the model from the code), restructuring (change the persistence
  classes without changing the contracts of `common`) and forward engineering (the new implementation).
- The preventive rounds are restructuring: the shared support classes change the structure and not the behaviour.

## 13. Change records
Size counts lines added and removed in each pull request. The [hours workbook](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Planification#real-hours) records effort by task. Several changes can share an entry, so the workbook cannot always give hours per pull request.

| Pull request | Type | Location | Size | Problem and lesson |
|---|---|---|---|---|
| #323 | Preventive (tooling) | Root `pom.xml`, `spotbugs-exclude.xml` | 153 / 0, 3 files | There was no measure of quality. The profile `maintenance` gives PMD, CPD and SpotBugs reports; it only reports, so it does not block anyone. |
| #324 | Preventive | Two classes with an unused field and import (PMD) | 0 / 3, 2 files | Small cleanups are easy to do when the report shows them (boy scout). |
| #326 | Preventive | Screens and `PatientService`: `transient` fields, `final` classes | 18 / 18, 10 files | 8 `SE_BAD_FIELD` and 13 `CT_CONSTRUCTOR_THROW`. The 29 `EI_EXPOSE_REP` were accepted and justified in #323 because the models are shared on purpose. |
| #327 | Preventive | `OrderScreenSupport` (client C4) | 734 / 742, 6 files | Duplicated screen code. A shared class in the same package avoids touching `common`. |
| #328 | Preventive | `ParameterTabSupport` (client C2) | 127 / 57, 5 files | Same problem; the two tabs now share the code. |
| #329 | Preventive | `AppointmentScreenSupport` (client C5) | 163 / 102, 5 files | Same problem in the appointment screens. |
| #330 | Preventive | `ReportScreenSupport` (client C7) | 148 / 84, 6 files | Same problem in the report screens. The owner of the component approved it (D-036). |
| #394 | Preventive | `ScreenSupport` (client C9) | 91 / 121, 4 files | The three C9 screens repeated the reading of the period, the footer and the read-only table; CPD reported 2 duplicated blocks. One package class removes them and no test changed. |
| #395 | Preventive (tooling) | `spotbugs-exclude.xml` | 10 / 0, 1 file | 3 `EI_EXPOSE_REP` in `common` (`GlobalStatisticsReport`) were not seen because the per-module report of C9 did not include `common`. The maps are already unmodifiable copies, so the getters are accepted. Lesson: run the report of `common` when a shared class changes. |
| #396 | Preventive | `PatientAppointmentViews` (server C6), `StatusLine` (client C6) | 110 / 85, 8 files | Two services had the same block with an empty `catch`, and the three portal screens the same status line. One method and one class replace them. The next change (#398) removed the remaining duplication. |
| [#398](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/398) | Preventive | C6 client | 160 / 218, 3 files | The two appointment screens now inherit the common list and messages from `AppointmentListScreen`. |
| [#399](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/399) | Corrective | UC03 | 14 / 9, 5 files | The welcome button and screen title now both say *My Procedure History*. |
| [#400](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/400) | Corrective | UC08 and UC21 | 41 / 11, 9 files | The order table cut off values and the statistics button used different capitalisation from its screen. |
| [#401](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/401) | Preventive | C6 and C8 | 66 / 67, 5 files | The last duplicated block on the server and the C8 findings disappeared from the maintenance reports. |
| [#404](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/404) | Preventive | C2, C3, C4 and C5 | 127 / 100, 12 files | The team split long methods, including the patient form's change check. |
| [#408](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/408) | Corrective | C5 sample appointments | 54 / 7, 5 files | Discharge failed for `P-0001` ([#407](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/407)). The fix corrected the state and scheduling reference of `APT-0004`. Testing checked both discharge and the survey. |

The [final regression run](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Test-Reports) passed all 2,743 tests. The final counts under the configured rules were 0 PMD violations, 0 CPD blocks and 0 SpotBugs findings.
