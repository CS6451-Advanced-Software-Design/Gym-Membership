package gym.scheduling.service;

import gym.scheduling.domain.Booking;
import gym.scheduling.domain.BookingResult;
import gym.scheduling.domain.ChargeType;
import gym.scheduling.domain.GymClass;
import gym.scheduling.domain.MembershipAccess;
import gym.scheduling.domain.Money;
import gym.scheduling.domain.NoShows;
import gym.scheduling.domain.NotFoundException;
import gym.scheduling.domain.RuleViolationException;
import gym.scheduling.port.in.BookClassUseCase;
import gym.scheduling.port.in.CancelBookingUseCase;
import gym.scheduling.port.in.UndoBookingUseCase;
import gym.scheduling.port.out.Billing;
import gym.scheduling.port.out.BookingRepository;
import gym.scheduling.port.out.GymClassRepository;
import gym.scheduling.port.out.Memberships;
import gym.scheduling.port.out.NotificationSender;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The Booking feature: gives members places in classes. What a booking can do lives in {@link Booking}, and what
 * a class allows lives in {@link GymClass}. Whether a member may book at all is decided by the Membership service,
 * which this service asks through {@link Memberships}; fees go to the Billing service through {@link Billing}.
 *
 * <p>In the monolith all of this ran in one process and one set of files. Now the membership and the fees live in
 * other services, so a request can fail halfway. Each method therefore does the steps that can be taken back first
 * and the ones that can't (a charge: Billing refuses credits) last, and takes back what it did when a later step
 * fails.
 */
@Service
public class BookingService implements BookClassUseCase, CancelBookingUseCase, UndoBookingUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(BookingService.class);

    /**
     * BR-B6: what a premium class costs on top of the plan, unless the member is on Annual.
     */
    private static final Money PREMIUM_SURCHARGE = Money.euros(8);

    /**
     * BR-B3: what cancelling less than 2 hours before a class costs.
     */
    private static final Money LATE_CANCELLATION_FEE = Money.euros(5);

    private final GymClassRepository classes;
    private final BookingRepository bookings;
    private final Memberships memberships;
    private final Billing billing;
    private final NotificationSender notifications;
    private final Clock clock;
    private final BookingQueries queries;

    public BookingService(
            GymClassRepository classes,
            BookingRepository bookings,
            Memberships memberships,
            Billing billing,
            NotificationSender notifications,
            Clock clock) {
        this.classes = classes;
        this.bookings = bookings;
        this.memberships = memberships;
        this.billing = billing;
        this.notifications = notifications;
        this.clock = clock;
        this.queries = new BookingQueries(classes, bookings);
    }

    /**
     * Synchronized because counting the places and then saving is two steps. Without it, two members could both
     * see the last place free.
     */
    @Override
    public synchronized BookingResult book(String memberId, String classId) {
        GymClass gymClass = queries.findClass(classId);
        LocalDateTime now = LocalDateTime.now(clock);
        if (gymClass.hasStarted(now)) {
            throw new RuleViolationException("Class " + classId + " has already started");
        }
        // Asked at the class's start time, so the answer covers both the state and the plan's hours (BR-B5)
        MembershipAccess access = memberships.currentAccess(memberId, gymClass.startTime())
                .orElseThrow(() -> new NotFoundException("Current membership for member", memberId));
        if (!access.canBook()) {
            throw new RuleViolationException("Membership " + access.membershipId() + " can't book class " + classId);
        }
        if (queries.isSuspended(memberId, now)) {
            throw new RuleViolationException("Member " + memberId + " can't book: "
                    + NoShows.LIMIT + " no-shows in " + NoShows.WINDOW_DAYS + " days suspend booking for "
                    + NoShows.SUSPENSION_DAYS + " days");
        }
        if (queries.holdsAPlace(memberId, classId)) {
            throw new RuleViolationException("Member " + memberId + " already has a place in class " + classId);
        }
        if (queries.futureBookings(memberId, now) >= Booking.MAX_FUTURE_BOOKINGS) {
            throw new RuleViolationException("Member " + memberId + " already holds "
                    + Booking.MAX_FUTURE_BOOKINGS + " future bookings");
        }
        if (gymClass.isFull(queries.placesTaken(classId))) {
            GymClass waiting = classes.save(gymClass.joinWaitlist(memberId));
            return BookingResult.waitlisted(waiting.waitlist().positionOf(memberId));
        }
        return BookingResult.booked(takePlace(access, gymClass, now));
    }

    /**
     * Gives the member a place, whether they booked it or were promoted to it.
     *
     * <p>The Trial count is taken first because it can be handed back; the surcharge last because a charge can't
     * be. If the charge fails, the count is handed back (a compensating step: two services share no transaction)
     * and nothing is stored, so the member can simply try again.
     */
    private Booking takePlace(MembershipAccess access, GymClass gymClass, LocalDateTime now) {
        memberships.recordBooking(access.membershipId());
        if (gymClass.premium() && access.paysPremiumSurcharge()) {
            try {
                billing.charge(access.membershipId(), ChargeType.PREMIUM_SURCHARGE, PREMIUM_SURCHARGE);
            } catch (RuntimeException failed) {
                handBack(access, failed);
                throw failed;
            }
        }
        return bookings.save(Booking.book(newBookingId(), access.memberId(), gymClass.classId(), now));
    }

    /**
     * Takes back {@link Memberships#recordBooking} after a later step failed. If the Membership service is down
     * as well, the original failure is still the one reported, with this one attached.
     */
    private void handBack(MembershipAccess access, RuntimeException failed) {
        try {
            memberships.undoBooking(access.membershipId());
        } catch (RuntimeException alsoFailed) {
            failed.addSuppressed(alsoFailed);
        }
    }

    /**
     * Synchronized for the same reason as {@link #book}: both change who holds the places in a class.
     */
    @Override
    public synchronized Booking cancel(String bookingId) {
        Booking booking = queries.findBooking(bookingId);
        GymClass gymClass = queries.classOf(booking);
        LocalDateTime now = LocalDateTime.now(clock);
        if (gymClass.hasStarted(now)) {
            throw new RuleViolationException("Class " + gymClass.classId() + " has already started");
        }
        // Cancelled first, so a booking that can't be cancelled is refused before any fee is charged
        Booking cancelled = booking.cancel();
        if (gymClass.isLateToCancel(now)) {
            chargeLateCancellationFee(booking.memberId(), now);
        }
        Booking saved = bookings.save(cancelled);
        promoteFromWaitlist(gymClass, now);
        return saved;
    }

    @Override
    public synchronized Booking undoBooking(String bookingId) {
        boolean late = queries.classOf(queries.findBooking(bookingId)).isLateToCancel(LocalDateTime.now(clock));
        Booking cancelled = cancel(bookingId);
        if (!late) {
            // BR-B3: a late one still counts against the Trial's 2, so only an on-time one is handed back
            memberships.currentAccess(cancelled.memberId(), LocalDateTime.now(clock))
                    .filter(MembershipAccess::trial)
                    .ifPresent(access -> memberships.undoBooking(access.membershipId()));
        }
        return cancelled;
    }

    @Override
    public synchronized void leaveWaitlist(String memberId, String classId) {
        GymClass gymClass = queries.findClass(classId);
        classes.save(gymClass.leaveWaitlist(memberId));
    }

    @Override
    public synchronized Booking restoreBooking(String bookingId) {
        Booking booking = queries.findBooking(bookingId);
        GymClass gymClass = queries.classOf(booking);
        LocalDateTime now = LocalDateTime.now(clock);
        if (gymClass.hasStarted(now)) {
            throw new RuleViolationException("Class " + gymClass.classId() + " has already started");
        }
        if (gymClass.isFull(queries.placesTaken(gymClass.classId()))) {
            throw new RuleViolationException("The place in class " + gymClass.classId() + " has been taken");
        }
        if (queries.holdsAPlace(booking.memberId(), gymClass.classId())) {
            throw new RuleViolationException("Member " + booking.memberId() + " already has a place in class " + gymClass.classId());
        }
        RuleViolationException refused = new RuleViolationException(
                "Member " + booking.memberId() + " can't book class " + gymClass.classId() + " right now");
        if (queries.isSuspended(booking.memberId(), now)
                || queries.futureBookings(booking.memberId(), now) >= Booking.MAX_FUTURE_BOOKINGS) {
            throw refused;
        }
        MembershipAccess access = memberships.currentAccess(booking.memberId(), gymClass.startTime())
                .orElseThrow(() -> refused);
        if (!access.canBook() && !(access.trial() && couldBookIfHandedBack(access, gymClass))) {
            throw refused;
        }
        return bookings.save(booking.restore());
    }

    /**
     * A cancelled booking still counts against a Trial's 2 (BR-B3), so a Trial that has used both may only be
     * refused because of this very booking. The monolith asked a copy of the membership with it handed back; the
     * membership now lives in another service, so it is handed back, asked, and counted again either way.
     */
    private boolean couldBookIfHandedBack(MembershipAccess access, GymClass gymClass) {
        memberships.undoBooking(access.membershipId());
        try {
            return memberships.currentAccess(access.memberId(), gymClass.startTime())
                    .map(MembershipAccess::canBook)
                    .orElse(false);
        } finally {
            memberships.recordBooking(access.membershipId());
        }
    }

    /**
     * BR-B2: the place goes to the first member still able to take it, and they are told. Anyone who can no
     * longer book is taken off the waitlist, so they don't hold up the members behind them.
     *
     * <p>If the place can't be given (e.g. Billing is down, so the surcharge fails), the member keeps their turn
     * at the front of the waitlist and the cancellation still goes through. In the monolith they were taken off
     * the waitlist first, so a failed charge left them with neither a place nor a turn.
     */
    private void promoteFromWaitlist(GymClass gymClass, LocalDateTime now) {
        GymClass remaining = gymClass;
        while (remaining.waitlist().size() > 0) {
            String memberId = remaining.waitlist().first().orElseThrow();
            Optional<MembershipAccess> next = memberships.currentAccess(memberId, gymClass.startTime())
                    .filter(access -> canStillBook(access, now));
            if (next.isPresent()) {
                try {
                    takePlace(next.get(), gymClass, now);
                } catch (RuntimeException failed) {
                    LOG.warn("Member {} keeps their turn for class {}: the place couldn't be given",
                            memberId, gymClass.classId(), failed);
                    classes.save(remaining);
                    return;
                }
                classes.save(remaining.promoteFromWaitlist());
                // Sent last, so a member is only told once the place is really theirs
                notifications.send(gymClass.promotionNotice(memberId));
                return;
            }
            remaining = remaining.promoteFromWaitlist();
        }
        classes.save(remaining);
    }

    /**
     * The checks that may have changed since the member joined the waitlist.
     */
    private boolean canStillBook(MembershipAccess access, LocalDateTime now) {
        return access.canBook()
                && !queries.isSuspended(access.memberId(), now)
                && queries.futureBookings(access.memberId(), now) < Booking.MAX_FUTURE_BOOKINGS;
    }

    /**
     * BR-B3. A member who has since left the gym has no membership to charge, so they pay nothing.
     */
    private void chargeLateCancellationFee(String memberId, LocalDateTime now) {
        memberships.currentAccess(memberId, now)
                .filter(MembershipAccess::paysLateCancellationFee)
                .ifPresent(access -> billing.charge(
                        access.membershipId(), ChargeType.LATE_CANCELLATION, LATE_CANCELLATION_FEE));
    }

    private static String newBookingId() {
        return "b-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
