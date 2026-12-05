package gym.scheduling.service;

import gym.scheduling.domain.Booking;
import gym.scheduling.domain.BookingStatus;
import gym.scheduling.domain.GymClass;
import gym.scheduling.domain.NoShows;
import gym.scheduling.domain.NotFoundException;
import gym.scheduling.port.out.BookingRepository;
import gym.scheduling.port.out.GymClassRepository;
import java.time.LocalDateTime;

/**
 * The questions {@link BookingService} asks about stored bookings and classes. It only reads, so the rules about
 * what happens next stay in the service. In the monolith it also found memberships; those now come from the
 * Membership service through {@link gym.scheduling.port.out.Memberships}.
 */
class BookingQueries {

    private final GymClassRepository classes;
    private final BookingRepository bookings;

    BookingQueries(GymClassRepository classes, BookingRepository bookings) {
        this.classes = classes;
        this.bookings = bookings;
    }

    Booking findBooking(String bookingId) {
        return bookings.findById(bookingId).orElseThrow(() -> new NotFoundException("Booking", bookingId));
    }

    GymClass findClass(String classId) {
        return classes.findById(classId).orElseThrow(() -> new NotFoundException("Class", classId));
    }

    GymClass classOf(Booking booking) {
        return findClass(booking.classId());
    }

    /**
     * BR-B4: worked out from the member's no-shows each time, so there is no suspension to store or clear. The
     * no-shows are Scheduling's own bookings, so this needs no call to another service.
     */
    boolean isSuspended(String memberId, LocalDateTime now) {
        return new NoShows(bookings.findAll().stream()
                .filter(booking -> booking.status() == BookingStatus.NO_SHOW && booking.memberId().equals(memberId))
                .map(booking -> classOf(booking).startTime())
                .toList())
                .suspendBookingAt(now);
    }

    boolean holdsAPlace(String memberId, String classId) {
        return bookings.findAll().stream()
                .anyMatch(booking -> booking.isBooked() && booking.memberId().equals(memberId) && booking.classId().equals(classId));
    }

    /**
     * BR-B5: the places the member holds in classes that haven't started yet.
     */
    long futureBookings(String memberId, LocalDateTime now) {
        return bookings.findAll().stream()
                .filter(booking -> booking.isBooked() && booking.memberId().equals(memberId))
                .filter(booking -> classes.findById(booking.classId()).filter(gymClass -> !gymClass.hasStarted(now)).isPresent())
                .count();
    }

    int placesTaken(String classId) {
        return (int) bookings.findAll().stream()
                .filter(booking -> booking.isBooked() && booking.classId().equals(classId))
                .count();
    }
}
