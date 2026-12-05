package gym.scheduling.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.scheduling.domain.Booking;
import gym.scheduling.domain.BookingResult;
import gym.scheduling.domain.BookingStatus;
import gym.scheduling.domain.ChargeType;
import gym.scheduling.domain.GymClass;
import gym.scheduling.domain.Money;
import gym.scheduling.domain.NotFoundException;
import gym.scheduling.domain.Notification;
import gym.scheduling.domain.PlanType;
import gym.scheduling.domain.RuleViolationException;
import gym.scheduling.port.out.BookingRepository;
import gym.scheduling.port.out.GymClassRepository;
import gym.scheduling.port.out.ServiceUnavailableException;
import gym.scheduling.support.FakeBilling;
import gym.scheduling.support.FakeBilling.Charge;
import gym.scheduling.support.FakeMemberships;
import gym.scheduling.support.FakeMemberships.Status;
import gym.scheduling.support.InMemoryRepository;
import gym.scheduling.support.RecordedNotifications;
import gym.scheduling.support.TestClock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

/**
 * The Part 1 booking rules, now with the Membership and Billing services faked. The tests that only make sense
 * across the network (a service that is down) are at the end.
 */
class BookingServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 2);
    private static final LocalDateTime SPIN_STARTS = LocalDateTime.of(2026, 11, 6, 18, 0);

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

    private final InMemoryGymClassRepository classes = new InMemoryGymClassRepository();
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final FakeMemberships memberships = new FakeMemberships();
    private final FakeBilling billing = new FakeBilling();
    private final List<Charge> charges = billing.charges;
    private final RecordedNotifications notifications = new RecordedNotifications();
    private final TestClock clock = new TestClock(TODAY);

    private final BookingService service = new BookingService(classes, bookings, memberships, billing, notifications, clock);

    @Test
    void bookingAClassStoresAPlaceForTheMember() {
        spinClass(10);
        memberships.active("m1");

        BookingResult result = service.book("m1", "c1");

        assertFalse(result.isWaitlisted());
        Booking booking = result.booking();
        assertEquals("m1", booking.memberId());
        assertEquals("c1", booking.classId());
        assertEquals(BookingStatus.BOOKED, booking.status());
        assertEquals(TODAY.atTime(9, 0), booking.bookedAt());
        assertTrue(bookings.findById(booking.bookingId()).isPresent());
    }

    @Test
    void bookingAnUnknownClassIsRefused() {
        memberships.active("m1");

        assertThrows(NotFoundException.class, () -> service.book("m1", "nobody"));
        assertTrue(bookings.findAll().isEmpty());
    }

    @Test
    void aClassThatHasStartedCannotBeBooked() {
        spinClass(10);
        memberships.active("m1");
        clock.advanceDays(5);

        assertThrows(RuleViolationException.class, () -> service.book("m1", "c1"));
        assertTrue(bookings.findAll().isEmpty());
    }

    @Test
    void aMemberWithoutACurrentMembershipCannotBook() {
        spinClass(10);

        assertThrows(NotFoundException.class, () -> service.book("m1", "c1"));
    }

    @Test
    void aMemberWhoLeftTheGymCannotBook() {
        spinClass(10);
        memberships.active("m1");
        memberships.moveTo("m1", Status.CANCELLED);

        assertThrows(NotFoundException.class, () -> service.book("m1", "c1"));
    }

    @Test
    void aFrozenMembershipCannotBook() {
        spinClass(10);
        memberships.active("m1");
        memberships.moveTo("m1", Status.FROZEN);

        assertThrows(RuleViolationException.class, () -> service.book("m1", "c1"));
        assertTrue(bookings.findAll().isEmpty());
    }

    @Test
    void aMemberCannotBookTheSameClassTwice() {
        spinClass(10);
        memberships.active("m1");
        service.book("m1", "c1");

        assertThrows(RuleViolationException.class, () -> service.book("m1", "c1"));
        assertEquals(1, bookings.findAll().size());
    }

    @Test
    void aMemberCanRebookAfterCancelling() {
        spinClass(10);
        memberships.active("m1");
        bookings.save(service.book("m1", "c1").booking().cancel());

        Booking again = service.book("m1", "c1").booking();

        assertEquals(BookingStatus.BOOKED, again.status());
    }

    @Test
    void aFullClassPutsTheMemberOnTheWaitlist() {
        // BR-B1: one place, so the second member has to wait
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        service.book("m1", "c1");

        BookingResult result = service.book("m2", "c1");

        assertTrue(result.isWaitlisted());
        assertEquals(1, result.waitlistPosition());
        assertEquals(1, bookings.findAll().size());
        assertEquals(List.of("m2"), classes.findById("c1").orElseThrow().waitlist().memberIds());
    }

    @Test
    void theWaitlistIsFirstComeFirstServed() {
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        memberships.active("m3");
        service.book("m1", "c1");

        service.book("m3", "c1");
        BookingResult second = service.book("m2", "c1");

        assertEquals(2, second.waitlistPosition());
        assertEquals(List.of("m3", "m2"), classes.findById("c1").orElseThrow().waitlist().memberIds());
    }

    @Test
    void aMemberCannotJoinTheWaitlistTwice() {
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        service.book("m1", "c1");
        service.book("m2", "c1");

        assertThrows(RuleViolationException.class, () -> service.book("m2", "c1"));
    }

    @Test
    void aCancelledBookingFreesItsPlace() {
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        bookings.save(service.book("m1", "c1").booking().cancel());

        BookingResult result = service.book("m2", "c1");

        assertFalse(result.isWaitlisted());
    }

    @Test
    void aTrialMemberCanBookOnlyTwoClasses() {
        // BR-M2: the third booking is refused, and nothing is stored for it
        aClass("c1", 10);
        aClass("c2", 10);
        aClass("c3", 10);
        memberships.trial("m1");

        service.book("m1", "c1");
        service.book("m1", "c2");

        assertThrows(RuleViolationException.class, () -> service.book("m1", "c3"));
        assertEquals(2, bookings.findAll().size());
        assertEquals(2, memberships.trialBookingsUsed("m1"));
    }

    @Test
    void aCancelledBookingStillCountsAgainstTheTrial() {
        // BR-B3: cancelling doesn't give a Trial member the booking back
        aClass("c1", 10);
        aClass("c2", 10);
        aClass("c3", 10);
        memberships.trial("m1");
        service.cancel(service.book("m1", "c1").booking().bookingId());
        service.book("m1", "c2");

        assertThrows(RuleViolationException.class, () -> service.book("m1", "c3"));
    }

    @Test
    void joiningTheWaitlistDoesNotUseATrialBooking() {
        // BR-M2 counts bookings, and a member on the waitlist doesn't hold one yet
        aClass("c1", 1);
        memberships.active("m1");
        memberships.trial("m2");
        service.book("m1", "c1");

        service.book("m2", "c1");

        assertEquals(0, memberships.trialBookingsUsed("m2"));
    }

    @Test
    void anActiveMemberHasNoTrialLimit() {
        aClass("c1", 10);
        aClass("c2", 10);
        aClass("c3", 10);
        memberships.active("m1");

        service.book("m1", "c1");
        service.book("m1", "c2");
        service.book("m1", "c3");

        assertEquals(3, bookings.findAll().size());
    }

    @Test
    void anOffPeakMemberCanBookAClassInOffPeakHours() {
        // BR-B5: Friday at 11:00 is inside Off-Peak's 10:00-16:00
        classes.save(GymClass.schedule("c1", "Yoga", SPIN_STARTS.withHour(11), 10, false));
        memberships.add("m1", PlanType.OFF_PEAK, Status.ACTIVE);

        assertFalse(service.book("m1", "c1").isWaitlisted());
    }

    @Test
    void anOffPeakMemberCannotBookAClassOutsideOffPeakHours() {
        // BR-B5: Friday at 18:00 is outside Off-Peak's hours. Membership is asked about the class's start, not now
        aClass("c1", 10);
        memberships.add("m1", PlanType.OFF_PEAK, Status.ACTIVE);

        assertThrows(RuleViolationException.class, () -> service.book("m1", "c1"));
        assertTrue(bookings.findAll().isEmpty());
    }

    @Test
    void aMemberCanHoldAtMostFiveFutureBookings() {
        // BR-B5: the sixth is refused, and nothing is stored for it
        fiveBookings("m1");
        aClass("c6", 10);

        assertThrows(RuleViolationException.class, () -> service.book("m1", "c6"));
        assertEquals(5, bookings.findAll().size());
    }

    @Test
    void aMemberAtTheLimitCannotJoinAWaitlistEither() {
        fiveBookings("m1");
        aClass("full", 1);
        memberships.active("m2");
        service.book("m2", "full");

        assertThrows(RuleViolationException.class, () -> service.book("m1", "full"));
        assertTrue(classes.findById("full").orElseThrow().waitlist().memberIds().isEmpty());
    }

    @Test
    void aCancelledBookingDoesNotCountTowardsTheLimit() {
        fiveBookings("m1");
        Booking first = bookings.findAll().getFirst();
        bookings.save(first.cancel());
        aClass("c6", 10);

        assertFalse(service.book("m1", "c6").isWaitlisted());
    }

    @Test
    void aClassThatHasStartedDoesNotCountTowardsTheLimit() {
        classes.save(GymClass.schedule("today", "Spin", TODAY.atTime(18, 0), 10, false));
        memberships.active("m1");
        service.book("m1", "today");
        clock.advanceDays(1);
        for (int number = 1; number <= 5; number++) {
            aClass("c" + number, 10);
            service.book("m1", "c" + number);
        }

        assertEquals(6, bookings.findAll().size());
    }

    @Test
    void aPremiumClassCostsAnEightEuroSurcharge() {
        // BR-B6
        premiumClass(10);
        memberships.active("m1");

        service.book("m1", "premium");

        assertEquals(List.of(new Charge("ms-m1", ChargeType.PREMIUM_SURCHARGE, Money.euros(8))), charges);
    }

    @Test
    void anAnnualMemberPaysNoSurcharge() {
        // BR-B6: Annual is the one exemption
        premiumClass(10);
        memberships.add("m1", PlanType.ANNUAL, Status.ACTIVE);

        service.book("m1", "premium");

        assertEquals(1, bookings.findAll().size());
        assertTrue(charges.isEmpty());
    }

    @Test
    void aNormalClassHasNoSurcharge() {
        spinClass(10);
        memberships.active("m1");

        service.book("m1", "c1");

        assertTrue(charges.isEmpty());
    }

    @Test
    void aTrialMemberPaysTheSurchargeToo() {
        premiumClass(10);
        memberships.trial("m1");

        service.book("m1", "premium");

        assertEquals(1, charges.size());
    }

    @Test
    void joiningAPremiumWaitlistCostsNothingYet() {
        // The surcharge goes with a place, so a waiting member pays it when promoted
        premiumClass(1);
        memberships.add("m1", PlanType.ANNUAL, Status.ACTIVE);
        memberships.active("m2");
        service.book("m1", "premium");

        service.book("m2", "premium");

        assertTrue(charges.isEmpty());
    }

    @Test
    void aRefusedBookingLeavesNoSurchargeBehind() {
        premiumClass(10);
        memberships.active("m1");
        memberships.moveTo("m1", Status.FROZEN);

        assertThrows(RuleViolationException.class, () -> service.book("m1", "premium"));
        assertTrue(charges.isEmpty());
    }

    @Test
    void theLastPlaceGoesToOnlyOneMember() throws Exception {
        // Reading is slowed down so the requests overlap: unprotected, they would all see a free place
        InMemoryBookingRepository slowBookings = new InMemoryBookingRepository() {
            @Override
            public List<Booking> findAll() {
                pause();
                return super.findAll();
            }
        };
        BookingService racing = new BookingService(classes, slowBookings, memberships, billing, notifications, clock);
        spinClass(1);
        List<String> members = List.of("m1", "m2", "m3", "m4", "m5", "m6", "m7", "m8");
        members.forEach(memberships::active);

        try (ExecutorService threads = Executors.newFixedThreadPool(members.size())) {
            List<Callable<BookingResult>> requests = new ArrayList<>();
            members.forEach(member -> requests.add(() -> racing.book(member, "c1")));
            for (Future<BookingResult> request : threads.invokeAll(requests)) {
                request.get();
            }
        }

        assertEquals(1, slowBookings.findAll().size());
        assertEquals(7, classes.findById("c1").orElseThrow().waitlist().size());
    }

    private static void pause() {
        try {
            Thread.sleep(5);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void cancellingABookingStoresItAsCancelled() {
        spinClass(10);
        memberships.active("m1");
        Booking booking = service.book("m1", "c1").booking();

        Booking cancelled = service.cancel(booking.bookingId());

        assertEquals(BookingStatus.CANCELLED, cancelled.status());
        assertEquals(Optional.of(cancelled), bookings.findById(booking.bookingId()));
    }

    @Test
    void cancellingFreesThePlaceForAnotherMember() {
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        Booking booking = service.book("m1", "c1").booking();

        service.cancel(booking.bookingId());

        assertFalse(service.book("m2", "c1").isWaitlisted());
    }

    @Test
    void cancellingAnUnknownBookingIsRefused() {
        assertThrows(NotFoundException.class, () -> service.cancel("nobody"));
    }

    @Test
    void aBookingCannotBeCancelledTwice() {
        spinClass(10);
        memberships.active("m1");
        Booking booking = service.book("m1", "c1").booking();
        service.cancel(booking.bookingId());

        assertThrows(RuleViolationException.class, () -> service.cancel(booking.bookingId()));
    }

    @Test
    void aBookingCannotBeCancelledOnceItsClassHasStarted() {
        spinClass(10);
        memberships.active("m1");
        Booking booking = service.book("m1", "c1").booking();
        clock.advanceDays(5);

        assertThrows(RuleViolationException.class, () -> service.cancel(booking.bookingId()));
        assertEquals(BookingStatus.BOOKED, bookings.findById(booking.bookingId()).orElseThrow().status());
    }

    @Test
    void cancellingUnderTwoHoursBeforeTheClassCostsFiveEuros() {
        // BR-B3: the clock says 09:00 and the class starts at 10:00
        classAt(TODAY.atTime(10, 0));
        memberships.active("m1");
        Booking booking = service.book("m1", "soon").booking();

        service.cancel(booking.bookingId());

        assertEquals(List.of(new Charge("ms-m1", ChargeType.LATE_CANCELLATION, Money.euros(5))), charges);
    }

    @Test
    void cancellingExactlyTwoHoursBeforeTheClassIsFree() {
        // BR-B3 says less than 2 hours, so 09:00 for an 11:00 class isn't late
        classAt(TODAY.atTime(11, 0));
        memberships.active("m1");
        Booking booking = service.book("m1", "soon").booking();

        service.cancel(booking.bookingId());

        assertTrue(charges.isEmpty());
    }

    @Test
    void cancellingInGoodTimeIsFree() {
        spinClass(10);
        memberships.active("m1");
        Booking booking = service.book("m1", "c1").booking();

        service.cancel(booking.bookingId());

        assertTrue(charges.isEmpty());
    }

    @Test
    void aTrialMemberPaysNoLateCancellationFee() {
        // BR-B3: no fee for a Trial, but the booking still counts against its 2
        classAt(TODAY.atTime(10, 0));
        memberships.trial("m1");
        Booking booking = service.book("m1", "soon").booking();

        service.cancel(booking.bookingId());

        assertTrue(charges.isEmpty());
        assertEquals(1, memberships.trialBookingsUsed("m1"));
    }

    @Test
    void aRefusedCancellationCostsNothing() {
        classAt(TODAY.atTime(10, 0));
        memberships.active("m1");
        Booking booking = service.book("m1", "soon").booking();
        service.cancel(booking.bookingId());

        assertThrows(RuleViolationException.class, () -> service.cancel(booking.bookingId()));
        assertEquals(1, charges.size());
    }

    @Test
    void aMemberWhoLeftTheGymCanStillCancelWithoutAFee() {
        classAt(TODAY.atTime(10, 0));
        memberships.active("m1");
        Booking booking = service.book("m1", "soon").booking();
        memberships.moveTo("m1", Status.CANCELLED);

        service.cancel(booking.bookingId());

        assertTrue(charges.isEmpty());
        assertEquals(BookingStatus.CANCELLED, bookings.findById(booking.bookingId()).orElseThrow().status());
    }

    @Test
    void cancellingPromotesTheFirstMemberOnTheWaitlist() {
        // BR-B2: m2 waited longest, so m2 gets the place and m3 moves up
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        memberships.active("m3");
        Booking booking = service.book("m1", "c1").booking();
        service.book("m2", "c1");
        service.book("m3", "c1");

        service.cancel(booking.bookingId());

        Booking promoted = placeHeldBy("m2");
        assertEquals("c1", promoted.classId());
        assertEquals(TODAY.atTime(9, 0), promoted.bookedAt());
        assertEquals(List.of("m3"), classes.findById("c1").orElseThrow().waitlist().memberIds());
    }

    @Test
    void aPromotedTrialMemberUsesOneOfTheirBookings() {
        // BR-M2: joining the waitlist cost nothing, but getting the place does
        spinClass(1);
        memberships.active("m1");
        memberships.trial("m2");
        Booking booking = service.book("m1", "c1").booking();
        service.book("m2", "c1");

        service.cancel(booking.bookingId());

        assertEquals(1, memberships.trialBookingsUsed("m2"));
    }

    @Test
    void aPromotedMemberPaysThePremiumSurcharge() {
        // BR-B6: the surcharge goes with the place
        premiumClass(1);
        memberships.add("m1", PlanType.ANNUAL, Status.ACTIVE);
        memberships.active("m2");
        Booking booking = service.book("m1", "premium").booking();
        service.book("m2", "premium");

        service.cancel(booking.bookingId());

        assertEquals(List.of(new Charge("ms-m2", ChargeType.PREMIUM_SURCHARGE, Money.euros(8))), charges);
    }

    @Test
    void aPromotedAnnualMemberPaysNoSurcharge() {
        premiumClass(1);
        memberships.active("m1");
        memberships.add("m2", PlanType.ANNUAL, Status.ACTIVE);
        Booking booking = service.book("m1", "premium").booking();
        charges.clear();
        service.book("m2", "premium");

        service.cancel(booking.bookingId());

        assertTrue(charges.isEmpty());
    }

    @Test
    void aMemberWhoCanNoLongerBookIsSkipped() {
        // m2 froze their membership while waiting, so the place goes to m3
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        memberships.active("m3");
        Booking booking = service.book("m1", "c1").booking();
        service.book("m2", "c1");
        service.book("m3", "c1");
        memberships.moveTo("m2", Status.FROZEN);

        service.cancel(booking.bookingId());

        assertEquals("c1", placeHeldBy("m3").classId());
        assertTrue(classes.findById("c1").orElseThrow().waitlist().memberIds().isEmpty());
        assertEquals(2, bookings.findAll().size());
    }

    @Test
    void aMemberAtTheBookingLimitIsSkipped() {
        // BR-B5: m2 reached 5 future bookings while waiting
        spinClass(1);
        memberships.active("m1");
        Booking booking = service.book("m1", "c1").booking();
        memberships.active("m2");
        service.book("m2", "c1");
        for (int number = 1; number <= Booking.MAX_FUTURE_BOOKINGS; number++) {
            aClass("other" + number, 10);
            service.book("m2", "other" + number);
        }

        service.cancel(booking.bookingId());

        assertTrue(classes.findById("c1").orElseThrow().waitlist().memberIds().isEmpty());
        assertEquals(Booking.MAX_FUTURE_BOOKINGS, bookings.findAll().stream().filter(Booking::isBooked).count());
    }

    @Test
    void anEmptyWaitlistLeavesThePlaceFree() {
        spinClass(1);
        memberships.active("m1");
        Booking booking = service.book("m1", "c1").booking();

        service.cancel(booking.bookingId());

        assertTrue(bookings.findAll().stream().noneMatch(Booking::isBooked));
    }

    @Test
    void aLateCancellationStillChargesTheFeeWhenSomeoneIsPromoted() {
        classes.save(GymClass.schedule("soon", "Spin", TODAY.atTime(10, 0), 1, false));
        memberships.active("m1");
        memberships.active("m2");
        Booking booking = service.book("m1", "soon").booking();
        service.book("m2", "soon");

        service.cancel(booking.bookingId());

        assertEquals(ChargeType.LATE_CANCELLATION, charges.getFirst().type());
        assertEquals("ms-m1", charges.getFirst().membershipId());
        assertEquals("soon", placeHeldBy("m2").classId());
    }

    @Test
    void threeNoShowsInThirtyDaysSuspendBooking() {
        // BR-B4: the no-shows are Scheduling's own bookings, so no other service is asked
        spinClass(10);
        memberships.active("m1");
        threeRecentNoShows("m1");

        assertThrows(RuleViolationException.class, () -> service.book("m1", "c1"));
        assertEquals(3, bookings.findAll().size());
    }

    @Test
    void twoNoShowsDoNotSuspendBooking() {
        spinClass(10);
        memberships.active("m1");
        noShow("m1", "past1", TODAY.minusDays(9).atTime(9, 0));
        noShow("m1", "past2", TODAY.minusDays(6).atTime(9, 0));

        assertFalse(service.book("m1", "c1").isWaitlisted());
    }

    @Test
    void theSuspensionEndsAfterSevenDays() {
        // The third no-show was 3 days ago, so 4 more days end the suspension
        spinClass(10);
        memberships.active("m1");
        threeRecentNoShows("m1");
        clock.advanceDays(4);

        assertFalse(service.book("m1", "c1").isWaitlisted());
    }

    @Test
    void anotherMembersNoShowsDoNotCount() {
        spinClass(10);
        memberships.active("m1");
        threeRecentNoShows("m2");

        assertFalse(service.book("m1", "c1").isWaitlisted());
    }

    @Test
    void aSuspendedMemberIsSkippedOnTheWaitlist() {
        // m2 picked up the no-shows while waiting, so the place goes to m3
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        memberships.active("m3");
        Booking booking = service.book("m1", "c1").booking();
        service.book("m2", "c1");
        service.book("m3", "c1");
        threeRecentNoShows("m2");

        service.cancel(booking.bookingId());

        assertEquals("c1", placeHeldBy("m3").classId());
    }

    @Test
    void aPromotedMemberIsToldAboutTheirPlace() {
        // BR-B2
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        Booking booking = service.book("m1", "c1").booking();
        service.book("m2", "c1");

        service.cancel(booking.bookingId());

        assertEquals(1, notifications.size());
        Notification notice = notifications.getFirst();
        assertEquals("m2", notice.memberId());
        assertEquals("You have a place in Spin", notice.subject());
        assertTrue(notice.message().contains("2026-11-06 at 18:00"));
    }

    @Test
    void onlyTheFirstWaitingMemberIsPromotedAndTold() {
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        memberships.active("m3");
        Booking booking = service.book("m1", "c1").booking();
        service.book("m2", "c1");
        service.book("m3", "c1");

        service.cancel(booking.bookingId());

        assertEquals(List.of("m2"), notifications.stream().map(Notification::memberId).toList());
        assertEquals("c1", placeHeldBy("m2").classId());
        assertEquals(1, classes.findById("c1").orElseThrow().waitlist().positionOf("m3"));
    }

    @Test
    void nobodyIsToldWhenNobodyIsPromoted() {
        spinClass(10);
        memberships.active("m1");
        Booking booking = service.book("m1", "c1").booking();

        service.cancel(booking.bookingId());

        assertTrue(notifications.isEmpty());
    }

    @Test
    void aMemberSkippedOnTheWaitlistIsNotTold() {
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        memberships.active("m3");
        Booking booking = service.book("m1", "c1").booking();
        service.book("m2", "c1");
        service.book("m3", "c1");
        threeRecentNoShows("m2");

        service.cancel(booking.bookingId());

        assertEquals(List.of("m3"), notifications.stream().map(Notification::memberId).toList());
    }

    @Test
    void bookingAPlaceDirectlySendsNoNotification() {
        spinClass(10);
        memberships.active("m1");

        service.book("m1", "c1");

        assertTrue(notifications.isEmpty());
    }

    @Test
    void undoingAnOnTimeBookingHandsTheTrialBookingBack() {
        // BR-B3: only an on-time one is handed back
        spinClass(10);
        memberships.trial("m1");
        Booking booking = service.book("m1", "c1").booking();

        Booking undone = service.undoBooking(booking.bookingId());

        assertEquals(BookingStatus.CANCELLED, undone.status());
        assertEquals(0, memberships.trialBookingsUsed("m1"));
    }

    @Test
    void undoingALateBookingStillCountsAgainstTheTrial() {
        classAt(TODAY.atTime(10, 0));
        memberships.trial("m1");
        Booking booking = service.book("m1", "soon").booking();

        service.undoBooking(booking.bookingId());

        assertEquals(1, memberships.trialBookingsUsed("m1"));
    }

    @Test
    void undoingALateBookingStillChargesTheFee() {
        classAt(TODAY.atTime(10, 0));
        memberships.active("m1");
        Booking booking = service.book("m1", "soon").booking();

        service.undoBooking(booking.bookingId());

        assertEquals(ChargeType.LATE_CANCELLATION, charges.getFirst().type());
    }

    @Test
    void aMemberCanLeaveTheWaitlist() {
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        service.book("m1", "c1");
        service.book("m2", "c1");

        service.leaveWaitlist("m2", "c1");

        assertTrue(classes.findById("c1").orElseThrow().waitlist().memberIds().isEmpty());
    }

    @Test
    void aCancelledBookingCanBeRestored() {
        spinClass(10);
        memberships.active("m1");
        Booking booking = service.book("m1", "c1").booking();
        service.cancel(booking.bookingId());

        Booking restored = service.restoreBooking(booking.bookingId());

        assertEquals(BookingStatus.BOOKED, restored.status());
        assertEquals(booking.bookedAt(), restored.bookedAt());
    }

    @Test
    void aTrialThatUsedBothBookingsCanRestoreOneOfThem() {
        // The cancelled booking is still one of the 2, so restoring it must not be refused or counted again
        aClass("c1", 10);
        aClass("c2", 10);
        memberships.trial("m1");
        Booking first = service.book("m1", "c1").booking();
        service.book("m1", "c2");
        service.cancel(first.bookingId());

        service.restoreBooking(first.bookingId());

        assertEquals(2, memberships.trialBookingsUsed("m1"));
        assertEquals(2, bookings.findAll().stream().filter(Booking::isBooked).count());
    }

    @Test
    void aBookingWhosePlaceWasTakenCannotBeRestored() {
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        Booking booking = service.book("m1", "c1").booking();
        service.book("m2", "c1");
        service.cancel(booking.bookingId());

        assertThrows(RuleViolationException.class, () -> service.restoreBooking(booking.bookingId()));
    }

    @Test
    void aFrozenMemberCannotRestoreABooking() {
        spinClass(10);
        memberships.active("m1");
        Booking booking = service.book("m1", "c1").booking();
        service.cancel(booking.bookingId());
        memberships.moveTo("m1", Status.FROZEN);

        assertThrows(RuleViolationException.class, () -> service.restoreBooking(booking.bookingId()));
        assertEquals(BookingStatus.CANCELLED, bookings.findById(booking.bookingId()).orElseThrow().status());
    }

    @Test
    void whenMembershipIsDownNothingIsBooked() {
        spinClass(10);
        memberships.active("m1");
        memberships.down = true;

        assertThrows(ServiceUnavailableException.class, () -> service.book("m1", "c1"));
        assertTrue(bookings.findAll().isEmpty());
    }

    @Test
    void whenBillingIsDownThePremiumBookingIsNotStoredAndTheTrialBookingIsHandedBack() {
        // The compensating step: the count was taken, the charge failed, so the count is handed back
        premiumClass(10);
        memberships.trial("m1");
        billing.down = true;

        assertThrows(ServiceUnavailableException.class, () -> service.book("m1", "premium"));
        assertTrue(bookings.findAll().isEmpty());
        assertEquals(0, memberships.trialBookingsUsed("m1"));
    }

    @Test
    void whenBillingIsDownALateCancellationIsNotStored() {
        // The fee is charged before the cancellation is saved, so the member can try again
        classAt(TODAY.atTime(10, 0));
        memberships.active("m1");
        Booking booking = service.book("m1", "soon").booking();
        billing.down = true;

        assertThrows(ServiceUnavailableException.class, () -> service.cancel(booking.bookingId()));
        assertEquals(BookingStatus.BOOKED, bookings.findById(booking.bookingId()).orElseThrow().status());
    }

    @Test
    void aMemberWhoseChargeFailsKeepsTheirTurnAndIsNotTold() {
        // Billing is down when m1 cancels: m1's cancellation still goes through, and m2 stays first in line
        // instead of losing both the place and their turn
        premiumClass(1);
        memberships.active("m1");
        memberships.active("m2");
        memberships.active("m3");
        Booking booking = service.book("m1", "premium").booking();
        service.book("m2", "premium");
        service.book("m3", "premium");
        billing.down = true;

        Booking cancelled = service.cancel(booking.bookingId());

        assertEquals(BookingStatus.CANCELLED, cancelled.status());
        assertEquals(List.of("m2", "m3"), classes.findById("premium").orElseThrow().waitlist().memberIds());
        assertTrue(bookings.findAll().stream().noneMatch(Booking::isBooked));
        assertTrue(notifications.isEmpty());
    }

    @Test
    void aMemberSkippedBeforeAFailedChargeIsStillTakenOff() {
        // m2 froze while waiting, so m2 is dropped; m3's charge then fails, so m3 keeps the front of the line
        premiumClass(1);
        memberships.active("m1");
        memberships.active("m2");
        memberships.active("m3");
        Booking booking = service.book("m1", "premium").booking();
        service.book("m2", "premium");
        service.book("m3", "premium");
        memberships.moveTo("m2", Status.FROZEN);
        billing.down = true;

        service.cancel(booking.bookingId());

        assertEquals(List.of("m3"), classes.findById("premium").orElseThrow().waitlist().memberIds());
    }

    private void spinClass(int capacity) {
        classes.save(GymClass.schedule("c1", "Spin", SPIN_STARTS, capacity, false));
    }

    private void aClass(String classId, int capacity) {
        classes.save(GymClass.schedule(classId, "Spin", SPIN_STARTS, capacity, false));
    }

    private void premiumClass(int capacity) {
        classes.save(GymClass.schedule("premium", "Reformer Pilates", SPIN_STARTS, capacity, true));
    }

    private void classAt(LocalDateTime start) {
        classes.save(GymClass.schedule("soon", "Spin", start, 10, false));
    }

    private void fiveBookings(String memberId) {
        memberships.active(memberId);
        for (int number = 1; number <= Booking.MAX_FUTURE_BOOKINGS; number++) {
            aClass("c" + number, 10);
            service.book(memberId, "c" + number);
        }
    }

    private Booking placeHeldBy(String memberId) {
        return bookings.findAll().stream()
                .filter(booking -> booking.isBooked() && booking.memberId().equals(memberId))
                .findFirst()
                .orElseThrow();
    }

    private void threeRecentNoShows(String memberId) {
        noShow(memberId, memberId + "-past1", TODAY.minusDays(9).atTime(9, 0));
        noShow(memberId, memberId + "-past2", TODAY.minusDays(6).atTime(9, 0));
        noShow(memberId, memberId + "-past3", TODAY.minusDays(3).atTime(9, 0));
    }

    private void noShow(String memberId, String classId, LocalDateTime start) {
        classes.save(GymClass.schedule(classId, "Spin", start, 10, false));
        bookings.save(new Booking("b-" + classId, memberId, classId, BookingStatus.NO_SHOW, start.minusDays(1)));
    }
}
