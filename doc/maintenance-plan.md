# Maintenance plan (draft)

Draft for issue #308. Nothing here is approved: the points marked *Proposed* need a decision of the team.
Source of the concepts: lesson T.05 *Maintenance Management*.

## 1. Scope
The server, client and `common` modules and their documents, after each component is finished and after v1.0.0.

## 2. Types and possible actions
| Type | Possible actions in this project |
|---|---|
| Corrective | Fix the defects found by tests or reviews (for example, those logged in `doc/testing/defects-C1-C3.md`) |
| Adaptive | *Proposed:* update the Java, Maven and plugin versions; replace the data in memory by a database if the environment requires it (D-030) |
| Perfective | Patches that add behaviour needed by later use cases: #300, #301, #302 and #320 |
| Preventive | Remove the duplicated code and simplify the methods of section 9 |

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
| Coding and unit tests | Own branch; tests from the table of cases (D-034) |
| Inspection | Pull request reviewed by another member (D-001) |
| Integration and regression | `mvn -B verify` in CI, with the coverage minimum (D-033) |
| Acceptance | *Proposed:* manual check of the acceptance criteria of the issue |
| Documentation | Javadoc, context file, traceability matrix (D-044) and user manual (not written yet) |
| Release | Version by D-014; tag on `main` for product releases |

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
| Item | Type |
|---|---|
| #300, #301, #302 and #320 | Perfective |
| Duplicated and long code of section 9 (one issue each, not created yet) | Preventive |
| User manual | Documentation |

## 8. Maintainability
| ISO/IEC 25010 | What helps us today |
|---|---|
| Modularity | One Maven submodule per component (D-032) |
| Reusability | Shared contracts in `common` |
| Analysability | Javadoc, design diagrams, traceability matrix |
| Modifiability | Components only share contracts through `common` |
| Testability | JUnit tests and coverage minimum (D-033) |

## 9. Indicators and first findings
Measured on `develop` (`b0b0e01`, 1 December 2026) on the main code with a simple text script, so the numbers are
approximate: 148 files, about 17,600 lines, 939 methods found.

| Indicator | Result |
|---|---|
| Repeated code | 12 groups of identical methods of 8 lines or more |
| Cyclomatic complexity | 11 methods over 10 |
| Unit size | 4 methods over 50 lines; the largest file has 678 lines |
| Cyclic dependencies | Between modules none (Maven rejects them); between packages and classes not measured |
| Javadoc | Published by CI; missing comments not counted |
| Non-compliance with rules | Not measured |

Examples to improve (preventive maintenance):

| Finding | Where | Principle |
|---|---|---|
| `onSearch`, `selectedRowChanged`, `buildFooter`, `displayPatients` and `readTestTypes` repeated | `IU_OrderProcedure` and `IU_OrderFollowUp` (client C4) | DRY |
| `buildFooter` repeated three times | `IU_DailySchedule`, `IU_ManageAppointments`, `IU_ManageWaitlist` (client C5) | DRY |
| `hasHost` in client and server (candidate: both sides validate, D-029; Design decides if it moves to `common`) | `IU_ManageIntegrations`, `IntegrationManagementService` (C2) | DRY |
| `buildList` repeated | `ParameterGroupPanel`, `SchedulePanel` (client C2) | DRY |
| Long method `buildBody` (75 lines) | `IU_ManageWaitlist` (client C5) | Unit size |
| `validate` with complexity about 17 | `IntegrationManagementService` (server C2) | KISS |

No change is made to these classes until the team decides when, and each one needs its own issue.

## 10. Known limitations
- The data is kept in memory (D-030).
- There is no user manual yet.
