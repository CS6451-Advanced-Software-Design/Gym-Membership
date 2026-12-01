package gym.billing;

import gym.billing.domain.BestDiscount;
import gym.billing.domain.CorporateDiscount;
import gym.billing.domain.DiscountPolicy;
import gym.billing.domain.FamilyDiscount;
import gym.billing.domain.LoyaltyDiscount;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Chooses the discount strategies Billing uses (BR-P2). A new discount is one more entry here.
 */
@Configuration
public class BillingConfiguration {

    @Bean
    public DiscountPolicy discountPolicy() {
        return new BestDiscount(List.of(new CorporateDiscount(), new FamilyDiscount(), new LoyaltyDiscount()));
    }
}
