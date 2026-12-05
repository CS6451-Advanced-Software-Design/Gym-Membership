package gym.member.support;

import gym.member.domain.NotFoundException;
import gym.member.port.out.MembershipGate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Stands in for the Membership service in unit tests. A test sets what a member's current membership answers
 * with {@link #currentMembership(String, boolean)}; a member with none configured holds no current membership,
 * as if Membership had cancelled or never created one.
 */
public class FakeMembershipGate implements MembershipGate {

    private final Map<String, CurrentMembership> memberships = new LinkedHashMap<>();

    public void currentMembership(String memberId, String membershipId, boolean canCheckIn) {
        memberships.put(memberId, new CurrentMembership(membershipId, canCheckIn));
    }

    @Override
    public CurrentMembership currentMembership(String memberId, LocalDateTime at) {
        CurrentMembership current = memberships.get(memberId);
        if (current == null) {
            throw new NotFoundException("Current membership for member", memberId);
        }
        return current;
    }
}
