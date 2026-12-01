# Approved design

The official design class diagrams of each iteration live here as modular PlantUML (`.puml`) files (D-046; `doc/ISO-Project.vpp` was retired after Meeting 9, 22/11/2026, and is preserved in Git history):

- **`doc/design/common/`** holds the single-source-of-truth definitions (`!startsub`/`!endsub`) for shared styling (`_style.puml`), cross-component contracts (`shared-contracts.puml`), and each component's `common` domain/contract types (`C1-common.puml`–`C7-common.puml`).
- **`doc/design/Cn-{client,server}-design.puml`** includes the types it needs via `!includesub common/<file>!<TypeName>` and defines the component's `Presentation` or `server` classes, relationships, and notes.
- **Rendered previews (`.png`):** The Visual Paradigm `.png` exports of `C1` and `UC22-login-communication.png` are kept for Wiki compatibility (`It1`); the previews of `C2`–`C7` have been regenerated from their `.puml` files as those diagrams changed. `.puml` is the single source of truth; whenever a diagram changes or a new iteration (`C6`–`C9`) adds diagrams, generate/update its `.png` preview directly from `.puml` using PlantUML CLI (`plantuml -tpng <file>.puml`, with Graphviz `dot`) or the VS Code / IntelliJ PlantUML extension (*Export Current Diagram*). Every diagram change is reviewed and approved in its pull request (D-008, D-025, D-046).

## Differences from the design
The design diagrams show the design decisions and aligned C1–C3 contracts/domain/service/repository/gateway types;
internal UI wiring and private helpers are omitted so the diagrams stay focused and readable (updated #144 after the
earlier #114/#127 notes). The code is the reference for these omitted details:

| Diagram | The diagram omits / abstracts | The code has | Found in |
|---|---|---|---|
| `C1-client-design.png` | Client startup wiring, navigation panels, and internal Swing state | `Main` launcher, `IU_Welcome` home/navigation screen, and internal Swing fields/listeners inside `IU_Login`, `IU_ManageRoles`, and `IU_Audit` | #144 |
| `C2-client-design.png` | Helper sub-panels inside `IU_ConfigureParameters` and internal Swing state | Package-private `TestTypePanel`, `SchedulePanel`, and `ParameterGroupPanel` (`Operations<T>`, `Adapter<T>`, `InactiveGreyRenderer`) inside `es.uclm.esi.iso2.client.configuration.presentation` | #39, #144 |
| `C2-client-design.png` | Internal helper shared by two tabs of the configuration screen | Package-private `ParameterTabSupport` (table and button wiring and the list of `ParameterGroupPanel` and `SchedulePanel`) inside `es.uclm.esi.iso2.client.configuration.presentation` | #325 |
| `C3-client-design.png` | Internal Swing fields and private form/table helpers in `IU_ManagePatients` | Fields (`requester`, `patients`, `shownRow`) and package-private/private UI helpers (`onNewPatient`, `onSavePatient`, `onSearchRequested`, `changeRow`, `isDirty`, `readForm`) | #144 |
| `C4-client-design.png` | Internal helper shared by the two order screens | Package-private `OrderScreenSupport` (patient search, layout and status messages of `IU_OrderProcedure` and `IU_OrderFollowUp`) inside `es.uclm.esi.iso2.client.orders.presentation` | #325 |
| `C5-client-design.png` | Internal helper shared by the two screens | Package-private `AppointmentScreenSupport` inside `es.uclm.esi.iso2.client.appointments.presentation` (footer and status line shared by `IU_ManageAppointments` and `IU_ManageWaitlist`) | #325 |
| `C7-client-design.png` | Internal helper shared by the two report screens | Package-private `ReportScreenSupport` (form layout and footer of `IU_DiagnosticReports` and `IU_RecordExecution`) inside `es.uclm.esi.iso2.client.reports.presentation` | #325 |
| `C1-server-design.png`, `C2-server-design.png`, `C3-server-design.png` | Private service helpers and injected-dependency constructor signatures | Private validation/authorisation helpers (such as `checkPermission`, `validate`, `saveNew` in `PatientService`) and dependency-injection constructors represented by `«use»` relationships | #144 |
