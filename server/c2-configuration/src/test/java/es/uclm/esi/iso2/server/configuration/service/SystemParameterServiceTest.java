package es.uclm.esi.iso2.server.configuration.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.configuration.contracts.ITestTypeReader;
import es.uclm.esi.iso2.common.configuration.domain.AppointmentPolicy;
import es.uclm.esi.iso2.common.configuration.domain.Priority;
import es.uclm.esi.iso2.common.configuration.domain.Protocol;
import es.uclm.esi.iso2.common.configuration.domain.Schedule;
import es.uclm.esi.iso2.common.configuration.domain.TestType;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.configuration.persistence.InMemoryConfigurationRepository;
import es.uclm.esi.iso2.server.configuration.service.RecordingAuditRecorder.AuditEntry;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of {@link SystemParameterService} (UC17 server, #40). Each test names the case of the test design
 * (TC17S-xx) that it checks. The service uses empty in-memory repositories, a fake of the role management of C1 and
 * a recording audit, so every test starts from the same state. A test type must name a priority that exists (Q9), so
 * the tests that save one first save the priority {@code URGENT} as part of their arrange step.
 */
@DisplayName("SystemParameterService")
class SystemParameterServiceTest {
    private static final String ADMIN = "admin";
    private static final String PHYSICIAN = "mgarcia";
    private static final String INACTIVE = "pnavarro";
    private static final String UNKNOWN = "nobody";
    private static final Set<DayOfWeek> WEEKDAYS = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);

    private RecordingAuditRecorder audit;
    private SystemParameterService service;

    @BeforeEach
    void setUp() {
        audit = new RecordingAuditRecorder();
        service = new SystemParameterService(new FakeRoleManagementService(), audit);
    }

    /** The valid test type of the test design. */
    private static TestType headCt() {
        return testType("CT-HEAD", 20);
    }

    private static TestType testType(String id, int durationMinutes) {
        return testType(id, durationMinutes, "URGENT");
    }

    private static TestType testType(String id, int durationMinutes, String priority) {
        return new TestType(id, "Head CT", "CT", "Room CT-1", durationMinutes, "Fast for 4 hours", true, true,
                "Ask about allergies to contrast", priority, false, true);
    }

    /** Saves the priority that the valid test type uses, so that it can be created (Q9). */
    private void saveUrgentPriority() throws Exception {
        service.savePriority(ADMIN, new Priority("URGENT", "Urgent", "Hours", true));
    }

    private static Schedule schedule(LocalTime start, LocalTime end) {
        return new Schedule("Room CT-1", WEEKDAYS, start, end, true);
    }

    @Nested
    @DisplayName("Permission")
    class PermissionTests {

        @Test
        @DisplayName("TC17S-01: the administrator can read every group and the reads are not audited")
        void administratorReadsEveryGroupWithoutAudit() {
            assertAll(
                    () -> assertTrue(service.getTestTypes(ADMIN).isEmpty()),
                    () -> assertTrue(service.getProtocols(ADMIN).isEmpty()),
                    () -> assertTrue(service.getSchedules(ADMIN).isEmpty()),
                    () -> assertTrue(service.getAppointmentPolicies(ADMIN).isEmpty()),
                    () -> assertTrue(service.getPriorities(ADMIN).isEmpty()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        @Test
        @DisplayName("TC17S-02: an active user without CONFIGURE_SYSTEM cannot create, and the denial is audited")
        void userWithoutPermissionIsDeniedAndAudited() {
            // Act
            assertThrows(AccessDeniedException.class, () -> service.createTestType(PHYSICIAN, headCt()));

            // Assert
            assertAll(
                    () -> assertTrue(service.getTestTypes(ADMIN).isEmpty()),
                    () -> assertEquals(List.of(new AuditEntry(PHYSICIAN, "PARAMETER_ACCESS_DENIED", "TEST_TYPE")),
                            audit.entries()));
        }

        @Test
        @DisplayName("TC17S-03: an inactive user is denied even if he has CONFIGURE_SYSTEM")
        void inactiveUserIsDenied() {
            assertThrows(AccessDeniedException.class, () -> service.getTestTypes(INACTIVE));
        }

        @Test
        @DisplayName("TC17S-04: an unknown user is denied, and the audit names the group")
        void unknownUserIsDenied() {
            // Act
            assertThrows(AccessDeniedException.class,
                    () -> service.saveProtocol(UNKNOWN, new Protocol("P1", "Protocol", "", true)));

            // Assert
            assertEquals(List.of(new AuditEntry(UNKNOWN, "PARAMETER_ACCESS_DENIED", "PROTOCOL")), audit.entries());
        }

        @Test
        @DisplayName("TC17S-05: a null requester is denied without any other exception")
        void nullRequesterIsDenied() {
            assertThrows(AccessDeniedException.class, () -> service.getPriorities(null));
        }

        @Test
        @DisplayName("TC17S-06: every operation of every group checks the permission")
        void everyOperationChecksThePermission() {
            // Arrange: one call per operation, all made by the physician
            List<Executable> calls = List.of(
                    () -> service.getTestTypes(PHYSICIAN),
                    () -> service.getTestType(PHYSICIAN, "CT-HEAD"),
                    () -> service.createTestType(PHYSICIAN, headCt()),
                    () -> service.updateTestType(PHYSICIAN, "CT-HEAD", headCt()),
                    () -> service.deactivateTestType(PHYSICIAN, "CT-HEAD"),
                    () -> service.getProtocols(PHYSICIAN),
                    () -> service.saveProtocol(PHYSICIAN, new Protocol("P1", "Protocol", "", true)),
                    () -> service.deactivateProtocol(PHYSICIAN, "P1"),
                    () -> service.getSchedules(PHYSICIAN),
                    () -> service.saveSchedule(PHYSICIAN, schedule(LocalTime.of(8, 0), LocalTime.of(15, 0))),
                    () -> service.deactivateSchedule(PHYSICIAN, "Room CT-1"),
                    () -> service.getAppointmentPolicies(PHYSICIAN),
                    () -> service.saveAppointmentPolicy(PHYSICIAN, new AppointmentPolicy("A1", "Policy", "", true)),
                    () -> service.deactivateAppointmentPolicy(PHYSICIAN, "A1"),
                    () -> service.getPriorities(PHYSICIAN),
                    () -> service.savePriority(PHYSICIAN, new Priority("URGENT", "Urgent", "", true)),
                    () -> service.deactivatePriority(PHYSICIAN, "URGENT"));

            // Act and assert
            for (Executable call : calls) {
                assertThrows(AccessDeniedException.class, call);
            }
            List<String> groups = audit.entries().stream().map(AuditEntry::targetResource).distinct().toList();
            assertAll(
                    () -> assertEquals(calls.size(), audit.entries().size()),
                    () -> assertEquals(List.of("TEST_TYPE", "PROTOCOL", "SCHEDULE", "APPOINTMENT_POLICY", "PRIORITY"),
                            groups));
        }

        @Test
        @DisplayName("TC17S-07: a denial leaves nothing behind, so the administrator can do the same right after")
        void denialLeavesNothingBehind() throws Exception {
            // Arrange
            saveUrgentPriority();
            assertThrows(AccessDeniedException.class, () -> service.createTestType(PHYSICIAN, headCt()));

            // Act
            TestType created = service.createTestType(ADMIN, headCt());

            // Assert
            assertEquals("CT-HEAD", created.getId());
        }
    }

    @Nested
    @DisplayName("Test types")
    class TestTypeTests {

        @Test
        @DisplayName("TC17S-08: the administrator creates a valid test type, which is saved and audited")
        void createValidTestType() throws Exception {
            // Arrange
            saveUrgentPriority();

            // Act
            TestType created = service.createTestType(ADMIN, headCt());

            // Assert
            assertAll(
                    () -> assertEquals("CT-HEAD", created.getId()),
                    () -> assertSame(created, service.getTestType(ADMIN, "CT-HEAD")),
                    () -> assertEquals(1, service.getTestTypes(ADMIN).size()),
                    () -> assertEquals(List.of(
                            new AuditEntry(ADMIN, "PARAMETER_CREATED", "PRIORITY:URGENT"),
                            new AuditEntry(ADMIN, "PARAMETER_CREATED", "TEST_TYPE:CT-HEAD")), audit.entries()));
        }

        @Test
        @DisplayName("TC17S-09: all the validation errors are returned together and nothing is saved")
        void allValidationErrorsTogether() throws Exception {
            // Arrange
            TestType empty = new TestType("", "", "", "", 0, null, false, false, null, "", false, true);

            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.createTestType(ADMIN, empty));

            // Assert
            assertAll(
                    () -> assertEquals(6, error.getErrors().size()),
                    () -> assertTrue(error.getErrors().contains("The duration must be greater than zero")),
                    () -> assertTrue(service.getTestTypes(ADMIN).isEmpty()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        @Test
        @DisplayName("TC17S-10: a field made only of spaces counts as empty")
        void blankFieldsCountAsEmpty() {
            // Arrange
            TestType blank = new TestType("   ", "   ", "   ", "   ", 20, null, false, false, null, "   ", false, true);

            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.createTestType(ADMIN, blank));

            // Assert: id, name, modality, room and priority
            assertEquals(5, error.getErrors().size());
        }

        @ParameterizedTest(name = "duration {0} is rejected")
        @ValueSource(ints = {0, -1})
        @DisplayName("TC17S-11: a duration of zero or less is rejected")
        void nonPositiveDurationIsRejected(int duration) throws Exception {
            // Arrange
            saveUrgentPriority();

            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.createTestType(ADMIN, testType("CT-HEAD", duration)));

            // Assert
            assertEquals(List.of("The duration must be greater than zero"), error.getErrors());
        }

        @Test
        @DisplayName("TC17S-11: a duration of one minute, the lowest valid value, is accepted")
        void durationOfOneMinuteIsAccepted() throws Exception {
            // Arrange
            saveUrgentPriority();

            // Act and assert
            assertEquals(1, service.createTestType(ADMIN, testType("CT-HEAD", 1)).getDurationMinutes());
        }

        @Test
        @DisplayName("TC17S-12: a duplicated id is rejected and the first test type does not change")
        void duplicatedIdIsRejected() throws Exception {
            // Arrange
            saveUrgentPriority();
            TestType first = service.createTestType(ADMIN, headCt());

            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.createTestType(ADMIN, testType("CT-HEAD", 45)));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("A test type with the id CT-HEAD already exists"), error.getErrors()),
                    () -> assertSame(first, service.getTestType(ADMIN, "CT-HEAD")));
        }

        @Test
        @DisplayName("TC17S-13: a null test type is rejected")
        void nullTestTypeIsRejected() {
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.createTestType(ADMIN, null));
            assertEquals(List.of("The test type is required"), error.getErrors());
        }

        @Test
        @DisplayName("TC17S-14: an existing test type is updated and the change is audited")
        void updateExistingTestType() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());

            // Act
            service.updateTestType(ADMIN, "CT-HEAD", testType("CT-HEAD", 30));

            // Assert
            assertAll(
                    () -> assertEquals(30, service.getTestType(ADMIN, "CT-HEAD").getDurationMinutes()),
                    () -> assertEquals(new AuditEntry(ADMIN, "PARAMETER_UPDATED", "TEST_TYPE:CT-HEAD"),
                            audit.entries().get(2)));
        }

        @Test
        @DisplayName("TC17S-15: the id of a test type cannot be changed")
        void idCannotBeChanged() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());

            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.updateTestType(ADMIN, "CT-HEAD", testType("CT-NEW", 20)));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("The id of a test type cannot be changed"), error.getErrors()),
                    () -> assertEquals(20, service.getTestType(ADMIN, "CT-HEAD").getDurationMinutes()));
        }

        @Test
        @DisplayName("TC17S-16: reading or updating an id that does not exist, or a null id, is rejected")
        void unknownOrNullIdIsRejected() {
            assertAll(
                    () -> assertEquals(List.of("There is no test type with the id NOPE"),
                            assertThrows(ValidationException.class, () -> service.getTestType(ADMIN, "NOPE"))
                                    .getErrors()),
                    () -> assertThrows(ValidationException.class,
                            () -> service.updateTestType(ADMIN, "NOPE", testType("NOPE", 20))),
                    () -> assertThrows(ValidationException.class, () -> service.getTestType(ADMIN, null)));
        }

        @Test
        @DisplayName("TC17S-34: creating a test type whose priority does not exist is rejected and nothing is saved")
        void createWithUnknownPriorityIsRejected() throws Exception {
            // Arrange
            saveUrgentPriority();

            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.createTestType(ADMIN, testType("CT-HEAD", 20, "XYZ")));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("The priority XYZ does not exist"), error.getErrors()),
                    () -> assertTrue(service.getTestTypes(ADMIN).isEmpty()),
                    () -> assertEquals(List.of(new AuditEntry(ADMIN, "PARAMETER_CREATED", "PRIORITY:URGENT")),
                            audit.entries()));
        }

        @Test
        @DisplayName("TC17S-34: with no priorities saved, the valid test type is rejected (URGENT does not exist)")
        void createWithoutAnyPriorityIsRejected() {
            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.createTestType(ADMIN, headCt()));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("The priority URGENT does not exist"), error.getErrors()),
                    () -> assertTrue(service.getTestTypes(ADMIN).isEmpty()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        @Test
        @DisplayName("TC17S-34: an update with a priority that does not exist is rejected and changes nothing")
        void updateWithUnknownPriorityIsRejected() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());

            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.updateTestType(ADMIN, "CT-HEAD", testType("CT-HEAD", 30, "XYZ")));

            // Assert
            TestType stored = service.getTestType(ADMIN, "CT-HEAD");
            assertAll(
                    () -> assertEquals(List.of("The priority XYZ does not exist"), error.getErrors()),
                    () -> assertEquals("URGENT", stored.getPriority()),
                    () -> assertEquals(20, stored.getDurationMinutes()),
                    () -> assertFalse(audit.entries().stream().anyMatch(e -> e.action().equals("PARAMETER_UPDATED"))));
        }

        @Test
        @DisplayName("TC17S-34: a test type can be created and updated with another priority that exists")
        void existingPriorityIsAccepted() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.savePriority(ADMIN, new Priority("ROUTINE", "Routine", "Weeks", true));
            service.createTestType(ADMIN, testType("CT-HEAD", 20, "ROUTINE"));

            // Act
            service.updateTestType(ADMIN, "CT-HEAD", testType("CT-HEAD", 20, "URGENT"));

            // Assert
            assertEquals("URGENT", service.getTestType(ADMIN, "CT-HEAD").getPriority());
        }

        @Test
        @DisplayName("TC17S-34: an existing test type can still be updated with its deactivated priority (Q9)")
        void deactivatedPriorityIsAccepted() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());
            service.deactivatePriority(ADMIN, "URGENT");

            // Act
            service.updateTestType(ADMIN, "CT-HEAD", testType("CT-HEAD", 30));

            // Assert
            assertAll(
                    () -> assertEquals(30, service.getTestType(ADMIN, "CT-HEAD").getDurationMinutes()),
                    () -> assertEquals("URGENT", service.getTestType(ADMIN, "CT-HEAD").getPriority()),
                    () -> assertFalse(service.getPriorities(ADMIN).get(0).isActive()));
        }

        @Test
        @DisplayName("TC17S-35: a new test type with a deactivated priority is rejected and nothing is saved (F-20)")
        void newTestTypeWithDeactivatedPriorityIsRejected() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.deactivatePriority(ADMIN, "URGENT");
            int auditEntriesBefore = audit.entries().size();

            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.createTestType(ADMIN, testType("CT-NECK", 25)));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("The priority URGENT is deactivated"), error.getErrors()),
                    () -> assertTrue(service.getTestTypes(ADMIN).isEmpty()),
                    () -> assertEquals(auditEntriesBefore, audit.entries().size()));
        }

        @Test
        @DisplayName("TC17S-35: a new test type with another active priority is still accepted")
        void newTestTypeWithActivePriorityIsAccepted() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.savePriority(ADMIN, new Priority("ROUTINE", "Routine", "", true));
            service.deactivatePriority(ADMIN, "URGENT");

            // Act
            service.createTestType(ADMIN, testType("CT-NECK", 25, "ROUTINE"));

            // Assert
            assertEquals("ROUTINE", service.getTestType(ADMIN, "CT-NECK").getPriority());
        }

        @Test
        @DisplayName("TC17S-34: an empty priority only gets the error that it is required")
        void emptyPriorityOnlyGetsRequired() {
            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.createTestType(ADMIN, testType("CT-HEAD", 20, "")));

            // Assert
            assertEquals(List.of("The priority is required"), error.getErrors());
        }
    }

    @Nested
    @DisplayName("Protocols, schedules, appointment policies and priorities")
    class OtherGroupTests {

        @Test
        @DisplayName("TC17S-17: protocols, policies and priorities are saved and audited with their group")
        void saveSimpleEntries() throws Exception {
            // Act
            service.saveProtocol(ADMIN, new Protocol("P1", "Protocol", "Steps", true));
            service.saveAppointmentPolicy(ADMIN, new AppointmentPolicy("A1", "Policy", "Rule", true));
            service.savePriority(ADMIN, new Priority("URGENT", "Urgent", "Hours", true));

            // Assert
            assertAll(
                    () -> assertEquals(1, service.getProtocols(ADMIN).size()),
                    () -> assertEquals(1, service.getAppointmentPolicies(ADMIN).size()),
                    () -> assertEquals(1, service.getPriorities(ADMIN).size()),
                    () -> assertEquals(List.of(
                            new AuditEntry(ADMIN, "PARAMETER_CREATED", "PROTOCOL:P1"),
                            new AuditEntry(ADMIN, "PARAMETER_CREATED", "APPOINTMENT_POLICY:A1"),
                            new AuditEntry(ADMIN, "PARAMETER_CREATED", "PRIORITY:URGENT")), audit.entries()));
        }

        @Test
        @DisplayName("TC17S-18: saving again the same id replaces the entry and is audited as an update")
        void saveAgainReplaces() throws Exception {
            // Arrange
            service.saveProtocol(ADMIN, new Protocol("P1", "Old name", "", true));

            // Act
            service.saveProtocol(ADMIN, new Protocol("P1", "New name", "", true));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("New name"),
                            service.getProtocols(ADMIN).stream().map(Protocol::getName).toList()),
                    () -> assertEquals(new AuditEntry(ADMIN, "PARAMETER_UPDATED", "PROTOCOL:P1"),
                            audit.entries().get(1)));
        }

        @Test
        @DisplayName("TC17S-19: a protocol, policy or priority without id and name, or null, is rejected")
        void simpleEntriesWithoutIdOrNameAreRejected() {
            assertAll(
                    () -> assertEquals(2, assertThrows(ValidationException.class,
                            () -> service.saveProtocol(ADMIN, new Protocol("", " ", null, true))).getErrors().size()),
                    () -> assertEquals(2, assertThrows(ValidationException.class,
                            () -> service.saveAppointmentPolicy(ADMIN, new AppointmentPolicy(null, "", null, true)))
                            .getErrors().size()),
                    () -> assertEquals(2, assertThrows(ValidationException.class,
                            () -> service.savePriority(ADMIN, new Priority("", "", null, true))).getErrors().size()),
                    () -> assertEquals(List.of("The protocol is required"), assertThrows(ValidationException.class,
                            () -> service.saveProtocol(ADMIN, null)).getErrors()),
                    () -> assertEquals(List.of("The appointment policy is required"),
                            assertThrows(ValidationException.class,
                                    () -> service.saveAppointmentPolicy(ADMIN, null)).getErrors()),
                    () -> assertEquals(List.of("The priority is required"), assertThrows(ValidationException.class,
                            () -> service.savePriority(ADMIN, null)).getErrors()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        @Test
        @DisplayName("TC17S-20: a valid schedule is saved and audited with its resource")
        void saveValidSchedule() throws Exception {
            // Act
            service.saveSchedule(ADMIN, schedule(LocalTime.of(8, 0), LocalTime.of(15, 0)));

            // Assert
            assertAll(
                    () -> assertEquals(WEEKDAYS, service.getSchedules(ADMIN).get(0).getDaysOfWeek()),
                    () -> assertEquals(List.of(new AuditEntry(ADMIN, "PARAMETER_CREATED", "SCHEDULE:Room CT-1")),
                            audit.entries()));
        }

        @Test
        @DisplayName("TC17S-21: the end time must be after the start time (boundary values)")
        void endTimeBoundaries() {
            LocalTime eight = LocalTime.of(8, 0);
            List<String> afterStart = List.of("The end time must be after the start time");
            assertAll(
                    () -> assertEquals(afterStart, assertThrows(ValidationException.class,
                            () -> service.saveSchedule(ADMIN, schedule(eight, eight))).getErrors()),
                    () -> assertEquals(afterStart, assertThrows(ValidationException.class,
                            () -> service.saveSchedule(ADMIN, schedule(LocalTime.of(15, 0), eight))).getErrors()),
                    () -> assertDoesNotThrow(() -> service.saveSchedule(ADMIN, schedule(eight, eight.plusMinutes(1)))));
        }

        @Test
        @DisplayName("TC17S-22: a schedule without resource, days or times gets one error for each problem")
        void incompleteScheduleGetsEveryError() {
            assertAll(
                    () -> assertEquals(3, assertThrows(ValidationException.class,
                            () -> service.saveSchedule(ADMIN, new Schedule("", Set.of(), null, null, true)))
                            .getErrors().size()),
                    () -> assertEquals(List.of("At least one day of the week is required"),
                            assertThrows(ValidationException.class, () -> service.saveSchedule(ADMIN,
                                    new Schedule("Room CT-1", null, LocalTime.of(8, 0), LocalTime.of(9, 0), true)))
                                    .getErrors()),
                    () -> assertEquals(List.of("The start and the end time are required"),
                            assertThrows(ValidationException.class, () -> service.saveSchedule(ADMIN,
                                    new Schedule("Room CT-1", WEEKDAYS, LocalTime.of(8, 0), null, true)))
                                    .getErrors()),
                    () -> assertEquals(List.of("The schedule is required"),
                            assertThrows(ValidationException.class, () -> service.saveSchedule(ADMIN, null))
                                    .getErrors()));
        }
    }

    @Nested
    @DisplayName("Deactivate instead of delete")
    class DeactivateTests {

        @Test
        @DisplayName("TC17S-23: every group is deactivated, kept with the same data, and audited")
        void deactivateEveryGroup() throws Exception {
            // Arrange: the priority first, because the test type uses it
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());
            service.saveProtocol(ADMIN, new Protocol("P1", "Protocol", "Steps", true));
            service.saveSchedule(ADMIN, schedule(LocalTime.of(8, 0), LocalTime.of(15, 0)));
            service.saveAppointmentPolicy(ADMIN, new AppointmentPolicy("A1", "Policy", "Rule", true));

            // Act
            service.deactivateTestType(ADMIN, "CT-HEAD");
            service.deactivateProtocol(ADMIN, "P1");
            service.deactivateSchedule(ADMIN, "Room CT-1");
            service.deactivateAppointmentPolicy(ADMIN, "A1");
            service.deactivatePriority(ADMIN, "URGENT");

            // Assert
            TestType testType = service.getTestType(ADMIN, "CT-HEAD");
            assertAll(
                    () -> assertFalse(testType.isActive()),
                    () -> assertEquals("Head CT", testType.getName()),
                    () -> assertEquals(20, testType.getDurationMinutes()),
                    () -> assertFalse(service.getProtocols(ADMIN).get(0).isActive()),
                    () -> assertFalse(service.getSchedules(ADMIN).get(0).isActive()),
                    () -> assertFalse(service.getAppointmentPolicies(ADMIN).get(0).isActive()),
                    () -> assertFalse(service.getPriorities(ADMIN).get(0).isActive()),
                    () -> assertEquals(List.of("TEST_TYPE:CT-HEAD", "PROTOCOL:P1", "SCHEDULE:Room CT-1",
                            "APPOINTMENT_POLICY:A1", "PRIORITY:URGENT"),
                            audit.entries().stream().filter(e -> e.action().equals("PARAMETER_DEACTIVATED"))
                                    .map(AuditEntry::targetResource).toList()));
        }

        @Test
        @DisplayName("TC17S-24: deactivating an entry that is already inactive changes nothing and is not audited again")
        void deactivateTwiceIsAuditedOnce() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());
            service.deactivateTestType(ADMIN, "CT-HEAD");

            // Act
            service.deactivateTestType(ADMIN, "CT-HEAD");

            // Assert
            assertEquals(1, audit.entries().stream().filter(e -> e.action().equals("PARAMETER_DEACTIVATED")).count());
        }

        @Test
        @DisplayName("TC17S-25: deactivating an id that does not exist is rejected")
        void deactivateUnknownIdIsRejected() {
            assertAll(
                    () -> assertEquals(List.of("There is no protocol with the id NOPE"),
                            assertThrows(ValidationException.class, () -> service.deactivateProtocol(ADMIN, "NOPE"))
                                    .getErrors()),
                    () -> assertThrows(ValidationException.class, () -> service.deactivateTestType(ADMIN, "NOPE")),
                    () -> assertThrows(ValidationException.class, () -> service.deactivateSchedule(ADMIN, "NOPE")),
                    () -> assertThrows(ValidationException.class,
                            () -> service.deactivateAppointmentPolicy(ADMIN, "NOPE")),
                    () -> assertThrows(ValidationException.class, () -> service.deactivatePriority(ADMIN, "NOPE")),
                    () -> assertTrue(audit.entries().isEmpty()));
        }
    }

    /**
     * Cases of the patch C2 1.1.2 (#174): the reads of the test types, schedules, appointment policies and priorities
     * also accept an active user with ORDER_PROCEDURES or MANAGE_APPOINTMENTS, while {@code getProtocols} and the
     * writes still need CONFIGURE_SYSTEM (test design {@code C2-server-patch-1.1.2-test-design.md}).
     */
    @Nested
    @DisplayName("Reads for ORDER_PROCEDURES and MANAGE_APPOINTMENTS (patch 1.1.2)")
    class ReadPermissionTests {
        private static final String ORDERING_PHYSICIAN = "druiz";
        private static final String ADMISSIONS = "aortega";
        private static final String INACTIVE_PHYSICIAN = "rmoreno";
        private static final String INACTIVE_ADMISSIONS = "cvega";
        private static final String CONFIGURATOR = "lmartin";
        private static final String DENIED = "PARAMETER_ACCESS_DENIED";
        private static final List<String> READ_GROUPS =
                List.of("TEST_TYPE", "TEST_TYPE", "SCHEDULE", "APPOINTMENT_POLICY", "PRIORITY");

        /** Saves one entry of every group as the administrator and returns the seeded test type. */
        private TestType saveOneEntryOfEachGroup() throws Exception {
            saveUrgentPriority();
            TestType testType = service.createTestType(ADMIN, headCt());
            service.saveProtocol(ADMIN, new Protocol("P1", "Protocol", "Steps", true));
            service.saveSchedule(ADMIN, schedule(LocalTime.of(8, 0), LocalTime.of(15, 0)));
            service.saveAppointmentPolicy(ADMIN, new AppointmentPolicy("A1", "Policy", "Rule", true));
            return testType;
        }

        /** The five reads of the patch, in the order of {@link #READ_GROUPS}. */
        private List<Executable> reads(String requester) {
            return List.of(
                    () -> service.getTestTypes(requester),
                    () -> service.getTestType(requester, "CT-HEAD"),
                    () -> service.getSchedules(requester),
                    () -> service.getAppointmentPolicies(requester),
                    () -> service.getPriorities(requester));
        }

        /** The eleven writes, which keep CONFIGURE_SYSTEM. */
        private List<Executable> writes(String requester) {
            return List.of(
                    () -> service.createTestType(requester, testType("CT-NECK", 15)),
                    () -> service.updateTestType(requester, "CT-HEAD", testType("CT-HEAD", 30)),
                    () -> service.deactivateTestType(requester, "CT-HEAD"),
                    () -> service.saveProtocol(requester, new Protocol("P2", "Protocol", "", true)),
                    () -> service.deactivateProtocol(requester, "P1"),
                    () -> service.saveSchedule(requester, new Schedule("Room MR-1", WEEKDAYS,
                            LocalTime.of(8, 0), LocalTime.of(15, 0), true)),
                    () -> service.deactivateSchedule(requester, "Room CT-1"),
                    () -> service.saveAppointmentPolicy(requester, new AppointmentPolicy("A2", "Policy", "", true)),
                    () -> service.deactivateAppointmentPolicy(requester, "A1"),
                    () -> service.savePriority(requester, new Priority("ROUTINE", "Routine", "", true)),
                    () -> service.deactivatePriority(requester, "URGENT"));
        }

        /** Checks that the reads of {@code requester} return what the administrator reads. */
        private void assertReadsAsTheAdministrator(String requester) throws Exception {
            assertAll(
                    () -> assertEquals(service.getTestTypes(ADMIN), service.getTestTypes(requester)),
                    () -> assertSame(service.getTestType(ADMIN, "CT-HEAD"), service.getTestType(requester, "CT-HEAD")),
                    () -> assertEquals(service.getSchedules(ADMIN), service.getSchedules(requester)),
                    () -> assertEquals(service.getAppointmentPolicies(ADMIN),
                            service.getAppointmentPolicies(requester)),
                    () -> assertEquals(service.getPriorities(ADMIN), service.getPriorities(requester)),
                    () -> assertEquals(1, service.getTestTypes(requester).size()),
                    () -> assertEquals(1, service.getSchedules(requester).size()),
                    () -> assertEquals(1, service.getAppointmentPolicies(requester).size()),
                    () -> assertEquals(1, service.getPriorities(requester).size()));
        }

        @Test
        @DisplayName("TC17S-36: an active user with ORDER_PROCEDURES only reads the five groups, not audited")
        void orderingPhysicianReadsWithoutAudit() throws Exception {
            // Arrange
            saveOneEntryOfEachGroup();
            List<AuditEntry> before = List.copyOf(audit.entries());

            // Act and assert
            assertReadsAsTheAdministrator(ORDERING_PHYSICIAN);
            assertEquals(before, audit.entries());
        }

        @Test
        @DisplayName("TC17S-37: an active user with MANAGE_APPOINTMENTS only reads the five groups, not audited")
        void admissionsStaffReadsWithoutAudit() throws Exception {
            // Arrange
            saveOneEntryOfEachGroup();
            List<AuditEntry> before = List.copyOf(audit.entries());

            // Act and assert
            assertReadsAsTheAdministrator(ADMISSIONS);
            assertEquals(before, audit.entries());
        }

        @ParameterizedTest(name = "requester {0}")
        @ValueSource(strings = {ORDERING_PHYSICIAN, ADMISSIONS})
        @DisplayName("TC17S-38: ORDER_PROCEDURES or MANAGE_APPOINTMENTS cannot read the protocols, audited")
        void readPermissionCannotReadProtocols(String requester) throws Exception {
            // Arrange
            saveOneEntryOfEachGroup();
            int before = audit.entries().size();

            // Act
            assertThrows(AccessDeniedException.class, () -> service.getProtocols(requester));

            // Assert
            assertAll(
                    () -> assertEquals(before + 1, audit.entries().size()),
                    () -> assertEquals(new AuditEntry(requester, DENIED, "PROTOCOL"), audit.entries().get(before)));
        }

        @ParameterizedTest(name = "requester {0}")
        @ValueSource(strings = {ORDERING_PHYSICIAN, ADMISSIONS})
        @DisplayName("TC17S-39: ORDER_PROCEDURES or MANAGE_APPOINTMENTS cannot write, audited, nothing changes")
        void readPermissionCannotWrite(String requester) throws Exception {
            // Arrange
            saveOneEntryOfEachGroup();
            int before = audit.entries().size();
            List<Executable> calls = writes(requester);

            // Act
            for (Executable call : calls) {
                assertThrows(AccessDeniedException.class, call);
            }

            // Assert
            List<AuditEntry> denials = audit.entries().subList(before, audit.entries().size());
            assertAll(
                    () -> assertEquals(calls.size(), denials.size()),
                    () -> assertTrue(denials.stream().allMatch(
                            e -> e.author().equals(requester) && e.action().equals(DENIED))),
                    () -> assertEquals(List.of("TEST_TYPE", "TEST_TYPE", "TEST_TYPE", "PROTOCOL", "PROTOCOL",
                            "SCHEDULE", "SCHEDULE", "APPOINTMENT_POLICY", "APPOINTMENT_POLICY", "PRIORITY",
                            "PRIORITY"), denials.stream().map(AuditEntry::targetResource).toList()),
                    () -> assertEquals(20, service.getTestType(ADMIN, "CT-HEAD").getDurationMinutes()),
                    () -> assertTrue(service.getTestType(ADMIN, "CT-HEAD").isActive()),
                    () -> assertEquals(1, service.getTestTypes(ADMIN).size()),
                    () -> assertEquals(1, service.getProtocols(ADMIN).size()),
                    () -> assertTrue(service.getProtocols(ADMIN).get(0).isActive()),
                    () -> assertEquals(1, service.getSchedules(ADMIN).size()),
                    () -> assertTrue(service.getSchedules(ADMIN).get(0).isActive()),
                    () -> assertEquals(1, service.getAppointmentPolicies(ADMIN).size()),
                    () -> assertTrue(service.getAppointmentPolicies(ADMIN).get(0).isActive()),
                    () -> assertEquals(1, service.getPriorities(ADMIN).size()),
                    () -> assertTrue(service.getPriorities(ADMIN).get(0).isActive()));
        }

        @ParameterizedTest(name = "requester {0}")
        @NullSource
        @ValueSource(strings = {INACTIVE_PHYSICIAN, INACTIVE_ADMISSIONS, UNKNOWN})
        @DisplayName("TC17S-40: an inactive, unknown or null requester cannot read, and each denial names the group")
        void inactiveUnknownOrNullCannotRead(String requester) throws Exception {
            // Arrange
            saveOneEntryOfEachGroup();
            int before = audit.entries().size();
            List<Executable> calls = reads(requester);

            // Act
            for (Executable call : calls) {
                assertThrows(AccessDeniedException.class, call);
            }

            // Assert
            List<AuditEntry> expected = READ_GROUPS.stream()
                    .map(group -> new AuditEntry(requester, DENIED, group)).toList();
            assertEquals(expected, audit.entries().subList(before, audit.entries().size()));
        }

        @ParameterizedTest(name = "requester {0}")
        @NullSource
        @ValueSource(strings = {INACTIVE_PHYSICIAN, INACTIVE_ADMISSIONS, UNKNOWN})
        @DisplayName("TC17S-41: an inactive, unknown or null requester cannot read the protocols nor write, audited")
        void inactiveUnknownOrNullCannotReadProtocolsNorWrite(String requester) throws Exception {
            // Arrange
            saveOneEntryOfEachGroup();
            int before = audit.entries().size();
            List<Executable> calls = new ArrayList<>(writes(requester));
            calls.add(() -> service.getProtocols(requester));

            // Act
            for (Executable call : calls) {
                assertThrows(AccessDeniedException.class, call);
            }

            // Assert
            List<AuditEntry> denials = audit.entries().subList(before, audit.entries().size());
            assertAll(
                    () -> assertEquals(calls.size(), denials.size()),
                    () -> assertTrue(denials.stream().allMatch(
                            e -> Objects.equals(e.author(), requester) && e.action().equals(DENIED))),
                    () -> assertEquals(new AuditEntry(requester, DENIED, "PROTOCOL"), denials.get(calls.size() - 1)),
                    () -> assertEquals(1, service.getTestTypes(ADMIN).size()),
                    () -> assertEquals(1, service.getPriorities(ADMIN).size()));
        }

        @Test
        @DisplayName("TC17S-42: a user with CONFIGURE_SYSTEM only still reads and writes every group as before")
        void configuratorStillReadsAndWrites() throws Exception {
            // Arrange
            saveOneEntryOfEachGroup();
            int before = audit.entries().size();

            // Act
            service.saveProtocol(CONFIGURATOR, new Protocol("P2", "Protocol", "", true));
            service.deactivatePriority(CONFIGURATOR, "URGENT");

            // Assert
            assertReadsAsTheAdministrator(CONFIGURATOR);
            assertAll(
                    () -> assertEquals(2, service.getProtocols(CONFIGURATOR).size()),
                    () -> assertFalse(service.getPriorities(CONFIGURATOR).get(0).isActive()),
                    () -> assertEquals(List.of(
                            new AuditEntry(CONFIGURATOR, "PARAMETER_CREATED", "PROTOCOL:P2"),
                            new AuditEntry(CONFIGURATOR, "PARAMETER_DEACTIVATED", "PRIORITY:URGENT")),
                            audit.entries().subList(before, audit.entries().size())));
        }

        @ParameterizedTest(name = "requester {0}")
        @ValueSource(strings = {ORDERING_PHYSICIAN, ADMISSIONS})
        @DisplayName("TC17S-43: a test type that does not exist gives the same error as for the administrator")
        void unknownTestTypeGivesTheSameError(String requester) {
            // Act
            ValidationException error = assertThrows(ValidationException.class,
                    () -> service.getTestType(requester, "NOPE"));

            // Assert
            assertAll(
                    () -> assertEquals(List.of("There is no test type with the id NOPE"), error.getErrors()),
                    () -> assertEquals(assertThrows(ValidationException.class,
                            () -> service.getTestType(ADMIN, "NOPE")).getErrors(), error.getErrors()),
                    () -> assertTrue(audit.entries().isEmpty()));
        }

        @ParameterizedTest(name = "requester {0}")
        @ValueSource(strings = {CONFIGURATOR, ORDERING_PHYSICIAN, ADMISSIONS, "portal", "executor", "writer"})
        @DisplayName("TC17S-44: each active singleton grant allows a single test-type read without audit")
        void singleGrantReadsOneTestType(String requester) throws Exception {
            // Arrange
            TestType expected = saveOneEntryOfEachGroup();
            List<List<?>> before = parameterContents();
            int auditSize = audit.entries().size();

            // Act
            TestType actual = service.getTestType(requester, "CT-HEAD");

            // Assert
            assertAll(
                    () -> assertEquals(expected, actual),
                    () -> assertEquals(before, parameterContents()),
                    () -> assertEquals(auditSize, audit.entries().size()));
        }

        @ParameterizedTest(name = "requester {0}")
        @ValueSource(strings = {PHYSICIAN, "portalOff", "executorOff", "writerOff"})
        @DisplayName("TC17S-45: a single test-type read without an effective grant is denied and audited")
        void noEffectiveGrantDeniesOneTestType(String requester) throws Exception {
            // Arrange
            saveOneEntryOfEachGroup();
            List<List<?>> before = parameterContents();
            int auditSize = audit.entries().size();

            // Act
            assertThrows(AccessDeniedException.class, () -> service.getTestType(requester, "CT-HEAD"));

            // Assert
            assertAll(
                    () -> assertEquals(List.of(new AuditEntry(requester, DENIED, "TEST_TYPE")),
                            audit.entries().subList(auditSize, audit.entries().size())),
                    () -> assertEquals(before, parameterContents()));
        }

        @ParameterizedTest(name = "{0} reads {1}")
        @MethodSource("newGrantCollectionReads")
        @DisplayName("TC17S-46: the new singleton grants cannot read parameter collections")
        void newGrantCannotReadParameterCollections(String requester, String group) throws Exception {
            // Arrange
            saveOneEntryOfEachGroup();
            List<List<?>> before = parameterContents();
            int auditSize = audit.entries().size();
            Executable read = switch (group) {
                case "TEST_TYPE" -> () -> service.getTestTypes(requester);
                case "SCHEDULE" -> () -> service.getSchedules(requester);
                case "APPOINTMENT_POLICY" -> () -> service.getAppointmentPolicies(requester);
                case "PRIORITY" -> () -> service.getPriorities(requester);
                default -> throw new IllegalArgumentException(group);
            };

            // Act
            assertThrows(AccessDeniedException.class, read);

            // Assert
            assertAll(
                    () -> assertEquals(List.of(new AuditEntry(requester, DENIED, group)),
                            audit.entries().subList(auditSize, audit.entries().size())),
                    () -> assertEquals(before, parameterContents()));
        }

        private static Stream<Arguments> newGrantCollectionReads() {
            return Stream.of("portal", "executor", "writer")
                    .flatMap(requester -> Stream.of("TEST_TYPE", "SCHEDULE", "APPOINTMENT_POLICY", "PRIORITY")
                            .map(group -> Arguments.of(requester, group)));
        }

        private List<List<?>> parameterContents() throws AccessDeniedException {
            return List.of(service.getTestTypes(ADMIN), service.getProtocols(ADMIN), service.getSchedules(ADMIN),
                    service.getAppointmentPolicies(ADMIN), service.getPriorities(ADMIN));
        }
    }

    @Nested
    @DisplayName("Clinical guidelines (C2 1.1.4)")
    class ClinicalGuidelineTests {
        private static final String PATIENT = "patient";
        private static final String PORTAL_ONLY = "portal";
        private static final String PATIENT_NO_PORTAL = "patientNoPortal";
        private static final String INACTIVE_PATIENT = "patientOff";
        private static final String CT_HEAD = "CT-HEAD";
        private static final String ACCESSED = "GUIDELINES_ACCESSED";
        private static final String DENIED = "PARAMETER_ACCESS_DENIED";
        private static final String UPDATED = "PARAMETER_UPDATED";

        private void seedHeadCt() throws Exception {
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());
        }

        private void assertGuidelineDenied(String requester, Executable call) {
            int before = audit.entries().size();
            assertThrows(AccessDeniedException.class, call);
            assertEquals(List.of(new AuditEntry(requester, DENIED, "TEST_TYPE")),
                    audit.entries().subList(before, audit.entries().size()));
        }

        private void assertValidationError(String expectedError, Executable call) {
            int before = audit.entries().size();
            ValidationException error = assertThrows(ValidationException.class, call);
            assertAll(
                    () -> assertEquals(List.of(expectedError), error.getErrors()),
                    () -> assertEquals(before, audit.entries().size()));
        }

        @Test
        @DisplayName("TC17S-47: active patient reads stored clinical guideline and audits GUIDELINES_ACCESSED")
        void patientReadsStoredClinicalGuidelineAndAudits() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Follow-up in 6 months.");
            int before = audit.entries().size();

            // Act
            Optional<String> actual = service.getClinicalGuidelines(PATIENT, CT_HEAD);

            // Assert
            assertAll(
                    () -> assertEquals(Optional.of("Follow-up in 6 months."), actual),
                    () -> assertEquals(List.of(new AuditEntry(PATIENT, ACCESSED, "TEST_TYPE:CT-HEAD")),
                            audit.entries().subList(before, audit.entries().size())));
        }

        @Test
        @DisplayName("TC17S-48: active patient reads absent clinical guideline and still audits GUIDELINES_ACCESSED")
        void patientReadsAbsentClinicalGuidelineAndAudits() throws Exception {
            // Arrange
            seedHeadCt();
            int before = audit.entries().size();

            // Act
            Optional<String> actual = service.getClinicalGuidelines(PATIENT, CT_HEAD);

            // Assert
            assertAll(
                    () -> assertEquals(Optional.empty(), actual),
                    () -> assertEquals(List.of(new AuditEntry(PATIENT, ACCESSED, "TEST_TYPE:CT-HEAD")),
                            audit.entries().subList(before, audit.entries().size())));
        }

        @Test
        @DisplayName("TC17S-49: active patient reads clinical guideline of a deactivated test type and audits")
        void patientReadsClinicalGuidelineOfDeactivatedTestType() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Deactivated guideline");
            service.deactivateTestType(ADMIN, CT_HEAD);
            int before = audit.entries().size();

            // Act
            Optional<String> actual = service.getClinicalGuidelines(PATIENT, CT_HEAD);

            // Assert
            assertAll(
                    () -> assertEquals(Optional.of("Deactivated guideline"), actual),
                    () -> assertEquals(List.of(new AuditEntry(PATIENT, ACCESSED, "TEST_TYPE:CT-HEAD")),
                            audit.entries().subList(before, audit.entries().size())));
        }

        @Test
        @DisplayName("TC17S-50: user with USE_PATIENT_PORTAL but no PATIENT role is denied guidelines")
        void portalPermissionWithoutPatientRoleIsDeniedGuidelines() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Guideline");

            // Act & Assert
            assertGuidelineDenied(PORTAL_ONLY, () -> service.getClinicalGuidelines(PORTAL_ONLY, CT_HEAD));
        }

        @Test
        @DisplayName("TC17S-51: user with PATIENT role but no USE_PATIENT_PORTAL is denied guidelines")
        void patientRoleWithoutPortalPermissionIsDeniedGuidelines() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Guideline");

            // Act & Assert
            assertGuidelineDenied(PATIENT_NO_PORTAL, () -> service.getClinicalGuidelines(PATIENT_NO_PORTAL, CT_HEAD));
        }

        @Test
        @DisplayName("TC17S-52: inactive patient with role and permission is denied guidelines")
        void inactivePatientIsDeniedGuidelines() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Guideline");

            // Act & Assert
            assertGuidelineDenied(INACTIVE_PATIENT, () -> service.getClinicalGuidelines(INACTIVE_PATIENT, CT_HEAD));
        }

        @Test
        @DisplayName("TC17S-53: unknown requester is denied guidelines and audited")
        void unknownRequesterIsDeniedGuidelines() throws Exception {
            // Arrange
            seedHeadCt();

            // Act & Assert
            assertGuidelineDenied(UNKNOWN, () -> service.getClinicalGuidelines(UNKNOWN, CT_HEAD));
        }

        @Test
        @DisplayName("TC17S-54: null requester is denied guidelines before validation and audited")
        void nullRequesterIsDeniedGuidelinesBeforeValidation() {
            // Act & Assert
            assertGuidelineDenied(null, () -> service.getClinicalGuidelines(null, ""));
        }

        @Test
        @DisplayName("TC17S-55: patient guideline read rejects null testTypeId without audit")
        void patientGuidelineReadRejectsNullTestTypeId() throws Exception {
            // Arrange
            seedHeadCt();

            // Act & Assert
            assertValidationError("The test type is required", () -> service.getClinicalGuidelines(PATIENT, null));
        }

        @Test
        @DisplayName("TC17S-56: patient guideline read rejects blank testTypeId without audit")
        void patientGuidelineReadRejectsBlankTestTypeId() throws Exception {
            // Arrange
            seedHeadCt();

            // Act & Assert
            assertValidationError("The test type is required", () -> service.getClinicalGuidelines(PATIENT, "   "));
        }

        @Test
        @DisplayName("TC17S-57: patient guideline read rejects unknown testTypeId without audit")
        void patientGuidelineReadRejectsUnknownTestTypeId() throws Exception {
            // Arrange
            seedHeadCt();

            // Act & Assert
            assertValidationError("There is no test type with the id NOPE",
                    () -> service.getClinicalGuidelines(PATIENT, "NOPE"));
        }

        @Test
        @DisplayName("TC17S-58: administrator reads stored clinical guideline without audit")
        void adminReadsStoredClinicalGuidelineWithoutAudit() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Admin text");
            int before = audit.entries().size();

            // Act
            Optional<String> actual = service.getClinicalGuidelineForAdmin(ADMIN, CT_HEAD);

            // Assert
            assertAll(
                    () -> assertEquals(Optional.of("Admin text"), actual),
                    () -> assertEquals(before, audit.entries().size()));
        }

        @Test
        @DisplayName("TC17S-59: administrator reads absent clinical guideline as empty without audit")
        void adminReadsAbsentClinicalGuidelineWithoutAudit() throws Exception {
            // Arrange
            seedHeadCt();
            int before = audit.entries().size();

            // Act
            Optional<String> actual = service.getClinicalGuidelineForAdmin(ADMIN, CT_HEAD);

            // Assert
            assertAll(
                    () -> assertEquals(Optional.empty(), actual),
                    () -> assertEquals(before, audit.entries().size()));
        }

        @Test
        @DisplayName("TC17S-60: administrator reads clinical guideline of deactivated test type without audit")
        void adminReadsClinicalGuidelineOfDeactivatedTestType() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Still readable");
            service.deactivateTestType(ADMIN, CT_HEAD);
            int before = audit.entries().size();

            // Act
            Optional<String> actual = service.getClinicalGuidelineForAdmin(ADMIN, CT_HEAD);

            // Assert
            assertAll(
                    () -> assertEquals(Optional.of("Still readable"), actual),
                    () -> assertEquals(before, audit.entries().size()));
        }

        @Test
        @DisplayName("TC17S-61: requester without CONFIGURE_SYSTEM is denied admin guideline read")
        void nonAdminIsDeniedAdminGuidelineRead() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Admin text");

            // Act & Assert
            assertGuidelineDenied(PATIENT, () -> service.getClinicalGuidelineForAdmin(PATIENT, CT_HEAD));
        }

        @Test
        @DisplayName("TC17S-62: admin guideline read rejects blank testTypeId without audit")
        void adminGuidelineReadRejectsBlankTestTypeId() throws Exception {
            // Arrange
            seedHeadCt();

            // Act & Assert
            assertValidationError("The test type is required", () -> service.getClinicalGuidelineForAdmin(ADMIN, ""));
        }

        @Test
        @DisplayName("TC17S-63: admin guideline read rejects unknown testTypeId without audit")
        void adminGuidelineReadRejectsUnknownTestTypeId() throws Exception {
            // Arrange
            seedHeadCt();

            // Act & Assert
            assertValidationError("There is no test type with the id NOPE",
                    () -> service.getClinicalGuidelineForAdmin(ADMIN, "NOPE"));
        }

        @Test
        @DisplayName("TC17S-64: admin saves clinical guideline stripped and audits PARAMETER_UPDATED")
        void adminSavesClinicalGuidelineStrippedAndAudited() throws Exception {
            // Arrange
            seedHeadCt();
            int before = audit.entries().size();

            // Act
            Optional<String> saved = service.saveClinicalGuideline(ADMIN, CT_HEAD, "  Repeat in 6 months.  ");

            // Assert
            assertAll(
                    () -> assertEquals(Optional.of("Repeat in 6 months."), saved),
                    () -> assertEquals(Optional.of("Repeat in 6 months."),
                            service.getClinicalGuidelineForAdmin(ADMIN, CT_HEAD)),
                    () -> assertEquals(List.of(new AuditEntry(ADMIN, UPDATED, "TEST_TYPE:CT-HEAD")),
                            audit.entries().subList(before, audit.entries().size())));
        }

        @Test
        @DisplayName("TC17S-65: admin clears clinical guideline with null and audits PARAMETER_UPDATED")
        void adminClearsClinicalGuidelineWithNull() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Initial");
            int before = audit.entries().size();

            // Act
            Optional<String> saved = service.saveClinicalGuideline(ADMIN, CT_HEAD, null);

            // Assert
            assertAll(
                    () -> assertEquals(Optional.empty(), saved),
                    () -> assertEquals(Optional.empty(), service.getClinicalGuidelineForAdmin(ADMIN, CT_HEAD)),
                    () -> assertEquals(List.of(new AuditEntry(ADMIN, UPDATED, "TEST_TYPE:CT-HEAD")),
                            audit.entries().subList(before, audit.entries().size())));
        }

        @Test
        @DisplayName("TC17S-66: admin clears clinical guideline with blank text and audits PARAMETER_UPDATED")
        void adminClearsClinicalGuidelineWithBlankText() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Initial");
            int before = audit.entries().size();

            // Act
            Optional<String> saved = service.saveClinicalGuideline(ADMIN, CT_HEAD, "   ");

            // Assert
            assertAll(
                    () -> assertEquals(Optional.empty(), saved),
                    () -> assertEquals(Optional.empty(), service.getClinicalGuidelineForAdmin(ADMIN, CT_HEAD)),
                    () -> assertEquals(List.of(new AuditEntry(ADMIN, UPDATED, "TEST_TYPE:CT-HEAD")),
                            audit.entries().subList(before, audit.entries().size())));
        }

        @Test
        @DisplayName("TC17S-67: saving the same clinical guideline twice audits PARAMETER_UPDATED both times")
        void adminSavingSameClinicalGuidelineTwiceAuditsBoth() throws Exception {
            // Arrange
            seedHeadCt();
            int before = audit.entries().size();

            // Act
            Optional<String> first = service.saveClinicalGuideline(ADMIN, CT_HEAD, "Same text");
            Optional<String> second = service.saveClinicalGuideline(ADMIN, CT_HEAD, "Same text");

            // Assert
            assertAll(
                    () -> assertEquals(Optional.of("Same text"), first),
                    () -> assertEquals(Optional.of("Same text"), second),
                    () -> assertEquals(List.of(
                            new AuditEntry(ADMIN, UPDATED, "TEST_TYPE:CT-HEAD"),
                            new AuditEntry(ADMIN, UPDATED, "TEST_TYPE:CT-HEAD")),
                            audit.entries().subList(before, audit.entries().size())));
        }

        @Test
        @DisplayName("TC17S-68: admin saves clinical guideline on a deactivated test type")
        void adminSavesClinicalGuidelineOnDeactivatedTestType() throws Exception {
            // Arrange
            seedHeadCt();
            service.deactivateTestType(ADMIN, CT_HEAD);
            int before = audit.entries().size();

            // Act
            Optional<String> saved = service.saveClinicalGuideline(ADMIN, CT_HEAD, "Updated while inactive");

            // Assert
            assertAll(
                    () -> assertEquals(Optional.of("Updated while inactive"), saved),
                    () -> assertEquals(List.of(new AuditEntry(ADMIN, UPDATED, "TEST_TYPE:CT-HEAD")),
                            audit.entries().subList(before, audit.entries().size())));
        }

        @Test
        @DisplayName("TC17S-69: requester without CONFIGURE_SYSTEM cannot save clinical guideline")
        void nonAdminIsDeniedSavingClinicalGuideline() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Original");

            // Act & Assert
            assertGuidelineDenied(PHYSICIAN, () -> service.saveClinicalGuideline(PHYSICIAN, CT_HEAD, "Changed"));
            assertEquals(Optional.of("Original"), service.getClinicalGuidelineForAdmin(ADMIN, CT_HEAD));
        }

        @Test
        @DisplayName("TC17S-70: admin guideline save rejects null testTypeId without audit")
        void adminGuidelineSaveRejectsNullTestTypeId() throws Exception {
            // Arrange
            seedHeadCt();

            // Act & Assert
            assertValidationError("The test type is required",
                    () -> service.saveClinicalGuideline(ADMIN, null, "Text"));
        }

        @Test
        @DisplayName("TC17S-71: admin guideline save rejects unknown testTypeId without audit")
        void adminGuidelineSaveRejectsUnknownTestTypeId() throws Exception {
            // Arrange
            seedHeadCt();

            // Act & Assert
            assertValidationError("There is no test type with the id NOPE",
                    () -> service.saveClinicalGuideline(ADMIN, "NOPE", "Text"));
        }

        @Test
        @DisplayName("TC17S-72: updateTestType and deactivateTestType preserve the stored clinical guideline")
        void updatingAndDeactivatingTestTypeKeepClinicalGuideline() throws Exception {
            // Arrange
            seedHeadCt();
            service.saveClinicalGuideline(ADMIN, CT_HEAD, "Keep me");

            // Act
            service.updateTestType(ADMIN, CT_HEAD, testType(CT_HEAD, 35));
            service.deactivateTestType(ADMIN, CT_HEAD);

            // Assert
            assertAll(
                    () -> assertEquals(35, service.getTestType(ADMIN, CT_HEAD).getDurationMinutes()),
                    () -> assertFalse(service.getTestType(ADMIN, CT_HEAD).isActive()),
                    () -> assertEquals(1, service.getTestTypes(ADMIN).size()),
                    () -> assertEquals(Optional.of("Keep me"), service.getClinicalGuidelineForAdmin(ADMIN, CT_HEAD)));
        }

        @Test
        @DisplayName("TC17S-73: eight-argument constructor uses the supplied guideline map directly")
        void eightArgumentConstructorUsesGivenGuidelineMapDirectly() throws Exception {
            // Arrange
            Map<String, String> guidelines = new HashMap<>();
            guidelines.put(CT_HEAD, "Initial");
            guidelines.put("MR-KNEE", "   ");
            SystemParameterService customService = new SystemParameterService(
                    new InMemoryConfigurationRepository<>(TestType::getId),
                    new InMemoryConfigurationRepository<>(Protocol::getId),
                    new InMemoryConfigurationRepository<>(Schedule::getResource),
                    new InMemoryConfigurationRepository<>(AppointmentPolicy::getId),
                    new InMemoryConfigurationRepository<>(Priority::getId),
                    new FakeRoleManagementService(), audit, guidelines);
            customService.savePriority(ADMIN, new Priority("URGENT", "Urgent", "Hours", true));
            customService.createTestType(ADMIN, headCt());
            customService.createTestType(ADMIN, testType("MR-KNEE", 30));

            // Act
            Optional<String> ctGuideline = customService.getClinicalGuidelineForAdmin(ADMIN, CT_HEAD);
            Optional<String> blankGuideline = customService.getClinicalGuidelineForAdmin(ADMIN, "MR-KNEE");
            customService.saveClinicalGuideline(ADMIN, CT_HEAD, "Mutated");

            // Assert
            assertAll(
                    () -> assertEquals(Optional.of("Initial"), ctGuideline),
                    () -> assertEquals(Optional.empty(), blankGuideline),
                    () -> assertEquals("Mutated", guidelines.get(CT_HEAD)));
        }
    }

    @Nested
    @DisplayName("Reads for CONSULT_OWN_METRICS and GENERATE_REPORTS (patch 1.1.6)")
    class ConsultOwnMetricsReadTests {
        private static final String METRICS = "metrics";
        private static final String REPORTS = "reports";
        private static final String METRICS_OFF = "metricsOff";
        private static final String DENIED = "PARAMETER_ACCESS_DENIED";

        /** Saves one test type and one schedule as the administrator. */
        private void saveTestTypeAndSchedule() throws Exception {
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());
            service.saveSchedule(ADMIN, schedule(LocalTime.of(8, 0), LocalTime.of(15, 0)));
        }

        /** Checks that the reads of the test types and schedules of {@code requester} are those of the administrator. */
        private void assertReadsAsTheAdministrator(String requester) throws Exception {
            assertAll(
                    () -> assertEquals(service.getTestTypes(ADMIN), service.getTestTypes(requester)),
                    () -> assertSame(service.getTestType(ADMIN, "CT-HEAD"), service.getTestType(requester, "CT-HEAD")),
                    () -> assertEquals(service.getSchedules(ADMIN), service.getSchedules(requester)),
                    () -> assertEquals(1, service.getTestTypes(requester).size()),
                    () -> assertEquals(1, service.getSchedules(requester).size()));
        }

        @Test
        @DisplayName("TC-C2P6-01: CONSULT_OWN_METRICS reads the test types and the schedules, not audited")
        void metricsUserReadsTestTypesAndSchedulesWithoutAudit() throws Exception {
            // Arrange
            saveTestTypeAndSchedule();
            List<AuditEntry> before = List.copyOf(audit.entries());

            // Act and assert
            assertReadsAsTheAdministrator(METRICS);
            assertEquals(before, audit.entries());
        }

        @Test
        @DisplayName("TC-C2P6-02: GENERATE_REPORTS reads the test types and the schedules, not audited")
        void reportsUserReadsTestTypesAndSchedulesWithoutAudit() throws Exception {
            // Arrange
            saveTestTypeAndSchedule();
            List<AuditEntry> before = List.copyOf(audit.entries());

            // Act and assert
            assertReadsAsTheAdministrator(REPORTS);
            assertEquals(before, audit.entries());
        }

        @ParameterizedTest(name = "requester {0}")
        @ValueSource(strings = {METRICS, REPORTS})
        @DisplayName("TC-C2P6-03: the new permissions cannot read the policies or the priorities, audited")
        void newPermissionsCannotReadPoliciesOrPriorities(String requester) throws Exception {
            // Arrange
            saveUrgentPriority();
            service.saveAppointmentPolicy(ADMIN, new AppointmentPolicy("A1", "Policy", "Rule", true));
            int before = audit.entries().size();

            // Act
            assertThrows(AccessDeniedException.class, () -> service.getAppointmentPolicies(requester));
            assertThrows(AccessDeniedException.class, () -> service.getPriorities(requester));

            // Assert
            assertAll(
                    () -> assertEquals(before + 2, audit.entries().size()),
                    () -> assertEquals(new AuditEntry(requester, DENIED, "APPOINTMENT_POLICY"),
                            audit.entries().get(before)),
                    () -> assertEquals(new AuditEntry(requester, DENIED, "PRIORITY"), audit.entries().get(before + 1)));
        }

        @Test
        @DisplayName("TC-C2P6-04: an inactive user with CONSULT_OWN_METRICS is denied on test types and schedules")
        void inactiveMetricsUserIsDeniedAndAudited() throws Exception {
            // Arrange
            saveTestTypeAndSchedule();
            int before = audit.entries().size();

            // Act
            assertThrows(AccessDeniedException.class, () -> service.getTestTypes(METRICS_OFF));
            assertThrows(AccessDeniedException.class, () -> service.getSchedules(METRICS_OFF));

            // Assert
            assertAll(
                    () -> assertEquals(before + 2, audit.entries().size()),
                    () -> assertEquals(new AuditEntry(METRICS_OFF, DENIED, "TEST_TYPE"), audit.entries().get(before)),
                    () -> assertEquals(new AuditEntry(METRICS_OFF, DENIED, "SCHEDULE"),
                            audit.entries().get(before + 1)));
        }

        @ParameterizedTest(name = "requester {0}")
        @ValueSource(strings = {METRICS, REPORTS})
        @DisplayName("TC-C2P6-05: the new permissions cannot write, audited, and nothing changes")
        void newPermissionsCannotWrite(String requester) throws Exception {
            // Arrange
            saveTestTypeAndSchedule();
            List<TestType> testTypesBefore = service.getTestTypes(ADMIN);
            List<Schedule> schedulesBefore = service.getSchedules(ADMIN);
            int before = audit.entries().size();
            List<Executable> writes = List.of(
                    () -> service.createTestType(requester, testType("CT-NECK", 15)),
                    () -> service.deactivateTestType(requester, "CT-HEAD"),
                    () -> service.saveSchedule(requester, schedule(LocalTime.of(9, 0), LocalTime.of(10, 0))),
                    () -> service.deactivateSchedule(requester, "Room CT-1"));

            // Act and assert
            for (Executable write : writes) {
                assertThrows(AccessDeniedException.class, write);
            }
            assertAll(
                    () -> assertEquals(before + writes.size(), audit.entries().size()),
                    () -> assertEquals(testTypesBefore, service.getTestTypes(ADMIN)),
                    () -> assertTrue(service.getTestTypes(ADMIN).get(0).isActive()),
                    () -> assertEquals(schedulesBefore, service.getSchedules(ADMIN)),
                    () -> assertTrue(service.getSchedules(ADMIN).get(0).isActive()));
        }

        @Test
        @DisplayName("TC-C2P6-06: a user with no permission is still denied on test types, test type and schedules")
        void unknownUserStillDeniedOnTestTypesAndSchedules() throws Exception {
            // Arrange
            saveTestTypeAndSchedule();
            int before = audit.entries().size();

            // Act
            assertThrows(AccessDeniedException.class, () -> service.getTestTypes(UNKNOWN));
            assertThrows(AccessDeniedException.class, () -> service.getTestType(UNKNOWN, "CT-HEAD"));
            assertThrows(AccessDeniedException.class, () -> service.getSchedules(UNKNOWN));

            // Assert
            assertAll(
                    () -> assertEquals(before + 3, audit.entries().size()),
                    () -> assertEquals(new AuditEntry(UNKNOWN, DENIED, "TEST_TYPE"), audit.entries().get(before)),
                    () -> assertEquals(new AuditEntry(UNKNOWN, DENIED, "TEST_TYPE"), audit.entries().get(before + 1)),
                    () -> assertEquals(new AuditEntry(UNKNOWN, DENIED, "SCHEDULE"), audit.entries().get(before + 2)));
        }
    }

    @Nested
    @DisplayName("Internal reader of the test types for the Timer of C8 (patch 1.1.6)")
    class TestTypeNotificationReaderTests {
        @Test
        @DisplayName("TC-C2P6-07: the reader gives the saved test type, the same one the administrator reads")
        void readerGivesSavedTestType() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());
            ITestTypeReader reader = service;

            // Act and assert
            assertSame(service.getTestType(ADMIN, "CT-HEAD"), reader.getTestTypeForNotifications("CT-HEAD"));
        }

        @Test
        @DisplayName("TC-C2P6-08: the reader gives null for an id that does not exist")
        void readerGivesNullForUnknownId() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());
            ITestTypeReader reader = service;

            // Act and assert
            assertNull(reader.getTestTypeForNotifications("MR-KNEE"));
        }

        @ParameterizedTest(name = "id [{0}]")
        @NullSource
        @ValueSource(strings = {"", "   "})
        @DisplayName("TC-C2P6-09: the reader gives null for a null or blank id, without an exception")
        void readerGivesNullForBlankId(String testTypeId) throws Exception {
            // Arrange
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());
            ITestTypeReader reader = service;

            // Act and assert
            assertNull(reader.getTestTypeForNotifications(testTypeId));
        }

        @Test
        @DisplayName("TC-C2P6-10: the reader registers nothing in the audit log, for a known, unknown or blank id")
        void readerRegistersNothingInAudit() throws Exception {
            // Arrange
            saveUrgentPriority();
            service.createTestType(ADMIN, headCt());
            ITestTypeReader reader = service;
            List<AuditEntry> before = List.copyOf(audit.entries());

            // Act
            reader.getTestTypeForNotifications("CT-HEAD");
            reader.getTestTypeForNotifications("MR-KNEE");
            reader.getTestTypeForNotifications(" ");

            // Assert
            assertEquals(before, audit.entries());
        }
    }
}
