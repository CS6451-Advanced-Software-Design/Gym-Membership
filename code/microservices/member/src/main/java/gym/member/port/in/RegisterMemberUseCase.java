package gym.member.port.in;

import gym.member.domain.Member;

/**
 * "Register member" from the purified DFD of UC1 Sign Up: the step of signing up that produces the member.
 * Membership calls it once the applicant has passed its own checks (no current membership, eligible for the
 * plan, a valid referral code), so a refused sign-up stores no member.
 */
public interface RegisterMemberUseCase {

    /**
     * Someone joining the gym.
     *
     * @param name their full name
     * @param email where notifications go, and how a returning member is recognised
     * @param studentId their student ID, or {@code null}
     * @param employer their employer, or {@code null}
     * @param familyId shared with family members, or {@code null}
     */
    record Applicant(String name, String email, String studentId, String employer, String familyId) {
    }

    /**
     * The stored member, and whether they are new or returning.
     */
    record Registration(Member member, boolean created) {
    }

    /**
     * Stores a new member, or for an email already stored, the returning member with their new details and
     * their old id (UC1: someone who left can join again).
     */
    Registration register(Applicant applicant);
}
