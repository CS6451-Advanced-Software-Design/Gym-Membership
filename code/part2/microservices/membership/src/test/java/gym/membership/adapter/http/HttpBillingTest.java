package gym.membership.adapter.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import gym.membership.domain.Invoice;
import gym.membership.domain.Money;
import gym.membership.domain.NotFoundException;
import gym.membership.domain.RuleViolationException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class HttpBillingTest {

    private static final String INVOICE = """
            {"id": "i-1", "membershipId": "ms-1", "period": "2026-11",
             "charges": [{"type": "PLAN_FEE", "amount": 43.50, "date": "2026-11-02"}],
             "discount": 0, "total": 43.50, "status": "PAID"}""";

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://billing");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final HttpBilling billing = new HttpBilling(builder.build());

    @Test
    void theFirstMonthIsBilledByPostingTheMembershipAndTheDayItJoined() {
        server.expect(requestTo("http://billing/invoices/first-month")).andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"membershipId\": \"ms-1\", \"joined\": \"2026-11-02\"}"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body(INVOICE));

        Invoice invoice = billing.billFirstMonth("ms-1", LocalDate.of(2026, 11, 2));

        assertTrue(invoice.paid());
        assertEquals(Money.euros("43.50"), invoice.total());
        assertEquals(YearMonth.of(2026, 11), invoice.period());
        assertEquals("PLAN_FEE", invoice.charges().getFirst().type());
        server.verify();
    }

    @Test
    void aDeclinedArrearsPaymentIsAnEmptyList() {
        server.expect(requestTo("http://billing/arrears-payments")).andExpect(content().json("{\"membershipId\": \"ms-1\"}"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertEquals(List.of(), billing.payArrears("ms-1"));
    }

    @Test
    void nothingOwedIsTheRuleViolationBillingAnsweredWith() {
        server.expect(requestTo("http://billing/arrears-payments"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("{\"status\": 422, \"detail\": \"Membership ms-1 has no arrears\"}"));

        RuleViolationException refused = assertThrows(RuleViolationException.class, () -> billing.payArrears("ms-1"));
        assertEquals("Membership ms-1 has no arrears", refused.getMessage());
    }

    @Test
    void readsTheInvoicesAndTheReferralCredit() {
        server.expect(requestTo("http://billing/memberships/ms-1/invoices")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[" + INVOICE.replace("PAID", "UNPAID") + "]", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://billing/referral-credits"))
                .andRespond(withSuccess("{\"credit\": 20.00}", MediaType.APPLICATION_JSON));

        assertFalse(billing.invoicesFor("ms-1").getFirst().paid());
        assertEquals(Money.euros(20), billing.creditReferral("ms-1"));
    }

    @Test
    void anUnknownMembershipIsNotFound() {
        server.expect(requestTo("http://billing/invoices/final"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("{\"status\": 404, \"detail\": \"Membership ms-9 not found\"}"));

        assertThrows(NotFoundException.class, () -> billing.billFinal("ms-9"));
    }
}
