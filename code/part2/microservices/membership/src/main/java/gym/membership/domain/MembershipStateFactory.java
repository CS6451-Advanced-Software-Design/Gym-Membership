package gym.membership.domain;

import java.util.EnumMap;
import java.util.Map;

/**
 * Factory pattern: gives the shared {@link MembershipState} object for a status, as {@link PlanFactory}
 * does for plans.
 */
public final class MembershipStateFactory {

    private static final Map<MembershipStatus, MembershipState> STATES = new EnumMap<>(Map.of(
            MembershipStatus.TRIAL, new TrialState(),
            MembershipStatus.ACTIVE, new ActiveState(),
            MembershipStatus.FROZEN, new FrozenState(),
            MembershipStatus.LAPSED, new LapsedState(),
            MembershipStatus.CANCELLED, new CancelledState()));

    private MembershipStateFactory() {
    }

    /**
     * Pre: {@code status} is not null. Post: the single shared {@link MembershipState} for {@code status}.
     */
    public static MembershipState of(MembershipStatus status) {
        return STATES.get(status);
    }
}
