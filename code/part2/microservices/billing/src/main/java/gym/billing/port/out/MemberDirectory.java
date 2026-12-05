package gym.billing.port.out;

import gym.billing.domain.Member;

/**
 * Driven port to the Member service, for the member details the discounts need.
 */
public interface MemberDirectory {

    /**
     * @throws gym.billing.domain.NotFoundException if no member has this id
     * @throws ServiceUnavailableException if the Member service can't be reached
     */
    Member member(String memberId);
}
