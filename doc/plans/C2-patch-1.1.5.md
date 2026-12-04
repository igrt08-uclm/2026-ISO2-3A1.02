# Plan – Patch of C2 1.1.5: internal imaging reader for validated reports of UC03 (#338)

| | |
|---|---|
| **Issue** | #338 (patch of C2 *Configuration and integrations* needed by UC03, #274, through the C7 patch #337) · assigned to Javier · branch `feature/C2-patch-1.1.5` (from `develop` `76d3e32`) |
| **Use case** | none: it is a PATCH of C2 (D-014, D-032). It adds no use case and does not change what any current user can do |
| **Rule** | D-036: a finished component is changed in its own branch and pull request, approved by the owner of C2 (Marcos). `server-c2-configuration` `1.1.5-SNAPSHOT` (from `1.1.4-SNAPSHOT`), `common` `1.24.0-SNAPSHOT` (from `1.23.0-SNAPSHOT`); **provisional until the Coordinator confirms them** (#338 makes them depend on the merge order) |
| **Specification** | #338; [C6 design](C6-design.md) D70 (line 297) and the row C2 of the UC03 dependency contracts (line 328); AN-C6 D72 ([AN-C6-DECISIONS.md](../analysis/AN-C6-DECISIONS.md)); #337 (the C7 patch that calls this contract) |
| **Design** | `doc/design/C6-server-design.puml:126` and `:134` name `IValidatedReportImagingReader <<C2 patch>>`, called by the C7 implementation, with no operations, package or implementing class. `doc/design/common/C2-common.puml` and `doc/design/C2-server-design.puml` do not show it yet: **Design (Marcos) confirms Q1 and Q3–Q7 and updates them**, asked in the pull request; this plan does not touch `doc/design/` |
| **Plan approved by** | Javier Villanueva Crespo, 2026-12-04 |

## Decisions already taken
- **The contract is additive.** `IIntegrationManagementService`, `IRisPacsGateway` and `ImagingStudy` do **not**
  change, so no caller and no test double of C2, C6 or C7 breaks. `getStudy` keeps its `WRITE_REPORTS` check and its
  behaviour (D70; #338).
- The interface is **only for the server**: the patient portal client supplies only the execution ID, and C7 derives
  the study key from the verified execution (`C6-design.md:328`). Its only caller will be the C7 patient read service
  of #337; that wiring is done in #337, not here.
- **Tests: Adam writes and adapts them** (rule 17). Nobody in this plan writes, edits or deletes a file under `src/test`.
- `agents/components.md` is not changed here (rule 23), although #338 asks for it: it is updated later in a `docs/`
  pull request. This is told to the owner in the pull request.
- `doc/design/` is not changed here (as in the patch 1.1.4): the pull request asks Marcos to update
  `doc/design/common/C2-common.puml`, `doc/design/C2-server-design.puml` and their PNG previews.

## Questions and answers
All answered by Javier on 04/12/2026 (the recommended option in every case). Answers marked **(provisional)** are
waiting for Design (Marcos, owner of C2, D-036); the versions (Q10) are waiting for the Coordinator (Ignacio).
- **Q1 – Where is the interface? (provisional)** **A:** in `common`, as
  `es.uclm.esi.iso2.common.configuration.contracts.IValidatedReportImagingReader`, with a Javadoc that says it is for
  server use only (C7, UC03). Reason: `server/c7-reports/pom.xml:20` depends only on `common`, and
  `IClinicalGuidelineReadService` (#300) is in the same package.
- **Q2 – Which class implements it?** **A:** `IntegrationManagementService` implements both
  `IIntegrationManagementService` and `IValidatedReportImagingReader`. It already holds `risPacs`, `integrations` and
  `auditRecorder` (`IntegrationManagementService.java:54-60`), as `SystemParameterService` implements two interfaces
  in 1.1.4.
- **Q3 – Signature. (provisional)** **A:**
  `Optional<ImagingStudy> readStudyForValidatedReport(String requester, String studyId) throws ValidationException`.
  No `AccessDeniedException`, because there is no permission check (Q4).
- **Q4 – Permission. (provisional)** **A:** C2 checks no permission of `requester`. C7 already requires the `PATIENT`
  role and `USE_PATIENT_PORTAL` and verifies ownership and validated status before the call (#337; `C6-design.md:327`);
  `WRITE_REPORTS` would deny the patient. `requester` is used only for the audit record.
- **Q5 – Audit. (provisional)** **A:** `STUDY_ACCESSED` on `"STUDY:" + studyId` with `requester`, only when the
  study is read; nothing is registered when the result is empty or on a validation error. Reason: the same event and
  resource as `getStudy` (`IntegrationManagementService.java:194`; Q4 of `C2-patch-1.1.3.md`).
- **Q6 – Order of the checks. (provisional)** **A:** (1) `studyId` `null` or blank → `ValidationException` with the
  single error `"The study is required"` (propagates); (2) RIS/PACS integration `null` or not `ACTIVE` →
  `Optional.empty()`; (3) the gateway is called; (4) the access is audited (Q5) and `Optional.of(study)` is returned.
  This is the order of `getStudy` (`:184-195`) without the permission check.
- **Q7 – Failed upstream retrieval. (provisional)** **A:** if `risPacs.getStudy(studyId)` throws a
  `RuntimeException` or returns `null`, the result is `Optional.empty()` and nothing is audited.
  `IRisPacsGateway.getStudy` (`IRisPacsGateway.java:23`) declares no checked exception.
- **Q8 – `getStudy`.** **A:** not changed, although it has no try/catch around the gateway (#338; rule 2).
- **Q9 – Constructors and `Main.java`.** **A:** not changed. The 7- and 3-argument constructors
  (`IntegrationManagementService.java:67-92`) stay; `Main.java:78-79` already creates `integrationManagementService`,
  and #337 passes that same object to C7 as an `IValidatedReportImagingReader`.
- **Q10 – Versions (rule 9; provisional until the Coordinator confirms).** **A:** `common` `1.23.0-SNAPSHOT` →
  `1.24.0-SNAPSHOT` and `server-c2-configuration` `1.1.4-SNAPSHOT` → `1.1.5-SNAPSHOT`, in the pom of each module and
  in the managed versions of the root `pom.xml`. Own commit, approved by Javier with the plan. No client changes. #337
  also raises `common`, so the Coordinator decides the merge order (#338 first).
- **Q11 – `agents/`.** **A:** not changed here (rule 23); the line of #338 about `agents/components.md` is done in a
  later `docs/` pull request, and the owner is told in the pull request.
- **Q12 – Steps and checks.** **A:** `common` first, then the server, then the poms in their own step, then the
  hand-over. Every step is checked without compiling the tests; existing tests are not affected (no changed
  interface).

## Files
Root of the code: `R = C:\Universidad\Tercero\Primer cuatri\ISO II\Lab\Proyecto\2026-ISO2-3A1.02`.

| File (from `R`) | Action | What | Step |
|---|---|---|---|
| `common/src/main/java/es/uclm/esi/iso2/common/configuration/contracts/IValidatedReportImagingReader.java` | create | the interface with its Javadoc (Q1, Q3) | 1 |
| `server/c2-configuration/src/main/java/es/uclm/esi/iso2/server/configuration/service/IntegrationManagementService.java` | change | `implements` the new interface; `readStudyForValidatedReport` (Q2, Q4–Q7); class Javadoc | 2 |
| `pom.xml`, `common/pom.xml`, `server/c2-configuration/pom.xml` | change | versions (Q10) — **needs Javier's yes (rule 9), given with the plan** | 3 |
| `doc/plans/C2-patch-1.1.5.md` | create/update | this plan | 0, 4 |

No test, no file of `agents/`, `doc/design/` or `client/`, and no new package or module (the package of Q1 exists).

```mermaid
flowchart LR
    C7["C7 patient read service (#337)<br/>role, permission, ownership,<br/>validated report"] -->|"readStudyForValidatedReport(requester, studyId)"| R
    subgraph C2 ["server-c2-configuration"]
        R["IntegrationManagementService<br/>implements IValidatedReportImagingReader"]
        R -->|"blank studyId"| V["ValidationException"]
        R -->|"RIS/PACS not ACTIVE"| E["Optional.empty()"]
        R -->|"getStudy(studyId)"| G["IRisPacsGateway"]
        G -->|"exception or null"| E
        G -->|"study"| A["audit STUDY_ACCESSED<br/>STUDY:studyId"]
        A --> O["Optional.of(study)"]
    end
```

## Steps
- Run every command from `R` in **Git Bash**. One step = one commit. Before a step, write it as *In progress* in
  **Status**; after the commit, tick it here with the short hash and set *In progress* back to nothing.
- Code, comments and Javadoc in English; lines under 120 characters; 4-space indentation; imports in alphabetical
  order, as in the files around.
- Never edit, create or delete a file under `src/test`, `agents/`, `doc/design/` or `client/`. Never `git push`,
  create a branch, `--no-verify`, `reset --hard`, `clean` or `rebase`. Commits use the Git identity already
  configured, with no co-author line and no tool signature (rule 13).
- **Check of a step** (`<module>` given in each step):
  `mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true -pl <module> -am 2>&1 | grep -E "ERROR|BUILD|SKIPPED"`.

- [x] **0. Plan.** (`48af0fb`) Commit this plan once approved: `docs(C2): plan of the patch 1.1.5 (#338)`.

- [x] **1. Contract in `common`.** (`8f352c3`) Commit `feat(C2): internal imaging reader contract for UC03 (#338)`.
  Create `IValidatedReportImagingReader` in `es.uclm.esi.iso2.common.configuration.contracts`, imports
  `ImagingStudy` (`common.configuration.domain`), `ValidationException` (`common.shared`) and `java.util.Optional`.
  - Interface Javadoc: `Reads the imaging study of a procedure whose report is already validated, for the patient
    portal (UC03, D70). It is a server-side contract: only the C7 patient read service calls it, after checking the
    requester, the ownership of the execution and the validated report. It never changes anything.`
  - Method Javadoc: `Gives the imaging study, if RIS/PACS can give it. The read is registered in the audit log.`
    `@param requester the user on whose behalf the study is read; it is used for the audit log`,
    `@param studyId the id of the study`,
    `@return the study, or empty if RIS/PACS is not available or did not give it`,
    `@throws ValidationException if the study id is missing`.
  Check with `<module>` = `common`.

- [x] **2. Server.** (`b4f2ee0`) Commit `feat(C2): read the study of a validated report for UC03 (#338)`.
  In `IntegrationManagementService`: add `IValidatedReportImagingReader` to `implements`; add the imports
  (`IValidatedReportImagingReader`, `java.util.Optional`); extend the class Javadoc with one sentence: `It also gives
  the imaging study of a validated report to C7 for the patient portal (UC03), without a permission check, since C7
  already checks the requester.` Add, after `getStudy`:
  ```java
  @Override
  public Optional<ImagingStudy> readStudyForValidatedReport(String requester, String studyId)
          throws ValidationException {
      if (studyId == null || studyId.isBlank()) {
          throw new ValidationException(List.of("The study is required"));
      }
      IntegrationConfiguration configuration = integrations.findById(HospitalSystemType.RIS_PACS.name());
      if (configuration == null || configuration.getStatus() != IntegrationStatus.ACTIVE) {
          return Optional.empty();
      }
      ImagingStudy study;
      try {
          study = risPacs.getStudy(studyId);
      } catch (RuntimeException e) {
          return Optional.empty();
      }
      if (study == null) {
          return Optional.empty();
      }
      auditRecorder.register(requester, STUDY_ACCESSED, STUDY + studyId);
      return Optional.of(study);
  }
  ```
  If PMD flags the `catch (RuntimeException e)` (avoid catching generic exception) in the maintenance report, the
  finding is shown to Javier before the pull request (rule 24); it is not suppressed on its own.
  Check with `<module>` = `server/c2-configuration`.

- [x] **3. Versions** (`a1dbfed`) (rule 9, approved by Javier with the plan; provisional until the Coordinator confirms). Commit
  `build(C2): versions of the patch 1.1.5 (#338)`.
  - `common/pom.xml:14` and `pom.xml:29`: `1.23.0-SNAPSHOT` → `1.24.0-SNAPSHOT`.
  - `server/c2-configuration/pom.xml:15` and `pom.xml:39`: `1.1.4-SNAPSHOT` → `1.1.5-SNAPSHOT`.
  - After the change, `grep -rn "1.23.0-SNAPSHOT" --include=pom.xml .` must return nothing.
  Check of the whole reactor (no `-pl`):
  `mvn -B -ntp verify -Dmaven.test.skip=true -Djacoco.skip=true 2>&1 | grep -E "ERROR|BUILD|SKIPPED"`.

- [x] **4. Hand over to Adam.** Run the existing tests
  (`mvn -B -ntp verify -Djacoco.skip=true -pl common,server/c2-configuration -am 2>&1 | grep -E "Tests run:|ERROR|BUILD"`),
  tick the steps with their hashes, fill in *State for Adam* (date, hashes, test counts) and **Status**, and commit
  `docs(C2): state of the patch 1.1.5 for the tests (#338)`. No push until Javier says so.

## Verification
- [ ] Every acceptance criterion of #338 checked: the contract exposes `readStudyForValidatedReport` (step 1); C2
  checks RIS/PACS availability and audits the read, empty on unavailability or failed retrieval, other failures
  propagate (step 2); `getStudy` keeps `WRITE_REPORTS` (unchanged, Q8); design agreed before the code (Marcos confirms
  Q1, Q3–Q7); tests (Adam); versions (step 3); `agents/components.md` in a later `docs/` pull request (rule 23);
  `mvn -B verify` green; pull request approved by the owner of C2.
- [x] After Adam's tests are committed: `mvn -B -ntp clean verify` is green across the whole reactor, with all JaCoCo
  checks passing (2235 tests, 250 in `server/c2-configuration`, 0 failures/errors/skipped).
- [x] Before the pull request: `mvn -B -ntp -Pmaintenance clean verify` adds no CPD, PMD or SpotBugs finding in
  `common` and `server-c2-configuration` (rule 24) — 0 findings in all six reports.
- [ ] The pull request asks Marcos (owner of C2, D-036) to approve it, to confirm Q1 and Q3–Q7 and to update
  `C2-common.puml`, `C2-server-design.puml` and their PNG; asks the Coordinator to confirm the versions and the merge
  order with #337; and says that `agents/components.md` is updated later (rule 23).

## State for Adam
- **Date:** 04/12/2026.
- **Commits:** step 0 `48af0fb`, step 1 `8f352c3`, step 2 `b4f2ee0`, step 3 `a1dbfed`.
- **Verification:** the existing tests pass without changes: `common` 101 and `server/c2-configuration` 237, no
  failures, errors or skipped, JaCoCo checks met. `mvn -B -ntp -Pmaintenance clean verify` on the whole reactor: BUILD
  SUCCESS, 2222 tests, no failures; no CPD duplication, PMD violation or SpotBugs finding in `common` or
  `server/c2-configuration`. The new method has no tests yet.
- **Notes for the tests:** no existing interface changes, so no test double needs a new stub. The tests construct
  `IntegrationManagementService` with the 7-argument constructor (to pass a fake `IRisPacsGateway` that throws or
  returns `null`) or the 3-argument one with `loadSeedData()` (RIS/PACS `ACTIVE`). To make RIS/PACS unavailable, save
  a configuration with `enabled = false` through `configureIntegration` (status `INACTIVE`) or leave the repository
  without seed.

## Cases to cover
Adam designs the table (rule 17); the cases that the decisions of this plan define:
- `readStudyForValidatedReport`: RIS/PACS `ACTIVE` and a study id → the study of the gateway and one
  `STUDY_ACCESSED` on `STUDY:<id>` with the requester.
- `studyId` `null`, `""` and `"   "` → `ValidationException` with "The study is required"; nothing registered; the
  gateway is not called.
- RIS/PACS configuration missing (no seed) or `INACTIVE` → empty; nothing registered; the gateway is not called.
- Gateway throws a `RuntimeException` → empty; nothing registered. Gateway returns `null` → empty; nothing registered.
- No permission is checked: a requester without `WRITE_REPORTS` (for example a patient) gets the study; no
  `INTEGRATION_ACCESS_DENIED` is registered.
- `getStudy` is unchanged: without `WRITE_REPORTS` it is still denied and registered.
- The order of Q6: a blank id with RIS/PACS unavailable → `ValidationException`, not empty.

## Status
- **In progress:** nothing.
- **Next step:** push `feature/C2-patch-1.1.5` and open the pull request to `develop` (asking Marcos to approve D-036,
  confirm Q1 and Q3–Q7 and update C2 diagrams, and Ignacio to confirm versions and merge order with #337).
- **Open questions:** Marcos (Design, owner of C2) confirms Q1 and Q3–Q7, approves the contract (D-036) and updates
  the C2 diagrams; the Coordinator confirms `common` `1.24.0-SNAPSHOT`, `server-c2-configuration` `1.1.5-SNAPSHOT` and
  the merge order with #337.
- **Last update:** 04/12/2026, Adam (T.04 test design `doc/testing/test-cases/C2-patch-1.1.5-test-design.md` and 13
  JUnit 6 tests `TC20S-69`–`TC20S-81` added; `clean verify` and `-Pmaintenance` green with 2235 tests and 0 findings).
