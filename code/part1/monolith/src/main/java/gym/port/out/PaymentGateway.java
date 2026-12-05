package gym.port.out;

import gym.domain.Money;

/**
 * Port to the card payment system (the Payment Gateway actor), used for every charge.
 */
public interface PaymentGateway {

    /**
     * Charges a member's card on file.
     *
     * <p>Pre: {@code amount} is positive. Post: the member is charged exactly once, or not at all.
     *
     * @param memberId the member to charge
     * @param amount what to charge
     * @return {@code true} if the payment went through, {@code false} if it was declined
     * @throws IllegalArgumentException if {@code amount} is zero or negative
     */
    boolean charge(String memberId, Money amount);
}
