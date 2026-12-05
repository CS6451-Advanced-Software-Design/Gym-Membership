package gym.member.domain;

/**
 * Where a membership is in its lifecycle, as the Membership service reports it. Member only needs to tell a
 * current (not cancelled) membership from an old one.
 */
public enum MembershipStatus {
    TRIAL,
    ACTIVE,
    FROZEN,
    LAPSED,
    CANCELLED
}
