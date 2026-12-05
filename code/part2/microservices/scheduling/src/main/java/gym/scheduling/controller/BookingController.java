package gym.scheduling.controller;

import gym.scheduling.dto.BookClassRequest;
import gym.scheduling.dto.BookClassResponse;
import gym.scheduling.dto.BookingResponse;
import gym.scheduling.port.in.BookingCommandsUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Booking, cancelling and undo: the Part 1 URLs and JSON, which the gateway now routes to this service. Every
 * action goes through the undo history ({@link BookingCommandsUseCase}), so the member can take it back.
 *
 * <ul>
 *   <li><b>Booking:</b> a member holds at most 5 future bookings. Off-Peak members can book off-peak classes
 *       only, and a premium class costs €8 unless the member is on an Annual plan.</li>
 *   <li><b>Waitlist:</b> a full class has a first-come, first-served waitlist. When a place comes free, the
 *       first member who can still book gets it automatically and is notified.</li>
 *   <li><b>Cancelling:</b> less than 2 hours before the class costs €5. Trial members pay nothing, but a late
 *       cancellation still counts against their 2 bookings.</li>
 *   <li><b>Undo:</b> a member can take back their bookings and cancellations, newest first. Fees are not
 *       refunded.</li>
 * </ul>
 *
 * <p>A request the rules don't allow is refused with a 422 problem, and one that needs the Membership or
 * Billing service while it is down with 503.
 */
@RestController
public class BookingController {

    private final BookingCommandsUseCase commands;

    public BookingController(BookingCommandsUseCase commands) {
        this.commands = commands;
    }

    /**
     * Books a class: a place, or if the class is full, a place on its waitlist. {@code bookingId} and
     * {@code waitlistPosition} say which.
     *
     * @return 201; 404 if there is no such class or the member holds no current membership; 422 if a rule
     *         refuses it
     */
    @PostMapping("/classes/{classId}/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public BookClassResponse book(@PathVariable String classId, @Valid @RequestBody BookClassRequest request) {
        return BookClassResponse.from(request.memberId(), classId, commands.book(request.memberId(), classId));
    }

    /**
     * Cancels a booking, which frees the place for the first member on the waitlist who can still book.
     *
     * @return 200 with the cancelled booking; 404 if there is no such booking; 422 if it isn't booked or its
     *         class has started
     */
    @PostMapping("/bookings/{bookingId}/cancel")
    @ResponseStatus(HttpStatus.OK)
    public BookingResponse cancel(@PathVariable String bookingId) {
        return BookingResponse.from(commands.cancel(bookingId));
    }

    /**
     * Takes back the member's most recent booking or cancellation. Calling it again takes back the one before.
     * The history is cleared if the service restarts.
     *
     * @return 204; 422 if there is nothing to undo or it is too late, e.g. the place has been taken
     */
    @PostMapping("/members/{memberId}/bookings/undo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void undo(@PathVariable String memberId) {
        commands.undoLast(memberId);
    }
}
