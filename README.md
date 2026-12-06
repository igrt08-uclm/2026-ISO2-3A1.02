# Radiodiagnostics and Medical Imaging Management System

[![Build with Maven](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/actions/workflows/maven.yml/badge.svg?branch=develop)](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/actions/workflows/maven.yml)

Lab project of **Software Engineering II** (Computer Science, UCLM, 2026/27), team **3A1.02**.

A Java client–server application for the radiodiagnostics service of SESCAM. Patients, doctors, administrative staff and administrators use it for their appointments, clinical orders, reports and statistics. We develop it with the **Unified Process**: one iteration per component, and the five RADIT disciplines (Requirements, Analysis, Design, Implementation and Testing) in every iteration.

## Current state

| | |
|---|---|
| **Latest tagged version** | [v0.7.0](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/releases/tag/v0.7.0) (30 November 2026): C7 Execution and reports (UC10 and UC09, with the C7 client patch 1.1.1). C6 Patient portal was tagged as [v0.6.0](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/releases/tag/v0.6.0) (UC01 and UC04). |
| **In progress** | Milestone 5 (due 6 December), for v0.8.0: the discharge of UC12 (C3 1.1.0) and the patches that UC05 and UC12 need (C4 1.1.2 and 1.1.3, C5 1.2.2, C2 1.1.4) and the server of UC05 (C6 1.3.0, #353) are merged into `develop`; UC03 and the client of UC05 (C6 Patient portal) are pending. The analysis of Iterations 9 and 10 (UC08, UC02, UC11, UC16 and UC21) and the C2 patch 1.1.5 (UC03) are merged too; the design and the implementation of those use cases are pending. |
| **Delivery** | Version 1.0.0 on 15 December 2026 |

The full calendar, with the component, use cases, versions and date of every iteration, is on the wiki page [Traceability and releases](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Traceability-and-releases).

## Team

| Member | Role |
|---|---|
| Ignacio Romero Torres | Coordinator · Requirements |
| David Calzado Olmo | Requirements · Meeting minutes |
| Rodrigo Muñoz Martín | Analysis |
| Marcos Loro Carrasco | Design |
| Denis-Alexandru Ionescu Telibasa | Design |
| Javier Villanueva Crespo | Implementation |
| Adam Gouram El Bouhali | Testing |

Every discipline has an owner, but everyone helps where it is needed. How we decided the roles is in [Team and roles](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Team-and-roles).

## Build and run

You need **Java 21 or later** and **Maven 3.9 or later**.

Build the project and run all the tests (the same command that CI runs):

```bash
mvn -B verify
```

Maintenance report with PMD (including duplicated code) and SpotBugs. It writes `pmd.xml`, `cpd.xml` and `spotbugsXml.xml` in the `target` folder of each module and never fails the build:

```bash
mvn -Pmaintenance clean verify
```

Package the application as one runnable JAR and run it (a Swing desktop window). `x.y.z` is the product version of the parent pom:

```bash
mvn -B package
java -jar client/c1-access/target/radiodiagnostics-x.y.z.jar
```

The client and the server run in the same program: the client calls the server through Java interfaces, and the data is kept in memory, so it starts again from zero every time the application is opened (D-016, D-030). The test accounts are defined in [`AuthenticatorSystemSimulator`](server/c1-access/src/main/java/es/uclm/esi/iso2/server/access/integration/AuthenticatorSystemSimulator.java), which simulates the hospital's login system.

## Project structure

```text
pom.xml          Parent pom: product version, Java 21 and the versions of the dependencies
common/          Contracts (interfaces), domain classes and exceptions shared by client and server
server/          Aggregator of the server submodules, one per component
  c1-access/       C1: services, in-memory repositories and simulations of the external systems
client/          Aggregator of the client submodules, one per component
  c1-access/       C1: Swing windows (IU_ classes) and Main, which starts the application
doc/             Official UML models (PlantUML), analysis decisions, plans and tests
  use-cases/     Use case diagrams (General_UC and C1–C7) in PlantUML (`.puml`)
  analysis/      Analysis class diagram and UC sequence diagrams in PlantUML (`.puml`)
  design/        Design class diagrams (`.puml`), shared `common/` includes, and `.png` previews
  plans/         Plan of each use case or task, written before implementing it
  testing/       Test design tables and verification artefacts
DECISIONS.md     Every decision of the team, with its reason (D-001, D-002…)
AGENTS.md        Rules for the AI agents that help us implement and test
```

Inside each module, every component has its own package, for example `es.uclm.esi.iso2.server.access` for C1. Each component is a Maven submodule of `server` and `client` (`server/c1-access`, `client/c1-access`…), with its own version (D-032). C1 is already in `server/c1-access` and `client/c1-access`. The interfaces are designed by the team and live in `common`, so the client and the server only depend on contracts.

## How we work

- **Git Flow.** Nobody commits to `main` or `develop`: every change goes through a branch and a pull request.
  - Use cases: `feature/UCxx-server` and `feature/UCxx-client`
  - Other tasks: `feature/short-description`
  - Fixes: `bugfix/…`; releases: `release/x.y.z`; urgent fixes: `hotfix/x.y.z`
- **Pull requests** need a green build and the approval of a member who is not the author (D-001); the coordinator may approve his own (D-038). The build fails below 80 % of line coverage or 70 % of branch coverage (JaCoCo, D-033). The review checklist is in the [pull request template](.github/pull_request_template.md).
- **Versions** follow [Semantic Versioning 2.0.0](https://semver.org/). The product goes from 0.1.0 to 1.0.0, one MINOR per iteration, and every release is an annotated tag on `main` (D-014). Each component has its own version, starting at 1.0.0 (D-032).
- **Tasks** are GitHub issues: one per component, one per use case and one sub-issue per RADIT discipline, grouped in one milestone per iteration.
- **Meetings** are recorded, and their minutes and decisions are published on the wiki.
- **AI agents** (GitHub Copilot, and Claude Code for the members who ran out of their Copilot quota, D-034) implement and test what the team has designed, following [AGENTS.md](AGENTS.md). The team does the requirements, the analysis, the design and the design of the tests, and reviews everything the agents produce before it is merged.

## Documentation

| Where | What |
|---|---|
| [Wiki](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki) | Planning, requirements and use cases, minutes of meetings, self-assessment |
| [Planification](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Planification) | Effort estimate per component and discipline, and the real hours |
| [Requirements and Use Cases](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Requirements-and-Use-Cases) | The 22 functional requirements, actors and use case diagrams |
| [Minutes of meetings](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Minutes-of-meetings) | One page per meeting, with its decisions and action items |
| [DECISIONS.md](DECISIONS.md) | Decision log |
| [Course guidelines](doc/guidelines.md) | Checklist of what the course lessons ask for |
| [doc/](doc/) | Models, designs and implementation plans |
