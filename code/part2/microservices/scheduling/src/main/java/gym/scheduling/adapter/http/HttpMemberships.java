package gym.scheduling.adapter.http;

import gym.scheduling.domain.MembershipAccess;
import gym.scheduling.domain.PlanType;
import gym.scheduling.port.out.Memberships;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;

/**
 * Driven adapter: {@link Memberships} over HTTP to the Membership service, using the requests its
 * {@code ShareMembershipController} lists for Scheduling:
 *
 * <table>
 *   <caption>The contract with the Membership service</caption>
 *   <tr><th>Port method</th><th>Request</th><th>Answer</th></tr>
 *   <tr><td>currentAccess</td><td>GET /memberships?memberId=, then GET /memberships/{id}/access?at=</td>
 *       <td>the member's memberships; then what the one that isn't CANCELLED allows at that time</td></tr>
 *   <tr><td>recordBooking</td><td>POST /memberships/{id}/bookings</td><td>the membership, 422 if the state refuses</td></tr>
 *   <tr><td>undoBooking</td><td>POST /memberships/{id}/bookings/undo</td><td>the membership</td></tr>
 * </table>
 */
public class HttpMemberships implements Memberships {

    private static final String SERVICE = "Membership";
    private static final String CANCELLED = "CANCELLED";
    private static final String TRIAL = "TRIAL";
    private static final ParameterizedTypeReference<List<MembershipJson>> MEMBERSHIPS = new ParameterizedTypeReference<>() { };

    /**
     * The fields of the Membership service's MembershipResponse that Scheduling reads.
     */
    record MembershipJson(String membershipId, String status) {
    }

    /**
     * The Membership service's AccessResponse.
     */
    record AccessJson(String membershipId, String memberId, PlanType plan, String status, boolean canBook,
            boolean paysLateCancellationFee) {
    }

    private final RestClient membership;

    public HttpMemberships(RestClient membership) {
        this.membership = membership;
    }

    @Override
    public Optional<MembershipAccess> currentAccess(String memberId, LocalDateTime at) {
        List<MembershipJson> memberships = Calls.call(SERVICE, () -> membership.get()
                .uri(uri -> uri.path("/memberships").queryParam("memberId", memberId).build())
                .retrieve()
                .body(MEMBERSHIPS));
        Optional<String> current = (memberships == null ? List.<MembershipJson>of() : memberships).stream()
                .filter(held -> !CANCELLED.equals(held.status()))
                .findFirst()
                .map(MembershipJson::membershipId);
        return current.map(membershipId -> access(membershipId, at));
    }

    private MembershipAccess access(String membershipId, LocalDateTime at) {
        AccessJson access = Calls.call(SERVICE, () -> membership.get()
                .uri(uri -> uri.path("/memberships/{membershipId}/access").queryParam("at", at).build(membershipId))
                .retrieve()
                .body(AccessJson.class));
        return new MembershipAccess(access.membershipId(), access.memberId(), access.plan(),
                TRIAL.equals(access.status()), access.canBook(), access.paysLateCancellationFee());
    }

    @Override
    public void recordBooking(String membershipId) {
        post("/memberships/{membershipId}/bookings", membershipId);
    }

    @Override
    public void undoBooking(String membershipId) {
        post("/memberships/{membershipId}/bookings/undo", membershipId);
    }

    private void post(String path, String membershipId) {
        Calls.call(SERVICE, () -> membership.post()
                .uri(path, membershipId)
                .retrieve()
                .toBodilessEntity());
    }
}
