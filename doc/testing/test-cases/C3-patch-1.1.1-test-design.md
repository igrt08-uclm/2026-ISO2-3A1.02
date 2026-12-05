# Test design · C3 1.1.1 (#348) – reads for UC02 and UC21

Written by Requirements (David) at the request of the team, from the plan and the contract and not from the code, following lesson T.04 and rule 17 (the tests are written from this table; the implementer does not change them). To be confirmed by Testing (Adam Gouram).

Scope: the three new reads of `PatientService` and the new `findAll()` of `IPatientRepository`. Expected outcomes follow [#348](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/348) and the [patch plan, Q1 to Q3 and Cases to cover](../../plans/C3-patch-1.1.1.md).

## 1. Parameters and testing values

| Parameter | Classes | Testing values |
|---|---|---|
| Patient id (contact reader) | Existing; unknown; blank; null | A registered patient; `P-9999`; `""` and `"   "`; `null` |
| Patient state | Active; discharged | Registered patient; the same patient after `dischargePatient` |
| Requester (counts) | Has `GENERATE_STATISTICS`; has only `MANAGE_PATIENTS` | `statsuser`; `lmartin` |
| Number of patients | None; several with active and discharged mixed | Empty repository; three registered, one discharged |

## 2. Test cases

Each test starts with an empty in-memory repository, a recording audit and the fake role service of the module plus one user, `statsuser`, who has `GENERATE_STATISTICS`. Patients are registered with unique identifiers and valid national ids.

### 2.1 `IPatientContactReader.getPatientContact`

| ID | Input and precondition | Expected result | JUnit method |
|---|---|---|---|
| TC-C3P11-01 | Registered active patient | Gives its id, full name, e-mail, phone and `active = true` | `activePatientGivesItsContact` |
| TC-C3P11-02 | Registered patient, then discharged | Gives the same data with `active = false` | `dischargedPatientIsReturnedAsInactive` |
| TC-C3P11-03 | Id `P-9999` (no patient) | `null` | `unknownIdGivesNull` |
| TC-C3P11-04 | Id `null`, `""`, `"   "` | `null` | `blankOrNullIdGivesNull` |
| TC-C3P11-05 | Any read of TC-C3P11-01 to -04 | No entry in the audit log | `contactReadIsNotAudited` |

### 2.2 `IPatientStatisticsReadService.countPatients`

| ID | Input and precondition | Expected result | JUnit method |
|---|---|---|---|
| TC-C3P11-06 | `statsuser`, no patients | 0 active, 0 inactive | `emptyRepositoryGivesZeroCounts` |
| TC-C3P11-07 | `statsuser`, three registered, one discharged | 2 active, 1 inactive (counted apart) | `activeAndInactiveAreCountedApart` |
| TC-C3P11-08 | `statsuser`, one registered, then discharged | Before: 1 active, 0 inactive. After: 0 active, 1 inactive | `dischargeMovesPatientFromActiveToInactive` |
| TC-C3P11-09 | `lmartin` (only `MANAGE_PATIENTS`) | `AccessDeniedException` identifying `lmartin` | `managePatientsAloneCannotCount` |
| TC-C3P11-10 | Same call as TC-C3P11-09 | One `PATIENT_ACCESS_DENIED` on `patients`, author `lmartin` | `deniedCountIsAuditedOnPatients` |
| TC-C3P11-11 | `statsuser`, success (audit cleared before the call) | Counts returned; no entry in the audit log | `successfulCountIsNotAudited` |

### 2.3 `IPatientRepository.findAll` (in memory)

| ID | Input and precondition | Expected result | JUnit method |
|---|---|---|---|
| TC-C3P11-12 | Empty `InMemoryPatientRepository` | Empty list | `findAllOnEmptyRepositoryGivesEmptyList` |
| TC-C3P11-13 | One active and one discharged patient saved | Both are returned | `findAllReturnsActiveAndInactivePatients` |
| TC-C3P11-14 | Result of `findAll` | Unmodifiable: `add` throws `UnsupportedOperationException`; a later `save` does not change the list already returned | `findAllReturnsUnmodifiableSnapshot` |

## 3. Not covered and not defined

- The existing reads (`getPatient`, `searchPatients`, and the rest of `PatientServiceTest`) are not changed by this patch; they stay covered by the existing 200 tests of the module.
- A requester that is inactive or unknown is decided by `IRoleManagementService.hasPermission`, which is the role service of C1. The fake of this module does not model inactive users for `GENERATE_STATISTICS`, so those cases are not tested here.
- Versions and the entry in `agents/components.md` are outside these tests.
