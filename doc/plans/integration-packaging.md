# Plan – Integration and packaging (#405)

| | |
|---|---|
| **Issue** | #405 · branch `feature/integration-packaging` · Milestone 7 |
| **Iteration** | It11 (Transition) · product v1.0.0 |
| **Specification** | issue #405 |
| **Plan approved by** | Javier, 05/12/2026 |

## Questions and answers
- **Q:** What kind of package? **A:** One runnable JAR from `client/c1-access`, started with `java -jar` (Java 21).
  The application runs in one process, so there is no server JAR (agreed with David, 05/12/2026).
- **Q:** Which Maven plugin? **A:** `maven-shade-plugin` (Javier, 05/12/2026). It is a new build plugin (rule 6):
  say it in the pull request.
- **Q:** Name of the JAR? **A:** `radiodiagnostics-x.y.z.jar`, with the product version (Javier, 05/12/2026).
- **Q:** Which versions go up? **A:** Product `1.0.0-SNAPSHOT` and C1 client `1.2.26-SNAPSHOT` (Javier,
  05/12/2026). Versions belong to the Coordinator: say it in the pull request.
- **Q:** Is the JAR attached to the GitHub release v1.0.0? **A:** Yes (Javier, 05/12/2026).

## Files
| File | Action | What |
|---|---|---|
| `pom.xml` and the `pom.xml` of every module (22 files) | change | product (parent) version `1.0.0-SNAPSHOT` |
| `client/c1-access/pom.xml` | change | version `1.2.26-SNAPSHOT`; `maven-shade-plugin` in the `package` phase: main class `es.uclm.esi.iso2.client.Main`, file name `radiodiagnostics-${project.parent.version}` |
| `doc/user-manual.md` | change | section 1: build with `mvn -B package` and start with `java -jar` |
| `README.md` | change | the same start instructions |

No Java code and no tests change.

## Steps
Tick each step with the hash of its commit (green `mvn -B verify`).
- [x] 1. Raise the product version to `1.0.0-SNAPSHOT` and the C1 client to `1.2.26-SNAPSHOT`. (e3b65ca2)
- [x] 2. Configure `maven-shade-plugin` in `client/c1-access/pom.xml`. (b6c3ebef)
- [x] 3. Update the start instructions in `doc/user-manual.md` and `README.md`. (b7769727)

## Verification
- [x] `mvn -B -Pmaintenance clean verify` is green, with no new findings.
- [x] `mvn -B clean package` creates `client/c1-access/target/radiodiagnostics-1.0.0-SNAPSHOT.jar`.
- [x] `java -jar` on that file, copied to another folder, opens the login window.

## After the merge (not in this pull request)
- Manual check of `doc/user-manual.md` with the JAR running (13/12); each defect gets its own issue.
- Release v1.0.0 (14/12): remove `-SNAPSHOT`, tag, and attach the JAR to the GitHub release.

## Status
- **In progress:** nothing
- **Next step:** push the branch and open the pull request to develop (needs the member's yes).
- **Open questions:** none
- **Last update:** 05/12/2026, Javier
