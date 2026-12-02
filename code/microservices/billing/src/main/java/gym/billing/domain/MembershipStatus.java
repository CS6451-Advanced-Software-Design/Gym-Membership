package gym.billing.domain;

/**
 * Where a membership is in its lifecycle, as the Membership service reports it. Billing skips
 * {@link #CANCELLED} memberships and {@link #FROZEN} ones (BR-M3).
 */
public enum MembershipStatus {
    TRIAL,
    ACTIVE,
    FROZEN,
    LAPSED,
    CANCELLED
}
