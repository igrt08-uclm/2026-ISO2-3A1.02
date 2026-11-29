package es.uclm.esi.iso2.server.configuration.integration;

import es.uclm.esi.iso2.common.configuration.domain.ImagingStudy;

/**
 * Gateway to the radiology information system and the image archive, RIS/PACS (UC20). It tells if it answers and
 * gives the imaging studies (UC09, D67).
 */
public interface IRisPacsGateway {
    /**
     * Tells whether the RIS/PACS answers. It never changes anything.
     *
     * @return {@code true} if the system answers
     */
    boolean ping();

    /**
     * Gives an imaging study. It never changes anything.
     *
     * @param studyId the id of the study
     * @return the study, with the references of its images
     */
    ImagingStudy getStudy(String studyId);
}
