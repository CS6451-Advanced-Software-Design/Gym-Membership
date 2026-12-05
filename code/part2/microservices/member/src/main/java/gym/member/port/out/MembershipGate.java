package gym.member.port.out;

import java.time.LocalDateTime;

/**
 * Driven port to the Membership service, for the current-membership check-in rule. In the monolith,
 * {@code MemberService} read {@code MembershipRepository} directly and asked {@code Membership.canCheckIn};
 * now Membership owns that decision, so this asks over HTTP instead.
 */
public interface MembershipGate {

    /**
     * The member's current (not cancelled) membership, and whether its state and plan let them check in at
     * {@code at}.
     *
     * @throws gym.member.domain.NotFoundException if the member holds no current membership
     * @throws ServiceUnavailableException if the Membership service can't be reached
     */
    CurrentMembership currentMembership(String memberId, LocalDateTime at);

    /**
     * @param membershipId the current membership
     * @param canCheckIn its state and plan let the member in at the time asked
     */
    record CurrentMembership(String membershipId, boolean canCheckIn) {
    }
}
