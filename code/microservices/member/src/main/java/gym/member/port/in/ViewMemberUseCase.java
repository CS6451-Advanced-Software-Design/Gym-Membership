package gym.member.port.in;

import gym.member.domain.Member;
import java.util.List;
import java.util.Optional;

/**
 * Shows members' profiles, to clients through the gateway and to the services that need a member's details:
 * Membership checks eligibility for a plan, and Billing works out the Corporate and Family discounts.
 */
public interface ViewMemberUseCase {

    /**
     * @throws gym.member.domain.NotFoundException if there is no such member
     */
    Member member(String memberId);

    /**
     * @return the member with this email (case-insensitive), or empty if none is stored
     */
    Optional<Member> memberWithEmail(String email);

    /**
     * @return every member, in the order they first joined
     */
    List<Member> members();
}
