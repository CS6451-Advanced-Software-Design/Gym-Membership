package gym.scheduling.domain;

import java.util.Objects;

/**
 * What a member's membership allows at one time, as the Membership service decides it. In the monolith
 * Scheduling read the {@code Membership} itself and asked it {@code canBook()}, {@code rules().allowsClassAt()}
 * and {@code paysLateCancellationFee()}. Memberships now live in the Membership service, so Scheduling asks it
 * once and keeps only these answers.
 *
 * @param membershipId the membership, e.g. to charge a fee to
 * @param memberId who holds it
 * @param plan its plan
 * @param trial true while the membership is in its Trial, the only state that counts its bookings (BR-M2)
 * @param canBook the state allows another booking, and the plan allows a class at that time (BR-B5)
 * @param paysLateCancellationFee true unless on a Trial (BR-B3)
 */
public record MembershipAccess(String membershipId, String memberId, PlanType plan, boolean trial, boolean canBook,
        boolean paysLateCancellationFee) {

    public MembershipAccess {
        Objects.requireNonNull(membershipId, "membershipId");
        Objects.requireNonNull(memberId, "memberId");
        Objects.requireNonNull(plan, "plan");
    }

    /**
     * BR-B6: a premium class costs extra, unless the member is on Annual.
     */
    public boolean paysPremiumSurcharge() {
        return plan != PlanType.ANNUAL;
    }
}
