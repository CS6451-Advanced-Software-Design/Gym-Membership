package gym.scheduling.support;

import gym.scheduling.domain.MembershipAccess;
import gym.scheduling.domain.PlanType;
import gym.scheduling.domain.RuleViolationException;
import gym.scheduling.port.out.Memberships;
import gym.scheduling.port.out.ServiceUnavailableException;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The Membership service, faked in memory with the same rules as its states and plans: only a Trial counts its
 * bookings (2 at most), a frozen or cancelled membership can't book, a Trial pays no late-cancellation fee, and
 * Off-Peak allows classes on weekdays from 10:00 to 16:00 only. {@link #down} makes every call fail as if the
 * service couldn't be reached.
 */
public class FakeMemberships implements Memberships {

    /**
     * The states Scheduling can tell apart.
     */
    public enum Status { TRIAL, ACTIVE, FROZEN, CANCELLED }

    private static final int TRIAL_BOOKINGS = 2;

    public boolean down;
    private final Map<String, Held> byMember = new LinkedHashMap<>();

    private static final class Held {
        final String membershipId;
        final PlanType plan;
        Status status;
        int trialBookingsUsed;

        Held(String membershipId, PlanType plan, Status status) {
            this.membershipId = membershipId;
            this.plan = plan;
            this.status = status;
        }
    }

    /**
     * Gives the member a membership "ms-" + memberId.
     */
    public void add(String memberId, PlanType plan, Status status) {
        byMember.put(memberId, new Held("ms-" + memberId, plan, status));
    }

    public void active(String memberId) {
        add(memberId, PlanType.MONTHLY, Status.ACTIVE);
    }

    public void trial(String memberId) {
        add(memberId, PlanType.MONTHLY, Status.TRIAL);
    }

    public void moveTo(String memberId, Status status) {
        byMember.get(memberId).status = status;
    }

    public int trialBookingsUsed(String memberId) {
        return byMember.get(memberId).trialBookingsUsed;
    }

    @Override
    public Optional<MembershipAccess> currentAccess(String memberId, LocalDateTime at) {
        checkUp();
        return Optional.ofNullable(byMember.get(memberId))
                .filter(held -> held.status != Status.CANCELLED)
                .map(held -> new MembershipAccess(held.membershipId, memberId, held.plan, held.status == Status.TRIAL,
                        stateCanBook(held) && planAllows(held.plan, at), held.status != Status.TRIAL));
    }

    @Override
    public void recordBooking(String membershipId) {
        checkUp();
        Held held = find(membershipId);
        if (!stateCanBook(held)) {
            throw new RuleViolationException("Membership " + membershipId + " can't book a class");
        }
        if (held.status == Status.TRIAL) {
            held.trialBookingsUsed++;
        }
    }

    @Override
    public void undoBooking(String membershipId) {
        checkUp();
        Held held = find(membershipId);
        if (held.status == Status.TRIAL) {
            held.trialBookingsUsed = Math.max(0, held.trialBookingsUsed - 1);
        }
    }

    private static boolean stateCanBook(Held held) {
        return switch (held.status) {
            case ACTIVE -> true;
            case TRIAL -> held.trialBookingsUsed < TRIAL_BOOKINGS;
            default -> false;
        };
    }

    private static boolean planAllows(PlanType plan, LocalDateTime at) {
        if (plan != PlanType.OFF_PEAK) {
            return true;
        }
        DayOfWeek day = at.getDayOfWeek();
        LocalTime time = at.toLocalTime();
        return day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY
                && !time.isBefore(LocalTime.of(10, 0)) && time.isBefore(LocalTime.of(16, 0));
    }

    private Held find(String membershipId) {
        return byMember.values().stream()
                .filter(held -> held.membershipId.equals(membershipId))
                .findFirst()
                .orElseThrow();
    }

    private void checkUp() {
        if (down) {
            throw new ServiceUnavailableException("Membership", null);
        }
    }
}
