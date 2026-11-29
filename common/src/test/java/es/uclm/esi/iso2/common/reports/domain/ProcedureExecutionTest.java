package es.uclm.esi.iso2.common.reports.domain;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies the recorded execution and the request with server-filled values still unset. */
class ProcedureExecutionTest {
    @Test
    @DisplayName("TC10C-01 exposes recorded fields and has no mutators")
    void exposesRecordedFieldsAndHasNoMutators() {
        LocalDateTime executedAt = LocalDateTime.of(2026, 11, 29, 10, 15, 30);

        ProcedureExecution execution = new ProcedureExecution("EXE-0001", "A1", "P1", "T1", "p1", executedAt,
                true, true, false, "Contrast A", "10 mL", true, "Observed reaction");

        assertAll(
                () -> assertEquals("EXE-0001", execution.getExecutionId()),
                () -> assertEquals("A1", execution.getAppointmentId()),
                () -> assertEquals("P1", execution.getPatientId()),
                () -> assertEquals("T1", execution.getTestTypeId()),
                () -> assertEquals("p1", execution.getPhysician()),
                () -> assertEquals(executedAt, execution.getExecutedAt()),
                () -> assertTrue(execution.isPerformed()),
                () -> assertTrue(execution.isSafetyChecked()),
                () -> assertFalse(execution.isConsentChecked()),
                () -> assertEquals("Contrast A", execution.getContrastSubstance()),
                () -> assertEquals("10 mL", execution.getContrastDose()),
                () -> assertTrue(execution.isIncident()),
                () -> assertEquals("Observed reaction", execution.getIncidentDescription()));
        assertFalse(Arrays.stream(ProcedureExecution.class.getMethods())
                .anyMatch(method -> method.getName().startsWith("set")));
        assertFalse(Arrays.stream(ProcedureExecution.class.getFields())
                .anyMatch(field -> !Modifier.isFinal(field.getModifiers())));
    }

    @Test
    @DisplayName("TC10C-02 accepts input without server fields")
    void acceptsInputWithoutServerFields() {
        String appointmentId = "A1";

        ProcedureExecution request = new ProcedureExecution(null, appointmentId, null, null, null, null,
                true, true, true, "Contrast A", "10 mL", false, "");

        assertAll(
                () -> assertNull(request.getExecutionId()),
                () -> assertEquals(appointmentId, request.getAppointmentId()),
                () -> assertNull(request.getPatientId()),
                () -> assertNull(request.getTestTypeId()),
                () -> assertNull(request.getPhysician()),
                () -> assertNull(request.getExecutedAt()),
                () -> assertTrue(request.isPerformed()),
                () -> assertTrue(request.isSafetyChecked()),
                () -> assertTrue(request.isConsentChecked()),
                () -> assertEquals("Contrast A", request.getContrastSubstance()),
                () -> assertEquals("10 mL", request.getContrastDose()),
                () -> assertFalse(request.isIncident()),
                () -> assertEquals("", request.getIncidentDescription()));
    }
}
