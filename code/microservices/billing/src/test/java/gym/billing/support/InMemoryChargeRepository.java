package gym.billing.support;

import gym.billing.domain.Charge;
import gym.billing.port.out.ChargeRepository;

public class InMemoryChargeRepository extends InMemoryRepository<Charge, String> implements ChargeRepository {

    public InMemoryChargeRepository() {
        super(Charge::id);
    }
}
