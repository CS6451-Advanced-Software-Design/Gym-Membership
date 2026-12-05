package gym.billing.port.out;

import gym.billing.domain.Membership;
import gym.billing.domain.Plan;
import java.util.List;

/**
 * Driven port to the Membership service. In the monolith Billing read {@code MembershipRepository} directly;
 * now Membership owns memberships.json and Billing asks it.
 */
public interface MembershipDirectory {

    /**
     * @throws gym.billing.domain.NotFoundException if no membership has this id
     * @throws ServiceUnavailableException if the Membership service can't be reached
     */
    Membership membership(String membershipId);

    /**
     * @return every membership, oldest first: the monthly run, and finding a member's family
     */
    List<Membership> memberships();

    /**
     * @return the four plans and their prices
     */
    List<Plan> plans();
}
