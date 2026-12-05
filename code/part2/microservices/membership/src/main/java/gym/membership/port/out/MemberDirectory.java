package gym.membership.port.out;

import gym.membership.domain.Applicant;
import java.util.Optional;

/**
 * What Membership needs from the Member service. Membership stores only member ids, not member details.
 */
public interface MemberDirectory {

    /**
     * @return the id of the member who has this email, or empty if nobody does (a new applicant)
     * @throws ServiceUnavailableException if the Member service can't be reached
     */
    Optional<String> findIdByEmail(String email);

    /**
     * Registers the applicant, or updates the returning member with this email.
     *
     * @return the member id, unchanged for a returning member
     * @throws ServiceUnavailableException if the Member service can't be reached
     */
    String register(Applicant applicant);
}
