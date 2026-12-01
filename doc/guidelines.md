# Course guidelines

A short checklist of what the lessons ask for, so that we can follow it in our work. It is a summary of the slides of
Software Engineering II (2026/27); read the slides for the full explanation. It does not replace our rules: if
something here disagrees with [DECISIONS.md](../DECISIONS.md) or [AGENTS.md](../AGENTS.md), those files win and the
point goes to a meeting.

## T1. Software process and methodologies
- We follow the Unified Process: driven by use cases, centred on the architecture, iterative and incremental.
- The most critical or risky use cases go first; one iteration per component (D-007, D-012).
- Every iteration covers Requirements, Analysis, Design, Implementation and Testing.
- Work from an explicit and verifiable specification (objective, inputs, business rules, acceptance criteria,
  constraints) before asking an AI tool to write code (D-025).
- AI output is only a proposal until a member reviews it (D-008).

## T2. Configuration management
- Every change is requested, recorded and approved before it is merged (issue and pull request, D-001, D-010).
- Semantic Versioning: PATCH for a compatible fix, MINOR for compatible new functionality (PATCH back to 0), MAJOR
  for an incompatible change (D-014).
- Git Flow: `main` is always ready for production and tagged; `develop` for development and non-urgent defects;
  `feature` for new work; `release` before delivery (its fixes also go to `develop`); `hotfix` for serious defects
  in production (merged into `main` **and** `develop`).
- A tag is never moved. A release has its contents written down.
- The build is automatic: compile, tests, reports and documentation.

## T3. Quality
- Product quality follows ISO/IEC 25010. Our critical characteristics are Security, Functional suitability and
  Usability (D-029).
- Quality is planned, controlled and improved (Plan, Do, Check, Act).
- A **correction** fixes the defect; a **corrective action** removes its cause; a **preventive action** removes the
  cause of a possible defect. When we log an error, write the cause, not only the fix.
- Define the process, measure it, control it and improve it.

## T4. Testing
- Testing looks for failures; passing tests do not prove that there are none.
- A test case has inputs, preconditions, expected result and postconditions. The expected result comes from the
  specification, not from the code.
- Levels: unit, integration, system and acceptance. Regression tests are run after every change.
- Choose values with equivalence classes, boundary values and error guessing. Exceptions are outputs too.
- Combine values on purpose (each use, pairwise or all combinations).
- Coverage helps to find untested code. Our minimum is 80 % of lines and 70 % of branches in every module (D-033).

## T5. Maintenance
### Classify every change (slides 7-16)
| Type | When | Example in our project |
|---|---|---|
| Corrective | The software does not do what the requirements say | Fixing a defect found by a test |
| Adaptive | The environment changes: hardware, software, tools, law | A new Java version; moving the diagrams to PlantUML (D-046) |
| Perfective | Requirements change: new functionality, more load, better performance | A patch that adds a read needed by another use case |
| Preventive | Better quality without changing the specification | Refactoring duplicated code, removing dead code |

The version number does not give the type: a PATCH can be corrective, preventive or perfective.

### Activities of a change (slides 17-19)
1. Impact and cost/benefit analysis.
2. Understand the change and find the root cause.
3. Design the change.
4. Code and unit tests.
5. Inspection (review of the pull request).
6. Integration, acceptance and regression tests.
7. Update the system documentation and the user documentation.

### Record every change (slides 30-32)
- Location, affected subsystems, modules and inputs or outputs; size (lines and classes); type.
- Estimated and real effort.
- Problem, root cause, difficulty and lessons learned.

### Good practices (slides 27-28)
- Prevent rather than fix. Understand the code before changing it.
- Keep the existing style. Add comments where they help.
- Define interfaces and data structures before the detailed design.
- Add error checks and regression tests, and keep a list of the changes.

### Clean code (slides 41-45)
- **DRY:** no duplicated code.
- **Least surprise:** a method does what its name says.
- **Boy scout:** leave the code cleaner than you found it, inside the scope of your issue.
- **KISS** and **YAGNI:** the simplest solution; nothing "just in case".
- **Single responsibility:** a class has one reason to change.
- **Open/closed:** open to extension, closed to modification.
- **FIRST tests:** fast, independent, repeatable, self-validating and timely.

### Maintainability (slides 37-48)
- ISO/IEC 25010: modularity, reusability, analysability, modifiability and testability.
- Watch: repeated code, cyclomatic complexity, Javadoc, cyclic dependencies, size of the units and broken rules.
- Broken windows: low quality that is accepted spreads to the rest of the team.

## Checklist before approving a pull request
- [ ] It has an issue (or is a `docs/` or `ci/` change) and the right version.
- [ ] The type of maintenance is clear when it changes finished work.
- [ ] Tests come from the specification and the whole build is green.
- [ ] No duplicated or dead code; names say what the code does.
- [ ] Javadoc and documents are updated.
