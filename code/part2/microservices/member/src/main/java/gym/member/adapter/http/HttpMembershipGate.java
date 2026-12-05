package gym.member.adapter.http;

import gym.member.domain.Membership;
import gym.member.domain.MembershipStatus;
import gym.member.domain.NotFoundException;
import gym.member.port.out.MembershipGate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;

/**
 * Driven adapter: {@link MembershipGate} over HTTP to the Membership service, using the requests its
 * {@code ShareMembershipController} lists for Scheduling and Attendance - the same two Member now needs for
 * the check-in rule: {@code GET /memberships?memberId=} to find the current one, then
 * {@code GET /memberships/{id}/access?at=} to ask whether it lets the member in right now.
 */
public class HttpMembershipGate implements MembershipGate {

    private static final String SERVICE = "Membership";
    private static final ParameterizedTypeReference<List<Membership>> MEMBERSHIPS = new ParameterizedTypeReference<>() { };

    record AccessJson(boolean canCheckIn) {
    }

    private final RestClient membership;

    public HttpMembershipGate(RestClient membership) {
        this.membership = membership;
    }

    @Override
    public CurrentMembership currentMembership(String memberId, LocalDateTime at) {
        List<Membership> memberships = Calls.call(SERVICE, () -> membership.get()
                .uri(uri -> uri.path("/memberships").queryParam("memberId", memberId).build())
                .retrieve()
                .body(MEMBERSHIPS));
        String membershipId = (memberships == null ? List.<Membership>of() : memberships).stream()
                .filter(current -> current.status() != MembershipStatus.CANCELLED)
                .findFirst()
                .map(Membership::membershipId)
                .orElseThrow(() -> new NotFoundException("Current membership for member", memberId));
        AccessJson access = Calls.call(SERVICE, () -> membership.get()
                .uri(uri -> uri.path("/memberships/{membershipId}/access").queryParam("at", at).build(membershipId))
                .retrieve()
                .body(AccessJson.class));
        return new CurrentMembership(membershipId, access.canCheckIn());
    }
}
