package gym.scheduling.support;

import gym.scheduling.domain.ChargeType;
import gym.scheduling.domain.Money;
import gym.scheduling.port.out.Billing;
import gym.scheduling.port.out.ServiceUnavailableException;
import java.util.ArrayList;
import java.util.List;

/**
 * The Billing service, faked in memory: it keeps each charge so a test can look at it. {@link #down} makes every
 * call fail as if the service couldn't be reached.
 */
public class FakeBilling implements Billing {

    /**
     * One charge as Billing received it.
     */
    public record Charge(String membershipId, ChargeType type, Money amount) {
    }

    public final List<Charge> charges = new ArrayList<>();
    public boolean down;

    @Override
    public void charge(String membershipId, ChargeType type, Money amount) {
        if (down) {
            throw new ServiceUnavailableException("Billing", null);
        }
        charges.add(new Charge(membershipId, type, amount));
    }
}
