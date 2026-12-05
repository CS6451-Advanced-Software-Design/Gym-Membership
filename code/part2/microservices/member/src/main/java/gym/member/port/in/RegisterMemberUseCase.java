package gym.member.port.in;

import gym.member.domain.Member;
import java.util.Optional;

/**
 * Registers a member, and finds a returning one by email. In the monolith, Membership read and wrote members
 * directly at sign-up (UC1); now Member owns members.json, so Membership calls these instead.
 */
public interface RegisterMemberUseCase {

    /**
     * Stores a new member. The id is generated here.
     */
    Member register(String name, String email, String studentId, String employer, String familyId);

    /**
     * @return the member with this email (case-insensitive), so a returning member who joins again is
     * recognised instead of duplicated (UC1)
     */
    Optional<Member> findByEmail(String email);
}
