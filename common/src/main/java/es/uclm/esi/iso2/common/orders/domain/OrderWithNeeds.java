package es.uclm.esi.iso2.common.orders.domain;

import java.util.List;

/**
 * A clinical order together with its scheduling needs, as the metrics and the reports of C9 read them (UC11, UC16).
 * It is built when it is read and it is never stored.
 */
public class OrderWithNeeds {
    private final ClinicalOrder order;
    private final List<SchedulingNeed> needs;

    /**
     * Creates the view.
     *
     * @param order the order
     * @param needs the scheduling needs of the order, in any state
     */
    public OrderWithNeeds(ClinicalOrder order, List<SchedulingNeed> needs) {
        this.order = order;
        this.needs = List.copyOf(needs);
    }

    /**
     * Returns the order.
     *
     * @return the clinical order, diagnostic or follow-up
     */
    public ClinicalOrder getOrder() {
        return order;
    }

    /**
     * Returns the scheduling needs of the order.
     *
     * @return the needs, by due date and then by id; never null
     */
    public List<SchedulingNeed> getNeeds() {
        return needs;
    }
}
