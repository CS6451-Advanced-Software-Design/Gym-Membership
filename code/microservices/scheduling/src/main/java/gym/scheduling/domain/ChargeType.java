package gym.scheduling.domain;

/**
 * The fees Scheduling asks the Billing service to add to a membership's next invoice. Billing knows more kinds;
 * these are the ones Scheduling itself charges, from booking and from recording attendance.
 */
public enum ChargeType {
    /**
     * BR-B6: €8 for a premium class, unless on Annual.
     */
    PREMIUM_SURCHARGE,
    /**
     * BR-B3: €5 for cancelling less than 2 hours before the class, unless on a Trial.
     */
    LATE_CANCELLATION,
    /**
     * BR-B4: €5 for missing a booked class.
     */
    NO_SHOW
}
