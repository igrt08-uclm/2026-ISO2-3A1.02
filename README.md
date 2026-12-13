# Radiodiagnostics and Medical Imaging Management System

[![Build with Maven](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/actions/workflows/maven.yml/badge.svg?branch=develop)](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/actions/workflows/maven.yml)

Lab project of **Software Engineering II** (Computer Science, UCLM, 2026/27), team **3A1.02**.

A Java client–server application for the radiodiagnostics service of SESCAM. Patients, doctors, administrative staff and administrators use it for their appointments, clinical orders, reports and statistics. We develop it with the **Unified Process**: ten development iterations for nine components, followed by integration and packaging. Each development iteration covers Requirements, Analysis, Design, Implementation and Testing (RADIT).

## Run the demo

Download [radiodiagnostics-1.0.0.jar](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/releases/download/v1.0.0/radiodiagnostics-1.0.0.jar) from the [6 December release](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/releases/tag/v1.0.0). With Java 21 installed, run this command in the download folder.

```bash
java -jar radiodiagnostics-1.0.0.jar
```

The [user manual](doc/user-manual.md) covers the demo accounts and the 22 use cases. The team chose a Swing desktop application for the coursework. The lecturer confirmed that [one client was enough](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/113). Hospital systems are simulated and data resets on restart. The team left mobile and web clients and a DICOM viewer outside the coursework implementation ([D-016, D-027 and D-030](DECISIONS.md)).

## Delivery on 15 December 2026

| Evidence | Where to check it |
|---|---|
| FR01–FR22, including both stages of UC12 | [Requirements traceability matrix](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Requirements-traceability-matrix) |
| 2,743 tests, coverage by module and manual checks | [Test reports](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Test-Reports) and [testing plan](doc/testing/testing-plan.md) |
| Static analysis and changes made after review | [Maintenance plan](doc/maintenance-plan.md) and [quality checks](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Quality-and-maintenance) |
| Iterations, versions and release dates | [Traceability and releases](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/wiki/Traceability-and-releases) |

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

## Build from source

CI uses **JDK 21**. Use **Maven 3.9 or later** and run the commands from the project root.

Build the project and run all the tests (the same command that CI runs):

```bash
mvn -B verify
```

The `verify` phase also packages the application. To launch the local build of `v1.0.0`, run

```bash
java -jar client/c1-access/target/radiodiagnostics-1.0.0.jar
```

For the maintenance checks, run the following command. PMD, CPD and SpotBugs write `pmd.xml`, `cpd.xml` and `spotbugsXml.xml` under each code module's `target/` directory. Their findings are advisory. Tests and coverage checks can still fail the build.

```bash
mvn -B -Pmaintenance clean verify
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
  use-cases/     Use case diagrams (general-uc and C1–C9) in PlantUML (`.puml`)
  analysis/      Analysis class diagram and UC sequence diagrams in PlantUML (`.puml`)
  design/        Design class diagrams (`.puml`), shared `common/` includes, and `.png` previews
  plans/         Plan of each use case or task, written before implementing it
  testing/       Test design tables and verification artefacts
DECISIONS.md     Every decision of the team, with its reason (D-001, D-002…)
AGENTS.md        Rules for the AI agents that help us implement and test
```

Inside each module, every component has its own package, for example `es.uclm.esi.iso2.server.access` for C1. Each component is a Maven submodule of `server` and `client` (`server/c1-access`, `client/c1-access`…), with its own version (D-032). The interfaces are designed by the team and live in `common`, so the client and the server only depend on contracts.

## How we work

- **Git Flow.** Nobody commits to `main` or `develop`: every change goes through a branch and a pull request.
  - Use cases: `feature/UCxx-server` and `feature/UCxx-client`
  - Other tasks: `feature/short-description`
  - Fixes: `bugfix/…`; releases: `release/x.y.z`; urgent fixes: `hotfix/x.y.z`
- **Pull requests** need a green build and the approval of a member who is not the author (D-001). D-038 allows the coordinator to approve his own pull requests. JaCoCo checks 80 % line and 70 % branch coverage per code module (D-033). The C1 client check excludes `Main`, which remains in the coverage report. The review checklist is in the [pull request template](.github/pull_request_template.md).
- **Versions** follow [Semantic Versioning 2.0.0](https://semver.org/). Each component starts at 1.0.0 (D-032). The product has nine tags on `main`. The team released Iterations 8, 9 and 10 together in `v0.10.0`. The final product is `v1.0.0`.
- **Tasks** are GitHub issues. Component and use case issues link to the work on the client and server. Seven milestones group the iterations by delivery date.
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
