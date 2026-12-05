package es.uclm.esi.iso2.common.portal.domain;

import java.util.List;

/**
 * The detail of a completed procedure for the patient portal (UC03): its validated findings and impression, its
 * addenda and the image references returned by RIS/PACS. It is built when it is opened and it is not stored.
 */
public class PatientProcedureDetail {
    private final String executionId;
    private final String findings;
    private final String impression;
    private final List<PatientReportAddendum> addenda;
    private final List<String> imageReferences;
    private final boolean imagesUnavailable;

    /**
     * Creates the detail.
     *
     * @param executionId the id of the execution
     * @param findings the validated findings
     * @param impression the validated impression
     * @param addenda the texts of the addenda of the report, in order
     * @param imageReferences the image references returned by RIS/PACS; empty if they are unavailable
     * @param imagesUnavailable {@code true} if RIS/PACS could not return the images
     */
    public PatientProcedureDetail(String executionId, String findings, String impression, List<PatientReportAddendum> addenda,
            List<String> imageReferences, boolean imagesUnavailable) {
        this.executionId = executionId;
        this.findings = findings;
        this.impression = impression;
        this.addenda = List.copyOf(addenda);
        this.imageReferences = List.copyOf(imageReferences);
        this.imagesUnavailable = imagesUnavailable;
    }

    /**
     * Returns the id of the execution.
     *
     * @return the id of the execution
     */
    public String getExecutionId() {
        return executionId;
    }

    /**
     * Returns the validated findings.
     *
     * @return the validated findings
     */
    public String getFindings() {
        return findings;
    }

    /**
     * Returns the validated impression.
     *
     * @return the validated impression
     */
    public String getImpression() {
        return impression;
    }

    /**
     * Returns the addenda, in order.
     *
     * @return the addenda, in order
     */
    public List<PatientReportAddendum> getAddenda() {
        return addenda;
    }

    /**
     * Returns the image references returned by RIS/PACS.
     *
     * @return the image references returned by RIS/PACS
     */
    public List<String> getImageReferences() {
        return imageReferences;
    }

    /** Tells whether RIS/PACS could not return the images. */
    public boolean isImagesUnavailable() {
        return imagesUnavailable;
    }
}
