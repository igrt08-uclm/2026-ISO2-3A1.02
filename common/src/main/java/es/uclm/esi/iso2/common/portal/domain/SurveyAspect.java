package es.uclm.esi.iso2.common.portal.domain;

/** An aspect of the visit that a patient rates from 1 to 5 in a satisfaction survey (UC04, D54). */
public enum SurveyAspect {
    /** The quality of the care received. */
    CARE_QUALITY,
    /** The waiting time before the test. */
    WAITING_TIME,
    /** The communication with the staff. */
    COMMUNICATION,
    /** The facilities of the centre. */
    FACILITIES
}
