# Maintenance Plan

> Written by Testing (Adam Gouram), draft for the team.
>
> **Status:** Draft for Iteration 11 (Transition), tracked in issue [#308](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/308) (agreed in [Meeting 6](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-6), §4.11; [DECISIONS.md](../DECISIONS.md) D-028). Structure adapted from ISO/IEC/IEEE 14764 (*Software Engineering — Software Life Cycle Processes — Maintenance*).

## Table of contents

1. [Purpose and scope](#1-purpose-and-scope)
2. [Types of maintenance](#2-types-of-maintenance)
3. [Maintenance process](#3-maintenance-process)
4. [Configuration management](#4-configuration-management)
5. [Regression testing](#5-regression-testing)
6. [Documentation to keep updated](#6-documentation-to-keep-updated)
7. [Roles and responsibilities](#7-roles-and-responsibilities)
8. [Known limitations and technical debt (initial backlog)](#8-known-limitations-and-technical-debt-initial-backlog)
9. [Metrics](#9-metrics)
10. [Pending team decisions (`TODO(team)`)](#10-pending-team-decisions-todoteam)

---

## 1. Purpose and scope

This document defines how the **Radiodiagnostics and Medical Imaging Management System of SESCAM** (UCLM Software Engineering II, team 3A1.02) is maintained once it reaches **`v1.0.0`** in Iteration 11 (Transition, delivered before 15 December 2026; [DECISIONS.md](../DECISIONS.md) D-028, [Meeting 6](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-6) §4.11).

**In scope:**

- All nine functional components (`C1`–`C9`), each split into `server/cN-<name>` and `client/cN-<name>` Maven submodules, plus the shared contract module `common` and the parent aggregator POMs ([DECISIONS.md](../DECISIONS.md) D-016, D-032; [agents/components.md](../agents/components.md)).
- The official PlantUML models under `doc/` ([DECISIONS.md](../DECISIONS.md) D-046), test designs under `doc/testing/test-cases/`, sub-issue plans and component context files under `doc/plans/`, and the project wiki.
- Defect fixes, cross-component adaptations, usability improvements, and preventive refactoring carried out under the team's Spec-Driven Development rules ([AGENTS.md](../AGENTS.md), D-025).

**Out of scope unless explicitly approved by a new team decision:**

- Replacing the in-memory repositories with a persistent database ([DECISIONS.md](../DECISIONS.md) D-030, D-031 A10).
- Replacing simulated direct Java client–server calls with real network communication (D-016).
- Connecting to live hospital SSO, EHR, Admissions, or RIS/PACS endpoints instead of the simulated gateways (D-016, D-031 A5).
- Adding web/mobile clients or a DICOM image viewer beyond the single Java Swing desktop client (D-027, D-030, D-031 A9).

---

## 2. Types of maintenance

Following ISO/IEC/IEEE 14764, maintenance requests are classified into four types. Every type has already occurred during the construction iterations:

| Type | Definition (ISO/IEC/IEEE 14764) | Project examples |
|---|---|---|
| **Corrective** | Reactive modification to correct discovered defects after delivery or testing. | - **C2 1.1.1** ([#123](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/123), PR [#125](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/125)): rejected new test types referencing a deactivated priority (F-20) and tightened endpoint URL validation (R-05).<br>- **C2 1.1.2** ([#124](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/124), PR [#139](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/139)): aligned client-side endpoint validation with the server.<br>- **C7 1.1.1** ([#265](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/265), PR [#306](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/306)): validated safety checks before confirmation and joined validation errors with `"; "`.<br>- UC12/UC20 defects logged and resolved in [defects-C1-C3.md](testing/defects-C1-C3.md). |
| **Adaptive** | Modification to keep a finished component usable in a changed or evolving environment (including new dependent components). | - **C1 patches 1.2.1–1.2.5** ([#109](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/109), [#112](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/112)/[#116](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/116), [#172](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/172)/[#176](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/176), [#173](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/173)/[#180](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/180), [#244](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/244)/[#249](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/249)): moved shared interfaces to `common`, added role permissions, and exposed `getLinkedPatientId` (D-036).<br>- **C2 1.1.2/1.1.3** ([#174](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/174), [#246](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/246)), **C3 1.0.1/1.0.2** ([#175](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/175), [#247](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/247)), **C4 1.1.1** ([#248](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/248)), **C5 1.2.1** ([#245](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/245)): read grants and cross-component operations for C4–C7.<br>- Future replacement of in-memory repositories or simulated gateways behind existing interfaces (D-030, D-031 A5/A10). |
| **Perfective** | Modification to improve performance, usability, or maintainability, or to add minor user-facing enhancements. | - UI ergonomics under the micro-decision threshold ([AGENTS.md](../AGENTS.md) rule 1), e.g., unique keyboard mnemonics (`Alt+K` for *Back* and `Alt+D` for *Day* in UC13, `0428ec0`).<br>- Future enhancement: exposing UC18 audit actions in `IU_Audit`'s *Action* filter ([UC19-test-design.md](testing/test-cases/UC19-test-design.md) §5) or adding new client modules using `common` contracts (D-027). |
| **Preventive** | Proactive modification to detect and prevent latent faults or reduce future maintenance effort. | - Moving C1 from packages to Maven submodules ([DECISIONS.md](../DECISIONS.md) D-032, [#93](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/93), [#100](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/100), [#101](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/101)).<br>- Migrating UML diagrams from binary `.vpp` to modular PlantUML `.puml` with `!includesub` (D-046, [#177](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/177)).<br>- Adding the automated JaCoCo coverage gate in Maven (D-033, [#90](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/90)), component context files (D-047), and shared-doc/handoff rules (D-048, [#215](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/215)). |

---

## 3. Maintenance process

Every change after `v1.0.0` follows a controlled, traceable workflow grounded in [DECISIONS.md](../DECISIONS.md) (D-001, D-010, D-014, D-015, D-025, D-032, D-036, D-038, D-041, D-048) and [AGENTS.md](../AGENTS.md).

```mermaid
flowchart TD
    A["1. Change Request (GitHub Issue)"] --> B["2. Triage & Impact Analysis (Requirements / Design / Component Owner)"]
    B --> C{"Approved?"}
    C -- No --> D["Close Issue with Rationale"]
    C -- Yes --> E["3. Create Branch (bugfix/, hotfix/x.y.z, feature/, or docs/)"]
    E --> F["4. Update Test Design & Tests First (Testing, D-048)"]
    F --> G["5. Implement Fix & Bump Version (PATCH / MINOR / MAJOR)"]
    G --> H["6. Verify Locally (mvn -B -ntp clean verify + Manual GUI Test)"]
    H --> I["7. Open PR with Annex A Checklist (Refs #n / Closes #n)"]
    I --> J["8. CI Green + Peer & Owner Review (D-001, D-036)"]
    J --> K["9. Release Branch / Merge to main & develop + Tag vx.y.z + Docs/Wiki Sync"]
```

### Step-by-step procedure

1. **Reception (Change Request):**
   - Every maintenance request is opened as a GitHub issue (D-010) and checked against existing issues to avoid duplicates (E-17).
   - Current templates in `.github/ISSUE_TEMPLATE/` cover components (`component.md`), use cases (`use-case.md`), and client/server sub-issues (`client_server.md`). `TODO(team): decide whether to add a dedicated bug-report / change-request issue template under .github/ISSUE_TEMPLATE/ for post-v1.0.0 maintenance.`
2. **Analysis and approval:**
   - The owning discipline evaluates the impact using the decision ownership table in [AGENTS.md](../AGENTS.md): **Requirements / Analysis** for scope and acceptance criteria; **Design** for domain rules, `common` contracts, DTOs, screen flows, and user-facing text; **Implementation** for internal code and rule-1 ergonomics; **Testing** for test cases and expected values; **Coordinator** for versions, branches, and release scope.
   - Any change to a finished component requires approval from that component's owner (D-036).
   - Non-trivial rule, contract, or architecture changes are recorded in [DECISIONS.md](../DECISIONS.md) (PR checklist item **D**).
   - Before starting work, the assignee moves the issue to *In progress* on the project board (D-041).
3. **Branching (D-015, D-048):**
   - Defect fixes targeting the next planned release: `bugfix/<short-description>` branched from `develop`.
   - Urgent production fixes on a released version (`v1.0.0` or later): `hotfix/<x.y.z>` branched from `main`, merged back into **both** `main` and `develop` (Kickoff p. 9, D-015).
   - Enhancements or new features: `feature/<short-description>` branched from `develop`.
   - Shared repository documentation (`AGENTS.md`, `DECISIONS.md`, `agents/*.md`, `.github/`): `docs/<short-description>` branched from `develop` (D-048, rule 23).
   - Branches are created by a team member from the issue and are never deleted or force-pushed (D-042; [AGENTS.md](../AGENTS.md) rules 7, 10).
4. **Tests first and cross-agent handoff (D-034, D-048):**
   - When a defect fix or Design decision changes an expected behaviour, **Testing** updates the test design (`doc/testing/test-cases/`) and pushes the new/updated JUnit 6 tests first, listing the red tests in the pull request comment.
   - **Implementation** then pulls and fixes the production code in one pass without modifying Testing's test files ([AGENTS.md](../AGENTS.md) rule 17; E-23).
5. **Versioning (D-014, D-032, D-036):**
   - **PATCH (`X.Y.Z+1`):** bug fixes or compatible adaptations in a finished component submodule (`server/cN-*` or `client/cN-*`), or a hotfix release of the product (`1.0.1`).
   - **MINOR (`X.Y+1.0`):** new use case in a component, or backward-compatible contract additions in `common`.
   - **MAJOR (`X+1.0.0`):** breaking contract change in `common` or incompatible product change; requires an explicit team decision in [DECISIONS.md](../DECISIONS.md) (D-036).
   - Always cite components with their version (e.g., `C7 1.1.1`) in issue titles, plans, commit bodies, PRs, and release notes ([agents/components.md](../agents/components.md)).
6. **Local verification:**
   - Run `mvn -B -ntp clean verify` locally (`clean` is mandatory after switching branches to avoid stale `target/test-classes`, E-24).
   - For any client screen change, perform a manual GUI test in the running Swing application and post the result in the PR before merge (E-27).
7. **Pull request and review (D-001, D-036, D-038, D-048):**
   - Open a PR using `.github/pull_request_template.md`, completing all nine items of the Annex A review checklist (**S** Security, **U** Usability, **F** Function, **C** Contract, **V** Version, **T** Tests, **Q** Quality, **A** AI, **D** Decision).
   - Use `Refs #n` for intermediate PRs and `Closes #n` only in the PR that completes the last open item of the issue (D-048, rule 22).
   - Require green CI (`mvn -B verify`), peer approval from a non-author member (D-001; coordinator exception D-038), and component owner approval for finished components (D-036).
8. **Release and tagging (Git Flow, Kickoff p. 9, E-26):**
   - Standard maintenance release: branch `release/x.y.z` from `develop`, strip `-SNAPSHOT` versions as appropriate, merge into `main` and `develop`, create an annotated tag `vx.y.z` on `main`, and publish the GitHub Release with verified module versions (E-26).
   - Production hotfix: branch `hotfix/x.y.z` from `main`, apply fix and tests, merge into `main` (annotated tag `vx.y.z` + GitHub Release) and merge back into `develop`.

---

## 4. Configuration management

- **Branching model:** Git Flow with protected `main` and `develop` branches (D-001, D-038, empty bypass list) and a second GitHub ruleset protecting `feature/**`, `docs/**`, `ci/**`, and `release/**` against deletion and force-push (D-042). `TODO(team): confirm that the branch-protection ruleset of D-042 also covers bugfix/** and hotfix/** before v1.0.0.`
- **Tags:** Only product releases are tagged on `main` (`v0.1.0`, `v0.2.0`, …, `v1.0.0`, `v1.0.1`, …). Per-component Git tags (such as `C1-v1.0.0`) are not used (D-014).
- **Version authority:** Product version lives in the root [pom.xml](../pom.xml); `common` version is managed once in the root `<dependencyManagement>`; each component submodule (`server/cN-*`, `client/cN-*`) holds its own version in its `pom.xml` (D-032). If [agents/components.md](../agents/components.md) disagrees with `pom.xml`, Git / `pom.xml` wins ([AGENTS.md](../AGENTS.md) rule 11) and `agents/components.md` is updated in a `docs/` PR (rule 23).

### Current module versions (baseline on `develop` after PR #306, 30/11/2026)

| Module / POM | `artifactId` | Version in `pom.xml` | Latest published release (`v0.6.0`) |
|---|---|---|---|
| Root parent | `radiodiagnostics` | `0.5.0` *(note: `v0.6.0` tagged on `main`)* | `0.6.0` |
| Shared contracts | `common` | `1.17.0-SNAPSHOT` | `1.17.0` |
| C1 Server | `server-c1-access` | `1.2.5-SNAPSHOT` | `1.2.5` |
| C1 Client | `client-c1-access` | `1.2.14-SNAPSHOT` | `1.2.13` |
| C2 Server | `server-c2-configuration` | `1.1.3-SNAPSHOT` | `1.1.3` |
| C2 Client | `client-c2-configuration` | `1.1.2` | `1.1.2` |
| C3 Server | `server-c3-patients` | `1.0.2-SNAPSHOT` | `1.0.2` |
| C3 Client | `client-c3-patients` | `1.0.0` | `1.0.0` |
| C4 Server | `server-c4-orders` | `1.1.1-SNAPSHOT` | `1.1.1` |
| C4 Client | `client-c4-orders` | `1.1.0` | `1.1.0` |
| C5 Server | `server-c5-appointments` | `1.2.1-SNAPSHOT` | `1.2.1` |
| C5 Client | `client-c5-appointments` | `1.2.0` | `1.2.0` |
| C6 Server | `server-c6-portal` | `1.1.0-SNAPSHOT` | `1.1.0` |
| C6 Client | `client-c6-portal` | `1.1.0-SNAPSHOT` | `1.1.0` |
| C7 Server | `server-c7-reports` | `1.1.0-SNAPSHOT` | `1.1.0` |
| C7 Client | `client-c7-reports` | `1.1.1-SNAPSHOT` *(updated by #306)* | `1.0.0` *(C7 1.1.1 queued for `v0.7.0`)* |
| C8, C9 | `c8-notifications`, `c9-statistics` | *Planned (It9, It10)* | — |

*(Versions will be refreshed to the exact `v1.0.0` baseline at the end of Iteration 11.)*

---

## 5. Regression testing

Every maintenance change must prove that existing functionality remains intact (see [doc/testing/testing-plan.md](testing/testing-plan.md) for full testing criteria):

| Scope of change | Automated regression | Manual regression |
|---|---|---|
| **Server-only fix** (`server/cN-*`) | Full reactor `mvn -B -ntp clean verify` locally and in CI (`.github/workflows/maven.yml`), including JaCoCo 80 % line / 70 % branch gate on every module (D-033). | Smoke test of the affected client flow if user-visible behaviour or error messages changed. |
| **Client-only fix** (`client/cN-*`) | Full reactor `mvn -B -ntp clean verify` (headless Swing tests + JaCoCo gate). | Mandatory manual GUI test of the affected screen (and `IU_Welcome` navigation if modified), recorded as a PR comment before merge (E-27). |
| **Shared contract or cross-component patch** (`common` + `server/cN-*`) | Full reactor `mvn -B -ntp clean verify` to verify compilation and all unit/integration tests of every consumer module. | Manual smoke check of the affected cross-component flow in `Main`. |
| **Documentation-only change** (`docs/*`) | CI check on branch name / build as configured. | Human review of links, citations, and consistency with Git (`pom.xml`, `DECISIONS.md`). |
| **Release / hotfix** (`release/x.y.z`, `hotfix/x.y.z`) | `mvn -B -ntp clean verify site` to regenerate Surefire and JaCoCo reports across all modules. | End-to-end smoke check of changed use cases and publication of updated numbers in wiki *Test-Reports*. |

---

## 6. Documentation to keep updated

After every maintenance change is merged or released, the following artefacts must be kept in sync:

| Artefact | Location | When to update | Branch rule |
|---|---|---|---|
| **Patch / sub-issue plan** | `doc/plans/<name>.md` | Before and during implementation (D-025) | Same work branch |
| **Component context file** | `doc/plans/Cn-context.md` | In every PR touching that component — own lines only (D-047) | Same work branch |
| **Test designs & index** | `doc/testing/test-cases/*.md`, [README.md](testing/test-cases/README.md) | Whenever test cases or expected values change (D-034, D-048) | Same work branch |
| **Official UML diagrams** | `doc/use-cases/`, `doc/analysis/`, `doc/design/` (`.puml` + `.png` with `-DPLANTUML_LIMIT_SIZE=16384`, E-20) | Whenever requirements, analysis, or design contracts/classes change (D-046) | Same work branch or dedicated design PR |
| **Shared repo documents** | [DECISIONS.md](../DECISIONS.md), [AGENTS.md](../AGENTS.md), [agents/components.md](../agents/components.md), [agents/architecture.md](../agents/architecture.md) | After version bumps, patches, or process changes | Dedicated `docs/` branch only (D-048, rule 23) |
| **Wiki pages** | *Requirements traceability matrix* (D-044, rule 20), *Test-Reports*, *Traceability and releases*, *Errors and lessons learned*, *Decisions*, *Token usage* (D-043, rule 19) | On PR merge (traceability) and on release / iteration end (reports, releases, tokens) | Updated only after member approval ([AGENTS.md](../AGENTS.md) rule 8) |

---

## 7. Roles and responsibilities

### Discipline ownership ([AGENTS.md](../AGENTS.md), [agents/components.md](../agents/components.md), wiki *Team and roles*)

| Role / Discipline | Responsible member(s) | Maintenance responsibilities |
|---|---|---|
| **Coordinator** | Ignacio Romero Torres | Release management (`release/*`, `hotfix/*`, tags, GitHub Releases), branch protection rulesets, version alignment, cross-component coordination, PR approval (D-001, D-038). |
| **Requirements** | Ignacio Romero Torres, David Calzado Olmo | Scope triage, functional requirement changes, acceptance criteria, meeting minutes (David). |
| **Analysis** | Rodrigo Muñoz Martín | Impact analysis on analysis models (`doc/analysis/`) and domain boundaries. |
| **Design** | Marcos Loro Carrasco, Denis-Alexandru Ionescu Telibasa | Approval of domain rules, `common` contracts, DTOs, screen flows, user-facing messages, and `.puml` design diagrams (D-046). |
| **Implementation** | Javier Villanueva Crespo *(plus team support)* | Implementing approved fixes and patches, maintaining Javadoc (D-034) and local green builds (`mvn -B -ntp clean verify`). |
| **Testing** | Adam Gouram El Bouhali *(plus team support in It11, Meeting 6 §4.11)* | Designing regression and patch test cases (D-034, D-048), maintaining `doc/testing/`, manual GUI verification (E-27), and publishing Surefire/JaCoCo reports. |

### Component owners (D-036, [Meeting 7](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-7))

Under D-036, every patch to a finished component must be approved by its component owner:

| Component | Owner | Source |
|---|---|---|
| **C1** Access and security | Ignacio Romero Torres | [DECISIONS.md](../DECISIONS.md) D-036 |
| **C2–C9** | `TODO(team): copy the C2–C9 component owner assignments from section 14.3 of the theory report (referenced in Meeting 7, 0:34:29).` | [Meeting 7](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Meeting-7) |

---

## 8. Known limitations and technical debt (initial backlog)

The following architectural boundaries, deferred items, and open findings form the initial maintenance backlog for `v1.0.0`:

| ID | Category | Description | Source |
|---|---|---|---|
| **BL-01** | Architectural limitation | **In-memory persistence only:** all data is held in `Map`-based repositories and lost when the application closes; adding a database requires new repository implementations behind existing interfaces. | D-030, D-031 A10 |
| **BL-02** | Architectural limitation | **Simulated client–server communication:** direct Java calls in a single JVM (`Main`) instead of a network protocol (REST/sockets). | D-016 |
| **BL-03** | Architectural limitation | **Simulated external systems:** SSO (`IAuthenticatorSystem`), EHR, Admissions, and RIS/PACS gateways are simulated; real integration would require adaptive maintenance in C1 and C2. | D-016, D-031 A5 |
| **BL-04** | Architectural limitation | **Single Swing desktop client:** no web/mobile clients and no DICOM image viewer. | D-027, D-030, D-031 A9 |
| **BL-05** | Open Design questions | Unresolved edge-case questions not yet asserted in automated tests across UC01, UC04, UC06, UC07, UC09, UC10, UC13, and patches C1 1.2.5 / C2 1.1.3 / C5 1.2.1. | [testing-plan.md](testing/testing-plan.md) §13 |
| **BL-06** | Known UI gap | `IU_Audit` *Action* filter only lists UC22/UC19 actions (`LOGIN_OK`, `LOGIN_FAILED`, `AUDIT_CONSULTED`, `AUDIT_ACCESS_DENIED`); UC18 audit actions are recorded but cannot be filtered in the UI. | [UC19-test-design.md](testing/test-cases/UC19-test-design.md) §5 |
| **BL-07** | Design–code mismatch | `doc/plans/C5-design.md` lists `+onSelectNeed(needId: String): void` (F-06), which is not implemented as a public method on `IU_ManageAppointments`. Design must decide whether to drop it from the diagram or add it to the screen. | [UC13-client-test-design.md](testing/test-cases/UC13-client-test-design.md) §5 |
| **BL-08** | Process / schedule | Milestone 4 delay and cross-discipline wait times between Implementation and Testing (E-28) to monitor through It8–It10 and It11. | Wiki *Errors and lessons learned* (E-28) |
| **BL-09** | Documentation sync | Reconcile `agents/components.md`, `agents/architecture.md`, and root `pom.xml` (`0.5.0` on `develop` vs `v0.6.0` released; `client-c7-reports` `1.1.1-SNAPSHOT` after #306) in a `docs/` PR. | [pom.xml](../pom.xml), [agents/components.md](../agents/components.md) |

---

## 9. Metrics

Maintenance health is tracked using the metrics already established by the project:

| Metric | Target / Gate | How it is measured | Where it is recorded |
|---|---|---|---|
| **Line & branch coverage** | `>= 80 %` lines and `>= 70 %` branches per module (hard CI gate, D-033) | `jacoco-maven-plugin:0.8.14` during `mvn -B verify` | `<module>/target/site/jacoco/` and wiki *Test-Reports* |
| **Automated test pass rate** | 100 % pass (`0` failures, `0` errors, `0` skipped) | `maven-surefire-report-plugin:3.2.5` during `mvn -B -ntp clean verify site` | `<module>/target/site/surefire-report.html` and wiki *Test-Reports* |
| **Open defects & findings** | 0 open critical/blocking defects at release | Defect tables in `doc/testing/` and GitHub issues | [defects-C1-C3.md](testing/defects-C1-C3.md), test designs §5, GitHub Issues |
| **Process errors** | All logged errors resolved or mitigated | Team retrospectives and PR reviews | Wiki *Errors and lessons learned* (E-01 to E-28) |
| **Maintenance effort** | Compare real hours against estimates (E-03) | Real hours workbook per discipline and side (D-035) | Wiki *Planification* |
| **AI token usage** | Tracked per iteration to verify cost & context discipline (D-043, D-045) | Agent log counts (rule 19) | Wiki *Token usage* |
| **Time to fix (MTTR)** | `TODO(team): define target response and resolution times (by severity) for post-v1.0.0 maintenance.` | GitHub issue open-to-close timestamps | GitHub Issues / Releases |

---

## 10. Pending team decisions (`TODO(team)`)

Before the final `v1.0.0` delivery (15 December 2026), the team should confirm and replace each `TODO(team)` item below:

1. **Bug / change-request issue template (§3):** Decide whether to add a dedicated `.github/ISSUE_TEMPLATE/bug_report.md` (or `change_request.md`) for post-`v1.0.0` maintenance requests.
2. **Branch-protection ruleset scope (§4):** Confirm that the GitHub ruleset from D-042 also protects `bugfix/**` and `hotfix/**` against deletion and force-push.
3. **Component owners table for C2–C9 (§7):** Copy the signed-off component owner for each of `C2`–`C9` from section 14.3 of the theory report (referenced in Meeting 7).
4. **Maintenance SLAs / severity levels (§9):** Define severity categories (e.g., critical/major/minor) and target turnaround times (MTTR) for post-`v1.0.0` corrective maintenance.
5. **Backlog triage (§8):** Decide which open Design questions (BL-05), `IU_Audit` filter actions (BL-06), and UC13 F-06 (BL-07) are resolved before `v1.0.0` vs deferred to `v1.0.1` / `v1.1.0`.
6. **Final `v1.0.0` numbers (§4):** Refresh the module version table once It7–It10 (`v0.7.0`–`v0.10.0`) and `v1.0.0` are released.
