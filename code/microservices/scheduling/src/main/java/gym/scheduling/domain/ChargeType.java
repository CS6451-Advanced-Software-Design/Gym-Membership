package gym.scheduling.domain;

/**
 * The fees Scheduling asks the Billing service to add to a membership's next invoice. Billing knows more kinds
 * (e.g. the no-show penalty, which Attendance charges); these are the two that come from booking.
 */
public enum ChargeType {
    /**
     * BR-B6: €8 for a premium class, unless on Annual.
     */
    PREMIUM_SURCHARGE,
    /**
     * BR-B3: €5 for cancelling less than 2 hours before the class, unless on a Trial.
     */
    LATE_CANCELLATION
}
