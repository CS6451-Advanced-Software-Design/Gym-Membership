package gym.membership.adapter.http;

import gym.membership.domain.Invoice;
import gym.membership.domain.Money;
import gym.membership.port.out.Billing;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Driven adapter: {@link Billing} over HTTP to the Billing service. The five calls Membership made into
 * Billing's use cases in the monolith become these requests, which the Billing service answers:
 *
 * <table>
 *   <caption>The contract with the Billing service</caption>
 *   <tr><th>Part 1 call</th><th>Request</th><th>Answer</th></tr>
 *   <tr><td>billFirstMonth</td><td>POST /invoices/first-month {membershipId, joined}</td><td>the invoice</td></tr>
 *   <tr><td>billFinal</td><td>POST /invoices/final {membershipId}</td><td>the invoice</td></tr>
 *   <tr><td>creditReferral</td><td>POST /referral-credits {membershipId}</td><td>{credit}</td></tr>
 *   <tr><td>payArrears</td><td>POST /arrears-payments {membershipId}</td><td>the invoices paid, [] if declined, 422 if none owed</td></tr>
 *   <tr><td>invoicesFor</td><td>GET /memberships/{membershipId}/invoices</td><td>the invoices, newest first</td></tr>
 * </table>
 *
 * Invoices come back in the JSON the monolith already used for GET /memberships/{membershipId}/invoices.
 */
public class HttpBilling implements Billing {

    private static final String SERVICE = "Billing";
    private static final ParameterizedTypeReference<List<InvoiceJson>> INVOICES = new ParameterizedTypeReference<>() { };

    record ChargeJson(String type, BigDecimal amount, LocalDate date) {
    }

    record InvoiceJson(String id, String membershipId, YearMonth period, List<ChargeJson> charges,
            BigDecimal discount, BigDecimal total, String status) {

        Invoice toInvoice() {
            List<Invoice.Line> lines = charges == null ? List.of()
                    : charges.stream().map(line -> new Invoice.Line(line.type(), money(line.amount()), line.date())).toList();
            return new Invoice(id, membershipId, period, lines, money(discount), money(total), "PAID".equals(status));
        }

        private static Money money(BigDecimal amount) {
            return amount == null ? Money.ZERO : new Money(amount);
        }
    }

    record CreditJson(BigDecimal credit) {
    }

    private final RestClient billing;

    public HttpBilling(RestClient billing) {
        this.billing = billing;
    }

    @Override
    public Invoice billFirstMonth(String membershipId, LocalDate joined) {
        return post("/invoices/first-month", Map.of("membershipId", membershipId, "joined", joined.toString()), InvoiceJson.class)
                .toInvoice();
    }

    @Override
    public Invoice billFinal(String membershipId) {
        return post("/invoices/final", Map.of("membershipId", membershipId), InvoiceJson.class).toInvoice();
    }

    @Override
    public Money creditReferral(String membershipId) {
        CreditJson credit = post("/referral-credits", Map.of("membershipId", membershipId), CreditJson.class);
        return credit == null || credit.credit() == null ? Money.ZERO : new Money(credit.credit());
    }

    @Override
    public List<Invoice> payArrears(String membershipId) {
        List<InvoiceJson> paid = Calls.call(SERVICE, () -> billing.post()
                .uri("/arrears-payments")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("membershipId", membershipId))
                .retrieve()
                .body(INVOICES));
        return toInvoices(paid);
    }

    @Override
    public List<Invoice> invoicesFor(String membershipId) {
        List<InvoiceJson> invoices = Calls.call(SERVICE, () -> billing.get()
                .uri("/memberships/{membershipId}/invoices", membershipId)
                .retrieve()
                .body(INVOICES));
        return toInvoices(invoices);
    }

    private static List<Invoice> toInvoices(List<InvoiceJson> json) {
        return json == null ? List.of() : json.stream().map(InvoiceJson::toInvoice).toList();
    }

    private <T> T post(String path, Map<String, String> body, Class<T> answer) {
        return Calls.call(SERVICE, () -> billing.post()
                .uri(path)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(answer));
    }
}
