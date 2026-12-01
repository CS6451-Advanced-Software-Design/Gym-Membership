package gym.scheduling.adapter.http;

import gym.scheduling.domain.ChargeType;
import gym.scheduling.domain.Money;
import gym.scheduling.port.out.Billing;
import java.math.BigDecimal;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Driven adapter: {@link Billing} over HTTP to the Billing service. The Part 1 call into
 * {@code RecordChargeUseCase} becomes {@code POST /charges {membershipId, type, amount}}, which the Billing
 * service answers with 201, or 422 for a credit or an amount that isn't positive.
 */
public class HttpBilling implements Billing {

    private static final String SERVICE = "Billing";

    record ChargeJson(String membershipId, ChargeType type, BigDecimal amount) {
    }

    private final RestClient billing;

    public HttpBilling(RestClient billing) {
        this.billing = billing;
    }

    @Override
    public void charge(String membershipId, ChargeType type, Money amount) {
        Calls.call(SERVICE, () -> billing.post()
                .uri("/charges")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ChargeJson(membershipId, type, amount.amount()))
                .retrieve()
                .toBodilessEntity());
    }
}
