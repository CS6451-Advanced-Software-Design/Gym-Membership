package gym.membership.port.in;

import gym.membership.domain.Membership;
import java.time.LocalDateTime;
import java.util.List;

/**
 * What the other services need from a membership. In the monolith Scheduling, Attendance and Billing read
 * and saved {@code Membership} objects themselves; now the memberships live here, so they ask.
 */
public interface ShareMembershipUseCase {

    /**
     * Whether a membership lets its member in at a time, from its state and its plan together. This is the
     * "access decision" data of the purified DFD, so the rules for it stay in one place.
     *
     * @param canCheckIn the state allows check-in, and so does the plan at that time (BR-M1)
     * @param canBook the state allows another booking, and the plan allows a class at that time (BR-B5)
     * @param paysLateCancellationFee true unless on a Trial (BR-B3)
     */
    record Access(Membership membership, boolean canCheckIn, boolean canBook, boolean paysLateCancellationFee) {
    }

    /**
     * @throws gym.membership.domain.NotFoundException if there is no such membership
     */
    Access access(String membershipId, LocalDateTime at);

    /**
     * @return every membership, oldest first, or with {@code memberId} only theirs
     */
    List<Membership> memberships(String memberId);

    /**
     * Counts a booked class against the 2 a Trial allows (BR-M2). Scheduling calls it when a place is taken.
     *
     * @throws gym.membership.domain.RuleViolationException if the state refuses the booking
     */
    Membership recordBooking(String membershipId);

    /**
     * Hands back a booking counted by {@link #recordBooking}, when one is cancelled or undone.
     */
    Membership undoBooking(String membershipId);
}
