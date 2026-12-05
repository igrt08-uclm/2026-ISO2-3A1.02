package es.uclm.esi.iso2.server.statistics.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Smoke test of the empty skeleton of the C9 statistics server module.
 * The real tests come from the tables of cases of each use case (rule 17).
 */
class StatisticsModuleSmokeTest {

    /**
     * Checks that the empty module can be built and its test runs.
     */
    @Test
    @DisplayName("The C9 statistics module skeleton builds")
    void skeletonBuilds() {
        assertDoesNotThrow(() -> { });
    }
}
