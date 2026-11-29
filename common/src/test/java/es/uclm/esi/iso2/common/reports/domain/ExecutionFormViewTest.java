package es.uclm.esi.iso2.common.reports.domain;

import static es.uclm.esi.iso2.common.appointments.domain.AppointmentStatus.BOOKED;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import es.uclm.esi.iso2.common.appointments.domain.Appointment;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.patients.domain.Patient;
import es.uclm.esi.iso2.common.patients.domain.Sex;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies the three data sources carried by the UC10 execution form view. */
class ExecutionFormViewTest {
    @Test
    @DisplayName("TC10C-03 exposes the appointment, patient and test type")
    void exposesAppointmentPatientAndTestType() {
        LocalDateTime start = LocalDateTime.of(2026, 11, 29, 10, 0);
        Appointment appointment = new Appointment("A1", "NEED-01", "P1", "T1", "Room 1", "p1", start,
                start.plusMinutes(30), BOOKED);
        Patient patient = new Patient("P1", "HC-01", "", "Test Patient", LocalDate.of(1980, 1, 1),
                Sex.FEMALE, "Address", "600000000", "patient@example.com", true);
        TestType testType = new TestType("T1", "Radiograph", "Imaging", "Room 1", 30, "Preparation", true,
                true, "Check safety", "ROUTINE", false, true);

        ExecutionFormView view = new ExecutionFormView(appointment, patient, testType);

        assertAll(
                () -> assertEquals("A1", view.getAppointment().getAppointmentId()),
                () -> assertEquals(start, view.getAppointment().getStart()),
                () -> assertEquals("P1", view.getPatient().getPatientId()),
                () -> assertEquals("Test Patient", view.getPatient().getFullName()),
                () -> assertEquals("T1", view.getTestType().getId()),
                () -> assertEquals("Check safety", view.getTestType().getSafetyInfo()));
    }
}
