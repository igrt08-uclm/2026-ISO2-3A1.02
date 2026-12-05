package es.uclm.esi.iso2.common.portal.domain;

import java.time.LocalDateTime;

/**
 * An addendum of a validated report as the patient portal shows it (UC03): when it was added, who wrote it and its
 * text. It is built when a procedure is opened and it is not stored.
 */
public class PatientReportAddendum {
    private final LocalDateTime createdAt;
    private final String author;
    private final String text;

    /**
     * Creates the view of an addendum.
     *
     * @param createdAt when the addendum was added
     * @param author the username of the physician who wrote it
     * @param text the text of the addendum
     */
    public PatientReportAddendum(LocalDateTime createdAt, String author, String text) {
        this.createdAt = createdAt;
        this.author = author;
        this.text = text;
    }

    /**
     * Returns when the addendum was added.
     *
     * @return when the addendum was added
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the username of the physician who wrote the addendum.
     *
     * @return the username of the physician who wrote the addendum
     */
    public String getAuthor() {
        return author;
    }

    /**
     * Returns the text of the addendum.
     *
     * @return the text of the addendum
     */
    public String getText() {
        return text;
    }
}
