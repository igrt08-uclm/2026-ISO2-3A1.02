package es.uclm.esi.iso2.server.configuration.integration;

import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** Simulates the RIS/PACS (A5): there is no real system, so it always answers and every study has three images. */
public class RisPacsGatewaySimulator implements IRisPacsGateway {
    private final Clock clock;

    /** Creates the simulator with the system clock. */
    public RisPacsGatewaySimulator() {
        this(Clock.systemDefaultZone());
    }

    /**
     * Creates the simulator with the clock that gives the date of the studies.
     *
     * @param clock the clock that gives the date of the studies
     */
    public RisPacsGatewaySimulator(Clock clock) {
        this.clock = clock;
    }

    /** The simulated system always answers. */
    @Override
    public boolean ping() {
        return true;
    }

    /** Returns a simulated study of today with three images, named after the study. */
    @Override
    public ImagingStudy getStudy(String studyId) {
        return new ImagingStudy(studyId, "SIMULATED", LocalDate.now(clock),
                List.of(studyId + "-IMG-1", studyId + "-IMG-2", studyId + "-IMG-3"));
    }
}
