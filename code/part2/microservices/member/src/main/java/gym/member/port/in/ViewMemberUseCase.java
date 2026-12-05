package gym.member.port.in;

import gym.member.domain.Member;

/**
 * Shows a member's profile.
 */
public interface ViewMemberUseCase {

    /**
     * @throws gym.member.domain.NotFoundException if there is no such member
     */
    Member member(String memberId);
}
