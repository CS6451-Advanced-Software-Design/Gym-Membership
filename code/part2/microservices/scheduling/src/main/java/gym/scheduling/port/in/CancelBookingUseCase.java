package gym.scheduling.port.in;

import gym.scheduling.domain.Booking;

/**
 * UC3: Cancel Booking. Gives up a member's place in a class.
 */
public interface CancelBookingUseCase {

    /**
     * Cancels the booking, which frees its place in the class. Less than 2 hours before the class this costs
     * a late-cancellation fee, unless the member is on a Trial (BR-B3). The place then goes to the first member
     * on the waitlist who can still book, and they are notified (BR-B2).
     *
     * <p>Pre: the booking exists, is BOOKED, and its class hasn't started. Post: the booking is CANCELLED
     * and no longer holds a place.
     *
     * @return the cancelled booking
     * @throws gym.scheduling.domain.NotFoundException if there is no such booking
     * @throws gym.scheduling.domain.RuleViolationException if the booking isn't BOOKED or its class has started
     */
    Booking cancel(String bookingId);
}
