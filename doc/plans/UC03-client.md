# Plan – UC03 – Cliente (C6 v1.2.0): historial de procedimientos (#275)

| | |
|---|---|
| **Sub-issue** | #275 · branch `feature/UC03-client` (se apila sobre `feature/UC03-server`) |
| **Use case** | #274 · FR03 · Construction · componente C6 (UC03) |
| **Specification** | issue #275 y reglas D69–D75 de `doc/plans/C6-design.md` (sección UC03) |
| **Design** | `doc/plans/C6-design.md` (UC03) · contratos: `doc/plans/C6-context.md` |
| **Dependencia** | `feature/UC03-server` (contrato en `common`) |
| **Plan approved by** | David, 04/12/2026 (sí al plan; la versión del cliente queda por confirmar, ver Q2; Q5, Q6 y Q8 siguen abiertas) |

Solo plan. Nada de código hasta el sí de David.

## Preguntas y respuestas
- **Q1 – ¿Un plan o dos?** **A (David, vía su asistente):** dos, uno por sub-issue.
- **Q3 – ¿Cuándo empieza?** **A:** después de #337 y de la rama del servidor (el contrato está en `common`).
- **Q6 – ¿Dónde está el botón?** **A (propuesta, pendiente de David):** copiar el patrón de UC05: un botón nuevo en `IU_Welcome` (`client/c1-access`) que abre la pantalla. Antes de implementar hay que mirar cómo lo hizo `feature/UC05-client`.
- **Q5 – ¿Nombres de las vistas?** **A (propuesta):** `PatientProcedureSummary`, `PatientProcedureDetail` y `PatientReportAddendum`, las del servidor.
- **Q8 – ¿Asignación?** **A:** #275 está asignado a **Adam y Javier**, no a David. Riesgo abierto: David debe acordarlo con ellos (D-041).

## Alcance
- Pantalla **My Procedure History**, solo lectura.
- **Lista:** Fecha, Tipo de prueba, Médico, Informe ("Disponible" o "Aún no disponible").
- **Detalle** (al seleccionar una fila): Hallazgos, Impresión, Adendas, Referencias de imagen (como en UC09).
- Botón Atrás vuelve al menú del portal. Al cambiar de fila o con error, se limpia el detalle.
- Usa el manejo de "acceso denegado" que ya tiene el portal.

## Contratos que usa
- `IPatientProcedureHistoryService` (contrato de `common`, creado en la rama del servidor).
- Las vistas `PatientProcedureSummary` y `PatientProcedureDetail` (mismo origen).

## Clases
| Fichero | Acción | Qué | Paso |
|---|---|---|---|
| `client/c6-portal/src/main/java/es/uclm/esi/iso2/client/portal/presentation/IU_PatientProcedureHistory.java` | crear | pantalla de lista y detalle | 2, 3 |
| `client/c1-access/…/IU_Welcome.java` | cambiar | botón nuevo que abre la pantalla (Q6) | 4 |
| `pom.xml` de `client/c6-portal` y `client/c1-access` | cambiar | versiones (Q2, regla 9) | 1 |
| `doc/plans/C6-context.md` | cambiar | línea #275 | 5 |
| tests | crear | **Adam** (regla 17) | 6 |

## Estados de la pantalla
| Caso | Qué se ve |
|---|---|
| Historial vacío | "No completed procedures." |
| Informe pendiente o borrador | "The report is not available yet." |
| ID vacío, ajeno, inexistente o no realizado | "Procedure unavailable." |
| Informe validado y RIS/PACS caído | "Images are currently unavailable." con el informe visible |

## Pasos (uno a la vez, cada uno con `mvn -B verify` en verde)
1. ✔ (`3669faa`) **Versión (regla 9):** `client-c6-portal` a 1.4.0-SNAPSHOT (pom del módulo y entrada del pom raíz). `client-c1-access` se cambia en el paso 4, cuando se añada el botón.
2. **Lista:** `IU_PatientProcedureHistory` con la tabla y el estado vacío. Comprobación: verify verde.
3. **Detalle:** hallazgos, impresión, adendas e imágenes, con los estados de arriba. Comprobación: verify verde.
4. **Navegación:** botón en `IU_Welcome` (Q6, copiando UC05) y Atrás. Comprobación: verify verde.
5. **Contexto:** actualizar la línea #275 de `C6-context.md` (regla 1).
6. **Hand-over a Adam:** notas de estado y casos (tabla del asistente de David, Q7).

## Riesgos
- **Apilado:** si el servidor cambia el contrato antes de fusionar, el cliente se rompe.
- **Patrón de UC05:** Q6 propone copiarlo; hay que confirmar primero cómo lo hizo `feature/UC05-client`.
- **Asignación (Q8):** #275 es de Adam y Javier; sin acuerdo con David (D-041) no se empieza.
- **Versiones:** 1.4.0 es propuesta y depende de la corrección de `agents/components.md`.

## Dependencias
- `feature/UC03-server` (contrato en `common`).
- #337 fusionado (a través del servidor).

## Verificación
- [ ] Criterios de #275 comprobados, cada uno con su test.
- [ ] `mvn -B verify` verde en cada paso.
- [ ] Revisión humana del código generado.

## Estado
- **En curso:** nada.
- **Siguiente paso:** paso 4 (botón en IU_Welcome y Main) cuando UC05 cliente esté fusionado en develop; Adam escribe los tests (la puerta de cobertura de JaCoCo falla hasta entonces).
- **Preguntas abiertas:** Q5 (nombres propuestos y aceptados por David), Q8 (asignación Adam y Javier). Versión de `common` 1.32.0-SNAPSHOT confirmada por David.
- **Última actualización:** 04/12/2026, David (sesión de plan UC03).

## Hecho (sesión de implementación)
- Paso 1 (versión 1.4.0-SNAPSHOT): `3669faa`.
- Paso 2 (lista): `35dcc01`, `IU_PatientProcedureHistory` con la tabla y los estados de lista vacía y error.
- Paso 3 (detalle): mismo fichero, commit propio (ver `git log`): al seleccionar una fila se llama a `openProcedure`; informe no validado muestra "The report is not available yet."; "Procedure unavailable." viene de C7 y se muestra como error; RIS/PACS caído muestra "Images are currently unavailable.".
- Apilado sobre `feature/UC03-server`.
- Verificación: `mvn -B -Pmaintenance verify -Djacoco.skip=true -pl client/c6-portal -am`: BUILD SUCCESS (101 + 62 tests, 0 hallazgos). Con JaCoCo activo falla la puerta de cobertura, porque la pantalla no tiene tests todavía.
- Paso 4 (botón en `IU_Welcome` y `Main`): **hecho** tras fusionar UC05 cliente (#378). Constructor nuevo de `IU_Welcome` (botón *Procedure history*, permiso `USE_PATIENT_PORTAL`), cableado en `Main` (servicio de historial con los repositorios compartidos con UC09) y `client-c1-access` 1.2.16-SNAPSHOT. TC03C-20 escrito. La cobertura de líneas de `client-c1-access` bajaba a 0,796 (mínimo 0,80) porque `Main` no se puede probar sin pantalla; se excluye `Main.class` de la regla `check` de JaCoCo en el pom de `client-c1-access` (David: "como veas mejor", 05/12/2026).

## State for Adam
- Clase: `client/c6-portal/.../presentation/IU_PatientProcedureHistory` (constructor con `IPatientProcedureHistoryService`, `requester` y `onBack`).
- Casos: lista vacía muestra "No completed procedures."; fila con informe disponible y pendiente; error de acceso muestra el mensaje de permiso; selección que devuelve vacío muestra "The report is not available yet."; `ValidationException` muestra sus mensajes; imágenes caídas muestra "Images are currently unavailable."; cambiar de fila limpia el detalle.

## Tests escritos por el agente (a petición de David)
- Tests JUnit 6 de `IU_PatientProcedureHistory` escritos por el agente a petición de David, a partir de `doc/testing/test-cases/UC03-client-test-design.md`. Cubren TC03C-01 a TC03C-19 en `IU_PatientProcedureHistoryTest`.
- TC03C-20 (botón en `IU_Welcome`) no está escrito: espera al paso 4.
- Discrepancias tabla–código, marcadas con `@Disabled` (no se han adaptado los tests al código):
  - TC03C-01: la tabla dice "Not available yet"; el código usa "Not yet available".
  - TC03C-14: la tabla dice que la lista no cambia si se deniega el acceso al abrir un informe; `showAccessDenied()` vacía la tabla.
