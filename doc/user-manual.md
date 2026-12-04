# User manual (draft)

Manual of the radiodiagnostics application of SESCAM, for the people who use it. It describes what each role can do
with the version on `develop` (4 December 2026). The use cases that are not merged yet are listed at the end and are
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

### 3.2 Admissions staff
| Button | Use case | What you do |
|---|---|---|
| **Manage patients** | UC12 | Search, register and modify patients, and discharge a patient (the patient becomes inactive and the open appointments, waitlist entries and needs are cancelled) |
| **Manage appointments** | UC13 | Book, move and cancel appointments on the schedule |
| **Manage waitlist** | UC15 | Manage the waitlist, the priority tiers and the openings of the calendar |
| **Daily schedule** | UC14 | Prepare the schedule of a day and the worklists |

### 3.3 Physician
| Button | Use case | What you do |
|---|---|---|
| **Order procedure** | UC06 | Order a diagnostic procedure for a patient |
| **Order follow-up** | UC07 | Order periodic follow-up procedures |
| **Record execution** | UC10 | Record how a procedure was performed and document the incidents |
| **Diagnostic reports** | UC09 | Write, edit and review the reports; another physician validates a report, and a validated report only changes with addenda |

### 3.4 Patient
| Button | Use case | What you do |
|---|---|---|
| **My appointments** | UC01 | See, move and cancel your own appointments |
| **Incidents & surveys** | UC04 | Send an incident report and answer a satisfaction survey |

A patient only sees their own data, and the account must be linked to a patient record.

## 4. If something does not work
- **The button is not there:** the role does not have the permission. Ask the administrator (UC18).
- **"Access denied":** the attempt was registered in the audit log. Log in with an account of the right role.
- **A form is rejected:** it shows the reason (for example, a missing field or an end date before the start date);
  correct it and try again.
- **A message says RIS/PACS is not available:** the integration is simulated and may be switched off by the
  administrator (UC20). The operation that needs it cannot finish; try again later.

## 5. Not released yet
These use cases are being built in Iterations 8 to 10 and will be in the next versions of this manual:
UC03 (history of own diagnostic procedures), UC05 (follow-up guidelines and scheduling, client), UC08 (track own
orders), UC02 (notifications and reminders), UC11 (metrics of own orders), UC16 (reports of schedule occupancy) and
UC21 (global statistics and usage reports).
