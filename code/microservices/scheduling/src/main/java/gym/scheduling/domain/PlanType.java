package gym.scheduling.domain;

/**
 * The plans a membership can be on, as the Membership service names them. Scheduling only needs to know
 * which one is Annual (BR-B6), so the prices stay in the Membership service.
 */
public enum PlanType {
    MONTHLY,
    ANNUAL,
    STUDENT,
    OFF_PEAK
}
