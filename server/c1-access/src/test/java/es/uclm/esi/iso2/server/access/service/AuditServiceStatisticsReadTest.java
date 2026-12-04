package es.uclm.esi.iso2.server.access.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.common.access.contracts.AccessDeniedException;
import es.uclm.esi.iso2.common.access.domain.AuditActivitySummary;
import es.uclm.esi.iso2.common.access.domain.AuditLog;
import es.uclm.esi.iso2.common.access.domain.Role;
import es.uclm.esi.iso2.common.access.domain.UserAccount;
import es.uclm.esi.iso2.common.shared.ValidationException;
import es.uclm.esi.iso2.server.access.persistence.InMemoryAuditLogRepository;
import es.uclm.esi.iso2.server.access.persistence.InMemoryPermissionRepository;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Unit tests of the statistics read of patch 1.2.6 of C1 (#346): {@code getAuditEntriesForStatistics}. */
@DisplayName("AuditService statistics read (C1 patch 1.2.6)")
class AuditServiceStatisticsReadTest {
    private static final String STATISTICS = "GENERATE_STATISTICS";
    private static final String CONSULT_AUDIT = "CONSULT_AUDIT";
    private static final LocalDate FROM = LocalDate.of(2026, 3, 10);
    private static final LocalDate TO = LocalDate.of(2026, 3, 12);

    private static final Role ANALYST = new Role("ANALYST", "Analyst", "Test role");
    private static final Role AUDITOR = new Role("AUDITOR", "Auditor", "Test role");
    private static final Role PHYSICIAN = new Role("PHYSICIAN", "Physician", "Test role");

    private FakeAuditLogRepository auditLog;
    private AuditService service;

    @BeforeEach
    void setUp() {
        auditLog = new FakeAuditLogRepository();
        FakeUserAccountRepository users = new FakeUserAccountRepository(
                new UserAccount("stats", "Stats Test", "stats@test.test", true, List.of(ANALYST)),
                new UserAccount("auditor", "Auditor Test", "auditor@test.test", true, List.of(AUDITOR)),
                new UserAccount("old", "Old Test", "old@test.test", false, List.of(ANALYST)),
                new UserAccount("twice", "Twice Test", "twice@test.test", true, List.of(ANALYST, AUDITOR)),
                new UserAccount("doc", "Doc Test", "doc@test.test", true, List.of(PHYSICIAN)));
        FakeRoleRepository roles = new FakeRoleRepository(
                new Role("ANALYST", "Analyst", "Test role", List.of(InMemoryPermissionRepository.GENERATE_STATISTICS)),
                new Role("AUDITOR", "Auditor", "Test role", List.of(InMemoryPermissionRepository.CONSULT_AUDIT)),
                new Role("PHYSICIAN", "Physician", "Test role"));
        service = new AuditService(auditLog, users, roles);
    }

    @Test
    @DisplayName("TC-C1P6-09: an active user with GENERATE_STATISTICS gets the entries of the period, nothing is registered")
    void tcC1P609AllowedReadReturnsEntriesOfThePeriod() throws Exception {
        // Arrange
        auditLog.save(entry(1L, at(FROM, 9, 0), "doc", "LOGIN_OK"));
        int before = auditLog.entries().size();

        // Act
        List<AuditActivitySummary> summaries = service.getAuditEntriesForStatistics("stats", FROM, TO);

        // Assert
        assertAll(
                () -> assertEquals(1, summaries.size()),
                () -> assertEquals("LOGIN_OK", summaries.get(0).getAction()),
                () -> assertEquals(before, auditLog.entries().size()));
    }

    @Test
    @DisplayName("TC-C1P6-10: an active user with only CONSULT_AUDIT is denied and the denial is registered")
    void tcC1P610ConsultAuditAloneIsDenied() {
        // Act
        assertThrows(AccessDeniedException.class,
                () -> service.getAuditEntriesForStatistics("auditor", FROM, TO));

        // Assert
        AuditLog denial = auditLog.entries().get(0);
        assertAll(
                () -> assertEquals(1, auditLog.entries().size()),
                () -> assertEquals("auditor", denial.getAuthor()),
                () -> assertEquals("AUDIT_ACCESS_DENIED", denial.getAction()),
                () -> assertEquals(STATISTICS, denial.getTargetResource()));
    }

    @ParameterizedTest(name = "requester \"{0}\" is denied")
    @NullSource
    @ValueSource(strings = {"old", "ghost"})
    @DisplayName("TC-C1P6-11: an inactive, unknown or null requester is denied and the attempt is registered")
    void tcC1P611InactiveUnknownOrNullRequesterIsDenied(String requester) {
        // Act
        assertThrows(AccessDeniedException.class,
                () -> service.getAuditEntriesForStatistics(requester, FROM, TO));

        // Assert
        assertAll(
                () -> assertEquals(1, auditLog.entries().size()),
                () -> assertEquals("AUDIT_ACCESS_DENIED", auditLog.entries().get(0).getAction()),
                () -> assertEquals(STATISTICS, auditLog.entries().get(0).getTargetResource()));
    }

    @Test
    @DisplayName("TC-C1P6-12: both end days are included and the days outside the period are not")
    void tcC1P612PeriodIncludesBothEndDays() throws Exception {
        // Arrange
        auditLog.save(entry(1L, at(FROM.minusDays(1), 23, 59), "doc", "DAY_BEFORE"));
        auditLog.save(entry(2L, at(FROM, 0, 0), "doc", "FROM_START"));
        auditLog.save(entry(3L, at(TO, 23, 59), "doc", "TO_END"));
        auditLog.save(entry(4L, at(TO.plusDays(1), 0, 0), "doc", "DAY_AFTER"));

        // Act
        List<AuditActivitySummary> summaries = service.getAuditEntriesForStatistics("stats", FROM, TO);

        // Assert
        // The order is not checked here (the fake repository does not sort); TC-C1P6-21 checks it.
        assertEquals(List.of("FROM_START", "TO_END"),
                summaries.stream().map(AuditActivitySummary::getAction).sorted().toList());
    }

    @Test
    @DisplayName("TC-C1P6-21: with the real in-memory audit log the entries come newest first")
    void tcC1P621EntriesComeNewestFirst() throws Exception {
        // Arrange
        InMemoryAuditLogRepository realLog = new InMemoryAuditLogRepository();
        realLog.save(entry(1L, at(FROM, 9, 0), "doc", "FIRST"));
        realLog.save(entry(2L, at(FROM.plusDays(1), 9, 0), "doc", "SECOND"));
        realLog.save(entry(3L, at(TO, 9, 0), "doc", "THIRD"));
        FakeUserAccountRepository users = new FakeUserAccountRepository(
                new UserAccount("stats", "Stats Test", "stats@test.test", true, List.of(ANALYST)),
                new UserAccount("doc", "Doc Test", "doc@test.test", true, List.of(PHYSICIAN)));
        FakeRoleRepository roles = new FakeRoleRepository(
                new Role("ANALYST", "Analyst", "Test role", List.of(InMemoryPermissionRepository.GENERATE_STATISTICS)),
                new Role("PHYSICIAN", "Physician", "Test role"));
        AuditService realService = new AuditService(realLog, users, roles);

        // Act
        List<AuditActivitySummary> summaries = realService.getAuditEntriesForStatistics("stats", FROM, TO);

        // Assert
        assertEquals(List.of("THIRD", "SECOND", "FIRST"),
                summaries.stream().map(AuditActivitySummary::getAction).toList());
    }

    @Test
    @DisplayName("TC-C1P6-13: an entry of the system has the role SYSTEM")
    void tcC1P613SystemAuthorHasSystemRole() throws Exception {
        // Arrange
        auditLog.save(entry(1L, at(FROM, 10, 0), "system", "BACKUP"));

        // Act
        List<AuditActivitySummary> summaries = service.getAuditEntriesForStatistics("stats", FROM, TO);

        // Assert
        assertEquals(List.of("SYSTEM"), summaries.get(0).getAuthorRoles());
    }

    @Test
    @DisplayName("TC-C1P6-14: an entry of an author that is not a known user has no roles")
    void tcC1P614UnknownAuthorHasNoRoles() throws Exception {
        // Arrange
        auditLog.save(entry(1L, at(FROM, 10, 0), "ghost", "LOGIN_FAILED"));

        // Act
        List<AuditActivitySummary> summaries = service.getAuditEntriesForStatistics("stats", FROM, TO);

        // Assert
        assertEquals(List.of(), summaries.get(0).getAuthorRoles());
    }

    @Test
    @DisplayName("TC-C1P6-15: an author with two roles gets the ids of both roles")
    void tcC1P615AuthorWithTwoRolesGetsBoth() throws Exception {
        // Arrange
        auditLog.save(entry(1L, at(FROM, 10, 0), "twice", "REPORT_VIEWED"));

        // Act
        List<AuditActivitySummary> summaries = service.getAuditEntriesForStatistics("stats", FROM, TO);

        // Assert
        assertEquals(List.of("ANALYST", "AUDITOR"), summaries.get(0).getAuthorRoles());
    }

    @ParameterizedTest(name = "a missing date ({0}) is a validation error")
    @NullSource
    @DisplayName("TC-C1P6-16: a null date is a validation error and nothing is registered")
    void tcC1P616NullDateIsValidationError(LocalDate missing) {
        // Act
        assertThrows(ValidationException.class, () -> service.getAuditEntriesForStatistics("stats", missing, TO));
        assertThrows(ValidationException.class, () -> service.getAuditEntriesForStatistics("stats", FROM, missing));

        // Assert
        assertEquals(0, auditLog.entries().size());
    }

    @Test
    @DisplayName("TC-C1P6-17: an end date before the start date is a validation error and nothing is registered")
    void tcC1P617EndBeforeStartIsValidationError() {
        // Act
        assertThrows(ValidationException.class,
                () -> service.getAuditEntriesForStatistics("stats", TO, FROM));

        // Assert
        assertEquals(0, auditLog.entries().size());
    }

    @Test
    @DisplayName("TC-C1P6-18: a denied requester with null dates gets AccessDeniedException, the permission is checked first")
    void tcC1P618PermissionIsCheckedBeforeDates() {
        // Act
        assertThrows(AccessDeniedException.class,
                () -> service.getAuditEntriesForStatistics("auditor", null, null));

        // Assert
        assertEquals("AUDIT_ACCESS_DENIED", auditLog.entries().get(0).getAction());
    }

    @Test
    @DisplayName("TC-C1P6-19: the old activity log still needs CONSULT_AUDIT, GENERATE_STATISTICS alone is denied")
    void tcC1P619ActivityLogStillNeedsConsultAudit() {
        // Act
        assertThrows(AccessDeniedException.class, () -> service.getActivityLog("stats", null));

        // Assert
        assertEquals("AUDIT_ACCESS_DENIED", auditLog.entries().get(0).getAction());
    }

    @Test
    @DisplayName("TC-C1P6-20: the summary has no username and its roles cannot be changed")
    void tcC1P620SummaryHasNoUsernameAndIsUnmodifiable() throws Exception {
        // Arrange
        auditLog.save(entry(1L, at(FROM, 10, 0), "twice", "REPORT_VIEWED"));
        List<AuditActivitySummary> summaries = service.getAuditEntriesForStatistics("stats", FROM, TO);
        List<String> fields = Arrays.stream(AuditActivitySummary.class.getDeclaredFields())
                .map(Field::getName).toList();

        // Assert
        assertAll(
                () -> assertEquals(List.of("timestamp", "action", "authorRoles"), fields),
                () -> assertTrue(summaries.get(0).getTimestamp() != null),
                () -> assertThrows(UnsupportedOperationException.class,
                        () -> summaries.get(0).getAuthorRoles().add("ADMIN")));
    }

    /** An audit log entry with the given id, date, author and action. */
    private static AuditLog entry(Long id, Date timestamp, String author, String action) {
        return new AuditLog(id, timestamp, author, action, "target");
    }

    /** The date of a day at a time of that day, in the time zone of the system (as the service reads it). */
    private static Date at(LocalDate day, int hour, int minute) {
        return Date.from(day.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant());
    }
}
