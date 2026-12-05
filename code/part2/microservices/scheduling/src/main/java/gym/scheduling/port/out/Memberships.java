package gym.scheduling.port.out;

import gym.scheduling.domain.MembershipAccess;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Driven port to the Membership service. In the monolith this was {@code MembershipRepository}: Scheduling found
 * the member's membership, asked it whether it could book and saved it after {@code recordBooking()}. The
 * memberships moved out, so the port now names the four things Scheduling asks of them.
 */
public interface Memberships {

    /**
     * What the member's current membership (the one that isn't cancelled) allows at {@code at}, e.g. a class's
     * start time.
     *
     * @return the access decision, or empty if the member holds no current membership
     * @throws ServiceUnavailableException if the Membership service can't be reached
     */
    Optional<MembershipAccess> currentAccess(String memberId, LocalDateTime at);

    /**
     * Counts a place taken against the 2 bookings a Trial allows (BR-M2).
     *
     * @throws gym.scheduling.domain.RuleViolationException if the membership's state refuses the booking
     * @throws ServiceUnavailableException if the Membership service can't be reached
     */
    void recordBooking(String membershipId);

    /**
     * Hands back a booking counted by {@link #recordBooking}, when it is undone or did not go through.
     *
     * @throws ServiceUnavailableException if the Membership service can't be reached
     */
    void undoBooking(String membershipId);
}
