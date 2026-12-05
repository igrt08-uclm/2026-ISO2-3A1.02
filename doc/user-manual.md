# User manual (draft)

Manual of the radiodiagnostics application of SESCAM, for the people who use it. It describes what each role can do
with the version on `develop` (5 December 2026). The use cases that are not merged yet are listed at the end and are
added when they are released (v1.0.0, 15 December 2026).

## 1. Start the application
1. Install Java 21 and Maven, and open a terminal in the folder of the project.
2. Build and start it:

   ```bash
   mvn -B install -DskipTests
   mvn -B -pl client/c1-access exec:java -Dexec.mainClass=es.uclm.esi.iso2.client.Main
   ```

3. A desktop window opens. The data is kept in memory, so everything starts from zero each time the application is
   opened (D-016, D-030).

## 2. Log in (UC22)
Write the user name and the password and press the login button. The accounts of the demo are defined in
`AuthenticatorSystemSimulator` (it simulates the login system of the hospital). Each account has a role:

| User | Role | What it is for |
|---|---|---|
| `admin` | System administrator | Configures and manages the system |
| `mgarcia` | Physician and patient | Orders and reviews tests; also uses the patient portal for their own record |
| `lmartin` | Admissions staff | Registers patients and manages appointments |
| `jfernandez` | Patient | Uses the patient portal |
| `pnavarro` | Physician (inactive account) | An account that is switched off: it shows what happens with an inactive user |

After logging in, the welcome screen shows **only the buttons that the role can use**. **Log out** closes the session.
Every access to clinical data and every denied attempt is registered in the audit log.

## 3. What each role can do

### 3.1 System administrator
| Button | Use case | What you do |
|---|---|---|
| **Manage roles** | UC18 | Assign roles to users and permissions to roles |
| **View audit log** | UC19 | Consult the activity of the system, newest first |
| **Configure system** | UC17 | Maintain the exam catalogue (test types, rooms, schedules) and the other parameters |
| **Configure integrations** | UC20 | Configure the connections with the other hospital systems (RIS/PACS and others) |
| **Global statistics** | UC21 | See totals for a period: patients, orders, appointments by state, executed procedures, validated reports, logins and actions by role and type |

### 3.2 Admissions staff
| Button | Use case | What you do |
|---|---|---|
| **Manage patients** | UC12 | Search, register and modify patients, and discharge a patient (the patient becomes inactive and the open appointments, waitlist entries and needs are cancelled) |
| **Manage appointments** | UC13 | Book, move and cancel appointments on the schedule |
| **Manage waitlist** | UC15 | Manage the waitlist, the priority tiers and the openings of the calendar |
| **Daily schedule** | UC14 | Prepare the schedule of a day and the worklists |
| **Operational Reports** | UC16 | See schedule occupancy by test type and room, waiting times and cancellations for a period |

### 3.3 Physician
| Button | Use case | What you do |
|---|---|---|
| **Order procedure** | UC06 | Order a diagnostic procedure for a patient |
| **Order follow-up** | UC07 | Order periodic follow-up procedures |
| **Record execution** | UC10 | Record how a procedure was performed and document the incidents |
| **Diagnostic reports** | UC09 | Write, edit and review the reports; another physician validates a report, and a validated report only changes with addenda |
| **My Orders & Schedules** | UC08 | Follow your own orders and their schedule |
| **My Order Metrics** | UC11 | See metrics for your own orders over a period: orders, waiting time, resource use and follow-up adherence |

### 3.4 Patient
| Button | Use case | What you do |
|---|---|---|
| **My appointments** | UC01 | See, move and cancel your own appointments |
| **Incidents & surveys** | UC04 | Send an incident report and answer a satisfaction survey |
| **My Follow-ups** | UC05 | See your follow-up plans and pending scheduling needs |
| **Procedure history** | UC03 | See the history of your own diagnostic procedures |
| **My notifications** | UC02 | Read the notifications and reminders sent to you |

A patient only sees their own data, and the account must be linked to a patient record.

## 4. If something does not work
- **The button is not there:** the role does not have the permission. Ask the administrator (UC18).
- **"Access denied":** the attempt was registered in the audit log. Log in with an account of the right role.
- **A form is rejected:** it shows the reason (for example, a missing field or an end date before the start date);
  correct it and try again.
- **A date is rejected on a statistics screen:** write dates as `dd/MM/yyyy`. A wrong format shows an error.
- **A message says RIS/PACS is not available:** the integration is simulated and may be switched off by the
  administrator (UC20). The operation that needs it cannot finish; try again later.

## 5. Not released yet
UC05, UC11, UC16 and UC21 are already on `develop`. The following use cases will appear when their pull requests are merged:

- UC03 (history of own diagnostic procedures), [#379](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/379) and [#386](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/386).
- UC08 (track own orders), [#380](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/380).
- UC02 (notifications and reminders), [#382](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/382) and [#387](https://github.com/igrt08-uclm/2026-ISO2-3A1.02/pull/387).
