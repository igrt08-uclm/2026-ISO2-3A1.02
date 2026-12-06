# User manual

Manual of the radiodiagnostics application of SESCAM, for the people who use it. It describes what each role can do
in version `v1.0.0` (all 22 use cases, UC01–UC22).

## 1. Start the application
1. Install Java 21 and get the file `radiodiagnostics-x.y.z.jar` (`x.y.z` is the version of the application). To build
   it from the source code you also need Maven: run `mvn -B package` in the folder of the project, and the file is
   created in `client/c1-access/target/`.
2. Open a terminal in the folder of the file and start it:

   ```bash
   java -jar radiodiagnostics-x.y.z.jar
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
| **Global Statistics** | UC21 | See totals for a period: patients, orders, appointments by state, executed procedures, validated reports, logins and actions by role and type |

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
| **Diagnostic reports** | UC09 | Write, edit and review the reports; another physician validates a report, and a validated report only changes with addenda *(in the demo accounts, `mgarcia` is the only active physician because `pnavarro` is inactive; to try validation by a second physician, `admin` first assigns the `PHYSICIAN` role to another account in **Manage roles**)* |
| **My Orders & Schedules** | UC08 | Follow your own orders and their schedule |
| **My Order Metrics** | UC11 | See metrics for your own orders over a period: orders, waiting time, resource use and follow-up adherence |

### 3.4 Patient
| Button | Use case | What you do |
|---|---|---|
| **My appointments** | UC01 | See your own appointments, confirm them, request a reschedule or cancel them (the admissions staff move the appointment) |
| **Incidents & surveys** | UC04 | Send an incident report and answer a satisfaction survey |
| **My Follow-ups** | UC05 | See your follow-up plans and pending scheduling needs |
| **My Procedure History** | UC03 | See the history of your own diagnostic procedures |
| **My notifications** | UC02 | Read the notifications and reminders sent to you |

A patient only sees their own data, and the account must be linked to a patient record.

## 4. If something does not work
- **The button is not there:** the role does not have the permission. Ask the administrator (UC18).
- **"Access denied":** the attempt was registered in the audit log. Log in with an account of the right role.
- **A form is rejected:** it shows the reason (for example, a missing field or an end date before the start date);
  correct it and try again.
- **A date is rejected on a statistics screen:** write dates as `dd/MM/yyyy`. A wrong format shows an error.
- **A message says the study images could not be loaded from RIS/PACS (or RIS/PACS is not available):** the
  integration is simulated and may be switched off by the administrator (UC20). In **Diagnostic reports** (UC09),
  images cannot be loaded while RIS/PACS is disabled (you can still save a draft without images); re-enable the
  integration in **Configure integrations** and try again.
