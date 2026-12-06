# Architecture, build and tests

## Code structure (D-016)
Since D-032, each component is a Maven submodule of `server` and `client`, with its own version.
```
radiodiagnostics/        parent pom, es.uclm.esi.iso2, product version (1.0.0-SNAPSHOT on develop; latest release v0.10.0), Java 21, JUnit 6.1.3
├── common/              shared contracts (interfaces and data classes), version 1.39.0
├── server/              aggregator of the server submodules (one per component)
│   ├── c1-access/       server of C1 (`server-c1-access`, 1.2.6), depends on common
│   ├── c2-configuration/ server of C2 (`server-c2-configuration`, 1.1.7-SNAPSHOT), depends only on common
│   ├── c3-patients/     server of C3 (`server-c3-patients`, 1.1.1), depends only on common
│   ├── c4-orders/       server of C4 (`server-c4-orders`, 1.2.0), depends only on common
│   ├── c5-appointments/ server of C5 (`server-c5-appointments`, 1.2.4-SNAPSHOT), depends only on common
│   ├── c6-portal/       server of C6 (`server-c6-portal`, 1.4.0), depends only on common
│   ├── c7-reports/      server of C7 (`server-c7-reports`, 1.1.2), depends only on common
│   ├── c8-notifications/ server of C8 (`server-c8-notifications`, 1.0.0), depends only on common
│   └── c9-statistics/   server of C9 (`server-c9-statistics`, 1.2.0), depends only on common
└── client/              aggregator of the client submodules (one per component)
    ├── c1-access/       client of C1 (`client-c1-access`, 1.2.26-SNAPSHOT), composition root (`Main`) wiring all
    │                    server and client modules of C1–C9 and packaging the runnable JAR `radiodiagnostics-x.y.z.jar`
    ├── c2-configuration/ client of C2 (`client-c2-configuration`, 1.1.3), depends only on common
    ├── c3-patients/     client of C3 (`client-c3-patients`, 1.1.1-SNAPSHOT), depends only on common
    ├── c4-orders/       client of C4 (`client-c4-orders`, 1.2.1-SNAPSHOT), depends only on common
    ├── c5-appointments/ client of C5 (`client-c5-appointments`, 1.2.1-SNAPSHOT), depends only on common
    ├── c6-portal/       client of C6 (`client-c6-portal`, 1.4.0), depends only on common
    ├── c7-reports/      client of C7 (`client-c7-reports`, 1.1.1), depends only on common
    ├── c8-notifications/ client of C8 (`client-c8-notifications`, 1.0.0), depends only on common
    └── c9-statistics/   client of C9 (`client-c9-statistics`, 1.2.0), depends only on common
```
- One Java package per component in each module, e.g. `es.uclm.esi.iso2.server.access` for C1. A component's package
  is created in its own iteration; e.g. `es.uclm.esi.iso2.common.access` (C1) in `common`.
- Client and server talk through **interfaces (contracts)** in `common` (D-016, #35): the server implements them and
  the client uses them. The communication is simulated with direct Java calls, not a network. The version of
  `common` is set once in the `<dependencyManagement>` of the parent pom (`1.39.0` since `v0.10.0`).
- The client starts the whole program: only `es.uclm.esi.iso2.client.Main` imports `server`, to create the services.
  The screens (`IU_` classes, Swing, D-030) only use `common`.
- External hospital systems (SSO, EHR, admissions, RIS/PACS) are simulated behind interfaces. The SSO is `IAuthenticatorSystem`,
  in `common`, because C1 uses it to log in and C2 to test the connection; the gateways of the EHR, the admissions
  system and the RIS/PACS are in `server-c2-configuration` (package `integration`), each with its simulator.
- Each component is the only one that writes its data; the others use it through its interfaces. An operation of a
  component that is delivered later is declared as an interface now and has a simulated implementation (D-023).
- No use case deletes a record: records are deactivated or cancelled (D-022).
- "The engineer designs the interfaces; the AI implements the contracts" (assignment, p. 8).

## Build and test
- `mvn -B -ntp -Pmaintenance verify` builds, runs all tests, enforces JaCoCo coverage and generates PMD/CPD/SpotBugs
  reports; `mvn -B package` also builds the runnable JAR `client/c1-access/target/radiodiagnostics-x.y.z.jar` (#405).
- Every use case has unit tests. The team designs the cases in a table and you write and run them, as in rule 17 of
  [AGENTS.md](../AGENTS.md) (assignment, p. 3; D-034).
- JaCoCo measures the coverage in `mvn verify` (#90): the report is in `target/site/jacoco` of each module, and the
  build fails below 80 % of lines or 70 % of branches in any module (D-033).
- When a use case is delivered, the version of its component goes up (D-014, D-021, D-032). C1 is in `server/c1-access` (`server-c1-access`,
  `1.2.6`) and `client/c1-access` (`client-c1-access`, `1.2.26-SNAPSHOT`). A component does not depend
  on the module of another one: what they share is a contract in `common`, for example `IAuditRecorder` or `IAuthenticatorSystem`.
  Changing a `pom.xml` needs the member's approval (rule 9 in [AGENTS.md](../AGENTS.md)).
