package gym.scheduling.adapter.http;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import gym.scheduling.domain.ChargeType;
import gym.scheduling.domain.Money;
import gym.scheduling.domain.NotFoundException;
import gym.scheduling.port.out.ServiceUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * The request Scheduling sends the Billing service for a fee: the body Chirag's {@code ChargeRequest} reads.
 */
class HttpBillingTest {

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://billing");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final HttpBilling billing = new HttpBilling(builder.build());

    @Test
    void aFeeIsPostedAsTheMembershipTheTypeAndTheAmountInEuro() {
        server.expect(requestTo("http://billing/charges")).andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"membershipId\": \"ms-1\", \"type\": \"PREMIUM_SURCHARGE\", \"amount\": 8.00}"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("{}"));

        billing.charge("ms-1", ChargeType.PREMIUM_SURCHARGE, Money.euros(8));

        server.verify();
    }

    @Test
    void theLateCancellationFeeIsFiveEuro() {
        server.expect(requestTo("http://billing/charges"))
                .andExpect(content().json("{\"membershipId\": \"ms-1\", \"type\": \"LATE_CANCELLATION\", \"amount\": 5.00}"))
                .andRespond(withStatus(HttpStatus.CREATED));

        billing.charge("ms-1", ChargeType.LATE_CANCELLATION, Money.euros(5));

        server.verify();
    }

    @Test
    void aMembershipBillingDoesNotKnowIsNotFound() {
        server.expect(requestTo("http://billing/charges"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("{\"status\": 404, \"detail\": \"Membership nobody not found\"}"));

        assertThrows(NotFoundException.class, () -> billing.charge("nobody", ChargeType.LATE_CANCELLATION, Money.euros(5)));
    }

    @Test
    void aBillingServiceThatFailsIsUnavailable() {
        server.expect(requestTo("http://billing/charges")).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThrows(ServiceUnavailableException.class,
                () -> billing.charge("ms-1", ChargeType.PREMIUM_SURCHARGE, Money.euros(8)));
    }
}
