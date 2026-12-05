package gym.scheduling.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.scheduling.domain.Booking;
import gym.scheduling.domain.BookingResult;
import gym.scheduling.domain.BookingStatus;
import gym.scheduling.domain.GymClass;
import gym.scheduling.domain.NotFoundException;
import gym.scheduling.domain.RuleViolationException;
import gym.scheduling.port.out.ServiceUnavailableException;
import gym.scheduling.service.BookingServiceTest.InMemoryBookingRepository;
import gym.scheduling.service.BookingServiceTest.InMemoryGymClassRepository;
import gym.scheduling.support.FakeBilling;
import gym.scheduling.support.FakeMemberships;
import gym.scheduling.support.FakeMemberships.Status;
import gym.scheduling.support.RecordedNotifications;
import gym.scheduling.support.TestClock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/**
 * The Command pattern: booking and cancelling are kept per member and can be taken back, newest first. The
 * receiver is the real {@link BookingService}, with the Membership and Billing services faked.
 */
class BookingCommandServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 2);
    private static final LocalDateTime SPIN_STARTS = LocalDateTime.of(2026, 11, 6, 18, 0);

    private final InMemoryGymClassRepository classes = new InMemoryGymClassRepository();
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final FakeMemberships memberships = new FakeMemberships();
    private final FakeBilling billing = new FakeBilling();
    private final RecordedNotifications notifications = new RecordedNotifications();
    private final TestClock clock = new TestClock(TODAY);

    private final BookingService receiver = new BookingService(classes, bookings, memberships, billing, notifications, clock);
    private final BookingCommandService commands = new BookingCommandService(receiver, receiver, receiver);

    @Test
    void undoingABookingGivesUpThePlace() {
        spinClass(10);
        activeMembership("m1");
        Booking booking = commands.book("m1", "c1").booking();

        commands.undoLast("m1");

        assertEquals(BookingStatus.CANCELLED, statusOf(booking));
    }

    @Test
    void undoingABookingPromotesTheFirstOnTheWaitlist() {
        spinClass(1);
        activeMembership("m1");
        activeMembership("m2");
        commands.book("m1", "c1");
        commands.book("m2", "c1");

        commands.undoLast("m1");

        assertTrue(bookings.findAll().stream().anyMatch(booking -> booking.isBooked() && booking.memberId().equals("m2")));
        assertEquals("m2", notifications.getFirst().memberId());
    }

    @Test
    void undoingABookingHandsBackATrialBooking() {
        spinClass(10);
        trialMembership("m1");
        commands.book("m1", "c1");

        commands.undoLast("m1");

        assertEquals(0, memberships.trialBookingsUsed("m1"));
    }

    @Test
    void aLateUndoStillCountsAgainstTheTrial() {
        // BR-B3: otherwise undo would be a way round the rule
        lateClass();
        trialMembership("m1");
        commands.book("m1", "c1");

        commands.undoLast("m1");

        assertEquals(1, memberships.trialBookingsUsed("m1"));
    }

    @Test
    void aLateUndoStillPaysTheLateFee() {
        lateClass();
        activeMembership("m1");
        commands.book("m1", "c1");

        commands.undoLast("m1");

        assertEquals(1, billing.charges.size());
    }

    @Test
    void undoingAWaitlistPlaceLeavesTheWaitlist() {
        spinClass(1);
        activeMembership("m1");
        activeMembership("m2");
        activeMembership("m3");
        commands.book("m1", "c1");
        commands.book("m2", "c1");
        BookingResult third = commands.book("m3", "c1");
        assertEquals(2, third.waitlistPosition());

        commands.undoLast("m2");

        GymClass spin = classes.findById("c1").orElseThrow();
        assertFalse(spin.waitlist().contains("m2"));
        assertEquals(1, spin.waitlist().positionOf("m3"));
    }

    @Test
    void aMemberPromotedSinceCannotUndoTheirWaitlistPlace() {
        spinClass(1);
        activeMembership("m1");
        activeMembership("m2");
        Booking booking = commands.book("m1", "c1").booking();
        commands.book("m2", "c1");
        commands.cancel(booking.bookingId());

        assertThrows(RuleViolationException.class, () -> commands.undoLast("m2"));
    }

    @Test
    void undoingACancelGivesThePlaceBackWithoutChargingAgain() {
        premiumClass();
        trialMembership("m1");
        Booking booking = commands.book("m1", "c1").booking();
        commands.cancel(booking.bookingId());

        commands.undoLast("m1");

        assertEquals(BookingStatus.BOOKED, statusOf(booking));
        assertEquals(1, billing.charges.size());
    }

    @Test
    void aTrialThatUsedItsBookingsCanStillUndoACancel() {
        spinClass(10);
        classes.save(GymClass.schedule("c2", "Yoga", SPIN_STARTS, 10, false));
        trialMembership("m1");
        Booking booking = commands.book("m1", "c1").booking();
        commands.book("m1", "c2");
        commands.undoLast("m1");
        commands.book("m1", "c2");
        commands.cancel(booking.bookingId());

        commands.undoLast("m1");

        assertEquals(BookingStatus.BOOKED, statusOf(booking));
        assertEquals(2, memberships.trialBookingsUsed("m1"));
    }

    @Test
    void aCancelCannotBeUndoneOnceThePlaceWentToTheWaitlist() {
        spinClass(1);
        activeMembership("m1");
        activeMembership("m2");
        Booking booking = commands.book("m1", "c1").booking();
        commands.book("m2", "c1");
        commands.cancel(booking.bookingId());

        assertThrows(RuleViolationException.class, () -> commands.undoLast("m1"));
        assertEquals(BookingStatus.CANCELLED, statusOf(booking));
    }

    @Test
    void aCancelCannotBeUndoneOnceTheClassHasStarted() {
        spinClass(10);
        activeMembership("m1");
        Booking booking = commands.book("m1", "c1").booking();
        commands.cancel(booking.bookingId());
        clock.advanceDays(5);

        assertThrows(RuleViolationException.class, () -> commands.undoLast("m1"));
    }

    @Test
    void aCancelCannotBeUndoneOnceTheMemberIsFrozen() {
        spinClass(10);
        activeMembership("m1");
        Booking booking = commands.book("m1", "c1").booking();
        commands.cancel(booking.bookingId());
        memberships.moveTo("m1", Status.FROZEN);

        assertThrows(RuleViolationException.class, () -> commands.undoLast("m1"));
    }

    @Test
    void aRefusedUndoIsKeptAndCanBeTriedAgain() {
        spinClass(1);
        activeMembership("m1");
        activeMembership("m2");
        Booking first = commands.book("m1", "c1").booking();
        commands.cancel(first.bookingId());
        commands.book("m2", "c1");
        assertThrows(RuleViolationException.class, () -> commands.undoLast("m1"));

        commands.undoLast("m2");
        commands.undoLast("m1");

        assertEquals(BookingStatus.BOOKED, statusOf(first));
    }

    @Test
    void undoGoesBackOneActionAtATime() {
        spinClass(10);
        activeMembership("m1");
        Booking booking = commands.book("m1", "c1").booking();
        commands.cancel(booking.bookingId());

        commands.undoLast("m1");
        assertEquals(BookingStatus.BOOKED, statusOf(booking));

        commands.undoLast("m1");
        assertEquals(BookingStatus.CANCELLED, statusOf(booking));
        assertThrows(RuleViolationException.class, () -> commands.undoLast("m1"));
    }

    @Test
    void oneMembersUndoLeavesAnothersActionsAlone() {
        spinClass(10);
        activeMembership("m1");
        activeMembership("m2");
        Booking booking = commands.book("m1", "c1").booking();

        assertThrows(RuleViolationException.class, () -> commands.undoLast("m2"));
        assertEquals(BookingStatus.BOOKED, statusOf(booking));
    }

    @Test
    void aRefusedBookingLeavesNothingToUndo() {
        spinClass(10);

        assertThrows(NotFoundException.class, () -> commands.book("m1", "c1"));
        assertThrows(RuleViolationException.class, () -> commands.undoLast("m1"));
    }

    @Test
    void aRestoredBookingIsRefusedIfTheMemberHoldsAPlaceAgain() {
        // Only reachable by calling the receiver directly, as the history undoes the newest action first
        spinClass(10);
        activeMembership("m1");
        Booking first = commands.book("m1", "c1").booking();
        commands.cancel(first.bookingId());
        commands.book("m1", "c1");

        assertThrows(RuleViolationException.class, () -> receiver.restoreBooking(first.bookingId()));
    }

    @Test
    void anUndoThatFailsBecauseMembershipIsDownIsKeptForLater() {
        // New in Part 2: the receiver asks another service, which can be down. Nothing changes and the
        // command stays in the history, so the member can undo once the service is back
        spinClass(10);
        activeMembership("m1");
        Booking booking = commands.book("m1", "c1").booking();
        commands.cancel(booking.bookingId());
        memberships.down = true;

        assertThrows(ServiceUnavailableException.class, () -> commands.undoLast("m1"));
        assertEquals(BookingStatus.CANCELLED, statusOf(booking));

        memberships.down = false;
        commands.undoLast("m1");
        assertEquals(BookingStatus.BOOKED, statusOf(booking));
    }

    private BookingStatus statusOf(Booking booking) {
        return bookings.findById(booking.bookingId()).orElseThrow().status();
    }

    private void spinClass(int capacity) {
        classes.save(GymClass.schedule("c1", "Spin", SPIN_STARTS, capacity, false));
    }

    private void premiumClass() {
        classes.save(GymClass.schedule("c1", "Reformer", SPIN_STARTS, 10, true));
    }

    private void lateClass() {
        classes.save(GymClass.schedule("c1", "Spin", TODAY.atTime(10, 0), 10, false));
    }

    private void activeMembership(String memberId) {
        memberships.active(memberId);
    }

    private void trialMembership(String memberId) {
        memberships.trial(memberId);
    }
}
