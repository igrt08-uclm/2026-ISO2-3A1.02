package es.uclm.esi.iso2.common.reports.domain;

import java.time.LocalDateTime;

/** A text added to a validated report, which stays as it was (UC09, D66). An addendum is never edited. */
public class Addendum {
    private final String addendumId;
    private final String reportId;
    private final String author;
    private final LocalDateTime addedAt;
    private final String text;

    /**
     * Creates an addendum.
     *
     * @param addendumId the identifier, for example {@code ADD-0001}
     * @param reportId the validated report that it completes
     * @param author the username of the physician who adds it
     * @param addedAt when it was added
     * @param text the added text
     */
    public Addendum(String addendumId, String reportId, String author, LocalDateTime addedAt, String text) {
        this.addendumId = addendumId;
        this.reportId = reportId;
        this.author = author;
        this.addedAt = addedAt;
        this.text = text;
    }

    /** Returns the identifier of the addendum. */
    public String getAddendumId() {
        return addendumId;
    }

    /** Returns the identifier of the report. */
    public String getReportId() {
        return reportId;
    }

    /** Returns the username of the author. */
    public String getAuthor() {
        return author;
    }

    /** Returns when the addendum was added. */
    public LocalDateTime getAddedAt() {
        return addedAt;
    }

    /** Returns the text of the addendum. */
    public String getText() {
        return text;
    }
}
