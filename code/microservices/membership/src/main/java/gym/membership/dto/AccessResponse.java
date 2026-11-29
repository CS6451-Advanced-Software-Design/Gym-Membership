package gym.membership.dto;

import gym.membership.domain.MembershipStatus;
import gym.membership.domain.PlanType;
import gym.membership.port.in.ShareMembershipUseCase.Access;

/**
 * The access decision for Scheduling and Attendance: what a membership allows at one time.
 *
 * @param membershipId the membership
 * @param memberId who holds it
 * @param plan its plan, e.g. so Scheduling knows an Annual plan pays no premium surcharge (BR-B6)
 * @param status where it is in its lifecycle
 * @param canCheckIn the state and the plan let the member in at that time
 * @param canBook the state allows another booking, and the plan allows a class at that time
 * @param paysLateCancellationFee true unless on a Trial
 */
public record AccessResponse(String membershipId, String memberId, PlanType plan, MembershipStatus status,
        boolean canCheckIn, boolean canBook, boolean paysLateCancellationFee) {

    public static AccessResponse from(Access access) {
        return new AccessResponse(access.membership().membershipId(), access.membership().memberId(),
                access.membership().plan(), access.membership().status(),
                access.canCheckIn(), access.canBook(), access.paysLateCancellationFee());
    }
}
