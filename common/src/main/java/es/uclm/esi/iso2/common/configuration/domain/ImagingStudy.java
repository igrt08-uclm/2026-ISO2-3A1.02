package es.uclm.esi.iso2.common.configuration.domain;

import java.time.LocalDate;
import java.util.List;

/** An imaging study of the RIS/PACS (D67): the images that a diagnostic report can link (UC09). */
public class ImagingStudy {
    private final String studyId;
    private final String modality;
    private final LocalDate studyDate;
    private final List<String> imageReferences;

    /**
     * Creates the study.
     *
     * @param studyId the id of the study
     * @param modality the modality of the study, for example {@code "SIMULATED"} in the simulator
     * @param studyDate the day of the study
     * @param imageReferences the references of the images of the study; copied, and a {@code null} list is kept as
     *        {@code null}
     */
    public ImagingStudy(String studyId, String modality, LocalDate studyDate, List<String> imageReferences) {
        this.studyId = studyId;
        this.modality = modality;
        this.studyDate = studyDate;
        this.imageReferences = imageReferences == null ? null : List.copyOf(imageReferences);
    }

    /** Returns the id of the study. */
    public String getStudyId() {
        return studyId;
    }

    /** Returns the modality of the study. */
    public String getModality() {
        return modality;
    }

    /** Returns the day of the study. */
    public LocalDate getStudyDate() {
        return studyDate;
    }

    /** Returns the references of the images of the study; the list cannot be modified. */
    public List<String> getImageReferences() {
        return imageReferences;
    }
}
