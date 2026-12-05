package gym.scheduling.port.out;

import gym.scheduling.domain.ChargeType;
import gym.scheduling.domain.Money;

/**
 * Driven port to the Billing service: the Part 1 call into {@code RecordChargeUseCase}. In the monolith it was a
 * method call; now it is {@code POST /charges} on the Billing service.
 */
public interface Billing {

    /**
     * Adds a fee to the membership's next invoice. Billing refuses credits, so a fee is never refunded.
     *
     * @param amount positive
     * @throws gym.scheduling.domain.NotFoundException if Billing doesn't know the membership
     * @throws ServiceUnavailableException if the Billing service can't be reached
     */
    void charge(String membershipId, ChargeType type, Money amount);
}
