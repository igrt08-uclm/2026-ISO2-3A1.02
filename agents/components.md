# Components, iterations and dependencies

This file records component details that are not written anywhere else in the repository. It comes from the team's
components spreadsheet and the plan approved in Meeting 4. If this file and the wiki disagree, **the wiki wins**
(*Traceability and releases* for dates and versions, *Requirements and Use Cases* for the requirements), and this
file must be corrected. The rules for agents are in [AGENTS.md](../AGENTS.md).

## Components and iterations (D-012, D-013)
| Component | Use cases | Iteration | Product version |
|---|---|---|---|
| C1 Access and security | UC22, UC18, UC19 | It1 | v0.1.0 |
| C2 Configuration and integrations | UC17, UC20 | It2 | v0.2.0 |
| C3 Patients | UC12 register and modify | It3 | v0.3.0 |
| C4 Clinical orders | UC06, UC07 | It4 | v0.4.0 |
| C5 Appointment planning | UC13, UC15, UC14 | It5 | v0.5.0 |
| C6 Patient portal (part 1) | UC01, UC04 | It6 | v0.6.0 |
| C7 Execution and reports | UC10, UC09 | It7 | v0.7.0 |
| C6 (part 2) and C3 discharge | UC03, UC05, UC12 discharge | It8 | v0.8.0 |
| C8 Notifications and C4 tracking | UC02, UC08 | It9 | v0.9.0 |
| C9 Statistics | UC11, UC16, UC21 | It10 | v0.10.0 |
| Integration, deployment and user manual | — | It11 (Transition) | v1.0.0 |

It0 (Inception) was the project plan.

## Component names and versions (D-014, D-032)
Each component is a Maven submodule on each side, named `cN-<name>`: `server/cN-<name>` and `client/cN-<name>`
(D-032). Each component has **its own version**: it starts at `1.0.0` with its first use case, MINOR goes up with
each new use case of that component and PATCH with each fix. The server and the client side of a component may
differ if a use case changes only one of them. `common` keeps one package per component and its own version.
The product version on `develop` is `0.10.0` (`pom.xml`).

| Component | Submodule folder | Use case → component version |
|---|---|---|
| C1 Access and security | `c1-access` | UC22 → 1.0.0, UC19 → 1.1.0, UC18 → 1.2.0. The client is at `1.2.25-SNAPSHOT` on `develop` (UC08 #380, UC02 #382 and #387, UC03 #386, fixes #399 and #400). |
| Common | `common` | UC06 → 1.6.0, UC07 → 1.8.0, UC13 → 1.8.0 (no MINOR raised), UC15 → 1.9.0, UC14 → 1.10.0 (v0.5.0), patches C1 1.2.5, C5 1.2.1 and C2 1.1.3 → 1.11.0 to 1.13.0, UC10 → 1.14.0, UC01 → 1.15.0, UC09 → 1.16.0, UC04 → 1.17.0 (v0.6.0 and v0.7.0). On `develop`, `common` is at `1.39.0-SNAPSHOT` (`1.37.0` UC08 #380, `1.38.0` UC02 #382, `1.39.0` UC03 #379). |
| C2 Configuration and integrations | `c2-configuration` | UC17 → 1.0.0, UC20 → 1.1.0 (v0.6.0 publishes 1.1.3 in the server and 1.1.2 in the client; the server patch is #246; on `develop`: server `1.1.6-SNAPSHOT` after patches #300/#342 and #347, and client `1.1.3-SNAPSHOT`) |
| C3 Patients | `c3-patients` | UC12 register and modify → 1.0.0 (v0.6.0 publishes 1.0.2 in the server and 1.0.0 in the client; the server patch is #247), UC12 discharge → 1.1.0 (It8; on `develop`: server `1.1.1-SNAPSHOT` after #339 and patch #348, and client `1.1.0-SNAPSHOT` after #340) |
| C4 Clinical orders | `c4-orders` | UC06 → 1.0.0, UC07 → 1.1.0 (v0.6.0 publishes 1.1.1 in the server and 1.1.0 in the client; the server patch is #248; on `develop`: server `1.1.4-SNAPSHOT` after patches #320/#332, #301/#334 and #349). UC08 (#380) raised both sides to `1.2.0-SNAPSHOT`. |
| C5 Appointment planning | `c5-appointments` | UC13 → 1.0.0, UC15 → 1.1.0, UC14 → 1.2.0 (v0.6.0 publishes 1.2.1 in the server and 1.2.0 in the client; the server patch is #245; on `develop`: server `1.2.3-SNAPSHOT` after patches #302/#335 and #350) |
| C6 Patient portal | `c6-portal` | UC01 → 1.0.0, UC04 → 1.1.0 (v0.6.0 publishes 1.1.0 on both sides), UC05 → 1.3.0 (It8). UC03 → `1.4.0-SNAPSHOT` on both sides (#379, #386). |
| C7 Execution and reports | `c7-reports` | UC10 → 1.0.0, UC09 → 1.1.0 (v0.6.0 publishes server 1.1.0 and client 1.0.0, with C7 in progress; v0.7.0 publishes server 1.1.0 and client 1.1.1, with UC09 and the patch #265, merged in #306) |
| C8 Notifications | `c8-notifications` | UC02 → `1.0.0-SNAPSHOT` in the server (#382) and `1.0.0` in the client (#387). |
| C9 Statistics | `c9-statistics` | UC11 → 1.0.0, UC16 → 1.1.0, UC21 → 1.2.0. On `develop`, both modules are at `1.2.0-SNAPSHOT`. |

- **Folder and artifactId.** The folder is the same on both sides (`server/c1-access`, `client/c1-access`), but
  Maven needs a different `artifactId` for each pom: `server-c1-access` and `client-c1-access`, and the same for
  the next components (`server-c2-configuration`, `client-c2-configuration`…) (#100, #101).
- **Always name the component with its version**, never a bare number: write `C2 1.1.0`, not `1.1.0` or
  `module v1.4.0`. Use it in issue titles (`UC20 – Server (C2 v1.1.0)`), plans, commit bodies, pull requests and
  release notes.
- Inside a component, a use case that depends on another one takes the higher version (D-021).
- Release v0.1.0 was built before D-032, with C1 as a package of `server` and `client` at `1.2.0`. Since #93, C1 is in
  `server/c1-access` and `client/c1-access`, and those two poms carry the version of C1. The issue
  titles were changed to the component version on 11/11/2026 (#96); `(module v1.x.0)` in older commits or plans is
  the old cumulative numbering of D-014, and the table above replaces it.
- **Patches of a finished component (D-036).** When a component needs a change in a finished one, the finished
  component raises PATCH, in its own branch and pull request approved by its owner, and `common` raises MINOR if
  contracts are added to it. On `develop`, the module POMs give these versions:
  - C1 is at `1.2.6-SNAPSHOT` on the server and `1.2.25-SNAPSHOT` on the client.
  - C2 is at `1.1.6-SNAPSHOT` on the server and `1.1.3-SNAPSHOT` on the client.
  - C3 is at `1.1.1-SNAPSHOT` on the server and `1.1.0-SNAPSHOT` on the client.
  - C4 is at `1.2.0-SNAPSHOT` on both sides.
  - C5 is at `1.2.3-SNAPSHOT` on the server and `1.2.0` on the client.
  - C6 is at `1.4.0-SNAPSHOT` on both sides.
  - C7 is at `1.1.2-SNAPSHOT` on the server and `1.1.1` on the client.
  - C8 is at `1.0.0-SNAPSHOT` on the server and `1.0.0` on the client.
  - C9 is at `1.2.0-SNAPSHOT` on both sides.
  - `common` is at `1.39.0-SNAPSHOT`.

  `v0.6.0` published C1 1.2.5 (server) and 1.2.13 (client), `common` 1.17.0, C6 1.1.0, and C7
  server 1.1.0 / client 1.0.0 (C7 in progress). `v0.7.0` publishes C1 client 1.2.14 (UC09-client, #273) and C7 client
  1.1.1 (#265).
- **The version of `common` (D-036).** UC06 raised it to `1.6.0` and UC07 to `1.8.0`: its two branches used
  `1.7.0` and `1.8.0`, and the team kept `1.8.0`. `1.8.0` is the version released in `v0.4.0`; UC13 added the
  `appointments` package without raising the MINOR, UC15 used `1.9.0-SNAPSHOT` and UC14 raised it to
  `1.10.0-SNAPSHOT` (D-036), so `release/0.5.0` publishes `1.10.0`, as the table above says. `1.9.0` is not
  released on its own: UC15 and UC14 ship in the same product version. `v0.6.0` publishes `1.17.0`, after UC10,
  UC01, UC09 and UC04; `v0.7.0` keeps `1.17.0`. On `develop` (It8), `common` moved through `1.18.0-SNAPSHOT`
  (C4 1.1.2, #332), `1.19.0-SNAPSHOT` (C4 1.1.3, #334), `1.20.0-SNAPSHOT` (C5 1.2.2, #335), `1.21.0-SNAPSHOT`
  (UC12 discharge server, #339) and `1.22.0-SNAPSHOT` (C2 1.1.4, #342).
- If a submodule name of the table is not the one used in the repository, the repository wins: tell the member and
  this file is corrected.

## Dependencies between use cases
Common to all use cases: UC22 (identified user) and UC18 (permissions). Use cases that access clinical data also
send their events to the audit log of UC19 (an acceptance criterion of each of them).

| Use case | Depends on |
|---|---|
| UC17, UC20 | UC18 |
| UC12 (register, modify) | only the common ones |
| UC12 (discharge) | UC13 (cancels the patient's appointments) |
| UC06 | UC12, UC17 |
| UC07 | UC06 |
| UC08 | UC06, UC13, UC14 |
| UC13 | UC06, UC07, UC12, UC17 |
| UC15 | UC13, UC12 |
| UC14 | UC13 |
| UC01 | UC13 |
| UC04 | UC12 |
| UC10 | UC13, UC14, UC17 |
| UC09 | UC10, UC12 |
| UC03 | UC09, UC10 |
| UC05 | UC07, UC17 |
| UC02 | UC13, UC09, UC17 (actor: Timer/System) |
| UC11 | UC06, UC13, UC10 |
| UC16 | UC13, UC15 |
| UC21 | UC11, UC16, UC19 and the data of all components |

**Apparent cycles, solved by delivering a part later** (this is why some use cases move to It8 and It9):
- C4 ↔ C5: UC13 books the orders of UC06/UC07, and UC08 shows the schedules of UC13/UC14 → UC08 goes in It9.
- C3 ↔ C5: UC13 needs registered patients, and the discharge cancels appointments → the discharge goes in It8.
- C6 ↔ C7: UC03 shows reports and images of UC09/UC10 → UC03 goes in It8.

UC22 does not depend on UC20: the login uses the simulated SSO, and UC20 later connects the real one.

## Rules already agreed on the data
- Nothing is deleted: test types, patients, orders and appointments are deactivated or cancelled (status change),
  so that the audit, the history and the statistics keep their references.
- The examination catalogue (FR17) is loaded as seed data (D-003). Its fields: modality, room, duration,
  preparation, contrast and consent requirements, safety information, priority and follow-up eligibility.
- A patient's reschedule is a request; the admissions staff do the rebooking (UC13).
- Assumption to be confirmed by the team (#33): the clinical guidelines that patients consult in UC05 are loaded
  by the administrator through UC17.

## Team
| Member | Role |
|---|---|
| Ignacio Romero Torres | Coordinator · Requirements |
| David Calzado Olmo | Requirements · Minutes |
| Rodrigo Muñoz Martín | Analysis |
| Marcos Loro Carrasco | Design |
| Denis-Alexandru Ionescu Telibasa | Design |
| Javier Villanueva Crespo | Implementation |
| Adam Gouram | Testing |
