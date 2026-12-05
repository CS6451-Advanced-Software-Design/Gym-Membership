package gym.membership.port.out;

import gym.membership.domain.Membership;
import gym.membership.domain.MembershipStatus;
import java.util.List;
import java.util.Optional;

public interface MembershipRepository extends Repository<Membership, String> {

    /**
     * @return every membership the member has held, oldest first
     */
    default List<Membership> findByMemberId(String memberId) {
        return findAll().stream().filter(membership -> membership.memberId().equals(memberId)).toList();
    }

    /**
     * @return the member's membership that isn't cancelled, or empty. Nobody holds two at once (UC1)
     */
    default Optional<Membership> findCurrent(String memberId) {
        return findByMemberId(memberId).stream()
                .filter(membership -> membership.status() != MembershipStatus.CANCELLED)
                .findFirst();
    }
}
