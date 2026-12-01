package es.uclm.esi.iso2.common.orders.domain;

import java.util.List;

/**
 * A follow-up order of a patient with the scheduling needs that are still open for booking (UC05, C4 1.1.2). It is
 * computed when it is asked for and it is never saved. The order is returned even when it has no open needs, so that
 * the portal can show the follow-up with the text "No open scheduling needs".
 */
public class OpenFollowUpSchedule {
    private final FollowUpOrder order;
    private final List<SchedulingNeed> openNeeds;

    /**
     * Creates the view.
     *
     * @param order the follow-up order of the patient
     * @param openNeeds the open needs of the order; it may be empty and is copied defensively
     */
    public OpenFollowUpSchedule(FollowUpOrder order, List<SchedulingNeed> openNeeds) {
        this.order = order;
        this.openNeeds = openNeeds == null ? List.of() : List.copyOf(openNeeds);
    }

    /** Returns the follow-up order of the patient. */
    public FollowUpOrder getOrder() {
        return order;
    }

    /** Returns the open needs of the order, in the order in which they were created. */
    public List<SchedulingNeed> getOpenNeeds() {
        return openNeeds;
    }
}
