# Plan – UC03 – Servidor (C6 v1.2.0): historial de procedimientos (#276)

| | |
|---|---|
| **Sub-issue** | #276 · branch `feature/UC03-server` |
| **Use case** | #274 · FR03 · Construction · componente C6 (UC03) |
| **Specification** | issue #276 y reglas D69–D75 de `doc/plans/C6-design.md` (sección UC03) |
| **Design** | `doc/plans/C6-design.md` (UC03) · contratos: `doc/plans/C6-context.md` |
| **Dependencia** | #337 (C7 1.1.1) fusionado antes de empezar código |
| **Plan approved by** | David, 04/12/2026 (sí al plan y a la versión 1.4.0; Q5 y Q8 siguen abiertas) |

Solo plan. Nada de código hasta el sí de David.

## Preguntas y respuestas
- **Q1 – ¿Un plan o dos?** **A (David, vía su asistente):** dos, uno por sub-issue (`UC03-server.md` y `UC03-client.md`).
- **Q2 – ¿Qué versión?** **A (propuesta, pendiente del sí):** `server-c6-portal` **1.4.0-SNAPSHOT**. Comprobado en `develop`: `server/c6-portal` está en `1.3.0-SNAPSHOT`, así que UC03 sería el siguiente MINOR. `agents/components.md` está desfasado (dice UC03 → 1.2.0). Regla 9: hace falta el sí de David antes de tocar el pom.
- **Q3 – ¿Cuándo empieza?** **A:** el servidor espera a que #337 esté fusionado (orden: #346, #347, #349, #350, #337, #351). Mientras tanto, solo plan y contrato.
- **Q4 – ¿Dónde va el contrato?** **A (propuesta):** `common/src/main/java/es/uclm/esi/iso2/common/portal/contracts/`, junto a `IPatientFollowUpService` (patrón de UC04/UC05). Lo crea esta rama; la del cliente se apila sobre ella.
- **Q5 – ¿Nombres de las vistas?** **A (propuesta, David las revisa):** `PatientProcedureSummary` (fila del historial) y `PatientProcedureDetail` (detalle), con el mismo estilo que `PerformedProcedureSummary` y `ValidatedProcedureReport` de #337.
- **Q7 – ¿Quién escribe los casos?** **A:** el asistente de David prepara la tabla de casos desde el diseño y los criterios del issue. Adam escribe los JUnit (regla 17). Este plan no la escribe.
- **Q8 – ¿Asignación?** **A:** #275 y #276 están asignados a **Adam y Javier** (comprobado en GitHub), no a David. Riesgo abierto: David debe acordarlo con ellos (D-041) antes de tocar nada.

## Alcance
- El paciente conectado pide su historial de procedimientos realizados (fecha y hora de la ejecución, descendente).
- Pide el detalle de uno: informe validado, adendas y referencias de imagen.
- Solo con rol `PATIENT` y permiso `USE_PATIENT_PORTAL`. Si falta, rechaza y audita `ACCESS_DENIED`.
- Fuera de alcance: UC05, creación de informes y cambios en C7 (van en #337).

## Contratos que usa
| Contrato | Origen | Uso |
|---|---|---|
| `IPatientProcedureReadService` | #337 (C7) | lista de ejecuciones, informe validado y estudio |
| `PerformedProcedureSummary` | #337 | fila de la lista |
| `ValidatedProcedureReport` | #337 | informe y adendas |
| `IRoleManagementService` | C1, en `develop` | comprobar rol y permiso |
| `IAuditRecorder` | C2, en `develop` | auditoría |
| `getTestType` | C2, en `develop` | nombre del tipo de prueba |

C6 no llama a `IValidatedReportImagingReader`: eso es interno de C7 (#338).

## Clases
| Fichero | Acción | Qué | Paso |
|---|---|---|---|
| `common/src/main/java/es/uclm/esi/iso2/common/portal/contracts/IPatientProcedureHistoryService.java` | crear | `getCompletedProcedureHistory(requester)` y `openProcedure(requester, executionId)` | 2 |
| `common/…/portal/…` vistas `PatientProcedureSummary` y `PatientProcedureDetail` (propuesta, Q5) | crear | vistas sin setters | 2 |
| `server/c6-portal/src/main/java/es/uclm/esi/iso2/server/portal/service/PatientProcedureHistoryService.java` | crear | implementa el contrato | 3, 4 |
| `pom.xml` de `server/c6-portal` y del root (si aplica) | cambiar | versión 1.4.0-SNAPSHOT (Q2, regla 9) | 1 |
| `doc/plans/C6-context.md` | cambiar | línea #276 | 6 |
| tests | crear | **Adam** (regla 17) | 7 |

## Reglas (D69–D75)
- **Auditoría:** `PROCEDURE_HISTORY_ACCESSED` (también si la lista está vacía), `PROCEDURE_ACCESSED` (también si el informe está pendiente), `ACCESS_DENIED`. Sin contenido de informes ni imágenes.
- **Errores:** ID vacío, ajeno, inexistente o no realizado → "Procedure unavailable.". Paciente sin vincular → error de validación.
- **Detalle:** informe pendiente → vacío y sin petición de imágenes. Validado → informe, adendas y referencias. RIS/PACS caído → `imagesUnavailable = true` con el informe visible.

## Pasos (uno a la vez, cada uno con `mvn -B verify` en verde)
1. ✔ (`20b5e46`) **Versión (regla 9):** `server-c6-portal` a 1.4.0-SNAPSHOT según Q2. *Necesita el sí de David.*
2. **Contrato y vistas en `common`:** sin lógica. Comprobación: compila. *Solo cuando David acepte los nombres (Q5).*
3. **Historial:** `getCompletedProcedureHistory` con rol, permiso, paciente vinculado, auditoría, tipo de prueba y orden. Comprobación: verify verde.
4. **Detalle:** `openProcedure` con los tres casos de arriba. Comprobación: verify verde.
5. **Revisión de la rama:** que el contrato quede en `common` para que el cliente se apile. Comprobación: `git diff` limpio.
6. **Contexto:** actualizar la línea #276 de `C6-context.md` (regla 1).
7. **Hand-over a Adam:** notas de estado y casos (tabla que prepara el asistente de David, Q7).

## Riesgos
- **#337 sin fusionar:** bloquea el paso 3.
- **Versiones:** 1.4.0 es propuesta; `agents/components.md` está desfasado y hay que corregirlo en un PR de `docs/`.
- **Asignación (Q8):** #276 es de Adam y Javier; sin acuerdo con David (D-041) no se empieza.
- **Nombres de las vistas:** propuestos, sin aprobar.

## Dependencias
- #337 fusionado antes del paso 3.
- Ninguna de C2 directa para UC03.

## Verificación
- [ ] Criterios de #276 comprobados, cada uno con su test.
- [ ] `mvn -B verify` verde en cada paso.
- [ ] Revisión humana del código generado.

## Estado
- **En curso:** nada.
- **Siguiente paso:** Adam escribe los tests (casos de abajo); después revisión humana y PR (no se hace aquí).
- **Preguntas abiertas:** Q5 (nombres propuestos, pendientes de revisión), Q8 (asignación Adam y Javier).
- **Última actualización:** 04/12/2026, David (sesión de plan UC03).

## Hecho (sesión de implementación)
- Paso 1 (versión 1.4.0-SNAPSHOT): `20b5e46`.
- Pasos 2 a 4: contrato y vistas en `common` (`7347773`), servicio `PatientProcedureHistoryService` con historial y detalle (`933d088`). La clase tiene que implementar los dos métodos para compilar, por eso van en un solo commit.
- Rama apilada sobre `origin/feature/C7-server-patch-1.1.1` (#337), sin esperar su merge (aprobado por David).
- `mvn -B -Pmaintenance verify -pl common,server/c6-portal -am`: BUILD SUCCESS, 0 hallazgos de PMD, CPD y SpotBugs.
- Versión de `common` 1.32.0-SNAPSHOT (common y pom raíz), confirmada por David en esta sesión.

## State for Adam
- Clases a cubrir: `PatientProcedureHistoryService` (`server/c6-portal`), con el contrato `IPatientProcedureHistoryService` y las vistas en `common`.
- Historial: denegado sin permiso `USE_PATIENT_PORTAL` o sin rol `PATIENT` (audita `ACCESS_DENIED`); sin paciente vinculado, error de validación; lista vacía (audita `PROCEDURE_HISTORY_ACCESSED`); orden descendente por fecha.
- Detalle: ejecución ajena, inexistente o no realizada, mensaje "Procedure unavailable." (lo da C7); informe no validado devuelve vacío y no pide imágenes; validado devuelve hallazgos, impresión, adendas y referencias; RIS/PACS caído da `imagesUnavailable = true`.
- Audita `PROCEDURE_ACCESSED` con el ID de ejecución como objetivo, también en el caso pendiente.
- Tests: written by the agent at David's request from `doc/testing/test-cases/UC03-server-test-design.md` (class `PatientProcedureHistoryServiceTest`), one method per case, TC03S-01 to TC03S-20. No test is `@Disabled`: the table was aligned with the code where it differed (null or blank requester is access denied; an unvalidated report gives an empty `Optional`).

**Review of Javier on #379 (05/12/2026):** the views follow the C6 design: `PatientProcedureSummary` (the history row) and `PatientReportAddendum` (`createdAt`, `author`, `text`) in `PatientProcedureDetail`, so the date and the author of each addendum are kept; TC03S-14 now expects "Procedure unavailable." and its fake of C7 gives that text, as the real C7 does (#337); `@return` added to the getters of the views; the Javadoc of `openProcedure` mentions the account without a linked patient.
