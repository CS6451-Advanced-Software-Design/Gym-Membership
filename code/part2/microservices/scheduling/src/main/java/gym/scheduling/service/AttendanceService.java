package gym.scheduling.service;

import gym.scheduling.domain.Booking;
import gym.scheduling.domain.ChargeType;
import gym.scheduling.domain.Money;
import gym.scheduling.domain.RuleViolationException;
import gym.scheduling.port.in.RecordAttendanceUseCase;
import gym.scheduling.port.out.Billing;
import gym.scheduling.port.out.BookingRepository;
import gym.scheduling.port.out.GymClassRepository;
import gym.scheduling.port.out.Memberships;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;

/**
 * UC8: what an instructor records once a class has started. It is kept apart from {@link BookingService} because
 * these bookings can no longer be booked, cancelled or undone, which also means the two never change the same one.
 */
@Service
public class AttendanceService implements RecordAttendanceUseCase {

    /**
     * BR-B4: what missing a booked class costs.
     */
    private static final Money NO_SHOW_FEE = Money.euros(5);

    private final BookingRepository bookings;
    private final Memberships memberships;
    private final Billing billing;
    private final Clock clock;
    private final BookingQueries queries;

    public AttendanceService(
            GymClassRepository classes,
            BookingRepository bookings,
            Memberships memberships,
            Billing billing,
            Clock clock) {
        this.bookings = bookings;
        this.memberships = memberships;
        this.billing = billing;
        this.clock = clock;
        this.queries = new BookingQueries(classes, bookings);
    }

    @Override
    public synchronized Booking markAttended(String bookingId) {
        return bookings.save(startedBooking(bookingId).attend());
    }

    @Override
    public synchronized Booking markNoShow(String bookingId) {
        // Marked first, so a booking that can't be a no-show is refused before any fee is charged
        Booking noShow = startedBooking(bookingId).noShow();
        memberships.currentAccess(noShow.memberId(), LocalDateTime.now(clock))
                .ifPresent(access -> billing.charge(access.membershipId(), ChargeType.NO_SHOW, NO_SHOW_FEE));
        return bookings.save(noShow);
    }

    /**
     * Attendance can only be known once the class has started.
     */
    private Booking startedBooking(String bookingId) {
        Booking booking = queries.findBooking(bookingId);
        if (!queries.classOf(booking).hasStarted(LocalDateTime.now(clock))) {
            throw new RuleViolationException("Class " + booking.classId() + " hasn't started yet");
        }
        return booking;
    }
}
