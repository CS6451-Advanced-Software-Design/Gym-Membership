package gym.billing.adapter.http;

import gym.billing.domain.Membership;
import gym.billing.domain.Money;
import gym.billing.domain.Plan;
import gym.billing.port.out.MembershipDirectory;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;

/**
 * Driven adapter: {@link MembershipDirectory} over HTTP to the Membership service, using the requests its
 * README lists for Billing:
 *
 * <table>
 *   <caption>What Billing asks the Membership service</caption>
 *   <tr><th>Request</th><th>For</th></tr>
 *   <tr><td>GET /memberships/{membershipId}</td><td>the membership being billed</td></tr>
 *   <tr><td>GET /memberships</td><td>the monthly run, and families for the Family discount</td></tr>
 *   <tr><td>GET /plans</td><td>each plan's price, and whether it is paid yearly</td></tr>
 * </table>
 *
 * Only the fields Billing needs are read; Jackson ignores the rest of the membership JSON.
 */
public class HttpMembershipDirectory implements MembershipDirectory {

    private static final String SERVICE = "Membership";
    private static final ParameterizedTypeReference<List<Membership>> MEMBERSHIPS = new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<List<PlanJson>> PLANS = new ParameterizedTypeReference<>() { };

    record PlanJson(String plan, BigDecimal price, boolean paidYearly) {

        Plan toPlan() {
            return new Plan(plan, new Money(price), paidYearly);
        }
    }

    private final RestClient membership;

    public HttpMembershipDirectory(RestClient membership) {
        this.membership = membership;
    }

    @Override
    public Membership membership(String membershipId) {
        return Calls.call(SERVICE, () -> membership.get()
                .uri("/memberships/{membershipId}", membershipId)
                .retrieve()
                .body(Membership.class));
    }

    @Override
    public List<Membership> memberships() {
        List<Membership> all = Calls.call(SERVICE, () -> membership.get().uri("/memberships").retrieve().body(MEMBERSHIPS));
        return all == null ? List.of() : all;
    }

    @Override
    public List<Plan> plans() {
        List<PlanJson> plans = Calls.call(SERVICE, () -> membership.get().uri("/plans").retrieve().body(PLANS));
        return plans == null ? List.of() : plans.stream().map(PlanJson::toPlan).toList();
    }
}
