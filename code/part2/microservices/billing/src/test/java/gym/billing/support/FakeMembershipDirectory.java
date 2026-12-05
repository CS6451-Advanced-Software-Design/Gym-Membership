package gym.billing.support;

import gym.billing.domain.Membership;
import gym.billing.domain.Money;
import gym.billing.domain.NotFoundException;
import gym.billing.domain.Plan;
import gym.billing.port.out.MembershipDirectory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Stands in for the Membership service in unit tests, with the four Part 1 plans.
 */
public class FakeMembershipDirectory implements MembershipDirectory {

    private final Map<String, Membership> memberships = new LinkedHashMap<>();

    public void save(Membership membership) {
        memberships.put(membership.membershipId(), membership);
    }

    @Override
    public Membership membership(String membershipId) {
        Membership membership = memberships.get(membershipId);
        if (membership == null) {
            throw new NotFoundException("Membership", membershipId);
        }
        return membership;
    }

    @Override
    public List<Membership> memberships() {
        return List.copyOf(memberships.values());
    }

    @Override
    public List<Plan> plans() {
        return List.of(
                new Plan("MONTHLY", Money.euros(45), false),
                new Plan("ANNUAL", Money.euros(450), true),
                new Plan("STUDENT", Money.euros(30), false),
                new Plan("OFF_PEAK", Money.euros(30), false));
    }
}
