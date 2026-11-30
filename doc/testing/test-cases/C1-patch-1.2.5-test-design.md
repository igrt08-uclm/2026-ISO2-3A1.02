# Test design · Patch of C1 1.2.5 (#244) – permissions and patient links

Designed by Testing (Adam Gouram) following lesson T.04.

Sources: [issue #244](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/issues/244), the [patch plan](../../plans/C1-patch-1.2.5.md) (Q2–Q8, *State for Adam*, *Cases to cover*) and the C1 rows under *Required D-036 follow-up patches* in the [C6](../../plans/C6-design.md) and [C7](../../plans/C7-design.md) designs.

## 1. Parameters and testing values

| Method | Parameter | Classes and testing values |
|---|---|---|
| Permission reads | Code or seed order | All ten valid codes (TC18S-05). Limit Val.: first, former last, first appended, new last. Check each appended description. |
| Role reads | Seed role | Each of the four roles and its exact list, including absence of clinical permissions from every other role (TC18S-03). |
| Account construction | Constructor, patient ID | Omitted, present, explicitly null (Conjeture). |
| Linked patient lookup | Username, account state, stored ID | Linked active and inactive accounts, existing unlinked account, unknown user, null (Conjeture). |
| Seed reads | Username | Both linked accounts and all three unlinked accounts. |
| Role edits | Operation, target user and role | Administrator assigns an absent role or revokes a present role on a linked account. |

## 2. Combination of the values

Exercise each seed role, permission and account. For lookup, vary one meaningful property at a time: presence of a username, matching account, patient link and active status. For writes, use one actual assignment and one actual revocation with different patient IDs. Read back the stored account after each write.

## 3. Coverage

The new lookup has two single-condition decisions. The null guard is true in TC18S-17 and false in TC18S-13–16 and TC18S-18. The username equality predicate is true for matching accounts and false for the unknown username (TC18S-16), which exhausts the search. TC18S-15 distinguishes a match with a null ID from an absent account. For each single condition the true/false pair covers decision, condition/decision and MC/DC. The patch adds no compound decision. Seed additions, constructor delegation and forwarding the existing ID when copying roles are data changes. TC18S-20/21 exercise the copy through both production entry points.

## 4. Test cases

Each case starts with fresh fixtures. A read-only postcondition refers to the state immediately before the lookup.

| ID | Input and precondition | Expected result | Test method | Postcondition | Source |
|---|---|---|---|---|---|
| TC18S-07 | Fresh repository, `USE_PATIENT_PORTAL` | Seeded permission with description “Use the patient portal: own appointments, incident reports and surveys” | `tc18s07FindsPortalPermission` | Read only | Q2/Q3, Cases to cover |
| TC18S-08 | Fresh repository, `RECORD_EXECUTIONS` | Seeded permission with description “Record procedure executions and document incidents” | `tc18s08FindsExecutionPermission` | Read only | Q2/Q3, Cases to cover |
| TC18S-09 | Fresh repository, `WRITE_REPORTS` | Seeded permission with description “Write, edit and review diagnostic reports” | `tc18s09FindsReportPermission` | Read only | Q2/Q3, Cases to cover |
| TC18S-10 | Five arguments | `getPatientId()` returns `null` | `tc18s10LegacyConstructorHasNoLink` | Constructed account holds the expected link | Q5 |
| TC18S-11 | Six arguments, last is `"P-0001"` | `getPatientId()` returns `"P-0001"` | `tc18s11ConstructorStoresLink` | Constructed account holds the expected link | Q5 |
| TC18S-12 | Six arguments, last is `null` | `getPatientId()` returns `null` | `tc18s12ConstructorAcceptsNullLink` | Constructed account holds the expected link | Q5 |
| TC18S-13 | Seeded service, username `"jfernandez"` | Returns `P-0001` | `tc18s13FindsFirstPatientLink` | Read only | Q6/Q7, Cases to cover |
| TC18S-14 | Seeded service, username `"mgarcia"` | Returns `P-0002` | `tc18s14FindsSecondPatientLink` | Read only | Q6/Q7, Cases to cover |
| TC18S-15 | Seeded service, username `"admin"` | Returns `null` | `tc18s15AccountWithoutLinkReturnsNull` | Read only | Q6/Q7, Cases to cover |
| TC18S-16 | Seeded service, username `"unknown-user"` | Returns `null` | `tc18s16UnknownUsernameReturnsNull` | Read only | Q6/Q7, Cases to cover |
| TC18S-17 | Seeded service, username `null` | Returns `null` | `tc18s17NullUsernameReturnsNull` | Read only | Q6/Q7, Cases to cover |
| TC18S-18 | Inactive fixture linked to `P-0009` | Returns `P-0009` | `tc18s18InactiveAccountKeepsItsLink` | Read only | Q6 |
| TC18S-19 | Seed accounts `admin`, `lmartin`, `pnavarro` | Each stored patient ID is `null` | `tc18s19RemainingSeedUsersHaveNoPatient` | Read only | Q7 |
| TC18S-20 | Admin assigns `PHYSICIAN` to `jfernandez` | PHYSICIAN added | `tc18s20AssignRoleKeepsPatientLink` | Stored link is still `P-0001` | Q4/Q7/Q8 |
| TC18S-21 | Admin revokes `PATIENT` from `mgarcia` | PATIENT removed | `tc18s21RevokeRoleKeepsPatientLink` | Stored link is still `P-0002` | Q4/Q7/Q8 |

Existing cases also exercise the full permission order (`findAllReturnsTheTenPermissionsInOrder`), every permission lookup (TC18S-05), the audit permission at index 4 (TC19S-09a) and all four role lists (TC18S-03). Each reads a fresh repository and leaves its state intact.

## 5. Findings and scope

### Changed expected values

| Test | Old → new | Source |
|---|---|---|
| `findAllReturnsTheSevenPermissionsInOrder` (renamed to `findAllReturnsTheTenPermissionsInOrder`) | 7 → 10. After `MANAGE_APPOINTMENTS`, append `USE_PATIENT_PORTAL`, `RECORD_EXECUTIONS`, `WRITE_REPORTS`, in that order. | #244, State for Adam, Q2 |
| TC19S-09a | List size 7 → 10. `CONSULT_AUDIT` retains fifth position and its description. | #244, State for Adam |
| TC18S-03, PHYSICIAN | `[ORDER_PROCEDURES]` → `[ORDER_PROCEDURES, RECORD_EXECUTIONS, WRITE_REPORTS]` | #244, Q4 |
| TC18S-03, PATIENT | `[]` → `[USE_PATIENT_PORTAL]` | #244, Q4 |

### Defect D-01

getLinkedPatientId throws NullPointerException for an account with no linked patient; expected null, Q6/Q7. TC18S-15 uses the seeded admin account. The expected result remains null.

### Not defined and documentation discrepancy

Blank usernames (empty or whitespace only) have no separate behavior specified by the plan; no assertion is made. Unknown usernames and null input are specified and tested. The plan gives the count as eight twice (Q11 uses “8”; *Cases to cover* uses “eight”). The explicit list in *State for Adam* contains ten permissions, confirmed in #244. Implementation owns the plan correction.
