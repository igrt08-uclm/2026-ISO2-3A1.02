package es.uclm.esi.iso2.common.reports.domain;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verifies the statuses defined for UC09 diagnostic reports. */
class ReportStatusTest {
    @Test
    @DisplayName("TC09C-01 defines DRAFT and VALIDATED statuses")
    void definesDraftAndValidatedStatuses() {
        ReportStatus[] expected = new ReportStatus[] { ReportStatus.DRAFT, ReportStatus.VALIDATED };

        ReportStatus[] actual = ReportStatus.values();

        assertArrayEquals(expected, actual);
    }
}
