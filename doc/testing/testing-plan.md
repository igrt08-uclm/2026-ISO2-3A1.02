# Testing Plan

> Original plan by Testing (Adam Gouram), 6 December 2026. Release evidence checked on 13 December 2026.
>
> **Status:** Final for Iteration 11 (Transition), tracked in issue [#308](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/308) (agreed in [Meeting 6](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-6), §4.11; [DECISIONS.md](../../DECISIONS.md) D-028). Structure adapted from IEEE 829 / ISO/IEC/IEEE 29119-3 (*Software Testing — Test Documentation*).

## Table of contents

1. [Purpose and scope](#1-purpose-and-scope)
2. [References](#2-references)
3. [Test items](#3-test-items)
4. [Approach](#4-approach)
5. [Pass/fail and exit criteria](#5-passfail-and-exit-criteria)
6. [Suspension and resumption criteria](#6-suspension-and-resumption-criteria)
7. [Deliverables](#7-deliverables)
8. [Environment and tools](#8-environment-and-tools)
9. [Roles and responsibilities](#9-roles-and-responsibilities)
10. [Schedule](#10-schedule)
11. [Risks and mitigations](#11-risks-and-mitigations)
12. [Current status](#12-current-status)
13. [Open questions for Design still not asserted](#13-open-questions-for-design-still-not-asserted)

---

## 1. Purpose and scope

This plan defines the test strategy, coverage criteria, environment, deliverables, schedule, risks, and verification status for the **Radiodiagnostics and Medical Imaging Management System of SESCAM** (UCLM Software Engineering II, team 3A1.02). The system implements 22 functional requirements (`FR01`–`FR22`, 1 FR = 1 UC; [DECISIONS.md](../../DECISIONS.md) D-002) organised into nine components (`C1`–`C9`; D-012) as a Java 21 client–server desktop application.

### In scope

- **Shared contracts and domain models (`common`):** domain validation, enums, exceptions, view DTOs, and default contract behaviour.
- **Server components (`server/c1-access` to `server/c9-statistics`):** service business logic, permission enforcement, audit logging (FR19), seed data, gateway simulators, and in-memory repositories.
- **Client components (`client/c1-access` to `client/c9-statistics`):** Swing presentation screens (`IU_*`), form validation, confirmation dialogs, error handling, and `IU_Welcome` navigation.
- **Cross-component patches (D-036):** regression and new-behaviour verification whenever a finished component is patched for a downstream component.
- **Quality attributes (D-029):** ISO/IEC 25010 *Security* (non-repudiation via audit log and permission checks), *Functional suitability* (functional appropriateness), and *Usability* (user error protection via validation and confirmations).

### Out of scope

- **Real external hospital systems:** SSO (`IAuthenticatorSystem`), EHR, Admissions, and RIS/PACS are simulated behind interfaces; no integration test calls a live hospital endpoint ([DECISIONS.md](../../DECISIONS.md) D-016, D-031 A5).
- **Database persistence:** all repositories keep data in memory while the program runs; no database or SQL/persistence testing is performed (D-030, D-031 A10).
- **Network communication:** client–server calls are simulated as direct Java calls inside one JVM (`Main`); no REST, socket, or network-latency testing is performed (D-016).
- **Web/mobile clients and DICOM viewers:** only one Java Swing desktop client is built (D-027, D-030, D-031 A9).
- **Performance, load and stress testing** fall outside the documented plan for `v1.0.0`. Section 12 reports functional tests and coverage only.

---

## 2. References

| Source | Relevant items |
|---|---|
| [DECISIONS.md](../../DECISIONS.md) | **D-001** (branch protection & PR review), **D-014 / D-032 / D-036** (SemVer, component submodules & patches), **D-016 / D-027 / D-030 / D-031** (architecture, Swing, in-memory data, simulators & assumptions), **D-025** (Spec-Driven Development), **D-028** (It11 delivery & schedule), **D-029** (ISO/IEC 25010 critical attributes), **D-033** (80 % line / 70 % branch coverage gate), **D-034** (S.04.01 tests, Javadoc, reference repo), **D-038** (coordinator PR approval), **D-043** (token usage), **D-044** (requirements traceability matrix), **D-048** (PR links, shared docs & Implementation↔Testing handoff). |
| [AGENTS.md](../../AGENTS.md) | **Rule 17** (tests as in S.04.01; never alter expected values to pass), **Rule 19** (token counting), **Rule 20** (traceability matrix), *Decision ownership*, and *Cross-agent handoff*. |
| Repository docs | [doc/guidelines.md](../guidelines.md) (section *T4. Testing*), [agents/components.md](../../agents/components.md), [agents/architecture.md](../../agents/architecture.md), [agents/token-efficiency.md](../../agents/token-efficiency.md), [doc/maintenance-plan.md](../maintenance-plan.md), [doc/testing/defects-C1-C3.md](defects-C1-C3.md), [doc/testing/test-cases/README.md](test-cases/README.md). |
| Course lessons | **T.04** (*Testing Management*: equivalence classes, boundary values, error guessing, each-use/pairwise combinations, decision, condition/decision, MC/DC), **S.04.01** (*JUnit test design & implementation*), **S.04.02** (*Maven Surefire & JaCoCo test reports*). |
| Project wiki | *Test-Reports*, *Testing-Part* (T2), *Planification*, *Traceability-and-releases*, *Requirements-traceability-matrix*, *Iterations*, *Errors-and-lessons-learned*, *Working-with-AI*, *Team-and-roles*, *Meeting-6*, *Meeting-10*. |

---

## 3. Test items

Every Maven module in the multi-module project is a test item. Versions below reflect `pom.xml` as of release `v1.0.0` (PR [#411](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/411), 06/12/2026; [AGENTS.md](../../AGENTS.md) rule 11: Git / `pom.xml` is the truth), alongside [agents/components.md](../../agents/components.md).

| Component | Maven module path | `artifactId` | Current version (`pom.xml`) | Scope / Status |
|---|---|---|---|---|
| Parent | `.` | `radiodiagnostics` | `1.0.0` *(release `v1.0.0` on `main`)* | Parent POM, dependency & plugin management |
| Shared | `common` | `common` | `1.39.0` | Shared contracts, DTOs, exceptions, domain classes |
| **C1** Access & security | `server/c1-access` | `server-c1-access` | `1.2.6` | UC22, UC19, UC18 + patches 1.2.1–1.2.6 |
| | `client/c1-access` | `client-c1-access` | `1.2.26` | `Main`, `IU_Login`, `IU_Welcome`, `IU_Audit`, `IU_ManageRoles` |
| **C2** Configuration & integrations | `server/c2-configuration` | `server-c2-configuration` | `1.1.7` | UC17, UC20 + patches 1.1.1–1.1.7 |
| | `client/c2-configuration` | `client-c2-configuration` | `1.1.3` | `IU_ConfigureParameters`, `IU_ManageIntegrations` |
| **C3** Patients | `server/c3-patients` | `server-c3-patients` | `1.1.1` | UC12 (register, modify, discharge) + patches 1.0.1, 1.0.2 and 1.1.1 |
| | `client/c3-patients` | `client-c3-patients` | `1.1.1` | `IU_ManagePatients` |
| **C4** Clinical orders | `server/c4-orders` | `server-c4-orders` | `1.2.0` | UC06, UC07, UC08 + patches 1.1.1–1.1.4 |
| | `client/c4-orders` | `client-c4-orders` | `1.2.1` | `IU_OrderProcedure`, `IU_OrderFollowUp`, `IU_TrackOrders` |
| **C5** Appointment planning | `server/c5-appointments` | `server-c5-appointments` | `1.2.4` | UC13, UC15, UC14 + patches 1.2.1–1.2.4 |
| | `client/c5-appointments` | `client-c5-appointments` | `1.2.1` | `IU_ManageAppointments`, `IU_ManageWaitlist`, `IU_DailySchedule` |
| **C6** Patient portal | `server/c6-portal` | `server-c6-portal` | `1.4.0` | UC01, UC04, UC05, UC03 |
| | `client/c6-portal` | `client-c6-portal` | `1.4.0` | `IU_PatientAppointments`, `IU_PatientFeedback`, `IU_PatientFollowUps`, `IU_PatientProcedureHistory` |
| **C7** Execution & reports | `server/c7-reports` | `server-c7-reports` | `1.1.2` | UC10, UC09 + patches 1.1.1–1.1.2 |
| | `client/c7-reports` | `client-c7-reports` | `1.1.1` | `IU_RecordExecution`, `IU_DiagnosticReports` + patch #265 |
| **C8** Notifications | `server/c8-notifications`, `client/c8-notifications` | `server-c8-notifications`, `client-c8-notifications` | `1.0.0` (server and client) | UC02 |
| **C9** Statistics | `server/c9-statistics`, `client/c9-statistics` | `server-c9-statistics`, `client-c9-statistics` | `1.2.0` (server and client) | UC11, UC16, UC21 |

---

## 4. Approach

### Test levels ([doc/guidelines.md](../guidelines.md), *T4. Testing*)

Following [doc/guidelines.md](../guidelines.md) (*T4. Testing*), testing looks for failures (passing tests do not prove that there are none) and is organised into four levels mapped to our project as follows:

| T4 level | Equivalent in our project | Scope and implementation |
|---|---|---|
| **Unit** | **Server & `common` unit tests** and **client headless Swing tests** | JUnit 6 (`org.junit.jupiter`) tests for every service, repository, simulator, and domain class, isolating cross-component dependencies (`IRoleManagementService`, `IAuditRecorder`, `ISystemParameterService`, `IPatientService`, `IAppointmentService`, etc.) with hand-written fakes and injectable `Clock` instances — no external mocking library is added ([AGENTS.md](../../AGENTS.md) rule 6). On the client side, JUnit 6 tests exercise Swing panels (`IU_*`) and `IU_Welcome` navigation callbacks headless on the Event Dispatch Thread (EDT) using fake service implementations and injectable confirmation callbacks. |
| **Integration** | **Service integration tests (C1)** | In-memory wiring tests in `server/c1-access` (`AuthenticationServiceIntegrationTest`, `AuditServiceIntegrationTest`, `RoleManagementServiceIntegrationTest`, `RoleManagementServiceHasPermissionIntegrationTest`) verifying real repositories and simulators together. Other server components currently have no separate automated integration suite; their cross-component wiring is verified in `Main` during manual GUI testing. |
| **System** | **Manual GUI tests** | Executed by Testing in the running desktop application (`Main`) for every client screen before merging its PR (E-27). Manual tests verify native `JOptionPane` dialogs, window titles, layout clipping (e.g., F-09 in [defects-C1-C3.md](defects-C1-C3.md)), keyboard mnemonics, and end-to-end client–server wiring against real in-memory server services. Results are recorded as a PR comment. |
| **Acceptance** | **No dedicated automated or customer acceptance suite** | No separate acceptance test suite or formal SESCAM customer acceptance session is performed in this academic project ([DECISIONS.md](../../DECISIONS.md) D-031). Issue acceptance criteria are checked manually during PR review and manual GUI verification (cf. [doc/maintenance-plan.md](../maintenance-plan.md#4-process) §4, where manual acceptance checks are *Proposed*). |

### Regression and maintenance testing

Regression testing follows [doc/maintenance-plan.md](../maintenance-plan.md#regression) (section 4, *Regression*) and [doc/guidelines.md](../guidelines.md) (*T4. Testing*): after every change, the entire multi-module suite runs locally (`mvn -B -ntp clean verify`) and in CI (`mvn -B verify` via [.github/workflows/maven.yml](../../.github/workflows/maven.yml)) so that no red build is merged, fixed defects keep a reproducing test, and `common` changes are verified across all dependent components. Maintenance fixes follow the **tests-first** rule ([DECISIONS.md](../../DECISIONS.md) D-034, D-048; [doc/maintenance-plan.md](../maintenance-plan.md#4-process) §4): Testing adds or updates the failing tests from the specification before Implementation modifies production code.

### Test design techniques (T.04, S.04.01, D-034, [doc/guidelines.md](../guidelines.md))

Every use case and patch has a written test design in `doc/testing/test-cases/` following lesson **T.04** (*Testing Management*) and [doc/guidelines.md](../guidelines.md) (*T4. Testing*):

- **Black-box design:** Identification of input parameters, valid and invalid **equivalence classes**, **boundary values**, and **error guessing** (*conjeture*); exceptions are outputs too.
- **Combinatorial reduction:** Combination of parameter values using **each use** or **pairwise** testing, recording the theoretical maximum number of test cases.
- **White-box / structural coverage:** Analysis of **decision**, **condition/decision**, and **MC/DC** (Modified Condition/Decision Coverage) on critical guards and validation rules, reinforced by the automated JaCoCo line/branch gate (D-033).
- **Traceable test cases:** Following [doc/guidelines.md](../guidelines.md) (*T4. Testing*), every test case defines **inputs**, **preconditions**, **expected result**, and **postconditions**. The expected result always comes from the **specification** (approved requirements, contracts, and Design), never from the code ([AGENTS.md](../../AGENTS.md) rule 17). Each case in `doc/testing/test-cases/` carries an ID (`TCxxS-nn` / `TCxxC-nn`) and the exact JUnit method that checks it.

### Test-first workflow for patches and defect fixes (D-048)

Under [AGENTS.md](../../AGENTS.md) (*Cross-agent handoff*, D-048):

1. Testing posts one consolidated review comment on the pull request with all defects and exact expected values or signatures.
2. When a Design decision or defect fix changes an expected behaviour, **Testing** updates the test design and pushes all new/updated JUnit expectations in one commit, listing the red tests in the PR comment.
3. **Implementation** pulls and fixes the production code in one pass without modifying Testing's test files (rule 17; E-23).

### Division of work: human vs AI (*Working with AI*, D-008, D-025, D-034)

- **People (Testing):** Design the test cases in a table (equivalence classes, boundary values, error guessing, expected results from requirements/Design), perform manual GUI verification, and review every AI-generated test before committing.
- **AI agents (GitHub Copilot / Claude Code under `AGENTS.md`):** Translate each designed case into one JUnit 6 `@Test` method with `@DisplayName` in English and Arrange–Act–Assert structure, run `mvn -B -ntp clean verify`, and diagnose failures without altering production code or expected values.

---

## 5. Pass/fail and exit criteria

A use case, patch, or release passes Testing and may be merged only when **all** of the following criteria are met:

1. **Green build:** `mvn -B -ntp clean verify` locally and `mvn -B verify` in CI finish with `BUILD SUCCESS`, `0` failures, `0` errors, `0` skipped tests, and no test disabled to force a pass (PR checklist item **T**).
2. **Coverage gate (D-033).** JaCoCo checks 80 % of lines and 70 % of branches per code module. The [C1 client POM](../../client/c1-access/pom.xml) excludes `Main.class` from `check` only. Section 12 reports the full figures.
3. **Expected values from Design/Requirements only (rule 17, D-034):** Every assertion reflects an approved requirement, contract, or Design answer. Open questions not yet confirmed by Design are documented in section 5 of the test design and are not fixed in brittle assertions (*Cross-agent handoff* #3).
4. **Manual GUI verification (E-27):** Every client PR has a completed and passing manual GUI test commented in the PR before merge.
5. **Review and traceability (D-001, D-038, D-044):** Pull request approved by a non-author peer (or coordinator under D-038), component owner approval for patches to finished components (D-036), test design linked in [doc/testing/test-cases/README.md](test-cases/README.md), and wiki *Requirements traceability matrix* updated upon merge (rule 20).

---

## 6. Suspension and resumption criteria

### Suspension criteria

Testing on a branch or sub-issue is suspended when:

1. **Broken build or compilation failure:** The branch does not compile or fails `mvn -B -ntp clean verify` due to an unresolved contract mismatch or missing upstream patch.
2. **Unspecified or contradictory behaviour:** A requirement, `common` contract, domain rule, or user-facing message is missing or contradicts Design; Testing stops and tags the owning discipline once ([AGENTS.md](../../AGENTS.md) step 2 & *Decision ownership*).
3. **Blocking defect:** A defect prevents executing dependent test scenarios (e.g., broken seed data or service constructor).
4. **Branch/file contention:** Implementation and Testing would otherwise edit the same branch or shared files simultaneously (D-041, D-048, E-25).

### Resumption criteria

Testing resumes when:

1. The owning discipline records the ruling in the issue/PR (or [DECISIONS.md](../../DECISIONS.md)).
2. Implementation pushes the fix in one pass against Testing's red tests (D-048) and confirms a green local build.
3. The branch is cleanly updated with `develop` and verified with `mvn -B -ntp clean verify` (E-24).

The same documented criteria apply to Iteration 11.

---

## 7. Deliverables

1. **Test designs (`doc/testing/test-cases/`):** 36 test design files currently committed and indexed in [doc/testing/test-cases/README.md](test-cases/README.md), plus the C1–C3 defect log [doc/testing/defects-C1-C3.md](defects-C1-C3.md):

| Component | Use case / Patch | Test design file(s) |
|---|---|---|
| **C1** Access & security | UC18, UC19 | [UC18-test-design.md](test-cases/UC18-test-design.md), [UC19-test-design.md](test-cases/UC19-test-design.md) |
| | Patches 1.2.3, 1.2.4, 1.2.5 | [C1-patch-1.2.3-test-design.md](test-cases/C1-patch-1.2.3-test-design.md), [C1-patch-1.2.4-test-design.md](test-cases/C1-patch-1.2.4-test-design.md), [C1-patch-1.2.5-test-design.md](test-cases/C1-patch-1.2.5-test-design.md) |
| **C2** Configuration & integrations | UC17, UC20 | [UC17-server-test-design.md](test-cases/UC17-server-test-design.md), [UC17-client-test-design.md](test-cases/UC17-client-test-design.md), [UC20-server-test-design.md](test-cases/UC20-server-test-design.md), [UC20-client-test-design.md](test-cases/UC20-client-test-design.md) |
| | Patches 1.1.2 (server), 1.1.3 | [C2-server-patch-1.1.2-test-design.md](test-cases/C2-server-patch-1.1.2-test-design.md), [C2-patch-1.1.3-test-design.md](test-cases/C2-patch-1.1.3-test-design.md) |
| **C3** Patients | UC12 (register, modify) | [UC12-server-test-design.md](test-cases/UC12-server-test-design.md), [UC12-client-test-design.md](test-cases/UC12-client-test-design.md) |
| | Patches 1.0.1, 1.0.2 | [C3-patch-1.0.1-test-design.md](test-cases/C3-patch-1.0.1-test-design.md), [C3-patch-1.0.2-test-design.md](test-cases/C3-patch-1.0.2-test-design.md) |
| **C4** Clinical orders | UC06, UC07 | [UC06-server-test-design.md](test-cases/UC06-server-test-design.md), [UC06-client-test-design.md](test-cases/UC06-client-test-design.md), [UC07-server-test-design.md](test-cases/UC07-server-test-design.md), [UC07-client-test-design.md](test-cases/UC07-client-test-design.md) |
| | Patch 1.1.1 | [C4-patch-1.1.1-test-design.md](test-cases/C4-patch-1.1.1-test-design.md) |
| **C5** Appointment planning | UC13, UC15, UC14 | [UC13-server-test-design.md](test-cases/UC13-server-test-design.md), [UC13-client-test-design.md](test-cases/UC13-client-test-design.md), [UC15-server-test-design.md](test-cases/UC15-server-test-design.md), [UC15-client-test-design.md](test-cases/UC15-client-test-design.md), [UC14-server-test-design.md](test-cases/UC14-server-test-design.md), [UC14-client-test-design.md](test-cases/UC14-client-test-design.md) |
| | Patch 1.2.1 | [C5-patch-1.2.1-test-design.md](test-cases/C5-patch-1.2.1-test-design.md) |
| **C6** Patient portal | UC01, UC04 | [UC01-server-test-design.md](test-cases/UC01-server-test-design.md), [UC01-client-test-design.md](test-cases/UC01-client-test-design.md), [UC04-server-test-design.md](test-cases/UC04-server-test-design.md), [UC04-client-test-design.md](test-cases/UC04-client-test-design.md) |
| **C7** Execution & reports | UC10, UC09 | [UC10-server-test-design.md](test-cases/UC10-server-test-design.md), [UC10-client-test-design.md](test-cases/UC10-client-test-design.md), [UC09-server-test-design.md](test-cases/UC09-server-test-design.md), [UC09-client-test-design.md](test-cases/UC09-client-test-design.md) |
| | Patch 1.1.1 (#265) | [C7-patch-1.1.1-test-design.md](test-cases/C7-patch-1.1.1-test-design.md) |

*(Note: UC22 was tested in Iteration 1 before the `doc/testing/test-cases/` convention was introduced; its findings are logged in [defects-C1-C3.md](defects-C1-C3.md). Test designs for It8–It10 use cases will be added with their pull requests.)*

2. **Automated JUnit 6 test suites:** `*Test.java` classes under `<module>/src/test/java` mirroring each production package (D-034).
3. **Maven Surefire and JaCoCo reports (S.04.02, #258):** `<module>/target/site/surefire-report.html` and `<module>/target/site/jacoco/index.html`, summarized on the wiki page [Test-Reports](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Test-Reports).
4. **Manual GUI test evidence:** Verification comments posted in each client pull request (E-27).
5. **Requirements traceability matrix:** Wiki page [Requirements-traceability-matrix](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Requirements-traceability-matrix) linking every FR/UC to its test classes and test design (D-044, rule 20).
6. **Related course deliverable (separate from this repository):** The T2 *Testing Part* (P1 Parking, P2 Scholarships, P3 Irrigation — due 15 December 2026, #155) is tracked independently on the wiki page [Testing-Part](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Testing-Part).

---

## 8. Environment and tools

| Tool / Component | Version / Configuration | Source |
|---|---|---|
| **Java** | Java 21 (`maven.compiler.release=21`; Temurin 21 in CI) | [pom.xml](../../pom.xml), [.github/workflows/maven.yml](../../.github/workflows/maven.yml) |
| **Build tool** | Apache Maven (multi-module reactor) | [pom.xml](../../pom.xml) |
| **Test framework** | JUnit Jupiter `6.1.3` (`org.junit.jupiter`, never JUnit 4) | [pom.xml](../../pom.xml), D-034 |
| **Code coverage** | `jacoco-maven-plugin` `0.8.14` (`prepare-agent`, `report`, `check`: 80 % lines, 70 % branches) | [pom.xml](../../pom.xml), D-033 |
| **Test reports** | `maven-surefire-report-plugin` `3.2.5` (`report-only`), `maven-site-plugin` `3.12.1`, `maven-project-info-reports-plugin` `3.5.0` | [pom.xml](../../pom.xml) |
| **Maintenance report (`maintenance` profile)** | `maven-pmd-plugin` `3.28.0` (`pmd`, `cpd` → `target/pmd.xml`, `target/cpd.xml`), `spotbugs-maven-plugin` `4.9.8.2` (`spotbugs` with `spotbugs-exclude.xml` → `target/spotbugsXml.xml`); report only, never fails the build | [pom.xml](../../pom.xml), [AGENTS.md](../../AGENTS.md) rule 24, [doc/maintenance-plan.md](../maintenance-plan.md#10-automatic-report-and-clean-code-corrections) (§10) |
| **CI** | GitHub Actions (`ubuntu-latest`, `actions/checkout@v7`, `actions/setup-java@v6` with Maven cache) | [.github/workflows/maven.yml](../../.github/workflows/maven.yml) |
| **Headless Linux GUI requirement** | JDK 21 plus `fontconfig` and system fonts for Swing tests | [AGENTS.md](../../AGENTS.md) (*Cross-agent handoff* #5) |

### Standard commands

- **Local verification (mandatory after switching branches, E-24):** `mvn -B -ntp clean verify`
- **CI build and test gate:** `mvn -B verify`
- **Generate Surefire and JaCoCo HTML reports (S.04.02):** `mvn -B -ntp clean verify site`
- **Maintenance report (PMD, CPD, SpotBugs with `spotbugs-exclude.xml`; report only, never fails the build — [pom.xml](../../pom.xml), [AGENTS.md](../../AGENTS.md) rule 24, [doc/maintenance-plan.md](../maintenance-plan.md#10-automatic-report-and-clean-code-corrections) §10):** `mvn -B -ntp -Pmaintenance clean verify`
- **Forbidden flag:** Never use `mvn -q`, as it hides which coverage rule failed and the count of tests executed (D-045, E-14).

---

## 9. Roles and responsibilities

| Member | Role ([agents/components.md](../../agents/components.md), wiki *Team and roles*) | Testing responsibilities |
|---|---|---|
| **Adam Gouram El Bouhali** | Testing | Leads Testing: designs test cases (T.04 / S.04.01), writes/reviews JUnit 6 suites, runs manual GUI verification, maintains `doc/testing/`, publishes *Test-Reports*, and leads the testing and maintenance plans in It11 ([Meeting 6](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-6) §4.11). |
| **Ignacio Romero Torres** | Coordinator · Requirements | Approves PRs and releases (D-001, D-038), coordinates versions and milestones, supports testing/implementation when needed. |
| **David Calzado Olmo** | Requirements · Minutes | Clarifies requirements and acceptance criteria, logs decisions and lessons learned, supports implementation/testing handoffs. |
| **Rodrigo Muñoz Martín** | Analysis | Maintains analysis models (`doc/analysis/`) that define interaction paths and error flows. |
| **Marcos Loro Carrasco, Denis-Alexandru Ionescu Telibasa** | Design | Own expected behaviours, domain rules, `common` contracts, screen flows, and user-facing texts ([AGENTS.md](../../AGENTS.md) *Decision ownership*). |
| **Javier Villanueva Crespo** | Implementation | Implements production code to satisfy approved contracts and Testing's red tests without editing test files (rule 17). |

**Estimated Testing effort (wiki *Planification*, D-026, D-035):** 39.1 hours with AI (61.1 hours without AI, a 36.0 % reduction — the largest AI saving across all five RADIT disciplines), split 50 % server / 50 % client. In Iteration 11, the rest of the team helps Adam finish the final testing and maintenance deliverables once their own tasks are done ([Meeting 6](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-6) §4.11).

**Review rule (D-001, D-038):** Every pull request requires green CI and approval by a member other than its author (with the coordinator exception of D-038).

---

## 10. Schedule

Dates follow the revised calendar approved in [Meeting 6](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-6) (D-028) and recorded in wiki *Iterations* and *Traceability and releases*:

| Iteration | Milestone | Component | Use cases tested | Planned date | Actual / Status | Release |
|---|---|---|---|---|---|---|
| **It0** | — | Project plan | — | 25/10/2026 | Done (25/10/2026) | — |
| **It1** | Milestone 1 | C1 Access & security | UC22, UC19, UC18 | 28/10/2026 | Done (**07/11/2026**, E-10) | `v0.1.0` |
| **It2** | Milestone 2 | C2 Configuration & integrations | UC17, UC20 (+ C2 1.1.1/1.1.2) | 15/11/2026 | Done (15/11/2026) | `v0.2.0` |
| **It3** | Milestone 2 | C3 Patients | UC12 (register, modify) | 15/11/2026 | Done (15/11/2026) | `v0.3.0` |
| **It4** | Milestone 3 | C4 Clinical orders | UC06, UC07 (+ C1/C2/C3 patches) | 22/11/2026 | Done (**26/11/2026** in Madrid, E-21) | `v0.4.0` |
| **It5** | Milestone 3 | C5 Appointment planning | UC13, UC15, UC14 | 22/11/2026 | Done (**26/11/2026**, E-21) | `v0.5.0` |
| **It6** | Milestone 4 | C6 Patient portal (part 1) | UC01, UC04 (+ C1/C2/C4/C5 patches) | 29/11/2026 | Done (**30/11/2026**, E-28) | `v0.6.0` |
| **It7** | Milestone 4 | C7 Execution & reports | UC10, UC09 (+ C7 1.1.1 #306) | 29/11/2026 | Done (**30/11/2026**, tag `v0.7.0`) | `v0.7.0` |
| **It8** | Milestone 5 | C6 (part 2) & C3 discharge | UC03, UC05, UC12 (discharge) | 06/12/2026 | Done (05/12/2026) | `v0.10.0` (planned as `v0.8.0`) |
| **It9** | Milestone 6 | C8 Notifications & C4 tracking | UC02, UC08 | 06/12/2026 | Done (05/12/2026) | `v0.10.0` (planned as `v0.9.0`) |
| **It10** | Milestone 7 | C9 Statistics | UC11, UC16, UC21 | 09/12/2026 | Done (05/12/2026) | `v0.10.0` |
| **It11** | Milestone 7 (Transition) | Final integration, reports, testing & maintenance plans | Full regression & final `v1.0.0` verification | Before 15/12/2026 | Done (06/12/2026): one runnable JAR, final manual, full build with the maintenance profile | [**`v1.0.0`**](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/releases/tag/v1.0.0) |

---

## 11. Risks and mitigations

Derived directly from the project's [Errors and lessons learned](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Errors-and-lessons-learned) and [DECISIONS.md](../../DECISIONS.md):

| Risk | Evidence | Mitigation |
|---|---|---|
| **Implementation modifying Testing's tests** | **E-23** (`61e7246`, UC06 client) | Strict enforcement of rule 17 and D-048: when Design changes an expected value, Testing pushes updated tests first and Implementation fixes production code afterwards. |
| **Stale compiled test classes after switching branches** | **E-24** (`feature/UC13-client`) | Always run `mvn -B -ntp clean verify` (never without `clean`) after switching branches or pulling. |
| **Stacked PR conflicts & AI agent back-and-forth** | **E-25** (PRs #202–#210) | D-048: single written handoff in the PR, shared documents edited only in `docs/` branches (rule 23), one use case at a time per component, and one agent per sub-issue (D-041). |
| **Merging client PRs without manual GUI verification** | **E-27** (PR #256, UC10 client) | Make the manual GUI test comment a mandatory check before PR approval on every client branch. |
| **Schedule slippage and Implementation↔Testing waiting** | **E-10, E-21, E-28** | Start requirements/design of the next milestone in parallel where independent; finish use cases in dependency order; keep milestone due dates visible to track real deviations. |
| **Tests placed in wrong branch or folder silently ignored by Maven** | **E-14** (UC22 tests) | Verify `git branch --show-current`, place tests under `<module>/src/test/java`, and confirm the new test class appears in `mvn -B -ntp clean verify` output (never `mvn -q`). |
| **Unrecorded cross-discipline test authorship** | **E-16** (C1 tests) | Record in the GitHub issue whenever another member uploads or runs tests on behalf of Testing. |
| **Reviewer availability bottleneck** | **D-031 A2, E-12, E-13** | Schedule human review explicitly; keep PRs focused and well-documented with the Annex A checklist; coordinator self-approval allowed under D-038 for coordinator PRs. |
| **Gap between simulated and real hospital systems / persistence** | **D-031 A5, A10** | Keep all external systems and repositories behind `common`/server interfaces (D-016, D-023, D-030) so future real adapters can be tested against the same contracts. |

---

## 12. Current status

### Final state: release `v1.0.0` (6 December 2026)

`v1.0.0` ([PR #411](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/411), tag on `main`) passes the full build with `mvn -B -ntp -Pmaintenance clean verify`: `BUILD SUCCESS` in the 22 modules, **2,743 automated tests with 0 failures, 0 errors and 0 skipped**, and the PMD, CPD and SpotBugs report of the pull request passed. All the use cases, UC01 to UC22, have their test design in [test-cases](test-cases/) and their automated tests; the screens of Iterations 8 to 10 were also verified by hand by Testing (E-27, with screenshots in the pull requests), and the three minor defects found were fixed in [#399](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/399) and [#400](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/400). The tests per module, the coverage and the history of each release are in the wiki page *Test Reports*; the two tables below are historical and are kept as a record of how the project grew. The application is packaged as one runnable JAR (`radiodiagnostics-1.0.0.jar`, [#406](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/406)).

### Verification of the final tag on 13 December 2026

The [module results](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Test-Reports) cover 19 code modules. The parent and the two aggregators bring the Maven reactor to 22 projects. The full JaCoCo report covers **8,229 of 8,677 lines (94.8%)** and **2,725 of 2,860 branches (95.3%)**. These totals use the sums of the counters across modules.

The lowest line coverage was in `client/c1-access`. Its report includes `Main` and covers 580 of 763 lines (76.0%). The build check excludes its 181 uncovered startup lines, leaving 580 of 582 lines (99.7%). The [manual checks](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Test-Reports#release-v100-6122026) cover startup and role navigation separately.

### Historical reactor summaries

### Reactor summary (verified with `mvn -B -ntp clean verify` on `4c72e85`, 30/11/2026)

After PR [#306](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/306) (`feature/C7-patch-1.1.1`), the full multi-module build passes with **2,010 automated tests** (`0` failures, `0` errors, `0` skipped), **96.1 % line coverage** (`6,457 / 6,716`), and **95.0 % branch coverage** (`2,131 / 2,242`) — an increase of **+14 tests** over the **1,996 tests** published on wiki [Test-Reports](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Test-Reports) (`a75e4e1`, 30/11/2026). Every module exceeds the D-033 gate (`>= 80 %` lines, `>= 70 %` branches).

| Module | Tests | Failures | Errors | Skipped | Line coverage | Branch coverage |
|---|---:|---:|---:|---:|---:|---:|
| `common` | 88 | 0 | 0 | 0 | 90.9 % (459/505) | 88.5 % (23/26) |
| `server/c1-access` | 197 | 0 | 0 | 0 | 100.0 % (222/222) | 99.0 % (97/98) |
| `server/c2-configuration` | 208 | 0 | 0 | 0 | 100.0 % (292/292) | 97.1 % (200/206) |
| `server/c3-patients` | 165 | 0 | 0 | 0 | 100.0 % (138/138) | 100.0 % (90/90) |
| `server/c4-orders` | 167 | 0 | 0 | 0 | 98.4 % (188/191) | 100.0 % (90/90) |
| `server/c5-appointments` | 227 | 0 | 0 | 0 | 98.7 % (532/539) | 98.9 % (281/284) |
| `server/c6-portal` | 91 | 0 | 0 | 0 | 100.0 % (237/237) | 100.0 % (98/98) |
| `server/c7-reports` | 138 | 0 | 0 | 0 | 98.6 % (291/295) | 98.7 % (154/156) |
| `client/c1-access` | 134 | 0 | 0 | 0 | 81.3 % (538/662) | 88.1 % (111/126) |
| `client/c2-configuration` | 124 | 0 | 0 | 0 | 98.6 % (922/935) | 93.8 % (378/403) |
| `client/c3-patients` | 112 | 0 | 0 | 0 | 97.4 % (302/310) | 95.0 % (132/139) |
| `client/c4-orders` | 115 | 0 | 0 | 0 | 100.0 % (629/629) | 98.8 % (158/160) |
| `client/c5-appointments` | 94 | 0 | 0 | 0 | 95.5 % (799/837) | 86.0 % (148/172) |
| `client/c6-portal` | 62 | 0 | 0 | 0 | 96.1 % (345/359) | 75.7 % (53/70) |
| `client/c7-reports` | 88 | 0 | 0 | 0 | 99.6 % (563/565) | 95.2 % (118/124) |
| **Total** | **2,010** | **0** | **0** | **0** | **96.1 % (6,457/6,716)** | **95.0 % (2,131/2,242)** |

### Reactor summary on `develop` after the first part of Iteration 8 (`mvn -B -ntp clean verify` on `1a4efbe`, 3/12/2026)

`BUILD SUCCESS` after the discharge of UC12 and the patches C4 1.1.2 and 1.1.3, C5 1.2.2 and C2 1.1.4. This was an intermediate build. The team released Iterations 8, 9 and 10 together in `v0.10.0`. **2,185 automated tests** (175 more than in `v0.7.0`), `0` failures, `0` errors, `0` skipped.

| Module | Tests | Failures | Errors | Skipped | Line coverage | Branch coverage |
|---|---:|---:|---:|---:|---:|---:|
| `common` | 94 | 0 | 0 | 0 | 95.3% (507/532) | 82.4% (28/34) |
| `server/c1-access` | 197 | 0 | 0 | 0 | 100.0% (222/222) | 99.0% (97/98) |
| `server/c2-configuration` | 237 | 0 | 0 | 0 | 100.0% (323/323) | 97.3% (214/220) |
| `server/c3-patients` | 200 | 0 | 0 | 0 | 97.3% (183/188) | 97.1% (101/104) |
| `server/c4-orders` | 206 | 0 | 0 | 0 | 98.4% (246/250) | 100.0% (118/118) |
| `server/c5-appointments` | 254 | 0 | 0 | 0 | 98.8% (586/593) | 99.0% (311/314) |
| `server/c6-portal` | 91 | 0 | 0 | 0 | 100.0% (237/237) | 100.0% (98/98) |
| `server/c7-reports` | 138 | 0 | 0 | 0 | 98.6% (291/295) | 98.7% (154/156) |
| `client/c1-access` | 134 | 0 | 0 | 0 | 80.3% (534/665) | 88.1% (111/126) |
| `client/c2-configuration` | 140 | 0 | 0 | 0 | 98.6% (945/958) | 94.0% (392/417) |
| `client/c3-patients` | 135 | 0 | 0 | 0 | 97.4% (334/343) | 93.1% (148/159) |
| `client/c4-orders` | 115 | 0 | 0 | 0 | 98.4% (506/514) | 99.2% (121/122) |
| `client/c5-appointments` | 94 | 0 | 0 | 0 | 95.3% (773/811) | 86.0% (148/172) |
| `client/c6-portal` | 62 | 0 | 0 | 0 | 96.1% (345/359) | 75.7% (53/70) |
| `client/c7-reports` | 88 | 0 | 0 | 0 | 99.6% (540/542) | 95.2% (120/126) |
| **Total** | **2,185** | **0** | **0** | **0** | **96.2 % (6,572/6,832)** | **94.9 % (2,214/2,334)** |

### Status by use case and patch

*(Test counts in the table below are exact module/class totals verified from Surefire output on `4c72e85` where attributable to a single UC; shared module totals are indicated by component.)*

| UC / Patch | Test design file(s) | Main test classes | Automated tests | Manual test (PR) | State |
|---|---|---|---:|---|---|
| **UC22** (C1) | *(It1, prior to template; findings in [defects-C1-C3.md](defects-C1-C3.md))* | `AuthenticationServiceTest`, `AuthenticationServiceIntegrationTest`, `AuthenticatorSystemSimulator*Test`, `IU_LoginTest`, `IU_LoginControlsTest`, `IU_WelcomeTest` | Included in C1 (`server`: 197, `client`: 134) | PR [#76](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/76) | Released (`v0.1.0`) |
| **UC19** (C1) | [UC19-test-design.md](test-cases/UC19-test-design.md) | `AuditServiceTest`, `AuditServiceIntegrationTest`, `InMemoryAuditLogRepositoryTest`, `IU_AuditTest`, `IU_WelcomeViewAuditTest` | Included in C1 | PR [#83](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/83) | Released (`v0.1.0`) |
| **UC18** (C1) | [UC18-test-design.md](test-cases/UC18-test-design.md) | `RoleManagementServiceTest`, `RoleManagementServiceIntegrationTest`, `RoleManagementServiceHasPermissionIntegrationTest`, `IU_ManageRolesTest` | Included in C1 | PR [#85](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/85) | Released (`v0.1.0`) |
| **C1 patches 1.2.3–1.2.5** | [1.2.3](test-cases/C1-patch-1.2.3-test-design.md), [1.2.4](test-cases/C1-patch-1.2.4-test-design.md), [1.2.5](test-cases/C1-patch-1.2.5-test-design.md) | `AuditServiceTest`, `RoleManagementService*Test`, `InMemoryPermissionRepositoryTest`, `IU_WelcomeViewAuditTest` | Included in C1 | N/A (server/welcome unit) | Released (`v0.4.0`–`v0.6.0`) |
| **UC17** (C2) | [UC17-server](test-cases/UC17-server-test-design.md), [UC17-client](test-cases/UC17-client-test-design.md) | `SystemParameterServiceTest`, `SeedDataTest`, `InMemoryConfigurationRepositoryTest`, `IU_ConfigureParametersTest`, `ParameterGroupPanelTest`, `SchedulePanelTest`, `TestTypePanelTest`, `IU_WelcomeConfigureSystemTest` | Included in C2 (`server`: 208, `client`: 124) | PR [#111](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/111) | Released (`v0.2.0`) |
| **UC20** (C2) | [UC20-server](test-cases/UC20-server-test-design.md), [UC20-client](test-cases/UC20-client-test-design.md) | `IntegrationManagementServiceTest`, `GatewaySimulatorsTest`, `IU_ManageIntegrationsTest`, `IU_WelcomeConfigureIntegrationsTest` | Included in C2 | PR [#119](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/119) | Released (`v0.2.0`) |
| **C2 patches 1.1.1–1.1.3** | [1.1.2 server](test-cases/C2-server-patch-1.1.2-test-design.md), [1.1.3](test-cases/C2-patch-1.1.3-test-design.md) | `SystemParameterServiceTest`, `IntegrationManagementServiceTest`, `GatewaySimulatorsTest`, `ImagingStudyTest` | Included in C2 & `common` | N/A (server/contract) | Released (`v0.2.0`–`v0.6.0`) |
| **UC12** (C3, register/modify) | [UC12-server](test-cases/UC12-server-test-design.md), [UC12-client](test-cases/UC12-client-test-design.md) | `PatientServiceTest`, `PatientSeedDataTest`, `InMemoryPatientRepositoryTest`, `IU_ManagePatientsTest`, `IU_WelcomeManagePatientsTest` | C3 `server`: 165, `client`: 112 (+6 Welcome) | PR [#121](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/121) | Released (`v0.3.0`) |
| **C3 patches 1.0.1–1.0.2** | [1.0.1](test-cases/C3-patch-1.0.1-test-design.md), [1.0.2](test-cases/C3-patch-1.0.2-test-design.md) | `PatientServiceTest` | Included in C3 `server` | N/A (server) | Released (`v0.4.0`, `v0.6.0`) |
| **UC06** (C4) | [UC06-server](test-cases/UC06-server-test-design.md), [UC06-client](test-cases/UC06-client-test-design.md) | `ClinicalOrderServiceTest`, `OrdersDomainTest`, `InMemoryClinicalOrderRepositoryTest`, `InMemorySchedulingNeedRepositoryTest`, `IU_OrderProcedureTest` (62), `IU_WelcomeOrderProcedureTest` (6) | Included in C4 (`server`: 167, `client`: 115) | PR [#204](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/204) / [#227](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/227) | Released (`v0.4.0`) |
| **UC07** (C4) | [UC07-server](test-cases/UC07-server-test-design.md), [UC07-client](test-cases/UC07-client-test-design.md) | `OrderFollowUpTest`, `IU_OrderFollowUpTest` (53), `IU_WelcomeOrderFollowUpTest` (6) | Included in C4 | PR [#207](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/207) / [#228](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/228) | Released (`v0.4.0`) |
| **C4 patch 1.1.1** | [C4-patch-1.1.1](test-cases/C4-patch-1.1.1-test-design.md) | `ClinicalOrderServiceTest` | Included in C4 `server` | N/A (server) | Released (`v0.6.0`) |
| **UC13** (C5) | [UC13-server](test-cases/UC13-server-test-design.md), [UC13-client](test-cases/UC13-client-test-design.md) | `AppointmentServiceTest`, `InMemoryAppointmentRepositoryTest`, `IU_ManageAppointmentsTest` (46), `IU_WelcomeManageAppointmentsTest` (6) | Included in C5 (`server`: 227, `client`: 94) | PR [#210](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/210) / [#231](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/231) | Released (`v0.5.0`) |
| **UC15** (C5) | [UC15-server](test-cases/UC15-server-test-design.md), [UC15-client](test-cases/UC15-client-test-design.md) | `WaitlistServiceTest`, `InMemoryWaitlistRepositoryTest`, `IU_ManageWaitlistTest` (32), `IU_WelcomeManageWaitlistTest` (2) | Included in C5 | PR [#237](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/237) | Released (`v0.5.0`) |
| **UC14** (C5) | [UC14-server](test-cases/UC14-server-test-design.md), [UC14-client](test-cases/UC14-client-test-design.md) | `DailyScheduleServiceTest`, `IU_DailyScheduleTest` (16), `IU_WelcomeDailyScheduleTest` (4) | Included in C5 | PR [#239](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/239) | Released (`v0.5.0`) |
| **C5 patch 1.2.1** | [C5-patch-1.2.1](test-cases/C5-patch-1.2.1-test-design.md) | `AppointmentServiceTest`, `AppointmentModelTest` | Included in C5 `server` & `common` | N/A (server) | Released (`v0.6.0`) |
| **UC01** (C6) | [UC01-server](test-cases/UC01-server-test-design.md), [UC01-client](test-cases/UC01-client-test-design.md) | `PatientAppointmentServiceTest`, `PatientAppointmentDomainTest` (3), `IU_PatientAppointmentsTest` (34) | Included in C6 (`server`: 91, `client`: 62) | PR [#264](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/264) | Released (`v0.6.0`) |
| **UC04** (C6) | [UC04-server](test-cases/UC04-server-test-design.md), [UC04-client](test-cases/UC04-client-test-design.md) | `PatientFeedbackServiceTest`, `InMemoryIncidentReportRepositoryTest`, `InMemorySatisfactionSurveyRepositoryTest`, `PatientFeedbackDomainTest` (4), `IU_PatientFeedbackTest` (28), `IU_WelcomePatientFeedbackTest` (4) | Included in C6 | PR [#271](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/271) | Released (`v0.6.0`) |
| **UC10** (C7) | [UC10-server](test-cases/UC10-server-test-design.md), [UC10-client](test-cases/UC10-client-test-design.md) | `ProcedureExecutionServiceTest` (55), `ExecutionFormViewTest` (1), `ProcedureExecutionTest` (2), `IU_RecordExecutionTest` (54 after #306), `IU_WelcomeRecordExecutionTest` (4) | 116 | PR [#256](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/256) (passed 29/11, E-27) | Released (`v0.7.0`) |
| **UC09** (C7) | [UC09-server](test-cases/UC09-server-test-design.md), [UC09-client](test-cases/UC09-client-test-design.md) | `DiagnosticReportServiceTest` (83), `DiagnosticReportTest` (5), `AddendumTest` (2), `ReportWorkspaceViewTest` (3), `ReportableExecutionViewTest` (2), `ReportStatusTest` (1), `IU_DiagnosticReportsTest` (34), `IU_WelcomeDiagnosticReportsTest` (4) | 134 | PR [#273](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/273) | Released (`v0.7.0`) |
| **C7 patch 1.1.1** (#265) | [C7-patch-1.1.1](test-cases/C7-patch-1.1.1-test-design.md) | `IU_RecordExecutionTest` (+14 cases, 40 → 54) | +14 (in UC10 client) | PR [#306](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/306) | Released (`v0.7.0`) |
| **UC12 discharge, server** (C3 1.1.0) | [UC12-discharge-server](test-cases/UC12-discharge-server-test-design.md) (TC12D-01 to 37) | `PatientServiceTest` (`DischargeTests`), `DischargeResultTest` | 37 | N/A (server) | PR [#339](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/339) · Merged on `develop` (3/12), released in [`v0.10.0`](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/releases/tag/v0.10.0) |
| **UC12 discharge, client** (C3 1.1.0) | [UC12-discharge-client](test-cases/UC12-discharge-client-test-design.md) (TC12E-01 to 23) | `IU_ManagePatientsTest` (`DischargeTests`) | 23 | PR [#340](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/340) (comment with screenshots) | Merged on `develop` (3/12), released in [`v0.10.0`](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/releases/tag/v0.10.0) |
| **C4 patch 1.1.2** (#320) | [C4-patch-1.1.2](test-cases/C4-patch-1.1.2-test-design.md) (TC4P-01 to 21) | `PatientFollowUpReadServiceTest` (17), `InMemorySchedulingNeedRepositoryTest` (+2), `OpenFollowUpScheduleTest` (2) | 21 | N/A (server) | PR [#332](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/332) · Merged on `develop` (1/12) |
| **C4 patch 1.1.3** (#301) | [C4-patch-1.1.3](test-cases/C4-patch-1.1.3-test-design.md) (TC4Q-01 to 18) | `ClinicalOrderServiceTest`, `PatientFollowUpReadServiceTest` (+1), `InMemorySchedulingNeedRepositoryTest`, `OrdersDomainTest` | Included in C4 | N/A (server) | PR [#334](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/334) · Merged on `develop` (2/12) |
| **C5 patch 1.2.2** (#302) | [C5-patch-1.2.2](test-cases/C5-patch-1.2.2-test-design.md) (TC5P-01 to 26) | `AppointmentServiceTest` (24), `PatientCancellationTest` (2) | 26 | N/A (server) | PR [#335](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/335) · Merged on `develop` (2/12) |
| **C2 patch 1.1.4** (#300) | [C2-patch-1.1.4](test-cases/C2-patch-1.1.4-test-design.md) (TC17S-47 to 75, TC17C-28 to 43) | `SystemParameterServiceTest` and the tests of the configuration screen (see the test design) | Included in C2 | PR [#342](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/342) | Merged on `develop` (3/12) |
| **UC03** (C6) | [UC03-server](test-cases/UC03-server-test-design.md), [UC03-client](test-cases/UC03-client-test-design.md), [UC03-common-views](test-cases/UC03-common-views-test-design.md) | see the test designs | included in C6 and `common` | E-27 by Testing (#386, fixes #399) | Released (`v0.10.0`) |
| **UC05** (C6) | [UC05-server](test-cases/UC05-server-test-design.md), [UC05-client](test-cases/UC05-client-test-design.md) | see the test designs | included in C6 | E-27 by Testing (#378) | Released (`v0.10.0`) |
| **UC02** (C8) | [UC02-server](test-cases/UC02-server-test-design.md), [UC02-client](test-cases/UC02-client-test-design.md) | see the test designs | included in C8 | E-27 by Testing (#387) | Released (`v0.10.0`) |
| **UC08** (C4) | [UC08](test-cases/UC08-test-design.md) | see the test design | included in C4 | E-27 by Testing (#380, fixes #400) | Released (`v0.10.0`) |
| **UC11, UC16, UC21** (C9) | [UC11](test-cases/UC11-server-test-design.md), [UC16](test-cases/UC16-server-test-design.md), [UC21](test-cases/UC21-server-test-design.md) (server) and their client designs | see the test designs | included in C9 | E-27 by Testing (#388, #389, #390) | Released (`v0.10.0`) |

---

## 13. Open questions for Design still not asserted

Following [AGENTS.md](../../AGENTS.md) (*Cross-agent handoff* #3), Testing does not hard-code assertions for questions that Design (or Requirements) has not yet confirmed. The table below records the original questions. The triage at the end of this section distinguishes decisions from deferred questions. The list includes each item from section 5 (or section 4 for UC14) of the test designs that is not `"None"`.

*(Already closed with `"None"`: [UC09-server-test-design.md](test-cases/UC09-server-test-design.md) and [UC10-client-test-design.md](test-cases/UC10-client-test-design.md).)*

| Test design file | Open question(s) not yet asserted |
|---|---|
| [UC01-client-test-design.md](test-cases/UC01-client-test-design.md) | **Q1:** On `AccessDeniedException` during post-mutation refresh, should stale rows be cleared and actions disabled in addition to showing the generic refresh error? **Q2:** Should a `null` list from the service be treated as empty or a contract failure? **Q3:** After a non-denial read error, should previous table rows and selection be preserved or cleared? **Q4:** Should selection be restored after a successful refresh? |
| [UC01-server-test-design.md](test-cases/UC01-server-test-design.md) | **Q1:** Is a secondary sort key required when eligible appointments share the same start time? **Q2:** Behaviour/rollback if C5 lookup, confirmation, or cancellation fails after side effects? **Q3:** Request ID formatting beyond four digits (`REQ-10000`)? **Q4:** Should a raw string > 500 chars pass when trimming brings it to `<= 500`? |
| [UC04-client-test-design.md](test-cases/UC04-client-test-design.md) | **Q1:** *Status* column text (enum names vs human-readable labels). **Q2:** Confirm dedicated *Incidents & surveys* (`Alt+S`) button on `IU_Welcome`. **Q3:** Confirm exact wording of unexpected `RuntimeException` messages. **Q4–Q6:** Same domain questions as UC04-server Q1–Q3. **Q7:** Placement of submit buttons (`Alt+I` / `Alt+S`) in tabs vs common footer. **Q8:** Handling of `null` list from `getMyAppointments` and `AccessDeniedException` during post-submit reload. |
| [UC04-server-test-design.md](test-cases/UC04-server-test-design.md) | **Q1:** Can a past `EXECUTED` appointment receive a satisfaction survey (`C6-design.md:41` vs `:216`)? **Q2:** Should validation-rejected submissions be audited? **Q3:** Can an incident report be submitted about a `CANCELLED` appointment? |
| [UC06-server-test-design.md](test-cases/UC06-server-test-design.md) | Maximum length of indication and justification (pending Requirements); whether leading/trailing spaces are kept; whether `dueDate` ties to priority; whether a physician may read another physician's orders; list mutability; `loadSeedData()` rules; `ORDER_ACCESS_DENIED` vs `ACCESS_DENIED`. |
| [UC07-server-test-design.md](test-cases/UC07-server-test-design.md) | Confirm wording `"The recurrence interval cannot be more than 12 months"` (messages are Design's, #219); whether `FollowUpOrder` should carry a priority (Requirements); month-end date calculation rule (`creationDate.plusMonths(k * n)`). |
| [UC09-client-test-design.md](test-cases/UC09-client-test-design.md) | **Q1:** Message precedence when `AccessDeniedException` occurs during post-action reload. **Q2:** Design confirmation of Implementation's Plan answers Q3–Q9 (labels, formats, error prefixes, RIS/PACS handling, client-side trimming). **Q3:** Whether RIS/PACS unavailable warning is kept alongside or replaced by confirmation message. **Q4:** Whether `My procedures` is cleared when `getReportsToValidate` throws `RuntimeException`. **Q5:** Whether workspace preserves content on unexpected `RuntimeException` in review mode. **Q6:** Behaviour of `onAddAddendum` called directly with no open workspace. |
| [UC10-server-test-design.md](test-cases/UC10-server-test-design.md) | **Q1:** Confirmation of validation error ordering (appointment errors before clinical errors). **Q4:** Dependency failures and concurrency across validation/marking/saving. **Q5:** Worklist tie-breaking for equal start times. **Q7:** Per-instance ID counter gap-filling and `EXE-10000` width. **Q8:** Whether C7 should enforce an extra active-patient check. **Q10:** DTO constructor validation and defensive copies in `ExecutionFormView`. |
| [UC13-client-test-design.md](test-cases/UC13-client-test-design.md) | **F-06:** Whether `+onSelectNeed(needId: String): void` is dropped from `C5-design.md` or added to `IU_ManageAppointments`. **N-01:** Handling of `RuntimeException` outside `loadData`. **N-03 / N-04:** Confirm clearing slots table after mutation or selection change. **N-05:** Appointments table displaying IDs vs names and showing cancelled rows. **N-06:** Lenient `dd/MM/yyyy` SMART date parsing. **N-07:** *Day* field remaining enabled on `AccessDeniedException`. **N-08:** Confirm confirmation dialog before *Move*. |
| [UC13-server-test-design.md](test-cases/UC13-server-test-design.md) | Rescheduling an appointment of an inactive patient; whether cancelled appointments appear in `findByRoomAndDateRange`, `findByDate`, `findByDateAndPhysician`; resource string for `APPOINTMENT_ACCESS_DENIED`; recovery/retry after a C4 failure following a C5 save. |
| [UC14-server-test-design.md](test-cases/UC14-server-test-design.md) | Room ordering in the daily schedule and tie-breaking order of two appointments at the same start time. |
| [UC19-test-design.md](test-cases/UC19-test-design.md) | Whether UC18 audit actions (`ROLE_ASSIGNED`, `ROLE_REVOKED`, `PERMISSION_ASSIGNED`, `PERMISSION_REVOKED`, `ROLE_CHANGE_DENIED`) should be added to the *Action* filter of `IU_Audit`. |
| [C1-patch-1.2.5](test-cases/C1-patch-1.2.5-test-design.md), [C2-patch-1.1.3](test-cases/C2-patch-1.1.3-test-design.md), [C3-patch-1.0.2](test-cases/C3-patch-1.0.2-test-design.md), [C5-patch-1.2.1](test-cases/C5-patch-1.2.1-test-design.md) | Blank username/requester handling (`C1 1.2.5`, `C3 1.0.2`); `null` constructor arguments, gateway failure, missing study response, and ID normalisation (`C2 1.1.3`); exact start-instant boundary, error ordering, and cancellation confirmation flag (`C5 1.2.1`). |

### Triage of the table (4 December 2026)
The table is triaged in three groups. Requirements (David and Ignacio) approved the decisions of group A on 4 December
2026; group B is for Design (Marcos and Denis); group C moves to the maintenance backlog after v1.0.0. Testing asserts
the decisions of group A and does not assert anything of groups B and C until they are decided.

**A. Decided by Requirements**

| Question | Decision | Source |
|---|---|---|
| UC04 server Q1 (also UC04 client Q4): a survey for an appointment that was executed | Yes. A survey is for any appointment whose date and time are before now, executed or not | AN-C6 D55 |
| UC04 server Q3 (also UC04 client Q5): an incident report about a cancelled appointment | Yes. An incident report is for any own appointment: past, upcoming or cancelled | AN-C6 D55 |
| UC04 server Q2 (also UC04 client Q6): audit of a rejected submission | No. The audit log registers the accesses, the changes and the denied attempts; a rejected submission changes nothing, as in the other components | Criterion of C1 to C5 |
| UC04 client Q2: button *Incidents & surveys* in `IU_Welcome` | Confirmed: it is the entry of UC04 for the patient | Released in v0.6.0 |
| UC06 server: maximum length of the indication and of the justification | The specification sets no maximum: both are mandatory text. No limit is asserted | AN-C4 UC06 flow, 5b |
| UC06 server: `dueDate` tied to the priority | No rule ties them in v1.0.0; it is not asserted | AN-C4 (D28, D31) |
| UC06 server: a physician reads the orders of another physician | No. A physician only reads the orders that they asked for | AN-C4 D31, D83 (UC08) |
| UC07 server: a priority in `FollowUpOrder` | No. Only `DiagnosticOrder` has a priority | AN-C4 D31 |
| UC07 server: date of each repetition at the end of a month | `creationDate.plusMonths(k * n)`: if the day does not exist in that month, the last day of the month (31 January plus one month is 28 or 29 February) | Rule of `java.time` |
| UC04 client Q2 to Q6 and UC07 server (the rest) | Wording of messages and handling of errors are Design's (group B) | #219 |
| Performance, load and stress testing (section 3) | Not required before v1.0.0: it is outside the scope of the course practice; it is listed in the maintenance backlog if the hospital asks for it | Course practice |

For any detail that the specification does not fix (blank spaces in a text, mutability of a returned list, order of
two items that tie, width of an identifier beyond four digits, the seed data), Testing asserts the behaviour only if the
Javadoc of the class documents it; if not, the detail is not asserted.

**B. For Design (Marcos and Denis):** messages and contracts. UC01 server Q2 to Q4; UC07 wording of the limit of 12
months; UC09 client Q2; UC10 server Q1, Q4, Q8 and Q10; UC13 client F-06; UC13 server (inactive patient, resource of
`APPOINTMENT_ACCESS_DENIED`, recovery after a C4 failure); the blank requester of C1 1.2.5 and C3 1.0.2; the `null`
arguments, gateway failures and ID normalisation of C2 1.1.3; the boundary instant and the order of errors of C5 1.2.1.

**C. Deferred to the maintenance backlog after v1.0.0:** behaviour of the screens that is not part of the acceptance
criteria: UC01 client Q1 to Q4; UC04 client Q1, Q3, Q7 and Q8; UC09 client Q1 and Q3 to Q6; UC13 client N-01, N-03 to
N-08; the secondary sort of UC01 server Q1, of UC10 server Q5 and Q7 and of UC14; and the actions of UC18 in the filter
of `IU_Audit` (UC19).
