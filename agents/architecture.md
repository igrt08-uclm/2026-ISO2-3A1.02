# Architecture, build and tests

## Code structure (D-016)
Since D-032, each component is a Maven submodule of `server` and `client`, with its own version.
```
radiodiagnostics/        parent pom, es.uclm.esi.iso2, product version (0.5.0 on develop; 0.6.0 in the latest release), Java 21, JUnit 6.1.3
├── common/              shared contracts (interfaces and data classes), with its own version
├── server/              aggregator of the server submodules (one per component)
│   ├── c1-access/       server of C1 (artifactId `server-c1-access`, version 1.2.5-SNAPSHOT), depends on common
│   ├── c2-configuration/ server of C2 (artifactId `server-c2-configuration`, version 1.1.3-SNAPSHOT), depends only on common
│   ├── c3-patients/     server of C3 (artifactId `server-c3-patients`, version 1.0.2-SNAPSHOT), depends only on common
│   ├── c4-orders/       server of C4 (artifactId `server-c4-orders`, version 1.1.1-SNAPSHOT), depends only on common
│   ├── c5-appointments/ server of C5 (artifactId `server-c5-appointments`, version 1.2.1-SNAPSHOT), depends only on common
│   ├── c6-portal/       server of C6 (artifactId `server-c6-portal`, version 1.1.0-SNAPSHOT), depends only on common
│   └── c7-reports/      server of C7 (artifactId `server-c7-reports`, version 1.1.0-SNAPSHOT), depends only on common
└── client/              aggregator of the client submodules (one per component)
    ├── c1-access/       client of C1 (artifactId `client-c1-access`, version 1.2.14-SNAPSHOT), depends on common, server-c1-access and,
    │                    because its `Main` starts the whole program, on server-c2-configuration, client-c2-configuration,
    │                    server-c3-patients, client-c3-patients, server-c4-orders, client-c4-orders,
    │                    server-c5-appointments, client-c5-appointments, server-c6-portal, client-c6-portal,
    │                    server-c7-reports and client-c7-reports
    ├── c2-configuration/ client of C2 (artifactId `client-c2-configuration`, version 1.1.2), depends only on common
    ├── c3-patients/     client of C3 (artifactId `client-c3-patients`, version 1.0.0), depends only on common
    ├── c4-orders/       client of C4 (artifactId `client-c4-orders`, version 1.1.0), depends only on common
    ├── c5-appointments/ client of C5 (artifactId `client-c5-appointments`, version 1.2.0), depends only on common
    ├── c6-portal/       client of C6 (artifactId `client-c6-portal`, version 1.1.0-SNAPSHOT), depends only on common
    └── c7-reports/      client of C7 (artifactId `client-c7-reports`, version 1.1.0-SNAPSHOT), depends only on common
```
- One Java package per component in each module, e.g. `es.uclm.esi.iso2.server.access` for C1. A component's package
  is created in its own iteration; e.g. `es.uclm.esi.iso2.common.access` (C1) in `common`.
- Client and server talk through **interfaces (contracts)** in `common` (D-016, #35): the server implements them and
  the client uses them. The communication is simulated with direct Java calls, not a network. The version of
  `common` is set once in the `<dependencyManagement>` of the parent pom. `common` is at `1.17.0-SNAPSHOT` after UC04-server.
  `v0.6.0` publishes `1.17.0`, C6 1.1.0 and C7 server 1.1.0 / client 1.0.0; `develop` keeps the SNAPSHOT versions
  above (UC09-client, #273, raised `client-c1-access` to 1.2.14-SNAPSHOT and `client-c7-reports` to
  1.1.0-SNAPSHOT after the release branch).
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
- `mvn -B verify` builds and runs all the tests. The CI (`.github/workflows/maven.yml`) runs it on every push and
  pull request to `main` and `develop`; a pull request with a red build is not approved.
- Every use case has unit tests. The team designs the cases in a table and you write and run them, as in rule 17 of
  [AGENTS.md](../AGENTS.md) (assignment, p. 3; D-034).
- JaCoCo measures the coverage in `mvn verify` (#90): the report is in `target/site/jacoco` of each module, and the
  build fails below 80 % of lines or 70 % of branches in any module (D-033).
- When a use case is delivered, the version of its component goes up (D-014, D-021, D-032). C1 is in `server/c1-access` (`server-c1-access`,
  1.2.5-SNAPSHOT after the patches #109, #112, #116, #172, #173 and #244) and `client/c1-access` (`client-c1-access`,
  1.2.14-SNAPSHOT after UC12-client, #172 and the clients of UC06, UC07, UC13, UC15, UC14, UC10, UC01, UC04 and UC09). A component does not depend
  on the module of another one: what they share is a contract in `common`, for example `IAuditRecorder` or `IAuthenticatorSystem`.
  Changing a `pom.xml` needs the member's approval (rule 9 in [AGENTS.md](../AGENTS.md)).
