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
- **Q5 – ¿Nombres de las vistas?** **A (propuesta):** `PatientProcedureHistoryEntry` y `PatientProcedureDetail`, las del servidor.
- **Q8 – ¿Asignación?** **A:** #275 está asignado a **Adam y Javier**, no a David. Riesgo abierto: David debe acordarlo con ellos (D-041).

## Alcance
- Pantalla **My Procedure History**, solo lectura.
- **Lista:** Fecha, Tipo de prueba, Médico, Informe ("Disponible" o "Aún no disponible").
- **Detalle** (al seleccionar una fila): Hallazgos, Impresión, Adendas, Referencias de imagen (como en UC09).
- Botón Atrás vuelve al menú del portal. Al cambiar de fila o con error, se limpia el detalle.
- Usa el manejo de "acceso denegado" que ya tiene el portal.

## Contratos que usa
- `IPatientProcedureHistoryService` (contrato de `common`, creado en la rama del servidor).
- Las vistas `PatientProcedureHistoryEntry` y `PatientProcedureDetail` (mismo origen).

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
- **Siguiente paso:** David da el sí al plan y a las versiones, y acuerda con Adam y Javier (Q8).
- **Preguntas abiertas:** Q2, Q5, Q6, Q8.
- **Última actualización:** 04/12/2026, David (sesión de plan UC03).
