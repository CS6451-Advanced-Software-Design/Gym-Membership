package gym.scheduling.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.scheduling.domain.Booking;
import gym.scheduling.domain.BookingStatus;
import gym.scheduling.domain.ChargeType;
import gym.scheduling.domain.GymClass;
import gym.scheduling.domain.Money;
import gym.scheduling.domain.NotFoundException;
import gym.scheduling.domain.RuleViolationException;
import gym.scheduling.port.out.BookingRepository;
import gym.scheduling.port.out.GymClassRepository;
import gym.scheduling.support.FakeBilling;
import gym.scheduling.support.FakeMemberships;
import gym.scheduling.support.InMemoryRepository;
import gym.scheduling.support.TestClock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * UC8: Record Attendance. Kept apart from booking: once a class has started, its bookings can only be marked.
 */
class AttendanceServiceTest {

    static class InMemoryGymClassRepository extends InMemoryRepository<GymClass, String> implements GymClassRepository {
        InMemoryGymClassRepository() {
            super(GymClass::classId);
        }
    }

    static class InMemoryBookingRepository extends InMemoryRepository<Booking, String> implements BookingRepository {
        InMemoryBookingRepository() {
            super(Booking::bookingId);
        }
    }

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 2);
    private static final LocalDateTime SPIN_STARTS = LocalDateTime.of(2026, 11, 2, 18, 0);

    private final InMemoryGymClassRepository classes = new InMemoryGymClassRepository();
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final FakeMemberships memberships = new FakeMemberships();
    private final FakeBilling billing = new FakeBilling();
    private final TestClock clock = new TestClock(TODAY);
    private final AttendanceService attendance = new AttendanceService(classes, bookings, memberships, billing, clock);

    @Test
    void attendingAClassStoresItAsAttended() {
        Booking booking = bookingForAClassThatHasStarted();

        Booking attended = attendance.markAttended(booking.bookingId());

        assertEquals(BookingStatus.ATTENDED, attended.status());
        assertEquals(Optional.of(attended), bookings.findById(booking.bookingId()));
        assertTrue(billing.charges.isEmpty());
    }

    @Test
    void aNoShowCostsFiveEuros() {
        // BR-B4
        Booking booking = bookingForAClassThatHasStarted();

        Booking noShow = attendance.markNoShow(booking.bookingId());

        assertEquals(BookingStatus.NO_SHOW, noShow.status());
        assertEquals(Optional.of(noShow), bookings.findById(booking.bookingId()));
        assertEquals(1, billing.charges.size());
        FakeBilling.Charge fee = billing.charges.getFirst();
        assertEquals("ms-m1", fee.membershipId());
        assertEquals(ChargeType.NO_SHOW, fee.type());
        assertEquals(Money.euros(5), fee.amount());
    }

    @Test
    void attendanceCannotBeRecordedBeforeTheClassStarts() {
        classes.save(GymClass.schedule("c1", "Spin", SPIN_STARTS, 10, false));
        bookings.save(Booking.book("b1", "m1", "c1", TODAY.atTime(9, 0)));

        assertThrows(RuleViolationException.class, () -> attendance.markAttended("b1"));
        assertThrows(RuleViolationException.class, () -> attendance.markNoShow("b1"));
        assertEquals(BookingStatus.BOOKED, bookings.findById("b1").orElseThrow().status());
        assertTrue(billing.charges.isEmpty());
    }

    @Test
    void attendanceForAnUnknownBookingIsRefused() {
        assertThrows(NotFoundException.class, () -> attendance.markAttended("nobody"));
        assertThrows(NotFoundException.class, () -> attendance.markNoShow("nobody"));
    }

    @Test
    void aNoShowCannotBeChargedTwice() {
        Booking booking = bookingForAClassThatHasStarted();
        attendance.markNoShow(booking.bookingId());

        assertThrows(RuleViolationException.class, () -> attendance.markNoShow(booking.bookingId()));
        assertEquals(1, billing.charges.size());
    }

    @Test
    void aCancelledBookingCannotBeMarked() {
        classes.save(GymClass.schedule("c1", "Spin", SPIN_STARTS, 10, false));
        bookings.save(Booking.book("b1", "m1", "c1", SPIN_STARTS.minusDays(1)).cancel());
        clock.advanceDays(1);

        assertThrows(RuleViolationException.class, () -> attendance.markNoShow("b1"));
        assertTrue(billing.charges.isEmpty());
    }

    @Test
    void aMemberWhoLeftTheGymIsMarkedWithoutAFee() {
        Booking booking = bookingForAClassThatHasStarted();
        memberships.moveTo("m1", FakeMemberships.Status.CANCELLED);

        Booking noShow = attendance.markNoShow(booking.bookingId());

        assertEquals(BookingStatus.NO_SHOW, noShow.status());
        assertTrue(billing.charges.isEmpty());
    }

    private Booking bookingForAClassThatHasStarted() {
        classes.save(GymClass.schedule("c1", "Spin", SPIN_STARTS, 10, false));
        memberships.active("m1");
        Booking booking = bookings.save(Booking.book("b1", "m1", "c1", SPIN_STARTS.minusDays(1)));
        clock.advanceDays(1);
        return booking;
    }
}
