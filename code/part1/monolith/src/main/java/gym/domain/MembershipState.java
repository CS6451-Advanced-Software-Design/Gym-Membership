package gym.domain;

import java.time.LocalDate;
import java.util.Locale;

/**
 * State pattern: each membership status is its own class, and it decides what the membership may do.
 * Most actions are refused here, and a state overrides only the ones it allows. Cancelling is the
 * opposite: allowed here, and refused only by {@link CancelledState}. So no code needs an {@code if} on
 * the status.
 *
 * <p>The states keep no fields, so one instance of each is shared, created by {@link MembershipStateFactory}.
 */
public abstract class MembershipState {

    public abstract MembershipStatus status();

    public boolean canBook(Membership membership) {
        return false;
    }

    public boolean canCheckIn(Membership membership) {
        return false;
    }

    /**
     * BR-B3: every state pays the fee, except a Trial.
     */
    public boolean paysLateCancellationFee(Membership membership) {
        return true;
    }

    public Membership recordBooking(Membership membership) {
        throw refused(membership, "book a class");
    }

    /**
     * Only a Trial counts its bookings, so the other states have nothing to hand back.
     */
    public Membership undoBooking(Membership membership) {
        return membership;
    }

    public Membership freeze(Membership membership, int months, LocalDate today) {
        throw refused(membership, "be frozen");
    }

    public Membership unfreeze(Membership membership) {
        throw refused(membership, "be unfrozen");
    }

    public Membership endTrial(Membership membership, LocalDate today) {
        throw refused(membership, "end a trial");
    }

    /**
     * By default a payment doesn't change the membership.
     */
    public Membership recordPayment(Membership membership, boolean paid, LocalDate today) {
        return membership;
    }

    public Membership payArrears(Membership membership) {
        throw refused(membership, "pay arrears");
    }

    /**
     * Every state can be cancelled except Cancelled itself.
     */
    public Membership cancel(Membership membership) {
        return membership.moveTo(MembershipStatus.CANCELLED);
    }

    public Membership expire(Membership membership, LocalDate today) {
        throw refused(membership, "expire");
    }

    /**
     * By default the daily check changes nothing.
     */
    public Membership checkOn(Membership membership, LocalDate today) {
        return membership;
    }

    protected static RuleViolationException refused(Membership membership, String action) {
        String state = membership.status().name().charAt(0) + membership.status().name().substring(1).toLowerCase(Locale.ROOT);
        return new RuleViolationException("Membership " + membership.membershipId() + " is " + state + ", so it can't " + action);
    }
}
